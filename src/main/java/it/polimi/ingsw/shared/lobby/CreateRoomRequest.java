package it.polimi.ingsw.shared.lobby;

import java.io.Serializable;

import java.io.Serial;

/**
 * Client request to create a room, the parameter object for
 * {@link LobbyService#createRoom(CreateRoomRequest)}, sent for a
 * {@code CREATE_ROOM} action (see
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;5.3).
 *
 * <p>Carries only what {@code LobbyService.createRoom} needs — the
 * transport that delivered it is already known to the registry by
 * {@code ConnectionId}. On success the server replies with a
 * {@code "ROOM_CREATED"} event carrying the generated
 * {@link it.polimi.ingsw.shared.protocol.RoomId}.
 *
 * @param ownerNickname the requesting player's (normalised) nickname; becomes the room's host
 * @param targetPlayers the number of players the room should accept (2-5)
 */
public record CreateRoomRequest(
        String ownerNickname,
        int targetPlayers
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
