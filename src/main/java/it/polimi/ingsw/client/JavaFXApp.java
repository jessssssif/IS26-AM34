package it.polimi.ingsw.client;

import it.polimi.ingsw.client.view.gui.RoomSceneController;
import it.polimi.ingsw.client.view.gui.controller.ColorChoiceController;
import it.polimi.ingsw.client.view.gui.controller.ConnectionSceneController;
import it.polimi.ingsw.client.view.gui.controller.GameSceneController;
import it.polimi.ingsw.client.view.gui.controller.LobbySceneController;
import it.polimi.ingsw.client.view.gui.view.*;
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

            // --- MOCK---
            // showConnectionScene();
            showGameScene();
            // ----------------------------

            mainStage.show();
        }
//        mainStage = primaryStage;
//        // Launch the application by showing the initial connection screen
//        showConnectionScene();
//        primaryStage.show();
//    }

    // ── Scene Navigation Methods ────────────────────────────────────────────
    public static void showConnectionScene() {
        ConnectionSceneController controller = new ConnectionSceneController();
        ConnectionSceneView view = new ConnectionSceneView(controller);

        Parent root = view.createContent();

        if (mainStage.getScene() == null) {
            mainStage.setScene(new Scene(root, 1024, 768));
        } else {
            mainStage.getScene().setRoot(root);
        }
        mainStage.setTitle("Mesos - Connect to Server");
        mainStage.centerOnScreen();
    }

    public static void showLobbyScene() {
        LobbySceneController controller = new LobbySceneController();
        LobbySceneView view = new LobbySceneView(controller);

        Parent root = view.createContent();

        if (mainStage.getScene() == null) {
            mainStage.setScene(new Scene(root, 1024, 768));
        } else {
            mainStage.getScene().setRoot(root);
        }
        mainStage.setTitle("Mesos - Lobby");
        mainStage.centerOnScreen();
    }
    public static void showRoomScene() {
        RoomSceneController controller = new RoomSceneController();
        RoomSceneView view = new RoomSceneView(controller);

        Parent root = view.createContent();

        if (mainStage.getScene() == null) {
            mainStage.setScene(new Scene(root, 1024, 768));
        } else {
            mainStage.getScene().setRoot(root);
        }

        mainStage.setTitle("Mesos - Waiting Room");
        mainStage.centerOnScreen();
    }
    public static void showColorChoiceScene() {

        ColorChoiceController controller = new ColorChoiceController();
        ColorChoiceView view = new ColorChoiceView(controller);

        Parent root = view.createContent();


        if (mainStage.getScene() == null) {
            mainStage.setScene(new Scene(root, 1024, 768));
        } else {
            mainStage.getScene().setRoot(root);
        }

        mainStage.setTitle("Mesos - Pick Color");
        mainStage.centerOnScreen();
    }


    public static void showGameScene() {
        //Todo
        GameSceneController controller = new GameSceneController();
        GameCenterSceneView view = new GameCenterSceneView(controller);

        Parent root = view.createContent();

        if (mainStage.getScene() == null) {
            mainStage.setScene(new Scene(root, 1280, 800));
        } else {
            mainStage.getScene().setRoot(root);
        }

        mainStage.setTitle("Mesos - Game Center (Mock Mode)");
        mainStage.centerOnScreen();
    }
    public static void showWinnerScene() {
        //Todo
    }


    private static void setRoot(String fxml, String title) throws Exception {
        FXMLLoader loader = new FXMLLoader(JavaFXApp.class.getResource(fxml));
        Parent root = loader.load();

        if (mainStage.getScene() == null) {
            mainStage.setScene(new Scene(root, 1024, 768));
        } else {
            mainStage.getScene().setRoot(root);
        }

        mainStage.setTitle(title);
        mainStage.centerOnScreen();
    }
}