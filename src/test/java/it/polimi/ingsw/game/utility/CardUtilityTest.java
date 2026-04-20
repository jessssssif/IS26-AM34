package it.polimi.ingsw.game.utility;

import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class CardUtilityTest {
    @Test
    public void testSortByEra() {
        Card era3 = new Hunter(Era.III, CardType.CHARACTER, CharacterType.HUNTER, 0, false);
        Card era1 = new Hunter(Era.I, CardType.CHARACTER, CharacterType.HUNTER, 0, false);
        Card era2 = new Hunter(Era.II, CardType.CHARACTER, CharacterType.HUNTER, 0, false);
        
        List<Card> list = Arrays.asList(era3, era1, era2);
        List<Card> sorted = CardUtility.sortByEra(list);
        
        assertEquals(Era.I, sorted.get(0).getEra());
        assertEquals(Era.II, sorted.get(1).getEra());
        assertEquals(Era.III, sorted.get(2).getEra());
    }

    @Test
    public void testConstructor() {
        assertNotNull(new CardUtility());
    }
}
