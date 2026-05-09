package it.polimi.ingsw.shared.protocol;

import java.util.Locale;

/**
 * Centralised normalisation rules for protocol identifiers.
 * <p>
 * <p>Both <em>nicknames</em> and <em>room ids</em> in MESOS are
 * case-insensitive and whitespace-trimmed. Treating them otherwise
 * leads to subtle bugs: a player who connects as {@code Alice} could
 * later connect as {@code alice} and bypass the
 * "one nickname per server" check, or join a room whose host typed
 * {@code MyRoom} by sending {@code myroom}.
 * <p>
 * <p>This utility is the <strong>single source of truth</strong> for
 * those rules. Every site that compares, stores, or looks up a
 * nickname / room id key must funnel the value through
 * {@link #normalizeNickname(String)} or
 * {@link #normalizeRoomId(String)} first. The convention is enforced
 * by:
 * <ul>
 *   <li>{@code RoomId(String)} — the record's canonical constructor
 *       passes the value through {@link #normalizeRoomId(String)}, so
 *       {@code new RoomId("Foo")} and {@code new RoomId("FOO")} are
 *       indistinguishable;</li>
 *   <li>{@code ServerConnectionRegistry} — every {@code register} /
 *       {@code bindNickname} / {@code getSink} call normalises before
 *       touching its internal maps;</li>
 *   <li>{@code GameRoomContext} — {@code attachPlayer} /
 *       {@code detachPlayer} / {@code setPlayerReady} normalise their
 *       input;</li>
 *   <li>{@code AbstractServerProxy} — the client-side proxy normalises
 *       the nickname at {@code connect()} time so what travels on the
 *       wire is already canonical.</li>
 * </ul>
 * <p>
 * <p>The class is final and has only static methods: it is a utility,
 * not an entity. Instantiation is disallowed.
 */
public final class IdentityNormalizer {

    private IdentityNormalizer() {
        // utility
    }

    /**
     * Normalises a nickname for storage and comparison.
     * <p>
     * <p>Strategy: trim outer whitespace and lower-case in the
     * {@link Locale#ROOT root locale} (locale-independent so that
     * {@code İ}/{@code i}/{@code I} fold consistently across JVMs).
     * The display form chosen by the user is not preserved — once we
     * accept "Alice" and "alice" as the same player, there is no
     * reasonable rule to pick one over the other. Views that want a
     * pretty form can capitalise on render.
     * <p>
     * @throws IllegalArgumentException if {@code raw} is null or
     *         blank after trimming
     */
    public static String normalizeNickname(String raw) {
        String trimmed = requireNonBlank(raw, "nickname");
        return trimmed.toLowerCase(Locale.ROOT);
    }

    /**
     * Normalises a nickname if present; returns {@code null} if the
     * input is itself {@code null}. Useful for optional fields where
     * the absence of a value is meaningful.
     * <p>
     * @throws IllegalArgumentException if {@code raw} is non-null but
     *         blank after trimming
     */
    public static String normalizeOptionalNickname(String raw) {
        if (raw == null) return null;
        return normalizeNickname(raw);
    }

    /**
     * Normalises a room id for storage and comparison. Same rules as
     * {@link #normalizeNickname(String)}.
     * <p>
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
