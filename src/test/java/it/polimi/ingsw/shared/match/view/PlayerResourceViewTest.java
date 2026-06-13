package it.polimi.ingsw.shared.match.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Covers {@link PlayerResourceView} construction, accessors and record
 * equality/hashCode for the minimal player resource snapshot.
 */
class PlayerResourceViewTest {

    @Test
    void constructorStoresNicknameFoodAndPrestige() {
        PlayerResourceView view = new PlayerResourceView("Alice", 3, 0);

        assertEquals("Alice", view.nickname());
        assertEquals(3, view.food());
        assertEquals(0, view.prestige());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        PlayerResourceView a = new PlayerResourceView("Alice", 3, 0);
        PlayerResourceView b = new PlayerResourceView("Alice", 3, 0);

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentFoodAreNotEqual() {
        PlayerResourceView a = new PlayerResourceView("Alice", 3, 0);
        PlayerResourceView b = new PlayerResourceView("Alice", 4, 0);

        assertNotEquals(a, b);
    }
}
