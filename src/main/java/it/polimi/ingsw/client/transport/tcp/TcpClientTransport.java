package it.polimi.ingsw.client.transport.tcp;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.client.transport.ClientTransport;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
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
 * TCP implementation of client network handler.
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

    /** Max wait for the server's accept/refuse verdict during connect. */
    private static final long HANDSHAKE_TIMEOUT_MS = 5_000;

    public TcpClientTransport(TcpMessageCodec codec) {
        this.codec = Objects.requireNonNull(codec, "codec cannot be null");
    }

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
        if (!handshakeAccepted) {
            disconnect();
        }
        return handshakeAccepted;
    }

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

    public void sendRequest(NetworkRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("request cannot be null");
        }
        if (!running || output == null) {
            throw new IllegalStateException("TCP client is not connected");
        }
        output.println(codec.encodeRequest(request));
    }

    @Override
    public void sendLobbyRequest(NetworkRequest request) {
        sendRequest(request);
    }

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

    public void onServerEvent(NetworkEvent event) {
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

    @Override
    public void setEventSink(ClientEventSink eventSink) {
        this.eventSink = eventSink;
    }

    private void runReadLoop() {
        try {
            String line;
            while (running && input != null && (line = input.readLine()) != null) {
                onIncomingLine(line);
            }
        } catch (IOException ex) {
            if (running) {
                onServerEvent(new NetworkEvent(
                        "ERROR",
                        null,
                        null,
                        Map.of("message", "TCP connection closed: " + ex.getMessage())
                ));
            }
        } finally {
            disconnect();
        }
    }

    private static String messageOf(NetworkEvent event) {
        Map<String, Object> payload = event.payload();
        Object message = payload == null ? null : payload.get("message");
        return message == null ? null : message.toString();
    }

    private void pushLobbyError(String recipient, String message) {
        ClientEventSink sink = this.eventSink;
        if (sink != null) {
            sink.pushEvent(new NetworkEvent("LOBBY_ERROR", recipient, null,
                    Map.of("message", message == null ? "Nickname already in use" : message)));
        }
    }
}
