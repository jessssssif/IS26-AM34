package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
import javafx.application.Platform;
import javafx.scene.control.Alert;

/**
 * JavaFX implementation of {@link ClientView}. Registered as listener
 * on both lobby and match models; {@link #renderLobby}/{@link #renderGame}
 * pick the right scene on model changes.
 */
public class GuiClientView implements ClientView {

    private enum SceneCategory { NONE, LOBBY, ROOM, COLOR_CHOICE, GAME, WINNER }

    private SceneCategory current = SceneCategory.NONE;

    @Override
    public void renderLobby(ClientLobbyModel model) {
        System.out.println("GUI: PREPARATION OF LOBBY");
        Platform.runLater(() -> {
            try {
                if (model.getCurrentRoom() != null) {
                    if (current == SceneCategory.COLOR_CHOICE || current == SceneCategory.GAME) {
                        return;
                    }
                    switchTo(SceneCategory.ROOM, JavaFXApp::showRoomScene);
                } else {
                    switchTo(SceneCategory.LOBBY, JavaFXApp::showLobbyScene);
                }
            } catch (Exception e) {
                onError("Failed to render lobby: " + e.getMessage());
            }
        });
    }

    @Override
    public void renderGame(ClientMatchModel model) {
        System.out.println("GUI: PREPARATION OF THE GAMECENTER");
        Platform.runLater(() -> {
            try {
                switch (model.getInteractionState()) {
                    case CHOOSING_COLOR ->
                            switchTo(SceneCategory.COLOR_CHOICE, JavaFXApp::showColorChoiceScene);
                    case PLACE_TOTEM, TURN_ACTION, EXTRA_TURN_ACTION, WAITING, SUSPENDED ->
                            switchTo(SceneCategory.GAME, () -> JavaFXApp.showGameScene(model));
                    case GAME_ENDED ->
                            switchTo(SceneCategory.WINNER, JavaFXApp::showWinnerScene);
                }
            } catch (Exception e) {
                onError("Game transition error: " + e.getMessage());
            }
        });
    }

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

    @Override
    public void onError(String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Error");
            alert.setContentText(message);
            alert.showAndWait();
        });
    }

    @Override
    public void onInfo(String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Information");
            alert.setContentText(message);
            alert.show();
        });
    }
}