package it.polimi.ingsw.shared.lobby;

import java.io.Serializable;

import java.io.Serial;
import it.polimi.ingsw.shared.protocol.RoomId;

/**
 * Client request to join an existing room.
 */
public record JoinRoomRequest(
        String nickname,
        RoomId roomId
) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}

