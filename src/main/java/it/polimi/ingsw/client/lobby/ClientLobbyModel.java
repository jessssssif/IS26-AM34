package it.polimi.ingsw.client.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;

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
    }

    public void onRoomUpdated(RoomSummaryView room) {
        Objects.requireNonNull(room, "room cannot be null");
        openRooms.put(room.roomId(), room);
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
}
