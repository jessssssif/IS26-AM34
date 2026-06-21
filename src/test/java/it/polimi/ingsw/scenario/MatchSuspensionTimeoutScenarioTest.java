package it.polimi.ingsw.scenario;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.lobby.LobbyControllerImpl;
import it.polimi.ingsw.server.network.ConnectionLifecycleHandler;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.server.network.ServerRoomDirectory;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.JoinRoomRequest;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import it.polimi.ingsw.testutil.RecordingClientEventSink;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Method;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * End-to-end scenarios for the suspend-timeout side of the "resilience to
 * disconnections" feature (FA4), exercised through the REAL production
 * wiring ({@link ServerConnectionRegistry}, {@link ServerRoomDirectory},
 * {@link LobbyControllerImpl}, {@link ConnectionLifecycleHandler}) — the only
 * mock is {@link LobbyView}.
 *
 * <p>This class deliberately does NOT use the
 * {@code ConfigLoader} reflection-override-at-class-load pattern from
 * {@code HeartbeatAndReconnectionTest}.
 * {@code ConnectionLifecycleHandler.SUSPEND_TIMEOUT_SECONDS} is a
 * {@code private static final long} initialised once from
 * {@code match.suspend.timeout.seconds} (default 60) the first time
 * {@link ConnectionLifecycleHandler} is loaded in the JVM. Maven Surefire
 * runs this whole module in one shared JVM, and other test classes
 * (e.g. {@code HeartbeatAndReconnectionTest}) already construct
 * {@link ConnectionLifecycleHandler} instances without overriding
 * {@code match.suspend.timeout.seconds} — so by the time a
 * {@code @BeforeAll} here could run, that static field may already be
 * permanently fixed at 60, depending on test execution order. Relying on
 * that order would make this test flaky.
 *
 * <p>Instead:
 * <ul>
 *   <li>Timer <em>cancellation</em> is verified the same way as
 *       {@code DisconnectReconnectScenarioTest}: a real disconnect arms the
 *       timer, and a real reconnect must cancel it — observable via the
 *       {@code MATCH_RESUMED} broadcast (which {@link ConnectionLifecycleHandler#onPlayerReconnected}
 *       only sends when {@code cancelSuspendTimer} returned {@code true}).
 *       No waiting for the real 60s timeout is needed.</li>
 *   <li>Timer <em>expiry</em> is verified by invoking the private
 *       {@code declareTimeoutWinner(RoomId)} method directly via reflection
 *       (methods, not {@code static final} fields, so no JVM constant-folding
 *       concerns) after a real disconnect has put the room into a suspended
 *       state with a sole survivor. This tests the exact logic the scheduled
 *       task would run on expiry, deterministically and without waiting.</li>
 * </ul>
 */
class MatchSuspensionTimeoutScenarioTest {

    private ServerRoomDirectory directory;
    private ServerConnectionRegistry registry;
    private LobbyView lobbyView;
    private LobbyControllerImpl lobbyController;
    private ConnectionLifecycleHandler handler;
    private RoomId roomId;

    private RecordingClientEventSink aliceSink;
    private ConnectionId bobConn;

    @BeforeEach
    void setUp() {
        directory = new ServerRoomDirectory();
        registry = new ServerConnectionRegistry();
        lobbyView = mock(LobbyView.class);
        lobbyController = new LobbyControllerImpl(directory, lobbyView, registry);
        handler = new ConnectionLifecycleHandler(registry, directory, lobbyController);
        lobbyController.setLifecycleHandler(handler);
        handler.setLobbyView(lobbyView);

        roomId = lobbyController.createRoom(new CreateRoomRequest("alice", 2));
        lobbyController.joinRoom(new JoinRoomRequest("bob", roomId));

        aliceSink = new RecordingClientEventSink();
        ConnectionId aliceConn = new ConnectionId("alice-conn-1");
        registry.register(aliceConn, "alice", aliceSink, TransportType.TCP);
        registry.bindRoom(aliceConn, roomId);

        RecordingClientEventSink bobSink = new RecordingClientEventSink();
        bobConn = new ConnectionId("bob-conn-1");
        registry.register(bobConn, "bob", bobSink, TransportType.TCP);
        registry.bindRoom(bobConn, roomId);

        lobbyController.markReady("alice", roomId, true);
        lobbyController.markReady("bob", roomId, true);
        lobbyController.startRoom("alice", roomId);

        // Past color-choice into the placement round, same as
        // DisconnectReconnectScenarioTest — not strictly required for the
        // suspend-timer assertions, but keeps the controller in a realistic
        // mid-game state for declareTimeoutWinner's terminateMatch call.
        GameStateController ctrl = directory.getController(roomId).orElseThrow();
        ctrl.handleColorChoice("alice", Color.RED);
        ctrl.handleColorChoice("bob", Color.BLUE);

        aliceSink.reset();
        bobSink.reset();
    }

    @Test
    @DisplayName("Disconnect arms a suspend timer, and reconnecting before it fires cancels it and broadcasts MATCH_RESUMED")
    void reconnectCancelsThePendingSuspendTimerAndResumesTheMatch() {
        // 1. bob disconnects -> activeCount == 1 -> match suspends and a
        // suspend timer is armed (startSuspendTimer).
        handler.onConnectionLost(bobConn);
        assertTrue(aliceSink.has("MATCH_SUSPENDED"),
                "Disconnecting down to one connected player must suspend the match.");

        registry.unregister(bobConn);
        assertEquals(roomId, registry.getZombieRoomFor("bob").orElse(null),
                "A zombie-room record must exist for bob after unregister.");

        aliceSink.reset();

        // 2. bob reconnects on a new connection well before any real timeout
        // (milliseconds elapsed, never close to even a misconfigured short
        // timeout). onPlayerReconnected calls cancelSuspendTimer(roomId); if
        // it returns true (a timer WAS pending), MATCH_RESUMED is broadcast.
        RecordingClientEventSink bobNewSink = new RecordingClientEventSink();
        ConnectionId bobConn2 = new ConnectionId("bob-conn-2");
        registry.register(bobConn2, "bob", bobNewSink, TransportType.TCP);

        boolean reconnected = lobbyController.reconnect("bob", roomId);
        assertTrue(reconnected, "Reconnect must succeed while the zombie room matches.");

        // 3. MATCH_RESUMED is only broadcast when cancelSuspendTimer(roomId)
        // returned true — i.e. a suspend timer was indeed pending from step 1
        // and got cancelled here. This is the deterministic, time-independent
        // proof that timer cancellation works.
        assertTrue(aliceSink.has("MATCH_RESUMED"),
                "MATCH_RESUMED must be broadcast, proving the pending suspend timer was cancelled on reconnect.");
        assertTrue(bobNewSink.has("MATCH_RESUMED"),
                "bob's new sink must also observe MATCH_RESUMED after reconnecting.");

        // The room/controller must still be alive (not torn down) since the
        // match resumed normally rather than timing out.
        assertTrue(directory.getRoom(roomId).isPresent(), "Room must still exist after a successful reconnect.");
        assertTrue(directory.getController(roomId).isPresent(), "Controller must still exist after a successful reconnect.");
    }

    @Test
    @DisplayName("When the suspend timeout fires, the sole survivor is declared the winner via MATCH_TERMINATED and the room is closed")
    void suspendTimeoutDeclaresSoleSurvivorWinnerAndClosesTheRoom() throws Exception {
        // 1. bob disconnects -> activeCount == 1 -> match suspends, alice
        // remains the sole connection bound to roomId, and a suspend timer
        // is armed (which we will not wait for).
        handler.onConnectionLost(bobConn);
        assertTrue(aliceSink.has("MATCH_SUSPENDED"), "Match must be suspended after bob's disconnect.");

        registry.unregister(bobConn);

        aliceSink.reset();

        // 2. Invoke the private declareTimeoutWinner(RoomId) directly via
        // reflection. This is the exact method the suspend-timer scheduler
        // would invoke after SUSPEND_TIMEOUT_SECONDS — calling it directly
        // lets us assert the timeout-expiry LOGIC deterministically, without
        // waiting ~60s for the real timer and without depending on
        // cross-test-class load order to shorten SUSPEND_TIMEOUT_SECONDS
        // (which, being `private static final long`, is fixed at class-load
        // time and may already be 60 by the time this test runs).
        Method declareTimeoutWinner =
                ConnectionLifecycleHandler.class.getDeclaredMethod("declareTimeoutWinner", RoomId.class);
        declareTimeoutWinner.setAccessible(true);
        declareTimeoutWinner.invoke(handler, roomId);

        // 3. MATCH_TERMINATED must be broadcast to the room with a reason
        // naming "alice" (the sole remaining connected player) as the winner.
        assertTrue(aliceSink.has("MATCH_TERMINATED"),
                "MATCH_TERMINATED must be broadcast when the suspend timeout fires.");
        NetworkResponse terminated = aliceSink.allOf("MATCH_TERMINATED").get(0);
        Object reason = terminated.payload().get("reason");
        assertNotNull(reason, "MATCH_TERMINATED payload must include a reason.");
        assertTrue(reason.toString().contains("alice"),
                "The termination reason must name the sole survivor 'alice', was: " + reason);

        // 4. The room must be torn down: closeRoom removes both the
        // GameRoomContext and the stored GameStateController.
        assertTrue(directory.getRoom(roomId).isEmpty(),
                "The room must be closed (removed from the directory) after a timeout-declared win.");
        assertTrue(directory.getController(roomId).isEmpty(),
                "The controller must be removed from the directory after the room is closed.");

        // 5. The LobbyView must be told the room closed.
        verify(lobbyView).notifyRoomClosed(roomId);
    }

    @Test
    @DisplayName("In a 3-player room, MATCH_SUSPENDED only fires after the second disconnect drops activeCount to 1")
    void threePlayerRoomSuspendsOnlyAfterSecondDisconnect() {
        // Build a fresh 3-player room: alice, bob, carol.
        ServerRoomDirectory dir3 = new ServerRoomDirectory();
        ServerConnectionRegistry reg3 = new ServerConnectionRegistry();
        LobbyView view3 = mock(LobbyView.class);
        LobbyControllerImpl lobby3 = new LobbyControllerImpl(dir3, view3, reg3);
        ConnectionLifecycleHandler handler3 = new ConnectionLifecycleHandler(reg3, dir3, lobby3);
        lobby3.setLifecycleHandler(handler3);
        handler3.setLobbyView(view3);

        RoomId room3 = lobby3.createRoom(new CreateRoomRequest("alice", 3));
        lobby3.joinRoom(new JoinRoomRequest("bob", room3));
        lobby3.joinRoom(new JoinRoomRequest("carol", room3));

        RecordingClientEventSink alice3 = new RecordingClientEventSink();
        ConnectionId aliceConn3 = new ConnectionId("alice3-conn");
        reg3.register(aliceConn3, "alice", alice3, TransportType.TCP);
        reg3.bindRoom(aliceConn3, room3);

        RecordingClientEventSink bob3 = new RecordingClientEventSink();
        ConnectionId bobConn3 = new ConnectionId("bob3-conn");
        reg3.register(bobConn3, "bob", bob3, TransportType.TCP);
        reg3.bindRoom(bobConn3, room3);

        RecordingClientEventSink carol3 = new RecordingClientEventSink();
        ConnectionId carolConn3 = new ConnectionId("carol3-conn");
        reg3.register(carolConn3, "carol", carol3, TransportType.TCP);
        reg3.bindRoom(carolConn3, room3);

        lobby3.markReady("alice", room3, true);
        lobby3.markReady("bob", room3, true);
        lobby3.markReady("carol", room3, true);
        lobby3.startRoom("alice", room3);

        alice3.reset();
        bob3.reset();
        carol3.reset();

        // First disconnect: bob leaves. activeCount drops from 3 to 2
        // (alice + carol still connected), which is > 1, so the match must
        // NOT suspend yet.
        handler3.onConnectionLost(bobConn3);
        reg3.unregister(bobConn3);

        assertTrue(alice3.has("PLAYER_DISCONNECTED"), "PLAYER_DISCONNECTED must be broadcast for bob's disconnect.");
        assertFalse(alice3.has("MATCH_SUSPENDED"),
                "With 2 of 3 players still connected, the match must NOT suspend after the first disconnect.");
        assertFalse(carol3.has("MATCH_SUSPENDED"),
                "With 2 of 3 players still connected, the match must NOT suspend after the first disconnect.");

        // Second disconnect: carol leaves. activeCount drops from 2 to 1
        // (only alice left), which IS == 1, so the match must now suspend.
        handler3.onConnectionLost(carolConn3);
        reg3.unregister(carolConn3);

        assertTrue(alice3.has("MATCH_SUSPENDED"),
                "With only 1 of 3 players left connected (activeCount == 1), the match must now suspend.");

        // Sanity: two distinct PLAYER_DISCONNECTED events were broadcast (bob, then carol).
        assertEquals(2, alice3.count("PLAYER_DISCONNECTED"),
                "Exactly two PLAYER_DISCONNECTED events expected: one for bob, one for carol.");
    }
}
