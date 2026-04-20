package it.polimi.ingsw.server.network;

import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Registry of room contexts hosted by one server process.
 */
public class ServerRoomDirectory {

    private final ConcurrentHashMap<RoomId, GameRoomContext> rooms = new ConcurrentHashMap<>();
    private final AtomicLong roomSequence = new AtomicLong(0);

    public ServerRoomDirectory() {
    }

    public GameRoomContext openRoom(
            String ownerNickname,
            int targetPlayers,
            int minimumPlayersToStart
    ) {
        RoomId roomId = new RoomId("room-" + roomSequence.incrementAndGet());
        GameRoomContext room = new GameRoomContext(
                roomId,
                ownerNickname,
                targetPlayers,
                minimumPlayersToStart,
                null,
                null
        );
        rooms.put(roomId, room);
        return room;
    }

    public Optional<GameRoomContext> getRoom(RoomId roomId) {
        return Optional.ofNullable(rooms.get(roomId));
    }

    public List<GameRoomContext> getOpenRooms() {
        List<GameRoomContext> openRooms = new ArrayList<>();
        for (GameRoomContext room : rooms.values()) {
            if (room.isOpen()) {
                openRooms.add(room);
            }
        }
        return openRooms;
    }

    public void closeRoom(RoomId roomId) {
        GameRoomContext room = rooms.remove(roomId);
        if (room != null) {
            room.setClosed();
        }
    }
}
