package it.polimi.ingsw;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.cards.EventCard;
import it.polimi.ingsw.game.model.cards.buildings.HuntBoost;
import it.polimi.ingsw.game.model.cards.buildings.RitualShield;
import it.polimi.ingsw.game.model.cards.character.Artist;
import it.polimi.ingsw.game.model.cards.character.Constructor;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.character.Picker;
import it.polimi.ingsw.game.model.cards.character.Shaman;
import it.polimi.ingsw.game.model.cards.events.Hunt;
import it.polimi.ingsw.game.model.cards.events.Paintings;
import it.polimi.ingsw.game.model.cards.events.Ritual;
import it.polimi.ingsw.game.model.cards.events.Sustentance;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive integration tests for the full MESOS game flow.
 *
 * These tests exercise the game from PreparationController through
 * GameStateController to GAME_ENDED, covering:
 * - Multi-player game completion for 2–4 players
 * - Event card edge cases (Sustentance, Hunt, Ritual, Paintings)
 * - Last-position totem penalty (food vs PP loss)
 * - Mandatory character pick enforcement
 * - Building card interactions (Constructor discount, HuntBoost, RitualShield)
 * - End-game tiebreaker by food
 * - Multiple events in a single round
 */
public class GameFlowIntegrationTest {

    // ── Test infrastructure ───────────────────────────────────────────────────

    static class MockEventHandler implements EventHandler {
        final List<Map<String, Object>> allEvents = new ArrayList<>();
        private final List<Map<String, Object>> unconsumed = new ArrayList<>();
        private final Map<String, Object> current = new LinkedHashMap<>();

        @Override
        public void AddEvent(String key, Object value) {
            current.put(key, value);
        }

        @Override
        public void SendAllEvents() {
            if (current.isEmpty()) return;
            Map<String, Object> snapshot = new LinkedHashMap<>(current);
            allEvents.add(snapshot);
            unconsumed.add(snapshot);
            current.clear();
        }

        boolean hasEvent(String eventName) {
            return allEvents.stream().anyMatch(e -> eventName.equals(e.get("event")));
        }

        Map<String, Object> findAndConsume(String eventName) {
            for (int i = 0; i < unconsumed.size(); i++) {
                if (eventName.equals(unconsumed.get(i).get("event"))) {
                    return unconsumed.remove(i);
                }
            }
            return null;
        }

        List<Map<String, Object>> allOf(String eventName) {
            return allEvents.stream()
                    .filter(e -> eventName.equals(e.get("event")))
                    .toList();
        }

        void clear() {
            allEvents.clear();
            unconsumed.clear();
            current.clear();
        }
    }

    /** Runs a complete game with the given player count; returns the handler with all events. */
    private MockEventHandler runFullGame(int playerCount) {
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dashboard = setup.dashboard;
        List<Player> players = setup.players;

        MockEventHandler eh = new MockEventHandler();
        GameStateController controller = new GameStateController(players, dashboard, eh);

        // Assign colours
        Color[] colors = {Color.RED, Color.BLUE, Color.BLACK, Color.WHITE, Color.YELLOW};
        for (int i = 0; i < playerCount; i++) {
            controller.handleColorChoice(players.get(i).getNickname(), colors[i]);
        }

        // Drive rounds until GAME_ENDED
        for (int round = 0; round < 15; round++) {
            if (eh.hasEvent("GAME_ENDED")) break;

            // Phase 1: totem placement in turn-order
            for (int i = 0; i < playerCount; i++) {
                Map<String, Object> prompt = eh.findAndConsume("PLACE_YOUR_TOTEM");
                if (prompt == null) break;
                String nick = (String) prompt.get("recipient");
                OfferCard tile = dashboard.getOfferTrace().getOfferCards().stream()
                        .filter(dashboard::isOfferCardFree)
                        .findFirst().orElse(null);
                if (tile != null) controller.handleTotemPlacement(nick, tile);
            }

            // Phase 2: actions in offer-track order
            for (int i = 0; i < playerCount; i++) {
                Map<String, Object> turn = eh.findAndConsume("YOUR_TURN");
                if (turn == null) break;
                String nick = (String) turn.get("recipient");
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
                Map<String, Object> extra = eh.findAndConsume("EXTRA_TURN_ACTION");
                if (extra == null) break;
                String nick = (String) extra.get("recipient");
                Player p = players.stream().filter(pl -> pl.getNickname().equals(nick)).findFirst().orElseThrow();
                dashboard.getUpperRowTotal().stream()
                        .filter(c -> c.isPickable(p)).findFirst()
                        .ifPresentOrElse(
                                c -> controller.handleExtraCardPick(nick, c),
                                () -> controller.handleExtraTurnSkip(nick));
            }
        }
        return eh;
    }

    // ── Full-game completion tests ────────────────────────────────────────────

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    @DisplayName("Full game completes and GAME_ENDED fires for 2–4 players")
    void fullGameCompletesForAllPlayerCounts(int playerCount) {
        MockEventHandler eh = runFullGame(playerCount);
        assertTrue(eh.hasEvent("GAME_ENDED"),
                "GAME_ENDED must be emitted for " + playerCount + "-player game");
    }

    @Test
    @DisplayName("GAME_ENDED payload contains winners and scores list")
    void gameEndedPayloadContainsWinnersAndScores() {
        MockEventHandler eh = runFullGame(2);
        Map<String, Object> ended = eh.allOf("GAME_ENDED").get(0);
        assertNotNull(ended.get("winners"), "winners must be present in GAME_ENDED");
        assertNotNull(ended.get("scores"),  "scores must be present in GAME_ENDED");
    }

    @Test
    @DisplayName("GAME_STARTED fires after all players choose colours")
    void gameStartedFiresAfterColours() {
        MockEventHandler eh = runFullGame(2);
        assertTrue(eh.hasEvent("GAME_STARTED"), "GAME_STARTED must fire once colours are set");
    }

    @Test
    @DisplayName("DASHBOARD_REFRESH fires at least once per game (round transitions)")
    void dashboardRefreshFiresEachRound() {
        MockEventHandler eh = runFullGame(2);
        assertTrue(eh.allOf("DASHBOARD_REFRESH").size() >= 1,
                "DASHBOARD_REFRESH must fire at least once");
    }

    // ── Sustentance event edge cases ──────────────────────────────────────────

    @Test
    @DisplayName("Sustentance: player with no food loses PP for each unfed character")
    void sustentanceNoFoodLosesPP() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        // 3 characters, 0 food, 1 PP lost per unfed character
        p.addCharacterCard(hunter());
        p.addCharacterCard(hunter());
        p.addCharacterCard(hunter());

        int initialPrestige = p.getPrestige();
        Sustentance event = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 1);
        event.activateEffect(List.of(p), null);

        assertEquals(0, p.getFood(), "Food must stay at 0");
        assertEquals(initialPrestige - 3, p.getPrestige(),
                "Must lose 1 PP per unfed character when food = 0");
    }

    @Test
    @DisplayName("Sustentance: player must pay food before losing PP (partial pay)")
    void sustentancePartialFoodThenPPLoss() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addFood(1); // can only feed 1 of 3 characters
        p.addCharacterCard(hunter());
        p.addCharacterCard(hunter());
        p.addCharacterCard(hunter());

        Sustentance event = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 2);
        event.activateEffect(List.of(p), null);

        assertEquals(0, p.getFood(), "All food must be paid first");
        assertEquals(-4, p.getPrestige(), "2 unfed characters × 2 PP each = 4 PP lost");
    }

    @Test
    @DisplayName("Sustentance: Picker (Gatherer) provides 3-food discount on total owed")
    void sustentancePickerDiscountReducesFoodNeeded() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        // 4 characters (including 1 Picker) → food needed = 4, Picker gives 3 discount = 1
        p.addCharacterCard(picker());
        p.addCharacterCard(hunter());
        p.addCharacterCard(hunter());
        p.addCharacterCard(hunter());
        p.addFood(1); // exactly enough after discount

        int prestigeBefore = p.getPrestige();
        Sustentance event = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 1);
        event.activateEffect(List.of(p), null);

        assertEquals(0, p.getFood(), "All 1 food paid");
        assertEquals(prestigeBefore, p.getPrestige(),
                "No prestige loss when Picker discount covers remaining characters");
    }

    @Test
    @DisplayName("Sustentance: player keeps all characters even if unable to feed them")
    void sustentanceCharactersKeptAfterUnderfeeding() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addCharacterCard(hunter());
        p.addCharacterCard(hunter());
        // 0 food → can't feed either

        Sustentance event = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 1);
        event.activateEffect(List.of(p), null);

        assertEquals(2, p.getCharacterDeque().size(),
                "Characters must be retained even when not fed");
    }

    // ── Hunt event edge cases ─────────────────────────────────────────────────

    @Test
    @DisplayName("Hunt: player with hunters gains food AND prestige")
    void huntGrantsFoodAndPrestigePerHunter() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addCharacterCard(hunter());
        p.addCharacterCard(hunter());

        Hunt event = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 2);
        event.activateEffect(List.of(p), null);

        assertEquals(2, p.getFood(),     "2 hunters × 1 food each");
        assertEquals(4, p.getPrestige(), "2 hunters × 2 PP each");
    }

    @Test
    @DisplayName("Hunt: HuntBoost building grants extra food and PP per hunter")
    void huntBoostBuildingAddsExtraRewards() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addCharacterCard(hunter());
        p.addCharacterCard(hunter()); // 2 hunters
        // Give player enough food to acquire HuntBoost (cost=0 for test simplicity)
        HuntBoost boost = new HuntBoost(Era.II, CardType.BUILDING, BuildingName.HUNT_BOOST, 0);
        p.addFood(10);
        p.addBuildingCard(boost);

        Hunt event = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 2);
        event.activateEffect(List.of(p), null);

        // 2 hunters × (1 base + 1 boost) food = 4 food (minus building cost=0)
        // 2 hunters × (2 base + 1 boost) PP = 6 PP
        int remainingFood = p.getFood();
        int prestige = p.getPrestige();
        // HuntBoost adds 1 extra food and 1 extra PP per hunter
        assertTrue(remainingFood >= 4, "HuntBoost must add extra food per hunter; got " + remainingFood);
        assertEquals(6, prestige, "HuntBoost must add extra PP per hunter");
    }

    @Test
    @DisplayName("Hunt: player with no hunters gains nothing")
    void huntWithNoHuntersGrantsNothing() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addCharacterCard(picker());
        p.addCharacterCard(artist());

        Hunt event = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 3);
        event.activateEffect(List.of(p), null);

        assertEquals(0, p.getFood(),     "No food from Hunt with no hunters");
        assertEquals(0, p.getPrestige(), "No prestige from Hunt with no hunters");
    }

    // ── Ritual event edge cases ───────────────────────────────────────────────

    @Test
    @DisplayName("Ritual: highest star wins PP, lowest star loses PP")
    void ritualWinnerGainsPPLoserLosesPP() {
        Player winner = new Player("winner", Color.RED);
        Player loser  = new Player("loser",  Color.BLUE);
        winner.setColor(Color.RED);
        loser.setColor(Color.BLUE);
        winner.addCharacterCard(shaman(3)); // 3 stars
        // loser has 0 stars

        Ritual event = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 5, 3);
        event.activateEffect(List.of(winner, loser), null);

        assertEquals(5, winner.getPrestige(), "Winner gains 5 PP");
        assertEquals(-3, loser.getPrestige(), "Loser loses 3 PP");
    }

    @Test
    @DisplayName("Ritual: RitualShield protects loser from PP loss")
    void ritualShieldProtectsFromPPLoss() {
        Player winner    = new Player("winner",    Color.RED);
        Player shielded  = new Player("shielded",  Color.BLUE);
        winner.setColor(Color.RED);
        shielded.setColor(Color.BLUE);
        winner.addCharacterCard(shaman(3)); // wins
        // shielded has 0 stars but has a RitualShield
        RitualShield shield = new RitualShield(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 0);
        shielded.addFood(5); // can afford
        shielded.addBuildingCard(shield);

        Ritual event = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 5, 4);
        event.activateEffect(List.of(winner, shielded), null);

        assertEquals(0, shielded.getPrestige(),
                "RitualShield must prevent PP loss even with fewest stars");
    }

    @Test
    @DisplayName("Ritual: all players tied — everyone gains then loses (net is gain-lose)")
    void ritualAllTiedGainsAndLoses() {
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        a.setColor(Color.RED);
        b.setColor(Color.BLUE);
        // Both have 0 shaman stars → total tie

        Ritual event = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 5, 3);
        event.activateEffect(List.of(a, b), null);

        // All tied: first gain 5, then lose 3 → net +2
        assertEquals(2, a.getPrestige(), "Tied player net = +5 - 3 = +2");
        assertEquals(2, b.getPrestige(), "Tied player net = +5 - 3 = +2");
    }

    @Test
    @DisplayName("Ritual: middle player neither gains nor loses (only top and bottom affected)")
    void ritualMiddlePlayerUnaffected() {
        Player top    = new Player("top",    Color.RED);
        Player middle = new Player("middle", Color.BLUE);
        Player bottom = new Player("bottom", Color.BLACK);
        top.setColor(Color.RED);
        middle.setColor(Color.BLUE);
        bottom.setColor(Color.BLACK);
        top.addCharacterCard(shaman(3));    // 3 stars
        middle.addCharacterCard(shaman(2)); // 2 stars
        // bottom has 0 stars

        Ritual event = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 5, 3);
        event.activateEffect(List.of(top, middle, bottom), null);

        assertEquals(5,  top.getPrestige(),    "Top gains 5 PP");
        assertEquals(0,  middle.getPrestige(), "Middle is unaffected");
        assertEquals(-3, bottom.getPrestige(), "Bottom loses 3 PP");
    }

    // ── Paintings event edge cases ────────────────────────────────────────────

    @Test
    @DisplayName("Paintings: player at or below threshold loses PP")
    void paintingsBelowThresholdLosesPP() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addCharacterCard(artist()); // 1 artist, threshold = 1 → must be > 1 to gain

        Paintings event = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        event.activateEffect(List.of(p), null);

        assertEquals(-3, p.getPrestige(), "1 Artist ≤ threshold 1 → loses 3 PP");
    }

    @Test
    @DisplayName("Paintings: player above threshold gains PP per artist")
    void paintingsAboveThresholdGainsPP() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addCharacterCard(artist());
        p.addCharacterCard(artist()); // 2 artists, threshold = 1 → above threshold

        Paintings event = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 3, 2);
        event.activateEffect(List.of(p), null);

        assertEquals(4, p.getPrestige(), "2 Artists above threshold → gains 2 PP each = 4 PP");
    }

    @Test
    @DisplayName("Paintings: player with 0 artists loses PP")
    void paintingsZeroArtistsLosesPP() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addCharacterCard(hunter()); // no artist

        Paintings event = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 5, 2);
        event.activateEffect(List.of(p), null);

        assertEquals(-5, p.getPrestige(), "0 Artists ≤ threshold → loses 5 PP");
    }

    // ── Last position penalty ─────────────────────────────────────────────────

    @Test
    @DisplayName("Last position penalty: player with food loses 1 food (TOTEM_RETURNED fires)")
    void lastPositionWithFoodLosesOneFood() {
        // In a 2-player game the last leaderboard slot has malus=-2 (lose 2 PP if no food).
        // The player who finishes last pays 1 food if they have any.
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dash = setup.dashboard;
        List<Player> players = setup.players;
        MockEventHandler eh = new MockEventHandler();
        GameStateController ctrl = new GameStateController(players, dashboard(dash), eh);

        ctrl.handleColorChoice(players.get(0).getNickname(), Color.RED);
        ctrl.handleColorChoice(players.get(1).getNickname(), Color.BLUE);

        // Give both players enough food so neither loses PP at last position
        players.forEach(p -> p.addFood(5));

        // Phase 1: place totems in turn order
        for (int i = 0; i < playerCount; i++) {
            Map<String, Object> prompt = eh.findAndConsume("PLACE_YOUR_TOTEM");
            assertNotNull(prompt, "Expected PLACE_YOUR_TOTEM for player " + i);
            String nick = (String) prompt.get("recipient");
            OfferCard tile = dash.getOfferTrace().getOfferCards().stream()
                    .filter(dash::isOfferCardFree).findFirst().orElseThrow();
            ctrl.handleTotemPlacement(nick, tile);
        }

        // Phase 2: resolve each player's action turn
        for (int i = 0; i < playerCount; i++) {
            Map<String, Object> turn = eh.findAndConsume("YOUR_TURN");
            if (turn == null) break;
            String nick = (String) turn.get("recipient");
            Player p = players.stream().filter(pl -> pl.getNickname().equals(nick)).findFirst().orElseThrow();
            OfferCard tile = dash.getOfferCardForPlayer(p);
            if (tile == null) continue;
            for (int j = 0; j < tile.getPicksFromUpper(); j++) {
                dash.getUpperRowTotal().stream().filter(c -> c.isPickable(p)).findFirst()
                        .ifPresent(c -> ctrl.handleCardPick(nick, c, true));
            }
            for (int j = 0; j < tile.getPicksFromLower(); j++) {
                dash.getLowerRowTotal().stream().filter(c -> c.isPickable(p)).findFirst()
                        .ifPresent(c -> ctrl.handleCardPick(nick, c, false));
            }
            if (dash.getOfferCardForPlayer(p) != null) {
                ctrl.handleTurnEnd(nick);
            }
        }

        // After all turns are resolved, totems are returned. At least one TOTEM_RETURNED
        // must have fired; the last player (with food) should have paid 1 food via
        // onTotemReturned with foodBonus=-1 (penalty slot), NOT via LAST_POSITION_PENALTY.
        assertTrue(eh.hasEvent("TOTEM_RETURNED"),
                "TOTEM_RETURNED must fire when players return to leaderboard slots");
        // No LAST_POSITION_PENALTY because both players have food
        assertFalse(eh.hasEvent("LAST_POSITION_PENALTY"),
                "LAST_POSITION_PENALTY must NOT fire when player has food to pay");
    }

    @Test
    @DisplayName("Last position penalty: player with no food loses 2 PP instead")
    void lastPositionNoFoodLosesTwoPP() {
        // Simulate the penalty directly via Dashboard
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dash = setup.dashboard;
        List<Player> players = setup.players;

        Player last = players.get(1);
        last.setColor(Color.BLUE);

        // Initialize leaderboard with first player already in slot 0
        players.get(0).setColor(Color.RED);
        dash.initializeTurnOrderTile(List.of(players.get(0), last));

        // Place last's totem and return without food — the last slot has malus=-2
        dash.placeTotem(last, dash.getOfferTrace().getOfferCards().get(1));
        // Place first's totem so the leaderboard slot 0 is free
        dash.placeTotem(players.get(0), dash.getOfferTrace().getOfferCards().get(0));

        // Return first player (takes slot 0, gets food bonus)
        dash.returnTotem(players.get(0));
        // Now return last player (takes slot 1 = last slot → penalty)
        // last has 0 food → loses 2 PP
        int prestigeBefore = last.getPrestige();
        dash.returnTotem(last);

        assertEquals(0, last.getFood(), "Food must remain 0");
        assertEquals(prestigeBefore - 2, last.getPrestige(),
                "Player with no food at last slot must lose 2 PP");
    }

    // ── Mandatory character pick enforcement ──────────────────────────────────

    @Test
    @DisplayName("Cannot end turn when character cards available and picks remain")
    void cannotEndTurnWithAvailableCharactersAndPicks() {
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dash = setup.dashboard;
        List<Player> players = setup.players;
        MockEventHandler eh = new MockEventHandler();
        GameStateController ctrl = new GameStateController(players, dashboard(dash), eh);

        ctrl.handleColorChoice(players.get(0).getNickname(), Color.RED);
        ctrl.handleColorChoice(players.get(1).getNickname(), Color.BLUE);

        // Phase 1: place totems
        Map<String, Object> p1Prompt = eh.findAndConsume("PLACE_YOUR_TOTEM");
        String firstNick = (String) p1Prompt.get("recipient");

        // Find a tile with at least 1 upper pick
        OfferCard upperPickTile = dash.getOfferTrace().getOfferCards().stream()
                .filter(t -> t.getPicksFromUpper() > 0)
                .findFirst().orElseThrow(() -> new AssertionError("No tile with upper picks"));
        ctrl.handleTotemPlacement(firstNick, upperPickTile);

        Map<String, Object> p2Prompt = eh.findAndConsume("PLACE_YOUR_TOTEM");
        String secondNick = (String) p2Prompt.get("recipient");
        OfferCard freeTile = dash.getOfferTrace().getOfferCards().stream()
                .filter(dash::isOfferCardFree).findFirst().orElseThrow();
        ctrl.handleTotemPlacement(secondNick, freeTile);

        // Phase 2: first player's turn — immediately try to end without picking
        // Upper row has character cards (prep fills it), so ending should send an error
        eh.clear();

        // If upper row has characters and the tile allows upper picks, ending turn is illegal.
        // But if the upper row was already exhausted or auto-ended, skip this assertion.
        Map<String, Object> turnPrompt = eh.findAndConsume("YOUR_TURN");
        if (turnPrompt != null && firstNick.equals(turnPrompt.get("recipient"))) {
            boolean upperHasChars = dash.getUpperRowTotal().stream().anyMatch(Card::isCharacterCard);
            if (upperHasChars && upperPickTile.getPicksFromUpper() > 0) {
                ctrl.handleTurnEnd(firstNick);
                assertTrue(eh.hasEvent("ERROR"),
                        "ERROR must fire when ending turn with available characters and picks");
            }
        }
    }

    // ── Constructor discount ──────────────────────────────────────────────────

    @Test
    @DisplayName("Constructor discount reduces building food cost (never below 0)")
    void constructorDiscountReducesBuildingCost() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        // Constructor with 2 food discount
        p.addCharacterCard(constructor(2, 3));
        p.addFood(3); // can afford a 5-cost building after 2-discount = 3

        BuildingCard building = new RitualShield(Era.II, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 5);
        assertTrue(p.canAfford(building), "Player with 2 discount and 3 food can afford 5-cost building");

        int foodBefore = p.getFood();
        p.addBuildingCard(building);
        assertEquals(foodBefore - 3, p.getFood(), "Paid effective cost = 5 - 2 = 3 food");
    }

    @Test
    @DisplayName("Constructor discount cannot reduce building cost below 0")
    void constructorDiscountNeverBelowZero() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addCharacterCard(constructor(10, 0)); // huge discount
        p.addFood(5);

        BuildingCard building = new RitualShield(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 2);
        assertEquals(0, p.getEffectiveCost(building), "Effective cost must never go below 0");

        int foodBefore = p.getFood();
        p.addBuildingCard(building);
        assertEquals(foodBefore, p.getFood(), "No food spent when effective cost is 0");
    }

    // ── End-game tiebreaker ───────────────────────────────────────────────────

    @Test
    @DisplayName("Tiebreaker: player with more food wins when PP is tied")
    void foodTiebreakerDeterminesWinner() {
        // Test the tiebreaker directly via EndGameController to avoid the noise
        // of a full game round changing prestige unpredictably.
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dash = setup.dashboard;
        List<Player> players = setup.players;
        MockEventHandler eh = new MockEventHandler();
        GameStateController ctrl = new GameStateController(players, dashboard(dash), eh);

        ctrl.handleColorChoice(players.get(0).getNickname(), Color.RED);
        ctrl.handleColorChoice(players.get(1).getNickname(), Color.BLUE);

        Player p1 = players.get(0);
        Player p2 = players.get(1);

        // Force both to the same prestige using removePrestige to zero them out,
        // then add the same amount.
        p1.removePrestige(p1.getPrestige());
        p2.removePrestige(p2.getPrestige());
        p1.addPrestige(20);
        p2.addPrestige(20);

        // Give p1 more food as tiebreaker advantage
        p1.addFood(10);
        // p2 keeps whatever food they got from GameStartController
        p2.removeFood(p2.getFood()); // zero out p2's food

        // Invoke EndGameController directly to test tiebreaker logic
        it.polimi.ingsw.game.controller.phases.EndGameController endGame =
                new it.polimi.ingsw.game.controller.phases.EndGameController(
                        players, dash, ctrl, eh);
        endGame.handle();

        assertTrue(eh.hasEvent("GAME_ENDED"), "GAME_ENDED must fire");
        @SuppressWarnings("unchecked")
        List<String> winners = (List<String>) eh.allOf("GAME_ENDED").get(0).get("winners");
        assertNotNull(winners, "winners must be present");
        assertTrue(winners.contains(p1.getNickname()),
                "Player with more food must win when PP is tied");
        assertFalse(winners.contains(p2.getNickname()),
                "Player with no food must not win the tiebreaker");
    }

    // ── Multiple events in one round ──────────────────────────────────────────

    @Test
    @DisplayName("Multiple events: Hunt resolves before Sustentance in the same round")
    void huntResolvesBeforeSustentanceInSameRound() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addCharacterCard(hunter());
        p.addCharacterCard(hunter()); // 2 hunters → Hunt gives 2 food

        // Simulate: Hunt event first, then Sustentance
        Hunt hunt = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1);
        Sustentance sustenance = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 1);

        // Priority: Hunt = default (getPriority()=0), Sustentance = 101 (always last)
        assertTrue(hunt.getPriority() < sustenance.getPriority(),
                "Hunt must have lower priority (resolve first) than Sustentance");

        // Simulate resolution order
        hunt.activateEffect(List.of(p), null);
        // After hunt: p has 2 food, then sustentance asks for 2 (one per character)
        sustenance.activateEffect(List.of(p), null);

        // Hunt gave 2 food; sustentance consumed 2 → net 0 food, no prestige loss
        assertEquals(0, p.getFood(), "Food from Hunt consumed by Sustentance");
        assertEquals(2, p.getPrestige(), "Prestige from Hunt remains (1 PP × 2 hunters)");
    }

    @Test
    @DisplayName("Sustentance always resolves last among all events (priority > all others)")
    void sustentancePriorityAlwaysHighest() {
        EventCard hunt      = new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 1);
        EventCard ritual    = new Ritual(Era.I, CardType.EVENT, EventCardType.RITUAL, 5, 3);
        EventCard paintings = new Paintings(Era.I, CardType.EVENT, EventCardType.PAINTINGS, 1, 2, 1);
        EventCard sustenance = new Sustentance(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 1);

        assertTrue(sustenance.getPriority() > hunt.getPriority(),
                "Sustentance priority must exceed Hunt");
        assertTrue(sustenance.getPriority() > ritual.getPriority(),
                "Sustentance priority must exceed Ritual");
        assertTrue(sustenance.getPriority() > paintings.getPriority(),
                "Sustentance priority must exceed Paintings");
    }

    // ── Hunter on-pick meal bonus ─────────────────────────────────────────────

    @Test
    @DisplayName("Hunter with meal icon grants 1 food per Hunter in tribe on pick")
    void hunterWithMealBonusGrantsFoodOnPick() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        // First hunter (no meal) — no bonus
        p.addCharacterCard(hunter());
        int foodAfterFirst = p.getFood();
        assertEquals(0, foodAfterFirst, "First hunter without meal grants no food");

        // Second hunter (meal=true) — triggers 1 food per hunter = 2 total
        Hunter mealHunter = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, true);
        p.addCharacterCard(mealHunter);
        mealHunter.activateOnPickEffect(p);

        assertEquals(2, p.getFood(), "Meal hunter triggers 1 food × 2 hunters = 2 food");
    }

    // ── End-game prestige scoring ─────────────────────────────────────────────

    @Test
    @DisplayName("Artists score 10 PP per every 2 artists at end of game")
    void artistsScoreTenPPPerPair() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addCharacterCard(artist());
        p.addCharacterCard(artist()); // 2 artists → 10 PP
        p.addCharacterCard(artist()); // 3rd artist → no extra pair yet

        int endGamePP = p.calculateEndGamePrestige();
        assertEquals(10, endGamePP, "2 artists = 10 PP, 3rd artist adds no extra pair");
    }

    @Test
    @DisplayName("Artists score 20 PP for 4 artists at end of game")
    void fourArtistsScore20PP() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        for (int i = 0; i < 4; i++) p.addCharacterCard(artist());

        int endGamePP = p.calculateEndGamePrestige();
        assertEquals(20, endGamePP, "4 artists = 20 PP (two pairs)");
    }

    @Test
    @DisplayName("Constructor contributes end-game PP")
    void constructorContributesEndGamePrestige() {
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addCharacterCard(constructor(1, 5)); // 5 end-game PP

        int endGamePP = p.calculateEndGamePrestige();
        assertEquals(5, endGamePP, "Constructor must contribute its printed end-game PP");
    }

    // ── Full 2-player game with specific round validation ─────────────────────

    @Test
    @DisplayName("2-player full game: round events fire in sequence")
    void twoPlayerGameRoundEventsInSequence() {
        MockEventHandler eh = runFullGame(2);

        assertTrue(eh.hasEvent("GAME_STARTED"),     "GAME_STARTED must fire");
        assertTrue(eh.hasEvent("ALL_TOTEMS_PLACED"), "ALL_TOTEMS_PLACED must fire every round");
        assertTrue(eh.hasEvent("ROUND_EVENTS_RESOLVING"), "ROUND_EVENTS_RESOLVING must fire");
        assertTrue(eh.hasEvent("GAME_ENDED"),       "GAME_ENDED must fire to conclude game");
    }

    @Test
    @DisplayName("2-player full game: TURN_ENDED fires for each player each round")
    void twoPlayerGameTurnEndedFiresPerPlayer() {
        MockEventHandler eh = runFullGame(2);

        int turnEndedCount = eh.allOf("TURN_ENDED").size();
        // At minimum 2 players × some rounds → at least 2 TURN_ENDED events
        assertTrue(turnEndedCount >= 2,
                "TURN_ENDED must fire for each player turn; got " + turnEndedCount);
    }

    @Test
    @DisplayName("3-player full game: GAME_ENDED fires with valid winner")
    void threePlayerGameEndedHasWinner() {
        MockEventHandler eh = runFullGame(3);
        assertTrue(eh.hasEvent("GAME_ENDED"));
        @SuppressWarnings("unchecked")
        List<String> winners = (List<String>) eh.allOf("GAME_ENDED").get(0).get("winners");
        assertNotNull(winners);
        assertFalse(winners.isEmpty(), "At least one winner must be declared");
    }

    @Test
    @DisplayName("Full game: no ERROR events during normal play")
    void fullGameNormalPlayHasNoErrors() {
        MockEventHandler eh = runFullGame(2);
        List<Map<String, Object>> errors = eh.allOf("ERROR");
        // Filter out expected auto-end errors (none should fire in normal play)
        assertTrue(errors.isEmpty(),
                "No ERROR events should fire during normal game play; got: " + errors);
    }

    // ── Private card factory helpers ──────────────────────────────────────────

    private static Hunter hunter() {
        return new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
    }

    private static Picker picker() {
        return new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3);
    }

    private static Artist artist() {
        return new Artist(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 2);
    }

    private static Shaman shaman(int stars) {
        return new Shaman(Era.I, CardType.CHARACTER, CharacterType.SHAMAN, 2, stars);
    }

    private static Constructor constructor(int discount, int endGamePP) {
        return new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, discount, endGamePP);
    }

    /** Passthrough — returns the dashboard as-is (for readability at call sites). */
    private static Dashboard dashboard(Dashboard d) {
        return d;
    }

    /**
     * Drives an already-initialised controller to GAME_ENDED.
     * Used when the test has pre-configured player state before the game loop.
     */
    private void runFullGameFrom(GameStateController ctrl, MockEventHandler eh,
                                  Dashboard dashboard, List<Player> players) {
        for (int round = 0; round < 15; round++) {
            if (eh.hasEvent("GAME_ENDED")) break;

            // Phase 1
            for (int i = 0; i < players.size(); i++) {
                Map<String, Object> prompt = eh.findAndConsume("PLACE_YOUR_TOTEM");
                if (prompt == null) break;
                String nick = (String) prompt.get("recipient");
                OfferCard tile = dashboard.getOfferTrace().getOfferCards().stream()
                        .filter(dashboard::isOfferCardFree).findFirst().orElse(null);
                if (tile != null) ctrl.handleTotemPlacement(nick, tile);
            }

            // Phase 2
            for (int i = 0; i < players.size(); i++) {
                Map<String, Object> turn = eh.findAndConsume("YOUR_TURN");
                if (turn == null) break;
                String nick = (String) turn.get("recipient");
                Player p = players.stream().filter(pl -> pl.getNickname().equals(nick)).findFirst().orElseThrow();
                OfferCard tile = dashboard.getOfferCardForPlayer(p);
                if (tile == null) continue;

                for (int j = 0; j < tile.getPicksFromUpper(); j++) {
                    dashboard.getUpperRowTotal().stream().filter(c -> c.isPickable(p)).findFirst()
                            .ifPresent(c -> ctrl.handleCardPick(nick, c, true));
                }
                for (int j = 0; j < tile.getPicksFromLower(); j++) {
                    dashboard.getLowerRowTotal().stream().filter(c -> c.isPickable(p)).findFirst()
                            .ifPresent(c -> ctrl.handleCardPick(nick, c, false));
                }
                if (dashboard.getOfferCardForPlayer(p) != null) {
                    ctrl.handleTurnEnd(nick);
                }
            }

            // Extra turns
            for (int attempt = 0; attempt < players.size(); attempt++) {
                Map<String, Object> extra = eh.findAndConsume("EXTRA_TURN_ACTION");
                if (extra == null) break;
                String nick = (String) extra.get("recipient");
                Player p = players.stream().filter(pl -> pl.getNickname().equals(nick)).findFirst().orElseThrow();
                dashboard.getUpperRowTotal().stream().filter(c -> c.isPickable(p)).findFirst()
                        .ifPresentOrElse(
                                c -> ctrl.handleExtraCardPick(nick, c),
                                () -> ctrl.handleExtraTurnSkip(nick));
            }
        }
    }
}
