package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;

import java.util.List;
import java.util.Objects;

/**
 * Translates inbound lobby network events into model mutations +
 * info messages. Mirrors the design of
 * {@link it.polimi.ingsw.client.match.ClientMatchEventApplier}: the
 * model is observable, transient strings flow through a separate
 * {@link InfoListener}.
 * <p>The match model reference is used to wipe match state when the
 * local player leaves a room (in-game or lobby), so the next render
 * after returning to the lobby doesn't briefly flash the old game
 * snapshot.
 */
public class ClientLobbyEventApplier implements LobbyView {

    private final ClientLobbyModel model;
    private final ClientMatchModel matchModel;
    private final InfoListener info;

    public ClientLobbyEventApplier(ClientLobbyModel model,
                                   ClientMatchModel matchModel,
                                   InfoListener info) {
        this.model = Objects.requireNonNull(model, "model cannot be null");
        this.matchModel = Objects.requireNonNull(matchModel, "matchModel cannot be null");
        this.info = Objects.requireNonNull(info, "info cannot be null");
    }

    @Override
    public void notifyRoomList(String recipientNickname, List<RoomSummaryView> rooms) {
        if (!isForMe(recipientNickname)) return;
        model.setOpenRooms(rooms);
    }

    @Override
    public void notifyRoomCreated(RoomSummaryView room) {
        model.onRoomCreated(room);
        if (model.getNickname().equals(room.ownerNickname())) {
            info.onInfo("Room created. Share this ID with your friends: "
                    + room.roomId().value());
        }
    }

    @Override
    public void notifyRoomUpdated(RoomSummaryView room) {
        model.onRoomUpdated(room);
    }

    @Override
    public void notifyRoomClosed(RoomId roomId) {
        model.onRoomClosed(roomId);
    }

    @Override
    public void notifyRoomJoined(String nickname, RoomId roomId) {
        if (model.getNickname().equals(nickname)) {
            model.setCurrentRoom(roomId);
            info.onInfo("Joined room " + roomId.value() + ".");
        } else if (Objects.equals(model.getCurrentRoom(), roomId)) {
            info.onInfo(nickname + " joined the room.");
        }
    }

    @Override
    public void notifyRoomLeft(String nickname, RoomId roomId) {
        if (model.getNickname().equals(nickname) && Objects.equals(model.getCurrentRoom(), roomId)) {
            model.clearCurrentRoom();
            matchModel.resetForLobby();
            info.onInfo("You left room " + roomId.value() + ".");
        }
    }

    @Override
    public void notifyRoomReadyChanged(String nickname, RoomId roomId, boolean ready) {
        if (Objects.equals(model.getCurrentRoom(), roomId)) {
            info.onInfo(nickname + (ready ? " is ready." : " is not ready."));
        }
        // No model mutation here: the server immediately sends
        // ROOM_UPDATED with the new state, which fires the listener.
    }

    @Override
    public void notifyRoomStarted(RoomId roomId) {
        if (Objects.equals(model.getCurrentRoom(), roomId)) {
            info.onInfo("Room " + roomId.value() + " started. Waiting for game setup...");
        }
    }

    @Override
    public void notifyConnectionReady(String nickname, RoomId zombieRoomId) {
        if (!isForMe(nickname)) return;
        model.setZombieRoomId(zombieRoomId);
    }

    @Override
    public void notifyLobbyError(String recipientNickname, String message) {
        if (isForMe(recipientNickname)) {
            model.setLastErrorMessage(message);
            info.onError(message);
        }
    }

    private boolean isForMe(String recipientNickname) {
        return recipientNickname == null || model.getNickname().equals(recipientNickname);
    }
}
