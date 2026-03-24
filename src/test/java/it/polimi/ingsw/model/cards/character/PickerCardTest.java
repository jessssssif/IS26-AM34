package it.polimi.ingsw.model.cards.character;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PickerCardTest {

    @Test
    void discountOnFeedEventIsThree() {
        Picker p = new Picker(CardType.CHARACTER, Era.I, CharacterType.PICKER, 2, 3);
        assertEquals(3, p.getDiscountOnFeedEvent());
    }

    @Test
    void pickerIsAlwaysPickableAtNoCost() {
        Player pl = new Player("p", Color.RED);
        Picker p = new Picker(CardType.CHARACTER, Era.I, CharacterType.PICKER, 2, 3);
        assertTrue(p.isPickable(pl));
    }

    @Test
    void pickerCountedCorrectlyInTribe() {
        Player pl = new Player("p", Color.RED);
        pl.addCharacterCard(new Picker(CardType.CHARACTER, Era.I, CharacterType.PICKER, 2, 3));
        pl.addCharacterCard(new Picker(CardType.CHARACTER, Era.II, CharacterType.PICKER, 2, 3));
        assertEquals(2, pl.countCharactersByType(CharacterType.PICKER));
    }

    @Test
    void pickerGivesNoDiscountOnBuildingPurchase() {
        // Pickers only discount Sustentance — not building purchases
        Picker p = new Picker(CardType.CHARACTER, Era.I, CharacterType.PICKER, 2, 3);
        assertEquals(0, p.givesDiscountOnBuildingPurchase());
    }

    @Test
    void pickerEndGamePrestigeIsZero() {
        Player pl = new Player("p", Color.RED);
        Picker p = new Picker(CardType.CHARACTER, Era.I, CharacterType.PICKER, 2, 3);
        assertEquals(0, p.getEndGamePrestige(pl));
    }
}
