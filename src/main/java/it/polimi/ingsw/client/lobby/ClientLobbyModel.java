package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.lobby.RoomState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Lightweight client-side lobby/room state container.
 */
public class ClientLobbyModel {

    private final String nickname;
    private final Map<RoomId, RoomSummaryView> openRooms = new LinkedHashMap<>();
    private RoomId currentRoom;

    public ClientLobbyModel(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            throw new IllegalArgumentException("nickname cannot be blank");
        }
        this.nickname = nickname;
    }

    public String getNickname() {
        return nickname;
    }

    public void setOpenRooms(List<RoomSummaryView> rooms) {
        openRooms.clear();
        if (rooms == null) {
            return;
        }
        for (RoomSummaryView room : rooms) {
            openRooms.put(room.roomId(), room);
        }
    }

    public void onRoomCreated(RoomSummaryView room) {
        Objects.requireNonNull(room, "room cannot be null");
        openRooms.put(room.roomId(), room);
        if (containsMe(room)) {
            currentRoom = room.roomId();
        }
    }

    public void onRoomUpdated(RoomSummaryView room) {
        Objects.requireNonNull(room, "room cannot be null");
        openRooms.put(room.roomId(), room);
        if (containsMe(room)) {
            currentRoom = room.roomId();
        }
    }

    public void onRoomClosed(RoomId roomId) {
        openRooms.remove(roomId);
        if (Objects.equals(currentRoom, roomId)) {
            currentRoom = null;
        }
    }

    public void setCurrentRoom(RoomId roomId) {
        this.currentRoom = roomId;
    }

    public void clearCurrentRoom() {
        this.currentRoom = null;
    }

    public RoomId getCurrentRoom() {
        return currentRoom;
    }

    public List<RoomSummaryView> getOpenRooms() {
        return new ArrayList<>(openRooms.values());
    }

    public boolean isInRoom() {
        return currentRoom != null;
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
                .map(it.polimi.ingsw.shared.lobby.RoomPlayerView::ready)
                .orElse(false);
    }

    public boolean canCurrentHostStartRoom() {
        RoomSummaryView room = getCurrentRoomSummary();
        if (room == null || room.state() != RoomState.OPEN || !isCurrentUserHost()) {
            return false;
        }
        long readyPlayers = room.players().stream()
                .filter(it.polimi.ingsw.shared.lobby.RoomPlayerView::ready)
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
