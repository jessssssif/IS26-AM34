package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.model.listener.DashBoardListener;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.buildings.TotemBonus;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * Test class for verifying the correct behavior of {@link Dashboard#returnTotem(Player)}.
 * It checks:
 *  <li>Bonus and malus application when a totem is returned to leaderboard slots.</li>
 *  <li>Interaction with player resources (food, prestige).</li>
 *  <li>Effects of TotemBonus building cards.</li>
 *  <li>Correct removal of the player's color from the offer track.</li>
 */



class DashboardReturnTotemTest {
    private Dashboard dashboardWith(List<PositionCard> leaderboard) {
        OfferCard occupied = new OfferCard(Color.RED, 0, 0, 0, 0);
        OfferTrace trace = new OfferTrace(List.of(occupied));
        return new Dashboard(
                new ArrayList<>(), new ArrayList<>(), trace, leaderboard,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I);
    }


    /**
     * Ensures that returning a totem to the first slot with a food bonus
     * grants the player the correct amount of food and no prestige loss.
     */

    @Test
    void firstSlotWithFoodBonusGrantsFood() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(3, 0, null));
        lb.add(new PositionCard(0, -2, null));
        Dashboard d = dashboardWith(lb);

        DashBoardListener listener = mock(DashBoardListener.class);
        d.addListener(listener);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        d.returnTotem(p);

        assertEquals(3, p.getFood());
        assertEquals(0, p.getPrestige());

        verify(listener).onTotemReturned(p, 0, 3);
    }


    /**
     * Ensures that returning a totem to the last slot with a food malus
     * reduces the player's food by one if they have enough food.
     */

    @Test
    void lastSlotWithFoodPaysOneFood() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(0, -2, null));
        Dashboard d = dashboardWith(lb);

        DashBoardListener listener = mock(DashBoardListener.class);
        d.addListener(listener);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addFood(3);
        d.returnTotem(p);

        assertEquals(2, p.getFood());
        assertEquals(0, p.getPrestige());

        verify(listener).onTotemReturned(p, 0, -1);
    }


    /**
     * Ensures that returning a totem to the last slot with a food malus
     * reduces the player's prestige by two if they have no food.
     */

    @Test
    void lastSlotWithNoFoodLosesTwoPrestige() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(0, -2, null));
        Dashboard d = dashboardWith(lb);

        DashBoardListener listener = mock(DashBoardListener.class);
        d.addListener(listener);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        d.returnTotem(p);

        assertEquals(0, p.getFood());
        assertEquals(-2, p.getPrestige());

        verify(listener).onLastPositionPenalty(p);
    }


    /**
     * Ensures that returning a totem to a slot with no bonus or malus
     * does not modify the player's food or prestige.
     */

    @Test
    void slotWithNoFoodBonusAndNoMalusGrantsNothing() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(0, 0, null));
        Dashboard d = dashboardWith(lb);

        DashBoardListener listener = mock(DashBoardListener.class);
        d.addListener(listener);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addFood(2);
        d.returnTotem(p);

        assertEquals(2, p.getFood());
        assertEquals(0, p.getPrestige());

        verify(listener).onTotemReturned(p, 0, 0);
    }


    /**
     * Ensures that having a TotemBonus building card grants additional food
     * when returning a totem to a slot with a food bonus.
     */

    @Test
    void totemBonusBuildingAddsExtraFoodOnBonusSlot() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(2, 0, null));
        Dashboard d = dashboardWith(lb);

        DashBoardListener listener = mock(DashBoardListener.class);
        d.addListener(listener);


        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addBuildingCard(new TotemBonus(Era.I, CardType.BUILDING, BuildingCardType.TOTEM_BONUS, 0));
        d.returnTotem(p);

        assertEquals(3, p.getFood()); // 2 slot bonus + 1 building

        verify(listener).onTotemReturned(p, 0, 2);
    }

    /**
     * Ensures that a TotemBonus building card does not apply its bonus
     * when returning a totem to a slot with a food malus.
     */


    @Test
    void totemBonusBuildingHasNoEffectOnLastSlot() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(0, -2, null));
        Dashboard d = dashboardWith(lb);

        DashBoardListener listener = mock(DashBoardListener.class);
        d.addListener(listener);


        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addFood(1);
        p.addBuildingCard(new TotemBonus(Era.I, CardType.BUILDING, BuildingCardType.TOTEM_BONUS, 0));
        d.returnTotem(p);

        assertEquals(0, p.getFood());
        assertEquals(0, p.getPrestige());

        verify(listener).onTotemReturned(p, 0, -1);
    }

    /**
     * Ensures that a TotemBonus building card has no effect when the
     * totem lands on a neutral slot (no food bonus, no penalty).
     * Closes the 3-case matrix: bonus slot, penalty slot, neutral slot.
     */
    @Test
    void totemBonusBuildingHasNoEffectOnNeutralSlot() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(0, 0, null));
        Dashboard d = dashboardWith(lb);

        DashBoardListener listener = mock(DashBoardListener.class);
        d.addListener(listener);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addBuildingCard(new TotemBonus(Era.I, CardType.BUILDING, BuildingCardType.TOTEM_BONUS, 0));
        d.returnTotem(p);

        assertEquals(0, p.getFood());
        assertEquals(0, p.getPrestige());

        verify(listener).onTotemReturned(p, 0, 0);
    }

    /**
     * Ensures that returning a totem removes the player's color from the offer track.
     */

    @Test
    void returnTotemRemovesColorFromOfferTrack() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(0, 0, null));
        Dashboard d = dashboardWith(lb);

        DashBoardListener listener = mock(DashBoardListener.class);
        d.addListener(listener);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        d.returnTotem(p);

        assertNull(d.getOfferTrace().getOfferCards().get(0).getColor());

        verify(listener).onTotemReturned(p, 0, 0);


    }
}
