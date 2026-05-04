package it.polimi.ingsw.client.view.gui;

import it.polimi.ingsw.client.JavaFXApp;
import javafx.fxml.FXML;
import javafx.scene.control.ListView;

public class RoomSceneController {

    @FXML
    private ListView<String> playerListView;

    @FXML
    public void initialize() {
        //todo
        playerListView.getItems().add("Player 1 (Host) - Ready");
        playerListView.getItems().add("Player 2 (You) - Not Ready");
        playerListView.getItems().add("Player 3 - Ready");
    }

    @FXML
    public void handleReady() {
        System.out.println("Clicked Ready!");
        playerListView.getItems().set(1, "Player 2 (You) - Ready");
    }

    @FXML
    public void handleStartGame() {
        System.out.println("Starting game! Going to Color Choice...");
        try {
            JavaFXApp.showColorChoiceScene();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void handleLeave() {
        System.out.println("Leaving room...");
        try {

            JavaFXApp.showLobbyScene();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}