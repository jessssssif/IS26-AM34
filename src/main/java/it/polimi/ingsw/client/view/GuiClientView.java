package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.view.gui.controller.GameNotificationService;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JavaFX implementation of {@link ClientView}. Registered as listener
 * on both lobby and match models; {@link #renderLobby}/{@link #renderGame}
 * pick the right scene on model changes.
 *
 * <p>Info messages are routed to the in-game notification bar via
 * {@link GameNotificationService} when the game scene is active. If
 * no game scene is registered (lobby / room / connection screens) the
 * messages are silently dropped — they are game-event notifications
 * that are irrelevant outside the match. Errors always surface: inside
 * a game they appear in the notification bar (red); outside they fall
 * back to an Alert so the player never misses critical feedback.
 */
public class GuiClientView implements ClientView {

    private static final Logger LOGGER = Logger.getLogger(GuiClientView.class.getName());

    private enum SceneCategory { NONE, LOBBY, ROOM, COLOR_CHOICE, GAME, WINNER }

    private SceneCategory current = SceneCategory.NONE;

    /**
     * {@link ClientView} callback: the lobby model changed. Runs on the
     * JavaFX Application Thread via {@code Platform.runLater}.
     *
     * <p>No-op once the winner scene is showing ({@code current ==
     * WINNER}) — that screen owns the transition back to the lobby (see
     * {@link #onUserReturnedToLobby}). Otherwise:
     * <ul>
     *   <li>if {@link ClientLobbyModel#getCurrentRoom()} is set, shows the
     *       room scene (unless already in the colour-choice or game scene,
     *       which take priority over a stale room-update arriving mid-match);</li>
     *   <li>otherwise shows the lobby scene.</li>
     * </ul>
     * Any exception from the scene switch is logged and reported via
     * {@link #onError}.
     *
     * @param model the lobby model that changed
     */
    @Override
    public void renderLobby(ClientLobbyModel model) {
        System.out.println("GUI: PREPARATION OF LOBBY");
        Platform.runLater(() -> {
            try {
                if (current == SceneCategory.WINNER) return;
                if (model.getCurrentRoom() != null) {
                    if (current == SceneCategory.COLOR_CHOICE || current == SceneCategory.GAME) {
                        return;
                    }
                    switchTo(SceneCategory.ROOM, JavaFXApp::showRoomScene);
                } else {
                    switchTo(SceneCategory.LOBBY, JavaFXApp::showLobbyScene);
                }
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Failed to render lobby", e);
                onError("Failed to render lobby: " + e.getMessage());
            }
        });
    }

    /**
     * {@link ClientView} callback: the match model changed. Runs on the
     * JavaFX Application Thread via {@code Platform.runLater}.
     *
     * <p>No-op once the winner scene is showing. Otherwise switches scenes
     * based on {@link ClientMatchModel#getInteractionState()}:
     * <ul>
     *   <li>{@code CHOOSING_COLOR} &rarr; colour-choice scene;</li>
     *   <li>{@code PLACE_TOTEM}/{@code TURN_ACTION}/{@code EXTRA_TURN_ACTION}/
     *       {@code SUSPENDED} &rarr; game scene (the FA4 suspension overlay is
     *       rendered inside the game scene itself, see
     *       {@code GameSceneController#renderSuspensionOverlay});</li>
     *   <li>{@code WAITING} &rarr; game scene only if already in a match
     *       scene ({@link #inMatchScene()}) or {@link
     *       ClientMatchModel#getCurrentActor()} is set — the latter covers
     *       reconnecting mid-round into another player's turn;</li>
     *   <li>{@code GAME_ENDED} &rarr; winner scene, but only if already in a
     *       match scene, so a stale {@code GAME_ENDED} can't pull the player
     *       back from the lobby after {@link #onUserReturnedToLobby}.</li>
     * </ul>
     * Any exception from the scene switch is logged and reported via
     * {@link #onError}.
     *
     * @param model the match model that changed
     */
    @Override
    public void renderGame(ClientMatchModel model) {
        System.out.println("GUI: PREPARATION OF THE GAMECENTER");
        Platform.runLater(() -> {
            try {
                if (current == SceneCategory.WINNER) return;
                switch (model.getInteractionState()) {
                    case CHOOSING_COLOR ->
                            switchTo(SceneCategory.COLOR_CHOICE, JavaFXApp::showColorChoiceScene);
                    case PLACE_TOTEM, TURN_ACTION, EXTRA_TURN_ACTION, SUSPENDED ->
                            switchTo(SceneCategory.GAME, () -> JavaFXApp.showGameScene(model));
                    case WAITING -> {
                        // Enter the board when already in a match scene or when a
                        // live round is in progress (currentActor set) — the latter
                        // is the reconnect-into-opponent's-turn case. A post-game
                        // resetForLobby clears currentActor, so it can't pull us back.
                        if (inMatchScene() || model.getCurrentActor() != null) {
                            switchTo(SceneCategory.GAME, () -> JavaFXApp.showGameScene(model));
                        }
                    }
                    case GAME_ENDED -> {
                        // Open the end-game screen only from a game scene, so a
                        // lingering GAME_ENDED can't drag us back once in lobby.
                        if (inMatchScene()) {
                            switchTo(SceneCategory.WINNER, JavaFXApp::showWinnerScene);
                        }
                    }
                }
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Game transition error", e);
                onError("Game transition error: " + e.getMessage());
            }
        });
    }
    /**
     * Safely transitions the client view to a new scene category.
     *
     * <p>This method implements a transactional state update. It prevents redundant
     * transitions if the requested target is already active. It eagerly updates the
     * internal state before executing the UI rendering logic. If the scene rendering
     * (e.g., FXML loading) fails, it automatically rolls back the internal state to
     * the previous category to maintain consistency between the logical state machine
     * and the actual visible UI.
     *
     * @param target    the target {@link SceneCategory} to transition to
     * @param showScene a {@link Runnable} that encapsulates the UI logic required
     *                  to load and display the new scene
     * @throws RuntimeException if {@code showScene.run()} throws an exception;
     *                          the exception is rethrown after the state is rolled back
     */
    private void switchTo(SceneCategory target, Runnable showScene) {
        if (current == target) return;
        SceneCategory previous = current;
        current = target;
        try {
            showScene.run();
        } catch (Exception e) {
            current = previous;
            throw e;
        }
    }

    /** True when a match scene (board or color choice) is showing. */
    private boolean inMatchScene() {
        return current == SceneCategory.GAME || current == SceneCategory.COLOR_CHOICE;
    }

    /** Called by WinnerSceneController.handleBack to advance from WINNER
     *  to LOBBY without going through switchTo (the lobby scene is loaded
     *  directly by the button handler). */
    public void onUserReturnedToLobby() {
        current = SceneCategory.LOBBY;
    }

    @Override
    public void onError(String message) {
        // Try in-game notification bar first (red); fall back to Alert when outside the game.
        boolean posted = tryPost(message, true);
        if (!posted) {
            Platform.runLater(() -> {
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.setTitle("Error");
                alert.setContentText(message);
                alert.showAndWait();
            });
        }
    }

    @Override
    public void onInfo(String message) {
        // Route to in-game notification bar; silently drop when outside the game
        // (info messages are match-event notifications — irrelevant on other screens).
        tryPost(message, false);
    }

    /**
     * Attempts to post via {@link GameNotificationService}.
     * @return {@code true} if a handler was registered and the message was delivered.
     */
    private boolean tryPost(String message, boolean isError) {
        if (current == SceneCategory.GAME) {
            if (isError || isConnectivityMessage(message)) {
                GameNotificationService.post(message, isError);
            }
            return true;
        }
        if (current == SceneCategory.LOBBY || current == SceneCategory.ROOM) {
            GameNotificationService.post(message, isError);
            return true;
        }
        return false;
    }

    /** Messages the player must always see during a match, regardless of GUI verbosity. */
    private static boolean isConnectivityMessage(String msg) {
        if (msg == null) return false;
        String lo = msg.toLowerCase();
        return lo.contains("disconnected")
                || lo.contains("reconnected")
                || lo.contains("suspended")
                || lo.contains("resumed")
                || lo.contains("terminated");
    }
}
