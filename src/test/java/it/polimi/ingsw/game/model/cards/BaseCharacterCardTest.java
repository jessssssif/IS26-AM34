package it.polimi.ingsw.game.model.cards;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class BaseCharacterCardTest {
    @Test
    public void testBaseCharacterCardMethods() {
        CharacterCard cc = new CharacterCard(Era.I, CardType.CHARACTER, CharacterType.ARTIST, 0) {
            @Override
            public boolean isPickable(Player player) { return true; }
        };
        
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
