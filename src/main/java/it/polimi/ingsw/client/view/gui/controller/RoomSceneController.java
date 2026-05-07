package it.polimi.ingsw.client.view.gui;

import it.polimi.ingsw.client.JavaFXApp;

/**
 * Controller class for the Room scene.
 * Handles the business logic when a user interacts with the RoomView components.
 */
public class RoomSceneController {

    /**
     * Triggered when the user clicks the "Ready" button.
     */
    public void handleReady() {
        System.out.println("Status updated: Player is now READY.");
        // TODO: Send ReadyMessage to the server to broadcast to other players.
    }

    /**
     * Triggered when the host decides to start the game.
     */
    public void handleStartGame() {
        System.out.println("Starting game! Transitioning to Color Choice...");
        // TODO: In a real networked scenario, the server dictates this transition
        // after verifying everyone is ready. We simulate it here.
        try {
            JavaFXApp.showColorChoiceScene();
        } catch (Exception e) {
            System.err.println("Failed to load Color Choice scene: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Triggered when the user wants to exit the current room.
     */
    public void handleLeave() {
        System.out.println("Leaving room... returning to Lobby.");
        // TODO: Send LeaveRoomMessage to the server.
        try {
            JavaFXApp.showLobbyScene();
        } catch (Exception e) {
            System.err.println("Failed to load Lobby scene: " + e.getMessage());
            e.printStackTrace();
        }
    }
}