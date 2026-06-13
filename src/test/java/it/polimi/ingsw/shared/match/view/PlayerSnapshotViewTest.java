package it.polimi.ingsw.shared.match.view;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Covers {@link PlayerSnapshotView} construction, accessors and record
 * equality/hashCode, including the embedded {@link CardView} lists for
 * characters and buildings used to rebuild a reconnecting client's model.
 */
class PlayerSnapshotViewTest {

    @Test
    void constructorStoresAllFieldsIncludingCardLists() {
        CardView hunter = new CardView("HUNTER", "CHARACTER", "I", null, null, Map.of("meal", "true"));
        CardView wall = new CardView("WALL", "BUILDING", "I", null, null, Map.of("cost", "2"));

        PlayerSnapshotView snapshot = new PlayerSnapshotView(
                "Alice", "RED", 4, 2, List.of(hunter), List.of(wall));

        assertEquals("Alice", snapshot.nickname());
        assertEquals("RED", snapshot.color());
        assertEquals(4, snapshot.food());
        assertEquals(2, snapshot.prestige());
        assertEquals(List.of(hunter), snapshot.characters());
        assertEquals(List.of(wall), snapshot.buildings());
    }

    @Test
    void constructorAllowsEmptyCardLists() {
        PlayerSnapshotView snapshot = new PlayerSnapshotView(
                "Bob", "BLUE", 0, 0, List.of(), List.of());

        assertTrue(snapshot.characters().isEmpty());
        assertTrue(snapshot.buildings().isEmpty());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        PlayerSnapshotView a = new PlayerSnapshotView("Alice", "RED", 4, 2, List.of(), List.of());
        PlayerSnapshotView b = new PlayerSnapshotView("Alice", "RED", 4, 2, List.of(), List.of());

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentColorAreNotEqual() {
        PlayerSnapshotView a = new PlayerSnapshotView("Alice", "RED", 4, 2, List.of(), List.of());
        PlayerSnapshotView b = new PlayerSnapshotView("Alice", "BLUE", 4, 2, List.of(), List.of());

        assertNotEquals(a, b);
    }
}
