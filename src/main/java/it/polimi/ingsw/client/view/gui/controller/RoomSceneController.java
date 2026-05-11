package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.shared.lobby.RoomPlayerView;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.protocol.RoomId;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Controller for the room scene (FXML-driven).
 *
 * <p>Subscribes to {@link ClientLobbyModel} as a {@link ModelListener};
 * the player list and Start button repaint themselves whenever the
 * model changes (someone joins/leaves/toggles ready). Pure Observer
 * pattern — the view never asks the model proactively, the model
 * notifies the view.
 *
 * <p>User actions delegate to {@link ClientLobbyController} on a
 * dedicated worker thread so the JavaFX EDT never blocks on a
 * potentially-remote call.
 */
public class RoomSceneController implements ModelListener {

    /**
     * Single-thread executor for room actions ({@code setReady},
     * {@code startRoom}, {@code leaveRoom}). Daemon so the JVM
     * can exit cleanly when the window closes.
     */
    private static final ExecutorService ACTION_WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "gui-room-worker");
        t.setDaemon(true);
        return t;
    });

    private ClientLobbyController lobbyController;
    private ClientLobbyModel lobbyModel;

    @FXML private Label roomTitle;
    @FXML private ListView<RoomPlayerView> playerList;
    @FXML private Button readyButton;
    @FXML private Button startButton;

    public void setDependencies(ClientLobbyController controller, ClientLobbyModel model) {
        this.lobbyController = controller;
        if (this.lobbyModel != null) {
            this.lobbyModel.removeListener(this);
        }
        this.lobbyModel = model;
        if (model != null) {
            model.addListener(this);
            refreshUiFromModel();
        }
    }

    @FXML
    private void initialize() {
        playerList.setCellFactory(lv -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(RoomPlayerView item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    String role = item.host() ? "[HOST] " : "";
                    String status = item.ready() ? "● READY" : "○ NOT READY";
                    setText(role + item.nickname() + "  " + status);
                    String textColor = item.ready() ? "#4CAF50" : "#f44336";
                    setStyle("-fx-text-fill: " + textColor + ";");
                }
            }
        });
    }

    @Override
    public void onChanged() {
        Platform.runLater(this::refreshUiFromModel);
    }

    private void refreshUiFromModel() {
        if (lobbyModel == null) return;
        RoomSummaryView summary = lobbyModel.getCurrentRoomSummary();
        if (summary == null) return;
        roomTitle.setText("Room: " + summary.roomId()
                + "  (" + summary.connectedPlayers() + "/" + summary.targetPlayers() + ")");
        playerList.setItems(FXCollections.observableArrayList(summary.players()));
        readyButton.setText(lobbyModel.isCurrentUserReady() ? "Cancel Ready" : "Ready");
        startButton.setDisable(!lobbyModel.canCurrentHostStartRoom());
    }

    @FXML
    private void handleReady() {
        if (lobbyModel == null || lobbyController == null) {
            mockAlert("Mock mode — no lobby backend wired.");
            return;
        }
        RoomId currentRoomId = lobbyModel.getCurrentRoom();
        if (currentRoomId == null) return;
        boolean next = !lobbyModel.isCurrentUserReady();
        System.out.println("GUI: ready=" + next);
        ACTION_WORKER.submit(() -> {
            try {
                lobbyController.setReady(currentRoomId, next);
            } catch (Exception e) {
                Platform.runLater(() -> errorAlert("setReady failed: " + e.getMessage()));
            }
        });
    }

    @FXML
    private void handleStartGame() {
        if (lobbyModel == null || lobbyController == null) {
            mockAlert("Mock mode — no lobby backend wired.");
            return;
        }
        if (!lobbyModel.canCurrentHostStartRoom()) {
            mockAlert("Insufficient players or you are not the host.");
            return;
        }
        System.out.println("GUI: starting game");
        RoomId currentRoomId = lobbyModel.getCurrentRoom();
        ACTION_WORKER.submit(() -> {
            try {
                lobbyController.startRoom(currentRoomId);
            } catch (Exception e) {
                Platform.runLater(() -> errorAlert("startRoom failed: " + e.getMessage()));
            }
        });
    }

    @FXML
    private void handleLeave() {
        if (lobbyModel == null || lobbyController == null) {
            mockAlert("Mock mode — no lobby backend wired.");
            return;
        }
        RoomId currentRoomId = lobbyModel.getCurrentRoom();
        if (currentRoomId == null) return;
        System.out.println("GUI: leaving room");
        ACTION_WORKER.submit(() -> {
            try {
                lobbyController.leaveRoom(currentRoomId);
                Platform.runLater(() -> {
                    try {
                        JavaFXApp.showLobbyScene();
                    } catch (Exception e) {
                        System.err.println("[GUI] showLobbyScene failed: " + e.getMessage());
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> errorAlert("leaveRoom failed: " + e.getMessage()));
            }
        });
    }

    private void mockAlert(String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle("Mock");
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }

    private void errorAlert(String msg) {
        System.err.println("[GUI] " + msg);
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle("Error");
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }
}
