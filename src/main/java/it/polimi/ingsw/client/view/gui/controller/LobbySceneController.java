package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.JavaFXApp;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.protocol.RoomId;
import javafx.fxml.FXML;
import javafx.scene.control.ChoiceDialog;
import java.util.Optional;


public class LobbySceneController {

    private ClientLobbyController lobbyController;
    private ClientLobbyModel lobbyModel;

    public void setDependencies(ClientLobbyController controller, ClientLobbyModel model) {
        this.lobbyController = controller;
        this.lobbyModel = model;
    }

    public void handleRefresh() {
        System.out.println("Refreshing room list...");
        if (lobbyController != null) {
            lobbyController.refreshOpenRooms();
        }
    }

    public void handleCreateRoom() {
        ChoiceDialog<Integer> dialog = new ChoiceDialog<>(4, 2, 3, 4, 5);
        dialog.setTitle("Create New Room clicked");
        dialog.setHeaderText("Select the max player per room");
        dialog.setContentText("Please select the number of player:");

        Optional<Integer> result = dialog.showAndWait();
        result.ifPresent(count -> {
            System.out.println("GUI: Create " + count + " room");
            try {
                RoomId newRoomId = lobbyController.createRoom(count);
                JavaFXApp.showRoomScene();
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
    }

    public void handleJoinRoom(RoomSummaryView selectedRoomView) {
        if (selectedRoomView == null) return;

        System.out.println("GUI:Attempting to join: \" " + selectedRoomView.roomId());
        if (lobbyController != null) {
            lobbyController.joinRoom(selectedRoomView.roomId());
            try {
                JavaFXApp.showRoomScene();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    @FXML
    public void handleBack() {
        System.out.println("GUI: Returning to connection scene......");
        try {
            JavaFXApp.showConnectionScene();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}