package it.polimi.ingsw.server.match;

import it.polimi.ingsw.game.controller.listener.EventSender;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.RoomId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Adapts the {@link EventSender} accumulator API used by the game
 * controllers into a room-scoped dispatch through
 * {@link ServerMatchEventBroadcaster}. Each {@code sendAllEvents} call
 * builds a {@link NetworkResponse} and
 * routes it: per-player ({@code recipient} set), per-room
 * ({@code roomId} set), or broadcast (neither set).
 *
 * @see ServerMatchEventBroadcaster
 * @see it.polimi.ingsw.game.controller.listener.EventSender
 */
public class GameEventAccumulator implements EventSender {

    private static final Logger LOGGER = Logger.getLogger(GameEventAccumulator.class.getName());

    private final ServerMatchEventBroadcaster broadcaster;
    private final Map<String, Object> current = new LinkedHashMap<>();
    private RoomId roomId;

    /**
     * Creates an accumulator bound to one room's broadcaster.
     *
     * @param broadcaster the per-room {@link ServerMatchEventBroadcaster}
     *                     that {@link #sendAllEvents()} ultimately delegates to
     * @param roomId       the room this accumulator's events belong to by
     *                      default; may be {@code null} for a controller
     *                      that has not yet been attached to a room (see
     *                      {@link #setRoomId})
     * @throws NullPointerException if {@code broadcaster} is {@code null}
     */
    public GameEventAccumulator(ServerMatchEventBroadcaster broadcaster, RoomId roomId) {
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster cannot be null");
        this.roomId = roomId;
    }

    /**
     * Rebinds this accumulator to a different room. Used when the room
     * association is only known after construction (e.g. the controller is
     * built before {@code startRoom} assigns it to its room).
     *
     * @param roomId the new default room id for subsequent
     *               {@link #sendAllEvents()} calls
     */
    public void setRoomId(RoomId roomId) {
        this.roomId = roomId;
    }

    /**
     * Discards any fields accumulated via {@link #addEvent} without sending
     * them. Useful for aborting a partially-built event, e.g. when a phase
     * controller decides mid-computation that no notification should be
     * emitted after all.
     */
    public void clear() {
        current.clear();
    }

    /**
     * Stages one field of the in-progress event. Repeated calls with the
     * same {@code key} overwrite the previous value; insertion order is
     * preserved (backed by a {@link LinkedHashMap}) so the resulting
     * payload's key order matches the order the phase controller populated
     * it in.
     *
     * <p>A handful of keys are reserved as routing metadata and are
     * stripped from the outgoing payload by {@link #sendAllEvents()}:
     * {@code event} (the event type), {@code recipient} (unicast target),
     * {@code roomId} (explicit room override), and {@code scope} (set to
     * {@code "ROOM"} to force room-wide delivery even when a
     * {@code recipient} is also present).
     *
     * @param key   field name; reserved names are routing metadata, all
     *              others become payload entries
     * @param value field value, may be {@code null}
     */
    @Override
    public void addEvent(String key, Object value) {
        current.put(key, value);
    }

    /**
     * Builds one {@link NetworkResponse} from the fields accumulated so far via
     * {@link #addEvent} and routes it to the broadcaster, then clears the
     * accumulator regardless of outcome.
     *
     * <p>Routing precedence, derived from the reserved keys (see
     * {@link #addEvent}):
     * <ol>
     *   <li>If {@code scope == "ROOM"} and a room id is resolved (explicit
     *       {@code roomId} field, or this accumulator's default), the event
     *       is sent to the whole room via
     *       {@link ServerMatchEventBroadcaster#sendToRoom} — even if a
     *       {@code recipient} is also set. The recipient stays in the
     *       envelope as the event's <em>subject</em> (e.g. "whose turn
     *       ended"), but every member of the room receives the
     *       notification.</li>
     *   <li>Otherwise, if {@code recipient} is set, the event is unicast to
     *       that player via {@link ServerMatchEventBroadcaster#sendTo}.</li>
     *   <li>Otherwise, if a room id is resolved, the event is sent to the
     *       whole room via {@code sendToRoom}.</li>
     *   <li>Otherwise the event is sent to every connected client via
     *       {@link ServerMatchEventBroadcaster#broadcast}.</li>
     * </ol>
     *
     * <p>If no fields were staged (no {@link #addEvent} call since the last
     * send/clear), this is a no-op — phase controllers may call
     * {@code sendAllEvents()} defensively without first checking whether
     * anything was accumulated.
     *
     * <p>The event type defaults to {@code "UNKNOWN_EVENT"} (via
     * {@link #asString}) if the {@code event} field is missing or blank,
     * which should not happen in practice but avoids propagating a
     * {@code null}/empty event type onto the wire.
     */
    @Override
    public void sendAllEvents() {
        if (current.isEmpty()) {
            return;
        }
        try {
            String eventType = asString(current.get("event"));
            String recipient = asNullableString(current.get("recipient"));
            String scope = asNullableString(current.get("scope"));   // optional: "ROOM" forces broadcast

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

            NetworkResponse event = new NetworkResponse(eventType, recipient, scopedRoomId, payload);
            if (forceRoom && scopedRoomId != null) {
                // recipient stays in the envelope as the event's subject,
                // but the message reaches every member of the room.
                broadcaster.sendToRoom(scopedRoomId, event);
            } else if (recipient != null) {
                broadcaster.sendTo(recipient, event);
            } else if (scopedRoomId != null) {
                broadcaster.sendToRoom(scopedRoomId, event);
            } else {
                broadcaster.broadcast(event);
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

    /**
     * Coerces an optional routing field into a string, treating
     * {@code null} or blank input as "absent". Unlike {@link #asString},
     * there is no fallback value — callers use {@code null} to mean "this
     * routing field was not set" and branch accordingly.
     */
    private static String asNullableString(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString();
        return text.isBlank() ? null : text;
    }
}
