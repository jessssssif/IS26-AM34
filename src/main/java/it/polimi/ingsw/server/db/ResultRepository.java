package it.polimi.ingsw.server.db;

import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;

import java.util.List;

/**
 * Persistence contract for game results.
 * Implementations may be backed by a real SQL database or be a no-op.
 */
public interface ResultRepository {

    /**
     * Persists the result for one player.
     * Failures are logged internally and never propagate to callers — a
     * persistence failure must not affect the outcome of a match for the
     * players still connected.
     *
     * @param result the player's end-of-game snapshot (room, end time,
     *                nickname, prestige, food, date, player count)
     */
    void save(GameResult result);

    /**
     * Returns the ranked leaderboard for games of the given player count,
     * ordered by prestige descending, food descending as tiebreaker.
     * Returns an empty list on any error or when the DB is unavailable.
     *
     * @param playerCount number of players in the games to rank
     *                     (leaderboards are scoped per player count)
     * @return ranked entries, possibly empty; never {@code null}
     */
    List<LeaderboardEntryView> getRanking(int playerCount);
}
