package it.polimi.ingsw.shared.lobby;

/**
 * Lobby-facing room member snapshot.
 */
public record RoomPlayerView(
        String nickname,
        boolean host,
        boolean ready
) {
}

