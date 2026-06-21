package it.polimi.ingsw.server.db;

import java.time.LocalDate;

/**
 * Immutable snapshot of one player's result at the end of a game.
 * {@code roomId} and {@code endTime} are nullable for the legacy
 * constructor used by existing tests.
 *
 * @param roomId      id of the room the match was played in, or
 *                     {@code null} when constructed via the legacy
 *                     constructor
 * @param endTime      timestamp the match ended at, or {@code null} when
 *                     constructed via the legacy constructor
 * @param nickname     the player this result belongs to
 * @param prestige     final prestige score
 * @param food         final food count (leaderboard tiebreaker after prestige)
 * @param gameDate     calendar date the match was played
 * @param playerCount  number of players in the match (leaderboards are
 *                     scoped per player count)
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
    /**
     * Legacy constructor: leaves {@code roomId} and {@code endTime} unset
     * ({@code null}). Retained for existing tests that predate room/end-time
     * tracking.
     */
    public GameResult(String nickname, int prestige, int food, LocalDate gameDate, int playerCount) {
        this(null, null, nickname, prestige, food, gameDate, playerCount);
    }
}
