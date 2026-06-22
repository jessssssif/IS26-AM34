package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.client.match.ClientMatchModel;
import it.polimi.ingsw.client.observer.InfoListener;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.lobby.LobbyView;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import java.util.List;
import java.util.Objects;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;

/**
 * Translates inbound lobby events into mutations on the
 * {@link ClientLobbyModel} and info lines via {@link InfoListener}
 * (mirror of {@link ClientMatchEventApplier}).
 * The match model is wiped on leave so the next render doesn't flash
 * the previous game.
 *
 * @see ClientLobbyModel
 * @see it.polimi.ingsw.client.observer.InfoListener
 * @see it.polimi.ingsw.client.observer.ModelListener
 */
public class ClientLobbyEventApplier implements LobbyView {

    private final ClientLobbyModel model;
    private final ClientMatchModel matchModel;
    private final InfoListener info;

    /**
     * @param model     the lobby model mutated by incoming events
     * @param matchModel the match model, reset via
     *                   {@link ClientMatchModel#resetForLobby()} on
     *                   leave/join/abnormal-close so stale state from a
     *                   previous game doesn't flash in the next match
     * @param info      receives human-readable info/error lines for the view
     * @throws NullPointerException if any argument is {@code null}
     */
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
        boolean wasMine = Objects.equals(model.getCurrentRoom(), roomId);
        model.onRoomClosed(roomId);
        // After a normal GAME_ENDED keep the state for the end-game screen;
        // reset only on abnormal closes (host quit / disconnect mid-game).
        if (wasMine
                && matchModel.getInteractionState() != ClientMatchModel.InteractionState.GAME_ENDED) {
            matchModel.resetForLobby();
        }
    }

    @Override
    public void notifyRoomJoined(String nickname, RoomId roomId) {
        if (model.getNickname().equals(nickname)) {
            // Entering a room starts a fresh match: clear any leftover state
            // from a previous game (reconnect uses a state snapshot, not this).
            matchModel.resetForLobby();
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
    public void notifyConnectionReady(String nickname, RoomId zombieRoomId, boolean previousMatchEnded) {
        if (!isForMe(nickname)) return;
        if (previousMatchEnded) model.markPreviousMatchEnded();
        model.setZombieRoomId(zombieRoomId);
    }

    @Override
    public void notifyLobbyError(String recipientNickname, String message) {
        if (isForMe(recipientNickname)) {
            model.setLastErrorMessage(message);
            info.onError(message);
        }
    }

    /**
     * Returns {@code true} if {@code recipientNickname} (after normalisation)
     * matches this model's nickname, or if it is {@code null} (broadcasts
     * carry no recipient and are implicitly "for everyone").
     */
    private boolean isForMe(String recipientNickname) {
        // Normalise on receive too — defence in depth against senders
        // that forget to. model.getNickname() is stored normalised.
        if (recipientNickname == null) return true;
        return model.getNickname().equals(
                IdentityNormalizer.normalizeOptionalNickname(recipientNickname));
    }
}
