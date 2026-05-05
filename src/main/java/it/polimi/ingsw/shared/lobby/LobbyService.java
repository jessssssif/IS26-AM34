package it.polimi.ingsw.shared.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.List;

/**
 * Server-side lobby and room lifecycle contract.
 */
public interface LobbyService {

    RoomId createRoom(CreateRoomRequest request);

    /**
     * Tries to add the requesting player to the target room.
     *
     * @return {@code true} when the player was actually added to the room,
     *         {@code false} when the request was rejected (room not found/full,
     *         duplicate player, room already started, ...).
     */
    boolean joinRoom(JoinRoomRequest request);

    /**
     * Tries to remove the requesting player from the target room.
     *
     * @return {@code true} when the player was actually removed,
     *         {@code false} when no state change happened.
     */
    boolean leaveRoom(String nickname, RoomId roomId);

    void markReady(String nickname, RoomId roomId, boolean ready);

    void startRoom(String nickname, RoomId roomId);

    boolean reconnect(String nickname, RoomId roomId);

    List<RoomSummaryView> listOpenRooms();
}
