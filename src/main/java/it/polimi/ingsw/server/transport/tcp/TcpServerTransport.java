package it.polimi.ingsw.server.transport.tcp;

import it.polimi.ingsw.server.middleware.ServerRequestRouter;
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
