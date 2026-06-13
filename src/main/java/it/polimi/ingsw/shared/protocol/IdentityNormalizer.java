package it.polimi.ingsw.shared.protocol;

import java.util.Locale;

/**
 * Centralised normalisation for protocol identifiers. Nicknames and
 * room ids are case-insensitive and whitespace-trimmed; every compare /
 * store / lookup site funnels through {@link #normalizeNickname(String)}
 * or {@link #normalizeRoomId(String)}.
 *
 * <p>Enforced at: {@code RoomId} canonical constructor,
 * {@code ServerConnectionRegistry} register/bind/getSink,
 * {@code GameRoomContext} attach/detach/setReady, and
 * {@code ServerProxyImpl.connect()} (client-side).
 */
public final class IdentityNormalizer {

    private IdentityNormalizer() {
        // utility
    }

    /**
     * Normalises a nickname: trim + lower-case in {@link Locale#ROOT}
     * (locale-independent so Turkish dotted I folds consistently).
     *
     * <p>This is the canonical form stored by
     * {@code ServerConnectionRegistry} and compared by
     * {@code GameRoomContext.attachPlayer} when enforcing the
     * per-room nickname-uniqueness rule (see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;6.2): {@code "Alice"},
     * {@code "ALICE"}, and {@code "alice"} all normalise to
     * {@code "alice"} and are therefore treated as the same player.
     *
     * @param raw the raw nickname as typed by the user or received on the wire
     * @return the trimmed, lower-cased canonical nickname
     * @throws IllegalArgumentException if {@code raw} is null or blank
     */
    public static String normalizeNickname(String raw) {
        String trimmed = requireNonBlank(raw, "nickname");
        return trimmed.toLowerCase(Locale.ROOT);
    }

    /**
     * Normalises a possibly-absent nickname. Useful for optional fields
     * such as {@link NetworkEvent#recipientNickname()}, where {@code null}
     * means "broadcast" rather than "missing value" and must be preserved
     * rather than rejected.
     *
     * @param raw the raw nickname, or {@code null}
     * @return the normalised nickname, or {@code null} if {@code raw} is {@code null}
     * @throws IllegalArgumentException if {@code raw} is non-null but blank
     */
    public static String normalizeOptionalNickname(String raw) {
        if (raw == null) return null;
        return normalizeNickname(raw);
    }

    /**
     * Normalises a room id (same rules as {@link #normalizeNickname(String)}):
     * trim + lower-case in {@link Locale#ROOT}.
     *
     * <p>Invoked by {@link RoomId}'s canonical constructor, so
     * {@code new RoomId("R-1")} and {@code new RoomId("r-1")} produce
     * equal records by construction (see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;6.1).
     *
     * @param raw the raw room id as typed by the user or received on the wire
     * @return the trimmed, lower-cased canonical room id
     * @throws IllegalArgumentException if {@code raw} is null or blank
     */
    public static String normalizeRoomId(String raw) {
        String trimmed = requireNonBlank(raw, "roomId");
        return trimmed.toLowerCase(Locale.ROOT);
    }

    /**
     * Shared null/blank guard for both normalisation methods.
     *
     * @param raw the raw input string
     * @param label human-readable name of the field, used in the exception message
     * @return {@code raw} with leading/trailing whitespace removed
     * @throws IllegalArgumentException if {@code raw} is null or, after trimming, empty
     */
    private static String requireNonBlank(String raw, String label) {
        if (raw == null) {
            throw new IllegalArgumentException(label + " cannot be null");
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(label + " cannot be blank");
        }
        return trimmed;
    }
}
