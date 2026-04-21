package it.polimi.ingsw.shared.lobby;


import java.io.Serial;
import it.polimi.ingsw.shared.protocol.TransportType;

/**
 * Client request to create a room.
 */
public record CreateRoomRequest(
        String ownerNickname,
        int targetPlayers,
        TransportType transportType
) implements java.io.Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}

