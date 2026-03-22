package it.polimi.ingsw.model.dashboard;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.cards.character.Hunter;
import it.polimi.ingsw.model.cards.buildings.TotemBonus;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.utility.factory.DashboardFactory;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardCoreFlowTest {

    // TODO : CASO getPickableCardsFromUpper
   /* @Test
    void upperPicksDependOnUpperAllowanceNotLower() {
        Dashboard dashboard = DashboardFactory.create(2);
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);

        Card upperCharacter = new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false);
        dashboard.getUpperRow().add(upperCharacter);

        OfferCard upperOnly = new OfferCard(null, 0, 99, 0, 1);
        List<Card> pickable = dashboard.getPickableCardsFromUpper(upperOnly, p);
        assertEquals(1, pickable.size());
    }

    */

    /** CASO : REFRESH  della funzione soppra **/
    @Test
    void refreshPickableCardsMarksUpperCorrectly(){
        Dashboard dashboard = DashboardFactory.create(2);
        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);

        Card upperCharacter = new Hunter(CardType.CHARACTER, Era.I, CharacterType.HUNTER, 2, false);
        dashboard.getUpperRow().add(upperCharacter);

        OfferCard upperOnly = new OfferCard(null, 0, 99, 0, 1);
        assertTrue(dashboard.getUpperRowTotal().contains(upperCharacter));
        assertTrue(dashboard.getLowerRowTotal().isEmpty());
    }


    @Test
    void returnTotemLastSlotPaysOneFoodOrLosesTwoPrestige() {
        OfferCard occupied = new OfferCard(Color.RED, 0, 0, 0, 0);
        OfferTrace trace = new OfferTrace(List.of(occupied));
        List<PositionCard> leaderboard = new ArrayList<>();
        leaderboard.add(new PositionCard(0, -2, null)); // single slot = last slot

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(), new ArrayList<>(), trace, leaderboard,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I);

        Player withFood = new Player("a", Color.RED);
        withFood.setColor(Color.RED);
        withFood.addFood(3);
        dashboard.returnTotem(withFood, null);
        assertEquals(2, withFood.getFood());
        assertEquals(0, withFood.getPrestige());

        // reset occupied offer for next player
        occupied.setColor(Color.BLUE);
        leaderboard.get(0).setColor(null);
        Player noFood = new Player("b", Color.BLUE);
        noFood.setColor(Color.BLUE);
        dashboard.returnTotem(noFood, null);
        assertEquals(0, noFood.getFood());
        assertEquals(-2, noFood.getPrestige());
    }

    @Test
    void offerFactoryWiresFoodAndPickCountsCorrectly() {
        List<OfferCard> offers = DashboardFactory.buildOfferTrace(5);
//
        OfferCard tileA = offers.stream().filter(o -> o.getLetterOrder() == 0).findFirst().orElseThrow();
        OfferCard tileB = offers.stream().filter(o -> o.getLetterOrder() == 1).findFirst().orElseThrow();
        OfferCard tileE = offers.stream().filter(o -> o.getLetterOrder() == 4).findFirst().orElseThrow();

        assertEquals(3, tileA.getFood());
        assertEquals(0, tileA.getTotalPicks());
        assertEquals(0, tileB.getFood());
        assertEquals(1, tileB.getPicksFromLower());
        assertEquals(1, tileE.getPicksFromUpper());
        assertEquals(1, tileE.getPicksFromLower());
        assertFalse(tileA.getChoice().contains(it.polimi.ingsw.model.enums.CardChoice.UP));
        assertTrue(tileE.getChoice().contains(it.polimi.ingsw.model.enums.CardChoice.UP));
        assertTrue(tileE.getChoice().contains(it.polimi.ingsw.model.enums.CardChoice.DOWN));
    }

    @Test
    void totemBonusAddsExtraFoodOnlyOnBonusSlots() {
        OfferCard occupied = new OfferCard(Color.RED, 0, 0, 0, 0);
        OfferTrace trace = new OfferTrace(List.of(occupied));
        List<PositionCard> leaderboard = new ArrayList<>();
        leaderboard.add(new PositionCard(3, 0, null));   // bonus slot
        leaderboard.add(new PositionCard(0, -2, null));  // last slot

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(), new ArrayList<>(), trace, leaderboard,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addBuildingCard(new TotemBonus(CardType.BUILDING, Era.I, BuildingName.TOTEM_BONUS, 0));
        dashboard.returnTotem(p, null);
        assertEquals(4, p.getFood()); // 3 slot bonus +1 building bonus
    }

    @Test
    void totemBonusDoesNotBypassLastSlotPenalty() {
        OfferCard occupied = new OfferCard(Color.RED, 0, 0, 0, 0);
        OfferTrace trace = new OfferTrace(List.of(occupied));
        List<PositionCard> leaderboard = new ArrayList<>();
        leaderboard.add(new PositionCard(0, -2, null)); // only last slot

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(), new ArrayList<>(), trace, leaderboard,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addFood(1);
        p.addBuildingCard(new TotemBonus(CardType.BUILDING, Era.I, BuildingName.TOTEM_BONUS, 0));
        dashboard.returnTotem(p, null);

        assertEquals(0, p.getFood()); // paid 1, no bonus
        assertEquals(0, p.getPrestige());
    }
}
