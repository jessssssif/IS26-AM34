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
 *
 * <p>Unlike the TCP transport, RMI is callback-based: the client's
 * {@link RemoteClientCallback} stub is registered once
 * ({@link #registerClient(String, RemoteClientCallback)}) and reused for
 * every subsequent push; incoming requests
 * ({@link #submitLobbyRequest}/{@link #submitRoomRequest}) carry no
 * transport-level {@link ConnectionId}, so the nickname is resolved back to
 * a {@code ConnectionId} via {@link #pickConnection}. Both
 * {@code submit*Request} methods normalise the request's nickname through
 * {@link IdentityNormalizer#normalizeNickname} before dispatch, because
 * {@code ServerRequestRouter}'s {@code dispatchLobby}/{@code dispatchRoom}
 * compare it directly against the canonical (lower-case) nicknames stored
 * in {@code GameRoomContext}/{@code ServerConnectionRegistry} — see the
 * inline comments on those two methods.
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

    /**
     * Constructs and exports the remote object (via the
     * {@link UnicastRemoteObject} superclass constructor). Exporting
     * happens here, before {@link #start(int)} is called — so
     * {@code java.rmi.server.hostname} must already be set on the system
     * properties by the caller (see {@code ServerMain}).
     *
     * @param connectionRegistry shared connection registry
     * @param dispatcher         shared request router every decoded request is forwarded to
     * @param lobbyService       used to answer {@link #listOpenRoomIds()} and to
     *                           resolve zombie-room state on (re)registration
     * @param lifecycle          connection-loss handler invoked on heartbeat timeout
     *                           or explicit {@link #unregisterClient(String)}
     * @param lobbyView          push surface used to send {@code CONNECTION_READY}
     *                           on successful registration
     * @throws RemoteException if exporting the object fails
     */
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

    /**
     * Creates (or replaces) the RMI registry on {@code registryPort} and
     * binds this transport under {@code "MesosServer"}, making
     * {@link RemoteServerApi} callable by clients.
     *
     * @param registryPort port to create the RMI registry on
     * @throws IllegalStateException if the registry cannot be created or
     *                                the binding fails
     */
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

    /**
     * Shuts the transport down: unregisters every tracked RMI client
     * (running each through {@link #doUnregister}, which in turn invokes
     * {@link ConnectionLifecycleHandler#onConnectionLost}), unbinds the
     * registry entry on a best-effort basis, and stops the heartbeat
     * scheduler. Safe to call even if {@link #start(int)} was never called
     * (the registry-unbind step is skipped).
     */
    @Override
    public void stop() {
        rmiConnections.keySet().forEach(this::doUnregister);
        if (rmiRegistry != null) {
            try { rmiRegistry.unbind(bindingName); } catch (Exception ignored) { /* best-effort */ }
        }
        heartbeatManager.shutdown();
    }

    /**
     * Registers a connection with the shared {@link ServerConnectionRegistry}.
     * Delegates directly; present to satisfy {@link ServerTransport}.
     */
    @Override
    public void registerClient(ConnectionId id, String nickname,
                               ClientEventSink sink, TransportType type) {
        connectionRegistry.register(id, nickname, sink, type);
    }

    /** Removes a connection from the shared {@link ServerConnectionRegistry}. */
    @Override public void unregisterClient(ConnectionId id) { connectionRegistry.unregister(id); }

    /**
     * Forwards a lobby-scoped request to {@link ServerRequestRouter},
     * resolving the connection's bound nickname from the registry.
     *
     * @throws java.util.NoSuchElementException if {@code id} has no nickname
     *         bound yet (programming error for this entry point — RMI
     *         requests go through {@link #submitLobbyRequest} instead,
     *         which resolves by nickname)
     */
    @Override
    public void handleLobbyRequest(ConnectionId id, NetworkRequest request) {
        String nickname = connectionRegistry.getNickname(id).orElseThrow();
        dispatcher.submitAsync(id, nickname, request,
                msg -> sendError(id, msg));
    }

    /**
     * Forwards a room-scoped request to {@link ServerRequestRouter}. If
     * {@code request} does not already carry a {@code roomId}, it is
     * rebuilt with {@code roomId} set so the dispatcher and downstream
     * controllers see a fully-scoped envelope.
     */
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

    /**
     * Registers a new RMI client: normalises {@code nickname}, rejects the
     * call if that nickname already has an active connection, allocates a
     * synthetic {@link ConnectionId}, wraps {@code callback} in a
     * {@link ClientEventSink}, registers it with the connection registry
     * and the heartbeat manager, and finally sends a
     * {@code CONNECTION_READY} event back to the new client.
     *
     * <p>The {@code CONNECTION_READY} payload also reports any "zombie"
     * room the nickname was previously bound to
     * ({@link ServerConnectionRegistry#getZombieRoomFor}): if that room no
     * longer exists ({@link ConnectionLifecycleHandler#roomNoLongerExists}),
     * the zombie binding is cleared and the client is told the previous
     * match ended; otherwise the zombie room id is passed through so the
     * client can attempt to reconnect into it.
     *
     * <p>Pushes from the resulting sink to {@code callback} that throw
     * {@link RemoteException} are logged and swallowed, not propagated —
     * see the inline comment on the sink lambda for why a single failed
     * push must not tear the connection down.
     *
     * @throws RemoteException if {@code nickname} (normalised) is already
     *                          registered, or if the registry rejects the
     *                          registration
     */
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

    /**
     * Explicit client disconnect: normalises {@code nickname} and delegates
     * to {@link #doUnregister}. Idempotent — calling this for a nickname
     * that is not currently registered is a silent no-op.
     */
    @Override
    public void unregisterClient(String nickname) throws RemoteException {
        doUnregister(IdentityNormalizer.normalizeNickname(nickname));
    }

    /**
     * Dispatches a lobby-scoped request (no {@code roomId}) from an RMI
     * client.
     *
     * @throws RemoteException if {@code request} has no nickname
     *         ({@link #requireNick}), or if the (normalised) nickname has
     *         no registered connection ({@link #pickConnection})
     */
    @Override
    public void submitLobbyRequest(NetworkRequest request) throws RemoteException {
        // Normalise before dispatch: dispatchRoom/dispatchLobby pass this
        // nickname straight to the controller/lobby APIs, which compare
        // against the canonical (lower-case) nicknames stored in
        // GameRoomContext/ServerConnectionRegistry.
        String nickname = IdentityNormalizer.normalizeNickname(requireNick(request));
        ConnectionId id = pickConnection(nickname);
        dispatcher.submitAsync(id, nickname, request,
                msg -> sendError(id, msg));
    }

    /**
     * Dispatches a room-scoped request from an RMI client. If
     * {@code request} does not already carry a {@code roomId}, it is
     * rebuilt with {@code roomId} set before dispatch.
     *
     * @throws RemoteException if {@code request} has no nickname
     *         ({@link #requireNick}), or if the (normalised) nickname has
     *         no registered connection ({@link #pickConnection})
     */
    @Override
    public void submitRoomRequest(RoomId roomId, NetworkRequest request) throws RemoteException {
        // See submitLobbyRequest: normalise so the dispatched nickname
        // matches the canonical form used for room/player lookups.
        String nickname = IdentityNormalizer.normalizeNickname(requireNick(request));
        ConnectionId id = pickConnection(nickname);
        NetworkRequest scoped = (request.roomId() == null && roomId != null)
                ? new NetworkRequest(request.action(), request.nickname(), roomId, request.payload())
                : request;
        dispatcher.submitAsync(id, nickname, scoped,
                msg -> sendError(id, msg));
    }

    /**
     * @return the room ids of every currently joinable room, as reported by
     *         {@code LobbyService.listOpenRooms()}
     */
    @Override
    public List<String> listOpenRoomIds() throws RemoteException {
        return lobbyService.listOpenRooms().stream()
                .map(r -> r.roomId().value())
                .toList();
    }

    /**
     * Records a heartbeat PONG from {@code nickname} (normalised), keeping
     * the {@link RmiHeartbeatManager} from treating this client as timed
     * out.
     */
    @Override
    public void heartbeatPong(String nickname) throws RemoteException {
        heartbeatManager.recordPong(IdentityNormalizer.normalizeNickname(nickname));
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    /**
     * Tears down every connection registered under {@code nickname}: if the
     * nickname has no tracked callback, this is a no-op (idempotent);
     * otherwise, for each {@link ConnectionId} sharing this nickname (the
     * registry is multi-valued — see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;6.2), invokes
     * {@link ConnectionLifecycleHandler#onConnectionLost} and then
     * unregisters the connection, and finally tells the heartbeat manager
     * to stop tracking this nickname. {@code onConnectionLost} is called
     * BEFORE {@code unregister}, matching the contract described in
     * &sect;8.1 of the architecture doc.
     */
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
     *
     * @param nickname normalised nickname to resolve
     * @return the first registered connection id for {@code nickname}
     * @throws RemoteException if {@code nickname} has no registered connection
     */
    private ConnectionId pickConnection(String nickname) throws RemoteException {
        return connectionRegistry.getConnectionIds(nickname).stream().findFirst()
                .orElseThrow(() -> new RemoteException("nickname not registered: " + nickname));
    }

    /**
     * Pushes an {@code ERROR} event to {@code id}'s sink, if one is still
     * registered. Used as the {@code errorSink} callback passed to
     * {@code dispatcher.submitAsync}. Falls back to {@code "Server error"}
     * if {@code message} is {@code null} or blank, so the client never
     * receives an empty error payload.
     */
    private void sendError(ConnectionId id, String message) {
        String msg = (message == null || message.isBlank()) ? "Server error" : message;
        String nickname = connectionRegistry.getNickname(id).orElse(null);
        connectionRegistry.getSink(id).ifPresent(sink ->
                sink.pushEvent(new NetworkEvent("ERROR", nickname, null, Map.of("message", msg))));
    }

    /**
     * @return {@code request.nickname()}
     * @throws RemoteException if the nickname is {@code null} or blank —
     *         every RMI entry point requires a nickname to resolve the
     *         calling connection
     */
    private static String requireNick(NetworkRequest request) throws RemoteException {
        if (request.nickname() == null || request.nickname().isBlank())
            throw new RemoteException("nickname is required");
        return request.nickname();
    }
}
