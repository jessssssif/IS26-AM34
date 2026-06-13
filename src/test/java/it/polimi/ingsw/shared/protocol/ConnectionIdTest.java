package it.polimi.ingsw.shared.protocol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Covers {@link ConnectionId}: construction, accessor, record
 * equality/hashCode, and that (unlike {@link RoomId}) no normalisation
 * is applied to the raw value.
 */
class ConnectionIdTest {

    @Test
    void constructorStoresValueVerbatimWithoutNormalisation() {
        ConnectionId id = new ConnectionId("Conn-123");

        assertEquals("Conn-123", id.value());
    }

    @Test
    void connectionIdsWithSameValueAreEqual() {
        ConnectionId a = new ConnectionId("conn-1");
        ConnectionId b = new ConnectionId("conn-1");

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void connectionIdsThatDifferOnlyByCaseAreNotEqual() {
        ConnectionId a = new ConnectionId("Conn-1");
        ConnectionId b = new ConnectionId("conn-1");

        assertNotEquals(a, b);
    }

    @Test
    void constructorAllowsNullValue() {
        ConnectionId id = new ConnectionId(null);

        assertNull(id.value());
    }
}
