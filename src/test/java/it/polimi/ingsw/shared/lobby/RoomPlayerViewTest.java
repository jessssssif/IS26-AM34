package it.polimi.ingsw.shared.lobby;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Covers {@link RoomPlayerView}: construction, accessors and record
 * equality/hashCode for a lobby-facing room member snapshot, including
 * the independent {@code host}/{@code ready} flag combinations.
 */
class RoomPlayerViewTest {

    @Test
    void constructorStoresNicknameHostAndReadyFlags() {
        RoomPlayerView view = new RoomPlayerView("Alice", true, false);

        assertEquals("Alice", view.nickname());
        assertTrue(view.host());
        assertFalse(view.ready());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        RoomPlayerView a = new RoomPlayerView("Alice", true, false);
        RoomPlayerView b = new RoomPlayerView("Alice", true, false);

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentReadyFlagAreNotEqual() {
        RoomPlayerView a = new RoomPlayerView("Alice", true, false);
        RoomPlayerView b = new RoomPlayerView("Alice", true, true);

        assertNotEquals(a, b);
    }
}
