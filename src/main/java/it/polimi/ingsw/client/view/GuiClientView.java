package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchModel;
import javafx.application.Platform;
import javafx.scene.control.Alert;

/**
 * JavaFX implementation of {@link ClientView}.
 *
 * <p>Registered as listener on both {@link ClientLobbyModel} and
 * {@link ClientMatchModel}: when the model changes,
 * {@link #renderLobby}/{@link #renderGame} fire and pick the right
 * scene to display. Pure Observer pattern — the model never asks the
 * view about its state.
 */
public class GuiClientView implements ClientView {

    @Override
    public void renderLobby(ClientLobbyModel model) {
        System.out.println("GUI: PREPARATION OF LOBBY");
        Platform.runLater(() -> {
            try {
                if (model.getCurrentRoom() != null) {//se è già in una stanza
                    JavaFXApp.showRoomScene();
                } else {
                    JavaFXApp.showLobbyScene();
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
                    case CHOOSING_COLOR -> JavaFXApp.showColorChoiceScene();
                    case PLACE_TOTEM, TURN_ACTION, EXTRA_TURN_ACTION, WAITING ->
                            JavaFXApp.showGameScene(model);
                    case GAME_ENDED -> JavaFXApp.showWinnerScene();
                }
            } catch (Exception e) {
                onError("Game transition error: " + e.getMessage());
            }
        });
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