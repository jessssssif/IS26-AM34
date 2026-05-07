package it.polimi.ingsw.client.view.gui.view;

import it.polimi.ingsw.client.view.gui.RoomSceneController;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * View class for the Waiting Room scene
 */
public class RoomSceneView {

    private final RoomSceneController controller;

    public RoomSceneView(RoomSceneController controller) {
        this.controller = controller;
    }
    public Parent createContent() {

        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #2b2b2b;");
        root.setPadding(new Insets(30));


        Label titleLabel = new Label("WAITING ROOM");
        titleLabel.setFont(Font.font("Arial", FontWeight.BOLD, 28));
        titleLabel.setStyle("-fx-text-fill: #ffffff; -fx-padding: 0 0 20 0;");
        BorderPane.setAlignment(titleLabel, Pos.CENTER);
        root.setTop(titleLabel);


        VBox centerBox = new VBox(10);
        Label listLabel = new Label("Players in Room:");
        listLabel.setStyle("-fx-text-fill: #cccccc;");

        ListView<String> playerListView = new ListView<>();
        playerListView.getItems().add("player1- READY");
        playerListView.getItems().add("player2 - NOT READY");
        playerListView.getItems().add("player3(You) - NOT READY");

        playerListView.setStyle("-fx-control-inner-background: #3c3f41; -fx-text-fill: white; -fx-font-size: 14px;");

        centerBox.getChildren().addAll(listLabel, playerListView);
        root.setCenter(centerBox);

        HBox bottomBar = new HBox(20);
        bottomBar.setAlignment(Pos.CENTER);
        bottomBar.setPadding(new Insets(20, 0, 0, 0));

        Button leaveBtn = new Button("Leave Room");
        Button readyBtn = new Button("Ready");
        Button startBtn = new Button("Start Game");

        leaveBtn.setStyle("-fx-background-color: #f44336; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
        readyBtn.setStyle("-fx-background-color: #4CAF50; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
        startBtn.setStyle("-fx-background-color: #ff9800; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");


        leaveBtn.setOnAction(e -> controller.handleLeave());
        startBtn.setOnAction(e -> controller.handleStartGame());

        readyBtn.setOnAction(e -> {
            int myIndex = 2;
            playerListView.getItems().set(myIndex, "(You) - READY");
            controller.handleReady();

            readyBtn.setDisable(true);
        });

        bottomBar.getChildren().addAll(leaveBtn, readyBtn, startBtn);
        root.setBottom(bottomBar);

        return root;
    }
}