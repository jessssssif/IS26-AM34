package it.polimi.ingsw.shared.protocol;

import java.io.Serializable;

import java.io.Serial;
import java.util.Map;

/**
 * Canonical outgoing event envelope, server &rarr; client. Both transports
 * (TCP and RMI) encode and decode this same shape; see
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;5.2.
 *
 * <p>Built by every {@code *Broadcaster} (e.g.
 * {@code ServerMatchEventBroadcaster}, {@code LobbyBroadcaster})
 * and pushed to one or more {@link ClientEventSink}s via
 * {@code ServerConnectionRegistry}. On the receiving side,
 * {@link it.polimi.ingsw.client.transport.ClientEventRouter} dispatches on
 * {@link #eventType()} to the matching
 * {@code ClientLobbyEventApplier}/{@code ClientMatchEventApplier} method.
 *
 * @param eventType verb of the notification (e.g. {@code "ROOM_CREATED"},
 *                   {@code "CARD_PICKED"}, {@code "GAME_ENDED"}) — the key
 *                   the client router switches on
 * @param recipientNickname the canonical nickname of the single client this
 *                   event is addressed to, or {@code null} for a broadcast
 *                   to every connection (e.g. in a room or in the lobby)
 * @param roomId     the room this event concerns, or {@code null} for
 *                   lobby-scoped events; the client router reads the room
 *                   from here, never from {@code payload}
 * @param payload    action-specific data — typed DTOs from
 *                   {@link it.polimi.ingsw.shared.match.view} or
 *                   {@link it.polimi.ingsw.shared.lobby}, or primitives.
 *                   Identity fields ({@code recipientNickname}, {@code roomId})
 *                   are never duplicated here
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
