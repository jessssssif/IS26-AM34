package it.polimi.ingsw.shared.protocol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests for {@link IdentityNormalizer} and the case-insensitive
 * behaviour of {@link RoomId}.
 */
class IdentityNormalizerTest {

    @Test
    void normalizeNicknameLowercasesAndTrims() {
        assertEquals("alice", IdentityNormalizer.normalizeNickname("Alice"));
        assertEquals("alice", IdentityNormalizer.normalizeNickname("ALICE"));
        assertEquals("alice", IdentityNormalizer.normalizeNickname("  Alice  "));
        assertEquals("alice", IdentityNormalizer.normalizeNickname("alice"));
    }

    @Test
    void normalizeRoomIdLowercasesAndTrims() {
        assertEquals("r-1", IdentityNormalizer.normalizeRoomId("R-1"));
        assertEquals("myroom", IdentityNormalizer.normalizeRoomId(" MyRoom "));
    }

    @Test
    void blankNicknameIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> IdentityNormalizer.normalizeNickname(""));
        assertThrows(IllegalArgumentException.class,
                () -> IdentityNormalizer.normalizeNickname("   "));
        assertThrows(IllegalArgumentException.class,
                () -> IdentityNormalizer.normalizeNickname(null));
    }

    @Test
    void normalizeOptionalNicknamePreservesNull() {
        assertNull(IdentityNormalizer.normalizeOptionalNickname(null));
        assertEquals("bob", IdentityNormalizer.normalizeOptionalNickname("Bob"));
    }

    @Test
    void roomIdEqualityIsCaseInsensitive() {
        // The canonical constructor normalises, so equals/hashCode (auto-generated
        // from the value field) match across casings.
        assertEquals(new RoomId("Room-1"), new RoomId("ROOM-1"));
        assertEquals(new RoomId("Room-1"), new RoomId("room-1"));
        assertEquals(new RoomId("Room-1").hashCode(), new RoomId("ROOM-1").hashCode());
    }

    @Test
    void distinctRoomIdsRemainDistinct() {
        assertNotEquals(new RoomId("room-1"), new RoomId("room-2"));
    }

    @Test
    void roomIdRejectsBlank() {
        assertThrows(IllegalArgumentException.class, () -> new RoomId(""));
        assertThrows(IllegalArgumentException.class, () -> new RoomId("   "));
    }

    @Test
    void actionFromWireIsCaseInsensitive() {
        assertEquals(Action.PICK_CARD, Action.fromWire("pick_card").orElseThrow());
        assertEquals(Action.PICK_CARD, Action.fromWire("Pick_Card").orElseThrow());
        assertEquals(Action.PICK_CARD, Action.fromWire("  PICK_CARD  ").orElseThrow());
    }
}
