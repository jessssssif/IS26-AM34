package it.polimi.ingsw.client.view.gui;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Single daemon worker shared by every JavaFX scene for short
 * background tasks (network calls invoked from button handlers,
 * etc.). Lets controllers off-load work from the JavaFX EDT
 * without each one spawning its own thread.
 */
public final class GuiBackgroundExecutor {

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "gui-bg-worker");
        t.setDaemon(true);
        return t;
    });

    private GuiBackgroundExecutor() {}

    /**
     * Submits {@code task} to the shared single-thread daemon worker. Used
     * by scene controllers to run network calls (e.g. {@code VirtualServer}
     * methods) off the JavaFX Application Thread; controllers must still
     * marshal any resulting UI updates back via {@code Platform.runLater}.
     *
     * @param task the task to run in the background
     * @return a {@link Future} representing pending completion of {@code task}
     */
    public static Future<?> submit(Runnable task) {
        return WORKER.submit(task);
    }
}
