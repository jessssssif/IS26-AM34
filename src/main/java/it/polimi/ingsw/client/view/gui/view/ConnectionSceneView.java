package it.polimi.ingsw.client.view.gui.view;

import it.polimi.ingsw.client.view.gui.controller.ConnectionSceneController;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * View class for the Connection scene.
 */
public class ConnectionSceneView {

    private final ConnectionSceneController controller;

    public ConnectionSceneView(ConnectionSceneController controller) {
        this.controller = controller;
    }

    public Parent createContent() {
        StackPane root = new StackPane();


        ImageView background = new ImageView();
        try {
            background.setImage(new Image(getClass().getResourceAsStream("/images/mesos.loading.jpg")));
            background.setFitWidth(1024);
            background.setFitHeight(768);
        } catch (Exception e) {
            System.err.println("Background image not found. Using solid color fallback.");
            root.setStyle("-fx-background-color: #2b2b2b;");
        }


        VBox formBox = new VBox(20);
        formBox.setAlignment(Pos.CENTER);
        formBox.setStyle("-fx-background-color: rgba(0, 0, 0, 0.6); -fx-padding: 50;");

        //Main Title
        Label titleLabel = new Label("MESOS CONNECTION");
        titleLabel.setFont(Font.font("Impact", FontWeight.BOLD, 36));//da scegliere lo stile della scrittura
        titleLabel.setStyle("-fx-text-fill: #ffffff; -fx-letter-spacing: 2;");

        //Server IP Input
        Label ipLabel = new Label("Server IP Address:");
        ipLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 14px;");
        TextField ipField = new TextField();
        ipField.setPromptText("localhost");
        ipField.setMaxWidth(300);

        //Protocol Selection (TCP vs RMI)
        Label protocolLabel = new Label("Connection Protocol:");
        protocolLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 14px;");
        ComboBox<String> protocolBox = new ComboBox<>();
        protocolBox.getItems().addAll("TCP", "RMI");
        protocolBox.setValue("TCP");
        protocolBox.setMaxWidth(300);
        protocolBox.setStyle("-fx-font-size: 14px; -fx-cursor: hand;");

        //Nickname Input
        Label nicknameLabel = new Label("Player Nickname:");
        nicknameLabel.setStyle("-fx-text-fill: #cccccc; -fx-font-size: 14px;");
        TextField nicknameField = new TextField();
        nicknameField.setPromptText("Enter your name");
        nicknameField.setMaxWidth(300);

        //Error Label
        Label errorLabel = new Label();
        errorLabel.setStyle("-fx-text-fill: #ff4d4d; -fx-font-weight: bold;");
        errorLabel.setVisible(false);

        //Connect Button
        Button connectButton = new Button("CONNECT TO SERVER");
        connectButton.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 12 24; -fx-cursor: hand; -fx-font-size: 14px;");

        String enabledStyle = "-fx-background-color: #4CAF50; -fx-text-fill: white; -fx-font-weight: bold; -fx-padding: 12 24; -fx-cursor: hand; -fx-font-size: 14px;";
        String disabledStyle = "-fx-background-color: #555555; -fx-text-fill: #999999; -fx-font-weight: bold; -fx-padding: 12 24; -fx-font-size: 14px;";

        connectButton.setStyle(disabledStyle);
        connectButton.setDisable(true);

        nicknameField.textProperty().addListener((observable, oldValue, newValue) -> {


            if (newValue.trim().isEmpty()) {
                connectButton.setDisable(true);
                connectButton.setStyle(disabledStyle);
            } else {
                connectButton.setDisable(false);
                connectButton.setStyle(enabledStyle);
            }
        });
        connectButton.setOnAction(e -> {
            String ip = ipField.getText();
            String nickname = nicknameField.getText();
            String protocol = protocolBox.getValue();

            if (nickname == null || nickname.trim().isEmpty()) {
                errorLabel.setText("Error: Nickname cannot be empty!");
                errorLabel.setVisible(true);
            } else {
                errorLabel.setVisible(false);
                controller.handleConnect(ip, nickname, protocol);
            }
        });

        formBox.getChildren().addAll(
                titleLabel,
                new Label(""),
                ipLabel, ipField,
                protocolLabel, protocolBox,
                nicknameLabel, nicknameField,
                new Label(""),
                connectButton,
                errorLabel
        );

        root.getChildren().addAll(background, formBox);
        return root;
    }
}