package it.polimi.ingsw.server.transport.tcp;

import it.polimi.ingsw.server.middleware.ServerRequestDispatcher;
import it.polimi.ingsw.server.network.ConnectionLifecycleHandler;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.transport.ServerTransport;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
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

/**
 * TCP transport for {@link ServerTransport}.
 * <p>
 * <p>Pure I/O layer: accepts socket connections, decodes line-delimited JSON
 * envelopes via {@link TcpMessageCodec}, classifies the action via
 * {@link ServerRequestDispatcher#isLobbyAction(String)} and forwards every
 * request to the shared {@link ServerRequestDispatcher}. All payload
 * coercion, action routing, validation and threading live in the dispatcher
 * and its {@link it.polimi.ingsw.server.middleware.ServerExecutor executor},
 * so the read loop never blocks on game logic.
 * <p>
 * <h3>Nickname binding</h3>
 * The first request that carries a nickname binds it to the connection in
 * the {@link ServerConnectionRegistry}. Subsequent requests must either
 * omit the nickname or repeat the registered one (case-insensitive thanks
 * to {@link IdentityNormalizer}); a mismatch is rejected.
 */
public class TcpServerTransport implements ServerTransport {

    private final ServerConnectionRegistry connectionRegistry;
    private final ServerRequestDispatcher dispatcher;
    private final TcpMessageCodec codec;
    private final ConnectionLifecycleHandler lifecycle;
    private final it.polimi.ingsw.shared.lobby.LobbyView lobbyView;

    private final Map<ConnectionId, TcpClientSession> sessions = new ConcurrentHashMap<>();
    private final AtomicLong connectionCounter = new AtomicLong(0);

    private volatile boolean running;
    private ServerSocket serverSocket;
    private Thread acceptThread;

    public TcpServerTransport(
            ServerConnectionRegistry connectionRegistry,
            ServerRequestDispatcher dispatcher,
            TcpMessageCodec codec,
            ConnectionLifecycleHandler lifecycle,
            it.polimi.ingsw.shared.lobby.LobbyView lobbyView
    ) {
        this.connectionRegistry = Objects.requireNonNull(connectionRegistry);
        this.dispatcher = Objects.requireNonNull(dispatcher);
        this.codec = Objects.requireNonNull(codec);
        this.lifecycle = Objects.requireNonNull(lifecycle);
        this.lobbyView = Objects.requireNonNull(lobbyView);
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────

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

    @Override
    public void registerClient(ConnectionId id, String nickname,
                               ClientEventSink sink, TransportType type) {
        connectionRegistry.register(id, nickname, sink, type);
    }

    @Override
    public void unregisterClient(ConnectionId id) {
        connectionRegistry.unregister(id);
        TcpClientSession session = sessions.remove(id);
        if (session != null) session.close();
    }

    // ── Accept loop ───────────────────────────────────────────────────────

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

    private void handleIncomingLine(ConnectionId id, String rawLine) {
        try {
            NetworkRequest request = codec.decodeRequest(rawLine);
            if (ServerRequestDispatcher.isLobbyAction(request.action())) {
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

    @Override
    @SuppressWarnings("unused") // roomId is kept on the envelope; routing is by nickname
    public void handleRoomRequest(ConnectionId id, RoomId roomId, NetworkRequest request) {
        String nickname = resolveNickname(id, request.nickname());
        dispatcher.submitAsync(id, nickname, request,
                msg -> sendErrorTo(id, msg));
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private String resolveNickname(ConnectionId id, String requested) {
        String registered = connectionRegistry.getNickname(id).orElse(null);
        if (registered == null) {
            if (requested == null || requested.isBlank())
                throw new IllegalArgumentException("Nickname required on first request");
            connectionRegistry.bindNickname(id, requested);
            // bindNickname normalises internally; read back the canonical form.
            String norm = connectionRegistry.getNickname(id).orElseThrow();
            
            // FA4: notify that connection is ready and provide zombie info if any
            RoomId zombie = connectionRegistry.getZombieRoomFor(norm).orElse(null);
            lobbyView.notifyConnectionReady(norm, zombie);
            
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

    private void sendError(ConnectionId id, String message) {
        String msg = (message == null || message.isBlank()) ? "Invalid request" : message;
        sendErrorTo(id, msg);
    }

    /**
     * Pushes an ERROR event back to a specific connection. We address by
     * {@link ConnectionId}, never by nickname: the same nickname can be in
     * use by multiple connections (in different rooms) so the nickname is
     * not a unique addressing key for the lobby flow.
     */
    private void sendErrorTo(ConnectionId id, String message) {
        String msg = (message == null || message.isBlank()) ? "Server error" : message;
        String nickname = connectionRegistry.getNickname(id).orElse(null);
        connectionRegistry.getSink(id).ifPresentOrElse(
                sink -> sink.pushEvent(new NetworkEvent("ERROR", nickname, null, Map.of("message", msg))),
                () -> {
                    // Fallback for the very early phase of a connection where
                    // the nickname has not been bound yet — push directly via
                    // the session.
                    TcpClientSession session = sessions.get(id);
                    if (session != null) {
                        session.pushEvent(new NetworkEvent("ERROR", null, null, Map.of("message", msg)));
                    }
                });
    }
}
