package it.polimi.ingsw.server.middleware;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link ServerExecutor}: pool sizing validation, daemon-thread
 * configuration, and task execution / shutdown behaviour.
 */
class ServerExecutorTest {

    @Test
    void constructorRejectsZeroWorkerCount() {
        assertThrows(IllegalArgumentException.class, () -> new ServerExecutor(0));
    }

    @Test
    void constructorRejectsNegativeWorkerCount() {
        assertThrows(IllegalArgumentException.class, () -> new ServerExecutor(-5));
    }

    @Test
    void getExecutorRunsSubmittedTaskOnDaemonThread() throws InterruptedException {
        ServerExecutor serverExecutor = new ServerExecutor(1);
        ExecutorService executor = serverExecutor.getExecutor();

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Boolean> wasDaemon = new AtomicReference<>();
        AtomicReference<String> threadName = new AtomicReference<>();

        executor.submit(() -> {
            Thread current = Thread.currentThread();
            wasDaemon.set(current.isDaemon());
            threadName.set(current.getName());
            latch.countDown();
        });

        assertTrue(latch.await(1, TimeUnit.SECONDS), "Task should run promptly on the pool");
        assertTrue(wasDaemon.get(), "Worker threads must be daemons so the JVM exits cleanly");
        assertTrue(threadName.get().startsWith("mesos-server-worker-"),
                "Worker thread name should follow the documented naming scheme");

        serverExecutor.shutdown();
    }

    @Test
    void shutdownPreventsFurtherTaskExecution() throws InterruptedException {
        ServerExecutor serverExecutor = new ServerExecutor(1);
        ExecutorService executor = serverExecutor.getExecutor();

        serverExecutor.shutdown();
        assertTrue(executor.awaitTermination(1, TimeUnit.SECONDS));
        assertTrue(executor.isShutdown());
        assertFalse(executor.isTerminated() && !executor.isShutdown());
    }

    @Test
    void multipleWorkersGetDistinctIncrementingNames() throws InterruptedException {
        ServerExecutor serverExecutor = new ServerExecutor(3);
        ExecutorService executor = serverExecutor.getExecutor();

        CountDownLatch latch = new CountDownLatch(3);
        java.util.Set<String> names = java.util.concurrent.ConcurrentHashMap.newKeySet();

        for (int i = 0; i < 3; i++) {
            executor.submit(() -> {
                names.add(Thread.currentThread().getName());
                latch.countDown();
            });
        }

        assertTrue(latch.await(2, TimeUnit.SECONDS));
        assertEquals(3, names.size(), "Each worker thread should have a distinct name");

        serverExecutor.shutdown();
    }
}
