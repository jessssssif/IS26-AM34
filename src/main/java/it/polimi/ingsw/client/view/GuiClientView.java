package it.polimi.ingsw.client.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientModel;
import javafx.application.Platform;
import javafx.scene.control.Alert;

public class GuiClientView implements ClientView {


    @Override
    public void renderLobby(ClientLobbyModel model) {

        Platform.runLater(() -> {
            System.out.println("GUI: PREPARATION OF LOBBY");
           //todo
        });
    }

    @Override
    public void renderGame(ClientModel model) {
        Platform.runLater(() -> {
            System.out.println("GUI: PREPARATION OF THE GAMECENTER");
            //todo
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