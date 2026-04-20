package it.polimi.ingsw.shared.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.List;

/**
 * Lobby-facing summary of a room.
 */
public record RoomSummaryView(
        RoomId roomId,
        String ownerNickname,
        int targetPlayers,
        int connectedPlayers,
        int minimumPlayersToStart,
        RoomState state,
        List<RoomPlayerView> players
) {
}

