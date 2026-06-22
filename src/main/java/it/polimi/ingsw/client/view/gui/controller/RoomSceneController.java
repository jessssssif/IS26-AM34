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

    /**
     * Bootstrap injection. Swaps the {@link ModelListener} registration from
     * any previous model to {@code model}, resets the one-shot
     * {@link #allReadyNotified} guard, registers this controller's
     * notification handler with {@link GameNotificationService}, and
     * refreshes the player list from {@code model}'s current state.
     *
     * @param controller used to forward ready/start/leave commands
     * @param model      the lobby model observed for room-summary updates
     */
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

    /** FXML lifecycle hook: installs a cell factory that renders each {@link RoomPlayerView} with host/ready markers and ready-state colouring. */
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

    /**
     * {@link ModelListener} callback: the lobby model changed (e.g.
     * {@code ROOM_READY_CHANGED}, {@code ROOM_JOINED}/{@code ROOM_UPDATED}
     * applied). Re-renders on the JavaFX Application Thread via
     * {@code Platform.runLater}.
     */
    @Override
    public void onChanged() {
        Platform.runLater(this::refreshUiFromModel);
    }

    /**
     * Re-renders the room title, player list, ready button label, and Start
     * button enabled-state from {@link ClientLobbyModel#getCurrentRoomSummary()}.
     * No-op if no room summary is available yet (e.g. before
     * {@code ROOM_CREATED}/{@code ROOM_JOINED} has been applied).
     *
     * <p>Also drives a one-shot "all players ready" notification: fired the
     * first time {@link ClientLobbyModel#canCurrentHostStartRoom()} becomes
     * {@code true}, and re-armed if it later becomes {@code false} (e.g. a
     * player un-readies).
     */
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

    /** "Ready"/"Cancel Ready" button: toggles this player's ready flag via {@code setReady} on a background thread. */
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

    /**
     * "Start" button (host only): re-checks
     * {@link ClientLobbyModel#canCurrentHostStartRoom()} and, if still
     * satisfied, fires {@code startRoom} on a background thread. The actual
     * transition to the colour-choice scene follows the resulting
     * {@code GAME_STARTED}/lobby-state event, not this method directly.
     */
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

    /**
     * Appends a transient banner to {@link #notificationBox}: styled red for
     * errors, grey otherwise, capped at {@link #MAX_NOTIFICATIONS} (oldest
     * dropped first), and auto-fading out after
     * {@link #NOTIFICATION_LINGER}/{@link #NOTIFICATION_FADE} seconds.
     *
     * @param message the text to display
     * @param isError {@code true} for error styling (red text)
     */
    private void addNotification(String message, boolean isError) {
        if (notificationBox == null) return;
        Label lbl = new Label(message);
        lbl.setWrapText(true);
        lbl.setMaxWidth(460);
        String __c = isError ? "#ff8888" : "#cccccc";
        lbl.setStyle("-fx-text-fill: " + __c + "; -fx-font-size: 12;");
        notificationBox.getChildren().add(lbl);
        while (notificationBox.getChildren().size() > MAX_NOTIFICATIONS)
            notificationBox.getChildren().removeFirst();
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

    /**
     * "Leave" button: unregisters from {@link GameNotificationService} and
     * asks the server to leave the current room via {@code leaveRoom} on a
     * background thread, then returns to the lobby scene. If no current room
     * is known (e.g. already removed), returns to the lobby immediately
     * without a server round trip.
     */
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

    /** Shows a blocking informational {@link Alert} with {@code msg}. */
    private void infoAlert(String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle("Info");
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }

    /** Logs {@code msg} to stderr and shows a blocking error {@link Alert}. */
    private void errorAlert(String msg) {
        System.err.println("[GUI] " + msg);
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle("Error");
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }
}
