package it.polimi.ingsw.shared.lobby;

import java.io.Serializable;

import java.io.Serial;
/**
 * Lobby-facing room member snapshot.
 */
public record RoomPlayerView(
        String nickname,
        boolean host,
        boolean ready
) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}

