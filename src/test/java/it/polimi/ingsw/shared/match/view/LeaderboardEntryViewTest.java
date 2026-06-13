package it.polimi.ingsw.shared.match.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Covers {@link LeaderboardEntryView} construction, accessors and record
 * equality/hashCode for one all-time leaderboard row.
 */
class LeaderboardEntryViewTest {

    @Test
    void constructorStoresAllFields() {
        LeaderboardEntryView view = new LeaderboardEntryView(1, "Alice", 50, 10, "2026-06-01");

        assertEquals(1, view.rank());
        assertEquals("Alice", view.nickname());
        assertEquals(50, view.prestige());
        assertEquals(10, view.food());
        assertEquals("2026-06-01", view.gameDate());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        LeaderboardEntryView a = new LeaderboardEntryView(2, "Bob", 30, 5, "2026-06-02");
        LeaderboardEntryView b = new LeaderboardEntryView(2, "Bob", 30, 5, "2026-06-02");

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentRankAreNotEqual() {
        LeaderboardEntryView a = new LeaderboardEntryView(1, "Alice", 50, 10, "2026-06-01");
        LeaderboardEntryView b = new LeaderboardEntryView(2, "Alice", 50, 10, "2026-06-01");

        assertNotEquals(a, b);
    }
}
