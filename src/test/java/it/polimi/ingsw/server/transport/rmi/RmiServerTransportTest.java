package it.polimi.ingsw.server.transport.rmi;

import it.polimi.ingsw.server.middleware.ServerExecutor;
import it.polimi.ingsw.server.middleware.ServerRequestRouter;
import it.polimi.ingsw.server.network.ConnectionLifecycleHandler;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.shared.lobby.LobbyController;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.lobby.RoomState;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import it.polimi.ingsw.shared.transport.rmi.RemoteClientCallback;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.rmi.RemoteException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import it.polimi.ingsw.shared.protocol.ClientEventSink;

/**
 * Tests for {@link RmiServerTransport}: registration / unregistration of RMI
 * clients (nickname normalisation, duplicate rejection, zombie-room
 * notification), the {@link it.polimi.ingsw.shared.transport.rmi.RemoteServerApi}
 * surface (lobby/room request submission, validation errors, listing open
 * rooms), and the {@link it.polimi.ingsw.server.transport.ServerTransport}
 * surface used by {@code ServerMain} (register/unregister by
 * {@link ConnectionId}, dispatch to {@link ServerRequestRouter}).
 *
 * <p>{@code start(int)} (which binds an RMI registry on a real port) is not
 * exercised — the transport is constructed directly and used in-process,
 * which is sufficient for the unit-level logic under test.
 */
class RmiServerTransportTest {

    private ServerConnectionRegistry registry;
    private LobbyController lobbyController;
    private ConnectionLifecycleHandler lifecycle;
    private LobbyView lobbyView;
    private ServerExecutor executor;
    private ServerRequestRouter dispatcher;
    private ServerControllerApi controllerApi;
    private RmiServerTransport transport;

    @BeforeEach
    void setUp() throws Exception {
        registry = new ServerConnectionRegistry();
        lobbyController = mock(LobbyController.class);
        lifecycle = mock(ConnectionLifecycleHandler.class);
        lobbyView = mock(LobbyView.class);
        controllerApi = mock(ServerControllerApi.class);
        executor = new ServerExecutor(1);
        dispatcher = new ServerRequestRouter(registry, lobbyController, controllerApi, executor);
        transport = new RmiServerTransport(registry, dispatcher, lobbyController, lifecycle, lobbyView);
    }

    @AfterEach
    void tearDown() {
        executor.shutdown();
        try {
            //noinspection ResultOfMethodCallIgnored
            executor.getExecutor().awaitTermination(1, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        transport.stop();
    }

    private static RemoteClientCallback noopCallback() {
        return mock(RemoteClientCallback.class);
    }

    // ── Constructor validation ──────────────────────────────────────────

    @Test
    void constructorRejectsNullDependencies() {
        assertThrows(NullPointerException.class,
                () -> new RmiServerTransport(null, dispatcher, lobbyController, lifecycle, lobbyView));
        assertThrows(NullPointerException.class,
                () -> new RmiServerTransport(registry, null, lobbyController, lifecycle, lobbyView));
        assertThrows(NullPointerException.class,
                () -> new RmiServerTransport(registry, dispatcher, null, lifecycle, lobbyView));
        assertThrows(NullPointerException.class,
                () -> new RmiServerTransport(registry, dispatcher, lobbyController, null, lobbyView));
        assertThrows(NullPointerException.class,
                () -> new RmiServerTransport(registry, dispatcher, lobbyController, lifecycle, null));
    }

    // ── registerClient(nickname, callback) ──────────────────────────────

    @Test
    void registerClientNormalisesNicknameAndRegistersInConnectionRegistry() throws Exception {
        transport.registerClient("Alice", noopCallback());

        assertEquals(1, registry.getConnectionIds("alice").size(),
                "Nickname must be registered in canonical (lower-case) form");
    }

    @Test
    void registerClientRejectsDuplicateNickname() throws Exception {
        transport.registerClient("Alice", noopCallback());

        RemoteException ex = assertThrows(RemoteException.class,
                () -> transport.registerClient("alice", noopCallback()));
        assertTrue(ex.getMessage().contains("already in use"));
    }

    @Test
    void registerClientNotifiesLobbyViewConnectionReady() throws Exception {
        transport.registerClient("Bob", noopCallback());

        verify(lobbyView).notifyConnectionReady(eq("bob"), eq(null), eq(false));
    }

    @Test
    void registerClientWithZombieRoomThatStillExistsPassesItToLobbyView() throws Exception {
        // Simulate a previous in-game connection that got dropped, leaving a
        // zombie room behind.
        ConnectionId oldConn = new ConnectionId("old-conn");
        RoomId zombieRoom = new RoomId("room-z");
        registry.register(oldConn, "carol", mock(ClientEventSink.class), TransportType.TCP);
        registry.bindRoom(oldConn, zombieRoom);
        registry.unregister(oldConn); // moves "carol" -> zombieRooms

        when(lifecycle.roomNoLongerExists(zombieRoom)).thenReturn(false);

        transport.registerClient("carol", noopCallback());

        verify(lobbyView).notifyConnectionReady(eq("carol"), eq(zombieRoom), eq(false));
        assertEquals(zombieRoom, registry.getZombieRoomFor("carol").orElse(null),
                "Zombie room must remain so the room rebind can happen on reconnect");
    }

    @Test
    void registerClientWithZombieRoomThatNoLongerExistsClearsItAndReportsMatchEnded() throws Exception {
        ConnectionId oldConn = new ConnectionId("old-conn");
        RoomId zombieRoom = new RoomId("room-z");
        registry.register(oldConn, "dave", mock(ClientEventSink.class), TransportType.TCP);
        registry.bindRoom(oldConn, zombieRoom);
        registry.unregister(oldConn);

        when(lifecycle.roomNoLongerExists(zombieRoom)).thenReturn(true);

        transport.registerClient("dave", noopCallback());

        verify(lobbyView).notifyConnectionReady(eq("dave"), eq(null), eq(true));
        assertTrue(registry.getZombieRoomFor("dave").isEmpty(),
                "Stale zombie room must be cleared once the match no longer exists");
    }

    // ── unregisterClient(nickname) ──────────────────────────────────────

    @Test
    void unregisterClientPropagatesConnectionLostAndRemovesFromRegistry() throws Exception {
        transport.registerClient("Eve", noopCallback());
        assertEquals(1, registry.getConnectionIds("eve").size());

        transport.unregisterClient("Eve");

        verify(lifecycle).onConnectionLost(any(ConnectionId.class));
        assertTrue(registry.getConnectionIds("eve").isEmpty());
    }

    @Test
    void unregisterClientForUnknownNicknameIsNoOp() throws Exception {
        // Must not throw even though "ghost" was never registered.
        transport.unregisterClient("ghost");

        verify(lifecycle, never()).onConnectionLost(any());
    }

    // ── submitLobbyRequest / submitRoomRequest ──────────────────────────

    @Test
    void submitLobbyRequestRejectsBlankNickname() {
        RemoteException ex = assertThrows(RemoteException.class,
                () -> transport.submitLobbyRequest(new NetworkRequest("LIST_OPEN_ROOMS", " ", null, Map.of())));
        assertEquals("nickname is required", ex.getMessage());
    }

    @Test
    void submitLobbyRequestRejectsNullNickname() {
        RemoteException ex = assertThrows(RemoteException.class,
                () -> transport.submitLobbyRequest(new NetworkRequest("LIST_OPEN_ROOMS", null, null, Map.of())));
        assertEquals("nickname is required", ex.getMessage());
    }

    @Test
    void submitLobbyRequestForUnregisteredNicknameThrows() {
        RemoteException ex = assertThrows(RemoteException.class,
                () -> transport.submitLobbyRequest(new NetworkRequest("LIST_OPEN_ROOMS", "stranger", null, Map.of())));
        assertTrue(ex.getMessage().contains("not registered"));
    }

    @Test
    void submitLobbyRequestDispatchesToLobbyController() throws Exception {
        transport.registerClient("Frank", noopCallback());
        when(lobbyController.listOpenRooms()).thenReturn(List.of());

        transport.submitLobbyRequest(new NetworkRequest("LIST_OPEN_ROOMS", "Frank", null, Map.of()));

        verify(lobbyController, timeout(1_000)).listOpenRooms();
    }

    @Test
    @SuppressWarnings("BusyWait")
    void submitLobbyRequestWithMixedCaseNicknameResolvesConnectionAndDispatchesCanonicalNickname() throws Exception {
        // The connection is registered under the canonical "oscar" nickname,
        // but the incoming request carries the original mixed-case spelling.
        // pickConnection() must still find the connection, and the dispatched
        // nickname must be normalised so downstream room/player lookups
        // (which key on lower-case nicknames) succeed.
        transport.registerClient("Oscar", noopCallback());

        ConnectionId id = registry.getConnectionIds("oscar").iterator().next();
        AtomicReference<NetworkResponse> pushed = new AtomicReference<>();
        // Re-point the sink so we can observe the ROOM_LIST push with the
        // dispatched (canonical) recipient nickname.
        registry.unregister(id);
        registry.register(id, "oscar", pushed::set, TransportType.RMI);

        when(lobbyController.listOpenRooms()).thenReturn(List.of());

        transport.submitLobbyRequest(new NetworkRequest("LIST_OPEN_ROOMS", "Oscar", null, Map.of()));

        long deadline = System.currentTimeMillis() + 1000;
        while (pushed.get() == null && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(10); } catch (InterruptedException ignored) { }
        }

        assertEquals("oscar", pushed.get().recipientNickname());
    }

    @Test
    void submitRoomRequestScopesRequestToProvidedRoomIdWhenMissing() throws Exception {
        transport.registerClient("Grace", noopCallback());
        RoomId roomId = new RoomId("room-1");

        // Mixed-case nickname in the request payload must still resolve to
        // the canonical (lower-case) connection and be dispatched in
        // canonical form (see RmiServerTransport.submitRoomRequest fix).
        transport.submitRoomRequest(roomId,
                new NetworkRequest("END_TURN", "Grace", null, Map.of()));

        verify(controllerApi, timeout(1_000)).handleEndTurn("grace");
    }

    @Test
    void submitRoomRequestKeepsExistingRoomIdWhenAlreadySet() throws Exception {
        transport.registerClient("Heidi", noopCallback());
        RoomId requestRoom = new RoomId("room-existing");

        transport.submitRoomRequest(new RoomId("room-other"),
                new NetworkRequest("END_TURN", "Heidi", requestRoom, Map.of()));

        verify(controllerApi, timeout(1_000)).handleEndTurn("heidi");
    }

    // ── listOpenRoomIds ──────────────────────────────────────────────────

    @Test
    void listOpenRoomIdsMapsRoomSummariesToRoomIdValues() throws Exception {
        RoomId roomA = new RoomId("room-a");
        RoomId roomB = new RoomId("room-b");
        RoomSummaryView summaryA = new RoomSummaryView(roomA, "alice", 3, 1, 2, RoomState.OPEN, List.of());
        RoomSummaryView summaryB = new RoomSummaryView(roomB, "bob", 3, 1, 2, RoomState.OPEN, List.of());
        when(lobbyController.listOpenRooms()).thenReturn(List.of(summaryA, summaryB));

        List<String> ids = transport.listOpenRoomIds();

        assertEquals(List.of("room-a", "room-b"), ids);
    }

    // ── heartbeatPong ─────────────────────────────────────────────────────

    @Test
    void heartbeatPongAcceptsAnyCaseNicknameWithoutThrowing() throws Exception {
        transport.registerClient("Nina", noopCallback());

        // The heartbeat manager simply records a pong timestamp keyed by the
        // normalised nickname; both a registered (any-case) and an
        // unregistered nickname must be accepted silently.
        assertEquals(0, countThrown(() -> transport.heartbeatPong("NINA")));
        assertEquals(0, countThrown(() -> transport.heartbeatPong("ghost")));
    }

    private static int countThrown(org.junit.jupiter.api.function.Executable executable) {
        try {
            executable.execute();
            return 0;
        } catch (Throwable t) {
            return 1;
        }
    }

    // ── ServerTransport surface (register/unregister by ConnectionId) ───

    @Test
    void registerClientByConnectionIdDelegatesToRegistry() {
        ConnectionId connId = new ConnectionId("conn-1");
        AtomicReference<NetworkResponse> pushed = new AtomicReference<>();

        transport.registerClient(connId, "Ivan", pushed::set, TransportType.RMI);

        assertEquals("ivan", registry.getNickname(connId).orElseThrow());
    }

    @Test
    void unregisterClientByConnectionIdRemovesFromRegistry() {
        ConnectionId connId = new ConnectionId("conn-2");
        transport.registerClient(connId, "Judy", event -> { }, TransportType.RMI);

        transport.unregisterClient(connId);

        assertTrue(registry.getNickname(connId).isEmpty());
    }

    // ── handleLobbyRequest / handleRoomRequest (ServerTransport) ─────────

    @Test
    void handleLobbyRequestDispatchesUsingRegisteredNickname() {
        ConnectionId connId = new ConnectionId("conn-3");
        transport.registerClient(connId, "Karl", event -> { }, TransportType.RMI);
        when(lobbyController.listOpenRooms()).thenReturn(List.of());

        transport.handleLobbyRequest(connId, new NetworkRequest("LIST_OPEN_ROOMS", null, null, Map.of()));

        verify(lobbyController, timeout(1_000)).listOpenRooms();
    }

    @Test
    void handleLobbyRequestForUnregisteredConnectionThrows() {
        ConnectionId connId = new ConnectionId("conn-unregistered");

        assertThrows(java.util.NoSuchElementException.class,
                () -> transport.handleLobbyRequest(connId, new NetworkRequest("LIST_OPEN_ROOMS", null, null, Map.of())));
    }

    @Test
    void handleRoomRequestScopesRequestToRoomIdWhenMissing() {
        ConnectionId connId = new ConnectionId("conn-4");
        transport.registerClient(connId, "Liam", event -> { }, TransportType.RMI);
        RoomId roomId = new RoomId("room-x");

        transport.handleRoomRequest(connId, roomId, new NetworkRequest("END_TURN", null, null, Map.of()));

        verify(controllerApi, timeout(1_000)).handleEndTurn("liam");
    }

    // ── sendError (push ERROR event on dispatch failure) ─────────────────

    @Test
    @SuppressWarnings("BusyWait")
    void dispatchFailurePushesErrorEventToTheClient() {
        ConnectionId connId = new ConnectionId("conn-5");
        AtomicReference<NetworkResponse> pushed = new AtomicReference<>();
        transport.registerClient(connId, "Mallory", pushed::set, TransportType.RMI);

        // An action that requires controller routing but the controller mock
        // throws, so submitAsync's error path fires sendError.
        org.mockito.Mockito.doThrow(new IllegalStateException("boom"))
                .when(controllerApi).handleEndTurn("mallory");

        transport.handleRoomRequest(connId, new RoomId("room-y"), new NetworkRequest("END_TURN", null, null, Map.of()));

        // No awaitility dependency available — poll manually for the async error push.
        long deadline = System.currentTimeMillis() + 1000;
        while (pushed.get() == null && System.currentTimeMillis() < deadline) {
            try { Thread.sleep(10); } catch (InterruptedException ignored) { }
        }

        NetworkResponse event = pushed.get();
        assertEquals("ERROR", event.eventType());
        assertEquals("mallory", event.recipientNickname());
        assertEquals("boom", event.payload().get("message"));
    }
}
