package it.polimi.ingsw.server.db;

import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * JDBC-backed {@link GameResultRepository}. Works with any JDBC-4 driver
 * (MySQL, MariaDB, PostgreSQL).
 *
 * <p>The constructor runs {@code CREATE TABLE IF NOT EXISTS} using the
 * dialect inferred from the URL prefix. Bootstrap failures are logged
 * but do not crash the server: subsequent {@code save()} / {@code getRanking()}
 * surface the same error.
 *
 * <p>Required {@code config.properties} keys: {@code db.enabled},
 * {@code db.url}, {@code db.user}, {@code db.password}.
 */
@SuppressWarnings({"SqlDialectInspection", "SqlNoDataSourceInspection"})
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
        bootstrapSchema();
    }

    /**
     * Idempotent table creation. DDL dialect from URL prefix
     * (mysql/mariadb → AUTO_INCREMENT, postgresql → SERIAL); unknown
     * prefix logs a warning and skips. Failures are logged, not thrown.
     */
    private void bootstrapSchema() {
        String ddl = ddlFor(url);
        if (ddl == null) {
            System.err.println("[DB] Unknown JDBC dialect for URL: " + url
                    + " — skipping schema bootstrap.");
            return;
        }
        try (Connection conn = DriverManager.getConnection(url, user, password);
             Statement st = conn.createStatement()) {
            st.execute(ddl);
            System.out.println("[DB] Schema bootstrap OK — table game_results ready.");
        } catch (SQLException ex) {
            System.err.println("[DB] Schema bootstrap failed: " + ex.getMessage()
                    + " — game results will not be persisted until this is fixed.");
        }
    }

    /**
     * Returns the dialect-specific {@code CREATE TABLE IF NOT EXISTS}
     * for the given URL, or {@code null} if the dialect isn't
     * recognised. Matched on the JDBC URL prefix only — there's no
     * connection round-trip involved.
     */
    private static String ddlFor(String jdbcUrl) {
        if (jdbcUrl == null) return null;
        String url = jdbcUrl.toLowerCase(Locale.ROOT);
        if (url.startsWith("jdbc:mysql:") || url.startsWith("jdbc:mariadb:")) {
            return "CREATE TABLE IF NOT EXISTS game_results ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY, "
                    + "nickname VARCHAR(100) NOT NULL, "
                    + "prestige INT NOT NULL, "
                    + "food INT NOT NULL, "
                    + "game_date DATE NOT NULL, "
                    + "player_count INT NOT NULL)";
        }
        if (url.startsWith("jdbc:postgresql:")) {
            return "CREATE TABLE IF NOT EXISTS game_results ("
                    + "id SERIAL PRIMARY KEY, "
                    + "nickname VARCHAR(100) NOT NULL, "
                    + "prestige INT NOT NULL, "
                    + "food INT NOT NULL, "
                    + "game_date DATE NOT NULL, "
                    + "player_count INT NOT NULL)";
        }
        return null;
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
