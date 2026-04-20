package it.polimi.ingsw.shared.protocol;

import java.util.Map;

/**
 * Canonical incoming command envelope across transports.
 */
public record NetworkRequest(
        String action,
        String nickname,
        RoomId roomId,
        Map<String, Object> payload
) {
}
