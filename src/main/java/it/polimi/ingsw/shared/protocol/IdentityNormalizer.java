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
 * {@code AbstractServerProxy.connect()} (client-side).
 */
public final class IdentityNormalizer {

    private IdentityNormalizer() {
        // utility
    }

    /**
     * Normalises a nickname: trim + lower-case in {@link Locale#ROOT}
     * (locale-independent so Turkish dotted I folds consistently).
     * @throws IllegalArgumentException if {@code raw} is null or blank
     */
    public static String normalizeNickname(String raw) {
        String trimmed = requireNonBlank(raw, "nickname");
        return trimmed.toLowerCase(Locale.ROOT);
    }

    /**
     * Normalises if non-null; returns null if raw is null.
     * @throws IllegalArgumentException if non-null but blank
     */
    public static String normalizeOptionalNickname(String raw) {
        if (raw == null) return null;
        return normalizeNickname(raw);
    }

    /**
     * Normalises a room id (same rules as {@link #normalizeNickname(String)}).
     * @throws IllegalArgumentException if {@code raw} is null or blank
     */
    public static String normalizeRoomId(String raw) {
        String trimmed = requireNonBlank(raw, "roomId");
        return trimmed.toLowerCase(Locale.ROOT);
    }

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
