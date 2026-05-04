package it.polimi.ingsw.server.middleware;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Shared server-side thread pool for dispatching client requests.
 *
 * <p>Both the TCP and the RMI handler used to manage threading on their own
 * — RMI had a private fixed pool of 20, and TCP had no pool at all (every
 * request ran inline on the per-session read thread, blocking the next read
 * until the dispatcher returned). Centralising the pool here gives both
 * transports the same back-pressure characteristics and lets us tune the
 * worker count from a single place.
 *
 * <p>The pool uses daemon threads so the JVM can exit cleanly even if
 * {@link #shutdown()} is missed.
 */
public class ServerExecutor {

    private static final int DEFAULT_WORKER_COUNT = 20;

    private final ExecutorService executor;

    public ServerExecutor() {
        this(DEFAULT_WORKER_COUNT);
    }

    public ServerExecutor(int workerCount) {
        if (workerCount <= 0) {
            throw new IllegalArgumentException("workerCount must be positive");
        }
        this.executor = Executors.newFixedThreadPool(workerCount, daemonFactory());
    }

    public ExecutorService getExecutor() {
        return executor;
    }

    public void shutdown() {
        executor.shutdown();
    }

    public void shutdownNow() {
        executor.shutdownNow();
    }

    private static ThreadFactory daemonFactory() {
        AtomicLong counter = new AtomicLong();
        return runnable -> {
            Thread thread = new Thread(runnable, "mesos-server-worker-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }
}
