package it.polimi.ingsw.server.network;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Adapter from legacy EventHandler contract to room-scoped VirtualView dispatch.
 */
public class NetworkEventHandlerAdapter implements EventHandler {

    private final ServerVirtualView virtualView;
    private final Map<String, Object> current = new LinkedHashMap<>();
    private RoomId roomId;

    public NetworkEventHandlerAdapter(ServerVirtualView virtualView, RoomId roomId) {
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
    public void AddEvent(String key, Object value) {
        current.put(key, value);
    }

    @Override
    public void SendAllEvents() {
        if (current.isEmpty()) {
            return;
        }
        try {
            String eventType = asString(current.get("event"), "UNKNOWN_EVENT");
            String recipient = asNullableString(current.get("recipient"));

            RoomId scopedRoomId = roomId;
            Object explicitRoomId = current.get("roomId");
            if (explicitRoomId instanceof String roomIdValue && !roomIdValue.isBlank()) {
                scopedRoomId = new RoomId(roomIdValue);
            }

            Map<String, Object> payload = new LinkedHashMap<>(current);
            payload.remove("event");
            payload.remove("recipient");
            payload.remove("roomId");

            NetworkEvent event = new NetworkEvent(eventType, recipient, scopedRoomId, payload);
            if (recipient != null) {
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

    private static String asString(Object value, String defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        String text = value.toString();
        return text.isBlank() ? defaultValue : text;
    }

    private static String asNullableString(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString();
        return text.isBlank() ? null : text;
    }
}
