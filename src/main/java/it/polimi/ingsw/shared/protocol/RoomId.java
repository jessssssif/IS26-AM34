package it.polimi.ingsw.shared.protocol;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonCreator;
import java.io.Serial;

/**
 * Logical identifier of a game room. Canonical constructor normalises
 * via {@link IdentityNormalizer#normalizeRoomId(String)} so {@code equals}
 * is case-insensitive.
 *
 * <p>{@link #fromString(String)} is {@code @JsonCreator}: server emits
 * roomIds as both the canonical {@code {"value":"abc"}} object and the
 * compact {@code "abc"} string — Jackson rebuilds either.
 *
 * @param value the room id as written on the wire, normalised
 *              (trimmed and lower-cased) by the canonical constructor so
 *              {@code new RoomId("R-1").equals(new RoomId("r-1"))} holds
 *              (see {@code docs/NETWORK_ARCHITECTURE.md} &sect;6.1)
 */
public record RoomId(String value) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Normalises {@code value} via
     * {@link IdentityNormalizer#normalizeRoomId(String)} before it is
     * stored, so the generated {@code equals}/{@code hashCode} are
     * case-insensitive by construction.
     *
     * @throws IllegalArgumentException if {@code value} is null or blank
     */
    public RoomId {
        value = IdentityNormalizer.normalizeRoomId(value);
    }

    /**
     * Jackson-callable factory that accepts a bare string. The
     * {@code DELEGATING} mode tells Jackson "if the JSON is a
     * primitive string, hand it here; if it's an object, use the
     * canonical record constructor instead". Both shapes converge on
     * the same normalised {@code RoomId}.
     */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static RoomId fromString(String value) {
        return new RoomId(value);
    }
}
