package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.controller.listener.PlayerListener;
import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.character.Hunter;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.model.dashboard.OfferTrace;
import it.polimi.ingsw.model.dashboard.PositionCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoundControllerTest {

    @Test
    void resolvesTwoPlayerRoundAndCallsRoundEnded() throws Exception {
        List<Card> upper = new ArrayList<>();
        List<Card> lower = new ArrayList<>();
        upper.add(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        lower.add(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        List<OfferCard> offers = List.of(
                new OfferCard(null, 0, 1, 1, 0), // B
                new OfferCard(null, 0, 2, 0, 1)  // C
        );
        List<PositionCard> leaderboard = List.of(
                new PositionCard(3, 0, null),
                new PositionCard(0, -2, null)
        );
        Dashboard dashboard = new Dashboard(
                upper, lower, new OfferTrace(offers), leaderboard,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        a.setColor(Color.RED);
        b.setColor(Color.BLUE);
        dashboard.initializeTurnOrderTile(List.of(a, b));

        AtomicInteger roundEnded = new AtomicInteger();
        RoundController round = new RoundController(
                List.of(a, b),
                dashboard,
                new NoopDashBoardListener(),
                roundEnded::incrementAndGet,
                new NoopPlayerListener()
        );

        OfferCard tileB = dashboard.getOfferTrace().getOfferCards().stream()
                .filter(t -> t.getLetterOrder() == 1) // B: lower pick
                .findFirst().orElseThrow();
        OfferCard tileC = dashboard.getOfferTrace().getOfferCards().stream()
                .filter(t -> t.getLetterOrder() == 2) // C: upper pick
                .findFirst().orElseThrow();

        round.handleTotemPlacement("a", tileB);
        round.handleTotemPlacement("b", tileC);

        Card lowerCard = dashboard.getLowerRow().get(0);
        round.handleCardPick("a", lowerCard, false);
        round.handleTurnEnd("a");

        Card upperCard = dashboard.getUpperRow().get(0);
        round.handleCardPick("b", upperCard, true);
        round.handleTurnEnd("b");

        assertEquals(1, roundEnded.get());
    }

    @Test
    void tileAFoodActionIsAppliedAtPhase2Start() {
        List<Card> upper = new ArrayList<>();
        List<Card> lower = new ArrayList<>();
        upper.add(new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false));
        List<OfferCard> offers = List.of(
                new OfferCard(null, 3, 0, 0, 0), // A: +3 food
                new OfferCard(null, 0, 1, 1, 0)  // B
        );
        List<PositionCard> leaderboard = List.of(
                new PositionCard(3, 0, null),
                new PositionCard(0, -2, null)
        );
        Dashboard dashboard = new Dashboard(
                upper, lower, new OfferTrace(offers), leaderboard,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );
        Player a = new Player("a", Color.RED);
        Player b = new Player("b", Color.BLUE);
        a.setColor(Color.RED);
        b.setColor(Color.BLUE);
        dashboard.initializeTurnOrderTile(List.of(a, b));

        RoundController round = new RoundController(
                List.of(a, b),
                dashboard,
                new NoopDashBoardListener(),
                () -> { },
                new NoopPlayerListener()
        );

        OfferCard tileA = offers.get(0);
        OfferCard tileB = offers.get(1);
        round.handleTotemPlacement("a", tileA);
        round.handleTotemPlacement("b", tileB);

        assertEquals(3, a.getFood());
    }

    private static final class NoopPlayerListener implements PlayerListener {
        @Override public void onCharacterCardAdded(Player player, CharacterCard card) { }
        @Override public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) { }
        @Override public void onFoodChanged(Player player, int newFood) { }
        @Override public void onPrestigeChanged(Player player, int newPrestige) { }
        @Override public void onEndGameBuildingEffectComputed(Player player, BuildingCard building, int computedPrestige) { }
    }

    private static final class NoopDashBoardListener implements DashBoardListener {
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
        @Override public void onGameEnded(Map<Player, Integer> finalScores) { }
    }
}
