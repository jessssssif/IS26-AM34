package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import it.polimi.ingsw.client.view.gui.GuiBackgroundExecutor;
import it.polimi.ingsw.shared.protocol.RoomId;
import java.util.List;
import java.util.Optional;

/**
 * Controller for the lobby scene (FXML-driven). Subscribes to
 * {@link ClientLobbyModel} as a {@link ModelListener} for auto re-render;
 * delegates user actions to {@link ClientLobbyController} on a worker
 * thread. Dependencies injected via {@link #setDependencies} after FXML
 * load; controller may sit "no-deps" until the user connects.
 */
public class LobbySceneController implements ModelListener {

    private static final int    MAX_NOTIFICATIONS    = 4;
    private static final double NOTIFICATION_LINGER  = 6.0;
    private static final double NOTIFICATION_FADE    = 0.8;

    private ClientLobbyController lobbyController;
    private ClientLobbyModel lobbyModel;
    // One-shot guard so the reconnect prompt fires only the first time
    // a zombieRoomId appears in the model after setDependencies.
    private boolean zombiePromptShown = false;

    @FXML private ListView<RoomSummaryView> roomList;
    @FXML private VBox notificationBox;

    /**
     * Bootstrap injection. May be called with nulls before the user
     * connects. Swaps the {@link ModelListener} registration from any
     * previous model to {@code model}, registers this controller's
     * notification handler with {@link GameNotificationService} (so
     * info/error messages routed there while in the lobby render as banners
     * here), resets the one-shot {@link #zombiePromptShown} guard, and
     * refreshes the room list from {@code model}'s current state.
     *
     * @param controller used to forward refresh/create/join/reconnect commands
     * @param model      the lobby model observed for room-list and zombie-room updates
     */
    public void setDependencies(ClientLobbyController controller, ClientLobbyModel model) {
        this.lobbyController = controller;
        if (this.lobbyModel != null) {
            this.lobbyModel.removeListener(this);
        }
        this.lobbyModel = model;
        zombiePromptShown = false;
        if (model != null) {
            GameNotificationService.register(
                    (msg, isError) -> Platform.runLater(() -> addNotification(msg, isError)));
            model.addListener(this);
            refreshUiFromModel();
        }
    }

    /** FXML lifecycle hook: installs a cell factory that renders each {@link RoomSummaryView} as "Room &lt;id&gt; (players/target, state)". */
    @FXML
    private void initialize() {
        roomList.setCellFactory(lv -> new javafx.scene.control.ListCell<>() {
            @Override
            protected void updateItem(RoomSummaryView item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText("Room " + item.roomId() + "  ("
                            + item.players().size() + "/" + item.targetPlayers()
                            + ", " + item.state() + ")");
                }
            }
        });
    }

    /**
     * {@link ModelListener} callback: the lobby model changed (e.g.
     * {@code ROOM_LIST} applied). Re-renders on the JavaFX Application
     * Thread via {@code Platform.runLater}.
     */
    @Override
    public void onChanged() {
        Platform.runLater(this::refreshUiFromModel);
    }

    /**
     * Repopulates {@link #roomList} from
     * {@link ClientLobbyModel#getOpenRooms()}, then runs the one-shot
     * reconnect prompt ({@link #maybePromptReconnect}) and previous-match
     * notice ({@link #maybeNotifyMatchEnded}) checks.
     */
    private void refreshUiFromModel() {
        if (lobbyModel == null) return;
        List<RoomSummaryView> rooms = lobbyModel.getOpenRooms();
        ObservableList<RoomSummaryView> items = FXCollections.observableArrayList(rooms);
        roomList.setItems(items);
        maybePromptReconnect();
        maybeNotifyMatchEnded();
    }

    /** If the server reported that our previous match has already ended
     *  (its room no longer exists), inform the player once. */
    private void maybeNotifyMatchEnded() {
        if (lobbyModel.consumePreviousMatchEnded()) {
            infoAlert("Your previous match has ended.");
        }
    }

    /** If the server signalled (via CONNECTION_READY) that we were in a
     *  room before, ask the user whether to reconnect. Fires only once
     *  per setDependencies cycle to avoid re-prompting on every fireChanged. */
    private void maybePromptReconnect() {
        if (zombiePromptShown) return;
        RoomId zombie = lobbyModel.getZombieRoomId();
        if (zombie == null) return;
        zombiePromptShown = true;
        showReconnectBanner(zombie);
    }

    /** Inline, non-modal reconnect prompt shown in the notification area:
     *  a message plus Reconnect/Dismiss buttons, so it never blocks the lobby. */
    private void showReconnectBanner(RoomId zombie) {
        if (notificationBox == null) return;
        Label text = new Label("Previous session in room " + zombie.value() + ".");
        text.setStyle("-fx-text-fill: #ffffff; -fx-font-size: 13;");
        Button reconnect = new Button("Reconnect");
        reconnect.setStyle("-fx-background-color: #007ACC; -fx-text-fill: white;"
                + " -fx-font-weight: bold; -fx-padding: 6 14;");
        Button dismiss = new Button("Dismiss");
        dismiss.setStyle("-fx-background-color: #888888; -fx-text-fill: white; -fx-padding: 6 14;");
        HBox banner = new HBox(10, text, reconnect, dismiss);
        banner.setAlignment(Pos.CENTER);
        reconnect.setOnAction(e -> {
            notificationBox.getChildren().remove(banner);
            GuiBackgroundExecutor.submit(() -> {
                try {
                    lobbyController.reconnect(zombie);
                } catch (Exception ex) {
                    Platform.runLater(() -> addNotification("reconnect failed: " + ex.getMessage(), true));
                }
            });
        });
        dismiss.setOnAction(e -> {
            notificationBox.getChildren().remove(banner);
            lobbyModel.setZombieRoomId(null);
            GuiBackgroundExecutor.submit(() -> {
                try {
                    lobbyController.leaveRoom(zombie);
                } catch (Exception ex) {
                    Platform.runLater(() -> addNotification("leave failed: " + ex.getMessage(), true));
                }
            });
        });
        notificationBox.getChildren().add(banner);
    }

    /** "Refresh" button: re-requests {@code ROOM_LIST} via {@link #lobbyController} on a background thread. */
    @FXML
    private void handleRefresh() {
        System.out.println("GUI: refreshing room list");
        if (lobbyController == null) {
            infoAlert("Not connected to the server.");
            return;
        }
        GuiBackgroundExecutor.submit(() -> {
            try {
                lobbyController.refreshOpenRooms();
            } catch (Exception e) {
                Platform.runLater(() -> errorAlert("refreshOpenRooms failed: " + e.getMessage()));
            }
        });
    }

    /**
     * "Create Room" button: shows the modal {@link CreateRoomDialogController}
     * to pick the target player count, then fires {@code createRoom} on a
     * background thread. Fire-and-forget: the actual scene transition to the
     * waiting room is driven by the {@code ROOM_CREATED} event reaching
     * {@link it.polimi.ingsw.client.view.GuiClientView}, which populates
     * {@code currentRoom} on the model before triggering {@code showRoomScene}.
     */
    @FXML
    private void handleCreateRoom() {
        Optional<Integer> result = showCreateRoomDialog();
        result.ifPresent(count -> {
            System.out.println("GUI: create room with " + count + " players");
            if (lobbyController == null) {
                infoAlert("Not connected to the server.");
                return;
            }
            GuiBackgroundExecutor.submit(() -> {
                try {
                    // Fire-and-forget: the actual scene transition is driven
                    // by the ROOM_CREATED event reaching GuiClientView, which
                    // populates currentRoom on the model before triggering
                    // showRoomScene. Calling it directly here used to load
                    // the room scene with an empty model (currentRoom still
                    // null), and the subsequent event-driven switchTo was a
                    // no-op because `current == target` already.
                    lobbyController.createRoom(count);
                } catch (Exception e) {
                    Platform.runLater(() -> errorAlert("createRoom failed: " + e.getMessage()));
                }
            });
        });
    }

    /**
     * Loads {@code create_room_dialog.fxml} as an undecorated, modal dialog
     * owned by this scene's window, shows it, and returns the chosen target
     * player count once the dialog closes.
     *
     * @return the chosen player count, or {@link Optional#empty()} if the
     *         dialog was cancelled or its FXML failed to load
     */
    private Optional<Integer> showCreateRoomDialog() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/create_room_dialog.fxml"));
            Parent root = loader.load();
            CreateRoomDialogController c = loader.getController();
            Stage dialog = new Stage();
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.initOwner(roomList.getScene().getWindow());
            dialog.initStyle(StageStyle.UNDECORATED);
            dialog.setScene(new Scene(root));
            dialog.setResizable(false);
            dialog.showAndWait();
            return c.getResult();
        } catch (Exception e) {
            System.err.println("[GUI] Failed to load create_room_dialog.fxml: " + e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * "Join" button: joins the room selected in {@link #roomList} via
     * {@code joinRoom} on a background thread. Fire-and-forget, same pattern
     * as {@link #handleCreateRoom}: the scene transition follows the
     * {@code ROOM_JOINED} event, or a {@code LOBBY_ERROR} keeps the player in
     * the lobby (e.g. duplicate nickname, room full).
     */
    @FXML
    private void handleJoinSelected() {
        RoomSummaryView selected = roomList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            infoAlert("Select a room first.");
            return;
        }
        System.out.println("GUI: joining " + selected.roomId());
        if (lobbyController == null) {
            infoAlert("Not connected to the server.");
            return;
        }
        GuiBackgroundExecutor.submit(() -> {
            try {
                // Fire-and-forget: same pattern as createRoom — the scene
                // transition is driven by the ROOM_JOINED event, which
                // populates currentRoom on the model. If the server rejects
                // the join (duplicate nickname, room full, ...), it sends
                // LOBBY_ERROR instead when we stay in the lobby.
                lobbyController.joinRoom(selected.roomId());
            } catch (Exception e) {
                Platform.runLater(() -> errorAlert("joinRoom failed: " + e.getMessage()));
            }
        });
    }

    /** "Back" button: unregisters from {@link GameNotificationService} and returns to the connection scene. */
    @FXML
    private void handleBack() {
        GameNotificationService.unregister();
        try {
            JavaFXApp.showConnectionScene();
        } catch (Exception e) {
            System.err.println("[GUI] showConnectionScene failed: " + e.getMessage());
        }
    }

    /**
     * Appends a transient banner to {@link #notificationBox}: styled red for
     * errors, grey otherwise, capped at {@link #MAX_NOTIFICATIONS} (oldest
     * dropped first), and auto-fading out after
     * {@link #NOTIFICATION_LINGER}/{@link #NOTIFICATION_FADE} seconds. Used
     * both for {@link GameNotificationService}-routed messages and the
     * reconnect/leave outcomes from {@link #showReconnectBanner}.
     *
     * @param message the text to display
     * @param isError {@code true} for error styling (red text)
     */
    private void addNotification(String message, boolean isError) {
        if (notificationBox == null) return;
        Label lbl = new Label(message);
        lbl.setWrapText(true);
        lbl.setMaxWidth(560);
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
