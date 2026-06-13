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
 * @see it.polimi.ingsw.shared.match.view.LeaderboardEntryView
 * @see it.polimi.ingsw.server.bootstrap.ServerMain
 */
package it.polimi.ingsw.server.db;
