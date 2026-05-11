package it.polimi.ingsw.client.bootstrap;

import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.client.view.GuiClientView;
import it.polimi.ingsw.client.view.gui.controller.ColorChoiceController;
import it.polimi.ingsw.client.view.gui.controller.ConnectionSceneController;
import it.polimi.ingsw.client.view.gui.controller.GameSceneController;
import it.polimi.ingsw.client.view.gui.controller.LobbySceneController;
import it.polimi.ingsw.client.view.gui.controller.RoomSceneController;
import it.polimi.ingsw.client.view.gui.controller.WinnerSceneController;
import it.polimi.ingsw.shared.protocol.TransportType;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * JavaFX entry point. Hosts the primary {@link Stage} and exposes
 * static scene-switching helpers used by the GUI controllers and by
 * the top-level {@link GuiClientView}.
 *
 * <p>The connection scene is shown first and runs the full backend
 * wiring on a worker thread when the user clicks Connect — see
 * {@link it.polimi.ingsw.client.view.gui.controller.ConnectionSceneController}.
 * After a successful connect, {@link #setNetworkComponents} stores the
 * live controllers + models and wires a {@link GuiClientView} as a
 * {@link ModelListener} on both models (Observer pattern), so scene
 * transitions follow model state.
 */
public class JavaFXApp extends Application {
    private static Stage mainStage;
    private static ClientMatchController matchController;
    private static ClientLobbyController lobbyController;
    private static ClientMatchModel gameModel;
    private static ClientLobbyModel lobbyModel;
    private static GuiClientView guiView;

    /**
     * Injection point for the nogui bootstrap. Stores the live
     * controllers + models and registers a {@link GuiClientView} as
     * listener on both models so scene transitions react to model
     * changes (Observer pattern).
     */
    @SuppressWarnings("unused") // public injection seam — called by bootstrap when wiring the GUI to the live backend
    public static void setNetworkComponents(ClientMatchController mc,
                                            ClientLobbyController lc,
                                            ClientMatchModel gm,
                                            ClientLobbyModel lm) {
        matchController = mc;
        lobbyController = lc;
        gameModel = gm;
        lobbyModel = lm;

        // Observer wire-up: top-level view reacts to model state.
        guiView = new GuiClientView();
        if (lm != null) lm.addListener(() -> guiView.renderLobby(lm));
        if (gm != null) gm.addListener(() -> guiView.renderGame(gm));
    }

    /** @return the GuiClientView (for {@link InfoListener} routing). May be null before the user connects. */
    @SuppressWarnings("unused") // called by bootstrap for InfoListener routing once GUI is wired
    public static GuiClientView getGuiView() {
        return guiView;
    }

    /**
     * Late-binds the in-match controller once the player has joined a
     * room that has transitioned to IN_GAME. The match controller
     * carries a {@link it.polimi.ingsw.shared.protocol.RoomId} that
     * only becomes known after create/join + start, so it can't be
     * built at connect time. The {@link ConnectionSceneController}
     * registers a listener on the lobby model that calls this method
     * the first time the room enters game state.
     */
    public static void setMatchController(ClientMatchController mc) {
        matchController = mc;
    }

    @Override
    public void start(Stage primaryStage) {
        mainStage = primaryStage;
        showConnectionScene();
        primaryStage.show();
    }

    /** Entry point for the JavaFX client. */
    public static void main(String[] args) {
        parseInitialArgs(args);
        launch(args);
    }

    // ── Pre-launch command-line parameters ─────────────────────────
    //
    // Optional values parsed from {@code main(args)} before the JavaFX
    // runtime starts. Read by {@link
    // it.polimi.ingsw.client.view.gui.controller.ConnectionSceneController}
    // to prefill the connection form. {@code null} means "no value
    // supplied" — the controller keeps its built-in defaults (TCP
    // dropdown, empty IP, empty nickname).

    private static TransportType initialTransport;
    private static String initialHost;
    private static String initialNickname;

    public static TransportType getInitialTransport() { return initialTransport; }
    public static String getInitialHost()             { return initialHost; }
    public static String getInitialNickname()         { return initialNickname; }

    /**
     * Parses the launch arguments before {@link Application#launch}.
     * Recognised flags: {@code --tcp}, {@code --rmi}, {@code --host H},
     * {@code --nickname N}. Anything else (including {@code --gui}
     * itself and {@code --port}) is ignored — the GUI derives the
     * port from the chosen transport and the user can still override
     * everything from the Connection scene.
     */
    private static void parseInitialArgs(String[] args) {
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--tcp" -> initialTransport = TransportType.TCP;
                case "--rmi" -> initialTransport = TransportType.RMI;
                case "--host" -> { if (i + 1 < args.length) initialHost = args[++i]; }
                case "--nickname" -> { if (i + 1 < args.length) initialNickname = args[++i]; }
                default -> { /* --gui, --cli, --port, unknown: ignored */ }
            }
        }
    }

    // ── Scene Navigation Methods ────────────────────────────────────────────

    public static void showConnectionScene() {
        try {
            FXMLLoader loader = new FXMLLoader(JavaFXApp.class.getResource("/fxml/connection.fxml"));
            Parent root = loader.load();
            updateScene(root, "Mesos - Connect to Server");
        } catch (java.io.IOException e) {
            System.err.println("[GUI] Failed to load connection.fxml: " + e.getMessage());
        }
    }

    public static void showLobbyScene() {
        try {
            FXMLLoader loader = new FXMLLoader(JavaFXApp.class.getResource("/fxml/lobby.fxml"));
            Parent root = loader.load();
            LobbySceneController c = loader.getController();
            c.setDependencies(lobbyController, lobbyModel);
            updateScene(root, "Mesos - Game Lobby");
        } catch (java.io.IOException e) {
            System.err.println("[GUI] Failed to load lobby.fxml: " + e.getMessage());
        }
    }

    public static void showRoomScene() {
        try {
            FXMLLoader loader = new FXMLLoader(JavaFXApp.class.getResource("/fxml/room.fxml"));
            Parent root = loader.load();
            RoomSceneController c = loader.getController();
            c.setDependencies(lobbyController, lobbyModel);
            updateScene(root, "Mesos - Waiting Room");
        } catch (java.io.IOException e) {
            System.err.println("[GUI] Failed to load room.fxml: " + e.getMessage());
        }
    }

    public static void showColorChoiceScene() {
        try {
            FXMLLoader loader = new FXMLLoader(JavaFXApp.class.getResource("/fxml/color_choice.fxml"));
            Parent root = loader.load();
            ColorChoiceController c = loader.getController();
            c.setMatchController(matchController);
            updateScene(root, "Mesos - Pick Color");
        } catch (java.io.IOException e) {
            System.err.println("[GUI] Failed to load color_choice.fxml: " + e.getMessage());
        }
    }

    public static void showGameScene(ClientMatchModel model) {
        try {
            FXMLLoader loader = new FXMLLoader(JavaFXApp.class.getResource("/fxml/game.fxml"));
            Parent root = loader.load();
            GameSceneController c = loader.getController();
            c.setDependencies(matchController, model != null ? model : gameModel);
            updateScene(root, "Mesos - Game");
        } catch (java.io.IOException e) {
            System.err.println("[GUI] Failed to load game.fxml: " + e.getMessage());
        }
    }

    public static void showWinnerScene() {
        try {
            FXMLLoader loader = new FXMLLoader(JavaFXApp.class.getResource("/fxml/winner.fxml"));
            Parent root = loader.load();
            WinnerSceneController c = loader.getController();
            c.setModel(gameModel);
            updateScene(root, "Mesos - Game Over");
        } catch (java.io.IOException e) {
            System.err.println("[GUI] Failed to load winner.fxml: " + e.getMessage());
        }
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
