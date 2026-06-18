package it.polimi.ingsw.client.transport.tcp;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.client.transport.ClientTransport;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.Action;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ConnectException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * TCP implementation of the client transport: opens a {@link Socket} to the
 * server, runs a background line-based read loop, and encodes/decodes
 * envelopes via {@link TcpMessageCodec}.
 *
 * <p>{@link #connect} performs an explicit handshake (see
 * {@code client.transport.tcp} package Javadoc): it sends a
 * {@code LIST_OPEN_ROOMS} request immediately after opening the socket and
 * blocks (up to {@link #HANDSHAKE_TIMEOUT_MS}) for the server's
 * {@code CONNECTION_READY} (accept) or {@code ERROR} (refuse, e.g. duplicate
 * nickname) verdict — so
 * this transport's {@code connect} contract mirrors
 * {@link it.polimi.ingsw.client.transport.rmi.RmiClientTransport#connect}'s
 * synchronous success/failure report.
 */
public class TcpClientTransport implements ClientTransport {

    private final TcpMessageCodec codec;
    private Socket socket;
    private BufferedReader input;
    private PrintWriter output;
    private Thread readThread;
    private volatile boolean running;
    private volatile ClientEventSink eventSink;
    private volatile String nickname;
    private volatile CountDownLatch handshakeLatch;
    private volatile boolean handshakeAccepted;
    private volatile boolean handshakeConnectionLost;

    /** Max wait for the server's accept/refuse verdict during connect. */
    private static final long HANDSHAKE_TIMEOUT_MS = 5_000;

    /**
     * @param codec the codec used to encode outbound requests and decode
     *              inbound events (must not be {@code null})
     */
    public TcpClientTransport(TcpMessageCodec codec) {
        this.codec = Objects.requireNonNull(codec, "codec cannot be null");
    }

    /**
     * Opens a socket to {@code host:port}, normalises {@code nickname} via
     * {@link IdentityNormalizer#normalizeNickname(String)}, starts the
     * background read loop, and performs the handshake described in the
     * class Javadoc: sends a {@code LIST_OPEN_ROOMS} request and waits for
     * {@code CONNECTION_READY} or {@code ERROR}.
     *
     * @param host     server hostname or IP
     * @param port     server TCP port
     * @param nickname desired nickname (normalised before use)
     * @return {@code true} if the server accepted the connection
     *         ({@code CONNECTION_READY}); {@code false} if it was refused
     *         (e.g. duplicate nickname) — in both failure cases the
     *         transport is disconnected before returning
     * @throws IllegalArgumentException if {@code host}/{@code nickname} are
     *                                   blank or {@code port} is not positive
     * @throws IllegalStateException    if already connected, the server is
     *                                   unreachable, the handshake times out /
     *                                   is interrupted, or the connection is
     *                                   closed before the handshake completes
     */
    @Override
    public boolean connect(String host, int port, String nickname) {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("host cannot be blank");
        }
        if (port <= 0) {
            throw new IllegalArgumentException("port must be positive");
        }
        if (nickname == null || nickname.isBlank()) {
            throw new IllegalArgumentException("nickname cannot be blank");
        }
        if (running) {
            throw new IllegalStateException("TCP client is already connected");
        }
        String norm = IdentityNormalizer.normalizeNickname(nickname);
        try {
            this.socket = new Socket(host, port);
            this.input = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)
            );
            this.output = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
            this.nickname = norm;
            this.handshakeAccepted = false;
            this.handshakeConnectionLost = false;
            this.handshakeLatch = new CountDownLatch(1);
            this.running = true;
            this.readThread = new Thread(this::runReadLoop, "tcp-client-read-loop");
            this.readThread.setDaemon(true);
            this.readThread.start();
        } catch (ConnectException ex) {
            disconnect();
            throw new IllegalStateException("Cannot reach TCP server at " + host + ":" + port
                    + " _ make sure the server is running.", ex);
        } catch (IOException ex) {
            disconnect();
            throw new IllegalStateException("Unable to connect TCP client", ex);
        }

        // The first lobby request triggers server-side nickname acceptance;
        // wait for the CONNECTION_READY / error verdict so connect mirrors RMI.
        sendRequest(new NetworkRequest(Action.LIST_OPEN_ROOMS.name(), norm, null, Map.of()));
        try {
            if (!handshakeLatch.await(HANDSHAKE_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                disconnect();
                throw new IllegalStateException("No response from TCP server during handshake");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            disconnect();
            throw new IllegalStateException("Interrupted during TCP handshake", ex);
        } finally {
            handshakeLatch = null;
        }
        if (handshakeConnectionLost) {
            disconnect();
            throw new IllegalStateException("Connection closed during TCP handshake");
        }
        if (!handshakeAccepted) {
            disconnect();
        }
        return handshakeAccepted;
    }

    /**
     * Stops the read loop, closes the socket, and clears all connection
     * state. Joins the read thread briefly (200ms) if called from another
     * thread, so the socket is fully released before returning. Idempotent
     * and safe to call even if {@link #connect} never succeeded.
     */
    @Override
    public void disconnect() {
        running = false;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // noop
            }
        }
        if (readThread != null && Thread.currentThread() != readThread) {
            try {
                readThread.join(200);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }
        readThread = null;
        input = null;
        output = null;
        socket = null;
    }

    /**
     * Encodes {@code request} via {@link TcpMessageCodec#encodeRequest} and
     * writes it as a single line to the socket's output stream.
     *
     * @param request the envelope to send
     * @throws IllegalArgumentException if {@code request} is {@code null}
     * @throws IllegalStateException    if not currently connected
     */
    public void sendRequest(NetworkRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("request cannot be null");
        }
        if (!running || output == null) {
            throw new IllegalStateException("TCP client is not connected");
        }
        output.println(codec.encodeRequest(request));
    }

    /** Sends a lobby-scoped request; delegates to {@link #sendRequest}. */
    @Override
    public void sendLobbyRequest(NetworkRequest request) {
        sendRequest(request);
    }

    /**
     * Sends a room-scoped request for {@code roomId}, stamping
     * {@code roomId} onto the envelope if {@code request} doesn't already
     * carry one, then delegates to {@link #sendRequest}.
     *
     * @param roomId  target room
     * @param request the request to send; {@code roomId()} may be {@code null}
     * @throws IllegalArgumentException if {@code roomId} or {@code request} is {@code null}
     */
    @Override
    public void sendRoomRequest(RoomId roomId, NetworkRequest request) {
        if (roomId == null) {
            throw new IllegalArgumentException("roomId cannot be null");
        }
        if (request == null) {
            throw new IllegalArgumentException("request cannot be null");
        }
        NetworkRequest roomScopedRequest = request.roomId() == null
                ? new NetworkRequest(request.action(), request.nickname(), roomId, request.payload())
                : request;
        sendRequest(roomScopedRequest);
    }

    /**
     * Handles one raw line read from the socket. Server PING lines
     * (heartbeat) are answered immediately with a {@code PONG} action and
     * not forwarded further — the dispatcher has no {@code PING} case and
     * would otherwise drop it, eventually triggering a server-side
     * heartbeat timeout. Every other line is decoded via
     * {@link TcpMessageCodec#decodeEvent} and handed to
     * {@link #onServerEvent}.
     *
     * @param rawLine one line of the wire protocol, as read from the socket
     */
    public void onIncomingLine(String rawLine) {
        // Intercept server PING and PONG immediately (dispatcher would drop it → timeout).
        if (rawLine != null
                && (rawLine.contains("\"eventType\":\"PING\"")
                 || rawLine.contains("\"event\":\"PING\""))) {
            PrintWriter out = this.output;
            if (out != null) {
                out.println("{\"action\":\"PONG\"}");
                out.flush();
            }
            return;
        }
        onServerEvent(codec.decodeEvent(rawLine));
    }

    /**
     * Processes a decoded {@code event}. While the {@link #connect}
     * handshake is pending, intercepts {@code CONNECTION_READY} (accept) and
     * {@code ERROR} (refuse) to resolve {@link #handshakeLatch} — on refusal
     * a {@code LOBBY_ERROR} is also pushed so the caller's error channel sees
     * the rejection reason. In all cases the event is forwarded to the
     * registered {@link ClientEventSink} (normally
     * {@link it.polimi.ingsw.client.transport.ClientEventRouter}).
     *
     * @param event the decoded server event, or {@code null}
     */
    public void onServerEvent(NetworkResponse event) {
        CountDownLatch latch = this.handshakeLatch;
        if (latch != null && event != null) {
            if ("CONNECTION_READY".equals(event.eventType())) {
                handshakeAccepted = true;
                latch.countDown();
            } else if ("ERROR".equals(event.eventType())) {
                handshakeAccepted = false;
                pushLobbyError(nickname, messageOf(event));
                latch.countDown();
            }
        }
        ClientEventSink sink = this.eventSink;
        if (sink != null) {
            sink.pushEvent(event);
        }
    }

    /**
     * Registers the sink that receives inbound {@link NetworkResponse}s decoded
     * from the socket. Normally the
     * {@link it.polimi.ingsw.client.transport.ClientEventRouter}.
     */
    @Override
    public void setEventSink(ClientEventSink eventSink) {
        this.eventSink = eventSink;
    }

    /**
     * Background read loop (runs on {@link #readThread}): reads lines from
     * the socket and hands each to {@link #onIncomingLine} until
     * {@link #running} becomes false or the stream ends. If the socket fails
     * while still {@code running} (unexpected disconnect), pushes a
     * synthetic {@code "ERROR"} event so the view can report the connection
     * loss. Always calls {@link #disconnect} on exit, including the normal
     * end-of-stream case.
     */
    private void runReadLoop() {
        try {
            String line;
            while (running && input != null && (line = input.readLine()) != null) {
                onIncomingLine(line);
            }
            // EOF: server closed the socket without completing the handshake
            if (running) {
                releaseHandshakeWithLoss();
            }
        } catch (IOException ex) {
            if (running) {
                releaseHandshakeWithLoss();
                ClientEventSink sink = this.eventSink;
                if (sink != null) {
                    sink.pushEvent(new NetworkResponse(
                            "ERROR", null, null,
                            Map.of("message", "TCP connection closed: " + ex.getMessage())
                    ));
                }
            }
        } finally {
            disconnect();
        }
    }

    private void releaseHandshakeWithLoss() {
        CountDownLatch latch = this.handshakeLatch;
        if (latch != null) {
            handshakeConnectionLost = true;
            latch.countDown();
        }
    }

    /**
     * Extracts the {@code "message"} field from an event's payload.
     *
     * @return the message string, or {@code null} if absent
     */
    private static String messageOf(NetworkResponse event) {
        Map<String, Object> payload = event.payload();
        Object message = payload == null ? null : payload.get("message");
        return message == null ? null : message.toString();
    }

    /**
     * Pushes a synthetic {@code "LOBBY_ERROR"} event addressed to
     * {@code recipient}, used by {@link #onServerEvent} when the handshake's
     * {@code ERROR} verdict carries a refusal reason. Falls back to a
     * generic "Nickname already in use" message if {@code message} is
     * {@code null}.
     */
    private void pushLobbyError(String recipient, String message) {
        ClientEventSink sink = this.eventSink;
        if (sink != null) {
            sink.pushEvent(new NetworkResponse("LOBBY_ERROR", recipient, null,
                    Map.of("message", message == null ? "Nickname already in use" : message)));
        }
    }
}
