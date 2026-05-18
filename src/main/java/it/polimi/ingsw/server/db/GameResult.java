package it.polimi.ingsw.server.db;

import java.time.LocalDate;

/**
 * Immutable snapshot of one player's result at the end of a game.
 * {@code roomId} and {@code endTime} are nullable for the legacy
 * constructor used by existing tests.
 */
public record GameResult(
        String roomId,
        String endTime,
        String nickname,
        int prestige,
        int food,
        LocalDate gameDate,
        int playerCount
) {
    /** Legacy constructor: leaves room context unset. */
    public GameResult(String nickname, int prestige, int food, LocalDate gameDate, int playerCount) {
        this(null, null, nickname, prestige, food, gameDate, playerCount);
    }
}
