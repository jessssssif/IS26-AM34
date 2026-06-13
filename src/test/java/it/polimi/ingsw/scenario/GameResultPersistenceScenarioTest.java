package it.polimi.ingsw.scenario;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.db.SqlResultRepository;
import it.polimi.ingsw.server.match.GameEventAccumulator;
import it.polimi.ingsw.server.match.ServerMatchEventBroadcaster;
import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.protocol.ConnectionId;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.protocol.TransportType;
import it.polimi.ingsw.testutil.RecordingClientEventSink;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end scenario proving that a full game driven to {@code GAME_ENDED}
 * actually persists every player's final result through a REAL
 * {@link SqlResultRepository} (not {@link it.polimi.ingsw.server.db.NoOpResultRepository}),
 * and that {@link SqlResultRepository#getRanking(int)} afterwards reflects
 * exactly the scores carried by the {@code GAME_ENDED} event.
 *
 * <p>This is the persistence counterpart to
 * {@link it.polimi.ingsw.scenario.GameRulesScenarioTest}'s {@code runFullGame}
 * helper and {@link it.polimi.ingsw.server.db.SqlResultRepositoryTest}'s H2
 * harness: the H2-against-MySQL-aliases setup is copied verbatim from
 * {@code SqlResultRepositoryTest} (see its class Javadoc for why the H2
 * ALIASes exist), while the game-driving loop is adapted from
 * {@code GameRulesScenarioTest.runFullGame} to read prompts from a
 * {@link RecordingClientEventSink} instead of a {@code RecordingEventHandler}
 * — because here the controller is wired to a REAL
 * {@link ServerMatchEventBroadcaster} via {@link GameEventAccumulator}, so
 * every {@code PLACE_YOUR_TOTEM} / {@code YOUR_TURN} / {@code EXTRA_TURN_ACTION}
 * prompt is broadcast (via {@code sendToRoom}) to all registered sinks rather
 * than queued as {@code Map}s with a {@code "recipient"} key.
 *
 * <p><b>Wiring</b>: the game is built manually (NOT through
 * {@link it.polimi.ingsw.server.lobby.LobbyServiceImpl}, which does not
 * expose the {@code players}/{@code dashboard}/{@code controller}
 * references this test needs to drive the game directly), mirroring exactly
 * what {@code LobbyServiceImpl.launchGame} does internally: a
 * {@link PreparationController} builds the {@link Dashboard} and
 * {@link Player} list, a {@link ServerMatchEventBroadcaster} +
 * {@link GameEventAccumulator} pair adapts {@link GameStateController}'s
 * {@code EventHandler} events onto the network layer, and one
 * {@link RecordingClientEventSink} per player is registered and bound to the
 * room so {@code sendToRoom} has somewhere to deliver.
 *
 * <p><b>Per-test isolation</b>: {@link #setUp()} creates a fresh
 * {@code jdbc:h2:mem:<random-uuid>} database for every test. Because each
 * test gets its own uniquely-named in-memory database, tests are isolated
 * from each other without relying on cleanup ordering — Checkpoint 3 runs
 * {@code mvn test} twice to confirm there is no cross-test leakage (e.g. a
 * stale {@code game_results} row from a previous run polluting
 * {@code getRanking}).
 */
@SuppressWarnings("SqlDialectInspection")
class GameResultPersistenceScenarioTest {

    private static final String TABLE_DDL =
            "CREATE TABLE IF NOT EXISTS game_results ("
                    + "id INT AUTO_INCREMENT PRIMARY KEY, "
                    + "room_id VARCHAR(64), "
                    + "end_time VARCHAR(32), "
                    + "nickname VARCHAR(100) NOT NULL, "
                    + "prestige INT NOT NULL, "
                    + "food INT NOT NULL, "
                    + "game_date DATE NOT NULL, "
                    + "player_count INT NOT NULL)";

    private static final String ALIAS_SAVE =
            "CREATE ALIAS sp_save_result FOR \"it.polimi.ingsw.server.db.TestProcedures.spSaveResult\"";

    private static final String ALIAS_RANKING =
            "CREATE ALIAS sp_get_ranking FOR \"it.polimi.ingsw.server.db.TestProcedures.spGetRanking\"";

    private String jdbcUrl;
    private SqlResultRepository repo;

    @BeforeEach
    void setUp() throws SQLException {
        // A fresh random database name per test makes per-test isolation
        // safe without any cleanup ordering: nothing written by one test
        // can ever be visible to another, since each gets its own H2
        // in-memory instance under a unique name.
        jdbcUrl = "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1;MODE=MySQL";
        try (Connection c = DriverManager.getConnection(jdbcUrl, "sa", "");
             Statement st = c.createStatement()) {
            st.execute(TABLE_DDL);
            st.execute(ALIAS_SAVE);
            st.execute(ALIAS_RANKING);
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

    // ── Game wiring ──────────────────────────────────────────────────────

    /**
     * Container for the manually-wired game, mirroring what
     * {@code LobbyServiceImpl.launchGame} assembles internally but keeping
     * direct references to {@code players}, {@code dashboard} and
     * {@code controller} so the test can drive the round loop.
     */
    private static final class Game {
        final List<Player> players;
        final Dashboard dashboard;
        final GameStateController controller;
        final Map<String, RecordingClientEventSink> sinks;

        Game(List<Player> players, Dashboard dashboard, GameStateController controller,
             Map<String, RecordingClientEventSink> sinks) {
            this.players = players;
            this.dashboard = dashboard;
            this.controller = controller;
            this.sinks = sinks;
        }
    }

    /**
     * Builds a {@code playerCount}-player game wired to a REAL
     * {@link SqlResultRepository} (the {@code repo} created in
     * {@link #setUp()}), with one {@link RecordingClientEventSink} per
     * player bound to {@code roomId}.
     */
    private Game setUpGame(int playerCount) {
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dashboard = setup.dashboard;
        List<Player> players = setup.players;

        RoomId roomId = new RoomId("persistence-test-room");
        ServerConnectionRegistry registry = new ServerConnectionRegistry();
        ServerMatchEventBroadcaster virtualView = new ServerMatchEventBroadcaster(registry, roomId);
        GameEventAccumulator eventHandler = new GameEventAccumulator(virtualView, roomId);

        GameStateController controller = new GameStateController(players, dashboard, eventHandler, repo);
        controller.setRoomId(roomId);

        Map<String, RecordingClientEventSink> sinks = new LinkedHashMap<>();
        for (Player p : players) {
            RecordingClientEventSink sink = new RecordingClientEventSink();
            ConnectionId conn = new ConnectionId(p.getNickname() + "-conn");
            registry.register(conn, p.getNickname(), sink, TransportType.TCP);
            registry.bindRoom(conn, roomId);
            sinks.put(p.getNickname(), sink);
        }

        // Assign distinct colours so the placement/round flow can begin.
        Color[] colors = {Color.RED, Color.BLUE, Color.BLACK, Color.WHITE, Color.YELLOW};
        for (int i = 0; i < playerCount; i++) {
            controller.handleColorChoice(players.get(i).getNickname(), colors[i]);
        }

        return new Game(players, dashboard, controller, sinks);
    }

    /**
     * Drives {@code game} to {@code GAME_ENDED}, observing prompts through
     * {@code observerSink} (one fixed sink — every prompt is broadcast via
     * {@code sendToRoom} to ALL sinks, so any single sink sees the full
     * sequence). Adapted from
     * {@link it.polimi.ingsw.scenario.GameRulesScenarioTest#runFullGame}:
     * the only difference is that prompts here are {@link NetworkEvent}s
     * with a {@code recipientNickname()} rather than {@code Map}s with a
     * {@code "recipient"} key.
     */
    private void runFullGame(Game game) {
        List<Player> players = game.players;
        Dashboard dashboard = game.dashboard;
        GameStateController controller = game.controller;
        RecordingClientEventSink observerSink = game.sinks.values().iterator().next();
        int playerCount = players.size();

        for (int round = 0; round < 15; round++) {
            if (observerSink.has("GAME_ENDED")) break;

            // Phase 1: totem placement in turn-order
            for (int i = 0; i < playerCount; i++) {
                NetworkEvent prompt = observerSink.consume("PLACE_YOUR_TOTEM");
                if (prompt == null) break;
                String nick = prompt.recipientNickname();
                dashboard.getOfferTrace().getOfferCards().stream()
                        .filter(dashboard::isOfferCardFree)
                        .findFirst()
                        .ifPresent(tile -> controller.handleTotemPlacement(nick, tile));
            }

            // Phase 2: actions in offer-track order
            for (int i = 0; i < playerCount; i++) {
                NetworkEvent turn = observerSink.consume("YOUR_TURN");
                if (turn == null) break;
                String nick = turn.recipientNickname();
                Player p = players.stream().filter(pl -> pl.getNickname().equals(nick)).findFirst().orElseThrow();
                OfferCard tile = dashboard.getOfferCardForPlayer(p);
                if (tile == null) continue;

                for (int j = 0; j < tile.getPicksFromUpper(); j++) {
                    dashboard.getUpperRowTotal().stream()
                            .filter(c -> c.isPickable(p)).findFirst()
                            .ifPresent(c -> controller.handleCardPick(nick, c, true));
                }
                for (int j = 0; j < tile.getPicksFromLower(); j++) {
                    dashboard.getLowerRowTotal().stream()
                            .filter(c -> c.isPickable(p)).findFirst()
                            .ifPresent(c -> controller.handleCardPick(nick, c, false));
                }
                // Only call handleTurnEnd if the server has NOT already auto-ended the
                // turn (auto-end fires inside handleCardPick when no mandatory picks remain).
                // Checking the offer card is the simplest proxy: once the totem is returned
                // the offer card slot is cleared (returns null).
                if (dashboard.getOfferCardForPlayer(p) != null) {
                    controller.handleTurnEnd(nick);
                }
            }

            // Extra turns
            for (int attempt = 0; attempt < playerCount; attempt++) {
                NetworkEvent extra = observerSink.consume("EXTRA_TURN_ACTION");
                if (extra == null) break;
                String nick = extra.recipientNickname();
                Player p = players.stream().filter(pl -> pl.getNickname().equals(nick)).findFirst().orElseThrow();
                dashboard.getUpperRowTotal().stream()
                        .filter(c -> c.isPickable(p)).findFirst()
                        .ifPresentOrElse(
                                c -> controller.handleExtraCardPick(nick, c),
                                () -> controller.handleExtraTurnSkip(nick));
            }

            // Server is now paused on NEXT_ROUND_ACK_PENDING; simulate
            // every connected client's ack so the round can advance.
            for (Player p : players) {
                controller.handleNextRoundAck(p.getNickname());
            }
        }
    }

    // ── Tests ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Fresh H2 database starts with an empty ranking before any game completes")
    void freshH2DatabaseStartsWithEmptyRankingBeforeAnyGameCompletes() {
        assertTrue(repo.getRanking(2).isEmpty(),
                "A brand-new per-test database must have no rows before any game has been persisted");
        assertTrue(repo.getRanking(3).isEmpty(),
                "Ranking must be empty for any player count on a fresh database");
    }

    @Test
    @DisplayName("A full 2-player game persists GAME_ENDED scores, and getRanking matches them afterwards")
    void gameEndedResultsArePersistedAndMatchRankingAfterFullGame() {
        Game game = setUpGame(2);
        runFullGame(game);

        RecordingClientEventSink observerSink = game.sinks.values().iterator().next();
        assertTrue(observerSink.has("GAME_ENDED"), "GAME_ENDED must fire to conclude the game");

        NetworkEvent ended = observerSink.allOf("GAME_ENDED").get(0);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> scores = (List<Map<String, Object>>) ended.payload().get("scores");
        assertNotNull(scores, "GAME_ENDED payload must carry a scores list");
        assertEquals(2, scores.size(), "A 2-player game must report exactly 2 scores");

        List<LeaderboardEntryView> ranking = repo.getRanking(2);
        assertEquals(scores.size(), ranking.size(),
                "getRanking(2) must return exactly one entry per player who finished the game");

        String today = LocalDate.now().toString();
        for (Map<String, Object> score : scores) {
            String nickname = (String) score.get("nickname");
            int prestige = (Integer) score.get("prestige");
            int food = (Integer) score.get("food");

            LeaderboardEntryView match = ranking.stream()
                    .filter(e -> e.nickname().equals(nickname))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError(
                            "No ranking entry for " + nickname + "; ranking=" + ranking));

            assertEquals(prestige, match.prestige(),
                    () -> nickname + ": persisted prestige must match GAME_ENDED score");
            assertEquals(food, match.food(),
                    () -> nickname + ": persisted food must match GAME_ENDED score");
            assertEquals(today, match.gameDate(),
                    () -> nickname + ": persisted gameDate must be today");
        }

        // The highest-prestige score (tiebreak: highest food on a prestige tie,
        // per EndGameController.handle()/SqlResultRepository's
        // "prestige desc, food desc" ordering) must occupy rank 1.
        Map<String, Object> topScore = scores.stream()
                .max((a, b) -> {
                    int byPrestige = Integer.compare((Integer) a.get("prestige"), (Integer) b.get("prestige"));
                    if (byPrestige != 0) return byPrestige;
                    return Integer.compare((Integer) a.get("food"), (Integer) b.get("food"));
                })
                .orElseThrow();

        LeaderboardEntryView rankOne = ranking.stream()
                .filter(e -> e.rank() == 1)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Ranking must contain a rank == 1 entry"));

        assertEquals(topScore.get("nickname"), rankOne.nickname(),
                "The player with the highest prestige (tiebreak: food) must hold rank 1");
    }
}
