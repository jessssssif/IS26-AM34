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

    public static Future<?> submit(Runnable task) {
        return WORKER.submit(task);
    }
}
