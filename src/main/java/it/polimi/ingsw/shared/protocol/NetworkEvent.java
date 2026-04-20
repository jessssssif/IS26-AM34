package it.polimi.ingsw.shared.protocol;

import java.util.Map;

/**
 * Canonical outgoing event envelope across transports.
 */
public record NetworkEvent(
        String eventType,
        String recipientNickname,
        RoomId roomId,
        Map<String, Object> payload
) {
}
