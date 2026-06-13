package it.polimi.ingsw.shared.protocol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Covers {@link RoomId}: canonical-constructor normalisation (case
 * folding via {@link IdentityNormalizer#normalizeRoomId(String)}),
 * case-insensitive equality, the {@link RoomId#fromString(String)}
 * Jackson delegate factory, and rejection of null/blank values.
 */
class RoomIdTest {

    @Test
    void canonicalConstructorLowercasesValue() {
        RoomId id = new RoomId("Room-7");

        assertEquals("room-7", id.value());
    }

    @Test
    void canonicalConstructorTrimsWhitespace() {
        RoomId id = new RoomId("  room-1  ");

        assertEquals("room-1", id.value());
    }

    @Test
    void roomIdsThatDifferOnlyByCaseAreEqual() {
        RoomId a = new RoomId("Room-1");
        RoomId b = new RoomId("room-1");

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void fromStringDelegateProducesEquivalentNormalizedRoomId() {
        RoomId viaConstructor = new RoomId("Room-7");
        RoomId viaFactory = RoomId.fromString("Room-7");

        assertEquals(viaConstructor, viaFactory);
        assertEquals("room-7", viaFactory.value());
    }

    @Test
    void constructorThrowsOnNullValue() {
        assertThrows(IllegalArgumentException.class, () -> new RoomId(null));
    }

    @Test
    void constructorThrowsOnBlankValue() {
        assertThrows(IllegalArgumentException.class, () -> new RoomId("   "));
    }
}
