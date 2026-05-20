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

    public SqlResultRepository(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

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
