package it.polimi.ingsw.server.db;

import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;

import java.util.List;

/**
 * Persistence contract for game results.
 * Implementations may be backed by a real SQL database or be a no-op.
 */
public interface GameResultRepository {

    /**
     * Persists the result for one player.
     * Failures are logged internally and never propagate to callers.
     */
    void save(GameResult result);

    /**
     * Returns the ranked leaderboard for games of the given player count,
     * ordered by prestige descending, food descending as tiebreaker.
     * Returns an empty list on any error or when the DB is unavailable.
     */
    List<LeaderboardEntryView> getRanking(int playerCount);
}
