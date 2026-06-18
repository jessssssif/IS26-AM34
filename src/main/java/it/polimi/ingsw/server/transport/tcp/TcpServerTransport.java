package it.polimi.ingsw.server.transport.tcp;

import it.polimi.ingsw.server.middleware.ServerRequestRouter;
import it.polimi.ingsw.server.network.ConnectionLifecycleHandler;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.transport.ServerTransport;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import it.polimi.ingsw.shared.lobby.LobbyView;

/**
 * TCP transport. Pure I/O: accepts sockets, decodes line-delimited JSON
 * via {@link TcpMessageCodec}, forwards to {@link ServerRequestRouter}.
 * Routing/threading live in the dispatcher and its executor.
 *
 * <p>The first request with a nickname binds it to the connection in
 * {@link ServerConnectionRegistry}; subsequent requests must match
 * (case-insensitive via {@link IdentityNormalizer}).
 */
public class TcpServerTransport implements ServerTransport {

    private final ServerConnectionRegistry connectionRegistry;
    private final ServerRequestRouter dispatcher;
    private final TcpMessageCodec codec;
    private final ConnectionLifecycleHandler lifecycle;
    private final LobbyView lobbyView;

    private final Map<ConnectionId, TcpClientSession> sessions = new ConcurrentHashMap<>();
    private final AtomicLong connectionCounter = new AtomicLong(0);

    private volatile boolean running;
    private ServerSocket serverSocket;
    private Thread acceptThread;

    /**
     * @param connectionRegistry shared connection registry new sessions are
     *                            registered with
     * @param dispatcher          shared request router every decoded
     *                            request is forwarded to
     * @param codec               line-delimited JSON codec used to decode
     *                            incoming requests and encode outgoing events
     * @param lifecycle           connection-loss handler invoked by each
     *                            session's close hook before the connection
     *                            is removed from the registry
     * @param lobbyView           push surface used to send
     *                            {@code CONNECTION_READY} when a connection's
     *                            nickname is first bound
     * @throws NullPointerException if any argument is {@code null}
     */
    public TcpServerTransport(
            ServerConnectionRegistry connectionRegistry,
            ServerRequestRouter dispatcher,
            TcpMessageCodec codec,
            ConnectionLifecycleHandler lifecycle,
            LobbyView lobbyView
    ) {
        this.connectionRegistry = Objects.requireNonNull(connectionRegistry);
        this.dispatcher = Objects.requireNonNull(dispatcher);
        this.codec = Objects.requireNonNull(codec);
        this.lifecycle = Objects.requireNonNull(lifecycle);
        this.lobbyView = Objects.requireNonNull(lobbyView);
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────

    /**
     * Opens a {@link ServerSocket} on {@code port} and starts a daemon
     * accept thread running {@link #acceptLoop()}. Idempotent: if the
     * transport is already running, this is a no-op.
     *
     * @param port TCP port to listen on; must be positive
     * @throws IllegalArgumentException if {@code port <= 0}
     * @throws IllegalStateException if the socket cannot be opened
     */
    @Override
    public void start(int port) {
        if (port <= 0) throw new IllegalArgumentException("port must be positive");
        if (running) return;
        try {
            this.serverSocket = new ServerSocket(port);
            this.running = true;
            this.acceptThread = new Thread(this::acceptLoop, "tcp-accept");
            this.acceptThread.setDaemon(true);
            this.acceptThread.start();
            System.out.println("[TcpServerTransport] Listening on port " + port);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to start TCP transport", ex);
        }
    }

    /**
     * Stops accepting new connections, closes the listening socket,
     * unregisters (and closes) every currently-tracked session via
     * {@link #unregisterClient}, and waits briefly (up to 200ms) for the
     * accept thread to terminate. Safe to call even if {@link #start(int)}
     * was never called.
     */
    @Override
    public void stop() {
        running = false;
        if (serverSocket != null) {
            try { serverSocket.close(); } catch (IOException ignored) { /* expected on shutdown */ }
        }
        List.copyOf(sessions.keySet()).forEach(this::unregisterClient);
        if (acceptThread != null && Thread.currentThread() != acceptThread) {
            try { acceptThread.join(200); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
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

    /**
     * Removes {@code id} from the connection registry and, if a
     * {@link TcpClientSession} is still tracked for it, closes its socket.
     * Idempotent — safe to call for a connection that was already removed
     * (e.g. once from the close hook and once from {@link #stop()}).
     */
    @Override
    public void unregisterClient(ConnectionId id) {
        connectionRegistry.unregister(id);
        TcpClientSession session = sessions.remove(id);
        if (session != null) session.close();
    }

    // ── Accept loop ───────────────────────────────────────────────────────

    /**
     * Runs on the dedicated {@code tcp-accept} daemon thread until
     * {@link #stop()} is called or the server socket is closed. For each
     * accepted socket: allocates a {@link ConnectionId}, builds a
     * {@link TcpClientSession} wiring its line handler to
     * {@link #handleIncomingLine} and its close hook to first call
     * {@link ConnectionLifecycleHandler#onConnectionLost} and then
     * {@link #unregisterClient} (in that order — the lifecycle handler
     * still needs to read the nickname/room from the registry), registers
     * the session with no nickname yet (bound lazily on the first request,
     * see {@link #resolveNickname}), and starts its read loop.
     *
     * <p>{@link IOException}s from {@code accept()} are logged and ignored
     * while {@link #running} is {@code true} (this is how a closed
     * listening socket unwinds the loop on shutdown without being treated
     * as an error).
     */
    private void acceptLoop() {
        while (running && serverSocket != null) {
            try {
                Socket socket = serverSocket.accept();
                ConnectionId id = new ConnectionId("tcp-" + connectionCounter.incrementAndGet());
                TcpClientSession session = new TcpClientSession(
                        id, socket, codec,
                        rawLine -> handleIncomingLine(id, rawLine),
                        () -> {
                            // Order matters: lifecycle reads nickname/room
                            // FROM the registry, so propagate before
                            // removing the entry.
                            lifecycle.onConnectionLost(id);
                            unregisterClient(id);
                        });
                sessions.put(id, session);
                registerClient(id, null, session, TransportType.TCP);
                session.startReadLoop();
            } catch (IOException ex) {
                if (running) System.err.println("[TCP] Accept error: " + ex.getMessage());
            }
        }
    }

    /**
     * Decodes one line read from the socket into a {@link NetworkRequest}
     * and routes it to {@link #handleLobbyRequest} or
     * {@link #handleRoomRequest} based on
     * {@link ServerRequestRouter#isLobbyAction}.
     *
     * <p>Any exception — codec decode failure, missing/mismatched nickname
     * from {@link #resolveNickname}, etc. — is caught here, turned into an
     * {@code ERROR} event via {@link #sendError}, and swallowed: the read
     * loop keeps running for subsequent lines on this connection.
     */
    private void handleIncomingLine(ConnectionId id, String rawLine) {
        try {
            NetworkRequest request = codec.decodeRequest(rawLine);
            if (ServerRequestRouter.isLobbyAction(request.action())) {
                handleLobbyRequest(id, request);
            } else {
                handleRoomRequest(id, request.roomId(), request);
            }
        } catch (Exception ex) {
            sendError(id, ex.getMessage());
        }
    }

    // ── ServerTransport — dispatch ────────────────────────────────────────

    /**
     * Resolves the nickname, then submits the request to the shared
     * dispatcher's executor. Kept as part of the public API so the existing
     * unit tests can drive the transport synchronously without going
     * through the read loop.
     */
    @Override
    public void handleLobbyRequest(ConnectionId id, NetworkRequest request) {
        String nickname = resolveNickname(id, request.nickname());
        dispatcher.submitAsync(id, nickname, request,
                msg -> sendErrorTo(id, msg));
    }

    /**
     * Resolves the nickname, then submits the request to the shared
     * dispatcher's executor. The {@code roomId} parameter is not used for
     * routing here — it is already present on {@code request}'s envelope
     * from {@link TcpMessageCodec#decodeRequest}, and the dispatcher reads
     * it from there.
     */
    @Override
    @SuppressWarnings("unused") // roomId is kept on the envelope; routing is by nickname
    public void handleRoomRequest(ConnectionId id, RoomId roomId, NetworkRequest request) {
        String nickname = resolveNickname(id, request.nickname());
        dispatcher.submitAsync(id, nickname, request,
                msg -> sendErrorTo(id, msg));
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    /**
     * Resolves the canonical nickname for {@code id}, binding it on first
     * use.
     *
     * <p>If {@code id} has no nickname bound yet:
     * <ul>
     *   <li>{@code requested} must be non-blank, otherwise
     *       {@link IllegalArgumentException} ("Nickname required on first
     *       request") — the first request on a connection must carry a
     *       nickname.</li>
     *   <li>The normalised nickname must not already have an active
     *       connection, otherwise {@link IllegalArgumentException}
     *       ("Nickname already in use: ...").</li>
     *   <li>Otherwise the nickname is bound via
     *       {@link ServerConnectionRegistry#bindNickname}, and a
     *       {@code CONNECTION_READY} event is sent via
     *       {@link LobbyView#notifyConnectionReady}. As part of the FA4
     *       resilience contract: if this nickname has a "zombie room" from
     *       a previous connection (see
     *       {@link ServerConnectionRegistry#getZombieRoomFor}) and that
     *       room no longer exists, the zombie marker is cleared and the
     *       client is told its previous match ended; otherwise the zombie
     *       room id is included so the client may attempt to reconnect
     *       into it.</li>
     * </ul>
     *
     * <p>If {@code id} already has a bound nickname, a non-blank
     * {@code requested} value must match it (case-insensitively, via
     * {@link IdentityNormalizer#normalizeNickname}), otherwise
     * {@link IllegalArgumentException} ("Nickname mismatch") — a connection
     * cannot change identity mid-session.
     *
     * @param id        connection being resolved
     * @param requested nickname carried on the incoming request's envelope;
     *                  may be {@code null}/blank on requests after the first
     * @return the canonical (normalised) nickname bound to {@code id}
     * @throws IllegalArgumentException as described above
     */
    private String resolveNickname(ConnectionId id, String requested) {
        String registered = connectionRegistry.getNickname(id).orElse(null);
        if (registered == null) {
            if (requested == null || requested.isBlank())
                throw new IllegalArgumentException("Nickname required on first request");
            String norm = IdentityNormalizer.normalizeNickname(requested);
            if (!connectionRegistry.getConnectionIds(norm).isEmpty()) {
                throw new IllegalArgumentException("Nickname already in use: " + requested);
            }
            connectionRegistry.bindNickname(id, requested);
            // bindNickname normalises internally; read back the canonical form.
            norm = connectionRegistry.getNickname(id).orElseThrow();

            // FA4: signal readiness. Offer reconnection only if the previous
            // room still exists; otherwise the match has ended, so clear the
            // stale marker and let the player just enter the lobby.
            RoomId zombie = connectionRegistry.getZombieRoomFor(norm).orElse(null);
            boolean previousMatchEnded = false;
            if (zombie != null && lifecycle.roomNoLongerExists(zombie)) {
                connectionRegistry.clearZombieRoom(norm);
                zombie = null;
                previousMatchEnded = true;
            }
            lobbyView.notifyConnectionReady(norm, zombie, previousMatchEnded);

            return norm;
        }
        if (requested != null && !requested.isBlank()) {
            // Compare in canonical form so "Alice" and "alice" match.
            String normalised = IdentityNormalizer.normalizeNickname(requested);
            if (!registered.equals(normalised)) {
                throw new IllegalArgumentException("Nickname mismatch");
            }
        }
        return registered;
    }

    /**
     * Pushes an {@code ERROR} event for a decode/dispatch failure, defaulting
     * to {@code "Invalid request"} if {@code message} is {@code null} or
     * blank. Delegates to {@link #sendErrorTo}.
     */
    private void sendError(ConnectionId id, String message) {
        String msg = (message == null || message.isBlank()) ? "Invalid request" : message;
        sendErrorTo(id, msg);
    }

    /**
     * Pushes an ERROR event back to a specific connection. We address by
     * {@link ConnectionId} because a connection may not have a bound
     * nickname yet (e.g. a malformed first request), so the id is the
     * only reliable addressing key.
     */
    private void sendErrorTo(ConnectionId id, String message) {
        String msg = (message == null || message.isBlank()) ? "Server error" : message;
        String nickname = connectionRegistry.getNickname(id).orElse(null);
        connectionRegistry.getSink(id).ifPresentOrElse(
                sink -> sink.pushEvent(new NetworkResponse("ERROR", nickname, null, Map.of("message", msg))),
                () -> {
                    // Fallback for the very early phase of a connection where
                    // the nickname has not been bound yet — push directly via
                    // the session.
                    TcpClientSession session = sessions.get(id);
                    if (session != null) {
                        session.pushEvent(new NetworkResponse("ERROR", null, null, Map.of("message", msg)));
                    }
                });
    }
}
