package it.polimi.ingsw.shared.protocol;


import java.io.Serial;
/**
 * Opaque identifier for a connected client endpoint.
 */
public record ConnectionId(String value) implements java.io.Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}
