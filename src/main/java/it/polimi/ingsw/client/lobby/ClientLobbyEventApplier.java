package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.client.view.ClientView;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;

import java.util.List;
import java.util.Objects;

/**
 * Client-side lobby notification adapter.
 */
public class ClientLobbyEventApplier implements LobbyView {

    private final ClientLobbyModel model;
    private final ClientView view;

    public ClientLobbyEventApplier(ClientLobbyModel model, ClientView view) {
        this.model = Objects.requireNonNull(model, "model cannot be null");
        this.view = Objects.requireNonNull(view, "view cannot be null");
    }

    @Override
    public void notifyRoomList(String recipientNickname, List<RoomSummaryView> rooms) {
        if (!isForMe(recipientNickname)) {
            return;
        }
        model.setOpenRooms(rooms);
        view.renderLobby(model);
    }

    @Override
    public void notifyRoomCreated(RoomSummaryView room) {
        model.onRoomCreated(room);
        view.renderLobby(model);
    }

    @Override
    public void notifyRoomUpdated(RoomSummaryView room) {
        model.onRoomUpdated(room);
        view.renderLobby(model);
    }

    @Override
    public void notifyRoomClosed(RoomId roomId) {
        model.onRoomClosed(roomId);
        view.renderLobby(model);
    }

    @Override
    public void notifyRoomJoined(String nickname, RoomId roomId) {
        if (model.getNickname().equals(nickname)) {
            model.setCurrentRoom(roomId);
        }
        view.renderLobby(model);
    }

    @Override
    public void notifyRoomLeft(String nickname, RoomId roomId) {
        if (model.getNickname().equals(nickname) && Objects.equals(model.getCurrentRoom(), roomId)) {
            model.clearCurrentRoom();
        }
        view.renderLobby(model);
    }

    @Override
    public void notifyRoomReadyChanged(String nickname, RoomId roomId, boolean ready) {
        if (Objects.equals(model.getCurrentRoom(), roomId)) {
            view.showInfo(nickname + (ready ? " is ready." : " is not ready."));
        }
        view.renderLobby(model);
    }

    @Override
    public void notifyRoomStarted(RoomId roomId) {
        if (Objects.equals(model.getCurrentRoom(), roomId)) {
            view.showInfo("Room " + roomId.value() + " started. Waiting for game setup...");
            view.renderLobby(model);
        }
    }

    @Override
    public void notifyLobbyError(String recipientNickname, String message) {
        if (isForMe(recipientNickname)) {
            model.setLastErrorMessage(message);
            view.showError(message);
        }
    }

    private boolean isForMe(String recipientNickname) {
        return recipientNickname == null || model.getNickname().equals(recipientNickname);
    }
}
