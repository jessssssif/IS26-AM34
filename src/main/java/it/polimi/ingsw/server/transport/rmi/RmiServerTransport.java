package it.polimi.ingsw.server.transport.rmi;

import it.polimi.ingsw.server.middleware.ServerRequestRouter;
import it.polimi.ingsw.server.network.ConnectionLifecycleHandler;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.transport.ServerTransport;
import it.polimi.ingsw.shared.lobby.LobbyService;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import it.polimi.ingsw.shared.transport.rmi.RemoteClientCallback;
import it.polimi.ingsw.shared.transport.rmi.RemoteServerApi;
import it.polimi.ingsw.shared.transport.rmi.RmiHeartbeatManager;

import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;

/**
 * RMI transport. Pure transport: exposes {@link RemoteServerApi}, manages
 * the RMI registry binding, tracks per-nickname callbacks, runs the
 * heartbeat scheduler, and forwards requests to
 * {@link ServerRequestRouter}.
 *
 * <p>Extends {@link UnicastRemoteObject}; the JVM embeds
 * {@code java.rmi.server.hostname} into client stubs at construction —
 * {@code ServerMain} sets it before calling {@link #start(int)}.
 */
public class RmiServerTransport extends UnicastRemoteObject
        implements ServerTransport, RemoteServerApi {

    private final ServerConnectionRegistry connectionRegistry;
    private final ServerRequestRouter dispatcher;
    private final LobbyService lobbyService;
    private final ConnectionLifecycleHandler lifecycle;
    private final LobbyView lobbyView;

    /** Map for tracking active RMI client callbacks keyed by nickname. */
    private final ConcurrentHashMap<String, RemoteClientCallback> rmiConnections = new ConcurrentHashMap<>();

    private final RmiHeartbeatManager heartbeatManager;

    private Registry rmiRegistry;
    private final String bindingName = "MesosServer";

    public RmiServerTransport(
            ServerConnectionRegistry connectionRegistry,
            ServerRequestRouter dispatcher,
            LobbyService lobbyService,
            ConnectionLifecycleHandler lifecycle,
            LobbyView lobbyView
    ) throws RemoteException {
        super();
        this.connectionRegistry = Objects.requireNonNull(connectionRegistry);
        this.dispatcher = Objects.requireNonNull(dispatcher);
        this.lobbyService = Objects.requireNonNull(lobbyService);
        this.lifecycle = Objects.requireNonNull(lifecycle);
        this.lobbyView = Objects.requireNonNull(lobbyView);
        this.heartbeatManager = new RmiHeartbeatManager(rmiConnections, this::doUnregister);
    }

    // ── ServerTransport ───────────────────────────────────────────────

    @Override
    public void start(int registryPort) {
        try {
            rmiRegistry = LocateRegistry.createRegistry(registryPort);
            rmiRegistry.rebind(bindingName, this);
            System.out.println("[RmiServerTransport] Registered on port " + registryPort);
        } catch (RemoteException ex) {
            throw new IllegalStateException("Unable to start RMI transport", ex);
        }
    }

    @Override
    public void stop() {
        rmiConnections.keySet().forEach(this::doUnregister);
        if (rmiRegistry != null) {
            try { rmiRegistry.unbind(bindingName); } catch (Exception ignored) { /* best-effort */ }
        }
        heartbeatManager.shutdown();
    }

    @Override
    public void registerClient(ConnectionId id, String nickname,
                               ClientEventSink sink, TransportType type) {
        connectionRegistry.register(id, nickname, sink, type);
    }

    @Override public void unregisterClient(ConnectionId id) { connectionRegistry.unregister(id); }

    @Override
    public void handleLobbyRequest(ConnectionId id, NetworkRequest request) {
        String nickname = connectionRegistry.getNickname(id).orElseThrow();
        dispatcher.submitAsync(id, nickname, request,
                msg -> sendError(id, msg));
    }

    @Override
    public void handleRoomRequest(ConnectionId id, RoomId roomId, NetworkRequest request) {
        String nickname = connectionRegistry.getNickname(id).orElseThrow();
        NetworkRequest scoped = (request.roomId() == null && roomId != null)
                ? new NetworkRequest(request.action(), request.nickname(), roomId, request.payload())
                : request;
        dispatcher.submitAsync(id, nickname, scoped,
                msg -> sendError(id, msg));
    }

    // ── RemoteServerApi ───────────────────────────────────────────────────

    @Override
    public void registerClient(String nickname, RemoteClientCallback callback) throws RemoteException {
        // Normalise once: rmiConnections, heartbeatManager and connectionRegistry
        // all key on the same canonical form.
        String norm = IdentityNormalizer.normalizeNickname(nickname);
        if (!connectionRegistry.getConnectionIds(norm).isEmpty()) {
            throw new RemoteException("Nickname already in use: " + nickname);
        }
        // Unique id per registration; the registry guarantees nickname uniqueness.
        ConnectionId id = new ConnectionId("rmi-" + norm + "-" + System.nanoTime());
        ClientEventSink sink = event -> {
            try {
                callback.onServerEvent(event);
            } catch (RemoteException ex) {
                // Non-fatal: a single failed push must not tear down the connection,
                // otherwise an event burst during reconnect can unregister the
                // just-reconnected client mid-flow. Liveness is owned by the
                // heartbeat manager, which detects genuinely dead RMI clients.
                System.err.println("[RMI] Push failed for " + norm + ": " + ex.getMessage());
            }
        };
        try {
            registerClient(id, norm, sink, TransportType.RMI);
        } catch (IllegalArgumentException ex) {
            throw new RemoteException(ex.getMessage());
        }
        rmiConnections.put(norm, callback);
        heartbeatManager.onClientRegister(norm);

        RoomId zombie = connectionRegistry.getZombieRoomFor(norm).orElse(null);
        boolean previousMatchEnded = false;
        if (zombie != null && lifecycle.roomNoLongerExists(zombie)) {
            connectionRegistry.clearZombieRoom(norm);
            zombie = null;
            previousMatchEnded = true;
        }
        lobbyView.notifyConnectionReady(norm, zombie, previousMatchEnded);
    }

    @Override
    public void unregisterClient(String nickname) throws RemoteException {
        doUnregister(IdentityNormalizer.normalizeNickname(nickname));
    }

    @Override
    public void submitLobbyRequest(NetworkRequest request) throws RemoteException {
        String nickname = requireNick(request);
        ConnectionId id = pickConnection(nickname);
        dispatcher.submitAsync(id, nickname, request,
                msg -> sendError(id, msg));
    }

    @Override
    public void submitRoomRequest(RoomId roomId, NetworkRequest request) throws RemoteException {
        String nickname = requireNick(request);
        ConnectionId id = pickConnection(nickname);
        NetworkRequest scoped = (request.roomId() == null && roomId != null)
                ? new NetworkRequest(request.action(), request.nickname(), roomId, request.payload())
                : request;
        dispatcher.submitAsync(id, nickname, scoped,
                msg -> sendError(id, msg));
    }

    @Override
    public List<String> listOpenRoomIds() throws RemoteException {
        return lobbyService.listOpenRooms().stream()
                .map(r -> r.roomId().value())
                .toList();
    }

    @Override
    public void heartbeatPong(String nickname) throws RemoteException {
        heartbeatManager.recordPong(IdentityNormalizer.normalizeNickname(nickname));
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private void doUnregister(String nickname) {
        if (rmiConnections.remove(nickname) == null) return;
        // Multi-valued registry: propagate disconnect for every connection id
        // sharing this nickname, then unregister.
        connectionRegistry.getConnectionIds(nickname).forEach(id -> {
            lifecycle.onConnectionLost(id);
            connectionRegistry.unregister(id);
        });
        heartbeatManager.onClientUnregister(nickname);
    }

    /**
     * Picks a {@link ConnectionId} for the incoming RMI request — the
     * surface has no transport-level id, so we resolve by nickname.
     */
    private ConnectionId pickConnection(String nickname) throws RemoteException {
        return connectionRegistry.getConnectionIds(nickname).stream().findFirst()
                .orElseThrow(() -> new RemoteException("nickname not registered: " + nickname));
    }

    private void sendError(ConnectionId id, String message) {
        String msg = (message == null || message.isBlank()) ? "Server error" : message;
        String nickname = connectionRegistry.getNickname(id).orElse(null);
        connectionRegistry.getSink(id).ifPresent(sink ->
                sink.pushEvent(new NetworkEvent("ERROR", nickname, null, Map.of("message", msg))));
    }

    private static String requireNick(NetworkRequest request) throws RemoteException {
        if (request.nickname() == null || request.nickname().isBlank())
            throw new RemoteException("nickname is required");
        return request.nickname();
    }
}
