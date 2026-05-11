package it.polimi.ingsw.game.model.cards;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class BaseCharacterCardTest {
    @Test
    public void testBaseCharacterCardMethods() {
        // Anonymous subclass: CharacterCard has no abstract methods,
        // but it's used here purely to satisfy the "test the base
        // class" goal without depending on a real subclass.
        CharacterCard cc = new CharacterCard(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 0) { };

        assertTrue(cc.isCharacterCard());
        assertTrue(cc.isAvailableFor(2));
        assertEquals(0, cc.getEndGamePrestige(null));
        assertNull(cc.getIcon());
        assertEquals(0, cc.getStars());
        assertFalse(cc.isArtist());
        assertFalse(cc.isHunter());
        assertFalse(cc.isConstructor());
        assertFalse(cc.isPicker());
        assertFalse(cc.isShaman());
        assertFalse(cc.isInventor());
        assertEquals(CharacterType.ARTIST, cc.getCharacterType());
        assertEquals("ARTIST", cc.toString());
    }
}
