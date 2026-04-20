package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.model.enums.CardChoice;
import it.polimi.ingsw.game.model.enums.Color;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OfferCardTest {
    @Test
    void totalPicksSumsUpperAndLower() {
        OfferCard tile = new OfferCard(null, 0, 3, 2, 1); // 1 upper + 2 lower
        assertEquals(3, tile.getTotalPicks());
    }

    @Test
    void tileAHasZeroPicksAndThreeFoodAndNoChoice() {
        OfferCard tileA = new OfferCard(null, 3, 0, 0, 0);
        assertEquals(3, tileA.getFood());
        assertEquals(0, tileA.getTotalPicks());
        assertTrue(tileA.getChoice().isEmpty());
    }

    @Test
    void tileBHasOnlyLowerChoice() {
        OfferCard tileB = new OfferCard(null, 0, 1, 1, 0); // 1 lower
        List<CardChoice> choice = tileB.getChoice();
        assertTrue(choice.contains(CardChoice.DOWN));
        assertFalse(choice.contains(CardChoice.UP));
    }

    @Test
    void tileCHasOnlyUpperChoice() {
        OfferCard tileC = new OfferCard(null, 0, 2, 0, 1); // 1 upper
        List<CardChoice> choice = tileC.getChoice();
        assertTrue(choice.contains(CardChoice.UP));
        assertFalse(choice.contains(CardChoice.DOWN));
    }

    @Test
    void tileEHasBothChoices() {
        OfferCard tileE = new OfferCard(null, 0, 4, 1, 1); // 1 upper + 1 lower
        List<CardChoice> choice = tileE.getChoice();
        assertTrue(choice.contains(CardChoice.UP));
        assertTrue(choice.contains(CardChoice.DOWN));
    }

    @Test
    void setColorUpdatesColor() {
        OfferCard tile = new OfferCard(null, 0, 1, 0, 1);
        assertNull(tile.getColor());
        tile.setColor(Color.RED);
        assertEquals(Color.RED, tile.getColor());
    }

    @Test
    void letterOrderIsPreserved() {
        OfferCard tile = new OfferCard(null, 0, 4, 0, 1);
        assertEquals(4, tile.getLetterOrder());
    }
}
