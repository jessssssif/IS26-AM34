package it.polimi.ingsw.shared.lobby;

import it.polimi.ingsw.shared.protocol.RoomId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Covers {@link JoinRoomRequest}: construction, accessors and record
 * equality/hashCode, including the {@link RoomId} normalisation it
 * inherits transitively.
 */
class JoinRoomRequestTest {

    @Test
    void constructorStoresNicknameAndRoomId() {
        JoinRoomRequest request = new JoinRoomRequest("Alice", new RoomId("room-1"));

        assertEquals("Alice", request.nickname());
        assertEquals(new RoomId("room-1"), request.roomId());
    }

    @Test
    void roomIdIsNormalizedThroughRoomIdCanonicalConstructor() {
        JoinRoomRequest request = new JoinRoomRequest("Alice", new RoomId("Room-1"));

        assertEquals("room-1", request.roomId().value());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        JoinRoomRequest a = new JoinRoomRequest("Alice", new RoomId("room-1"));
        JoinRoomRequest b = new JoinRoomRequest("Alice", new RoomId("room-1"));

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentRoomIdAreNotEqual() {
        JoinRoomRequest a = new JoinRoomRequest("Alice", new RoomId("room-1"));
        JoinRoomRequest b = new JoinRoomRequest("Alice", new RoomId("room-2"));

        assertNotEquals(a, b);
    }
}
