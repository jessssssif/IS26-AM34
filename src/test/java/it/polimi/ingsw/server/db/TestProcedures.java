package it.polimi.ingsw.server.db;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Java backings for the H2 ALIASes that stand in for the MySQL
 * stored procedures during tests. The production schema (see
 * {@code src/main/resources/db/schema.sql}) declares
 * {@code sp_save_result} and {@code sp_get_ranking} as MySQL
 * procedures; H2's PL syntax is incompatible, so tests register
 * aliases that point here and exercise the same Java code path
 * ({@link java.sql.CallableStatement}) the production repository
 * uses against MySQL.
 *
 * <p>H2 passes the active {@link Connection} as the first argument
 * automatically when the alias method declares one.
 */
@SuppressWarnings({"unused", "SqlDialectInspection"})
public final class TestProcedures {

    private TestProcedures() {}

    public static void spSaveResult(Connection conn,
                                    String roomId, String endTime, String nickname,
                                    int prestige, int food, Date gameDate, int playerCount) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO game_results "
                        + "(room_id, end_time, nickname, prestige, food, game_date, player_count) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, roomId);
            ps.setString(2, endTime);
            ps.setString(3, nickname);
            ps.setInt(4, prestige);
            ps.setInt(5, food);
            ps.setDate(6, gameDate);
            ps.setInt(7, playerCount);
            ps.executeUpdate();
        }
    }

    public static ResultSet spGetRanking(Connection conn, int playerCount) throws SQLException {
        PreparedStatement ps = conn.prepareStatement(
                "SELECT nickname, prestige, food, game_date, "
                        + "RANK() OVER (ORDER BY prestige DESC, food DESC) AS rank_pos "
                        + "FROM game_results "
                        + "WHERE player_count = ? "
                        + "ORDER BY prestige DESC, food DESC");
        ps.setInt(1, playerCount);
        return ps.executeQuery();
    }
}

