package it.polimi.ingsw.shared.transport.tcp;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.NetworkRequest;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JSON line codec for TCP transport.
 *
 * <p>Converts between the line-delimited JSON used on the socket and the
 * two canonical envelope records, {@link NetworkRequest} and
 * {@link NetworkEvent}. One instance is shared by both ends of the TCP
 * connection (server and client), so they agree byte-for-byte on the wire
 * format — see {@code docs/NETWORK_ARCHITECTURE.md} &sect;5.
 */
public class TcpMessageCodec {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };
    private final ObjectMapper mapper;

    /**
     * Creates a codec backed by a fresh, default-configured Jackson
     * {@link ObjectMapper}.
     */
    public TcpMessageCodec() {
        this.mapper = new ObjectMapper();
    }

    /**
     * Encodes a {@link NetworkRequest} as a single JSON line:
     * {@code {"action": ..., "nickname": ..., "roomId": ..., "payload": {...}}}.
     *
     * @param request the request to encode
     * @return the JSON representation, ready to be written to the socket
     * @throws IllegalArgumentException if {@code request} cannot be serialised
     */
    public String encodeRequest(NetworkRequest request) {
        try {
            return mapper.writeValueAsString(request);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Unable to encode request", ex);
        }
    }

    /**
     * Encodes a {@link NetworkEvent} as a flat JSON object matching what
     * the socket client expects:
     * {@code {"event": eventType, "recipient": ..., "roomId": ..., ...payload}}
     * — the payload fields are merged at the top level rather than nested
     * under a {@code "payload"} key. {@code recipient} and {@code roomId}
     * are omitted entirely when {@code null}.
     *
     * @param event the event to encode
     * @return the JSON representation, ready to be written to the socket
     * @throws IllegalArgumentException if {@code event} cannot be serialised
     */
    public String encodeEvent(NetworkEvent event) {
        try {
            // Wire format expected by the socket client:
            // {"event":"...", "recipient":"...", ...payload...}
            Map<String, Object> wire = new LinkedHashMap<>();
            wire.put("event", event.eventType());
            if (event.recipientNickname() != null) {
                wire.put("recipient", event.recipientNickname());
            }
            if (event.roomId() != null) {
                wire.put("roomId", event.roomId().value());
            }
            if (event.payload() != null) {
                wire.putAll(event.payload());
            }
            return mapper.writeValueAsString(wire);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Unable to encode event", ex);
        }
    }

    /**
     * Decodes a JSON line into a {@link NetworkEvent}. Accepts either
     * {@code "eventType"} or the compact {@code "event"} key for the event
     * type, and either {@code "recipientNickname"} or the compact
     * {@code "recipient"} key for the recipient. All remaining top-level
     * fields (besides {@code eventType}/{@code event},
     * {@code recipientNickname}/{@code recipient}, and {@code roomId})
     * become the event's {@code payload}.
     *
     * @param rawLine one JSON-encoded line read from the socket
     * @return the decoded event
     * @throws IllegalArgumentException if {@code rawLine} is blank or not
     *                                   valid/decodable JSON
     */
    public NetworkEvent decodeEvent(String rawLine) {
        if (rawLine == null || rawLine.isBlank()) {
            throw new IllegalArgumentException("rawLine cannot be blank");
        }
        try {
            JsonNode root = mapper.readTree(rawLine);
            String eventType = root.hasNonNull("eventType")
                    ? requiredText(root, "eventType")
                    : requiredText(root, "event");
            String recipient = root.has("recipientNickname")
                    ? optionalText(root, "recipientNickname")
                    : optionalText(root, "recipient");
            RoomId roomId = parseRoomId(root.get("roomId"));

            Map<String, Object> payload = mapper.convertValue(root, MAP_TYPE);
            payload.remove("event");
            payload.remove("eventType");
            payload.remove("recipient");
            payload.remove("recipientNickname");
            payload.remove("roomId");

            return new NetworkEvent(eventType, recipient, roomId, payload);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Unable to decode event", ex);
        }
    }

    /**
     * Decodes a JSON line into a {@link NetworkRequest}. Dispatches on the
     * presence of an {@code "action"} field (current wire format, see
     * {@link #decodeCanonicalRequest(JsonNode)}) or a {@code "command"}
     * field (legacy shape, see {@link #decodeLegacyCommand(JsonNode)}) so
     * older clients on the wire still parse.
     *
     * @param rawLine one JSON-encoded line read from the socket
     * @return the decoded request
     * @throws IllegalArgumentException if {@code rawLine} is blank, not
     *                                   valid JSON, or has neither an
     *                                   {@code "action"} nor a
     *                                   {@code "command"} field
     */
    public NetworkRequest decodeRequest(String rawLine) {
        if (rawLine == null || rawLine.isBlank()) {
            throw new IllegalArgumentException("rawLine cannot be blank");
        }

        try {
            JsonNode root = mapper.readTree(rawLine);
            if (root.hasNonNull("action")) {
                return decodeCanonicalRequest(root);
            }
            if (root.hasNonNull("command")) {
                return decodeLegacyCommand(root);
            }
            throw new IllegalArgumentException("Missing 'action' or 'command' field");
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Unable to decode request", ex);
        }
    }

    /**
     * Decodes the current wire shape:
     * {@code {"action": ..., "nickname": ..., "roomId": ..., "payload": {...}}}.
     * {@code "payload"}, if present, must be a JSON object and becomes the
     * request's payload map verbatim; if absent, the payload is empty.
     *
     * @param root the parsed JSON root, guaranteed to have a non-null {@code "action"}
     * @return the decoded request
     * @throws IllegalArgumentException if {@code "payload"} is present but not an object
     */
    private NetworkRequest decodeCanonicalRequest(JsonNode root) {
        String action = requiredText(root, "action");
        String nickname = optionalText(root, "nickname");
        RoomId roomId = parseRoomId(root.get("roomId"));

        Map<String, Object> payload = Map.of();
        JsonNode payloadNode = root.get("payload");
        if (payloadNode != null && !payloadNode.isNull()) {
            if (!payloadNode.isObject()) {
                throw new IllegalArgumentException("'payload' must be an object when provided");
            }
            payload = mapper.convertValue(payloadNode, MAP_TYPE);
        }

        return new NetworkRequest(action, nickname, roomId, payload);
    }

    /**
     * Decodes the legacy shape {@code {"command": ..., "nickname": ...,
     * "roomId": ..., ...flatFields}}, remapping a handful of historic
     * command names onto current {@link it.polimi.ingsw.shared.protocol.Action}
     * verbs (e.g. {@code START_GAME} &rarr; {@code START_ROOM},
     * {@code SET_READY} &rarr; {@code MARK_READY},
     * {@code LIST_ROOMS}/{@code REFRESH_OPEN_ROOMS}/{@code REFRESH_ROOMS}
     * &rarr; {@code LIST_OPEN_ROOMS}). Unlike the canonical shape, the
     * payload here is built from whatever flat top-level fields remain
     * after removing {@code command}, {@code nickname}, and {@code roomId}.
     *
     * @param root the parsed JSON root, guaranteed to have a non-null {@code "command"}
     * @return the decoded request, with {@code action} set to the remapped verb
     */
    private NetworkRequest decodeLegacyCommand(JsonNode root) {
        String command = requiredText(root, "command");
        String nickname = optionalText(root, "nickname");
        RoomId roomId = parseRoomId(root.get("roomId"));

        Map<String, Object> payload = mapper.convertValue(root, MAP_TYPE);
        payload.remove("command");
        payload.remove("nickname");
        payload.remove("roomId");

        String action = switch (command) {
            case "START_GAME" -> "START_ROOM";
            case "SET_READY" -> "MARK_READY";
            case "LIST_ROOMS", "REFRESH_OPEN_ROOMS", "REFRESH_ROOMS" -> "LIST_OPEN_ROOMS";
            default -> command;
        };

        return new NetworkRequest(action, nickname, roomId, payload);
    }

    /**
     * Reads a required, non-blank text field.
     *
     * @param root the JSON object to read from
     * @param key  the field name
     * @return the field's text value
     * @throws IllegalArgumentException if the field is missing, null, not
     *                                   textual, or blank
     */
    private static String requiredText(JsonNode root, String key) {
        JsonNode value = root.get(key);
        if (value == null || value.isNull() || !value.isTextual() || value.asText().isBlank()) {
            throw new IllegalArgumentException("Missing or invalid '" + key + "' field");
        }
        return value.asText();
    }

    /**
     * Reads an optional, non-blank text field.
     *
     * @param root the JSON object to read from
     * @param key  the field name
     * @return the field's text value, or {@code null} if the field is absent or null
     * @throws IllegalArgumentException if the field is present but not
     *                                   textual or blank
     */
    private static String optionalText(JsonNode root, String key) {
        JsonNode value = root.get(key);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.isTextual() || value.asText().isBlank()) {
            throw new IllegalArgumentException("Invalid '" + key + "' field");
        }
        return value.asText();
    }

    /**
     * Parses a {@code roomId} JSON node into a {@link RoomId}, accepting
     * either the compact string form ({@code "abc"}) or the canonical
     * object form ({@code {"value": "abc"}}); both converge on the same
     * normalised {@link RoomId} via
     * {@link it.polimi.ingsw.shared.protocol.IdentityNormalizer}.
     *
     * @param roomIdNode the {@code roomId} JSON node, or {@code null}
     * @return the parsed {@link RoomId}, or {@code null} if {@code roomIdNode} is null/absent
     * @throws IllegalArgumentException if {@code roomIdNode} is present but
     *                                   neither a non-blank string nor an
     *                                   object with a non-blank {@code "value"}
     */
    private static RoomId parseRoomId(JsonNode roomIdNode) {
        if (roomIdNode == null || roomIdNode.isNull()) {
            return null;
        }
        if (roomIdNode.isTextual() && !roomIdNode.asText().isBlank()) {
            return new RoomId(roomIdNode.asText());
        }
        if (roomIdNode.isObject()) {
            JsonNode valueNode = roomIdNode.get("value");
            if (valueNode != null && valueNode.isTextual() && !valueNode.asText().isBlank()) {
                return new RoomId(valueNode.asText());
            }
        }
        throw new IllegalArgumentException("Invalid 'roomId' field");
    }
}
