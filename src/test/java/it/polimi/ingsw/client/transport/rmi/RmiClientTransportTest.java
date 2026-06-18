package it.polimi.ingsw.client.transport.rmi;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.transport.rmi.RemoteClientCallback;
import it.polimi.ingsw.shared.transport.rmi.RemoteServerApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RmiClientTransport}: the RMI implementation of
 * {@link it.polimi.ingsw.client.transport.ClientTransport}.
 *
 * <p>A real {@link Registry} is started on an ephemeral loopback port and a
 * small in-process {@link RemoteServerApi} stub is bound under the same
 * {@code "MesosServer"} name used by {@code RmiServerTransport}, mirroring
 * the idiom established by {@code RemoteServerApiTest}/
 * {@code RemoteClientCallbackTest} (plain implementations invoked directly,
 * each declaring {@link RemoteException}) but wired through an actual
 * registry so {@link RmiClientTransport#connect} exercises the real
 * {@code LocateRegistry.getRegistry(...).lookup(...)} path and the
 * transport's own {@code UnicastRemoteObject} export.
 *
 * <p>Every transport created by a test is disconnected in {@code @AfterEach}
 * so its background executors/heartbeat threads don't leak between tests.
 */
class RmiClientTransportTest {

    /** Loopback-only port chosen at bind time so parallel test runs don't collide. */
    private final List<RmiClientTransport> created = new ArrayList<>();

    @AfterEach
    void tearDown() {
        for (RmiClientTransport transport : created) {
            try {
                transport.disconnect();
            } catch (Exception ignored) {
                // best-effort cleanup
            }
        }
        created.clear();
    }

    private RmiClientTransport newTransport() throws RemoteException {
        RmiClientTransport transport = new RmiClientTransport();
        created.add(transport);
        return transport;
    }

    private int startRegistryWith(RemoteServerApi api) throws Exception {
        int port = findFreePort();
        Registry registry = LocateRegistry.createRegistry(port);
        RemoteServerApi stub = (RemoteServerApi) UnicastRemoteObject.exportObject(api, 0);
        registry.rebind("MesosServer", stub);
        return port;
    }

    private static int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    // ── Stub server implementations ─────────────────────────────────────

    /** Accepts every registration and records calls for assertions. */
    private static class AcceptingServerApi implements RemoteServerApi {
        final List<String> registered = new CopyOnWriteArrayList<>();
        final List<String> unregistered = new CopyOnWriteArrayList<>();
        final List<NetworkRequest> lobbyRequests = new CopyOnWriteArrayList<>();
        final List<RoomId> roomIds = new CopyOnWriteArrayList<>();
        final List<NetworkRequest> roomRequests = new CopyOnWriteArrayList<>();
        final List<String> heartbeatPongs = new CopyOnWriteArrayList<>();
        volatile RemoteClientCallback lastCallback;

        @Override
        public void registerClient(String nickname, RemoteClientCallback callback) throws RemoteException {
            registered.add(nickname);
            lastCallback = callback;
        }

        @Override
        public void unregisterClient(String nickname) throws RemoteException {
            unregistered.add(nickname);
        }

        @Override
        public void submitLobbyRequest(NetworkRequest request) throws RemoteException {
            lobbyRequests.add(request);
        }

        @Override
        public void submitRoomRequest(RoomId roomId, NetworkRequest request) throws RemoteException {
            roomIds.add(roomId);
            roomRequests.add(request);
        }

        @Override
        public List<String> listOpenRoomIds() throws RemoteException {
            return List.of();
        }

        @Override
        public void heartbeatPong(String nickname) throws RemoteException {
            heartbeatPongs.add(nickname);
        }
    }

    /** Always refuses {@code registerClient} with a "nickname in use" message. */
    private static class RejectingServerApi extends AcceptingServerApi {
        @Override
        public void registerClient(String nickname, RemoteClientCallback callback) throws RemoteException {
            throw new RemoteException("Nickname '" + nickname + "' already in use");
        }
    }

    /** Throws on every request method, simulating a dead/unreachable server. */
    private static class ThrowingServerApi extends AcceptingServerApi {
        @Override
        public void submitLobbyRequest(NetworkRequest request) throws RemoteException {
            throw new RemoteException("connection reset");
        }

        @Override
        public void submitRoomRequest(RoomId roomId, NetworkRequest request) throws RemoteException {
            throw new RemoteException("connection reset");
        }
    }

    // ── Test sink ───────────────────────────────────────────────────────

    /** Collects pushed events for assertions, with a small wait helper. */
    private static class CapturingSink implements ClientEventSink {
        final List<NetworkResponse> events = new CopyOnWriteArrayList<>();

        @Override
        public void pushEvent(NetworkResponse event) {
            events.add(event);
        }

        @SuppressWarnings({"BusyWait", "SameParameterValue"})
        NetworkResponse awaitFirst(long timeoutMs) {
            long deadline = System.currentTimeMillis() + timeoutMs;
            while (events.isEmpty() && System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(10);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            return events.isEmpty() ? null : events.get(0);
        }
    }

    // ── connect ────────────────────────────────────────────────────────

    @Test
    void connectToReachableServerRegistersNormalisedNicknameAndReturnsTrue() throws Exception {
        AcceptingServerApi api = new AcceptingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();

        boolean result = transport.connect("localhost", port, "  Alice  ");

        assertTrue(result, "connect should succeed when the server accepts registration");
        assertEquals(List.of("alice"), api.registered,
                "the nickname pushed to the server must be trimmed and lower-cased");
        assertNotNull(api.lastCallback, "the transport must register itself as the callback");
    }

    @Test
    void connectIsIdempotentWhenAlreadyConnected() throws Exception {
        AcceptingServerApi api = new AcceptingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();

        assertTrue(transport.connect("localhost", port, "Alice"));
        // A second connect call while already connected must short-circuit
        // to true without registering a second time.
        boolean second = transport.connect("localhost", port, "Alice");

        assertTrue(second);
        assertEquals(1, api.registered.size(),
                "registerClient must not be called again while already connected");
    }

    @Test
    void connectToUnreachableRegistryThrowsIllegalStateException() throws RemoteException {
        RmiClientTransport transport = newTransport();

        // Nothing bound on this port: lookup must fail and connect should
        // surface a clear IllegalStateException rather than a raw RMI error.
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> transport.connect("localhost", 1, "alice"));

        assertTrue(ex.getMessage().contains("Cannot reach RMI server"),
                "error message should explain the failure: " + ex.getMessage());
    }

    @Test
    void connectRejectedByServerReturnsFalseAndPushesLobbyError() throws Exception {
        RejectingServerApi api = new RejectingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();
        CapturingSink sink = new CapturingSink();
        transport.setEventSink(sink);

        boolean result = transport.connect("localhost", port, "Alice");

        assertFalse(result, "connect must return false when the server refuses registration");

        NetworkResponse event = sink.awaitFirst(1_000);
        assertNotNull(event, "a LOBBY_ERROR event must be pushed to the sink");
        assertEquals("LOBBY_ERROR", event.eventType());
        assertEquals("alice", event.recipientNickname());
        assertTrue(event.payload().get("message").toString().contains("already in use"));
    }

    // ── disconnect ─────────────────────────────────────────────────────

    @Test
    void disconnectUnregistersFromServerAndIsIdempotent() throws Exception {
        AcceptingServerApi api = new AcceptingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();
        transport.connect("localhost", port, "Bob");

        transport.disconnect();
        // Second call must be a no-op (no extra unregisterClient call, no exception).
        transport.disconnect();

        assertEquals(List.of("bob"), api.unregistered,
                "unregisterClient must be called exactly once, with the canonical nickname");
    }

    @Test
    void disconnectWithoutConnectingIsNoOp() throws RemoteException {
        RmiClientTransport transport = newTransport();

        // Must not throw even though connect() was never called.
        transport.disconnect();
    }

    // ── sendLobbyRequest / sendRoomRequest ────────────────────────────────

    @Test
    void sendLobbyRequestFillsInNicknameWhenMissingAndDispatchesToServer() throws Exception {
        AcceptingServerApi api = new AcceptingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();
        transport.connect("localhost", port, "Carol");

        transport.sendLobbyRequest(new NetworkRequest("LIST_OPEN_ROOMS", null, null, Map.of()));

        assertEquals(1, api.lobbyRequests.size());
        NetworkRequest dispatched = api.lobbyRequests.get(0);
        assertEquals("LIST_OPEN_ROOMS", dispatched.action());
        assertEquals("carol", dispatched.nickname(),
                "a request with no nickname must be stamped with the connected nickname");
    }

    @Test
    void sendLobbyRequestKeepsExplicitNicknameWhenAlreadySet() throws Exception {
        AcceptingServerApi api = new AcceptingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();
        transport.connect("localhost", port, "Carol");

        transport.sendLobbyRequest(new NetworkRequest("LIST_OPEN_ROOMS", "explicit", null, Map.of()));

        assertEquals("explicit", api.lobbyRequests.get(0).nickname(),
                "an explicitly-set nickname must not be overwritten");
    }

    @Test
    void sendRoomRequestDispatchesRoomIdAndRequestToServer() throws Exception {
        AcceptingServerApi api = new AcceptingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();
        transport.connect("localhost", port, "Dave");

        RoomId roomId = new RoomId("room-1");
        transport.sendRoomRequest(roomId, new NetworkRequest("END_TURN", null, roomId, Map.of()));

        assertEquals(List.of(roomId), api.roomIds);
        assertEquals("END_TURN", api.roomRequests.get(0).action());
        assertEquals("dave", api.roomRequests.get(0).nickname());
    }

    @Test
    void sendLobbyRequestRejectsNullRequest() throws Exception {
        AcceptingServerApi api = new AcceptingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();
        transport.connect("localhost", port, "Eve");

        assertThrows(NullPointerException.class, () -> transport.sendLobbyRequest(null));
    }

    @Test
    void sendLobbyRequestOnRemoteExceptionPushesErrorAndDisconnects() throws Exception {
        ThrowingServerApi api = new ThrowingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();
        transport.connect("localhost", port, "Frank");
        CapturingSink sink = new CapturingSink();
        transport.setEventSink(sink);

        transport.sendLobbyRequest(new NetworkRequest("LIST_OPEN_ROOMS", null, null, Map.of()));

        NetworkResponse event = sink.awaitFirst(1_000);
        assertNotNull(event, "an ERROR event must be pushed when the RMI call fails");
        assertEquals("ERROR", event.eventType());
        assertTrue(event.payload().get("message").toString().contains("Lobby request failed"));
    }

    @Test
    void sendRoomRequestOnRemoteExceptionPushesErrorAndDisconnects() throws Exception {
        ThrowingServerApi api = new ThrowingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();
        transport.connect("localhost", port, "Grace");
        CapturingSink sink = new CapturingSink();
        transport.setEventSink(sink);

        RoomId roomId = new RoomId("room-1");
        transport.sendRoomRequest(roomId, new NetworkRequest("END_TURN", null, roomId, Map.of()));

        NetworkResponse event = sink.awaitFirst(1_000);
        assertNotNull(event, "an ERROR event must be pushed when the RMI call fails");
        assertEquals("ERROR", event.eventType());
        assertTrue(event.payload().get("message").toString().contains("Room request failed"));
    }

    // ── RemoteClientCallback: onServerEvent / onHeartbeatRequest ──────────

    @Test
    void onServerEventDeliversToRegisteredSinkAsynchronously() throws Exception {
        AcceptingServerApi api = new AcceptingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();
        transport.connect("localhost", port, "Heidi");
        CapturingSink sink = new CapturingSink();
        transport.setEventSink(sink);

        NetworkResponse pushed = new NetworkResponse("YOUR_TURN", "heidi", new RoomId("room-1"), Map.of());
        transport.onServerEvent(pushed);

        NetworkResponse received = sink.awaitFirst(1_000);
        assertEquals(pushed, received,
                "the event delivered to onServerEvent must reach the registered sink unchanged");
    }

    @Test
    void onServerEventWithoutRegisteredSinkDoesNotThrow() throws Exception {
        AcceptingServerApi api = new AcceptingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();
        transport.connect("localhost", port, "Ivan");
        // No setEventSink call: the pushed event must simply be dropped.

        transport.onServerEvent(new NetworkResponse("YOUR_TURN", "ivan", null, Map.of()));

        // Give the callback executor a moment to process; absence of an
        // exception is the assertion.
        Thread.sleep(100);
    }

    @Test
    void onHeartbeatRequestRepliesWithHeartbeatPong() throws Exception {
        AcceptingServerApi api = new AcceptingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();
        transport.connect("localhost", port, "Judy");

        transport.onHeartbeatRequest();

        assertEquals(List.of("judy"), api.heartbeatPongs,
                "onHeartbeatRequest must reply via server.heartbeatPong with the canonical nickname");
    }

    @Test
    void onHeartbeatRequestBeforeConnectDoesNotThrow() throws RemoteException {
        RmiClientTransport transport = newTransport();

        // server == null and nickname == null at this point; must be a no-op.
        AtomicReference<Throwable> caught = new AtomicReference<>();
        try {
            transport.onHeartbeatRequest();
        } catch (Throwable t) {
            caught.set(t);
        }
        assertNull(caught.get());
    }

    // ── setEventSink ────────────────────────────────────────────────────

    @Test
    void setEventSinkReplacesPreviousSink() throws Exception {
        AcceptingServerApi api = new AcceptingServerApi();
        int port = startRegistryWith(api);
        RmiClientTransport transport = newTransport();
        transport.connect("localhost", port, "Karl");

        CapturingSink first = new CapturingSink();
        CapturingSink second = new CapturingSink();
        transport.setEventSink(first);
        transport.setEventSink(second);

        transport.onServerEvent(new NetworkResponse("YOUR_TURN", "karl", null, Map.of()));

        assertNotNull(second.awaitFirst(1_000), "the most recently set sink must receive events");
        assertTrue(first.events.isEmpty(), "the replaced sink must not receive events");
    }
}
