package it.polimi.ingsw.server.db;

import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC-backed {@link ResultRepository}. All persistence logic lives
 * in MySQL stored procedures ({@code sp_save_result},
 * {@code sp_get_ranking}) defined in {@code src/main/resources/db/schema.sql}.
 * Java code only opens connections and invokes the procedures via
 * {@link CallableStatement}; no SQL is hardcoded here.
 *
 * <p>The schema must be installed before the server is started:
 * {@code mysql -u root -p < schema.sql}.
 *
 * <p>Failures are logged and never propagate, so the game keeps
 * running when the DB is unavailable.
 *
 * <p>Required {@code config.properties} keys: {@code db.enabled},
 * {@code db.url}, {@code db.user}, {@code db.password}.
 */
@SuppressWarnings("SqlDialectInspection")
public class SqlResultRepository implements ResultRepository {

    private static final String CALL_SAVE = "{call sp_save_result(?, ?, ?, ?, ?, ?, ?)}";
    private static final String CALL_RANKING = "{call sp_get_ranking(?)}";

    private final String url;
    private final String user;
    private final String password;

    /**
     * Stores connection parameters; does not open a connection. Each
     * operation opens and closes its own short-lived JDBC connection (see
     * {@link #save} and {@link #getRanking}).
     *
     * @param url      JDBC URL, e.g. {@code jdbc:mysql://localhost:3306/mesos}
     * @param user     database user
     * @param password database password
     */
    public SqlResultRepository(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /**
     * Opens a connection and invokes {@code sp_save_result} with
     * {@code result}'s fields, in column order: room id, end time,
     * nickname, prestige, food, game date, player count.
     *
     * <p>{@code synchronized} because {@link DriverManager#getConnection}
     * and short-lived JDBC connections are not guaranteed safe for
     * uncoordinated concurrent use across threads from the shared executor;
     * serialising saves keeps this simple at the project's scale (results
     * are saved once per player at game end, not on a hot path).
     *
     * <p>On {@link SQLException} the error is logged to {@code System.err}
     * and swallowed — per {@link ResultRepository#save}, persistence
     * failures must not propagate to the caller.
     *
     * @param result the player's end-of-game snapshot to persist
     */
    @Override
    public synchronized void save(GameResult result) {
        try (Connection conn = DriverManager.getConnection(url, user, password);
             CallableStatement cs = conn.prepareCall(CALL_SAVE)) {
            cs.setString(1, result.roomId());
            cs.setString(2, result.endTime());
            cs.setString(3, result.nickname());
            cs.setInt(4, result.prestige());
            cs.setInt(5, result.food());
            cs.setDate(6, Date.valueOf(result.gameDate()));
            cs.setInt(7, result.playerCount());
            cs.executeUpdate();
        } catch (SQLException ex) {
            System.err.println("[DB] sp_save_result failed for " + result.nickname() + ": " + ex.getMessage());
        }
    }

    /**
     * Opens a connection and invokes {@code sp_get_ranking(playerCount)},
     * mapping each result row to a {@link LeaderboardEntryView} (rank
     * position, nickname, prestige, food, game date). The stored procedure
     * is responsible for the prestige-then-food ordering described in
     * {@link ResultRepository#getRanking}.
     *
     * <p>On {@link SQLException} the error is logged to {@code System.err}
     * and an empty list is returned, per
     * {@link ResultRepository#getRanking}.
     *
     * @param playerCount number of players in the games to rank
     * @return ranked entries, possibly empty; never {@code null}
     */
    @Override
    public List<LeaderboardEntryView> getRanking(int playerCount) {
        List<LeaderboardEntryView> entries = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(url, user, password);
             CallableStatement cs = conn.prepareCall(CALL_RANKING)) {
            cs.setInt(1, playerCount);
            try (ResultSet rs = cs.executeQuery()) {
                while (rs.next()) {
                    entries.add(new LeaderboardEntryView(
                            rs.getInt("rank_pos"),
                            rs.getString("nickname"),
                            rs.getInt("prestige"),
                            rs.getInt("food"),
                            rs.getDate("game_date").toString()
                    ));
                }
            }
        } catch (SQLException ex) {
            System.err.println("[DB] sp_get_ranking failed for " + playerCount + " players: " + ex.getMessage());
        }
        return entries;
    }
}
