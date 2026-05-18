package it.polimi.ingsw.server.db;

import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for {@link SqlResultRepository} against an embedded H2
 * database running in MySQL compatibility mode.
 *
 * <p>H2 is used instead of a real MySQL server: it speaks the same
 * DDL/DML and the same window-function syntax, so the {@code save()}
 * and {@code getRanking()} code paths exercise exactly what they
 * would in production.
 *
 * <p>The repository's {@code bootstrapSchema()} only recognises
 * {@code jdbc:mysql:} / {@code jdbc:postgresql:} URL prefixes; with
 * an {@code jdbc:h2:} URL it logs a warning and skips. Tests
 * therefore create the {@code game_results} table manually in
 * {@link #setUp()} using the same DDL the repository would issue.
 */
@SuppressWarnings({"SqlDialectInspection", "SqlNoDataSourceInspection"})
class SqlResultRepositoryTest {

    private static final String MYSQL_DDL =
            "CREATE TABLE IF NOT EXISTS game_results ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY, "
                    + "room_id VARCHAR(64), "
                    + "end_time VARCHAR(32), "
                    + "nickname VARCHAR(100) NOT NULL, "
                    + "prestige INT NOT NULL, "
                    + "food INT NOT NULL, "
                    + "game_date DATE NOT NULL, "
                    + "player_count INT NOT NULL)";

    private String jdbcUrl;
    private SqlResultRepository repo;

    @BeforeEach
    void setUp() throws SQLException {
        // Unique in-memory DB per test, kept open with DB_CLOSE_DELAY=-1.
        // MODE=MySQL gives us AUTO_INCREMENT and MySQL-compatible types.
        jdbcUrl = "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1;MODE=MySQL";
        try (Connection c = DriverManager.getConnection(jdbcUrl, "sa", "");
             Statement st = c.createStatement()) {
            st.execute(MYSQL_DDL);
        }
        repo = new SqlResultRepository(jdbcUrl, "sa", "");
    }

    @AfterEach
    void tearDown() throws SQLException {
        try (Connection c = DriverManager.getConnection(jdbcUrl, "sa", "");
             Statement st = c.createStatement()) {
            st.execute("DROP ALL OBJECTS");
        }
    }

    // ── Single save / load ───────────────────────────────────────────────

    @Test
    void savePersistsAndReturnsViaRanking() {
        repo.save(new GameResult("alice", 42, 7, LocalDate.of(2024, 5, 1), 3));

        List<LeaderboardEntryView> ranking = repo.getRanking(3);
        assertEquals(1, ranking.size());
        LeaderboardEntryView e = ranking.get(0);
        assertEquals(1, e.rank());
        assertEquals("alice", e.nickname());
        assertEquals(42, e.prestige());
        assertEquals(7, e.food());
        assertEquals("2024-05-01", e.gameDate());
    }

    @Test
    void emptyDatabaseReturnsEmptyRanking() {
        assertTrue(repo.getRanking(4).isEmpty());
    }

    // ── Ranking ordering ─────────────────────────────────────────────────

    @Test
    void rankingOrdersByPrestigeDescThenFoodDesc() {
        LocalDate d = LocalDate.now();
        repo.save(new GameResult("low", 10, 99, d, 4));
        repo.save(new GameResult("middle", 30, 5, d, 4));
        repo.save(new GameResult("top", 50, 0, d, 4));

        List<LeaderboardEntryView> ranking = repo.getRanking(4);
        assertEquals(3, ranking.size());
        assertEquals("top", ranking.get(0).nickname());
        assertEquals("middle", ranking.get(1).nickname());
        assertEquals("low", ranking.get(2).nickname());
        assertEquals(1, ranking.get(0).rank());
        assertEquals(2, ranking.get(1).rank());
        assertEquals(3, ranking.get(2).rank());
    }

    @Test
    void rankingTiebreaksOnFoodDesc() {
        LocalDate d = LocalDate.now();
        repo.save(new GameResult("a", 30, 1, d, 3));
        repo.save(new GameResult("b", 30, 9, d, 3));
        repo.save(new GameResult("c", 30, 5, d, 3));

        List<LeaderboardEntryView> ranking = repo.getRanking(3);
        assertEquals(List.of("b", "c", "a"),
                ranking.stream().map(LeaderboardEntryView::nickname).toList());
    }

    @Test
    void rankingAssignsEqualRankOnFullTie() {
        // Equal prestige AND food → SQL RANK() gives them the same rank
        LocalDate d = LocalDate.now();
        repo.save(new GameResult("a", 20, 5, d, 2));
        repo.save(new GameResult("b", 20, 5, d, 2));
        repo.save(new GameResult("c", 10, 0, d, 2));

        List<LeaderboardEntryView> ranking = repo.getRanking(2);
        assertEquals(3, ranking.size());
        assertEquals(1, ranking.get(0).rank());
        assertEquals(1, ranking.get(1).rank());
        assertEquals(3, ranking.get(2).rank());
    }

    // ── Filtering by playerCount ─────────────────────────────────────────

    @Test
    void rankingFiltersOutOtherPlayerCounts() {
        LocalDate d = LocalDate.now();
        repo.save(new GameResult("alice", 80, 0, d, 4));
        repo.save(new GameResult("bob", 90, 0, d, 4));
        repo.save(new GameResult("charlie", 99, 0, d, 5));  // different count
        repo.save(new GameResult("dave", 50, 0, d, 3));  // different count

        List<LeaderboardEntryView> ranking4 = repo.getRanking(4);
        assertEquals(2, ranking4.size());
        assertEquals("bob", ranking4.get(0).nickname());
        assertEquals("alice", ranking4.get(1).nickname());

        List<LeaderboardEntryView> ranking5 = repo.getRanking(5);
        assertEquals(1, ranking5.size());
        assertEquals("charlie", ranking5.get(0).nickname());
    }

    // ── Date persistence ─────────────────────────────────────────────────

    @Test
    void gameDateRoundtripsIntactAcrossSaveAndQuery() {
        LocalDate target = LocalDate.of(2025, 12, 31);
        repo.save(new GameResult("nickname", 1, 1, target, 2));
        LeaderboardEntryView e = repo.getRanking(2).get(0);
        assertEquals("2025-12-31", e.gameDate());
    }

    // ── Bulk save ────────────────────────────────────────────────────────

    @Test
    void manyPlayersFromSameMatchAllPersisted() {
        LocalDate d = LocalDate.now();
        for (int i = 0; i < 50; i++) {
            repo.save(new GameResult("player_" + i, i, i * 2, d, 5));
        }
        assertEquals(50, repo.getRanking(5).size());
    }

    // ── Concurrent writes ────────────────────────────────────────────────

    @Test
    void concurrentSavesAreAllPersisted() throws InterruptedException {
        int threads = 20;
        int perThread = 5;
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        LocalDate d = LocalDate.now();

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            for (int t = 0; t < threads; t++) {
                final int tid = t;
                pool.submit(() -> {
                    try {
                        start.await();
                        for (int i = 0; i < perThread; i++) {
                            repo.save(new GameResult("t" + tid + "_" + i, tid * 10 + i, 0, d, 4));
                        }
                    } catch (InterruptedException ignored) {
                        Thread.currentThread().interrupt();
                    } finally {
                        done.countDown();
                    }
                });
            }
            start.countDown();
            assertTrue(done.await(10, TimeUnit.SECONDS), "concurrent saves timed out");
        }

        assertEquals(threads * perThread, repo.getRanking(4).size());
    }

    // ── Bootstrap dialect routing ────────────────────────────────────────

    @Test
    void constructorWithUnknownDialectDoesNotThrow() {
        // jdbc:h2: prefix is not recognised; bootstrap skips with a
        // warning to stderr but does not propagate.
        assertDoesNotThrow(() ->
                new SqlResultRepository("jdbc:h2:mem:unknown_dialect", "sa", ""));
    }

    @Test
    void ctorWithUnreachableMysqlNoThrow() {
        // The repo never propagates SQLException from bootstrap — it
        // logs and lets subsequent save/get surface the error.
        assertDoesNotThrow(() ->
                new SqlResultRepository(
                        "jdbc:mysql://localhost:1/no_such_db",
                        "root", "wrong"));
    }

    @Test
    void saveOnUnreachableDbDoesNotThrow() {
        SqlResultRepository broken = new SqlResultRepository(
                "jdbc:mysql://localhost:1/no_such_db", "root", "wrong");
        assertDoesNotThrow(() ->
                broken.save(new GameResult("x", 0, 0, LocalDate.now(), 2)));
    }

    @Test
    void rankingOnUnreachableDbReturnsEmptyList() {
        SqlResultRepository broken = new SqlResultRepository(
                "jdbc:mysql://localhost:1/no_such_db", "root", "wrong");
        assertTrue(broken.getRanking(4).isEmpty());
    }
}
