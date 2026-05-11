package it.polimi.ingsw.client.view.gui.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

/**
 * Controller for the connection scene (FXML-driven).
 *
 * <p>The UI layout lives in {@code /fxml/connection.fxml}; this class
 * receives the form widgets via {@code @FXML} injection and exposes
 * the action handler bound to the Connect button.
 *
 * <p>The button click is currently a mock — the network wiring lives
 * in the nogui bootstrap and will be plugged in once the GUI is
 * connected to the live backend.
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

    @FXML
    private void initialize() {
        protocolBox.getItems().setAll("TCP", "RMI");
        protocolBox.setValue("TCP");
        nicknameField.textProperty().addListener((obs, oldV, newV) -> {
            boolean blank = newV == null || newV.trim().isEmpty();
            connectButton.setDisable(blank);
            connectButton.setStyle(blank ? STYLE_DISABLED : STYLE_ENABLED);
        });
    }

    @FXML
    private void handleConnect() {
        String ip = ipField.getText();
        String nickname = nicknameField.getText();
        String protocol = protocolBox.getValue();
        if (nickname == null || nickname.trim().isEmpty()) {
            errorLabel.setText("Error: Nickname cannot be empty!");
            errorLabel.setVisible(true);
            return;
        }
        errorLabel.setVisible(false);
        System.out.println("[MOCK] Connect requested: ip=" + ip
                + " nickname=" + nickname + " protocol=" + protocol);
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Mock connection");
        alert.setHeaderText("Network wiring not enabled in this build");
        alert.setContentText("The connect button is currently a mock. "
                + "Wire it to ClientMain when the GUI is plugged into the live backend.");
        alert.showAndWait();
    }
}
