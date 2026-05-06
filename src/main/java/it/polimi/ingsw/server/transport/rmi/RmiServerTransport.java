package it.polimi.ingsw.server.transport.rmi;

import it.polimi.ingsw.server.middleware.ServerRequestDispatcher;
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
 * RMI transport for {@link ServerTransport} and {@link RemoteServerApi}.
 * <p>
 * <p>Like its TCP sibling, this class is a <strong>pure transport</strong>:
 * it exposes the {@link RemoteServerApi} surface to clients, manages the
 * RMI registry binding, tracks per-nickname callback stubs, runs the
 * heartbeat scheduler, and forwards every incoming request to the shared
 * {@link ServerRequestDispatcher}. Action routing, payload coercion and
 * threading live exclusively in the dispatcher and its
 * {@link it.polimi.ingsw.server.middleware.ServerExecutor executor}.
 * <p>
 * <h3>Cross-machine connectivity</h3>
 * This class extends {@link UnicastRemoteObject}, which exports itself as a
 * remote object at construction time. The JVM embeds the server's
 * advertised IP inside the stubs it sends to clients; that IP is controlled
 * by the {@code java.rmi.server.hostname} system property and must
 * therefore be set to the server's LAN/public IP <em>before</em>
 * {@link #start(int)} is called. {@code ServerMain} handles the auto-detect.
 */
public class RmiServerTransport extends UnicastRemoteObject
        implements ServerTransport, RemoteServerApi {

    private final ServerConnectionRegistry connectionRegistry;
    private final ServerRequestDispatcher dispatcher;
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
            ServerRequestDispatcher dispatcher,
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
        // ConnectionId must be unique per registration. Two RMI clients
        // logging in with the same nickname (across different rooms)
        // each get their own connection id via the nano-time suffix.
        ConnectionId id = new ConnectionId("rmi-" + nickname + "-" + System.nanoTime());
        ClientEventSink sink = event -> {
            try {
                callback.onServerEvent(event);
            } catch (RemoteException ex) {
                System.err.println("[RMI] Push failed for " + nickname + ": " + ex.getMessage());
                doUnregister(nickname);
            }
        };
        rmiConnections.put(nickname, callback);
        registerClient(id, nickname, sink, TransportType.RMI);
        heartbeatManager.onClientRegister(nickname);

        // FA4: notify that connection is ready and provide zombie info if any
        String norm = IdentityNormalizer.normalizeNickname(nickname);
        RoomId zombie = connectionRegistry.getZombieRoomFor(norm).orElse(null);
        lobbyView.notifyConnectionReady(norm, zombie);
    }

    @Override
    public void unregisterClient(String nickname) throws RemoteException {
        doUnregister(nickname);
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
        heartbeatManager.recordPong(nickname);
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private void doUnregister(String nickname) {
        // Remove the nickname only once.
        if (rmiConnections.remove(nickname) == null) return;
        // With the multi-valued registry, more than one ConnectionId can
        // share a nickname. Per-connection: propagate disconnect to the
        // lobby/match BEFORE removing the registry entry, then unregister.
        connectionRegistry.getConnectionIds(nickname).forEach(id -> {
            lifecycle.onConnectionLost(id);
            connectionRegistry.unregister(id);
        });
        heartbeatManager.onClientUnregister(nickname);
    }

    /**
     * Picks the {@link ConnectionId} the RMI surface should attribute the
     * incoming request to. Since the RMI method has no transport-level
     * connection identifier, we resolve through the registry by nickname:
     * any of the open connections is fine, as the dispatcher uses the id
     * only to address responses (e.g. ROOM_LIST) and for room binding.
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
