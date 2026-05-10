package it.polimi.ingsw.client;

import it.polimi.ingsw.client.handler.ClientNetworkHandler;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientController;
import it.polimi.ingsw.client.match.ClientModel;
import it.polimi.ingsw.client.view.gui.controller.*;
import it.polimi.ingsw.client.view.gui.view.*;
import javafx.application.Application;
import javafx.application.Platform;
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
    private static ClientController clientController;
    private static ClientNetworkHandler networkHandler;
    private static ClientLobbyController lobbyController;
    private static ClientModel gameModel;
    private static ClientLobbyModel lobbyModel;

    public static void setNetworkComponents(ClientNetworkHandler nh, ClientLobbyController lc, ClientModel gm, ClientLobbyModel lm) {
        networkHandler = nh;
        lobbyController = lc;
        gameModel = gm;
        lobbyModel = lm;
    }

    @Override
    public void start(Stage primaryStage) throws Exception{
        mainStage = primaryStage;
        showConnectionScene();
        primaryStage.show();
    }

    // ── Scene Navigation Methods ────────────────────────────────────────────

    public static void showConnectionScene() {
        ConnectionSceneController controller = new ConnectionSceneController();
        ConnectionSceneView view = new ConnectionSceneView(controller);

        updateScene(view.createContent(), "Mesos - Connect to Server");
    }


    public static void showLobbyScene() {
        LobbySceneController controller = new LobbySceneController();
        controller.setDependencies(lobbyController, lobbyModel);
        LobbySceneView view = new LobbySceneView(controller, lobbyModel);

        updateScene(view.createContent(), "Mesos - Game Lobby");
    }

    public static void showRoomScene() {
        RoomSceneController controller = new RoomSceneController();
        controller.setDependencies(lobbyController, lobbyModel);
        RoomSceneView view = new RoomSceneView(controller, lobbyModel);

        updateScene(view.createContent(), "Mesos - Waiting Room");
    }

    public static void showColorChoiceScene() {
        ColorChoiceController controller = new ColorChoiceController();
        ColorChoiceView view = new ColorChoiceView(controller);

        if (clientController != null) {
            view.setNetworkController(clientController);
        }

        updateScene(view.createContent(), "Mesos - Pick Color");
    }

    public static void showGameScene(ClientModel model) {
        //todo
    }

    public static void showWinnerScene() {
        //todo
    }

    private static void updateScene(Parent root, String title) {
        Platform.runLater(() -> {
            if (mainStage.getScene() == null) {
                mainStage.setScene(new Scene(root, 1024, 768));
            } else {
                mainStage.getScene().setRoot(root);
            }
            mainStage.setTitle(title);
            mainStage.centerOnScreen();
        });
    }
}