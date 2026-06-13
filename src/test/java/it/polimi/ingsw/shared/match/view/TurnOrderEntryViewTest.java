package it.polimi.ingsw.shared.match.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Covers {@link TurnOrderEntryView} construction, accessors and record
 * equality/hashCode for one turn-order entry shown at match start.
 */
class TurnOrderEntryViewTest {

    @Test
    void constructorStoresAllFields() {
        TurnOrderEntryView entry = new TurnOrderEntryView(0, "Alice", "RED", 3);

        assertEquals(0, entry.position());
        assertEquals("Alice", entry.nickname());
        assertEquals("RED", entry.color());
        assertEquals(3, entry.food());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        TurnOrderEntryView a = new TurnOrderEntryView(0, "Alice", "RED", 3);
        TurnOrderEntryView b = new TurnOrderEntryView(0, "Alice", "RED", 3);

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentPositionAreNotEqual() {
        TurnOrderEntryView a = new TurnOrderEntryView(0, "Alice", "RED", 3);
        TurnOrderEntryView b = new TurnOrderEntryView(1, "Alice", "RED", 3);

        assertNotEquals(a, b);
    }
}
