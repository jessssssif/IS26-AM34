package it.polimi.ingsw.server.network;

import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.shared.lobby.LobbyController;
import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import it.polimi.ingsw.shared.transport.rmi.RemoteClientCallback;
import it.polimi.ingsw.shared.transport.rmi.RmiHeartbeatManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Field;
import java.rmi.RemoteException;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import it.polimi.ingsw.shared.lobby.CreateRoomRequest;
import it.polimi.ingsw.shared.lobby.JoinRoomRequest;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import java.util.List;

/**
 * Tests for the heartbeat / disconnect / reconnection mechanism.
 *
 * <p>Three layers under test:
 * <ul>
 *   <li>{@link ServerConnectionRegistry} — zombie-room bookkeeping so a
 *       reconnecting client can resume their game</li>
 *   <li>{@link ConnectionLifecycleHandler} — graceful ejection from a
 *       lobby/match when a connection is lost</li>
 *   <li>{@link RmiHeartbeatManager} — periodic PING + PONG tracking
 *       with timeout callback (RMI transport)</li>
 * </ul>
 *
 * <p>The heartbeat config (PING interval, PONG timeout) is read once
 * at class load. {@link #setupShortHeartbeat()} overrides the
 * {@link ConfigLoader} property map BEFORE any reference to
 * {@code RmiHeartbeatManager}, so the test can detect timeouts in
 * tens of milliseconds instead of seconds.
 */
class HeartbeatAndReconnectionTest {

    @BeforeAll
    static void setupShortHeartbeat() throws Exception {
        // Override config BEFORE any class references RmiHeartbeatManager
        // (its PING_INTERVAL / PONG_TIMEOUT are static finals).
        Field propertiesField = ConfigLoader.class.getDeclaredField("properties");
        propertiesField.setAccessible(true);
        Properties props = (Properties) propertiesField.get(null);
        props.setProperty("hb.enabled", "true");
        props.setProperty("hb.ping.ms", "30");
        props.setProperty("hb.timeout.ms", "200");
    }

    @AfterAll
    static void restoreHeartbeatDefaults() throws Exception {
        // Restore so subsequent test classes get the real config.
        Field propertiesField = ConfigLoader.class.getDeclaredField("properties");
        propertiesField.setAccessible(true);
        Properties props = (Properties) propertiesField.get(null);
        props.remove("hb.ping.ms");
        props.remove("hb.timeout.ms");
    }

    // ── ServerConnectionRegistry: zombie rooms / reconnection ────────────

    @Test
    void unregisterSavesZombieRoomForReconnect() {
        ServerConnectionRegistry reg = new ServerConnectionRegistry();
        ConnectionId connId = new ConnectionId("conn-1");
        RoomId roomId = new RoomId("room-A");

        reg.register(connId, "alice", new NoopSink(), TransportType.TCP);
        reg.bindRoom(connId, roomId);

        reg.unregister(connId);

        assertEquals(roomId, reg.getZombieRoomFor("alice").orElse(null),
                "After unregister, zombie room must be saved so reconnect can resume");
        assertTrue(reg.getNickname(connId).isEmpty(),
                "Connection itself should be gone from the registry");
    }

    @Test
    void zombieRoomIsClearedOnDemand() {
        ServerConnectionRegistry reg = new ServerConnectionRegistry();
        ConnectionId connId = new ConnectionId("conn-2");
        RoomId roomId = new RoomId("room-B");

        reg.register(connId, "bob", new NoopSink(), TransportType.TCP);
        reg.bindRoom(connId, roomId);
        reg.unregister(connId);

        assertTrue(reg.getZombieRoomFor("bob").isPresent());
        reg.clearZombieRoom("bob");
        assertTrue(reg.getZombieRoomFor("bob").isEmpty());
    }

    @Test
    void zombieRoomNotCreatedWhenNoRoomBound() {
        ServerConnectionRegistry reg = new ServerConnectionRegistry();
        ConnectionId connId = new ConnectionId("conn-3");
        reg.register(connId, "carol", new NoopSink(), TransportType.TCP);
        // No bindRoom — connection was in pre-room state
        reg.unregister(connId);

        assertTrue(reg.getZombieRoomFor("carol").isEmpty(),
                "Zombie room should only be created if the player was in a room");
    }

    @Test
    void reconnectKeepsNicknameAndRoom() {
        ServerConnectionRegistry reg = new ServerConnectionRegistry();

        // Initial connect + drop
        ConnectionId conn1 = new ConnectionId("conn-old");
        RoomId roomId = new RoomId("room-X");
        reg.register(conn1, "dave", new NoopSink(), TransportType.RMI);
        reg.bindRoom(conn1, roomId);
        reg.unregister(conn1);

        // Reconnect with a NEW ConnectionId
        ConnectionId conn2 = new ConnectionId("conn-new");
        reg.register(conn2, "dave", new NoopSink(), TransportType.RMI);
        // Server consults zombie record and re-binds the room
        RoomId resumed = reg.getZombieRoomFor("dave").orElseThrow();
        reg.bindRoom(conn2, resumed);
        reg.clearZombieRoom("dave");

        assertEquals(roomId, reg.getRoomOf(conn2).orElse(null),
                "After reconnect the new connection must point to the saved room");
        Set<ConnectionId> ids = reg.getConnectionIds("dave");
        assertEquals(Set.of(conn2), ids,
                "Old connection id must no longer be tracked for the nickname");
    }

    @Test
    void unknownNicknameYieldsNoZombieRoom() {
        ServerConnectionRegistry reg = new ServerConnectionRegistry();
        assertTrue(reg.getZombieRoomFor("ghost").isEmpty());
    }

    // ── ConnectionLifecycleHandler: pre-game disconnect ──────────────────

    @Test
    void preGameDisconnectDelegatesToLobbyLeaveRoom() {
        ServerConnectionRegistry reg = new ServerConnectionRegistry();
        ServerRoomDirectory dir = new ServerRoomDirectory();

        ConnectionId connId = new ConnectionId("c-pre");
        RoomId roomId = new RoomId("pre-room");
        reg.register(connId, "eve", new NoopSink(), TransportType.TCP);
        reg.bindRoom(connId, roomId);
        // Room is in pre-game state (no controller stored)
        dir.openRoom("eve", 2, 2);  // unrelated room object — handler only uses registry/director

        FakeLobbyController lobby = new FakeLobbyController();
        ConnectionLifecycleHandler handler = new ConnectionLifecycleHandler(reg, dir, lobby);

        handler.onConnectionLost(connId);

        assertEquals(1, lobby.leaveCalls,
                "Pre-game disconnect must call LobbyController.leaveRoom exactly once");
        assertEquals("eve", lobby.lastLeftNickname);
    }

    @Test
    void disconnectIsIdempotentForUnknownConnection() {
        ServerConnectionRegistry reg = new ServerConnectionRegistry();
        ServerRoomDirectory dir = new ServerRoomDirectory();
        FakeLobbyController lobby = new FakeLobbyController();
        ConnectionLifecycleHandler handler = new ConnectionLifecycleHandler(reg, dir, lobby);

        // Connection never existed → no exception, no lobby call
        assertDoesNotThrow(() -> handler.onConnectionLost(new ConnectionId("never-was")));
        assertEquals(0, lobby.leaveCalls);
    }

    @Test
    void disconnectIsIdempotentWhenCalledTwice() {
        ServerConnectionRegistry reg = new ServerConnectionRegistry();
        ServerRoomDirectory dir = new ServerRoomDirectory();
        FakeLobbyController lobby = new FakeLobbyController();
        ConnectionLifecycleHandler handler = new ConnectionLifecycleHandler(reg, dir, lobby);

        ConnectionId connId = new ConnectionId("c-dup");
        RoomId roomId = new RoomId("dup-room");
        reg.register(connId, "ivy", new NoopSink(), TransportType.TCP);
        reg.bindRoom(connId, roomId);

        handler.onConnectionLost(connId);
        reg.unregister(connId);

        // Second call: registry entry already gone → must be a no-op
        assertDoesNotThrow(() -> handler.onConnectionLost(connId));
    }

    @Test
    void nullConnectionIdIsIgnored() {
        ServerConnectionRegistry reg = new ServerConnectionRegistry();
        ServerRoomDirectory dir = new ServerRoomDirectory();
        FakeLobbyController lobby = new FakeLobbyController();
        ConnectionLifecycleHandler handler = new ConnectionLifecycleHandler(reg, dir, lobby);

        assertDoesNotThrow(() -> handler.onConnectionLost(null));
        assertEquals(0, lobby.leaveCalls);
    }

    // ── RmiHeartbeatManager: PING / PONG / timeout ───────────────────────

    @Test
    void recordPongPreventsTimeoutForThatNickname() throws InterruptedException {
        ConcurrentHashMap<String, RemoteClientCallback> clients = new ConcurrentHashMap<>();
        AtomicInteger timeouts = new AtomicInteger(0);
        CountDownLatch firstPing = new CountDownLatch(1);

        clients.put("alice", new CallbackProbe(firstPing));
        RmiHeartbeatManager mgr = new RmiHeartbeatManager(clients, n -> timeouts.incrementAndGet());

        try (ScheduledExecutorService pongPump = Executors.newSingleThreadScheduledExecutor()) {
            mgr.onClientRegister("alice");
            assertTrue(firstPing.await(2, TimeUnit.SECONDS), "Heartbeat scheduler never pinged");

            // Pong faster than the timeout, for ≥300ms. No timeout must fire
            // while pongs keep arriving.
            pongPump.scheduleAtFixedRate(() -> mgr.recordPong("alice"),
                    0, 5, TimeUnit.MILLISECONDS);
            Thread.sleep(300);

            assertEquals(0, timeouts.get(),
                    "Heartbeat must not fire timeout while pongs are arriving");
            pongPump.shutdownNow();
        } finally {
            mgr.shutdown();
        }
    }

    @Test
    void missingPongTriggersTimeoutCallback() throws InterruptedException {
        ConcurrentHashMap<String, RemoteClientCallback> clients = new ConcurrentHashMap<>();
        AtomicInteger timeouts = new AtomicInteger(0);
        CountDownLatch timeoutFired = new CountDownLatch(1);

        clients.put("bob", new SilentCallback());
        RmiHeartbeatManager mgr = new RmiHeartbeatManager(clients, n -> {
            timeouts.incrementAndGet();
            timeoutFired.countDown();
        });

        try {
            mgr.onClientRegister("bob");
            // Never call recordPong → after PONG_TIMEOUT the manager must fire
            assertTrue(timeoutFired.await(2, TimeUnit.SECONDS),
                    "Timeout callback should fire when no pong arrives");
            assertTrue(timeouts.get() >= 1);
        } finally {
            mgr.shutdown();
        }
    }

    @Test
    void remoteExceptionOnPingFiresTimeout() throws InterruptedException {
        ConcurrentHashMap<String, RemoteClientCallback> clients = new ConcurrentHashMap<>();
        CountDownLatch timeoutFired = new CountDownLatch(1);

        clients.put("charlie", new ThrowingCallback());
        RmiHeartbeatManager mgr = new RmiHeartbeatManager(clients, n -> timeoutFired.countDown());

        try {
            mgr.onClientRegister("charlie");
            assertTrue(timeoutFired.await(2, TimeUnit.SECONDS),
                    "RemoteException on ping must trigger an immediate timeout");
        } finally {
            mgr.shutdown();
        }
    }

    @Test
    void timeoutFiresAtMostOncePerClient() throws InterruptedException {
        ConcurrentHashMap<String, RemoteClientCallback> clients = new ConcurrentHashMap<>();
        AtomicInteger timeouts = new AtomicInteger(0);

        clients.put("dora", new SilentCallback());
        RmiHeartbeatManager mgr = new RmiHeartbeatManager(clients, n -> timeouts.incrementAndGet());

        try {
            mgr.onClientRegister("dora");
            // Wait long enough that the scheduler ticks multiple times
            Thread.sleep(500);
            assertEquals(1, timeouts.get(),
                    "Timeout callback must fire exactly once even with repeated ticks");
        } finally {
            mgr.shutdown();
        }
    }

    @Test
    void shutdownStopsScheduler() {
        ConcurrentHashMap<String, RemoteClientCallback> clients = new ConcurrentHashMap<>();
        RmiHeartbeatManager mgr = new RmiHeartbeatManager(clients, n -> { });
        assertDoesNotThrow(mgr::shutdown);
    }

    @Test
    void onUnregisterStopsTracking() throws InterruptedException {
        ConcurrentHashMap<String, RemoteClientCallback> clients = new ConcurrentHashMap<>();
        AtomicInteger timeouts = new AtomicInteger(0);

        // Register two clients; unregister one before the timeout window.
        clients.put("keep", new SilentCallback());
        clients.put("drop", new SilentCallback());
        RmiHeartbeatManager mgr = new RmiHeartbeatManager(clients, n -> timeouts.incrementAndGet());

        try {
            mgr.onClientRegister("keep");
            mgr.onClientRegister("drop");
            mgr.onClientUnregister("drop");
            // Remove from clients map so scheduler stops touching it
            clients.remove("drop");

            Thread.sleep(500);
            // Only 'keep' should have produced a timeout (no pong was sent)
            assertEquals(1, timeouts.get(),
                    "After unregister, that client's timeout must NOT fire");
        } finally {
            mgr.shutdown();
        }
    }

    // ── Test doubles ─────────────────────────────────────────────────────

    private static final class NoopSink implements ClientEventSink {
        @Override public void pushEvent(NetworkResponse event) { /* no-op */ }
    }

    private static final class FakeLobbyController implements LobbyController {
        int leaveCalls = 0;
        String lastLeftNickname;

        @Override public RoomId createRoom(CreateRoomRequest req) {
            return new RoomId("fake-created");
        }
        @Override public boolean joinRoom(JoinRoomRequest req) {
            return true;
        }
        @Override public boolean leaveRoom(String nickname, RoomId roomId) {
            leaveCalls++;
            lastLeftNickname = nickname;
            return true;
        }
        @Override public void markReady(String nickname, RoomId roomId, boolean ready) { }
        @Override public void startRoom(String nickname, RoomId roomId) { }
        @Override public boolean reconnect(String nickname, RoomId roomId) { return true; }
        @Override public List<RoomSummaryView> listOpenRooms() {
            return java.util.List.of();
        }
    }

    /** Callback that just counts pings — never throws, never pongs. */
    private static final class SilentCallback implements RemoteClientCallback {
        @Override public void onHeartbeatRequest() { /* swallow */ }
        @Override public void onServerEvent(NetworkResponse event) { }
    }

    /** Callback that throws on PING — simulates a dead RMI client. */
    private static final class ThrowingCallback implements RemoteClientCallback {
        @Override public void onHeartbeatRequest() throws RemoteException {
            throw new RemoteException("client gone");
        }
        @Override public void onServerEvent(NetworkResponse event) { }
    }

    /** Callback that latches on the first ping, then is silent. */
    private static final class CallbackProbe implements RemoteClientCallback {
        private final CountDownLatch firstPing;
        CallbackProbe(CountDownLatch firstPing) { this.firstPing = firstPing; }
        @Override public void onHeartbeatRequest() { firstPing.countDown(); }
        @Override public void onServerEvent(NetworkResponse event) { }
    }
}
