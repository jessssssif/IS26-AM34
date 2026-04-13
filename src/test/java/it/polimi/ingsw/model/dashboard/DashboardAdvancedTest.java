package it.polimi.ingsw.model.dashboard;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.controller.phases.PreparationController;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class DashboardAdvancedTest {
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
            p1.addBuildingCard(new it.polimi.ingsw.model.cards.buildings.TotemBonus(Era.I, it.polimi.ingsw.model.enums.CardType.BUILDING, it.polimi.ingsw.model.enums.BuildingName.TOTEM_BONUS, 2));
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
        
        dashboard.returnTotem(p1);
        assertTrue(dashboard.isOfferCardFree(oc));
    }
}
