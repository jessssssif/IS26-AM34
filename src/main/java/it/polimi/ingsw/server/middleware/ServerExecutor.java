package it.polimi.ingsw.server.middleware;

import it.polimi.ingsw.game.utility.ConfigLoader;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Shared server-side thread pool for dispatching client requests.
 * <p>
 * <p>Centralising the pool here (rather than per-transport) gives TCP
 * and RMI the same back-pressure characteristics and lets the worker
 * count be tuned from a single place. Daemon threads, so the JVM
 * exits cleanly even if {@link #shutdown()} is missed.
 */
public class ServerExecutor {

    private final ExecutorService executor;

    /**
     * Creates the pool with its worker count read from
     * {@code executor.workers} in {@code config.properties} (default 20).
     * This is the constructor {@code ServerMain} uses for the
     * process-wide pool shared by both transports.
     */
    public ServerExecutor() {
        this(ConfigLoader.getInt("executor.workers", 20));
    }

    /**
     * Creates the pool with an explicit worker count, primarily for tests
     * that want a small/deterministic pool.
     *
     * @param workerCount number of fixed daemon worker threads; must be positive
     * @throws IllegalArgumentException if {@code workerCount <= 0}
     */
    public ServerExecutor(int workerCount) {
        if (workerCount <= 0) {
            throw new IllegalArgumentException("workerCount must be positive");
        }
        this.executor = Executors.newFixedThreadPool(workerCount, daemonFactory());
    }

    /**
     * Returns the underlying executor that
     * {@link ServerRequestRouter#submitAsync} submits dispatch work to.
     *
     * @return the shared {@link ExecutorService}
     */
    public ExecutorService getExecutor() {
        return executor;
    }

    /**
     * Initiates an orderly shutdown of the pool: previously submitted tasks
     * run to completion, but no new tasks are accepted. Because the pool's
     * threads are daemon threads (see {@link #daemonFactory()}), calling
     * this is not required for the JVM to exit — it is provided mainly for
     * tests that want to release resources deterministically between runs.
     */
    public void shutdown() {
        executor.shutdown();
    }

    /**
     * Builds a {@link ThreadFactory} that names workers
     * {@code mesos-server-worker-N} (N from a shared, monotonically
     * increasing counter) and marks them as daemon threads, so an
     * un-shutdown pool never prevents JVM exit.
     */
    private static ThreadFactory daemonFactory() {
        AtomicLong counter = new AtomicLong();
        return runnable -> {
            Thread thread = new Thread(runnable, "mesos-server-worker-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }
}
