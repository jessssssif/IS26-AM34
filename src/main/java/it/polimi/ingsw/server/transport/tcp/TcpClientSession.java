package it.polimi.ingsw.server.transport.tcp;

import it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec;
import it.polimi.ingsw.shared.transport.HeartbeatPolicy;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.game.utility.ConfigLoader;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Server-side TCP session managing one connected client.
 * <h3>Thread safety</h3>
 * {@link #pushEvent} is {@code synchronized}: the game thread (notifications)
 * and the heartbeat thread (PING) may call it concurrently without corrupting
 * the output stream.
 * {@code lastPongTime} is an {@link AtomicLong} so the read thread can update
 * it while the heartbeat reads it without a lock.
 * <h3>Heartbeat</h3>
 * A PING event is sent at the {@code hb.ping.ms} interval (configured
 * in {@code config.properties}).
 * If no PONG arrives within {@code hb.timeout.ms} the session is closed.
 * The client must respond with {@code {"action":"PONG"}} upon receiving PING;
 * that reply is intercepted in the read loop and never forwarded to the dispatcher.
 * <h3>Exception handling</h3>
 * The incoming-line consumer is wrapped in a try-catch so that a runtime
 * exception thrown by the dispatcher does not crash the read loop.
 * Instead, an ERROR event is sent back to the client and reading continues.
 * This ensures that a bad command from one client cannot kill the session.
 */
public class TcpClientSession implements ClientEventSink {

    private static final long PING_INTERVAL_MS =
            ConfigLoader.getLong("hb.ping.ms", 15_000);
    private static final long PONG_TIMEOUT_MS =
            ConfigLoader.getLong("hb.timeout.ms", 30_000);

    private final ConnectionId connectionId;
    private final TcpMessageCodec codec;
    private final Socket socket;
    private final BufferedReader input;
    private final PrintWriter output;
    private final Consumer<String> incomingLineConsumer;
    private final Runnable closeHook;

    private Thread readThread;
    private volatile boolean running;
    private final AtomicBoolean closeHookFired = new AtomicBoolean(false);

    private final AtomicLong lastPongTime = new AtomicLong(System.currentTimeMillis());
    private ScheduledFuture<?> heartbeatTask;
    private final ScheduledExecutorService scheduler =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "hb-" + hashCode());
                t.setDaemon(true);
                return t;
            });

    // ── Constructors ───────────────────────────────────────────────────────

    /** Minimal constructor for unit tests (no real socket). */
    public TcpClientSession(ConnectionId connectionId, TcpMessageCodec codec) {
        this(connectionId, null, codec, null, null);
    }

    /** Full production constructor. */
    public TcpClientSession(
            ConnectionId connectionId,
            Socket socket,
            TcpMessageCodec codec,
            Consumer<String> incomingLineConsumer,
            Runnable closeHook
    ) {
        this.connectionId = Objects.requireNonNull(connectionId, "connectionId cannot be null");
        this.codec = Objects.requireNonNull(codec, "codec cannot be null");
        this.socket = socket;
        this.incomingLineConsumer = incomingLineConsumer;
        this.closeHook = closeHook;
        try {
            this.input = socket == null ? null
                    : new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            this.output = socket == null ? null
                    : new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to open TCP session streams", ex);
        }
    }

    @SuppressWarnings("unused") // public API — used for diagnostics/routing
    public ConnectionId getConnectionId() { return connectionId; }
    // ── Read loop ──────────────────────────────────────────────────────────

    public void startReadLoop() {
        if (input == null || incomingLineConsumer == null || readThread != null) return;
        running = true;
        startHeartbeat();
        readThread = new Thread(this::runLoop, "tcp-session-" + connectionId.value());
        readThread.setDaemon(true);
        readThread.start();
    }

    private void runLoop() {
        try {
            String line;
            while (running && (line = input.readLine()) != null) {
                // Intercept PONG before passing to the dispatcher.
                if (line.contains("\"action\":\"PONG\"") || line.contains("\"command\":\"PONG\"")) {
                    lastPongTime.set(System.currentTimeMillis());
                    continue;
                }
                // Wrap the consumer call so a dispatcher exception does not kill the loop.
                // The error is forwarded to the client as an ERROR event instead.
                try {
                    incomingLineConsumer.accept(line);
                } catch (Exception dispatchEx) {
                    System.err.println("[TcpClientSession] Dispatch error for "
                            + connectionId.value() + ": " + dispatchEx.getMessage());
                    pushEvent(new NetworkEvent("ERROR", null, null,
                            Map.of("message", "Server error: " + dispatchEx.getMessage())));
                }
            }
        } catch (IOException ignored) {
            // Normal on socket close or client disconnect.
        } finally {
            close();
            fireCloseHook();
        }
    }

    // ── Heartbeat ──────────────────────────────────────────────────────────

    private void startHeartbeat() {
        if (!HeartbeatPolicy.isEnabled()) {
            System.err.println("[Heartbeat] Disabled for " + connectionId.value()
                    + " (hb.enabled=false in config.properties)");
            return;
        }
        heartbeatTask = scheduler.scheduleAtFixedRate(() -> {
            if (System.currentTimeMillis() - lastPongTime.get() > PONG_TIMEOUT_MS) {
                System.err.println("[Heartbeat] Timeout for " + connectionId.value());
                close();
                fireCloseHook();
            } else {
                pushEvent(new NetworkEvent("PING", null, null, Map.of()));
            }
        }, PING_INTERVAL_MS, PING_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    // ── ClientEventSink ────────────────────────────────────────────────────

    /**
     * Sends an event to the client.
     * Synchronised so that the game thread and the heartbeat thread cannot
     * interleave writes on the output stream.
     */
    @Override
    public synchronized void pushEvent(NetworkEvent event) {
        if (output == null || !running) return;
        output.println(codec.encodeEvent(event));
    }

    // ── Lifecycle ──────────────────────────────────────────────────────────

    private void fireCloseHook() {
        if (closeHook != null && closeHookFired.compareAndSet(false, true)) {
            closeHook.run();
        }
    }

    public void close() {
        if (!running) return;
        running = false;
        if (heartbeatTask != null) heartbeatTask.cancel(false);
        scheduler.shutdown();
        if (socket != null) { try { socket.close(); } catch (IOException ignored) {} }
    }
}