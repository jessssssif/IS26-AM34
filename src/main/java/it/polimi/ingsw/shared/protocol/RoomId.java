package it.polimi.ingsw.shared.protocol;


import java.io.Serial;
/**
 * Logical identifier of a game room/lobby room.
 */
public record RoomId(String value) implements java.io.Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}
