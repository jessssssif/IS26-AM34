package it.polimi.ingsw.shared.lobby;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Covers {@link RoomState}: the three expected constants and the
 * standard enum {@code valueOf}/{@code values} contract.
 */
class RoomStateTest {

    @Test
    void valuesContainsExactlyOpenInGameAndClosedInDeclarationOrder() {
        assertArrayEquals(
                new RoomState[] { RoomState.OPEN, RoomState.IN_GAME, RoomState.CLOSED },
                RoomState.values());
    }

    @Test
    void valueOfResolvesEachConstantByName() {
        assertEquals(RoomState.OPEN, RoomState.valueOf("OPEN"));
        assertEquals(RoomState.IN_GAME, RoomState.valueOf("IN_GAME"));
        assertEquals(RoomState.CLOSED, RoomState.valueOf("CLOSED"));
    }
}
