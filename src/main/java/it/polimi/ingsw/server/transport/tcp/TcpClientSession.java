package it.polimi.ingsw.server.transport.tcp;

import it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec;
import it.polimi.ingsw.shared.transport.HeartbeatPolicy;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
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
 * Server-side TCP session for one client.
 *
 * <p>{@link #pushEvent} is {@code synchronized} (game thread + heartbeat
 * thread may race on the output stream). Heartbeat: PING every
 * {@code hb.ping.ms}; session closed if no PONG within {@code hb.timeout.ms}.
 *
 * <p>Dispatcher exceptions are caught, surfaced as an ERROR event, and
 * the read loop keeps running.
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

    /**
     * Minimal constructor for unit tests (no real socket): {@link #input}
     * and {@link #output} stay {@code null}, so {@link #startReadLoop()} is
     * a no-op and {@link #pushEvent} silently drops events.
     */
    public TcpClientSession(ConnectionId connectionId, TcpMessageCodec codec) {
        this(connectionId, null, codec, null, null);
    }

    /**
     * Full production constructor: wraps {@code socket}'s streams in a
     * UTF-8 {@link BufferedReader}/{@link PrintWriter} pair.
     *
     * @param connectionId          id this session is registered under
     * @param socket                the accepted client socket, or
     *                              {@code null} for the test constructor
     * @param codec                 codec used to decode incoming lines
     *                              (handled by {@code incomingLineConsumer})
     *                              and encode outgoing {@link NetworkResponse}s
     * @param incomingLineConsumer  invoked with each non-heartbeat line read
     *                              from the socket; {@code null} disables
     *                              {@link #startReadLoop()}
     * @param closeHook             invoked exactly once when the session
     *                              closes (read-loop exit or heartbeat
     *                              timeout) — wired by
     *                              {@link TcpServerTransport} to call
     *                              {@code ConnectionLifecycleHandler.onConnectionLost}
     *                              before unregistering the connection
     * @throws NullPointerException if {@code connectionId} or {@code codec}
     *                               is {@code null}
     * @throws IllegalStateException if {@code socket}'s streams cannot be opened
     */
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

    /** @return the {@link ConnectionId} this session was registered under */
    @SuppressWarnings("unused") // public API — used for diagnostics/routing
    public ConnectionId getConnectionId() { return connectionId; }
    // ── Read loop ──────────────────────────────────────────────────────────

    /**
     * Starts the heartbeat (if enabled) and a dedicated daemon thread
     * running {@link #runLoop()}. No-op if this session was built with the
     * test constructor (no {@link #input}/{@code incomingLineConsumer}), or
     * if the read loop was already started.
     */
    public void startReadLoop() {
        if (input == null || incomingLineConsumer == null || readThread != null) return;
        running = true;
        startHeartbeat();
        readThread = new Thread(this::runLoop, "tcp-session-" + connectionId.value());
        readThread.setDaemon(true);
        readThread.start();
    }

    /**
     * Reads lines from the socket until {@link #running} becomes
     * {@code false} or the stream is exhausted (client disconnected).
     *
     * <p>Lines that look like a heartbeat PONG (containing
     * {@code "action":"PONG"} or {@code "command":"PONG"}) are intercepted
     * here — they only update {@link #lastPongTime} and are never passed to
     * {@code incomingLineConsumer}. All other lines are handed to
     * {@code incomingLineConsumer}; if that throws, the exception is logged
     * and turned into an {@code ERROR} event back to the client via
     * {@link #pushEvent} — the read loop itself keeps running so one bad
     * request does not kill the connection.
     *
     * <p>On exit (normal EOF, {@link IOException}, or {@link #running} flag
     * cleared), always calls {@link #close()} and {@link #fireCloseHook()},
     * in that order.
     */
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
                    pushEvent(new NetworkResponse("ERROR", null, null,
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

    /**
     * Schedules a repeating task on {@link #scheduler}, firing every
     * {@link #PING_INTERVAL_MS} (default 15s, from {@code hb.ping.ms}).
     * Each tick either sends a {@code PING} event, or — if no {@code PONG}
     * has been seen for more than {@link #PONG_TIMEOUT_MS} (default 30s,
     * from {@code hb.timeout.ms}) — treats the connection as dead: closes
     * the session and fires the close hook, which propagates to
     * {@code ConnectionLifecycleHandler.onConnectionLost}.
     *
     * <p>If {@link HeartbeatPolicy#isEnabled()} is {@code false} (e.g.
     * {@code hb.enabled=false}, typically set in tests), this is a no-op —
     * the session never times out on its own.
     */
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
                pushEvent(new NetworkResponse("PING", null, null, Map.of()));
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
    public synchronized void pushEvent(NetworkResponse event) {
        if (output == null || !running) return;
        output.println(codec.encodeEvent(event));
    }

    // ── Lifecycle ──────────────────────────────────────────────────────────

    /**
     * Runs {@link #closeHook} exactly once, guarded by
     * {@link #closeHookFired}. Both {@link #runLoop()} (on EOF/error) and
     * {@link #startHeartbeat()} (on PONG timeout) can reach this; the
     * {@link AtomicBoolean} guard ensures
     * {@code ConnectionLifecycleHandler.onConnectionLost} is invoked only
     * once per session even if both paths fire.
     */
    private void fireCloseHook() {
        if (closeHook != null && closeHookFired.compareAndSet(false, true)) {
            closeHook.run();
        }
    }

    /**
     * Stops the session: clears {@link #running} (so {@link #pushEvent} and
     * the read loop stop), cancels the heartbeat task, shuts down the
     * heartbeat scheduler, and closes the socket. Idempotent — a second
     * call is a no-op because {@link #running} is already {@code false}.
     * Does not itself invoke {@link #closeHook}; callers that need the hook
     * also call {@link #fireCloseHook()}.
     */
    public void close() {
        if (!running) return;
        running = false;
        if (heartbeatTask != null) heartbeatTask.cancel(false);
        scheduler.shutdown();
        if (socket != null) { try { socket.close(); } catch (IOException ignored) {} }
    }
}