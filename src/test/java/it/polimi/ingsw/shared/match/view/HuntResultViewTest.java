package it.polimi.ingsw.shared.match.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Covers {@link HuntResultView} construction, accessors and record
 * equality/hashCode for a per-player Hunt resolution outcome.
 */
class HuntResultViewTest {

    @Test
    void constructorStoresNicknameFoodAndPrestige() {
        HuntResultView view = new HuntResultView("Alice", 4, 2);

        assertEquals("Alice", view.nickname());
        assertEquals(4, view.food());
        assertEquals(2, view.prestige());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        HuntResultView a = new HuntResultView("Alice", 4, 2);
        HuntResultView b = new HuntResultView("Alice", 4, 2);

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentNicknameAreNotEqual() {
        HuntResultView a = new HuntResultView("Alice", 4, 2);
        HuntResultView b = new HuntResultView("Bob", 4, 2);

        assertNotEquals(a, b);
    }
}
