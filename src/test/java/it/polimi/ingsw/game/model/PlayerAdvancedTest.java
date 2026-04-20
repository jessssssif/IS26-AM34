package it.polimi.ingsw.game.model;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.Color;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class PlayerAdvancedTest {
    @Test
    public void testPlayerCanAfford() {
        Player p = new Player("test", Color.RED);
        BuildingCard bc = new BuildingCard(Era.I, CardType.BUILDING, BuildingName.RITUAL_SHIELD, 3);
        assertFalse(p.canAfford(bc));
        p.addFood(3);
        assertTrue(p.canAfford(bc));
    }
}
