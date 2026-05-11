package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.JavaFXApp;
import it.polimi.ingsw.client.lobby.ClientLobbyController;
import it.polimi.ingsw.client.lobby.ClientLobbyModel;
import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.ListView;

import java.util.List;
import java.util.Optional;

/**
 * Controller for the lobby scene (FXML-driven).
 *
 * <p>Subscribes to the {@link ClientLobbyModel} as a {@link ModelListener}
 * so the room list re-renders automatically whenever the model changes
 * (Observer pattern). On user action, delegates to the
 * {@link ClientLobbyController} — which is the only object permitted to
 * mutate the lobby state on the server side.
 *
 * <p>Dependencies ({@code lobbyController} and {@code lobbyModel}) are
 * injected by the JavaFX bootstrap via {@link #setDependencies} after
 * the FXML is loaded; the controller can be in a "no-deps" state
 * (mock mode), in which case user actions are no-ops with an alert.
 */
public class LobbySceneController implements ModelListener {

    private ClientLobbyController lobbyController;
    private ClientLobbyModel lobbyModel;

    @FXML private ListView<RoomSummaryView> roomList;

    /** Injection point for nogui bootstrap. May be called with nulls in mock mode. */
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

    @Override
    public void onChanged() {
        Platform.runLater(this::refreshUiFromModel);
    }

    private void refreshUiFromModel() {
        if (lobbyModel == null) return;
        List<RoomSummaryView> rooms = lobbyModel.getOpenRooms();
        ObservableList<RoomSummaryView> items = FXCollections.observableArrayList(rooms);
        roomList.setItems(items);
    }

    @FXML
    private void handleRefresh() {
        System.out.println("GUI: refreshing room list");
        if (lobbyController != null) {
            lobbyController.refreshOpenRooms();
        } else {
            mockAlert("Mock mode — no live lobby controller wired.");
        }
    }

    @FXML
    private void handleCreateRoom() {
        ChoiceDialog<Integer> dialog = new ChoiceDialog<>(4, 2, 3, 4, 5);
        dialog.setTitle("Create New Room");
        dialog.setHeaderText("Select the max players per room");
        dialog.setContentText("Number of players:");
        Optional<Integer> result = dialog.showAndWait();
        result.ifPresent(count -> {
            System.out.println("GUI: create room with " + count + " players");
            if (lobbyController == null) {
                mockAlert("Mock mode — room create not wired.");
                return;
            }
            try {
                lobbyController.createRoom(count);
                JavaFXApp.showRoomScene();
            } catch (Exception e) {
                System.err.println("[GUI] createRoom failed: " + e.getMessage());
            }
        });
    }

    @FXML
    private void handleJoinSelected() {
        RoomSummaryView selected = roomList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            mockAlert("Select a room first.");
            return;
        }
        System.out.println("GUI: joining " + selected.roomId());
        if (lobbyController == null) {
            mockAlert("Mock mode — room join not wired.");
            return;
        }
        try {
            lobbyController.joinRoom(selected.roomId());
            JavaFXApp.showRoomScene();
        } catch (Exception e) {
            System.err.println("[GUI] joinRoom failed: " + e.getMessage());
        }
    }

    @FXML
    private void handleBack() {
        try {
            JavaFXApp.showConnectionScene();
        } catch (Exception e) {
            System.err.println("[GUI] showConnectionScene failed: " + e.getMessage());
        }
    }

    private void mockAlert(String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle("Mock");
        a.setHeaderText(null);
        a.setContentText(msg);
        a.showAndWait();
    }
}
