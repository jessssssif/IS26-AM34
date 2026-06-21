package it.polimi.ingsw.client.view.gui;

import org.junit.jupiter.api.Test;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link GuiBackgroundExecutor}, the single daemon worker shared
 * by every JavaFX scene for short background tasks.
 *
 * <p>Covers: submitted tasks actually execute, they run on a different
 * thread than the caller (off-loading from the JavaFX EDT is the whole
 * point of this class), exceptions thrown by a task are surfaced through
 * the returned {@link Future} rather than silently swallowed, and the
 * worker thread is a daemon (so it never keeps the JVM alive on its own).
 *
 * <p>No JavaFX toolkit is required: the class only wraps a plain
 * {@link java.util.concurrent.ExecutorService}, so it can be exercised
 * directly from the calling test thread.
 */
class GuiBackgroundExecutorTest {

    @Test
    void submittedRunnableEventuallyRuns() throws Exception {
        AtomicBoolean ran = new AtomicBoolean(false);
        Future<?> future = GuiBackgroundExecutor.submit(() -> ran.set(true));

        future.get(2, TimeUnit.SECONDS);

        assertTrue(ran.get(), "submitted task should have run");
    }

    @Test
    void taskRunsOnADifferentThreadThanTheCaller() throws Exception {
        Thread callingThread = Thread.currentThread();
        AtomicReference<Thread> executingThread = new AtomicReference<>();

        Future<?> future = GuiBackgroundExecutor.submit(() -> executingThread.set(Thread.currentThread()));
        future.get(2, TimeUnit.SECONDS);

        assertNotNull(executingThread.get(), "task should have recorded its executing thread");
        assertNotEquals(callingThread, executingThread.get(),
                "background task must not run on the calling thread");
    }

    @Test
    void workerThreadIsNamedAndDaemon() throws Exception {
        AtomicReference<Thread> executingThread = new AtomicReference<>();
        GuiBackgroundExecutor.submit(() -> executingThread.set(Thread.currentThread()))
                .get(2, TimeUnit.SECONDS);

        Thread worker = executingThread.get();
        assertEquals("gui-bg-worker", worker.getName());
        assertTrue(worker.isDaemon(), "worker thread must be a daemon so it never blocks JVM shutdown");
    }

    @Test
    void exceptionThrownByTaskIsSurfacedThroughTheFuture() {
        Future<?> future = GuiBackgroundExecutor.submit(() -> {
            throw new IllegalStateException("boom");
        });

        ExecutionException ex = assertThrows(ExecutionException.class,
                () -> future.get(2, TimeUnit.SECONDS));
        assertTrue(ex.getCause() instanceof IllegalStateException);
        assertEquals("boom", ex.getCause().getMessage());
    }

    @Test
    void multipleTasksRunSequentiallyOnTheSingleWorker() throws Exception {
        // The executor is a single-thread pool: two tasks submitted back to
        // back must not run concurrently. Use a latch to prove the first
        // task's effect is visible before the second one starts.
        CountDownLatch firstStarted = new CountDownLatch(1);
        AtomicBoolean secondSawFirstComplete = new AtomicBoolean(false);
        AtomicBoolean firstComplete = new AtomicBoolean(false);

        Future<?> f1 = GuiBackgroundExecutor.submit(() -> {
            firstStarted.countDown();
            firstComplete.set(true);
        });
        Future<?> f2 = GuiBackgroundExecutor.submit(() -> secondSawFirstComplete.set(firstComplete.get()));

        f1.get(2, TimeUnit.SECONDS);
        f2.get(2, TimeUnit.SECONDS);

        assertTrue(secondSawFirstComplete.get(),
                "second task must observe the first task's completed effects (single-threaded worker)");
    }

    @Test
    void cancellingABeforeItRunsThrowsCancellationOnGet() {
        // Best-effort: schedule several tasks so there's a reasonable chance
        // a later one is still queued, then cancel it. If it already started
        // running (race), cancel() returns false and we simply skip the
        // get()-throws assertion rather than flake.
        CountDownLatch blocker = new CountDownLatch(1);
        GuiBackgroundExecutor.submit(() -> {
            try {
                //noinspection ResultOfMethodCallIgnored
                blocker.await(500, TimeUnit.MILLISECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        });

        Future<?> queued = GuiBackgroundExecutor.submit(() -> { /* no-op */ });
        boolean cancelled = queued.cancel(false);
        blocker.countDown();

        if (cancelled) {
            assertThrows(java.util.concurrent.CancellationException.class, () -> queued.get(2, TimeUnit.SECONDS));
        } else {
            // Task had already started/finished before cancel(); nothing to assert.
            assertDoesNotThrowOnTimeout(queued);
        }
    }

    private static void assertDoesNotThrowOnTimeout(Future<?> future) {
        try {
            future.get(2, TimeUnit.SECONDS);
        } catch (ExecutionException | TimeoutException | InterruptedException e) {
            throw new AssertionError("unexpected failure", e);
        }
    }
}
