package it.polimi.ingsw.shared.match.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Covers {@link PaintingsChangeView} construction, accessors and record
 * equality/hashCode, including both penalty (negative) and gain
 * (positive) prestige deltas.
 */
class PaintingsChangeViewTest {

    @Test
    void constructorStoresNicknameAndPositiveDelta() {
        PaintingsChangeView view = new PaintingsChangeView("Alice", 6);

        assertEquals("Alice", view.nickname());
        assertEquals(6, view.prestigeDelta());
    }

    @Test
    void constructorStoresNegativeDeltaForPenalty() {
        PaintingsChangeView view = new PaintingsChangeView("Bob", -4);

        assertEquals(-4, view.prestigeDelta());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        PaintingsChangeView a = new PaintingsChangeView("Alice", 6);
        PaintingsChangeView b = new PaintingsChangeView("Alice", 6);

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentDeltaAreNotEqual() {
        PaintingsChangeView a = new PaintingsChangeView("Alice", 6);
        PaintingsChangeView b = new PaintingsChangeView("Alice", -6);

        assertNotEquals(a, b);
    }
}
