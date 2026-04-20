package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.InventorIcon;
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
