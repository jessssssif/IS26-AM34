package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.bootstrap.ClientMain;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyEventApplier;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientMatchController;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.transport.ClientEventRouter;
import it.polimi.ingsw.client.view.GuiClientView;
import it.polimi.ingsw.game.utility.ConfigLoader;
import it.polimi.ingsw.shared.protocol.VirtualServer;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.TransportType;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import it.polimi.ingsw.client.view.gui.GuiBackgroundExecutor;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Controller for the connection scene (FXML-driven, layout in
 * {@code /fxml/connection.fxml}).
 *
 * <p>{@link #handleConnect} reads protocol/host/nickname from the form
 * and runs the full backend wiring on a worker thread: build models,
 * adapters, proxy; call {@code connect}; register a listener that
 * late-binds the match controller when the room transitions to in-game;
 * publish into {@link JavaFXApp} and switch to the lobby scene.
 */
public class ConnectionSceneController {

    private static final String STYLE_ENABLED =
            "-fx-background-color: #4CAF50; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 12 24; -fx-cursor: hand; -fx-font-size: 14px;";
    private static final String STYLE_DISABLED =
            "-fx-background-color: #555555; -fx-text-fill: #999999; -fx-font-weight: bold; -fx-padding: 12 24; -fx-font-size: 14px;";

    @FXML private TextField ipField;
    @FXML private ComboBox<String> protocolBox;
    @FXML private TextField nicknameField;
    @FXML private Label errorLabel;
    @FXML private Button connectButton;

    /**
     * FXML lifecycle hook: populates the protocol dropdown, prefills the
     * form from any {@code --tcp}/{@code --rmi}/{@code --host}/{@code --nickname}
     * launch arguments (see {@link JavaFXApp}), and wires the Connect
     * button's enabled state to the nickname field being non-blank.
     */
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

    /**
     * FXML action handler for the Connect button: validates the nickname,
     * resolves the chosen {@link TransportType} and its default port, locks
     * the form, and dispatches {@link #wireBackend} on the shared
     * {@link GuiBackgroundExecutor} so the blocking connection handshake
     * doesn't freeze the JavaFX Application Thread.
     */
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

        GuiBackgroundExecutor.submit(() -> wireBackend(transport, host, port, nickname));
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

            GuiClientView guiView = new GuiClientView();

            ClientLobbyModel lobbyModel = ClientMain.createLobbyModel(nickname);
            ClientMatchModel gameModel = ClientMain.createGameModel(nickname);
            ClientMatchEventApplier gameAdapter = ClientMain.createGameAdapter(gameModel, guiView);
            ClientLobbyEventApplier lobbyAdapter = ClientMain.createLobbyAdapter(lobbyModel, gameModel, guiView);
            ClientEventRouter dispatcher = ClientMain.createDispatcher(gameAdapter, lobbyAdapter);

            VirtualServer virtualServer = ClientMain.createVirtualServer(transport);
            virtualServer.setEventSink(dispatcher::dispatchEvent);
            if (!virtualServer.connect(host, port, nickname)) {
                // Nickname refused by the server: the explicit reason was already
                // delivered through the standard error channel. Unlock the form so
                // the user can pick a different nickname and retry.
                virtualServer.disconnect();
                Platform.runLater(() -> {
                    connectButton.setDisable(false);
                    connectButton.setStyle(STYLE_ENABLED);
                });
                return;
            }

            ClientLobbyController lobbyController = ClientMain.createLobbyController(virtualServer, lobbyModel);

            // matchController needs a RoomId → create when the room goes IN_GAME.
            AtomicBoolean matchControllerCreated = new AtomicBoolean(false);
            lobbyModel.addListener(() -> {
                if (matchControllerCreated.get()) return;
                if (lobbyModel.getCurrentRoom() != null && lobbyModel.isCurrentRoomInGame()) {
                    if (matchControllerCreated.compareAndSet(false, true)) {
                        ClientMatchController mc = ClientMain.createGameController(
                                virtualServer, gameModel, lobbyModel.getCurrentRoom());
                        Platform.runLater(() -> JavaFXApp.setMatchController(mc));
                    }
                }
            });

            // Publish the wired components. setNetworkComponents seeds the
            // initial lobby scene via GuiClientView.renderLobby, so no manual
            // showLobbyScene call is needed here (calling it here AND via the
            // model-listener would create two controllers and a listener leak).
            Platform.runLater(() ->
                    JavaFXApp.setNetworkComponents(guiView, null, lobbyController, gameModel, lobbyModel, virtualServer));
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
        try (DatagramSocket s = new DatagramSocket()) {
            s.connect(InetAddress.getByName(serverHost), 1);
            return s.getLocalAddress().getHostAddress();
        } catch (Exception e) {
            try {
                return InetAddress.getLocalHost().getHostAddress();
            } catch (UnknownHostException ignored) {
                return "127.0.0.1";
            }
        }
    }
}
