package it.polimi.ingsw.game.model.enums;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class EraTest {
    @Test
    public void testEraMethods() {
        assertEquals(1, Era.I.toNumber());
        assertEquals(2, Era.II.toNumber());
        assertEquals(3, Era.III.toNumber());
        assertEquals(4, Era.X.toNumber());
        
        assertTrue(Era.II.requiresBuildingUpdate());
        assertTrue(Era.III.requiresBuildingUpdate());
        assertFalse(Era.I.requiresBuildingUpdate());
        assertFalse(Era.X.requiresBuildingUpdate());
        
        assertTrue(Era.I.isInitiallyVisible());
        assertFalse(Era.II.isInitiallyVisible());
    }
}
