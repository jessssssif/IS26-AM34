package it.polimi.ingsw.server.match;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Adapts the {@link EventHandler} accumulator API used by the game
 * controllers into a room-scoped dispatch through
 * {@link ServerMatchEventBroadcaster}. Each {@code sendAllEvents} call
 * builds a {@link it.polimi.ingsw.shared.protocol.NetworkEvent} and
 * routes it: per-player ({@code recipient} set), per-room
 * ({@code roomId} set), or broadcast (neither set).
 */
public class GameEventAccumulator implements EventHandler {

    private static final Logger LOGGER = Logger.getLogger(GameEventAccumulator.class.getName());

    private final ServerMatchEventBroadcaster virtualView;
    private final Map<String, Object> current = new LinkedHashMap<>();
    private RoomId roomId;

    public GameEventAccumulator(ServerMatchEventBroadcaster virtualView, RoomId roomId) {
        this.virtualView = Objects.requireNonNull(virtualView, "virtualView cannot be null");
        this.roomId = roomId;
    }

    public void setRoomId(RoomId roomId) {
        this.roomId = roomId;
    }

    public void clear() {
        current.clear();
    }

    @Override
    public void addEvent(String key, Object value) {
        current.put(key, value);
    }

    @Override
    public void sendAllEvents() {
        if (current.isEmpty()) {
            return;
        }
        try {
            String eventType = asString(current.get("event"));
            String recipient = asNullableString(current.get("recipient"));
            String scope     = asNullableString(current.get("scope"));   // optional: "ROOM" forces broadcast

            RoomId scopedRoomId = roomId;
            String explicitRoomId = asNullableString(current.get("roomId"));
            if (explicitRoomId != null) {
                scopedRoomId = new RoomId(explicitRoomId);
            }

            Map<String, Object> payload = new LinkedHashMap<>(current);
            payload.remove("event");
            payload.remove("recipient");
            payload.remove("roomId");
            payload.remove("scope");

            boolean forceRoom = "ROOM".equalsIgnoreCase(scope);
            LOGGER.info(() -> "[Broadcaster] " + eventType
                    + (forceRoom
                        ? " (room, subject=" + (recipient == null ? "-" : recipient) + ")"
                        : (recipient == null ? " (room)" : " → " + recipient)));

            NetworkEvent event = new NetworkEvent(eventType, recipient, scopedRoomId, payload);
            if (forceRoom && scopedRoomId != null) {
                // recipient stays in the envelope as the event's subject,
                // but the message reaches every member of the room.
                virtualView.sendToRoom(scopedRoomId, event);
            } else if (recipient != null) {
                virtualView.sendTo(recipient, event);
            } else if (scopedRoomId != null) {
                virtualView.sendToRoom(scopedRoomId, event);
            } else {
                virtualView.broadcast(event);
            }
        } finally {
            current.clear();
        }
    }

    /**
     * Coerces an event-type value into a non-blank string. Returns
     * {@code "UNKNOWN_EVENT"} when the input is null or blank — used
     * as a defensive default for malformed events that somehow lost
     * their {@code event} field upstream.
     */
    private static String asString(Object value) {
        if (value == null) {
            return "UNKNOWN_EVENT";
        }
        String text = value.toString();
        return text.isBlank() ? "UNKNOWN_EVENT" : text;
    }

    private static String asNullableString(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString();
        return text.isBlank() ? null : text;
    }
}
