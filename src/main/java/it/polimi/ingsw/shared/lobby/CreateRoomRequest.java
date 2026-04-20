package it.polimi.ingsw.shared.lobby;

import it.polimi.ingsw.shared.protocol.TransportType;

/**
 * Client request to create a room.
 */
public record CreateRoomRequest(
        String ownerNickname,
        int targetPlayers,
        TransportType transportType
) {
}

