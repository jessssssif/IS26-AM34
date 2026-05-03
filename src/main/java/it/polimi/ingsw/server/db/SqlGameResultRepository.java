package it.polimi.ingsw.server.db;

import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC-backed {@link GameResultRepository}.
 * Works with any JDBC-4-compatible database (MySQL, PostgreSQL, …).
 *
 * <h3>Required schema</h3>
 * <pre>
 * -- MySQL
 * CREATE TABLE IF NOT EXISTS game_results (
 *     id           INT AUTO_INCREMENT PRIMARY KEY,
 *     nickname     VARCHAR(100) NOT NULL,
 *     prestige     INT          NOT NULL,
 *     food         INT          NOT NULL,
 *     game_date    DATE         NOT NULL,
 *     player_count INT          NOT NULL
 * );
 *
 * -- PostgreSQL (replace AUTO_INCREMENT with SERIAL)
 * CREATE TABLE IF NOT EXISTS game_results (
 *     id           SERIAL PRIMARY KEY,
 *     nickname     VARCHAR(100) NOT NULL,
 *     prestige     INT          NOT NULL,
 *     food         INT          NOT NULL,
 *     game_date    DATE         NOT NULL,
 *     player_count INT          NOT NULL
 * );
 * </pre>
 *
 * <h3>config.properties keys</h3>
 * <pre>
 * db.enabled=true
 * db.url=jdbc:mysql://localhost:3306/mesos
 * db.user=mesos
 * db.password=mesos
 * </pre>
 */
public class SqlGameResultRepository implements GameResultRepository {

    private static final String INSERT_SQL =
            "INSERT INTO game_results (nickname, prestige, food, game_date, player_count) " +
            "VALUES (?, ?, ?, ?, ?)";

    private static final String RANKING_SQL =
            "SELECT nickname, prestige, food, game_date, " +
            "RANK() OVER (ORDER BY prestige DESC, food DESC) AS rank " +
            "FROM game_results " +
            "WHERE player_count = ? " +
            "ORDER BY prestige DESC, food DESC";

    private final String url;
    private final String user;
    private final String password;

    public SqlGameResultRepository(String url, String user, String password) {
        this.url      = url;
        this.user     = user;
        this.password = password;
    }

    @Override
    public void save(GameResult result) {
        try (Connection conn = DriverManager.getConnection(url, user, password);
             PreparedStatement ps = conn.prepareStatement(INSERT_SQL)) {
            ps.setString(1, result.nickname());
            ps.setInt   (2, result.prestige());
            ps.setInt   (3, result.food());
            ps.setDate  (4, Date.valueOf(result.gameDate()));
            ps.setInt   (5, result.playerCount());
            ps.executeUpdate();
        } catch (SQLException ex) {
            System.err.println("[DB] Failed to save result for " + result.nickname() + ": " + ex.getMessage());
        }
    }

    @Override
    public List<LeaderboardEntryView> getRanking(int playerCount) {
        List<LeaderboardEntryView> entries = new ArrayList<>();
        try (Connection conn = DriverManager.getConnection(url, user, password);
             PreparedStatement ps = conn.prepareStatement(RANKING_SQL)) {
            ps.setInt(1, playerCount);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    entries.add(new LeaderboardEntryView(
                            rs.getInt   ("rank"),
                            rs.getString("nickname"),
                            rs.getInt   ("prestige"),
                            rs.getInt   ("food"),
                            rs.getDate  ("game_date").toString()
                    ));
                }
            }
        } catch (SQLException ex) {
            System.err.println("[DB] Failed to load ranking for " + playerCount + " players: " + ex.getMessage());
        }
        return entries;
    }
}
