package it.polimi.ingsw.client.bootstrap;

import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.client.view.GuiClientView;
import it.polimi.ingsw.shared.protocol.ServerProxy;
import it.polimi.ingsw.client.view.gui.controller.ColorChoiceController;
import it.polimi.ingsw.client.view.gui.controller.ConnectionSceneController;
import it.polimi.ingsw.client.view.gui.controller.GameSceneController;
import it.polimi.ingsw.client.view.gui.controller.LobbySceneController;
import it.polimi.ingsw.client.view.gui.controller.RoomSceneController;
import it.polimi.ingsw.client.view.gui.controller.WinnerSceneController;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * JavaFX entry point. Hosts the primary {@link Stage} and exposes
 * static scene-switching helpers. The connection scene starts first
 * (see ConnectionSceneController); after Connect succeeds,
 * {@link #setNetworkComponents} wires a {@link GuiClientView} as a
 * {@link ModelListener} on both models so scenes follow model state.
 */
public class JavaFXApp extends Application {
    private static Stage mainStage;
    private static ClientMatchController matchController;
    private static ClientLobbyController lobbyController;
    private static ClientMatchModel gameModel;
    private static ClientLobbyModel lobbyModel;
    private static GuiClientView guiView;
    private static GameSceneController gameController;
    private static ServerProxy serverProxy;

    /** Bootstrap injection: stores controllers/models and registers a GuiClientView Observer. */
    @SuppressWarnings("unused") // public injection seam — called by bootstrap when wiring the GUI to the live backend
    public static void setNetworkComponents(GuiClientView view,
                                            ClientMatchController mc,
                                            ClientLobbyController lc,
                                            ClientMatchModel gm,
                                            ClientLobbyModel lm,
                                            ServerProxy sp) {
        matchController = mc;
        lobbyController = lc;
        gameModel = gm;
        lobbyModel = lm;
        serverProxy = sp;

        // Same instance used as InfoListener (onError/onInfo) and as model
        // observer, so its current-scene field stays consistent: errors during
        // a match route to the in-game bar, not to an Alert.
        guiView = view;
        if (lm != null) {
            lm.addListener(() -> guiView.renderLobby(lm));
            guiView.renderLobby(lm);
        }
        if (gm != null) gm.addListener(() -> guiView.renderGame(gm));
    }

    /** @return the GuiClientView (for {@link InfoListener} routing). May be null before the user connects. */
    @SuppressWarnings("unused") // called by bootstrap for InfoListener routing once GUI is wired
    public static GuiClientView getGuiView() {
        return guiView;
    }

    /** @return the lobby controller. May be null before the user connects. */
    public static ClientLobbyController getLobbyController() {
        return lobbyController;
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
        // If the board is already on screen (reconnect opened it before the
        // network was wired), push the controller into the live scene so its
        // action handlers stop reporting "Not connected".
        if (gameController != null) gameController.setMatchController(mc);
    }

    @Override
    public void start(Stage primaryStage) {
        mainStage = primaryStage;
        primaryStage.setOnCloseRequest(e -> notifyLeaveOnClose());
        showConnectionScene();
        primaryStage.show();
    }

    /**
     * Best-effort cleanup when the user closes the window:
     *  - In lobby/waiting room: send leaveRoom so the host slot is freed
     *    and the room can be reused or cleaned up.
     *  - In-game (CHOOSING_COLOR or any active interaction state): do NOT
     *    send leaveRoom — that would terminate the match for everyone.
     *    Per the rules, closing the window mid-match must be treated as a
     *    disconnect: the server's ConnectionLifecycleHandler will detect
     *    the dead transport (TCP socket close / RMI heartbeat failure)
     *    and mark the player offline so the others can keep playing.
     */
    private static void notifyLeaveOnClose() {
        RoomId rid = (lobbyModel != null) ? lobbyModel.getCurrentRoom() : null;
        // Pre-game room: free the slot with an explicit leave. In-match,
        // closing the window is a reconnectable disconnect, so we must NOT
        // leaveRoom (that would tear the match down for everyone).
        if (rid != null && !isInMatch() && lobbyController != null) {
            try { lobbyController.leaveRoom(rid); }
            catch (Exception ex) {
                System.err.println("[GUI] leaveRoom on close failed: " + ex.getMessage());
            }
        }
        // Tear the transport down so the server is notified at once and the
        // process can exit. An RMI export keeps non-daemon threads alive, so
        // closing the window alone leaves the client hung and still connected;
        // disconnect() is the shared teardown (RMI unregister / TCP close) and
        // System.exit forces the JVM down regardless of lingering threads.
        if (serverProxy != null) {
            try { serverProxy.disconnect(); }
            catch (Exception ex) {
                System.err.println("[GUI] disconnect on close failed: " + ex.getMessage());
            }
        }
        Platform.exit();
        System.exit(0);
    }

    private static boolean isInMatch() {
        if (gameModel == null) return false;
        ClientMatchModel.InteractionState s = gameModel.getInteractionState();
        // Any state other than the pre-game lobby flow means the match is
        // already running and a forced leave would tear it down for everyone.
        return s == ClientMatchModel.InteractionState.CHOOSING_COLOR
            || s == ClientMatchModel.InteractionState.PLACE_TOTEM
            || s == ClientMatchModel.InteractionState.TURN_ACTION
            || s == ClientMatchModel.InteractionState.EXTRA_TURN_ACTION
            || s == ClientMatchModel.InteractionState.WAITING
            || s == ClientMatchModel.InteractionState.SUSPENDED;
    }

    /** Entry point for the JavaFX client. */
    public static void main(String[] args) {
        parseInitialArgs(args);
        launch(args);
    }

    // Pre-launch CLI args parsed by parseInitialArgs(args), read by
    // ConnectionSceneController to prefill the form. null = no value.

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
            c.setDependencies(matchController, gameModel);
            updateScene(root, "Mesos - Pick Color");
        } catch (Exception e) {
            System.err.println("[GUI] Failed to load color_choice.fxml: " + e.getMessage());
            throw new RuntimeException("showColorChoiceScene failed", e);
        }
    }

    public static void showGameScene(ClientMatchModel model) {
        try {
            FXMLLoader loader = new FXMLLoader(JavaFXApp.class.getResource("/fxml/game.fxml"));
            Parent root = loader.load();
            GameSceneController c = loader.getController();
            gameController = c;
            c.setDependencies(matchController, model != null ? model : gameModel);
            updateScene(root, "Mesos - Game");
        } catch (Exception e) {
            System.err.println("[GUI] Failed to load game.fxml: " + e.getMessage());
            throw new RuntimeException("showGameScene failed", e);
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
        if (mainStage.getScene() == null) {
            Scene scene = new Scene(root, 1024, 768);
            java.net.URL css = JavaFXApp.class.getResource("/css/app.css");
            if (css != null) scene.getStylesheets().add(css.toExternalForm());
            mainStage.setScene(scene);
        } else {
            mainStage.getScene().setRoot(root);
        }
        mainStage.setTitle(title);
        mainStage.centerOnScreen();
    }
}
