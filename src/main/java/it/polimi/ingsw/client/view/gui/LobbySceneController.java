package it.polimi.ingsw.client.view.gui;

import it.polimi.ingsw.client.JavaFXApp;
import javafx.fxml.FXML;
import javafx.scene.control.ListView;

public class LobbySceneController {

    @FXML
    private ListView<String> roomListView;

    @FXML
    public void initialize() {
        //todo
        roomListView.getItems().add("Test:Room 101 - PlayerA's Room (2/4)");
        roomListView.getItems().add("Test:Room 102 - PlayerB'S Room (1/3)");
    }

    @FXML
    public void handleRefresh() {
        System.out.println("Refreshing room list...");
        //todo
    }

    @FXML
    public void handleCreateRoom() {
        //todo
        System.out.println("Create New Room");
        handleJoinRoom();
    }

    @FXML
    public void handleJoinRoom() {
        //todo
        System.out.println("Joining room...");
        try {
            JavaFXApp.showRoomScene();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @FXML
    public void handleBack() {
        System.out.println("Returning to connection scene...");
        try {
            JavaFXApp.showConnectionScene();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}