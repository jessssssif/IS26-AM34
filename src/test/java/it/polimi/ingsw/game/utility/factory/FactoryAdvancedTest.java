package it.polimi.ingsw.game.utility.factory;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class FactoryAdvancedTest {
    @Test
    public void testFactoryNulls() {
        assertThrows(NullPointerException.class, () -> EventFactory.create(null, null, null));
        assertThrows(NullPointerException.class, () -> CharacterFactory.create(null, null, 0, null));
        assertThrows(NullPointerException.class, () -> BuildingFactory.create(null, null, null));
    }
}
