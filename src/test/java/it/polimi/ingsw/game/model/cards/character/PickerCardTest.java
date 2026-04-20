package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PickerCardTest {
    @Test
    void discountOnFeedEventIsThree() {
        Picker p = new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3);
        assertEquals(3, p.getDiscountOnFeedEvent());
    }

    @Test
    void pickerIsAlwaysPickableAtNoCost() {
        Player pl = new Player("p", Color.RED);
        Picker p = new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3);
        assertTrue(p.isPickable(pl));
    }

    @Test
    void pickerCountedCorrectlyInTribe() {
        Player pl = new Player("p", Color.RED);
        pl.addCharacterCard(new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3));
        pl.addCharacterCard(new Picker(Era.II, CardType.CHARACTER, CharacterType.PICKER, 2, 3));
        assertEquals(2, Picker.countIn(pl.getCharacterDeque()));
    }

    @Test
    void pickerGivesNoDiscountOnBuildingPurchase() {
        // Pickers only discount Sustentance — not building purchases
        Picker p = new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3);
        assertEquals(0, p.givesDiscountOnBuildingPurchase());
    }

    @Test
    void pickerEndGamePrestigeIsZero() {
        Player pl = new Player("p", Color.RED);
        Picker p = new Picker(Era.I, CardType.CHARACTER, CharacterType.PICKER, 2, 3);
        assertEquals(0, p.getEndGamePrestige(pl));
    }
}
