package it.polimi.ingsw.shared.protocol;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Catalogue of every legal client → server action.
 *
 * <p>This enum is the <strong>single source of truth</strong> for the
 * verbs the wire protocol accepts. Both ends of the connection use it:
 * <ul>
 *   <li>The client-side {@code AbstractServerProxy} builds every
 *       {@link NetworkRequest} via {@link #wire()} so it cannot emit
 *       a typo or an unknown verb.</li>
 *   <li>The server-side {@code ServerRequestDispatcher} resolves the
 *       incoming request via {@link #fromWire(String)} and refuses
 *       anything that does not parse to a known {@code Action}.</li>
 * </ul>
 *
 * <p>Each action declares:
 * <ul>
 *   <li>its {@link Scope} — {@link Scope#LOBBY lobby} actions reach
 *       {@code LobbyService}, {@link Scope#MATCH match} actions reach
 *       the per-room {@code GameStateController};</li>
 *   <li>whether it requires a {@code roomId} on the envelope
 *       ({@link #requiresRoomId});</li>
 *   <li>the list of payload keys it requires
 *       ({@link #requiredPayloadKeys}) — used by
 *       {@link #validate(NetworkRequest)} to reject malformed
 *       requests with a precise error message instead of letting the
 *       dispatcher fail mid-coercion with a generic "Missing field".</li>
 * </ul>
 *
 * <h3>Why an enum and not free strings?</h3>
 * Free strings would let either side emit values the other does not
 * know about; in practice the protocol drifted exactly that way before
 * (the server still accepted a defunct {@code EXTRA_TURN_SKIP} alias).
 * Having a single enum means: adding a new verb requires editing one
 * file; both sides are guaranteed to agree on the spelling; an
 * unrecognised verb is rejected with a structured error before any
 * dispatch can happen.
 *
 * <h3>What this enum does NOT do</h3>
 * It does not check the <em>game-rules legality</em> of an action
 * (e.g. "is it your turn", "do you have enough food to pick this
 * card"). Those checks belong to the phase controllers in
 * {@code game.controller.phases}. This enum only checks
 * <em>protocol legality</em>: the verb exists, has its required
 * envelope and payload fields, and falls in the expected scope.
 */
public enum Action {

    // ── Lobby ─────────────────────────────────────────────────────────

    /**
     * Host creates a new room. Payload: {@code targetPlayers} (2–5).
     * The server answers with a {@code ROOM_CREATED} event carrying the
     * generated {@link RoomId}.
     */
    CREATE_ROOM(Scope.LOBBY, false, "targetPlayers"),

    /** Player joins an existing room. RoomId on envelope. */
    JOIN_ROOM(Scope.LOBBY, true),

    /** Player leaves the current room. RoomId on envelope. */
    LEAVE_ROOM(Scope.LOBBY, true),

    /**
     * Player toggles the ready flag. Payload: {@code ready} (boolean).
     */
    MARK_READY(Scope.LOBBY, true, "ready"),

    /** Host starts the room. RoomId on envelope. */
    START_ROOM(Scope.LOBBY, true),

    /**
     * Player asks for the list of open rooms. Reply arrives via the
     * {@code ROOM_LIST} event.
     */
    LIST_OPEN_ROOMS(Scope.LOBBY, false),

    // ── Match ─────────────────────────────────────────────────────────

    /**
     * Player picks their totem colour during the GameStart phase.
     * Payload: {@code color} (string matching one of the
     * {@code game.model.enums.Color} names).
     */
    COLOR_CHOICE(Scope.MATCH, true, "color"),

    /**
     * Player places their totem on the offer trace.
     * Payload: {@code tileIndex} (integer).
     */
    PLACE_TOTEM(Scope.MATCH, true, "tileIndex"),

    /**
     * Player picks a card from a row. Payload: {@code cardName}
     * (string) and {@code fromUpperRow} (boolean).
     */
    PICK_CARD(Scope.MATCH, true, "cardName", "fromUpperRow"),

    /**
     * Player picks an extra card granted by an Inventor / ExtraTurn
     * effect. Payload: {@code cardName} (string).
     */
    EXTRA_CARD_PICK(Scope.MATCH, true, "cardName"),

    /** Player ends the current turn. RoomId on envelope. */
    END_TURN(Scope.MATCH, true),

    /** Player declines an optional extra turn. RoomId on envelope. */
    SKIP_EXTRA_TURN(Scope.MATCH, true);

    /**
     * Logical scope of an action — controls which entry point on the
     * server handles it.
     */
    public enum Scope { LOBBY, MATCH }

    private final Scope scope;
    private final boolean requiresRoomId;
    private final List<String> requiredPayloadKeys;

    Action(Scope scope, boolean requiresRoomId, String... requiredPayloadKeys) {
        this.scope = scope;
        this.requiresRoomId = requiresRoomId;
        this.requiredPayloadKeys = List.of(requiredPayloadKeys);
    }

    /** Logical scope of this action (lobby or match). */
    public Scope scope() {
        return scope;
    }

    /** Whether this action requires {@code roomId} on the envelope. */
    public boolean requiresRoomId() {
        return requiresRoomId;
    }

    /**
     * Names of the payload keys this action requires.
     * Returned as an unmodifiable view.
     */
    public List<String> requiredPayloadKeys() {
        return requiredPayloadKeys; // already immutable (List.of) — no wrapper needed
    }

    /**
     * Wire representation of this action — what travels in
     * {@link NetworkRequest#action()}. Currently the enum constant name
     * itself; the indirection lets us evolve the wire format without
     * renaming the enum constants.
     */
    public String wire() {
        return name();
    }

    /**
     * Parses a wire string back into an {@link Action}.
     * Whitespace-tolerant and case-insensitive on input.
     *
     * @return the matching action, or {@link Optional#empty()} if the
     *         string does not correspond to any known action
     */
    public static Optional<Action> fromWire(String raw) {
        if (raw == null) return Optional.empty();
        String normalised = raw.trim().toUpperCase(Locale.ROOT);
        if (normalised.isEmpty()) return Optional.empty();
        return Arrays.stream(values())
                .filter(a -> a.name().equals(normalised))
                .findFirst();
    }

    // ── Validation ────────────────────────────────────────────────────

    /**
     * Validates a {@link NetworkRequest} against this action's contract.
     * Verifies the envelope has the required {@code roomId} and the
     * payload contains every required key (non-null).
     *
     * @return an empty optional on success, otherwise a human-readable
     *         description of the first failure encountered. A non-empty
     *         result means the request is rejected.
     */
    public Optional<String> validate(NetworkRequest request) {
        if (request == null) return Optional.of("request is null");
        if (requiresRoomId && request.roomId() == null) {
            return Optional.of("Action " + name() + " requires roomId on the envelope");
        }
        Map<String, Object> payload = request.payload();
        for (String key : requiredPayloadKeys) {
            if (payload == null || !payload.containsKey(key) || payload.get(key) == null) {
                return Optional.of("Action " + name() + " requires payload field '" + key + "'");
            }
        }
        return Optional.empty();
    }
}
