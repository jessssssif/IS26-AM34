package it.polimi.ingsw.shared.match.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Covers {@link EndGameScoreView} construction, accessors and record
 * equality/hashCode for a final per-player score entry.
 */
class EndGameScoreViewTest {

    @Test
    void constructorStoresNicknamePrestigeAndFood() {
        EndGameScoreView view = new EndGameScoreView("Alice", 42, 7);

        assertEquals("Alice", view.nickname());
        assertEquals(42, view.prestige());
        assertEquals(7, view.food());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        EndGameScoreView a = new EndGameScoreView("Bob", 10, 3);
        EndGameScoreView b = new EndGameScoreView("Bob", 10, 3);

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentPrestigeAreNotEqual() {
        EndGameScoreView a = new EndGameScoreView("Bob", 10, 3);
        EndGameScoreView b = new EndGameScoreView("Bob", 11, 3);

        assertNotEquals(a, b);
    }
}
