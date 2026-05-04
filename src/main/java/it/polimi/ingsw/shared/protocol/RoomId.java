package it.polimi.ingsw.shared.protocol;

import java.io.Serial;

/**
 * Logical identifier of a game room.
 *
 * <p>The canonical constructor normalises the value through
 * {@link IdentityNormalizer#normalizeRoomId(String)} so the record's
 * own {@code equals}/{@code hashCode} (auto-generated from the
 * {@code value} component) become case-insensitive by construction:
 * {@code new RoomId("R-1").equals(new RoomId("r-1"))}.
 */
public record RoomId(String value) implements java.io.Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    public RoomId {
        value = IdentityNormalizer.normalizeRoomId(value);
    }
}
