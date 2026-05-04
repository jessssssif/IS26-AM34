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

    public ServerExecutor() {
        this(ConfigLoader.getInt("executor.workers", 20));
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

    private static ThreadFactory daemonFactory() {
        AtomicLong counter = new AtomicLong();
        return runnable -> {
            Thread thread = new Thread(runnable, "mesos-server-worker-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }
}
