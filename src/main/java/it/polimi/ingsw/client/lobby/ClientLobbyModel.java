package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.client.observer.ModelListener;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.lobby.RoomState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import it.polimi.ingsw.shared.lobby.RoomPlayerView;
import it.polimi.ingsw.shared.protocol.IdentityNormalizer;

/**
 * Client-side lobby/room state container. Observable.
 *
 * <p>Every mutator notifies registered {@link ModelListener}s after
 * changing state. Listeners pull what they need from the model on
 * each notification.
 */
public class ClientLobbyModel {

    private final String nickname;
    private final Map<RoomId, RoomSummaryView> openRooms = new LinkedHashMap<>();
    private RoomId currentRoom;
    private RoomId zombieRoomId;
    /**
     * Set by {@code notifyLobbyError}; consumed by callers that need to
     * detect a server-side rejection synchronously (e.g. after a join
     * attempt). Volatile because it is written by the network event
     * dispatch thread and read by the main command loop.
     */
    private volatile String lastErrorMessage;

    /**
     * Set when CONNECTION_READY reports that the previous match has ended
     * (its room no longer exists). Consumed once by the view to show an
     * informational message. Volatile: written by the dispatch thread,
     * read by the view / command loop.
     */
    private volatile boolean previousMatchEnded;

    private final List<ModelListener> listeners = new CopyOnWriteArrayList<>();

    public ClientLobbyModel(String nickname) {
        // Canonical form: aligns with the server-side normalisation and with
        // every isForMe filter on incoming events.
        this.nickname = IdentityNormalizer.normalizeNickname(nickname);
    }

    public void addListener(ModelListener listener) {
        if (listener != null) listeners.add(listener);
    }

    /**
     * Detaches a registered listener so it no longer receives change
     * notifications. Currently unused by the CLI (one view registered
     * for the whole session), exposed as part of the Observer
     * contract — a JavaFX view dismounting a screen will need it.
     */
    @SuppressWarnings("unused")
    public void removeListener(ModelListener listener) {
        listeners.remove(listener);
    }

    private void fireChanged() {
        for (ModelListener l : listeners) {
            l.onChanged();
        }
    }

    public String getNickname() {
        return nickname;
    }

    public void setLastErrorMessage(String message) {
        this.lastErrorMessage = message;
    }

    /**
     * Returns the last lobby error message and clears it atomically.
     * Returns {@code null} if no error is pending.
     */
    public String consumeLastErrorMessage() {
        String snapshot = lastErrorMessage;
        lastErrorMessage = null;
        return snapshot;
    }

    public void markPreviousMatchEnded() {
        this.previousMatchEnded = true;
    }

    /** Returns whether the previous match had ended and clears the flag. */
    public boolean consumePreviousMatchEnded() {
        boolean snapshot = previousMatchEnded;
        previousMatchEnded = false;
        return snapshot;
    }

    public void setOpenRooms(List<RoomSummaryView> rooms) {
        openRooms.clear();
        if (rooms != null) {
            for (RoomSummaryView room : rooms) {
                openRooms.put(room.roomId(), room);
            }
        }
        fireChanged();
    }

    public void onRoomCreated(RoomSummaryView room) {
        Objects.requireNonNull(room, "room cannot be null");
        openRooms.put(room.roomId(), room);
        if (containsMe(room)) {
            currentRoom = room.roomId();
        }
        fireChanged();
    }

    public void onRoomUpdated(RoomSummaryView room) {
        Objects.requireNonNull(room, "room cannot be null");
        openRooms.put(room.roomId(), room);
        if (containsMe(room)) {
            currentRoom = room.roomId();
        }
        fireChanged();
    }

    public void onRoomClosed(RoomId roomId) {
        openRooms.remove(roomId);
        if (Objects.equals(currentRoom, roomId)) {
            currentRoom = null;
        }
        fireChanged();
    }

    public void setCurrentRoom(RoomId roomId) {
        this.currentRoom = roomId;
        fireChanged();
    }

    public void clearCurrentRoom() {
        this.currentRoom = null;
        fireChanged();
    }

    public RoomId getCurrentRoom() {
        return currentRoom;
    }

    public RoomId getZombieRoomId() {
        return zombieRoomId;
    }

    public void setZombieRoomId(RoomId zombieRoomId) {
        this.zombieRoomId = zombieRoomId;
        fireChanged();
    }

    public List<RoomSummaryView> getOpenRooms() {
        return new ArrayList<>(openRooms.values());
    }

    public RoomSummaryView getCurrentRoomSummary() {
        if (currentRoom == null) {
            return null;
        }
        return openRooms.get(currentRoom);
    }

    public boolean isCurrentUserHost() {
        RoomSummaryView room = getCurrentRoomSummary();
        return room != null && nickname.equals(room.ownerNickname());
    }

    public boolean isCurrentUserReady() {
        RoomSummaryView room = getCurrentRoomSummary();
        if (room == null || room.players() == null) {
            return false;
        }
        return room.players().stream()
                .filter(player -> nickname.equals(player.nickname()))
                .findFirst()
                .map(RoomPlayerView::ready)
                .orElse(false);
    }

    public boolean canCurrentHostStartRoom() {
        RoomSummaryView room = getCurrentRoomSummary();
        if (room == null || room.state() != RoomState.OPEN || !isCurrentUserHost()) {
            return false;
        }
        long readyPlayers = room.players().stream()
                .filter(RoomPlayerView::ready)
                .count();
        return readyPlayers >= room.minimumPlayersToStart();
    }

    public boolean isCurrentRoomInGame() {
        RoomSummaryView room = getCurrentRoomSummary();
        return room != null && room.state() == RoomState.IN_GAME;
    }

    private boolean containsMe(RoomSummaryView room) {
        return room.players() != null
                && room.players().stream().anyMatch(player -> nickname.equals(player.nickname()));
    }
}