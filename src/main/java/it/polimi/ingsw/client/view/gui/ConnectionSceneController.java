package it.polimi.ingsw.client.view.gui;

import it.polimi.ingsw.client.JavaFXApp;
import it.polimi.ingsw.client.bootstrap.ClientMain;
import it.polimi.ingsw.client.handler.ClientEventDispatcher;
import it.polimi.ingsw.client.handler.ClientNetworkHandler;
import it.polimi.ingsw.client.match.ClientModel;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.match.ClientVirtualViewAdapter;
import it.polimi.ingsw.client.lobby.ClientLobbyViewAdapter;
import it.polimi.ingsw.client.view.GuiClientView;
import it.polimi.ingsw.shared.protocol.TransportType;
import javafx.beans.binding.Bindings;
import javafx.fxml.FXML;
import javafx.scene.control.*;

public class ConnectionSceneController {
    @FXML private TextField hostField;
    @FXML private TextField nicknameField;
    @FXML private RadioButton rmiRadio;
    @FXML private Button connectButton;

    @FXML
    public void initialize() {
        connectButton.disableProperty().bind(
                Bindings.createBooleanBinding(
                        () -> nicknameField.getText().trim().isEmpty(),
                        nicknameField.textProperty()
                )
        );
    }

    @FXML
    public void handleConnect() {
        String host = hostField.getText();
        String nickname = nicknameField.getText();
        TransportType transport = rmiRadio.isSelected() ? TransportType.RMI : TransportType.TCP;
        int port = (transport == TransportType.RMI) ? 1099 : 12345;

        if (nickname.isBlank()) {
            showAlert("Nickname is required!");
            return;
        }

        try {
            GuiClientView guiView = new GuiClientView();

            ClientNetworkHandler networkHandler = ClientMain.createNetworkHandler(transport);
            ClientLobbyModel lobbyModel = ClientMain.createLobbyModel(nickname);
            ClientModel gameModel = ClientMain.createGameModel(nickname);

            ClientVirtualViewAdapter gameAdapter = ClientMain.createGameAdapter(gameModel, guiView);
            ClientLobbyViewAdapter lobbyAdapter = ClientMain.createLobbyAdapter(lobbyModel, guiView);
            ClientEventDispatcher dispatcher = ClientMain.createDispatcher(gameAdapter, lobbyAdapter);


            networkHandler.setEventSink(dispatcher::dispatchEvent);
            networkHandler.connect(host, port, nickname);


            System.out.println("Connected!");

            it.polimi.ingsw.client.JavaFXApp.showLobbyScene();

        } catch (Exception e) {
            showAlert("Connection error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void showAlert(String msg) {
        Alert alert = new Alert(Alert.AlertType.ERROR, msg);
        alert.showAndWait();
    }
}