package it.polimi.ingsw.shared.protocol;

import java.io.Serializable;
import java.io.Serial;
import java.util.Map;

/**
 * Canonical incoming command envelope, client &rarr; server. Both transports
 * (TCP and RMI) encode and decode this same shape.
 *
 * <p>Built by {@code VirtualServerImpl} from typed
 * {@link VirtualServer} method calls using {@link Action#wire()} for
 * {@link #action()}. On arrival, the server's
 * {@code ServerRequestRouter} parses {@link #action()} via
 * {@link Action#fromWire(String)}, validates the envelope with
 * {@link Action#validate(NetworkRequest)}, and dispatches to
 * {@code LobbyController} or {@code ServerControllerApi} depending on
 * {@link Action.Scope}.
 *
 * @param action  the verb, one of {@link Action}'s wire names (e.g.
 *                {@code "PICK_CARD"}, {@code "JOIN_ROOM"}); unknown verbs
 *                are rejected by the dispatcher
 * @param nickname the sender's identity, bound to the connection on first
 *                 use and normalised to lower-case by the proxy at
 *                 {@code connect()} time
 * @param roomId  the target room for room-scoped commands, or {@code null}
 *                for lobby actions; whether it is required is declared per
 *                {@link Action} via {@code requiresRoomId}
 * @param payload action-specific fields only — {@code nickname} and
 *                {@code roomId} are never repeated here, and
 *                {@link Action#validate(NetworkRequest)} checks that the
 *                action's {@code requiredPayloadKeys} are present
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
