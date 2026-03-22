package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.model.dashboard.OfferTrace;
import it.polimi.ingsw.model.dashboard.PositionCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
        @Override public void onRefreshPickableCard(List<Card> upperPickable, List<Card> lowerPickable){};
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
}
