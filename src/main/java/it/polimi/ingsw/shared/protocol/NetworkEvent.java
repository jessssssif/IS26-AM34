package it.polimi.ingsw.shared.protocol;

import java.io.Serializable;

import java.io.Serial;
import java.util.Map;

/**
 * Canonical outgoing event envelope across transports.
 */
public record NetworkEvent(
        String eventType,
        String recipientNickname,
        RoomId roomId,
        Map<String, Object> payload
) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}
