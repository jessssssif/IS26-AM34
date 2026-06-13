package it.polimi.ingsw.shared.lobby;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Covers {@link CreateRoomRequest}: construction, accessors and record
 * equality/hashCode for a room-creation request.
 */
class CreateRoomRequestTest {

    @Test
    void constructorStoresOwnerNicknameAndTargetPlayers() {
        CreateRoomRequest request = new CreateRoomRequest("Alice", 4);

        assertEquals("Alice", request.ownerNickname());
        assertEquals(4, request.targetPlayers());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        CreateRoomRequest a = new CreateRoomRequest("Alice", 4);
        CreateRoomRequest b = new CreateRoomRequest("Alice", 4);

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentTargetPlayersAreNotEqual() {
        CreateRoomRequest a = new CreateRoomRequest("Alice", 4);
        CreateRoomRequest b = new CreateRoomRequest("Alice", 3);

        assertNotEquals(a, b);
    }
}
