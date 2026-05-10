package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.JavaFXApp;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.shared.protocol.RoomId;
import javafx.fxml.FXML;

public class RoomSceneController {

    private ClientLobbyController lobbyController;
    private ClientLobbyModel lobbyModel;

    public void setDependencies(ClientLobbyController controller, ClientLobbyModel model) {
        this.lobbyController = controller;
        this.lobbyModel = model;
    }


    public void handleReady() {
        RoomId currentRoomId = lobbyModel.getCurrentRoom();
        if (currentRoomId == null) return;

        boolean currentReadyState = lobbyModel.isCurrentUserReady();
        boolean nextState = !currentReadyState;

        System.out.println("Status updated: Player is now" + (nextState ? "READY" : "NOT READY"));
        lobbyController.setReady(currentRoomId, nextState);
    }

    public void handleStartGame() {
        if (lobbyModel.canCurrentHostStartRoom()) {
            System.out.println("Starting game! Transitioning to Color Choice...");
            lobbyController.startRoom(lobbyModel.getCurrentRoom());
        } else {
            System.out.println("Unable to start; insufficient players or you are not the room host.");
        }
    }

    public void handleLeave() {
        RoomId currentRoomId = lobbyModel.getCurrentRoom();
        if (currentRoomId != null) {
            System.out.println("Leaving room... returning to Lobby.");
            lobbyController.leaveRoom(currentRoomId);
            try {
                JavaFXApp.showLobbyScene();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}