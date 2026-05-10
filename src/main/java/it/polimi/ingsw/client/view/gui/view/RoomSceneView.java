package it.polimi.ingsw.client.view.gui.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.view.gui.controller.RoomSceneController;
import it.polimi.ingsw.shared.lobby.RoomPlayerView;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

public class RoomSceneView {

    private final RoomSceneController controller;
    private final ClientLobbyModel model;

    public RoomSceneView(RoomSceneController controller, ClientLobbyModel model) {
        this.controller = controller;
        this.model = model;
    }

    public Parent createContent() {
        RoomSummaryView room = model.getCurrentRoomSummary();
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #2b2b2b;");
        root.setPadding(new Insets(30));

        Label titleLabel = new Label("WAITING ROOM: " + (room != null ? room.roomId() : "UNKOUWN"));
        titleLabel.setFont(Font.font("Arial", FontWeight.BOLD, 28));
        titleLabel.setStyle("-fx-text-fill: #ffffff;");
        root.setTop(titleLabel);
        BorderPane.setAlignment(titleLabel, Pos.CENTER);

        // Player List
        VBox centerBox = new VBox(10);
        ListView<RoomPlayerView> playerListView = new ListView<>();
        if (room != null) {
            playerListView.getItems().addAll(room.players());
        }

        playerListView.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(RoomPlayerView p, boolean empty) {
                super.updateItem(p, empty);
                if (empty || p == null) {
                    setText(null);
                } else {
                    String status = p.ready() ? "● " : "○ NOT READY";
                    String role = p.host() ? "[HOST] " : "READY";
                    setText(role + p.nickname() + "  " + status);
                    setStyle(p.ready() ? "-fx-text-fill: #4CAF50;" : "-fx-text-fill: #f44336;");
                }
            }
        });
        playerListView.setStyle("-fx-control-inner-background: #3c3f41;");
        centerBox.getChildren().addAll(new Label("YOU:"), playerListView);
        root.setCenter(centerBox);

        // Buttons
        HBox bottomBar = new HBox(20);
        bottomBar.setAlignment(Pos.CENTER);
        bottomBar.setPadding(new Insets(20, 0, 0, 0));

        Button leaveBtn = new Button("Leave room");
        Button readyBtn = new Button(model.isCurrentUserReady() ? "Ready on" : "Ready");
        Button startBtn = new Button("Start");


        startBtn.setVisible(model.isCurrentUserHost());
        startBtn.setDisable(!model.canCurrentHostStartRoom());

        leaveBtn.setOnAction(e -> controller.handleLeave());
        readyBtn.setOnAction(e -> controller.handleReady());
        startBtn.setOnAction(e -> controller.handleStartGame());

        bottomBar.getChildren().addAll(leaveBtn, readyBtn);
        if (model.isCurrentUserHost()) bottomBar.getChildren().add(startBtn);

        root.setBottom(bottomBar);
        return root;
    }
}