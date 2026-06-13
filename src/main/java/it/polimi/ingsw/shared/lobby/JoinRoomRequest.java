package it.polimi.ingsw.shared.lobby;

import java.io.Serializable;

import java.io.Serial;
import it.polimi.ingsw.shared.protocol.RoomId;

/**
 * Client request to join an existing room, the parameter object for
 * {@link LobbyService#joinRoom(JoinRoomRequest)}, sent for a
 * {@code JOIN_ROOM} action (see
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;5.3).
 *
 * <p>On success the player is added to the room and every member receives
 * a {@code "ROOM_JOINED"}/{@code "ROOM_UPDATED"} event; on failure (room
 * not found/full, duplicate player, room already started) the request is
 * rejected without changing room state.
 *
 * @param nickname the requesting player's (normalised) nickname
 * @param roomId   the room to join; also normalised (see {@link RoomId})
 */
public record JoinRoomRequest(
        String nickname,
        RoomId roomId
) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}

