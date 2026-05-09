package it.polimi.ingsw.server.db;

import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * JDBC-backed {@link GameResultRepository}.
 * Works with any JDBC-4-compatible database (MySQL, PostgreSQL, …).
 *
 * <p><h3>Schema bootstrap</h3>
 * The constructor runs an idempotent {@code CREATE TABLE IF NOT EXISTS}
 * at startup, picking the right DDL dialect from the JDBC URL prefix
 * ({@code jdbc:mysql:} / {@code jdbc:mariadb:} / {@code jdbc:postgresql:}).
 * The operator therefore only needs to provide:
 * <ul>
 *   <li>a running database server,</li>
 *   <li>a database (catalog/schema) named consistently with the URL —
 *       {@code CREATE DATABASE} is not portable across vendors and is
 *       not attempted here,</li>
 *   <li>a user with {@code CREATE TABLE} privilege on that database.</li>
 * </ul>
 * On any other URL prefix the bootstrap is skipped and a warning is
 * logged: the operator is expected to have created the schema by hand
 * (the SQL below is the reference). Bootstrap failures (unreachable
 * DB, missing privilege, …) are logged but do not crash the server —
 * subsequent {@code save()} / {@code getRanking()} calls will surface
 * the same error in the standard channel.
 *
 * <p><h3>Reference schema</h3>
 * <pre>
 * -- MySQL / MariaDB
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
 * <p><h3>config.properties keys</h3>
 * <pre>
 * db.enabled=true
 * db.url=jdbc:mysql://localhost:3306/mesos
 * db.user=mesos
 * db.password=mesos
 * </pre>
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
     * Idempotent table creation, run once at construction time. The
     * DDL dialect is picked from the JDBC URL prefix:
     * {@code jdbc:mysql:} / {@code jdbc:mariadb:} use {@code AUTO_INCREMENT},
     * {@code jdbc:postgresql:} uses {@code SERIAL}. Any other prefix
     * is treated as "operator manages the schema" and logged as a
     * warning. Bootstrap failures (DB unreachable, missing privilege,
     * etc.) are logged but do not propagate — the server stays up and
     * the next {@code save()} / {@code getRanking()} surfaces the
     * underlying problem in the same channel.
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