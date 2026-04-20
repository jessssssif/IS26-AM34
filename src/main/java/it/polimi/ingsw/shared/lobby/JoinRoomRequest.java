package it.polimi.ingsw.shared.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;

/**
 * Client request to join an existing room.
 */
public record JoinRoomRequest(
        String nickname,
        RoomId roomId
) {
}

