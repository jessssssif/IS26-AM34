package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.*;
import it.polimi.ingsw.game.controller.phases.PreparationController;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.cards.buildings.RitualShield;
import it.polimi.ingsw.game.model.cards.events.Hunt;
import it.polimi.ingsw.game.model.cards.character.Constructor;
import org.junit.jupiter.api.Test;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class DashboardAdvancedTest {
    private static DashBoardListener noOpListener() {
        return new DashBoardListener() {
            @Override
            public void onTotemPlaced(Player player, OfferCard offerCard) {}

            @Override
            public void onTotemReturned(Player player, int positionInOrderTile, int foodBonus) {}

            @Override
            public void onLastPositionPenalty(Player player) {}

            @Override
            public void onCardRemovedFromUpper(Card card) {}

            @Override
            public void onCardRemovedFromLower(Card card) {}

            @Override
            public void onUpperRowMovedToLower(List<Card> movedCards) {}

            @Override
            public void onLowerRowDiscarded(List<Card> discardedCards) {}

            @Override
            public void onUpperRowRefilled(List<Card> newCards) {}

            @Override
            public void onLowerRowRefilled(List<Card> newCards) {}

            @Override
            public void onRefreshPickableCard(List<Card> upperCards, List<Card> lowerCards) {}

            @Override
            public void onHuntResolved(Map<Player, Integer> foodGained, Map<Player, Integer> prestigeGained) {}

            @Override
            public void onRitualResolved(List<Player> winners, List<Player> losers, int gainPrestige, int losePrestige) {}

            @Override
            public void onPaintingsResolved(Map<Player, Integer> prestigeChanged) {}

            @Override
            public void onSustentanceResolved(HashMap<Player, Integer> foodPaid, HashMap<Player, Integer> prestigeLost) {}

            @Override
            public void onNewEraStarted(Era newEra, List<it.polimi.ingsw.game.model.cards.BuildingCard> newEraBuildings) {}

            @Override
            public void onGameEnded(Map<Player, Integer> finalScores) {}
        };
    }

    @Test
    public void testTotemBonusAndPenalty() {
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dashboard = setup.dashboard;
        Player p1 = setup.players.get(0);
        Player p2 = setup.players.get(1);
        p1.setColor(Color.RED);
        p2.setColor(Color.BLUE);
        
        // Slot with bonus
        PositionCard slotWithBonus = dashboard.getLeaderboard().stream().filter(s -> s.getFoodBonus() > 0).findFirst().orElse(null);
        if (slotWithBonus != null) {
            p1.addBuildingCard(new it.polimi.ingsw.game.model.cards.buildings.TotemBonus(Era.I, it.polimi.ingsw.game.model.enums.CardType.BUILDING, it.polimi.ingsw.game.model.enums.BuildingName.TOTEM_BONUS, 2));
            dashboard.placeTotem(p1, dashboard.getOfferTrace().getOfferCards().get(0));
            dashboard.returnTotem(p1); 
        }
        
        // Penalty slot (last slot)
        p2.removeFood(p2.getFood()); // ensure 0 food
        // Place p1 again to fill first slot
        dashboard.placeTotem(p1, dashboard.getOfferTrace().getOfferCards().get(0));
        dashboard.returnTotem(p1);
        
        // Now p2 should go to second slot (last one in 2-player)
        dashboard.placeTotem(p2, dashboard.getOfferTrace().getOfferCards().get(1));
        dashboard.returnTotem(p2);
        // p2 should have lost 2 PP because they had 0 food
        assertEquals(-2, p2.getPrestige());
    }

    @Test
    public void testPenaltyWithFood() {
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dashboard = setup.dashboard;
        Player p1 = setup.players.get(0);
        Player p2 = setup.players.get(1);
        p1.setColor(Color.RED);
        p2.setColor(Color.BLUE);
        p2.addFood(5);

        // Fill slot 0
        dashboard.placeTotem(p1, dashboard.getOfferTrace().getOfferCards().get(0));
        dashboard.returnTotem(p1);

        // p2 to slot 1 (penalty)
        dashboard.placeTotem(p2, dashboard.getOfferTrace().getOfferCards().get(1));
        dashboard.returnTotem(p2);
        assertEquals(4, p2.getFood()); // paid 1 food instead of losing PP
    }

    @Test
    public void testDashboardMethods() {
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dashboard = setup.dashboard;
        Player p1 = setup.players.get(0);
        p1.setColor(Color.RED);
        
        assertNull(dashboard.getOfferCardForPlayer(p1));
        
        OfferCard oc = dashboard.getOfferTrace().getOfferCards().get(0);
        dashboard.placeTotem(p1, oc);
        assertEquals(oc, dashboard.getOfferCardForPlayer(p1));
        assertFalse(dashboard.isOfferCardFree(oc));
        
        // place on occupied
        dashboard.placeTotem(setup.players.get(1), oc);
        
        dashboard.returnTotem(p1);
        assertTrue(dashboard.isOfferCardFree(oc));
    }

    @Test
    public void testRemoveCardPickability() {
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dashboard = setup.dashboard;
        Player p1 = setup.players.get(0);
        p1.setColor(Color.RED);
        
        OfferCard oc = dashboard.getOfferTrace().getOfferCards().get(0);
        dashboard.placeTotem(p1, oc);
        
        Card building = new RitualShield(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 0);
        Card character = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false);
        Card constructor = new Constructor(Era.I, CardType.CHARACTER, CharacterType.CONSTRUCTOR, 2, 1, 1);
        
        dashboard.getUpperRow().add(character);
        dashboard.getUpperBuildingCard().add((it.polimi.ingsw.game.model.cards.BuildingCard) building);
        dashboard.getLowerRow().add(constructor);
        
        // Remove building (affectsPickability = true)
        dashboard.removeCard(building, p1, true);
        // Remove constructor (affectsPickability = true)
        dashboard.removeCard(constructor, p1, false);
        // Remove simple character (affectsPickability = false)
        dashboard.removeCard(character, p1, true);
    }

    @Test
    public void testEraAndDecks() {
        Dashboard dashboard = new Dashboard(new ArrayList<>(), new ArrayList<>(), new OfferTrace(new ArrayList<>()), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), null, new ArrayList<>(), new ArrayList<>(), Era.I);
        
        Map<Era, List<it.polimi.ingsw.game.model.cards.BuildingCard>> decks = new HashMap<>();
        decks.put(Era.I, List.of(new RitualShield(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 0)));
        dashboard.setBuildingDecks(decks);
        assertEquals(1, dashboard.getUpperBuildingCard().size());
        
        dashboard.getUpperRow().add(new Hunt(Era.II, CardType.EVENT, EventCardType.HUNT, 0));
        assertEquals(Era.II, dashboard.getCurrentEra());
        
        dashboard.checkAndHandleNewEra();
        assertEquals(Era.II, dashboard.getCurrentEra());
    }

    @Test
    public void testRefillLowerRowWithEvents() {
        int playerCount = 2;
        PreparationController prep = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        Dashboard dashboard = setup.dashboard;
        
        dashboard.getDeque().clear();
        dashboard.getLowerRow().clear();
        dashboard.getDeque().add(new Hunt(Era.I, CardType.EVENT, EventCardType.HUNT, 0));
        dashboard.getDeque().add(new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 2, false));
        
        // refillLowerRow will pull Hunt (isEventCard=true) -> goes to upperRow
        // then pulls Hunter -> goes to lowerRow
        dashboard.refillLowerRow(1);
        assertTrue(dashboard.getUpperRow().stream().anyMatch(Card::isEventCard));
        assertTrue(dashboard.getLowerRow().stream().anyMatch(c -> !c.isEventCard()));
    }

    @Test
    public void testGetListenerReturnsCurrentListener() {
        Dashboard dashboard = new Dashboard(
                new ArrayList<>(), new ArrayList<>(),
                new OfferTrace(new ArrayList<>()),
                new ArrayList<>(), new ArrayList<>(), new ArrayList<>(),
                null, new ArrayList<>(), new ArrayList<>(), Era.I
        );
        assertNull(dashboard.getListener());

        DashBoardListener listener = noOpListener();
        dashboard.setListener(listener);
        assertSame(listener, dashboard.getListener());
    }
}
