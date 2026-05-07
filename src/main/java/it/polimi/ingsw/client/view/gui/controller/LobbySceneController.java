package it.polimi.ingsw.client.view.gui.controller;
import it.polimi.ingsw.client.JavaFXApp;

public class LobbySceneController {

    /**
     * Triggered when the user clicks the Refresh button.
     */
    public void handleRefresh() {
        System.out.println("Refreshing room list...");
        // TODO: Send network request to fetch the updated LobbyModel.
    }

    /**
     * Triggered when the user clicks Create Room.
     */
    public void handleCreateRoom() {
        System.out.println("Create New Room clicked.");
        // TODO: Send CreateRoomMessage to the server.

        try {
            JavaFXApp.showRoomScene();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * Triggered when the user selects a room and clicks Join.
     * * @param selectedRoomInfo The string representation of the selected room.
     */
    public void handleJoinRoom(String selectedRoomInfo) {
        System.out.println("Attempting to join: " + selectedRoomInfo);
        // TODO: Send JoinRoomMessage(roomId) to the server.

        try {
            JavaFXApp.showRoomScene();
        } catch (Exception e) {
            System.err.println("Failed to transition to Room Scene.");
            e.printStackTrace();
        }
    }

    /**
     * Triggered when the user clicks Disconnect/Back.
     */
    public void handleBack() {
        System.out.println("Returning to connection scene...");
        // TODO: Disconnect network socket if necessary.

        try {
            JavaFXApp.showConnectionScene();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}