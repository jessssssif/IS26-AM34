package it.polimi.ingsw.shared.lobby;

import java.io.Serializable;

import java.io.Serial;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.List;

/**
 * Lobby-facing summary of a room: full snapshot of a room's id, ownership,
 * capacity, lifecycle state, and members. Carried by
 * {@code "ROOM_CREATED"}, {@code "ROOM_UPDATED"}, and {@code "ROOM_LIST"}
 * events via {@link LobbyView}, and returned by
 * {@link LobbyService#listOpenRooms()}.
 *
 * @param roomId                the room's id (case-insensitive, see {@link RoomId})
 * @param ownerNickname         the current host's (normalised) nickname;
 *                              may change if the host leaves and another
 *                              member is promoted (see
 *                              {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1)
 * @param targetPlayers         the desired final player count for this room (2-5)
 * @param connectedPlayers      the number of players currently connected to the room
 * @param minimumPlayersToStart the minimum number of ready players the
 *                              host needs before {@code START_ROOM} is
 *                              accepted
 * @param state                 the room's lifecycle state
 * @param players               one entry per connected member, with their host/ready flags
 */
public record RoomSummaryView(
        RoomId roomId,
        String ownerNickname,
        int targetPlayers,
        int connectedPlayers,
        int minimumPlayersToStart,
        RoomState state,
        List<RoomPlayerView> players
) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}

