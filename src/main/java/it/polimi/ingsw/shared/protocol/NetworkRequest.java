package it.polimi.ingsw.shared.protocol;

import java.io.Serializable;

import java.io.Serial;
import java.util.Map;

/**
 * Canonical incoming command envelope across transports.
 */
public record NetworkRequest(
        String action,
        String nickname,
        RoomId roomId,
        Map<String, Object> payload
) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}
