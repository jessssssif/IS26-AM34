package it.polimi.ingsw.client;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Main class for the JavaFX application.
 * It manages the primary {@link Stage} and provides static methods
 * to handle transitions between different game scenes.
 */
public class JavaFXApp extends Application {
    private static Stage mainStage;

    @Override
    public void start(Stage primaryStage) throws Exception {
        mainStage = primaryStage;
        // Launch the application by showing the initial connection screen
        showConnectionScene();
        primaryStage.show();
    }

    // ── Scene Navigation Methods ────────────────────────────────────────────

    /**
     * Navigates to the connection scene where the user enters server details.
     * @throws Exception if the FXML file cannot be loaded[cite: 1].
     */
    public static void showConnectionScene() throws Exception {
        setRoot("/fxml/connection.fxml", "Mesos - Connect to Server");
    }

    /**
     * Navigates to the lobby scene to display the list of available rooms[cite: 1].
     * @throws Exception if the FXML file cannot be loaded.
     */
    public static void showLobbyScene() throws Exception {
        setRoot("/fxml/lobby.fxml", "Mesos - Lobby");
    }

    /**
     * Navigates to the room scene where players wait for the game to start[cite: 1].
     * @throws Exception if the FXML file cannot be loaded.
     */
    public static void showRoomScene() throws Exception {
        setRoot("/fxml/room.fxml", "Mesos - Waiting Room");
    }

    /**
     * Navigates to the scene where players choose their token color[cite: 1].
     * @throws Exception if the FXML file cannot be loaded.
     */
    public static void showColorChoiceScene() throws Exception {
        setRoot("/fxml/color_choice.fxml", "Mesos - Pick Color");
    }

    /**
     * Navigates to the main game center scene where the board is displayed[cite: 1].
     * @throws Exception if the FXML file cannot be loaded.
     */
    public static void showGameScene() throws Exception {
        setRoot("/fxml/game.fxml", "Mesos - Game Center");
    }

    /**
     * Navigates to the final winner scene to display scores and results[cite: 1].
     * @throws Exception if the FXML file cannot be loaded.
     */
    public static void showWinnerScene() throws Exception {
        setRoot("/fxml/winner.fxml", "Mesos - Results");
    }

    // ── Core Transition Logic ───────────────────────────────────────────────

    /**
     * Loads the specified FXML file and updates the root node of the current scene.
     *
     * @param fxml  Path to the FXML file (relative to the resources directory)[cite: 1].
     * @param title New title for the application window[cite: 1].
     * @throws Exception if there is an error during FXML loading.
     */
    private static void setRoot(String fxml, String title) throws Exception {
        FXMLLoader loader = new FXMLLoader(JavaFXApp.class.getResource(fxml));
        Parent root = loader.load();

        if (mainStage.getScene() == null) {
            // Create a new scene with a default game resolution on the first load[cite: 1]
            mainStage.setScene(new Scene(root, 1024, 768));
        } else {
            // For subsequent transitions, replace the root of the existing scene[cite: 1]
            mainStage.getScene().setRoot(root);
        }

        mainStage.setTitle(title);
        // Center the window on the screen after switching scenes[cite: 1]
        mainStage.centerOnScreen();
    }
}