package it.polimi.ingsw.shared.match.view;

import java.io.Serializable;

import java.io.Serial;

/**
 * One row in the all-time leaderboard for a given player count, returned by
 * {@code ResultRepository.getRanking(int)} and carried by the
 * {@code "LEADERBOARD_RESULT"} event sent at game end (alongside
 * {@code "GAME_ENDED"}/{@link EndGameScoreView}).
 *
 * @param rank     the 1-based rank of this entry within the leaderboard for
 *                 its player count
 * @param nickname the player's (normalised) nickname
 * @param prestige the final prestige total recorded for this game
 * @param food     the final food total recorded for this game
 * @param gameDate the date the recorded game was played, as stored by
 *                 {@code ResultRepository} (implementation-defined format)
 */
public record LeaderboardEntryView(
        int    rank,
        String nickname,
        int    prestige,
        int    food,
        String gameDate
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
