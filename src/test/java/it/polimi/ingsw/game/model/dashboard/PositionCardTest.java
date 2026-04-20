package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.model.enums.Color;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PositionCardTest {
    @Test
    void foodBonusGetterReturnsInitialValue() {
        PositionCard pc = new PositionCard(3, 0, null);
        assertEquals(3, pc.getFoodBonus());
    }

    @Test
    void malusGetterReturnsNegativeValue() {
        PositionCard pc = new PositionCard(0, -2, null);
        assertEquals(-2, pc.getMalus());
    }

    @Test
    void colorGetterReturnsInitialColor() {
        PositionCard pc = new PositionCard(0, 0, Color.RED);
        assertEquals(Color.RED, pc.getColor());
    }

    @Test
    void colorGetterReturnsNullWhenUnset() {
        PositionCard pc = new PositionCard(0, 0, null);
        assertNull(pc.getColor());
    }

    @Test
    void setColorUpdatesColor() {
        PositionCard pc = new PositionCard(0, 0, null);
        pc.setColor(Color.BLUE);
        assertEquals(Color.BLUE, pc.getColor());
    }

    @Test
    void setColorReturnsNewColor() {
        PositionCard pc = new PositionCard(0, 0, null);
        Color returned = pc.setColor(Color.YELLOW);
        assertEquals(Color.YELLOW, returned);
    }

    @Test
    void setColorToNullClearsSlot() {
        PositionCard pc = new PositionCard(0, 0, Color.RED);
        pc.setColor(null);
        assertNull(pc.getColor());
    }
}
