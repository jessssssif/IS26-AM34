package it.polimi.ingsw.client.transport;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.type.CollectionType;
import it.polimi.ingsw.client.lobby.ClientLobbyEventApplier;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.HuntResultView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.PlayerSnapshotView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.PaintingsChangeView;
import it.polimi.ingsw.shared.match.view.PlayerResourceView;
import it.polimi.ingsw.shared.match.view.SustentanceResultView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Decodes inbound network events and dispatches them to typed
 * adapters. Conversion goes through {@link ObjectMapper#convertValue}
 * (polymorphic: records pass, Maps build into records, primitives
 * coerce) so the router never branches on payload runtime type.
 *
 * @see it.polimi.ingsw.client.lobby.ClientLobbyEventApplier
 * @see it.polimi.ingsw.client.match.ClientMatchEventApplier
 * @see it.polimi.ingsw.shared.protocol.ClientEventSink
 */
public class ClientEventRouter {

    private static final ObjectMapper JACKSON = new ObjectMapper();

    private final ClientMatchEventApplier virtualViewAdapter;
    private final ClientLobbyEventApplier lobbyViewAdapter;

    /**
     * @param virtualViewAdapter receives all match/game-flow events
     *                            ({@link #dispatchMatchFlowEvent},
     *                            {@link #dispatchBoardChangeEvent},
     *                            {@link #dispatchPlayerStateEvent},
     *                            {@link #dispatchLifecycleEvent})
     * @param lobbyViewAdapter    receives all lobby/room-lifecycle events
     *                            ({@link #dispatchLobbyEvent})
     * @throws NullPointerException if either adapter is {@code null}
     */
    public ClientEventRouter(ClientMatchEventApplier virtualViewAdapter, ClientLobbyEventApplier lobbyViewAdapter) {
        this.virtualViewAdapter = Objects.requireNonNull(
                virtualViewAdapter, "virtualViewAdapter cannot be null");
        this.lobbyViewAdapter = Objects.requireNonNull(
                lobbyViewAdapter, "lobbyViewAdapter cannot be null");
    }

    /**
     * Decodes and dispatches a single inbound {@link NetworkResponse}. No-op if
     * {@code event} is {@code null}.
     *
     * <p>The event type is normalised to upper-case and tried against each
     * handler in order — {@link #dispatchLobbyEvent}, {@link
     * #dispatchMatchFlowEvent}, {@link #dispatchBoardChangeEvent}, {@link
     * #dispatchPlayerStateEvent} — the first that recognises the type wins;
     * if none do, {@link #dispatchLifecycleEvent} is tried last and silently
     * ignores anything still unrecognised (forward/backward transport
     * compatibility — see its Javadoc).
     *
     * <p>Any {@link IllegalArgumentException} thrown while decoding the
     * payload (missing/invalid fields) is caught and reported as a single
     * user-visible error via {@code virtualViewAdapter.showError(...)} rather
     * than propagating — a malformed event must not crash the client.
     *
     * @param event the inbound event, or {@code null} (ignored)
     */
    public void dispatchEvent(NetworkResponse event) {
        if (event == null) return;
        Map<String, Object> payload = event.payload() == null ? Map.of() : event.payload();
        String recipientNickname = event.recipientNickname();
        String eventType = event.eventType() == null
                ? ""
                : event.eventType().trim().toUpperCase(Locale.ROOT);
        try {
            // First handler that recognises the event wins.
            // Unknown event types fall through and are ignored.
            if (dispatchLobbyEvent(eventType, recipientNickname, payload, event.roomId())) return;
            if (dispatchMatchFlowEvent(eventType, recipientNickname, payload)) return;
            if (dispatchBoardChangeEvent(eventType, recipientNickname, payload)) return;
            if (dispatchPlayerStateEvent(eventType, recipientNickname, payload)) return;
            dispatchLifecycleEvent(eventType, payload);
        } catch (IllegalArgumentException ex) {
            // Wrap any decoding failure into a single user-visible
            // error. This is error reporting, not type dispatch.
            virtualViewAdapter.showError(recipientNickname,
                    "Malformed event '" + eventType + "': " + ex.getMessage());
        }
    }

    /**
     * Room lifecycle + connection-level errors that surface in the lobby.
     * Returns {@code true} if the event was handled, {@code false} to
     * let the caller try the next handler.
     */
    private boolean dispatchLobbyEvent(String eventType, String recipient, Map<String, Object> payload, RoomId eventRoomId) {
        switch (eventType) {
            case "ROOM_LIST" -> lobbyViewAdapter.notifyRoomList(
                    recipient,
                    recordList(payload, "rooms", RoomSummaryView.class));
            case "ROOM_CREATED" -> lobbyViewAdapter.notifyRoomCreated(
                    recordValue(payload, "room", RoomSummaryView.class));
            case "ROOM_UPDATED" -> lobbyViewAdapter.notifyRoomUpdated(
                    recordValue(payload, "room", RoomSummaryView.class));
            case "ROOM_CLOSED" -> lobbyViewAdapter.notifyRoomClosed(
                    roomIdOrFallback(payload, eventRoomId));
            case "ROOM_JOINED" -> lobbyViewAdapter.notifyRoomJoined(
                    stringValue(payload, "nickname"),
                    roomIdOrFallback(payload, eventRoomId));
            case "ROOM_LEFT" -> lobbyViewAdapter.notifyRoomLeft(
                    stringValue(payload, "nickname"),
                    roomIdOrFallback(payload, eventRoomId));
            case "ROOM_READY_CHANGED" -> lobbyViewAdapter.notifyRoomReadyChanged(
                    stringValue(payload, "nickname"),
                    roomIdOrFallback(payload, eventRoomId),
                    booleanValue(payload, "ready"));
            case "ROOM_STARTED" -> lobbyViewAdapter.notifyRoomStarted(
                    roomIdOrFallback(payload, eventRoomId));
            case "CONNECTION_READY" -> lobbyViewAdapter.notifyConnectionReady(
                    recipient,
                    optionalValue(payload.get("zombieRoomId"), RoomId.class),
                    booleanValue(payload, "matchEnded"));
            case "LOBBY_ERROR" -> lobbyViewAdapter.notifyLobbyError(
                    recipient,
                    stringValue(payload, "message"));
            case "ERROR" -> virtualViewAdapter.showError(
                    recipient, stringValue(payload, "message"));
            default -> { return false; }
        }
        return true;
    }

    /**
     * Match setup + per-turn flow events (color choice, totem placement,
     * turn announcements, era transitions).
     */
    private boolean dispatchMatchFlowEvent(String eventType, String recipient, Map<String, Object> payload) {
        switch (eventType) {
            case "PREPARATION_COMPLETE" -> virtualViewAdapter.notifyPreparationComplete(
                    intValue(payload, "playerCount"),
                    recordList(payload, "players", PlayerResourceView.class),
                    intValue(payload, "upperRow"),
                    intValue(payload, "lowerRow"));
            case "COLOR_ASSIGNED" -> virtualViewAdapter.notifyColorAssigned(
                    recipient, stringValue(payload, "color"));
            case "COLOR_TAKEN" -> virtualViewAdapter.notifyColorTaken(
                    stringValue(payload, "color"),
                    recordList(payload, "assignedColors", String.class));
            case "GAME_STARTED" -> virtualViewAdapter.notifyGameStarted(
                    recordList(payload, "turnOrder", TurnOrderEntryView.class));
            case "PLACE_YOUR_TOTEM" -> virtualViewAdapter.notifyPlaceYourTotem(
                    recipient,
                    intValue(payload, "food"),
                    intValue(payload, "prestige"));
            case "NEW_ROUND_READY" -> virtualViewAdapter.notifyNewRoundReady();
            case "YOUR_TURN" -> virtualViewAdapter.notifyYourTurn(
                    recipient,
                    intValue(payload, "food"),
                    intValue(payload, "prestige"),
                    intValue(payload, "picksUpper"),
                    intValue(payload, "picksLower"),
                    stringValue(payload, "tileLabel"));
            case "TURN_ORDER_REFRESH" -> {
                List<TurnOrderEntryView> newOrder = recordList(payload, "turnOrder", TurnOrderEntryView.class);
                virtualViewAdapter.notifyGameStarted(newOrder);
            }
            case "ALL_TOTEMS_PLACED" -> virtualViewAdapter.notifyAllTotemsPlaced();
            case "TOTEM_PLACED" -> virtualViewAdapter.notifyTotemPlaced(
                    stringValue(payload, "nickname"),
                    intValue(payload, "tileIndex"));
            case "TOTEM_RETURNED" -> virtualViewAdapter.notifyTotemReturned(
                    stringValue(payload, "nickname"),
                    intValue(payload, "position"),
                    intValue(payload, "foodBonus"));
            case "NEW_ERA" -> virtualViewAdapter.notifyNewEra(
                    stringValue(payload, "era"),
                    recordList(payload, "newBuildings", String.class),
                    recordList(payload, "discarded", String.class),
                    recordList(payload, "movedToLower", String.class));
            case "EXTRA_TURN_ACTION" -> virtualViewAdapter.notifyExtraTurnAction(recipient);
            case "EXTRA_TURN_SKIPPED" -> virtualViewAdapter.notifyExtraTurnSkipped(recipient);
            case "TURN_ENDED" -> virtualViewAdapter.notifyTurnEnded(recipient);
            case "GAME_ENDED" -> virtualViewAdapter.notifyGameEnded(
                    recordList(payload, "scores", EndGameScoreView.class));
            case "GAME_STATE_SNAPSHOT" -> virtualViewAdapter.notifyGameStateSnapshot(
                    recordList(payload, "players", PlayerSnapshotView.class),
                    recordList(payload, "upperRow", CardView.class),
                    recordList(payload, "lowerRow", CardView.class),
                    recordList(payload, "turnOrder", TurnOrderEntryView.class),
                    recordList(payload, "offerTiles", OfferTileView.class),
                    optionalValue(payload.get("currentEraName"), String.class),
                    intValue(payload, "currentRound"),
                    optionalValue(payload.get("currentActor"), String.class),
                    booleanValue(payload, "gameEnded"),
                    recordList(payload, "pendingNextRoundAcks", String.class),
                    optionalValue(payload.get("interactionState"), String.class),
                    booleanValue(payload, "suspended"),
                    recordList(payload, "disconnectedPlayers", String.class));
            default -> { return false; }
        }
        return true;
    }

    /**
     * Board-mutation events: which cards moved or disappeared, what's
     * now pickable, what offer tiles are still free.
     */
    private boolean dispatchBoardChangeEvent(String eventType, String recipient, Map<String, Object> payload) {
        switch (eventType) {
            case "LAST_POSITION_PENALTY" -> virtualViewAdapter.notifyLastPositionPenalty(
                    stringValue(payload, "nickname"),
                    intValue(payload, "prestige"));
            case "CARD_REMOVED_UPPER" -> virtualViewAdapter.notifyCardRemovedFromUpper(
                    stringValue(payload, "card"));
            case "CARD_REMOVED_LOWER" -> virtualViewAdapter.notifyCardRemovedFromLower(
                    stringValue(payload, "card"));
            case "UPPER_MOVED_TO_LOWER" -> virtualViewAdapter.notifyUpperMovedToLower(
                    intValue(payload, "count"));
            case "LOWER_DISCARDED" -> virtualViewAdapter.notifyLowerDiscarded(
                    intValue(payload, "count"));
            case "UPPER_REFILLED" -> virtualViewAdapter.notifyUpperRefilled(
                    intValue(payload, "count"));
            case "LOWER_REFILLED" -> virtualViewAdapter.notifyLowerRefilled(
                    intValue(payload, "count"));
            case "PICKABLE_UPDATED" -> virtualViewAdapter.notifyPickableUpdated(
                    intValue(payload, "remainingUpper"),
                    intValue(payload, "remainingLower"),
                    recordList(payload, "upper", CardView.class),
                    recordList(payload, "lower", CardView.class));
            case "BOARD_ROWS_UPDATED" -> virtualViewAdapter.notifyBoardRowsUpdated(
                    recordList(payload, "upper", CardView.class),
                    recordList(payload, "lower", CardView.class));
            case "OFFER_TILES_AVAILABLE" -> virtualViewAdapter.notifyOfferTilesAvailable(
                    recipient,
                    recordList(payload, "tiles", OfferTileView.class));
            default -> { return false; }
        }
        return true;
    }

    /**
     * Per-player resource/tribe changes and the four event-resolution
     * outcomes (hunt, ritual, paintings, sustentance).
     */
    private boolean dispatchPlayerStateEvent(String eventType, String recipient, Map<String, Object> payload) {
        switch (eventType) {
            case "CARD_PICKED" -> virtualViewAdapter.notifyCardPicked(
                    recipient,
                    stringValue(payload, "cardType", "card"),
                    optionalValue(payload.get("cardView"), CardView.class),
                    intValue(payload, "food"),
                    intValue(payload, "prestige"));
            case "CHARACTER_ADDED" -> virtualViewAdapter.notifyCharacterAdded(
                    recipient,
                    stringValue(payload, "characterType", "card"),
                    optionalValue(payload.get("cardView"), CardView.class),
                    intValue(payload, "food"));
            case "BUILDING_ADDED" -> virtualViewAdapter.notifyBuildingAdded(
                    recipient,
                    stringValue(payload, "buildingName", "card"),
                    optionalValue(payload.get("cardView"), CardView.class),
                    intValue(payload, "costPaid"),
                    intValue(payload, "food"));
            case "FOOD_CHANGED" -> virtualViewAdapter.notifyFoodChanged(
                    recipient, intValue(payload, "food"));
            case "PRESTIGE_CHANGED" -> virtualViewAdapter.notifyPrestigeChanged(
                    recipient, intValue(payload, "prestige"));
            case "HUNT_RESOLVED" -> virtualViewAdapter.notifyHuntResolved(
                    recordList(payload, "results", HuntResultView.class));
            case "RITUAL_RESOLVED" -> virtualViewAdapter.notifyRitualResolved(
                    recordList(payload, "winners", String.class),
                    recordList(payload, "losers", String.class),
                    intValue(payload, "gainPrestige"),
                    intValue(payload, "losePrestige"));
            case "PAINTINGS_RESOLVED" -> virtualViewAdapter.notifyPaintingsResolved(
                    recordList(payload, "changes", PaintingsChangeView.class));
            case "SUSTENTANCE_RESOLVED" -> virtualViewAdapter.notifySustentanceResolved(
                    recordList(payload, "results", SustentanceResultView.class));
            case "RESOLVING_ROUND_EVENTS" -> virtualViewAdapter.notifyRoundEventsResolving();
            case "NEXT_ROUND_ACK_PENDING" -> virtualViewAdapter.notifyNextRoundAckPending(
                    recordList(payload, "pending", String.class));
            default -> { return false; }
        }
        return true;
    }

    /**
     * Connection-lifecycle and leaderboard events that aren't tied to
     * a specific in-game action. {@code void} (rather than boolean):
     * this is the final handler, so unknown events end here and are
     * silently ignored by falling through the switch's default.
     */
    private void dispatchLifecycleEvent(String eventType, Map<String, Object> payload) {
        switch (eventType) {
            case "PLAYER_DISCONNECTED" -> virtualViewAdapter.notifyPlayerDisconnected(
                    stringValue(payload, "nickname"));
            case "PLAYER_RECONNECTED" -> virtualViewAdapter.notifyPlayerReconnected(
                    stringValue(payload, "nickname"));
            case "MATCH_TERMINATED" -> virtualViewAdapter.notifyMatchTerminated(
                    stringValue(payload, "reason"));
            case "MATCH_SUSPENDED" -> virtualViewAdapter.notifyMatchSuspended();
            case "MATCH_RESUMED" -> virtualViewAdapter.notifyMatchResumed();
            case "LEADERBOARD_RESULT" -> virtualViewAdapter.notifyLeaderboard(
                    intValue(payload, "playerCount"),
                    recordList(payload, "entries", LeaderboardEntryView.class),
                    intMap(payload, "myPositions"));
            default -> {
                // Unknown events are ignored to keep transport
                // compatibility simple. Older servers may emit events
                // a newer client doesn't know about, and vice versa.
            }
        }
    }

    // ── Payload decoders ─────────────────────────────────────────
    // Readers funnel through ObjectMapper#convertValue (handles RMI-typed,
    // TCP-decoded-map, and primitive payloads uniformly).

    /**
     * Required-field reader: converts {@code raw} to {@code type} via
     * Jackson, throwing {@link IllegalArgumentException} (caught by
     * {@link #dispatchEvent}) if {@code raw} is {@code null} or fails to
     * convert.
     */
    private static <T> T requireValue(Object raw, Class<T> type, String fieldDesc) {
        if (raw == null) {
            throw new IllegalArgumentException("Missing " + fieldDesc);
        }
        T converted = JACKSON.convertValue(raw, type);
        if (converted == null) {
            throw new IllegalArgumentException("Invalid " + fieldDesc);
        }
        return converted;
    }

    /**
     * Optional field reader. Missing values yield {@code null}; a
     * present but non-convertible value bubbles up as
     * {@link IllegalArgumentException} from Jackson — that is
     * treated as a malformed event by the dispatcher above.
     */
    private static <T> T optionalValue(Object raw, Class<T> type) {
        if (raw == null) return null;
        return JACKSON.convertValue(raw, type);
    }

    /** Required {@code int} field reader; see {@link #requireValue}. */
    private static int intValue(Map<String, Object> payload, String key) {
        return requireValue(payload.get(key), Integer.class, "int field: " + key);
    }

    /** Required {@code boolean} field reader; see {@link #requireValue}. */
    @SuppressWarnings("SameParameterValue")
    private static boolean booleanValue(Map<String, Object> payload, String key) {
        return requireValue(payload.get(key), Boolean.class, "boolean field: " + key);
    }

    /**
     * String reader with multi-key fallback: tries each key in
     * order, returns the first non-blank value. Used when a payload
     * carries a value under one of two field names — picked cards,
     * for instance, expose both {@code cardType} and the bare
     * {@code card} name.
     */
    private static String stringValue(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            String value = optionalValue(payload.get(key), String.class);
            if (value != null && !value.isBlank()) return value;
        }
        throw new IllegalArgumentException(
                "Missing or invalid string field: " + String.join("/", keys));
    }

    /**
     * Reads a single record-shaped value out of the payload (e.g.
     * the {@code room} field carrying a {@link RoomSummaryView}).
     */
    @SuppressWarnings("SameParameterValue")
    private static <T> T recordValue(Map<String, Object> payload, String key, Class<T> type) {
        return requireValue(payload.get(key), type, key + " field");
    }

    /**
     * Reads a list of values of the given element type. Missing
     * fields return an empty list. Each element is converted via
     * Jackson, so element-shape can be either a record (RMI) or a
     * map (TCP) — uniformly.
     */
    private static <T> List<T> recordList(Map<String, Object> payload, String key, Class<T> elementType) {
        Object raw = payload.get(key);
        if (raw == null) return List.of();
        CollectionType collectionType = JACKSON.getTypeFactory()
                .constructCollectionType(List.class, elementType);
        return JACKSON.convertValue(raw, collectionType);
    }

    /**
     * Reads a {@code Map<String, Integer>} from the payload. Missing
     * fields return an empty map. Same Jackson-based decoding as
     * {@link #recordList}, supporting both RMI (real Map) and TCP
     * (deserialised LinkedHashMap) shapes uniformly. Used by
     * {@code LEADERBOARD_RESULT} for the {@code myPositions} field —
     * a map from each player's nickname to their freshly-saved rank.
     */
    @SuppressWarnings("SameParameterValue")
    private static Map<String, Integer> intMap(Map<String, Object> payload, String key) {
        Object raw = payload.get(key);
        if (raw == null) return Map.of();
        return JACKSON.convertValue(raw,
                JACKSON.getTypeFactory().constructMapType(
                        java.util.LinkedHashMap.class, String.class, Integer.class));
    }

    /**
     * RoomId with envelope fallback: looks up the {@code roomId}
     * field in the payload, falls back to the {@link
     * NetworkResponse#roomId()} carried by the envelope when absent.
     * The payload value can arrive either as a {@link RoomId} record
     * (RMI) or as a {@code Map} (TCP) — Jackson handles both.
     */
    private static RoomId roomIdOrFallback(Map<String, Object> payload, RoomId fallback) {
        RoomId fromPayload = optionalValue(payload.get("roomId"), RoomId.class);
        if (fromPayload != null) return fromPayload;
        if (fallback != null) return fallback;
        throw new IllegalArgumentException("Missing roomId");
    }
}
