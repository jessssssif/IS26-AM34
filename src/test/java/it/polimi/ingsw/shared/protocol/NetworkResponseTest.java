package it.polimi.ingsw.shared.protocol;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Covers {@link NetworkResponse}: construction, accessors, record
 * equality/hashCode, and the optional ({@code null}) {@code roomId} for
 * lobby-scoped events.
 */
class NetworkResponseTest {

    @Test
    void constructorStoresAllFields() {
        NetworkResponse event = new NetworkResponse(
                "YOUR_TURN", "Alice", new RoomId("room-1"), Map.of("food", 4));

        assertEquals("YOUR_TURN", event.eventType());
        assertEquals("Alice", event.recipientNickname());
        assertEquals(new RoomId("room-1"), event.roomId());
        assertEquals(Map.of("food", 4), event.payload());
    }

    @Test
    void constructorAllowsNullRoomIdForLobbyScopedEvents() {
        NetworkResponse event = new NetworkResponse("ROOM_LIST", "Alice", null, Map.of());

        assertNull(event.roomId());
    }

    @Test
    void recordsWithSameValuesAreEqual() {
        NetworkResponse a = new NetworkResponse("ROOM_CREATED", "Alice", new RoomId("room-1"), Map.of());
        NetworkResponse b = new NetworkResponse("ROOM_CREATED", "Alice", new RoomId("room-1"), Map.of());

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void recordsWithDifferentEventTypeAreNotEqual() {
        NetworkResponse a = new NetworkResponse("ROOM_CREATED", "Alice", new RoomId("room-1"), Map.of());
        NetworkResponse b = new NetworkResponse("ROOM_CLOSED", "Alice", new RoomId("room-1"), Map.of());

        assertNotEquals(a, b);
    }
}
