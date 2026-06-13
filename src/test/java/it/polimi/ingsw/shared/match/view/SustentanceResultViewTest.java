package it.polimi.ingsw.shared.match.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Covers {@link SustentanceResultView} construction, accessors and
 * record equality/hashCode for a per-player Sustentance resolution
 * outcome.
 */
class SustentanceResultViewTest {

    @Test
    void constructorStoresNicknameFoodPaidAndPrestigeLost() {
        SustentanceResultView view = new SustentanceResultView("Alice", 2, 1);

        assertEquals("Alice", view.nickname());
        assertEquals(2, view.foodPaid());
        assertEquals(1, view.prestigeLost());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        SustentanceResultView a = new SustentanceResultView("Alice", 2, 1);
        SustentanceResultView b = new SustentanceResultView("Alice", 2, 1);

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentPrestigeLostAreNotEqual() {
        SustentanceResultView a = new SustentanceResultView("Alice", 2, 1);
        SustentanceResultView b = new SustentanceResultView("Alice", 2, 0);

        assertNotEquals(a, b);
    }
}
