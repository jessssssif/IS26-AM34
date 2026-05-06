package it.polimi.ingsw.shared.lobby;

import java.io.Serializable;

import java.io.Serial;

/**
 * Client request to create a room. Carries only what
 * {@code LobbyService.createRoom} needs — the transport that delivered
 * it is already known to the registry by {@code ConnectionId}.
 */
public record CreateRoomRequest(
        String ownerNickname,
        int targetPlayers
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
