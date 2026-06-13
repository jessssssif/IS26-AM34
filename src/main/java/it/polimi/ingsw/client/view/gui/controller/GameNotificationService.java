package it.polimi.ingsw.client.view.gui.controller;

import java.util.function.BiConsumer;

/**
 * Singleton router that delivers in-game notifications to the active
 * {@link GameSceneController}.
 *
 * <p>When the game scene is active it registers a handler; all other
 * scenes clear it. Callers outside the game (e.g. {@link
 * it.polimi.ingsw.client.view.GuiClientView}) deliver notifications via
 * the static {@link #post} method, and the service silently drops messages
 * if no handler is registered (i.e. the player is on a non-game screen where
 * game event notifications are irrelevant).
 */
public class GameNotificationService {

    /** (message, isError) → rendered inside the game scene. */
    private static volatile BiConsumer<String, Boolean> handler;

    private GameNotificationService() {}

    /** Called by {@link GameSceneController} when it becomes active. */
    static void register(BiConsumer<String, Boolean> h) {
        handler = h;
    }

    /** Called by {@link GameSceneController} when it is torn down. */
    static void unregister() {
        handler = null;
    }

    /**
     * Posts a notification. If the game scene is not active the message
     * is silently dropped — callers that need a guaranteed fallback
     * (e.g. fatal errors) should keep their own Alert logic.
     *
     * @param message text to display
     * @param isError {@code true} → red text; {@code false} → normal
     */
    public static void post(String message, boolean isError) {
        BiConsumer<String, Boolean> h = handler;
        if (h != null) h.accept(message, isError);
    }
}
