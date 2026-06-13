package it.polimi.ingsw.shared.match.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Covers {@link OfferTileView} construction, accessors and record
 * equality/hashCode, including the free-vs-occupied tile states.
 */
class OfferTileViewTest {

    @Test
    void constructorStoresAllFieldsForFreeTile() {
        OfferTileView tile = new OfferTileView(0, "A", true, null, 2, 1, 1);

        assertEquals(0, tile.letterOrder());
        assertEquals("A", tile.letterLabel());
        assertTrue(tile.free());
        assertNull(tile.occupiedByColor());
        assertEquals(2, tile.picksFromUpper());
        assertEquals(1, tile.picksFromLower());
        assertEquals(1, tile.foodAction());
    }

    @Test
    void constructorStoresOccupiedTileWithColor() {
        OfferTileView tile = new OfferTileView(1, "B", false, "RED", 1, 0, 0);

        assertFalse(tile.free());
        assertEquals("RED", tile.occupiedByColor());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        OfferTileView a = new OfferTileView(2, "C", true, null, 1, 1, 0);
        OfferTileView b = new OfferTileView(2, "C", true, null, 1, 1, 0);

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentOccupationAreNotEqual() {
        OfferTileView a = new OfferTileView(2, "C", true, null, 1, 1, 0);
        OfferTileView b = new OfferTileView(2, "C", false, "BLUE", 1, 1, 0);

        assertNotEquals(a, b);
    }
}
