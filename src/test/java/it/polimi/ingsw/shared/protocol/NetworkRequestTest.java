package it.polimi.ingsw.shared.protocol;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Covers {@link NetworkRequest}: construction, accessors, record
 * equality/hashCode, and the optional ({@code null}) {@code roomId} for
 * lobby-scoped requests (e.g. {@code CREATE_ROOM}).
 */
class NetworkRequestTest {

    @Test
    void constructorStoresAllFields() {
        NetworkRequest request = new NetworkRequest(
                "MARK_READY", "Alice", new RoomId("room-1"), Map.of("ready", true));

        assertEquals("MARK_READY", request.action());
        assertEquals("Alice", request.nickname());
        assertEquals(new RoomId("room-1"), request.roomId());
        assertEquals(Map.of("ready", true), request.payload());
    }

    @Test
    void constructorAllowsNullRoomIdForLobbyScopedRequests() {
        NetworkRequest request = new NetworkRequest("CREATE_ROOM", "Alice", null, Map.of("targetPlayers", 3));

        assertNull(request.roomId());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        NetworkRequest a = new NetworkRequest("END_TURN", "Alice", new RoomId("room-1"), Map.of());
        NetworkRequest b = new NetworkRequest("END_TURN", "Alice", new RoomId("room-1"), Map.of());

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentNicknameAreNotEqual() {
        NetworkRequest a = new NetworkRequest("END_TURN", "Alice", new RoomId("room-1"), Map.of());
        NetworkRequest b = new NetworkRequest("END_TURN", "Bob", new RoomId("room-1"), Map.of());

        assertNotEquals(a, b);
    }
}
