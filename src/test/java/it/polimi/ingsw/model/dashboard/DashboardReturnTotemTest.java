package it.polimi.ingsw.model.dashboard;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.buildings.TotemBonus;
import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DashboardReturnTotemTest {

    private Dashboard dashboardWith(List<PositionCard> leaderboard) {
        OfferCard occupied = new OfferCard(Color.RED, 0, 0, 0, 0);
        OfferTrace trace = new OfferTrace(List.of(occupied));
        return new Dashboard(
                new ArrayList<>(), new ArrayList<>(), trace, leaderboard,
                new ArrayList<>(), new ArrayList<>(), null,
                new ArrayList<>(), new ArrayList<>(), Era.I
        );
    }

    @Test
    void firstSlotWithFoodBonusGrantsFood() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(3, 0, null));
        lb.add(new PositionCard(0, -2, null));
        Dashboard d = dashboardWith(lb);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        d.returnTotem(p);

        assertEquals(3, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    @Test
    void lastSlotWithFoodPaysOneFood() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(0, -2, null)); // only slot = last slot
        Dashboard d = dashboardWith(lb);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addFood(3);
        d.returnTotem(p);

        assertEquals(2, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    @Test
    void lastSlotWithNoFoodLosesTwoPrestige() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(0, -2, null));
        Dashboard d = dashboardWith(lb);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED); // food = 0
        d.returnTotem(p);

        assertEquals(0, p.getFood());
        assertEquals(-2, p.getPrestige());
    }

    @Test
    void slotWithNoFoodBonusAndNoMalusGrantsNothing() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(0, 0, null));
        Dashboard d = dashboardWith(lb);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addFood(2);
        d.returnTotem(p);

        assertEquals(2, p.getFood());
        assertEquals(0, p.getPrestige());
    }

    @Test
    void totemBonusBuildingAddsExtraFoodOnBonusSlot() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(2, 0, null)); // bonus slot
        Dashboard d = dashboardWith(lb);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addBuildingCard(new TotemBonus(CardType.BUILDING, Era.I, BuildingName.TOTEM_BONUS, 0));
        d.returnTotem(p);

        assertEquals(3, p.getFood()); // 2 slot bonus + 1 building
    }

    @Test
    void totemBonusBuildingHasNoEffectOnLastSlot() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(0, -2, null)); // last slot
        Dashboard d = dashboardWith(lb);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        p.addFood(1);
        p.addBuildingCard(new TotemBonus(CardType.BUILDING, Era.I, BuildingName.TOTEM_BONUS, 0));
        d.returnTotem(p);

        assertEquals(0, p.getFood()); // paid 1, no bonus
        assertEquals(0, p.getPrestige());
    }

    @Test
    void returnTotemRemovesColorFromOfferTrack() {
        List<PositionCard> lb = new ArrayList<>();
        lb.add(new PositionCard(0, 0, null));
        Dashboard d = dashboardWith(lb);

        Player p = new Player("p", Color.RED);
        p.setColor(Color.RED);
        // totem is on the offer track (occupied by RED in setUp)
        d.returnTotem(p);

        // After returning, offer track slot should be empty
        assertNull(d.getOfferTrace().getOfferCards().get(0).getColor());
    }
}
