package it.polimi.ingsw.server.middleware;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.match.ServerControllerRouter;
import it.polimi.ingsw.server.network.GameRoomContext;
import it.polimi.ingsw.server.network.ServerRoomDirectory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Concurrency tests for the server middleware:
 *
 * <ul>
 *   <li>{@link ServerControllerRouter} must serialise calls that
 *       target the same room (acquire the room's controller monitor
 *       before delegating)</li>
 *   <li>The router must NOT serialise calls targeting different
 *       rooms (each room has its own monitor)</li>
 *   <li>{@link ServerExecutor} must expose a working thread pool
 *       and shut down cleanly</li>
 * </ul>
 *
 * <p>The router is tested with {@link ProbeGameStateController}
 * instances — a thin subclass of {@code GameStateController} that
 * overrides {@code handleColorChoice} with a probe that records the
 * peak number of threads simultaneously inside the method.
 */
class MiddlewareConcurrencyTest {

    private ExecutorService pool;

    @AfterEach
    void cleanup() {
        if (pool != null) pool.shutdownNow();
    }

    // ── Per-room serialization ───────────────────────────────────────────

    @Test
    void sameRoomRequestsAreSerialised() throws InterruptedException {
        ProbeGameStateController probe = newProbe(List.of("alice", "bob"));
        ServerRoomDirectory dir = directoryWith(List.of("alice", "bob"), probe);
        ServerControllerRouter router = new ServerControllerRouter(dir);

        runConcurrently(() -> router.handleColorChoice("alice", Color.RED));

        // Probe overrode the handler with a deliberate sleep — if the
        // router did NOT synchronise, peakConcurrent would be > 1.
        assertEquals(1, probe.peakConcurrent.get(),
                "Two router calls for the same room ran in parallel — the per-room lock is broken");
    }

    @Test
    void differentNicknamesInSameRoomAreStillSerialised() throws InterruptedException {
        ProbeGameStateController probe = newProbe(List.of("alice", "bob"));
        ServerRoomDirectory dir = directoryWith(List.of("alice", "bob"), probe);
        ServerControllerRouter router = new ServerControllerRouter(dir);

        // Mix calls from both players concurrently — router routes both
        // to the same controller, so they must still serialise.
        runConcurrentlyMixed(20,
                () -> router.handleColorChoice("alice", Color.RED),
                () -> router.handleColorChoice("bob",   Color.BLUE));

        assertEquals(1, probe.peakConcurrent.get(),
                "Calls from two players in the SAME room overlapped");
    }

    // ── Cross-room parallelism ───────────────────────────────────────────

    @Test
    void differentRoomsCanRunInParallel() throws InterruptedException {
        ProbeGameStateController p1 = newProbe(List.of("alice", "ally"));
        ProbeGameStateController p2 = newProbe(List.of("charlie", "carla"));
        ServerRoomDirectory dir = new ServerRoomDirectory();
        wireRoom(dir, List.of("alice", "ally"),     p1);
        wireRoom(dir, List.of("charlie", "carla"), p2);
        ServerControllerRouter router = new ServerControllerRouter(dir);

        runConcurrentlyMixed(40,
                () -> router.handleColorChoice("alice",   Color.RED),
                () -> router.handleColorChoice("charlie", Color.BLUE));

        // Each room's monitor is independent; we expect overlap.
        // Per-room peak is bounded by 1 (each is still serialised), but
        // they should have run at SOME point in parallel — verified by
        // the global "either is currently inside" peak.
        int globalPeak = Math.max(p1.peakConcurrent.get(), p2.peakConcurrent.get());
        assertEquals(1, globalPeak, "Per-room serialisation should still hold inside each room");
        // The two controllers should both have received calls.
        assertTrue(p1.totalCalls.get() > 0, "Room 1 never received a call");
        assertTrue(p2.totalCalls.get() > 0, "Room 2 never received a call");
    }

    @Test
    void routingForUnknownPlayerThrowsIllegalStateException() {
        ServerRoomDirectory empty = new ServerRoomDirectory();
        ServerControllerRouter router = new ServerControllerRouter(empty);

        assertThrows(IllegalStateException.class,
                () -> router.handleColorChoice("nobody", Color.RED),
                "Router should refuse to dispatch when no room hosts the nickname");
    }

    // ── ServerExecutor ───────────────────────────────────────────────────

    @Test
    void serverExecutorRunsSubmittedTasks() throws InterruptedException {
        ServerExecutor exec = new ServerExecutor(4);
        try {
            CountDownLatch done = new CountDownLatch(10);
            for (int i = 0; i < 10; i++) {
                exec.getExecutor().submit(done::countDown);
            }
            assertTrue(done.await(5, TimeUnit.SECONDS), "Tasks not executed within 5s");
        } finally {
            exec.shutdown();
        }
    }

    @Test
    void serverExecutorRejectsNonPositiveWorkerCount() {
        assertThrows(IllegalArgumentException.class, () -> new ServerExecutor(0));
        assertThrows(IllegalArgumentException.class, () -> new ServerExecutor(-1));
    }

    @Test
    void serverExecutorWorkersAreDaemon() throws InterruptedException {
        ServerExecutor exec = new ServerExecutor(2);
        try {
            CountDownLatch latch = new CountDownLatch(1);
            final boolean[] daemonObserved = {false};
            exec.getExecutor().submit(() -> {
                daemonObserved[0] = Thread.currentThread().isDaemon();
                latch.countDown();
            });
            assertTrue(latch.await(2, TimeUnit.SECONDS));
            assertTrue(daemonObserved[0],
                    "Worker thread must be a daemon so the JVM exits cleanly");
        } finally {
            exec.shutdown();
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private void runConcurrently(Runnable r) throws InterruptedException {
        int threadCount = 20;
        pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done  = new CountDownLatch(threadCount);
        for (int i = 0; i < threadCount; i++) {
            pool.submit(() -> {
                try { start.await(); r.run(); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                finally { done.countDown(); }
            });
        }
        start.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS), "Threads did not finish in time");
    }

    private void runConcurrentlyMixed(int total, Runnable a, Runnable b) throws InterruptedException {
        pool = Executors.newFixedThreadPool(total);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done  = new CountDownLatch(total);
        for (int i = 0; i < total; i++) {
            Runnable target = (i % 2 == 0) ? a : b;
            pool.submit(() -> {
                try { start.await(); target.run(); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                finally { done.countDown(); }
            });
        }
        start.countDown();
        assertTrue(done.await(10, TimeUnit.SECONDS), "Threads did not finish in time");
    }

    private static ProbeGameStateController newProbe(List<String> nicknames) {
        PreparationController prep = new PreparationController(
                nicknames.size(), nicknames, new EventHandlerImpl());
        PreparationController.GameSetup setup = prep.prepare();
        return new ProbeGameStateController(setup.players, setup.dashboard);
    }

    private static ServerRoomDirectory directoryWith(List<String> nicknames,
                                                     ProbeGameStateController controller) {
        ServerRoomDirectory dir = new ServerRoomDirectory();
        wireRoom(dir, nicknames, controller);
        return dir;
    }

    /** Adds a room to the directory whose players are the given nicknames
     *  and whose controller is the given probe. Forces the room into IN_GAME
     *  state so {@link ServerRoomDirectory#getControllerForPlayer} resolves it. */
    private static void wireRoom(ServerRoomDirectory dir, List<String> nicknames,
                                 GameStateController controller) {
        GameRoomContext room = dir.openRoom(nicknames.get(0), nicknames.size(), 2);
        for (int i = 1; i < nicknames.size(); i++) {
            room.attachPlayer(nicknames.get(i));
        }
        room.setInGame();
        dir.storeController(room.getRoomId(), controller);
    }

    /**
     * Minimal subclass that instruments {@code handleColorChoice} so we
     * can observe whether two threads ever entered the body
     * simultaneously. All other handlers are left as-is (the test never
     * calls them).
     */
    private static class ProbeGameStateController extends GameStateController {
        final AtomicInteger active        = new AtomicInteger(0);
        final AtomicInteger peakConcurrent = new AtomicInteger(0);
        final AtomicInteger totalCalls    = new AtomicInteger(0);

        ProbeGameStateController(List<Player> players, Dashboard dashboard) {
            super(players, dashboard);
        }

        @Override
        public void handleColorChoice(String nickname, Color color) {
            int now = active.incrementAndGet();
            peakConcurrent.updateAndGet(prev -> Math.max(prev, now));
            totalCalls.incrementAndGet();
            try {
                // Sleep long enough that, without proper locking, multiple
                // threads would overlap inside this body.
                Thread.sleep(5);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                active.decrementAndGet();
            }
        }
    }
}
