/**
 * Persistence layer for end-game results and the all-time leaderboard.
 *
 * <p>{@link it.polimi.ingsw.server.db.ResultRepository} is the strategy
 * interface: {@code save} persists one player's
 * {@link it.polimi.ingsw.server.db.GameResult} (room, end time, nickname,
 * prestige, food, date, player count) and never propagates failures to the
 * caller; {@code getRanking} returns the ranked leaderboard for a given
 * player count, ordered by prestige then food, as a list of
 * {@link it.polimi.ingsw.shared.match.view.LeaderboardEntryView}.
 *
 * <p>Two implementations are selected by {@code ServerMain} based on the
 * {@code db.enabled} configuration flag:
 * {@link it.polimi.ingsw.server.db.SqlResultRepository}, a JDBC-backed
 * implementation whose persistence logic lives entirely in MySQL stored
 * procedures ({@code sp_save_result}, {@code sp_get_ranking}), and
 * {@link it.polimi.ingsw.server.db.NoOpResultRepository}, a silent no-op
 * used when no database is configured so the game runs normally without
 * persistence.
 *
 * <h2>Why persistence never fails the game</h2>
 * {@code save}'s "never propagates failures" contract reflects what the
 * leaderboard is: a bonus record of a match that has already ended
 * successfully from the players' point of view. A database outage at the
 * moment a game ends must not turn a completed match into an error screen —
 * {@code NoOpResultRepository} and a failing {@code SqlResultRepository}
 * therefore look identical to {@code EndGameController}, which always
 * proceeds to broadcast the final leaderboard regardless. Pushing the ranking
 * query into stored procedures ({@code sp_save_result}, {@code sp_get_ranking})
 * keeps the ordering/tie-breaking logic (prestige then food) in one place in
 * the schema, rather than duplicated between the Java query and any reporting
 * tool that reads the same tables.
 *
 * @see it.polimi.ingsw.shared.match.view.LeaderboardEntryView
 * @see it.polimi.ingsw.server.bootstrap.ServerMain
 */
package it.polimi.ingsw.server.db;
