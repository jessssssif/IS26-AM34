package it.polimi.ingsw.client.view.gui.controller;

import it.polimi.ingsw.client.bootstrap.JavaFXApp;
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
import it.polimi.ingsw.client.view.gui.GuiBackgroundExecutor;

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

    private ClientLobbyController lobbyController;
    private ClientLobbyModel lobbyModel;

    @FXML private ListView<RoomSummaryView> roomList;

    /** Bootstrap injection. May be called with nulls before the user connects. */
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
                infoAlert("Not connected to the server.");
                return;
            }
            GuiBackgroundExecutor.submit(() -> {
                try {
                    lobbyController.createRoom(count);
                    Platform.runLater(JavaFXApp::showRoomScene);
                } catch (Exception e) {
                    Platform.runLater(() -> errorAlert("createRoom failed: " + e.getMessage()));
                }
            });
        });
    }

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
                lobbyController.joinRoom(selected.roomId());
                Platform.runLater(JavaFXApp::showRoomScene);
            } catch (Exception e) {
                Platform.runLater(() -> errorAlert("joinRoom failed: " + e.getMessage()));
            }
        });
    }

    @FXML
    private void handleBack() {
        try {
            JavaFXApp.showConnectionScene();
        } catch (Exception e) {
            System.err.println("[GUI] showConnectionScene failed: " + e.getMessage());
        }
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
