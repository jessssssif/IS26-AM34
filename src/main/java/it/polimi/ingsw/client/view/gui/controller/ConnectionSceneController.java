package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.bootstrap.ClientMain;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyEventApplier;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.client.transport.ClientEventRouter;
import it.polimi.ingsw.client.view.GuiClientView;
import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.shared.protocol.ServerProxy;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.TransportType;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Controller for the connection scene (FXML-driven).
 *
 * <p>The UI layout lives in {@code /fxml/connection.fxml}; this class
 * receives the form widgets via {@code @FXML} injection and exposes
 * the action handler bound to the Connect button.
 *
 * <p>{@link #handleConnect} reads the protocol (TCP/RMI), host, and
 * nickname from the form, then runs the full backend wiring on a
 * dedicated worker thread:
 * <ol>
 *   <li>set {@code java.rmi.server.hostname} if RMI</li>
 *   <li>create proxy, models, adapters, dispatcher
 *       (reusing {@link ClientMain}'s factory methods)</li>
 *   <li>call {@code serverProxy.connect(host, port, nickname)}</li>
 *   <li>create the lobby controller</li>
 *   <li>register a listener on the lobby model that late-binds the
 *       match controller the first time the room transitions to
 *       in-game state (the room id only exists after create/join,
 *       and starts being meaningful after start)</li>
 *   <li>publish the wired components into {@link JavaFXApp} and
 *       switch to the lobby scene</li>
 * </ol>
 *
 * <p>If any step throws, the worker reports back to the EDT and
 * re-enables the Connect button so the user can retry.
 */
public class ConnectionSceneController {

    private static final String STYLE_ENABLED =
            "-fx-background-color: #4CAF50; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 12 24; -fx-cursor: hand; -fx-font-size: 14px;";
    private static final String STYLE_DISABLED =
            "-fx-background-color: #555555; -fx-text-fill: #999999; -fx-font-weight: bold; -fx-padding: 12 24; -fx-font-size: 14px;";

    /**
     * Single-thread executor for the connect action. {@code connect}
     * is a blocking RMI/socket call; keeping it off the JavaFX EDT
     * is what stops the window from freezing during a slow handshake.
     * Daemon so the JVM can exit cleanly when the window closes.
     */
    private static final ExecutorService CONNECT_WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "gui-connect-worker");
        t.setDaemon(true);
        return t;
    });

    @FXML private TextField ipField;
    @FXML private ComboBox<String> protocolBox;
    @FXML private TextField nicknameField;
    @FXML private Label errorLabel;
    @FXML private Button connectButton;

    @FXML
    private void initialize() {
        protocolBox.getItems().setAll("TCP", "RMI");

        // Prefill from --tcp/--rmi/--host/--nickname launch arguments,
        // falling back to TCP dropdown and empty fields. The user can
        // still override everything before clicking Connect.
        TransportType initialTransport = JavaFXApp.getInitialTransport();
        protocolBox.setValue(initialTransport == TransportType.RMI ? "RMI" : "TCP");
        String initialHost = JavaFXApp.getInitialHost();
        if (initialHost != null && !initialHost.isBlank()) {
            ipField.setText(initialHost);
        }
        String initialNickname = JavaFXApp.getInitialNickname();
        if (initialNickname != null && !initialNickname.isBlank()) {
            nicknameField.setText(initialNickname);
        }

        nicknameField.textProperty().addListener((obs, oldV, newV) -> {
            boolean blank = newV == null || newV.trim().isEmpty();
            connectButton.setDisable(blank);
            connectButton.setStyle(blank ? STYLE_DISABLED : STYLE_ENABLED);
        });

        // If nickname came prefilled, sync the button state since the
        // listener above only fires on textProperty CHANGES, not on
        // the initial setText (which happens before addListener).
        boolean nickReady = nicknameField.getText() != null
                && !nicknameField.getText().trim().isEmpty();
        connectButton.setDisable(!nickReady);
        connectButton.setStyle(nickReady ? STYLE_ENABLED : STYLE_DISABLED);
    }

    @FXML
    private void handleConnect() {
        String host = ipField.getText() == null || ipField.getText().isBlank()
                ? "localhost"
                : ipField.getText().trim();
        String rawNickname = nicknameField.getText();
        String protocol = protocolBox.getValue();
        if (rawNickname == null || rawNickname.trim().isEmpty()) {
            errorLabel.setText("Error: Nickname cannot be empty!");
            errorLabel.setVisible(true);
            return;
        }
        TransportType transport = "RMI".equalsIgnoreCase(protocol)
                ? TransportType.RMI
                : TransportType.TCP;
        int port = transport == TransportType.RMI
                ? ConfigLoader.getInt("rmi.port", 1099)
                : ConfigLoader.getInt("tcp.port", 12345);
        String nickname = IdentityNormalizer.normalizeNickname(rawNickname);

        // Optimistic UI lock: button off the moment we dispatch so
        // the user can't double-click while we're mid-handshake.
        errorLabel.setVisible(false);
        connectButton.setDisable(true);
        connectButton.setStyle(STYLE_DISABLED);

        CONNECT_WORKER.submit(() -> wireBackend(transport, host, port, nickname));
    }

    /**
     * Builds the full backend graph and connects to the server.
     * Runs on the worker thread; every UI mutation goes through
     * {@code Platform.runLater}.
     */
    private void wireBackend(TransportType transport, String host, int port, String nickname) {
        try {
            // RMI needs java.rmi.server.hostname set BEFORE any stub
            // is exported, so the callback the server makes back to
            // this client doesn't end up pointing at 127.0.0.1.
            if (transport == TransportType.RMI) {
                System.setProperty("java.rmi.server.hostname", detectCallbackAddress(host));
            }

            InfoListener infoListener = new GuiClientView();

            ClientLobbyModel lobbyModel = ClientMain.createLobbyModel(nickname);
            ClientMatchModel gameModel = ClientMain.createGameModel(nickname);
            ClientMatchEventApplier gameAdapter = ClientMain.createGameAdapter(gameModel, infoListener);
            ClientLobbyEventApplier lobbyAdapter = ClientMain.createLobbyAdapter(lobbyModel, gameModel, infoListener);
            ClientEventRouter dispatcher = ClientMain.createDispatcher(gameAdapter, lobbyAdapter);

            ServerProxy serverProxy = ClientMain.createServerProxy(transport);
            serverProxy.setEventSink(dispatcher::dispatchEvent);
            serverProxy.connect(host, port, nickname);

            ClientLobbyController lobbyController = ClientMain.createLobbyController(serverProxy, lobbyModel);

            // Late-bind the match controller: it needs a RoomId, which
            // doesn't exist until the user has joined a room AND that
            // room has transitioned to IN_GAME. Listen on the lobby
            // model and create the controller the first time both
            // conditions are met.
            AtomicBoolean matchControllerCreated = new AtomicBoolean(false);
            lobbyModel.addListener(() -> {
                if (matchControllerCreated.get()) return;
                if (lobbyModel.getCurrentRoom() != null && lobbyModel.isCurrentRoomInGame()) {
                    if (matchControllerCreated.compareAndSet(false, true)) {
                        ClientMatchController mc = ClientMain.createGameController(
                                serverProxy, gameModel, lobbyModel.getCurrentRoom());
                        Platform.runLater(() -> JavaFXApp.setMatchController(mc));
                    }
                }
            });

            // Publish the wired components and switch scenes. The
            // refreshOpenRooms call seeds the lobby with the current
            // room list before the scene shows up.
            Platform.runLater(() -> {
                JavaFXApp.setNetworkComponents(null, lobbyController, gameModel, lobbyModel);
                JavaFXApp.showLobbyScene();
            });
            // Fire-and-forget on the worker — if the server is slow,
            // ROOM_LIST will arrive after the scene is already visible
            // and the Observer pattern will refresh the list.
            lobbyController.refreshOpenRooms();
        } catch (Exception e) {
            Platform.runLater(() -> {
                errorLabel.setText("Connection failed: " + e.getMessage());
                errorLabel.setVisible(true);
                connectButton.setDisable(false);
                connectButton.setStyle(STYLE_ENABLED);
            });
        }
    }

    /**
     * Mirror of {@code ClientMain.detectCallbackAddress}: picks a
     * routable local IP that the server can reach back on for RMI
     * callbacks. UDP-only probe — no packet is actually sent.
     */
    private static String detectCallbackAddress(String serverHost) {
        try (java.net.DatagramSocket s = new java.net.DatagramSocket()) {
            s.connect(java.net.InetAddress.getByName(serverHost), 1);
            return s.getLocalAddress().getHostAddress();
        } catch (Exception e) {
            try {
                return java.net.InetAddress.getLocalHost().getHostAddress();
            } catch (java.net.UnknownHostException ignored) {
                return "127.0.0.1";
            }
        }
    }
}
