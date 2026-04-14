package it.polimi.ingsw.model.cards.character;

import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.InventorIcon;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class InventorTest {
    @Test
    public void testInventorMethods() {
        Inventor i = new Inventor(Era.I, CardType.CHARACTER, CharacterType.INVENTOR, 0, InventorIcon.BREAD);
        assertEquals(InventorIcon.BREAD, i.getIcon());
        assertTrue(i.isInventor());
        assertFalse(i.isHunter());
    }
}
