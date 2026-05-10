package it.polimi.ingsw.client.view.gui.view;

import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.view.gui.controller.LobbySceneController;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.util.Callback;

public class LobbySceneView {

    private final LobbySceneController controller;
    private final ClientLobbyModel model;

    public LobbySceneView(LobbySceneController controller, ClientLobbyModel model) {
        this.controller = controller;
        this.model = model;
    }

    public Parent createContent() {
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #2b2b2b;");
        root.setPadding(new Insets(30));

        // Title
        Label titleLabel = new Label("MESOS LOBBY");
        titleLabel.setFont(Font.font("Arial", FontWeight.BOLD, 28));
        titleLabel.setStyle("-fx-text-fill: #ffffff; -fx-padding: 0 0 20 0;");
        root.setTop(titleLabel);
        BorderPane.setAlignment(titleLabel, Pos.CENTER);

        // Center: Room List
        VBox centerBox = new VBox(10);
        Label listLabel = new Label("Welcome, " + model.getNickname() + "! choose the room:");
        listLabel.setStyle("-fx-text-fill: #cccccc;");

        ListView<RoomSummaryView> roomListView = new ListView<>();
        roomListView.getItems().addAll(model.getOpenRooms());

        roomListView.setCellFactory(param -> new ListCell<>() {
            @Override
            protected void updateItem(RoomSummaryView item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(String.format("room: %s | host: %s | person: %d/%d | state: %s",
                            item.roomId(), item.ownerNickname(),
                            item.connectedPlayers(), item.targetPlayers(), item.state()));
                }
            }
        });

        roomListView.setStyle("-fx-control-inner-background: #3c3f41; -fx-text-fill: white;");
        centerBox.getChildren().addAll(listLabel, roomListView);
        root.setCenter(centerBox);

        // Bottom Bar
        HBox bottomBar = new HBox(15);
        bottomBar.setAlignment(Pos.CENTER);
        bottomBar.setPadding(new Insets(20, 0, 0, 0));

        Button refreshBtn = new Button("Refresh room list");
        Button createBtn = new Button("Create a new room");
        Button joinBtn = new Button("Join the room");
        Button backBtn = new Button("Leave the room");

        String btnStyle = "-fx-background-color: #555555; -fx-text-fill: white; -fx-cursor: hand;";
        refreshBtn.setStyle(btnStyle);
        createBtn.setStyle(btnStyle);
        joinBtn.setStyle("-fx-background-color: #4d94ff; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
        backBtn.setStyle("-fx-background-color: #ff4d4d; -fx-text-fill: white; -fx-cursor: hand;");

        refreshBtn.setOnAction(e -> controller.handleRefresh());
        createBtn.setOnAction(e -> controller.handleCreateRoom());
        backBtn.setOnAction(e -> controller.handleBack());

        joinBtn.setOnAction(e -> {
            RoomSummaryView selected = roomListView.getSelectionModel().getSelectedItem();
            if (selected != null) {
                controller.handleJoinRoom(selected);
            }
        });

        bottomBar.getChildren().addAll(backBtn, refreshBtn, createBtn, joinBtn);
        root.setBottom(bottomBar);

        return root;
    }
}