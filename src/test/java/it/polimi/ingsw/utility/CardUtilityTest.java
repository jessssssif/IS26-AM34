package it.polimi.ingsw.utility;

import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.cards.character.Hunter;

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
}
