package it.polimi.ingsw.client.view.gui.view;

import it.polimi.ingsw.client.view.gui.controller.LobbySceneController;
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
 * View class for the Game Lobby
 * Displays active game rooms and provides navigation controls.
 */
public class LobbySceneView {

    private final LobbySceneController controller;

    public LobbySceneView(LobbySceneController controller) {
        this.controller = controller;
    }

    public Parent createContent() {
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: #2b2b2b;");
        root.setPadding(new Insets(30));

        //Title
        Label titleLabel = new Label("LOBBY");
        titleLabel.setFont(Font.font("Arial", FontWeight.BOLD, 28));
        titleLabel.setStyle("-fx-text-fill: #ffffff; -fx-padding: 0 0 20 0;");
        BorderPane.setAlignment(titleLabel, Pos.CENTER);
        root.setTop(titleLabel);

        VBox centerBox = new VBox(10);
        Label listLabel = new Label("Available Rooms:");
        listLabel.setStyle("-fx-text-fill: #cccccc;");

        ListView<String> roomListView = new ListView<>();
        roomListView.getItems().add("Room 101 - player1's room (1/4)");
        roomListView.getItems().add("Room 102 - player2's room (1/4)");
        roomListView.setStyle("-fx-control-inner-background: #3c3f41; -fx-text-fill: white;");

        centerBox.getChildren().addAll(listLabel, roomListView);
        root.setCenter(centerBox);


        HBox bottomBar = new HBox(15);
        bottomBar.setAlignment(Pos.CENTER);
        bottomBar.setPadding(new Insets(20, 0, 0, 0));

        Button refreshBtn = new Button("Refresh");
        Button createBtn = new Button("Create Room");
        Button joinBtn = new Button("Join Room");
        Button backBtn = new Button("Disconnect");

        String btnStyle = "-fx-background-color: #555555; -fx-text-fill: white; -fx-cursor: hand;";
        refreshBtn.setStyle(btnStyle);
        createBtn.setStyle(btnStyle);
        joinBtn.setStyle("-fx-background-color: #4d94ff; -fx-text-fill: white; -fx-font-weight: bold; -fx-cursor: hand;");
        backBtn.setStyle("-fx-background-color: #ff4d4d; -fx-text-fill: white; -fx-cursor: hand;");

        refreshBtn.setOnAction(e -> controller.handleRefresh());
        createBtn.setOnAction(e -> controller.handleCreateRoom());
        backBtn.setOnAction(e -> controller.handleBack());


        joinBtn.setOnAction(e -> {
            String selectedRoom = roomListView.getSelectionModel().getSelectedItem();
            if (selectedRoom != null) {
                controller.handleJoinRoom(selectedRoom);
            } else {
                System.out.println("Please select a room first!");
            }
        });

        bottomBar.getChildren().addAll(backBtn, refreshBtn, createBtn, joinBtn);
        root.setBottom(bottomBar);

        return root;
    }
}