package it.polimi.ingsw.server.network;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Registry of {@link GameRoomContext} instances and their associated
 * {@link GameStateController} objects.
 * <p>
 * Thread-safe: all maps are {@link ConcurrentHashMap}.
 */
public class ServerRoomDirectory {

    private final ConcurrentHashMap<RoomId, GameRoomContext>     rooms       = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<RoomId, GameStateController> controllers = new ConcurrentHashMap<>();
    private final AtomicLong roomSequence = new AtomicLong(0);

    public ServerRoomDirectory() {}

    // ── Room lifecycle ─────────────────────────────────────────────────────

    public GameRoomContext openRoom(String ownerNickname, int targetPlayers,
                                    int minimumPlayersToStart) {
        RoomId roomId = new RoomId("room-" + roomSequence.incrementAndGet());
        GameRoomContext room = new GameRoomContext(
                roomId, ownerNickname, targetPlayers, minimumPlayersToStart, null, null);
        rooms.put(roomId, room);
        return room;
    }

    public Optional<GameRoomContext> getRoom(RoomId roomId) {
        return Optional.ofNullable(rooms.get(roomId));
    }

    /** Returns all rooms regardless of state (open, in-game, closed). */
    public List<GameRoomContext> getOpenRooms() {
        List<GameRoomContext> open = new ArrayList<>();
        for (GameRoomContext room : rooms.values()) {
            if (room.isOpen()) open.add(room);
        }
        return open;
    }

    public void closeRoom(RoomId roomId) {
        GameRoomContext room = rooms.remove(roomId);
        if (room != null) room.setClosed();
        controllers.remove(roomId);
    }

    // ── Controller storage ─────────────────────────────────────────────────

    /**
     * Stores the {@link GameStateController} that was created when this room
     * transitioned to in-game state.
     * Called by {@link it.polimi.ingsw.server.lobby.LobbyServiceImpl} after
     * building the initial game state.
     */
    public void storeController(RoomId roomId, GameStateController controller) {
        controllers.put(roomId, controller);
    }

    public Optional<GameStateController> getController(RoomId roomId) {
        return Optional.ofNullable(controllers.get(roomId));
    }

    /**
     * Finds the {@link GameStateController} for the in-game room that the
     * given player nickname belongs to.
     * Returns {@link Optional#empty()} if the player is not in any active room.
     */
    public Optional<GameStateController> getControllerForPlayer(String nickname) {
        for (Map.Entry<RoomId, GameRoomContext> entry : rooms.entrySet()) {
            if (entry.getValue().isInGame()
                    && entry.getValue().getPlayers().contains(nickname)) {
                return getController(entry.getKey());
            }
        }
        return Optional.empty();
    }
}
