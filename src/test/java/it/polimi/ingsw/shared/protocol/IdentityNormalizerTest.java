package it.polimi.ingsw.shared.protocol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Covers {@link IdentityNormalizer}: case-folding and whitespace-trimming
 * rules for nicknames and room ids, the null-tolerant
 * {@link IdentityNormalizer#normalizeOptionalNickname(String)} variant,
 * and the {@code null}/blank rejection shared by both normalizers.
 */
class IdentityNormalizerTest {

    // ── normalizeNickname ───────────────────────────────────────────────

    @Test
    void normalizeNicknameLowercasesInput() {
        assertEquals("alice", IdentityNormalizer.normalizeNickname("Alice"));
    }

    @Test
    void normalizeNicknameTrimsLeadingAndTrailingWhitespace() {
        assertEquals("alice", IdentityNormalizer.normalizeNickname("  Alice  "));
    }

    @Test
    void normalizeNicknameTrimsAndLowercasesTogether() {
        assertEquals("alice bob", IdentityNormalizer.normalizeNickname("  Alice Bob \t"));
    }

    @Test
    void normalizeNicknameThrowsOnNull() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> IdentityNormalizer.normalizeNickname(null));
        assertEquals("nickname cannot be null", ex.getMessage());
    }

    @Test
    void normalizeNicknameThrowsOnEmptyString() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> IdentityNormalizer.normalizeNickname(""));
        assertEquals("nickname cannot be blank", ex.getMessage());
    }

    @Test
    void normalizeNicknameThrowsOnWhitespaceOnlyString() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> IdentityNormalizer.normalizeNickname("   "));
        assertEquals("nickname cannot be blank", ex.getMessage());
    }

    @Test
    void normalizeNicknameIsLocaleIndependentForDottedI() {
        // Locale.ROOT folding must not turn "I" into the Turkish dotless "ı".
        assertEquals("istanbul", IdentityNormalizer.normalizeNickname("ISTANBUL"));
    }

    // ── normalizeOptionalNickname ───────────────────────────────────────

    @Test
    void normalizeOptionalNicknameReturnsNullForNullInput() {
        assertNull(IdentityNormalizer.normalizeOptionalNickname(null));
    }

    @Test
    void normalizeOptionalNicknameNormalizesNonNullInput() {
        assertEquals("alice", IdentityNormalizer.normalizeOptionalNickname(" Alice "));
    }

    @Test
    void normalizeOptionalNicknameThrowsOnBlankNonNullInput() {
        assertThrows(IllegalArgumentException.class,
                () -> IdentityNormalizer.normalizeOptionalNickname("   "));
    }

    // ── normalizeRoomId ─────────────────────────────────────────────────

    @Test
    void normalizeRoomIdLowercasesAndTrimsInput() {
        assertEquals("room-7", IdentityNormalizer.normalizeRoomId("  Room-7 "));
    }

    @Test
    void normalizeRoomIdThrowsOnNull() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> IdentityNormalizer.normalizeRoomId(null));
        assertEquals("roomId cannot be null", ex.getMessage());
    }

    @Test
    void normalizeRoomIdThrowsOnBlankInput() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> IdentityNormalizer.normalizeRoomId("  "));
        assertEquals("roomId cannot be blank", ex.getMessage());
    }
}
