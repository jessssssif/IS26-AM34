package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.JavaFXApp;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientModel;
import javafx.application.Platform;
import javafx.scene.control.Alert;

public class GuiClientView implements ClientView {


    @Override
    public void renderLobby(ClientLobbyModel model) {
        System.out.println("GUI: PREPARATION OF LOBBY");
        Platform.runLater(() -> {
            try {
                JavaFXApp.showLobbyScene();
            } catch (Exception e) {
                showError("Failed to load lobby: " + e.getMessage());
            }
        });
    }

    @Override
    public void renderGame(ClientModel model) {
        System.out.println("GUI: PREPARATION OF THE GAMECENTER");
        Platform.runLater(() -> {
                    try {
                        switch (model.getInteractionState()) {
                            case CHOOSING_COLOR -> JavaFXApp.showColorChoiceScene();
                            case PLACE_TOTEM, TURN_ACTION, EXTRA_TURN_ACTION, WAITING -> JavaFXApp.showGameScene();
                            case GAME_ENDED -> JavaFXApp.showWinnerScene();
                        }
                    } catch (Exception e) {
                        showError("Game transition error: " + e.getMessage());
                    }
                    });
    }

    @Override
    public void showError(String message) {
        Platform.runLater(() -> {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("ERROE");
            alert.setContentText(message);
            alert.showAndWait();
        });
    }

    @Override
    public void showInfo(String message) {
        //todo
    }
}