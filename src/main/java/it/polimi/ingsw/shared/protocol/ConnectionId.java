package it.polimi.ingsw.shared.protocol;

import java.io.Serializable;

import java.io.Serial;
/**
 * Opaque identifier for a connected client endpoint.
 */
public record ConnectionId(String value) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}
