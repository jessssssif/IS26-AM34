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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end game simulations driven only through GameStateController public API.
 */
class EndToEndGameSimulationTest {

    private static final Color[] COLORS = {
            Color.RED, Color.BLUE, Color.BLACK, Color.WHITE, Color.YELLOW
    };

    private enum TotemStrategy { LEFTMOST, MOST_UPPER, MOST_LOWER, RANDOM }

    private enum CardStrategy { FIRST, LAST, RANDOM }

    private record SimulationProfile(
            int players,
            long seed,
            TotemStrategy totemStrategy,
            CardStrategy cardStrategy
    ) {}

    private record FinalScore(String nickname, int prestige, int food) {}

    private record SimulationResult(Recorder recorder, List<Player> players) {}

    private static final class Recorder implements EventHandler {
        private final List<Map<String, Object>> history = new ArrayList<>();
        private final List<Map<String, Object>> pending = new ArrayList<>();
        private final Map<String, Object> current = new LinkedHashMap<>();

        @Override
        public void AddEvent(String key, Object value) {
            current.put(key, value);
        }

        @Override
        public void SendAllEvents() {
            if (current.isEmpty()) return;
            Map<String, Object> snapshot = new LinkedHashMap<>(current);
            history.add(snapshot);
            pending.add(snapshot);
            current.clear();
        }

        int count(String eventType) {
            return (int) history.stream().filter(e -> eventType.equals(e.get("event"))).count();
        }

        boolean has(String eventType) {
            return count(eventType) > 0;
        }

        Map<String, Object> consume(String eventType) {
            for (int i = 0; i < pending.size(); i++) {
                Map<String, Object> event = pending.get(i);
                if (eventType.equals(event.get("event"))) {
                    return pending.remove(i);
                }
            }
            return null;
        }

        List<Map<String, Object>> all(String eventType) {
            return history.stream().filter(e -> eventType.equals(e.get("event"))).toList();
        }
    }

    private static Stream<Arguments> deterministicProfiles() {
        return Stream.of(
                Arguments.of(new SimulationProfile(2, 11L, TotemStrategy.LEFTMOST, CardStrategy.FIRST)),
                Arguments.of(new SimulationProfile(3, 22L, TotemStrategy.MOST_UPPER, CardStrategy.FIRST)),
                Arguments.of(new SimulationProfile(4, 33L, TotemStrategy.MOST_LOWER, CardStrategy.LAST)),
                Arguments.of(new SimulationProfile(5, 44L, TotemStrategy.LEFTMOST, CardStrategy.LAST))
        );
    }

    private static Stream<Arguments> randomizedProfiles() {
        return IntStream.rangeClosed(2, 5).boxed()
                .flatMap(players -> Stream.of(
                        Arguments.of(new SimulationProfile(players, 1000L + players, TotemStrategy.RANDOM, CardStrategy.RANDOM)),
                        Arguments.of(new SimulationProfile(players, 2000L + players, TotemStrategy.RANDOM, CardStrategy.RANDOM))
                ));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deterministicProfiles")
    @DisplayName("Deterministic full-game simulations end with coherent scoring")
    void deterministicSimulationsAreCoherent(SimulationProfile profile) {
        SimulationResult result = runNewGame(profile);
        assertEndGameConsistency(profile, result);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("randomizedProfiles")
    @DisplayName("Randomized full-game simulations remain stable")
    void randomizedSimulationsStayStable(SimulationProfile profile) {
        SimulationResult result = runNewGame(profile);
        assertEndGameConsistency(profile, result);
    }

    @Test
    @DisplayName("Edge case: duplicate totem placement does not assign the second player")
    void duplicateTotemPlacementDoesNotAssignSecondPlayer() {
        SimulationProfile profile = new SimulationProfile(2, 777L, TotemStrategy.LEFTMOST, CardStrategy.FIRST);
        PreparationController.GameSetup setup = new PreparationController(profile.players()).prepare();
        Dashboard dashboard = setup.dashboard;
        List<Player> players = setup.players;
        Recorder recorder = new Recorder();
        GameStateController controller = new GameStateController(players, dashboard, recorder);

        for (int i = 0; i < profile.players(); i++) {
            controller.handleColorChoice(players.get(i).getNickname(), COLORS[i]);
        }

        Map<String, Object> firstPrompt = recorder.consume("PLACE_YOUR_TOTEM");
        assertNotNull(firstPrompt, "Missing first placement prompt");
        String firstNick = asString(firstPrompt.get("recipient"), "recipient");
        OfferCard occupiedTile = dashboard.getOfferTrace().getOfferCards().stream()
                .filter(dashboard::isOfferCardFree)
                .findFirst()
                .orElseThrow();
        controller.handleTotemPlacement(firstNick, occupiedTile);

        Map<String, Object> secondPrompt = recorder.consume("PLACE_YOUR_TOTEM");
        assertNotNull(secondPrompt, "Missing second placement prompt");
        String secondNick = asString(secondPrompt.get("recipient"), "recipient");
        Player secondPlayer = players.stream()
                .filter(p -> p.getNickname().equals(secondNick))
                .findFirst()
                .orElseThrow();
        Player firstPlayer = players.stream()
                .filter(p -> p.getNickname().equals(firstNick))
                .findFirst()
                .orElseThrow();

        // Illegal move: tile already occupied by first player.
        controller.handleTotemPlacement(secondNick, occupiedTile);
        assertNotNull(dashboard.getOfferCardForPlayer(firstPlayer),
                "First player must keep the tile they already occupied");
        assertNull(dashboard.getOfferCardForPlayer(secondPlayer),
                "Second player must not be assigned to an occupied tile");
    }

    private SimulationResult runNewGame(SimulationProfile profile) {
        PreparationController.GameSetup setup = new PreparationController(profile.players()).prepare();
        Dashboard dashboard = setup.dashboard;
        List<Player> players = setup.players;

        Recorder recorder = new Recorder();
        GameStateController controller = new GameStateController(players, dashboard, recorder);
        for (int i = 0; i < profile.players(); i++) {
            controller.handleColorChoice(players.get(i).getNickname(), COLORS[i]);
        }

        driveGameUntilEnd(controller, dashboard, players, recorder, profile, new Random(profile.seed()));
        assertTrue(recorder.has("GAME_ENDED"), "Simulation did not reach GAME_ENDED for profile " + profile);
        return new SimulationResult(recorder, players);
    }

    private static void driveGameUntilEnd(
            GameStateController controller,
            Dashboard dashboard,
            List<Player> players,
            Recorder recorder,
            SimulationProfile profile,
            Random random
    ) {
        int roundGuard = 0;
        while (!recorder.has("GAME_ENDED") && roundGuard < 30) {
            runPlacementPhase(controller, dashboard, recorder, profile, random);
            runActionPhase(controller, dashboard, players, recorder, profile, random);
            runExtraTurns(controller, dashboard, players, recorder, profile, random);
            roundGuard++;
        }
    }

    private static void runPlacementPhase(
            GameStateController controller,
            Dashboard dashboard,
            Recorder recorder,
            SimulationProfile profile,
            Random random
    ) {
        for (int i = 0; i < profile.players(); i++) {
            Map<String, Object> prompt = recorder.consume("PLACE_YOUR_TOTEM");
            if (prompt == null) break;
            String nickname = asString(prompt.get("recipient"), "recipient");

            List<OfferCard> freeTiles = dashboard.getOfferTrace().getOfferCards().stream()
                    .filter(dashboard::isOfferCardFree)
                    .toList();
            if (freeTiles.isEmpty()) break;

            OfferCard chosenTile = chooseOfferTile(freeTiles, profile.totemStrategy(), random);
            controller.handleTotemPlacement(nickname, chosenTile);
        }
    }

    private static void runActionPhase(
            GameStateController controller,
            Dashboard dashboard,
            List<Player> players,
            Recorder recorder,
            SimulationProfile profile,
            Random random
    ) {
        for (int i = 0; i < profile.players(); i++) {
            Map<String, Object> prompt = recorder.consume("YOUR_TURN");
            if (prompt == null) break;
            String nickname = asString(prompt.get("recipient"), "recipient");

            Player player = players.stream()
                    .filter(p -> p.getNickname().equals(nickname))
                    .findFirst()
                    .orElseThrow();
            OfferCard selectedTile = dashboard.getOfferCardForPlayer(player);
            if (selectedTile == null) continue;

            pickCards(controller, dashboard, player, nickname, true,
                    selectedTile.getPicksFromUpper(), profile.cardStrategy(), random);
            pickCards(controller, dashboard, player, nickname, false,
                    selectedTile.getPicksFromLower(), profile.cardStrategy(), random);

            if (dashboard.getOfferCardForPlayer(player) != null) {
                controller.handleTurnEnd(nickname);
            }
        }
    }

    private static void runExtraTurns(
            GameStateController controller,
            Dashboard dashboard,
            List<Player> players,
            Recorder recorder,
            SimulationProfile profile,
            Random random
    ) {
        for (int guard = 0; guard < profile.players() * 8; guard++) {
            Map<String, Object> extraPrompt = recorder.consume("EXTRA_TURN_ACTION");
            if (extraPrompt == null) break;
            String nickname = asString(extraPrompt.get("recipient"), "recipient");

            Player player = players.stream()
                    .filter(p -> p.getNickname().equals(nickname))
                    .findFirst()
                    .orElseThrow();
            List<Card> pickable = dashboard.getUpperRowTotal().stream()
                    .filter(c -> c.isPickable(player))
                    .toList();

            if (pickable.isEmpty()) {
                controller.handleExtraTurnSkip(nickname);
                continue;
            }

            Card chosen = chooseCard(pickable, profile.cardStrategy(), random);
            controller.handleExtraCardPick(nickname, chosen);
        }
    }

    private static void pickCards(
            GameStateController controller,
            Dashboard dashboard,
            Player player,
            String nickname,
            boolean fromUpperRow,
            int picks,
            CardStrategy strategy,
            Random random
    ) {
        for (int i = 0; i < picks; i++) {
            List<Card> row = fromUpperRow ? dashboard.getUpperRowTotal() : dashboard.getLowerRowTotal();
            List<Card> pickable = row.stream().filter(c -> c.isPickable(player)).toList();
            if (pickable.isEmpty()) break;

            Card chosen = chooseCard(pickable, strategy, random);
            controller.handleCardPick(nickname, chosen, fromUpperRow);
        }
    }

    private static OfferCard chooseOfferTile(List<OfferCard> freeTiles, TotemStrategy strategy, Random random) {
        return switch (strategy) {
            case LEFTMOST -> freeTiles.stream()
                    .min(Comparator.comparingInt(OfferCard::getLetterOrder))
                    .orElseThrow();
            case MOST_UPPER -> freeTiles.stream()
                    .max(Comparator.comparingInt(OfferCard::getPicksFromUpper)
                            .thenComparingInt(OfferCard::getLetterOrder))
                    .orElseThrow();
            case MOST_LOWER -> freeTiles.stream()
                    .max(Comparator.comparingInt(OfferCard::getPicksFromLower)
                            .thenComparingInt(OfferCard::getLetterOrder))
                    .orElseThrow();
            case RANDOM -> freeTiles.get(random.nextInt(freeTiles.size()));
        };
    }

    private static Card chooseCard(List<Card> cards, CardStrategy strategy, Random random) {
        return switch (strategy) {
            case FIRST -> cards.get(0);
            case LAST -> cards.get(cards.size() - 1);
            case RANDOM -> cards.get(random.nextInt(cards.size()));
        };
    }

    @SuppressWarnings("unchecked")
    private static void assertEndGameConsistency(SimulationProfile profile, SimulationResult result) {
        Recorder recorder = result.recorder();
        List<Player> players = result.players();

        assertEquals(1, recorder.count("GAME_STARTED"),
                "Expected exactly one GAME_STARTED for profile " + profile);
        assertEquals(1, recorder.count("GAME_ENDED"),
                "Expected exactly one GAME_ENDED for profile " + profile);

        Map<String, Object> ended = recorder.all("GAME_ENDED").get(0);
        List<String> winners = (List<String>) ended.get("winners");
        List<Map<String, Object>> rawScores = (List<Map<String, Object>>) ended.get("scores");

        assertNotNull(winners, "Missing winners list");
        assertNotNull(rawScores, "Missing scores list");
        assertFalse(winners.isEmpty(), "At least one winner must exist");
        assertEquals(profile.players(), rawScores.size(),
                "Score list size must match player count");

        List<FinalScore> scores = rawScores.stream()
                .map(score -> new FinalScore(
                        asString(score.get("nickname"), "nickname"),
                        asInt(score.get("prestige"), "prestige"),
                        asInt(score.get("food"), "food")))
                .toList();

        Set<String> scoreNicknames = scores.stream()
                .map(FinalScore::nickname)
                .collect(Collectors.toSet());
        assertEquals(profile.players(), scoreNicknames.size(),
                "Scores must contain one unique entry per player");

        Set<String> expectedPlayerNicknames = players.stream()
                .map(Player::getNickname)
                .collect(Collectors.toSet());
        assertEquals(expectedPlayerNicknames, scoreNicknames,
                "Final score entries must match simulation players");

        int maxPrestige = scores.stream().mapToInt(FinalScore::prestige).max().orElseThrow();
        int maxFoodAmongTopPrestige = scores.stream()
                .filter(s -> s.prestige() == maxPrestige)
                .mapToInt(FinalScore::food)
                .max()
                .orElseThrow();

        Set<String> expectedWinners = scores.stream()
                .filter(s -> s.prestige() == maxPrestige && s.food() == maxFoodAmongTopPrestige)
                .map(FinalScore::nickname)
                .collect(Collectors.toSet());
        assertEquals(expectedWinners, Set.copyOf(winners),
                "Winner list must follow prestige-first, food-tiebreak logic");

        assertTrue(scores.stream().allMatch(s -> s.food() >= 0),
                "No player should end with negative food");
    }

    private static String asString(Object value, String field) {
        if (!(value instanceof String text) || text.isBlank()) {
            throw new AssertionError("Expected non-empty string for '" + field + "', got: " + value);
        }
        return text;
    }

    private static int asInt(Object value, String field) {
        if (!(value instanceof Number number)) {
            throw new AssertionError("Expected numeric field '" + field + "', got: " + value);
        }
        return number.intValue();
    }
}
