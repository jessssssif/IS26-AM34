package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.dashboard.OfferTrace;
import it.polimi.ingsw.game.model.dashboard.PositionCard;

import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EndGameControllerTest {

    @Test
    void usesFoodTiebreakAndNotifiesGameEnded() {
        Player a = new Player("alice", Color.RED);
        Player b = new Player("bob", Color.BLUE);

        a.addPrestige(10);
        b.addPrestige(10);
        a.addFood(2);
        b.addFood(5);

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(),
                new ArrayList<>(),
                new OfferTrace(List.of(new OfferCard(null, 0, 0, 0, 0))),
                List.of(new PositionCard(0, 0, null), new PositionCard(0, -2, null)),
                new ArrayList<>(),
                new ArrayList<>(),
                null,
                new ArrayList<>(),
                new ArrayList<>(),
                Era.I
        );

        CapturingDashboardListener listener = new CapturingDashboardListener();
        EndGameController controller = new EndGameController(List.of(a, b), dashboard, listener);

        controller.handle();

        assertEquals(1, listener.gameEndedCalls);
        assertEquals(10, listener.finalScores.get(a));
        assertEquals(10, listener.finalScores.get(b));
    }

    private static final class CapturingDashboardListener implements DashBoardListener {
        private int gameEndedCalls = 0;
        private Map<Player, Integer> finalScores = new HashMap<>();

        @Override public void onTotemPlaced(Player player, OfferCard offerCard) { }
        @Override public void onTotemReturned(Player player, int positionInOrderTile, int foodBonus) { }
        @Override public void onLastPositionPenalty(Player player) { }
        @Override public void onCardRemovedFromUpper(Card card) { }
        @Override public void onCardRemovedFromLower(Card card) { }
        @Override public void onUpperRowMovedToLower(List<Card> movedCards) { }
        @Override public void onLowerRowDiscarded(List<Card> discardedCards) { }
        @Override public void onUpperRowRefilled(List<Card> newCards) { }
        @Override public void onLowerRowRefilled(List<Card> newCards) { }
        @Override public void onRefreshPickableCard(Player player, int remainingUpperPicks, int remainingLowerPicks,
                                                    List<Card> upperPickable, List<Card> lowerPickable){}
        @Override public void onHuntResolved(Map<Player, Integer> foodGained, Map<Player, Integer> prestigeGained) { }
        @Override public void onRitualResolved(List<Player> winners, List<Player> losers, int gainPrestige, int losePrestige) { }
        @Override public void onPaintingsResolved(Map<Player, Integer> prestigeChanged) { }
        @Override public void onSustentanceResolved(HashMap<Player, Integer> foodPaid, HashMap<Player, Integer> prestigeLost) { }
        @Override public void onNewEraStarted(Era newEra, List<BuildingCard> newEraBuildings) { }

        @Override
        public void onGameEnded(Map<Player, Integer> finalScores) {
            this.gameEndedCalls++;
            this.finalScores = new HashMap<>(finalScores);
        }
    }

    // ── Winner determination edge cases ──────────────────────────────────────

    /** Runs EndGameController and captures the "winners" JSON field. */
    @SuppressWarnings("unchecked")
    private List<String> runAndGetWinners(Player... players) {
        List<String> captured = new ArrayList<>();
        EventHandler capturingEH = new EventHandler() {
            private final Map<String, Object> buf = new LinkedHashMap<>();
            @Override public void addEvent(String key, Object value) { buf.put(key, value); }
            @Override public void sendAllEvents() {
                if (buf.containsKey("winners")) captured.addAll((List<String>) buf.get("winners"));
                buf.clear();
            }
        };
        new EndGameController(Arrays.asList(players), emptyDashboard(), new NoopListener(), capturingEH).handle();
        return captured;
    }

    private Dashboard emptyDashboard() {
        return new Dashboard(
                new ArrayList<>(), new ArrayList<>(),
                new OfferTrace(List.of(new OfferCard(null, 0, 0, 0, 0))),
                List.of(new PositionCard(0, 0, null), new PositionCard(0, -2, null)),
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );
    }

    @Test
    void clearWinnerByPrestige() {
        Player a = new Player("alice", Color.RED);
        Player b = new Player("bob", Color.BLUE);
        a.addPrestige(20);
        b.addPrestige(10);
        assertEquals(List.of("alice"), runAndGetWinners(a, b));
    }

    @Test
    void tieOnPrestigeBreaksByFood() {
        Player a = new Player("alice", Color.RED);
        Player b = new Player("bob", Color.BLUE);
        a.addPrestige(15); a.addFood(3);
        b.addPrestige(15); b.addFood(5);
        assertEquals(List.of("bob"), runAndGetWinners(a, b));
    }

    @Test
    void sharedVictoryWhenBothPPAndFoodAreEqual() {
        Player a = new Player("alice", Color.RED);
        Player b = new Player("bob", Color.BLUE);
        a.addPrestige(10); a.addFood(4);
        b.addPrestige(10); b.addFood(4);
        List<String> winners = runAndGetWinners(a, b);
        assertEquals(2, winners.size());
        assertTrue(winners.contains("alice") && winners.contains("bob"));
    }

    @Test
    void twoPlayersShareWinWhileThirdLoses() {
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        Player c = new Player("c", Color.BLACK);
        a.addPrestige(20); a.addFood(5);
        b.addPrestige(20); b.addFood(5);
        c.addPrestige(10);
        List<String> winners = runAndGetWinners(a, b, c);
        assertTrue(winners.contains("a") && winners.contains("b"));
        assertFalse(winners.contains("c"));
    }

    private static final class NoopListener implements DashBoardListener {
        @Override public void onGameEnded(Map<Player, Integer> s) {}
        @Override public void onTotemPlaced(Player p, OfferCard o) {}
        @Override public void onTotemReturned(Player p, int pos, int food) {}
        @Override public void onLastPositionPenalty(Player p) {}
        @Override public void onCardRemovedFromUpper(Card c) {}
        @Override public void onCardRemovedFromLower(Card c) {}
        @Override public void onUpperRowMovedToLower(List<Card> cards) {}
        @Override public void onLowerRowDiscarded(List<Card> cards) {}
        @Override public void onUpperRowRefilled(List<Card> cards) {}
        @Override public void onLowerRowRefilled(List<Card> cards) {}
        @Override public void onRefreshPickableCard(Player player, int remainingUpperPicks, int remainingLowerPicks,
                                                    List<Card> u, List<Card> l) {}
        @Override public void onHuntResolved(Map<Player,Integer> f, Map<Player,Integer> pp) {}
        @Override public void onRitualResolved(List<Player> w, List<Player> l, int g, int lo) {}
        @Override public void onPaintingsResolved(Map<Player,Integer> pp) {}
        @Override public void onSustentanceResolved(HashMap<Player,Integer> f, HashMap<Player,Integer> pp) {}
        @Override public void onNewEraStarted(Era era, List<BuildingCard> b) {}
    }
}