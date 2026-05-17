package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.shared.lobby.RoomPlayerView;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.protocol.RoomId;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import it.polimi.ingsw.client.view.gui.GuiBackgroundExecutor;


/**
 * Controller for the room scene (FXML-driven). Subscribes to
 * {@link ClientLobbyModel} as a {@link ModelListener}: players list
 * and Start button repaint on model changes. User actions delegate to
 * {@link ClientLobbyController} on a worker thread.
 */
public class RoomSceneController implements ModelListener {

    private static final int    MAX_NOTIFICATIONS   = 4;
    private static final double NOTIFICATION_LINGER = 6.0;
    private static final double NOTIFICATION_FADE   = 0.8;

    private ClientLobbyController lobbyController;
    private ClientLobbyModel lobbyModel;
    private boolean allReadyNotified = false;

    @FXML private Label roomTitle;
    @FXML private ListView<RoomPlayerView> playerList;
    @FXML private Button readyButton;
    @FXML private Button startButton;
    @FXML private VBox notificationBox;

    public void setDependencies(ClientLobbyController controller, ClientLobbyModel model) {
        this.lobbyController = controller;
        if (this.lobbyModel != null) {
            this.lobbyModel.removeListener(this);
        }
        this.lobbyModel = model;
        if (model != null) {
            allReadyNotified = false;
            GameNotificationService.register(
                    (msg, isError) -> Platform.runLater(() -> addNotification(msg, isError)));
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
        boolean canStart = lobbyModel.canCurrentHostStartRoom();
        startButton.setDisable(!canStart);

        // One-shot "all ready" notification
        if (canStart && !allReadyNotified) {
            allReadyNotified = true;
            addNotification("✅ All players are ready! The host can start the game.", false);
        } else if (!canStart) {
            allReadyNotified = false;
        }
    }

    @FXML
    private void handleReady() {
        if (lobbyModel == null || lobbyController == null) {
            infoAlert("Not connected to the server.");
            return;
        }
        RoomId currentRoomId = lobbyModel.getCurrentRoom();
        if (currentRoomId == null) return;
        boolean next = !lobbyModel.isCurrentUserReady();
        System.out.println("GUI: ready=" + next);
        GuiBackgroundExecutor.submit(() -> {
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
            infoAlert("Not connected to the server.");
            return;
        }
        if (!lobbyModel.canCurrentHostStartRoom()) {
            infoAlert("Insufficient players or you are not the host.");
            return;
        }
        System.out.println("GUI: starting game");
        RoomId currentRoomId = lobbyModel.getCurrentRoom();
        GuiBackgroundExecutor.submit(() -> {
            try {
                lobbyController.startRoom(currentRoomId);
            } catch (Exception e) {
                Platform.runLater(() -> errorAlert("startRoom failed: " + e.getMessage()));
            }
        });
    }

    private void addNotification(String message, boolean isError) {
        if (notificationBox == null) return;
        Label lbl = new Label(message);
        lbl.setWrapText(true);
        lbl.setMaxWidth(460);
        lbl.setStyle(isError
                ? "-fx-text-fill: #ff8888; -fx-font-size: 12;"
                : "-fx-text-fill: #cccccc; -fx-font-size: 12;");
        notificationBox.getChildren().add(lbl);
        while (notificationBox.getChildren().size() > MAX_NOTIFICATIONS)
            notificationBox.getChildren().remove(0);
        PauseTransition pause = new PauseTransition(Duration.seconds(NOTIFICATION_LINGER));
        pause.setOnFinished(e -> {
            FadeTransition fade = new FadeTransition(Duration.seconds(NOTIFICATION_FADE), lbl);
            fade.setFromValue(1.0);
            fade.setToValue(0.0);
            fade.setOnFinished(f -> notificationBox.getChildren().remove(lbl));
            fade.play();
        });
        pause.play();
    }

    @FXML
    private void handleLeave() {
        GameNotificationService.unregister();
        if (lobbyModel == null || lobbyController == null) {
            infoAlert("Not connected to the server.");
            return;
        }
        RoomId currentRoomId = lobbyModel.getCurrentRoom();
        if (currentRoomId == null) {
            try { JavaFXApp.showLobbyScene(); } catch (Exception e) {
                System.err.println("[GUI] showLobbyScene failed: " + e.getMessage());
            }
            return;
        }
        System.out.println("GUI: leaving room");
        GuiBackgroundExecutor.submit(() -> {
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

    private void infoAlert(String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle("Info");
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
