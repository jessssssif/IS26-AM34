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
 *
 * @see GameRoomContext
 * @see it.polimi.ingsw.server.lobby.LobbyControllerImpl
 * @see it.polimi.ingsw.server.match.ServerControllerRouter
 */
public class ServerRoomDirectory {

    private final ConcurrentHashMap<RoomId, GameRoomContext>     rooms = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<RoomId, GameStateController> controllers = new ConcurrentHashMap<>();
    private final AtomicLong roomSequence = new AtomicLong(0);

    public ServerRoomDirectory() {}

    // ── Room lifecycle ─────────────────────────────────────────────────────

    /**
     * Creates a new room with a fresh, sequentially-generated
     * {@link RoomId} (format {@code "room-N"}) and stores it.
     *
     * @param ownerNickname          the room's initial host
     * @param targetPlayers          desired final player count (validated
     *                               by {@link GameRoomContext}'s constructor)
     * @param minimumPlayersToStart  minimum ready players for
     *                               {@link GameRoomContext#canHostStartNow()}
     *                               to allow starting
     * @return the newly-created, open room context
     * @throws IllegalArgumentException if {@code targetPlayers} or
     *         {@code minimumPlayersToStart} are out of range (propagated
     *         from {@link GameRoomContext}'s constructor)
     */
    public GameRoomContext openRoom(String ownerNickname, int targetPlayers,
                                    int minimumPlayersToStart) {
        RoomId roomId = new RoomId("room-" + roomSequence.incrementAndGet());
        GameRoomContext room = new GameRoomContext(
                roomId, ownerNickname, targetPlayers, minimumPlayersToStart);
        rooms.put(roomId, room);
        return room;
    }

    /**
     * @param roomId room id to look up
     * @return the room context, or {@link Optional#empty()} if no room
     *         with this id exists (e.g. it was never created, or was
     *         already closed via {@link #closeRoom})
     */
    public Optional<GameRoomContext> getRoom(RoomId roomId) {
        return Optional.ofNullable(rooms.get(roomId));
    }

    /**
     * @return every room currently in {@link it.polimi.ingsw.shared.lobby.RoomState#OPEN}
     *         state — i.e. joinable from the lobby. Rooms that are
     *         in-game or closed are excluded; this is the response to
     *         {@code LIST_OPEN_ROOMS}.
     */
    public List<GameRoomContext> getOpenRooms() {
        List<GameRoomContext> open = new ArrayList<>();
        for (GameRoomContext room : rooms.values()) {
            if (room.isOpen()) open.add(room);
        }
        return open;
    }

    /**
     * Removes {@code roomId} from the directory entirely: the room context
     * (after marking it {@link GameRoomContext#setClosed()}) and any stored
     * controller are both dropped. Idempotent — closing an unknown or
     * already-closed room id is a silent no-op (aside from
     * {@code controllers.remove}, which is itself a no-op if absent).
     *
     * @param roomId room to close
     */
    public void closeRoom(RoomId roomId) {
        GameRoomContext room = rooms.remove(roomId);
        if (room != null) room.setClosed();
        controllers.remove(roomId);
    }

    // ── Controller storage ─────────────────────────────────────────────────

    /**
     * Stores the {@link GameStateController} that was created when this room
     * transitioned to in-game state.
     * Called by {@link it.polimi.ingsw.server.lobby.LobbyControllerImpl} after
     * building the initial game state.
     */
    public void storeController(RoomId roomId, GameStateController controller) {
        controllers.put(roomId, controller);
    }

    /**
     * @param roomId room id to look up
     * @return the room's {@link GameStateController}, or
     *         {@link Optional#empty()} if the room is not yet in-game (or
     *         doesn't exist)
     */
    public Optional<GameStateController> getController(RoomId roomId) {
        return Optional.ofNullable(controllers.get(roomId));
    }

    /**
     * Finds the {@link GameStateController} for the in-game room that the
     * given player nickname belongs to.
     *
     * <p>Scans every room for one that {@link GameRoomContext#isInGame()}
     * and contains {@code nickname} among its players. This is the lookup
     * {@link it.polimi.ingsw.server.match.ServerControllerRouter} relies on
     * to resolve "which room is this player's request for".
     *
     * @param nickname player to look up; must already be in its canonical
     *                  (normalised) form, as stored by
     *                  {@link GameRoomContext#attachPlayer}
     * @return the controller for the player's active room, or
     *         {@link Optional#empty()} if the player is not in any
     *         in-game room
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
