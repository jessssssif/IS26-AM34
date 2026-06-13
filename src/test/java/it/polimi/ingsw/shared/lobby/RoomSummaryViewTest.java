package it.polimi.ingsw.shared.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Covers {@link RoomSummaryView}: construction, accessors and record
 * equality/hashCode for a lobby-facing room summary, including the
 * embedded {@link RoomPlayerView} list and {@link RoomState}.
 */
class RoomSummaryViewTest {

    @Test
    void constructorStoresAllFields() {
        RoomPlayerView player = new RoomPlayerView("Alice", true, false);
        RoomSummaryView view = new RoomSummaryView(
                new RoomId("room-1"), "Alice", 4, 1, 2, RoomState.OPEN, List.of(player));

        assertEquals(new RoomId("room-1"), view.roomId());
        assertEquals("Alice", view.ownerNickname());
        assertEquals(4, view.targetPlayers());
        assertEquals(1, view.connectedPlayers());
        assertEquals(2, view.minimumPlayersToStart());
        assertEquals(RoomState.OPEN, view.state());
        assertEquals(List.of(player), view.players());
    }

    @Test
    void constructorAllowsEmptyPlayerList() {
        RoomSummaryView view = new RoomSummaryView(
                new RoomId("room-1"), "Alice", 4, 0, 2, RoomState.OPEN, List.of());

        assertTrue(view.players().isEmpty());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        RoomSummaryView a = new RoomSummaryView(new RoomId("room-1"), "Alice", 4, 1, 2, RoomState.OPEN, List.of());
        RoomSummaryView b = new RoomSummaryView(new RoomId("room-1"), "Alice", 4, 1, 2, RoomState.OPEN, List.of());

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentStateAreNotEqual() {
        RoomSummaryView a = new RoomSummaryView(new RoomId("room-1"), "Alice", 4, 1, 2, RoomState.OPEN, List.of());
        RoomSummaryView b = new RoomSummaryView(new RoomId("room-1"), "Alice", 4, 1, 2, RoomState.IN_GAME, List.of());

        assertNotEquals(a, b);
    }
}
