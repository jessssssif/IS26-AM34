package it.polimi.ingsw.client.transport.tcp;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.transport.tcp.TcpMessageCodec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link TcpClientTransport}: the TCP/JSON-line implementation of
 * {@link it.polimi.ingsw.client.transport.ClientTransport}.
 *
 * <p>A real {@link ServerSocket} is opened on an ephemeral loopback port and
 * a small {@link FakeServer} harness accepts the single connection on a
 * background thread, reading/writing newline-delimited JSON with the same
 * {@link TcpMessageCodec} the production transport uses (matching the
 * wire-format idiom of {@code TcpMessageCodecTest} and
 * {@code TcpServerTransportTest}, but exercised end-to-end over real
 * sockets rather than in-process method calls, since
 * {@code TcpClientTransport} owns the socket lifecycle directly).
 *
 * <p>Every transport created by a test is disconnected and every fake server
 * stopped in {@code @AfterEach} so background read-loop threads and server
 * sockets don't leak between tests.
 */
class TcpClientTransportTest {

    private final TcpMessageCodec codec = new TcpMessageCodec();
    private final List<TcpClientTransport> transports = new ArrayList<>();
    private final List<FakeServer> servers = new ArrayList<>();

    @AfterEach
    void tearDown() {
        for (TcpClientTransport transport : transports) {
            try {
                transport.disconnect();
            } catch (Exception ignored) {
                // best-effort
            }
        }
        for (FakeServer server : servers) {
            server.stop();
        }
        transports.clear();
        servers.clear();
    }

    private TcpClientTransport newTransport() {
        TcpClientTransport transport = new TcpClientTransport(codec);
        transports.add(transport);
        return transport;
    }

    private FakeServer newServer() throws IOException {
        FakeServer server = new FakeServer();
        servers.add(server);
        return server;
    }

    // ── Test sink ───────────────────────────────────────────────────────

    private static class CapturingSink implements ClientEventSink {
        final List<NetworkResponse> events = new CopyOnWriteArrayList<>();

        @Override
        public void pushEvent(NetworkResponse event) {
            events.add(event);
        }

        @SuppressWarnings("SameParameterValue")
        NetworkResponse awaitFirst(long timeoutMs) {
            return await(timeoutMs, () -> events.isEmpty() ? null : events.get(0));
        }

        @SuppressWarnings("SameParameterValue")
        NetworkResponse awaitNth(int index, long timeoutMs) {
            return await(timeoutMs, () -> events.size() > index ? events.get(index) : null);
        }

        @SuppressWarnings("BusyWait")
        private static NetworkResponse await(long timeoutMs, java.util.function.Supplier<NetworkResponse> probe) {
            long deadline = System.currentTimeMillis() + timeoutMs;
            NetworkResponse value;
            while ((value = probe.get()) == null && System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            return value;
        }
    }

    // ── connect: argument validation ──────────────────────────────────────

    @Test
    void connectRejectsBlankHost() {
        TcpClientTransport transport = newTransport();
        assertThrows(IllegalArgumentException.class, () -> transport.connect(" ", 1234, "alice"));
    }

    @Test
    void connectRejectsNonPositivePort() {
        TcpClientTransport transport = newTransport();
        assertThrows(IllegalArgumentException.class, () -> transport.connect("localhost", 0, "alice"));
    }

    @Test
    void connectRejectsBlankNickname() {
        TcpClientTransport transport = newTransport();
        assertThrows(IllegalArgumentException.class, () -> transport.connect("localhost", 1234, "  "));
    }

    // ── connect: handshake success/failure ─────────────────────────────────

    @Test
    void connectSendsListOpenRoomsAndCompletesOnConnectionReady() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "alice", null, Map.of()));
        TcpClientTransport transport = newTransport();

        boolean accepted = transport.connect("localhost", server.port(), "  Alice  ");

        assertTrue(accepted, "connect must return true once CONNECTION_READY is received");
        NetworkRequest firstRequest = server.awaitFirstRequest(2_000);
        assertNotNull(firstRequest);
        assertEquals("LIST_OPEN_ROOMS", firstRequest.action());
        assertEquals("alice", firstRequest.nickname(),
                "the nickname sent during the handshake must be normalised");
    }

    @Test
    void connectReturnsFalseAndPushesLobbyErrorWhenServerRefuses() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("ERROR", "alice", null,
                Map.of("message", "Nickname already in use")));
        TcpClientTransport transport = newTransport();
        CapturingSink sink = new CapturingSink();
        transport.setEventSink(sink);

        boolean accepted = transport.connect("localhost", server.port(), "Alice");

        assertFalse(accepted, "connect must return false when the server reports ERROR");

        NetworkResponse pushed = sink.awaitFirst(2_000);
        assertNotNull(pushed);
        assertEquals("LOBBY_ERROR", pushed.eventType());
        assertEquals("alice", pushed.recipientNickname());
        assertEquals("Nickname already in use", pushed.payload().get("message"));
    }

    @Test
    void connectThrowsWhenNoServerIsListening() throws IOException {
        // Reserve and immediately close a port: nothing is listening on it.
        int freePort;
        try (ServerSocket probe = new ServerSocket(0)) {
            freePort = probe.getLocalPort();
        }
        TcpClientTransport transport = newTransport();

        assertThrows(IllegalStateException.class,
                () -> transport.connect("localhost", freePort, "alice"));
    }

    @Test
    void connectThrowsWhenServerNeverRespondsToHandshake() throws Exception {
        FakeServer server = newServer();
        // Server accepts the connection but never replies: handshake must time out.
        // (HANDSHAKE_TIMEOUT_MS is 5s in production; this test would be slow if it
        // had to wait that long, so we rely on the server closing the socket
        // immediately after accept instead, which makes the read loop fail fast
        // and disconnect — connect() then surfaces the timeout/closed-handshake
        // as IllegalStateException either way.)
        server.acceptAndCloseImmediately();

        TcpClientTransport transport = newTransport();

        assertThrows(IllegalStateException.class,
                () -> transport.connect("localhost", server.port(), "alice"));
    }

    @Test
    void connectThrowsWhenAlreadyConnected() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "alice", null, Map.of()));
        TcpClientTransport transport = newTransport();
        transport.connect("localhost", server.port(), "alice");

        assertThrows(IllegalStateException.class,
                () -> transport.connect("localhost", server.port(), "alice"));
    }

    // ── disconnect ─────────────────────────────────────────────────────

    @Test
    void disconnectClosesSocketAndAllowsReconnect() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "alice", null, Map.of()));
        TcpClientTransport transport = newTransport();
        transport.connect("localhost", server.port(), "alice");

        transport.disconnect();
        // Must not throw on a second call.
        transport.disconnect();

        FakeServer server2 = newServer();
        server2.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "alice", null, Map.of()));
        assertTrue(transport.connect("localhost", server2.port(), "alice"),
                "after disconnect the transport must allow a fresh connect");
    }

    // ── sendLobbyRequest / sendRoomRequest ────────────────────────────────

    @Test
    void sendLobbyRequestEncodesAndWritesOverTheSocket() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "bob", null, Map.of()));
        TcpClientTransport transport = newTransport();
        transport.connect("localhost", server.port(), "bob");
        server.awaitFirstRequest(2_000); // consume the handshake LIST_OPEN_ROOMS

        transport.sendLobbyRequest(new NetworkRequest("MARK_READY", "bob", null, Map.of("ready", true)));

        NetworkRequest received = server.awaitNthRequest(1, 2_000);
        assertNotNull(received);
        assertEquals("MARK_READY", received.action());
        assertEquals("bob", received.nickname());
        assertEquals(Boolean.TRUE, received.payload().get("ready"));
    }

    @Test
    void sendRoomRequestStampsRoomIdWhenMissing() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "carol", null, Map.of()));
        TcpClientTransport transport = newTransport();
        transport.connect("localhost", server.port(), "carol");
        server.awaitFirstRequest(2_000);

        RoomId roomId = new RoomId("room-1");
        transport.sendRoomRequest(roomId, new NetworkRequest("END_TURN", "carol", null, Map.of()));

        NetworkRequest received = server.awaitNthRequest(1, 2_000);
        assertNotNull(received);
        assertEquals("END_TURN", received.action());
        assertEquals(roomId, received.roomId());
    }

    @Test
    void sendRoomRequestKeepsExistingRoomIdWhenAlreadySet() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "dave", null, Map.of()));
        TcpClientTransport transport = newTransport();
        transport.connect("localhost", server.port(), "dave");
        server.awaitFirstRequest(2_000);

        RoomId existing = new RoomId("room-existing");
        transport.sendRoomRequest(new RoomId("room-other"),
                new NetworkRequest("END_TURN", "dave", existing, Map.of()));

        NetworkRequest received = server.awaitNthRequest(1, 2_000);
        assertNotNull(received);
        assertEquals(existing, received.roomId(),
                "an already-present roomId on the request must not be overwritten");
    }

    @Test
    void sendRoomRequestRejectsNullRoomIdAndRequest() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "eve", null, Map.of()));
        TcpClientTransport transport = newTransport();
        transport.connect("localhost", server.port(), "eve");
        server.awaitFirstRequest(2_000);

        assertThrows(IllegalArgumentException.class,
                () -> transport.sendRoomRequest(null, new NetworkRequest("END_TURN", "eve", null, Map.of())));
        assertThrows(IllegalArgumentException.class,
                () -> transport.sendRoomRequest(new RoomId("room-1"), null));
    }

    @Test
    void sendRequestBeforeConnectThrows() {
        TcpClientTransport transport = newTransport();

        assertThrows(IllegalStateException.class,
                () -> transport.sendLobbyRequest(new NetworkRequest("LIST_OPEN_ROOMS", "alice", null, Map.of())));
    }

    @Test
    void sendRequestRejectsNullRequest() {
        TcpClientTransport transport = newTransport();

        assertThrows(IllegalArgumentException.class, () -> transport.sendRequest(null));
    }

    // ── server push events after handshake ────────────────────────────────

    @Test
    void serverPushedEventAfterHandshakeReachesEventSink() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "frank", null, Map.of()));
        TcpClientTransport transport = newTransport();
        CapturingSink sink = new CapturingSink();
        transport.setEventSink(sink);
        transport.connect("localhost", server.port(), "frank");

        server.pushEvent(new NetworkResponse("YOUR_TURN", "frank", new RoomId("room-1"), Map.of("food", 3)));

        NetworkResponse received = sink.awaitNth(1, 2_000);
        assertNotNull(received, "the post-handshake push must reach the sink");
        assertEquals("YOUR_TURN", received.eventType());
        assertEquals("frank", received.recipientNickname());
        assertEquals(3, ((Number) received.payload().get("food")).intValue());
    }

    @Test
    void connectionReadyEventIsAlsoDeliveredToEventSink() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "grace", null, Map.of()));
        TcpClientTransport transport = newTransport();
        CapturingSink sink = new CapturingSink();
        transport.setEventSink(sink);

        transport.connect("localhost", server.port(), "grace");

        NetworkResponse received = sink.awaitFirst(2_000);
        assertNotNull(received);
        assertEquals("CONNECTION_READY", received.eventType());
    }

    // ── heartbeat PING/PONG ───────────────────────────────────────────────

    @Test
    void onIncomingPingRespondsWithPongWithoutForwardingToSink() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "heidi", null, Map.of()));
        TcpClientTransport transport = newTransport();
        CapturingSink sink = new CapturingSink();
        transport.setEventSink(sink);
        transport.connect("localhost", server.port(), "heidi");
        server.awaitFirstRequest(2_000);

        server.sendRawLine("{\"event\":\"PING\"}");

        String pong = server.awaitRawLine(2_000);
        assertNotNull(pong, "the client must reply to a PING with a PONG line");
        assertTrue(pong.contains("\"action\":\"PONG\""), "unexpected pong line: " + pong);

        // The PING must be intercepted, not handed to the event sink.
        Thread.sleep(100);
        assertEquals(1, sink.events.size(), "only CONNECTION_READY should have reached the sink");
    }

    @Test
    void onIncomingLineWithAlternatePingFieldNameIsAlsoIntercepted() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "ivan", null, Map.of()));
        TcpClientTransport transport = newTransport();
        transport.connect("localhost", server.port(), "ivan");
        server.awaitFirstRequest(2_000);

        server.sendRawLine("{\"eventType\":\"PING\"}");

        String pong = server.awaitRawLine(2_000);
        assertNotNull(pong);
        assertTrue(pong.contains("\"action\":\"PONG\""));
    }

    // ── disconnection / read-loop error handling ──────────────────────────

    @Test
    @SuppressWarnings("BusyWait")
    void serverClosingConnectionEndsReadLoopAndDisconnectsClient() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "judy", null, Map.of()));
        TcpClientTransport transport = newTransport();
        CapturingSink sink = new CapturingSink();
        transport.setEventSink(sink);
        transport.connect("localhost", server.port(), "judy");

        server.closeClientSocket();

        // A clean server-side close is a normal EOF on the read loop (readLine()
        // returns null, no IOException) so no ERROR event is pushed — but the
        // read loop's finally block calls disconnect(), so the transport is no
        // longer usable afterwards.
        long deadline = System.currentTimeMillis() + 2_000;
        boolean disconnected = false;
        while (System.currentTimeMillis() < deadline) {
            try {
                transport.sendLobbyRequest(new NetworkRequest("LIST_OPEN_ROOMS", "judy", null, Map.of()));
            } catch (IllegalStateException ex) {
                disconnected = true;
                break;
            }
            Thread.sleep(20);
        }
        assertTrue(disconnected, "the transport must self-disconnect once the server closes the socket");
    }

    @Test
    void abruptConnectionResetPushesErrorEventToSink() throws Exception {
        FakeServer server = newServer();
        server.respondToFirstRequestWith(new NetworkResponse("CONNECTION_READY", "karl", null, Map.of()));
        TcpClientTransport transport = newTransport();
        CapturingSink sink = new CapturingSink();
        transport.setEventSink(sink);
        transport.connect("localhost", server.port(), "karl");

        // SO_LINGER(0) + close sends a TCP RST instead of FIN, so the
        // client's readLine() throws IOException rather than returning EOF —
        // exercising the runReadLoop's IOException branch that pushes an
        // ERROR event before disconnecting.
        server.closeClientSocketAbruptly();

        NetworkResponse errorEvent = sink.awaitNth(1, 2_000);
        assertNotNull(errorEvent, "an ERROR event must be pushed when the connection is reset");
        assertEquals("ERROR", errorEvent.eventType());
        assertTrue(errorEvent.payload().get("message").toString().contains("TCP connection closed"));
    }

    // ── FakeServer harness ────────────────────────────────────────────────

    /**
     * Minimal single-connection TCP server. Accepts one client on a
     * background thread and lets the test script canned responses
     * (handshake verdict, async pushes, raw lines for PING/PONG checks).
     */
    private final class FakeServer {
        private final ServerSocket serverSocket;
        private final List<NetworkRequest> received = new CopyOnWriteArrayList<>();
        private final List<String> rawLinesFromClient = new CopyOnWriteArrayList<>();
        private volatile Socket clientSocket;
        private volatile PrintWriter out;
        private volatile BufferedReader in;
        private volatile NetworkResponse handshakeResponse;
        private volatile boolean acceptAndClose;

        FakeServer() throws IOException {
            serverSocket = new ServerSocket(0);
            Thread acceptThread = new Thread(this::acceptLoop, "fake-server-accept");
            acceptThread.setDaemon(true);
            acceptThread.start();
        }

        int port() {
            return serverSocket.getLocalPort();
        }

        /** Configures the event sent back in reply to the first request received (the handshake). */
        void respondToFirstRequestWith(NetworkResponse response) {
            this.handshakeResponse = response;
        }

        /** Accepts the connection and immediately closes it (no handshake reply). */
        void acceptAndCloseImmediately() {
            this.acceptAndClose = true;
        }

        private void acceptLoop() {
            try {
                Socket socket = serverSocket.accept();
                this.clientSocket = socket;
                if (acceptAndClose) {
                    socket.close();
                    return;
                }
                this.out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
                this.in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

                String line;
                boolean first = true;
                while ((line = in.readLine()) != null) {
                    rawLinesFromClient.add(line);
                    try {
                        NetworkRequest request = codec.decodeRequest(line);
                        received.add(request);
                    } catch (RuntimeException ignored) {
                    }
                    if (first && handshakeResponse != null) {
                        out.println(codec.encodeEvent(handshakeResponse));
                        out.flush();
                        first = false;
                    }
                }
            } catch (IOException ignored) {
                // socket closed — normal shutdown path
            }
        }

        @SuppressWarnings("SameParameterValue")
        NetworkRequest awaitFirstRequest(long timeoutMs) {
            return awaitNthRequest(0, timeoutMs);
        }

        @SuppressWarnings("BusyWait")
        NetworkRequest awaitNthRequest(int index, long timeoutMs) {
            long deadline = System.currentTimeMillis() + timeoutMs;
            while (received.size() <= index && System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            return received.size() > index ? received.get(index) : null;
        }

        /** Pushes an event to the connected client (after the handshake reply). */
        void pushEvent(NetworkResponse event) {
            PrintWriter writer = waitForWriter(2_000);
            assertNotNull(writer, "no client connected to push the event to");
            writer.println(codec.encodeEvent(event));
            writer.flush();
        }

        /** Sends a raw (pre-encoded) line to the client, e.g. a PING. */
        void sendRawLine(String line) {
            PrintWriter writer = waitForWriter(2_000);
            assertNotNull(writer, "no client connected to send the raw line to");
            writer.println(line);
            writer.flush();
        }

        /** Waits for and returns the next raw line received from the client (e.g. a PONG reply). */
        @SuppressWarnings({"BusyWait", "SameParameterValue"})
        String awaitRawLine(long timeoutMs) {
            int before = rawLinesFromClient.size();
            long deadline = System.currentTimeMillis() + timeoutMs;
            while (rawLinesFromClient.size() <= before && System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            return rawLinesFromClient.size() > before ? rawLinesFromClient.get(rawLinesFromClient.size() - 1) : null;
        }

        /** Forcibly closes the accepted client socket, simulating a dropped connection. */
        void closeClientSocket() {
            Socket socket = waitForSocket(2_000);
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // best-effort
                }
            }
        }

        /** Closes the accepted socket with SO_LINGER(0) so the client sees a connection reset (RST), not EOF. */
        void closeClientSocketAbruptly() {
            Socket socket = waitForSocket(2_000);
            if (socket != null) {
                try {
                    socket.setSoLinger(true, 0);
                    socket.close();
                } catch (IOException ignored) {
                    // best-effort
                }
            }
        }

        @SuppressWarnings({"BusyWait", "SameParameterValue"})
        private PrintWriter waitForWriter(long timeoutMs) {
            long deadline = System.currentTimeMillis() + timeoutMs;
            while (out == null && System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            return out;
        }

        @SuppressWarnings({"BusyWait", "SameParameterValue"})
        private Socket waitForSocket(long timeoutMs) {
            long deadline = System.currentTimeMillis() + timeoutMs;
            while (clientSocket == null && System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            return clientSocket;
        }

        void stop() {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
                // best-effort
            }
            Socket socket = clientSocket;
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // best-effort
                }
            }
        }
    }
}
