package it.polimi.ingsw.shared.protocol;

import java.io.Serializable;

import com.fasterxml.jackson.annotation.JsonCreator;
import java.io.Serial;

/**
 * Logical identifier of a game room.
 *
 * <p>The canonical constructor normalises the value through
 * {@link IdentityNormalizer#normalizeRoomId(String)} so the record's
 * own {@code equals}/{@code hashCode} (auto-generated from the
 * {@code value} component) become case-insensitive by construction:
 * {@code new RoomId("R-1").equals(new RoomId("r-1"))}.
 *
 * <p>The {@link #fromString(String)} factory is annotated with
 * {@link JsonCreator} so Jackson can build a {@code RoomId} from a
 * bare JSON string. The server emits roomIds in two shapes:
 * the canonical {@code {"value":"abc"}} object form and the compact
 * {@code "abc"} string form (used in lobby broadcast events to keep
 * payloads small). Having the record itself describe how to rebuild
 * from each shape keeps the deserialisation logic polymorphic — the
 * client never branches on payload shape, just asks Jackson for a
 * {@code RoomId.class}.
 */
public record RoomId(String value) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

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
