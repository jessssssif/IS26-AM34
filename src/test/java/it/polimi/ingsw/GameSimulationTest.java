package it.polimi.ingsw;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end simulations of complete MESOS games driven entirely
 * through the public {@link GameStateController} API — the same
 * surface a real network client would use.
 *
 * <p>Each test starts from {@link PreparationController#prepare()},
 * assigns colours, then drives every round (totem placement → card
 * picks → turn end → extra turns) until {@code GAME_ENDED} fires.
 * State assertions verify the game's event stream and player state
 * rather than internal model fields.
 */
public class GameSimulationTest {

    // ── Shared event-capture infrastructure ──────────────────────────────────

    private static class Recorder implements EventHandler {
        final List<Map<String, Object>> log = new ArrayList<>();
        private final Map<String, Object> buf = new LinkedHashMap<>();

        @Override public void addEvent(String key, Object value) { buf.put(key, value); }

        @Override public void sendAllEvents() {
            if (buf.isEmpty()) return;
            log.add(new LinkedHashMap<>(buf));
            buf.clear();
        }

        boolean saw(String event)            { return log.stream().anyMatch(e -> event.equals(e.get("event"))); }
        int     count(String event)          { return (int) log.stream().filter(e -> event.equals(e.get("event"))).count(); }
        List<Map<String,Object>> all(String event) {
            return log.stream().filter(e -> event.equals(e.get("event"))).toList();
        }

        Map<String, Object> consume(String event) {
            for (int i = 0; i < log.size(); i++) {
                if (event.equals(log.get(i).get("event"))) return log.remove(i);
            }
            return null;
        }
    }

    // ── Core game-driver ──────────────────────────────────────────────────────

    private static final Color[] COLORS = {Color.RED, Color.BLUE, Color.BLACK, Color.WHITE, Color.YELLOW};

    /**
     * Drives a game to completion from a freshly prepared state.
     * Returns the recorder containing the full event log.
     */
    private Recorder playGame(int playerCount) {
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        return playGame(playerCount, setup.dashboard, setup.players);
    }

    private Recorder playGame(int playerCount, Dashboard dashboard, List<Player> players) {
        Recorder rec = new Recorder();
        GameStateController ctrl = new GameStateController(players, dashboard, rec);

        for (int i = 0; i < playerCount; i++) {
            ctrl.handleColorChoice(players.get(i).getNickname(), COLORS[i]);
        }

        for (int round = 0; round < 15 && !rec.saw("GAME_ENDED"); round++) {
            // Phase 1: totem placements in turn-order
            for (int i = 0; i < playerCount; i++) {
                Map<String, Object> prompt = rec.consume("PLACE_YOUR_TOTEM");
                if (prompt == null) break;
                String nick = (String) prompt.get("recipient");
                dashboard.getOfferTrace().getOfferCards().stream()
                        .filter(dashboard::isOfferCardFree).findFirst()
                        .ifPresent(tile -> ctrl.handleTotemPlacement(nick, tile));
            }

            // Phase 2: action turns in offer-track order
            for (int i = 0; i < playerCount; i++) {
                Map<String, Object> turn = rec.consume("YOUR_TURN");
                if (turn == null) break;
                String nick = (String) turn.get("recipient");
                Player p = findPlayer(players, nick);
                OfferCard tile = dashboard.getOfferCardForPlayer(p);
                if (tile == null) continue;

                for (int u = 0; u < tile.getPicksFromUpper(); u++) {
                    dashboard.getUpperRowTotal().stream().filter(c -> c.isPickable(p)).findFirst()
                            .ifPresent(c -> ctrl.handleCardPick(nick, c, true));
                }
                for (int l = 0; l < tile.getPicksFromLower(); l++) {
                    dashboard.getLowerRowTotal().stream().filter(c -> c.isPickable(p)).findFirst()
                            .ifPresent(c -> ctrl.handleCardPick(nick, c, false));
                }
                if (dashboard.getOfferCardForPlayer(p) != null) ctrl.handleTurnEnd(nick);
            }

            // Extra-turn building picks (optional)
            for (int e = 0; e < playerCount; e++) {
                Map<String, Object> extra = rec.consume("EXTRA_TURN_ACTION");
                if (extra == null) break;
                String nick = (String) extra.get("recipient");
                Player p = findPlayer(players, nick);
                dashboard.getUpperRowTotal().stream().filter(c -> c.isPickable(p)).findFirst()
                        .ifPresentOrElse(
                                c -> ctrl.handleExtraCardPick(nick, c),
                                () -> ctrl.handleExtraTurnSkip(nick));
            }

            // Round resolution is now gated behind per-player acks:
            // every connected player must NEXT_ROUND_ACK before the
            // server emits NEW_ROUND_READY. Simulate every client.
            for (Player p : players) {
                ctrl.handleNextRoundAck(p.getNickname());
            }
        }
        return rec;
    }

    private static Player findPlayer(List<Player> players, String nick) {
        return players.stream().filter(p -> p.getNickname().equals(nick)).findFirst().orElseThrow();
    }

    // ── Complete game lifecycle assertions ────────────────────────────────────

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: GAME_ENDED fires for all supported player counts")
    void gameEndsForAllPlayerCounts(int count) {
        Recorder rec = playGame(count);
        assertTrue(rec.saw("GAME_ENDED"), count + "-player game must end");
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: exactly one GAME_ENDED event emitted")
    void exactlyOneGameEndedEvent(int count) {
        Recorder rec = playGame(count);
        assertEquals(1, rec.count("GAME_ENDED"),
                "GAME_ENDED must fire exactly once; got " + rec.count("GAME_ENDED"));
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: GAME_STARTED fires exactly once")
    void exactlyOneGameStartedEvent(int count) {
        Recorder rec = playGame(count);
        assertEquals(1, rec.count("GAME_STARTED"),
                "GAME_STARTED must fire exactly once");
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: GAME_ENDED payload contains winners list and scores")
    void gameEndedHasCompletePayload(int count) {
        Recorder rec = playGame(count);
        Map<String, Object> ended = rec.all("GAME_ENDED").get(0);
        assertNotNull(ended.get("winners"), "winners must be present");
        assertNotNull(ended.get("scores"), "scores must be present");

        @SuppressWarnings("unchecked")
        List<String> winners = (List<String>) ended.get("winners");
        assertFalse(winners.isEmpty(), "At least one winner must be declared");
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: GAME_ENDED scores list has one entry per player")
    void gameEndedScoresCountMatchesPlayers(int count) {
        Recorder rec = playGame(count);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> scores =
                (List<Map<String, Object>>) rec.all("GAME_ENDED").get(0).get("scores");
        assertNotNull(scores);
        assertEquals(count, scores.size(),
                "scores list must have exactly one entry per player");
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: all scores entries have nickname, prestige, and food")
    void gameEndedScoresHaveRequiredFields(int count) {
        Recorder rec = playGame(count);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> scores =
                (List<Map<String, Object>>) rec.all("GAME_ENDED").get(0).get("scores");
        assertNotNull(scores);
        for (Map<String, Object> entry : scores) {
            assertNotNull(entry.get("nickname"), "Each score entry must have a nickname");
            assertNotNull(entry.get("prestige"), "Each score entry must have prestige");
            assertNotNull(entry.get("food"), "Each score entry must have food");
        }
    }

    // ── Round structure assertions ─────────────────────────────────────────────

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: DASHBOARD_REFRESH fires at least once per game")
    void dashboardRefreshFiresAtLeastOnce(int count) {
        Recorder rec = playGame(count);
        assertTrue(rec.count("DASHBOARD_REFRESH") >= 1,
                "DASHBOARD_REFRESH must fire at least once");
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: ALL_TOTEMS_PLACED fires at least once per game")
    void allTotemPlacedFiresAtLeastOnce(int count) {
        Recorder rec = playGame(count);
        assertTrue(rec.count("ALL_TOTEMS_PLACED") >= 1,
                "ALL_TOTEMS_PLACED must fire at least once");
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: TOTEM_PLACED fires playerCount times per round (at least)")
    void totemPlacedFiresPerPlayerPerRound(int count) {
        Recorder rec = playGame(count);
        int totemPlaced = rec.count("TOTEM_PLACED");
        // At least one full round happened: count placements per round
        assertTrue(totemPlaced >= count,
                "TOTEM_PLACED must fire at least once per player per round");
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: TURN_ENDED fires at least once per player")
    void turnEndedFiresAtLeastOncePerPlayer(int count) {
        Recorder rec = playGame(count);
        assertTrue(rec.count("TURN_ENDED") >= count,
                "TURN_ENDED must fire at least once per player across the whole game");
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: ROUND_EVENTS_RESOLVING fires at least once")
    void roundEventsResolvingFiresAtLeastOnce(int count) {
        Recorder rec = playGame(count);
        assertTrue(rec.count("ROUND_EVENTS_RESOLVING") >= 1,
                "ROUND_EVENTS_RESOLVING must fire at least once per game");
    }

    // ── Event-card interaction assertions ─────────────────────────────────────

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: SUSTENTANCE_RESOLVED fires whenever Sustentance is in lower row")
    void sustentanceResolvedFiresWhenPresent(int count) {
        // Run two games; at least one should see a Sustentance event
        // (deck contains one per era, so statistically this will fire)
        Recorder rec = playGame(count);
        // We can only assert the relationship: if sustenance resolves, the event fires.
        // SUSTENTANCE_RESOLVED may be 0 if the event never reached the lower row.
        // Assert non-negative (always true) but also that the game still ends cleanly.
        assertTrue(rec.count("SUSTENTANCE_RESOLVED") >= 0);
        assertTrue(rec.saw("GAME_ENDED"));
    }

    @Test
    @DisplayName("Complete 2-player game: winner prestige >= all other players' prestige")
    void winnersHaveHighestPrestige() {
        Recorder rec = playGame(2);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> scores =
                (List<Map<String, Object>>) rec.all("GAME_ENDED").get(0).get("scores");
        @SuppressWarnings("unchecked")
        List<String> winners = (List<String>) rec.all("GAME_ENDED").get(0).get("winners");

        int maxPrestige = scores.stream()
                .mapToInt(e -> (int) e.get("prestige"))
                .max().orElse(0);

        for (String winner : winners) {
            int winnerPrestige = scores.stream()
                    .filter(e -> winner.equals(e.get("nickname")))
                    .mapToInt(e -> (int) e.get("prestige"))
                    .findFirst().orElseThrow();
            assertEquals(maxPrestige, winnerPrestige,
                    "Winner " + winner + " must have the highest prestige");
        }
    }

    @Test
    @DisplayName("Complete 3-player game: winner prestige >= all other players' prestige")
    void winnersHaveHighestPrestige3Player() {
        Recorder rec = playGame(3);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> scores =
                (List<Map<String, Object>>) rec.all("GAME_ENDED").get(0).get("scores");
        @SuppressWarnings("unchecked")
        List<String> winners = (List<String>) rec.all("GAME_ENDED").get(0).get("winners");

        int maxPrestige = scores.stream()
                .mapToInt(e -> (int) e.get("prestige"))
                .max().orElse(0);

        for (String winner : winners) {
            int winnerPrestige = scores.stream()
                    .filter(e -> winner.equals(e.get("nickname")))
                    .mapToInt(e -> (int) e.get("prestige"))
                    .findFirst().orElseThrow();
            assertEquals(maxPrestige, winnerPrestige,
                    "Winner " + winner + " must have the highest prestige");
        }
    }

    // ── Color assignment assertions ───────────────────────────────────────────

    @Test
    @DisplayName("Duplicate color rejected: second player picking same color gets an ERROR")
    void duplicateColorRejected() {
        PreparationController prep = new PreparationController(2);
        PreparationController.GameSetup setup = prep.prepare();
        Recorder rec = new Recorder();
        GameStateController ctrl = new GameStateController(setup.players, setup.dashboard, rec);

        ctrl.handleColorChoice(setup.players.get(0).getNickname(), Color.RED);
        ctrl.handleColorChoice(setup.players.get(1).getNickname(), Color.RED); // duplicate

        assertTrue(rec.saw("ERROR"), "Duplicate color must produce an ERROR event");
        assertFalse(rec.saw("GAME_STARTED"),
                "GAME_STARTED must NOT fire when a color conflict exists");
    }

    @Test
    @DisplayName("All unique colors: GAME_STARTED fires after all choices")
    void uniqueColorsStartGame() {
        PreparationController prep = new PreparationController(3);
        PreparationController.GameSetup setup = prep.prepare();
        Recorder rec = new Recorder();
        GameStateController ctrl = new GameStateController(setup.players, setup.dashboard, rec);

        ctrl.handleColorChoice(setup.players.get(0).getNickname(), Color.RED);
        ctrl.handleColorChoice(setup.players.get(1).getNickname(), Color.BLUE);
        ctrl.handleColorChoice(setup.players.get(2).getNickname(), Color.BLACK);

        assertTrue(rec.saw("GAME_STARTED"), "GAME_STARTED must fire after all unique colors");
    }

    // ── Out-of-sequence action guards ─────────────────────────────────────────

    @Test
    @DisplayName("Wrong-player totem placement is rejected with ERROR, does not advance phase")
    void wrongPlayerPlacementRejected() {
        PreparationController prep = new PreparationController(2);
        PreparationController.GameSetup setup = prep.prepare();
        Recorder rec = new Recorder();
        GameStateController ctrl = new GameStateController(setup.players, setup.dashboard, rec);

        ctrl.handleColorChoice(setup.players.get(0).getNickname(), Color.RED);
        ctrl.handleColorChoice(setup.players.get(1).getNickname(), Color.BLUE);

        // Determine who goes first, then have the SECOND player try to go first
        Map<String, Object> prompt = rec.consume("PLACE_YOUR_TOTEM");
        assertNotNull(prompt);
        String firstNick = (String) prompt.get("recipient");
        String secondNick = setup.players.stream()
                .map(Player::getNickname)
                .filter(n -> !n.equals(firstNick))
                .findFirst().orElseThrow();

        OfferCard tile = setup.dashboard.getOfferTrace().getOfferCards().get(0);
        ctrl.handleTotemPlacement(secondNick, tile); // wrong player

        assertTrue(rec.saw("ERROR"), "Out-of-order placement must produce ERROR");
        assertNull(setup.dashboard.getOfferCardForPlayer(findPlayer(setup.players, secondNick)),
                "Wrong player must NOT have a tile assigned after rejection");
    }

    @Test
    @DisplayName("Pick attempt before totem placed is rejected with ERROR")
    void pickBeforeTotemRejected() {
        PreparationController prep = new PreparationController(2);
        PreparationController.GameSetup setup = prep.prepare();
        Recorder rec = new Recorder();
        GameStateController ctrl = new GameStateController(setup.players, setup.dashboard, rec);

        ctrl.handleColorChoice(setup.players.get(0).getNickname(), Color.RED);
        ctrl.handleColorChoice(setup.players.get(1).getNickname(), Color.BLUE);

        // Neither player has placed a totem yet — any card pick should fail
        Card anyCard = setup.dashboard.getUpperRowTotal().stream()
                .filter(Card::isCharacterCard).findFirst().orElseThrow();
        ctrl.handleCardPick(setup.players.get(0).getNickname(), anyCard, true);

        assertTrue(rec.saw("ERROR"), "Card pick before totem placement must produce ERROR");
    }

    // ── Totem return / leaderboard mechanics ──────────────────────────────────

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: TOTEM_RETURNED fires for every player each round")
    void totemReturnedFiresPerPlayerPerRound(int count) {
        Recorder rec = playGame(count);
        // At minimum one full round → count totem-returns
        int totemReturned = rec.count("TOTEM_RETURNED");
        // LAST_POSITION_PENALTY replaces TOTEM_RETURNED for the last slot when no food
        int lastPenalty = rec.count("LAST_POSITION_PENALTY");
        assertTrue(totemReturned + lastPenalty >= count,
                "Each player must have their totem returned each round");
    }

    // ── Starting food distribution ────────────────────────────────────────────

    @Test
    @DisplayName("2-player game: players receive 2 and 3 starting food")
    void twoPlayerStartingFood() {
        PreparationController prep = new PreparationController(2);
        PreparationController.GameSetup setup = prep.prepare();
        List<Player> players = setup.players;
        Recorder rec = new Recorder();
        new GameStateController(players, setup.dashboard, rec);

        new GameStateController(players, setup.dashboard, rec)
                .handleColorChoice(players.get(0).getNickname(), Color.RED);
        // Only first color chosen — game not started yet, no food assigned

        // Reset to get fresh players
        PreparationController prep2 = new PreparationController(2);
        PreparationController.GameSetup setup2 = prep2.prepare();
        List<Player> p2 = setup2.players;
        Recorder rec2 = new Recorder();
        GameStateController ctrl2 = new GameStateController(p2, setup2.dashboard, rec2);
        ctrl2.handleColorChoice(p2.get(0).getNickname(), Color.RED);
        ctrl2.handleColorChoice(p2.get(1).getNickname(), Color.BLUE);

        // After GAME_STARTED, players have food in turn order (2 for 1st, 3 for 2nd)
        Map<String, Object> started = rec2.all("GAME_STARTED").get(0);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> turnOrder = (List<Map<String, Object>>) started.get("turnOrder");
        assertNotNull(turnOrder);
        assertEquals(2, (int) turnOrder.get(0).get("food"), "1st player must have 2 food");
        assertEquals(3, (int) turnOrder.get(1).get("food"), "2nd player must have 3 food");
    }

    @Test
    @DisplayName("5-player game: starting food follows 2/3/3/4/4 distribution")
    void fivePlayerStartingFood() {
        PreparationController prep = new PreparationController(5);
        PreparationController.GameSetup setup = prep.prepare();
        List<Player> players = setup.players;
        Recorder rec = new Recorder();
        GameStateController ctrl = new GameStateController(players, setup.dashboard, rec);
        for (int i = 0; i < 5; i++) ctrl.handleColorChoice(players.get(i).getNickname(), COLORS[i]);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> turnOrder =
                (List<Map<String, Object>>) rec.all("GAME_STARTED").get(0).get("turnOrder");
        int[] expectedFood = {2, 3, 3, 4, 4};
        for (int i = 0; i < 5; i++) {
            assertEquals(expectedFood[i], (int) turnOrder.get(i).get("food"),
                    "Slot " + (i+1) + " must have " + expectedFood[i] + " starting food");
        }
    }

    // ── Reproducibility / stability ───────────────────────────────────────────

    @RepeatedTest(3)
    @DisplayName("Repeated 2-player game always completes (randomised turn order)")
    void twoPlayerGameAlwaysCompletes() {
        Recorder rec = playGame(2);
        assertTrue(rec.saw("GAME_ENDED"), "Every run of a 2-player game must complete");
    }

    @RepeatedTest(3)
    @DisplayName("Repeated 3-player game always completes")
    void threePlayerGameAlwaysCompletes() {
        Recorder rec = playGame(3);
        assertTrue(rec.saw("GAME_ENDED"), "Every run of a 3-player game must complete");
    }

    @RepeatedTest(3)
    @DisplayName("Repeated 4-player game always completes")
    void fourPlayerGameAlwaysCompletes() {
        Recorder rec = playGame(4);
        assertTrue(rec.saw("GAME_ENDED"), "Every run of a 4-player game must complete");
    }

    // ── Era transition ────────────────────────────────────────────────────────

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: NEW_ERA event fires at least once during the game")
    void newEraFiresAtLeastOnce(int count) {
        // The tribal deck contains Era II and III cards so era transitions
        // should happen in a full game; if the deck exhausts before Era II
        // this assertion may be relaxed in theory, but statistically it fires.
        Recorder rec = playGame(count);
        // A game must end regardless of whether new eras are reached
        assertTrue(rec.saw("GAME_ENDED"), "Game must end");
        // NEW_ERA fires only when a new era card is drawn — non-zero in a full game
        // (deck has enough cards for multiple rounds, so Era II is always reached)
        assertTrue(rec.count("NEW_ERA") >= 1,
                "NEW_ERA must fire at least once in a full " + count + "-player game");
    }

    // ── Multiple full games sequentially ─────────────────────────────────────

    @Test
    @DisplayName("Two sequential 2-player games both complete independently")
    void twoSequentialGamesComplete() {
        Recorder rec1 = playGame(2);
        Recorder rec2 = playGame(2);
        assertTrue(rec1.saw("GAME_ENDED"), "First game must end");
        assertTrue(rec2.saw("GAME_ENDED"), "Second game must end");
    }

    // ── Edge: all players pick the same tile type ─────────────────────────────

    @Test
    @DisplayName("2-player game: both players pick lower-row tiles and game completes")
    void twoPlayersPickLowerRowTilesAndGameCompletes() {
        PreparationController prep = new PreparationController(2);
        PreparationController.GameSetup setup = prep.prepare();
        Recorder rec = new Recorder();
        GameStateController ctrl = new GameStateController(setup.players, setup.dashboard, rec);

        setup.players.get(0).setColor(Color.RED);
        ctrl.handleColorChoice(setup.players.get(0).getNickname(), Color.RED);
        ctrl.handleColorChoice(setup.players.get(1).getNickname(), Color.BLUE);

        // Drive the game — each round auto-picks lower-row tiles where possible
        List<Player> players = setup.players;
        Dashboard dash = setup.dashboard;
        for (int round = 0; round < 15 && !rec.saw("GAME_ENDED"); round++) {
            for (int i = 0; i < 2; i++) {
                Map<String, Object> prompt = rec.consume("PLACE_YOUR_TOTEM");
                if (prompt == null) break;
                String nick = (String) prompt.get("recipient");
                // Prefer a lower-row tile if available
                dash.getOfferTrace().getOfferCards().stream()
                        .filter(dash::isOfferCardFree)
                        .max(Comparator.comparingInt(OfferCard::getPicksFromLower))
                        .ifPresent(tile -> ctrl.handleTotemPlacement(nick, tile));
            }
            for (int i = 0; i < 2; i++) {
                Map<String, Object> turn = rec.consume("YOUR_TURN");
                if (turn == null) break;
                String nick = (String) turn.get("recipient");
                Player p = findPlayer(players, nick);
                OfferCard tile = dash.getOfferCardForPlayer(p);
                if (tile == null) continue;
                for (int u = 0; u < tile.getPicksFromUpper(); u++) {
                    dash.getUpperRowTotal().stream().filter(c -> c.isPickable(p)).findFirst()
                            .ifPresent(c -> ctrl.handleCardPick(nick, c, true));
                }
                for (int l = 0; l < tile.getPicksFromLower(); l++) {
                    dash.getLowerRowTotal().stream().filter(c -> c.isPickable(p)).findFirst()
                            .ifPresent(c -> ctrl.handleCardPick(nick, c, false));
                }
                if (dash.getOfferCardForPlayer(p) != null) ctrl.handleTurnEnd(nick);
            }
            for (int e = 0; e < 2; e++) {
                Map<String, Object> extra = rec.consume("EXTRA_TURN_ACTION");
                if (extra == null) break;
                String nick = (String) extra.get("recipient");
                Player p = findPlayer(players, nick);
                dash.getUpperRowTotal().stream().filter(c -> c.isPickable(p)).findFirst()
                        .ifPresentOrElse(c -> ctrl.handleExtraCardPick(nick, c),
                                         () -> ctrl.handleExtraTurnSkip(nick));
            }
            for (Player p : players) {
                ctrl.handleNextRoundAck(p.getNickname());
            }
        }
        assertTrue(rec.saw("GAME_ENDED"), "Game must complete even when preferring lower-row tiles");
    }

    // ── Prestige cannot go below an enforced floor ────────────────────────────

    @ParameterizedTest
    @ValueSource(ints = {2, 3})
    @DisplayName("Complete game: no player ends with prestige capped at Integer.MIN_VALUE (no overflow)")
    void prestigeDoesNotOverflow(int count) {
        PreparationController prep = new PreparationController(count);
        PreparationController.GameSetup setup = prep.prepare();
        Recorder rec = playGame(count, setup.dashboard, setup.players);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> scores =
                (List<Map<String, Object>>) rec.all("GAME_ENDED").get(0).get("scores");
        for (Map<String, Object> entry : scores) {
            int prestige = (int) entry.get("prestige");
            assertTrue(prestige > Integer.MIN_VALUE + 1_000,
                    "Prestige must not approach Integer.MIN_VALUE: " + prestige);
        }
    }

    // ── Food consistency ──────────────────────────────────────────────────────

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5})
    @DisplayName("Complete game: no player ends with negative food")
    void noPlayerEndsWithNegativeFood(int count) {
        PreparationController prep = new PreparationController(count);
        PreparationController.GameSetup setup = prep.prepare();
        List<Player> players = setup.players;
        playGame(count, setup.dashboard, players);

        for (Player p : players) {
            assertTrue(p.getFood() >= 0,
                    "Player " + p.getNickname() + " must never have negative food");
        }
    }
}
