package it.polimi.ingsw.client.transport;

import com.fasterxml.jackson.databind.ObjectMapper;
import it.polimi.ingsw.client.lobby.ClientLobbyEventApplier;
import it.polimi.ingsw.client.match.ClientMatchEventApplier;
import it.polimi.ingsw.shared.lobby.RoomPlayerView;
import it.polimi.ingsw.shared.lobby.RoomState;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.PlayerResourceView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Decodes inbound network events and dispatches them to typed adapters.
 */
public class ClientEventRouter {

    private static final ObjectMapper JACKSON = new ObjectMapper();
    private final ClientMatchEventApplier virtualViewAdapter;
    private final ClientLobbyEventApplier lobbyViewAdapter;

    public ClientEventRouter(
            ClientMatchEventApplier virtualViewAdapter,
            ClientLobbyEventApplier lobbyViewAdapter
    ) {
        this.virtualViewAdapter = Objects.requireNonNull(
                virtualViewAdapter,
                "virtualViewAdapter cannot be null"
        );
        this.lobbyViewAdapter = Objects.requireNonNull(lobbyViewAdapter, "lobbyViewAdapter cannot be null");
    }

    public void dispatchEvent(NetworkEvent event) {
        if (event == null) {
            return;
        }
        Map<String, Object> payload = event.payload() == null ? Map.of() : event.payload();
        String recipientNickname = event.recipientNickname();
        String eventType = event.eventType() == null ? "" : event.eventType().trim().toUpperCase(Locale.ROOT);

        try {
            switch (eventType) {
                case "ROOM_LIST" -> lobbyViewAdapter.notifyRoomList(
                        recipientNickname,
                        roomSummaryList(payload, "rooms")
                );
                case "ROOM_CREATED" -> lobbyViewAdapter.notifyRoomCreated(
                        roomSummaryValue(payload, "room")
                );
                case "ROOM_UPDATED" -> lobbyViewAdapter.notifyRoomUpdated(
                        roomSummaryValue(payload, "room")
                );
                case "ROOM_CLOSED" -> lobbyViewAdapter.notifyRoomClosed(
                        roomIdValue(payload, "roomId", event.roomId())
                );
                case "ROOM_JOINED" -> lobbyViewAdapter.notifyRoomJoined(
                        stringValue(payload, "nickname"),
                        roomIdValue(payload, "roomId", event.roomId())
                );
                case "ROOM_LEFT" -> lobbyViewAdapter.notifyRoomLeft(
                        stringValue(payload, "nickname"),
                        roomIdValue(payload, "roomId", event.roomId())
                );
                case "ROOM_READY_CHANGED" -> lobbyViewAdapter.notifyRoomReadyChanged(
                        stringValue(payload, "nickname"),
                        roomIdValue(payload, "roomId", event.roomId()),
                        booleanValue(payload, "ready")
                );
                case "ROOM_STARTED" -> lobbyViewAdapter.notifyRoomStarted(
                        roomIdValue(payload, "roomId", event.roomId())
                );
                case "LOBBY_ERROR" -> lobbyViewAdapter.notifyLobbyError(
                        recipientNickname,
                        stringValue(payload, "message")
                );

                case "ERROR" -> virtualViewAdapter.showError(recipientNickname, stringValue(payload, "message"));
                case "PREPARATION_COMPLETE" -> virtualViewAdapter.notifyPreparationComplete(
                        intValue(payload, "playerCount"),
                        playerResourceList(payload, "players"),
                        intValue(payload, "upperRow"),
                        intValue(payload, "lowerRow")
                );
                case "COLOR_ASSIGNED" -> virtualViewAdapter.notifyColorAssigned(
                        recipientNickname,
                        stringValue(payload, "color")
                );
                case "COLOR_TAKEN" -> virtualViewAdapter.notifyColorTaken(
                        stringValue(payload, "color"),
                        stringList(payload, "assignedColors")
                );
                case "GAME_STARTED" -> virtualViewAdapter.notifyGameStarted(
                        turnOrderList(payload, "turnOrder")
                );
                case "PLACE_YOUR_TOTEM" -> virtualViewAdapter.notifyPlaceYourTotem(
                        recipientNickname,
                        intValue(payload, "food"),
                        intValue(payload, "prestige")
                );
                case "NEW_ROUND_READY" -> virtualViewAdapter.notifyNewRoundReady();
                case "YOUR_TURN" -> virtualViewAdapter.notifyYourTurn(
                        recipientNickname,
                        intValue(payload, "food"),
                        intValue(payload, "prestige")
                );
                case "ALL_TOTEMS_PLACED" -> virtualViewAdapter.notifyAllTotemsPlaced();
                case "TOTEM_PLACED" -> virtualViewAdapter.notifyTotemPlaced(
                        stringValue(payload, "nickname"),
                        intValue(payload, "tileIndex")
                );
                case "TOTEM_RETURNED" -> virtualViewAdapter.notifyTotemReturned(
                        stringValue(payload, "nickname"),
                        intValue(payload, "position"),
                        intValue(payload, "foodBonus")
                );
                case "LAST_POSITION_PENALTY" -> virtualViewAdapter.notifyLastPositionPenalty(
                        stringValue(payload, "nickname"),
                        intValue(payload, "prestige")
                );
                case "CARD_REMOVED_UPPER" -> virtualViewAdapter.notifyCardRemovedFromUpper(
                        stringValue(payload, "card")
                );
                case "CARD_REMOVED_LOWER" -> virtualViewAdapter.notifyCardRemovedFromLower(
                        stringValue(payload, "card")
                );
                case "UPPER_MOVED_TO_LOWER" -> virtualViewAdapter.notifyUpperMovedToLower(
                        intValue(payload, "count")
                );
                case "LOWER_DISCARDED" -> virtualViewAdapter.notifyLowerDiscarded(intValue(payload, "count"));
                case "UPPER_REFILLED" -> virtualViewAdapter.notifyUpperRefilled(intValue(payload, "count"));
                case "LOWER_REFILLED" -> virtualViewAdapter.notifyLowerRefilled(intValue(payload, "count"));
                case "PICKABLE_UPDATED" -> virtualViewAdapter.notifyPickableUpdated(
                        cardViewList(payload, "upper"),
                        cardViewList(payload, "lower")
                );
                case "OFFER_TILES_AVAILABLE" -> virtualViewAdapter.notifyOfferTilesAvailable(
                        recipientNickname,
                        offerTileList(payload, "tiles")
                );
                case "CARD_PICKED" -> virtualViewAdapter.notifyCardPicked(
                        recipientNickname,
                        stringValue(payload, "cardType", "card"),
                        intValue(payload, "food"),
                        intValue(payload, "prestige")
                );
                case "CHARACTER_ADDED" -> virtualViewAdapter.notifyCharacterAdded(
                        recipientNickname,
                        stringValue(payload, "characterType", "card"),
                        intValue(payload, "food")
                );
                case "BUILDING_ADDED" -> virtualViewAdapter.notifyBuildingAdded(
                        recipientNickname,
                        stringValue(payload, "buildingName", "card"),
                        intValue(payload, "costPaid"),
                        intValue(payload, "food")
                );
                case "FOOD_CHANGED" -> virtualViewAdapter.notifyFoodChanged(
                        recipientNickname,
                        intValue(payload, "food")
                );
                case "PRESTIGE_CHANGED" -> virtualViewAdapter.notifyPrestigeChanged(
                        recipientNickname,
                        intValue(payload, "prestige")
                );
                case "NEW_ERA" -> virtualViewAdapter.notifyNewEra(
                        stringValue(payload, "era"),
                        stringList(payload, "newBuildings")
                );
                case "EXTRA_TURN_ACTION" -> virtualViewAdapter.notifyExtraTurnAction(recipientNickname);
                case "EXTRA_TURN_SKIPPED" -> virtualViewAdapter.notifyExtraTurnSkipped(recipientNickname);
                case "TURN_ENDED" -> virtualViewAdapter.notifyTurnEnded(recipientNickname);
                case "GAME_ENDED" -> virtualViewAdapter.notifyGameEnded(
                        endGameScoreList(payload, "scores")
                );
                case "LEADERBOARD_RESULT" -> virtualViewAdapter.notifyLeaderboard(
                        intValue(payload, "playerCount"),
                        leaderboardEntryList(payload, "entries")
                );
                default -> {
                    // Unknown events are ignored to keep transport compatibility simple.
                }
            }
        } catch (IllegalArgumentException ex) {
            virtualViewAdapter.showError(recipientNickname,
                    "Malformed event '" + eventType + "': " + ex.getMessage());
        }
    }

    private static int intValue(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text) {
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid int field: " + key);
            }
        }
        throw new IllegalArgumentException("Missing or invalid int field: " + key);
    }

    @SuppressWarnings("SameParameterValue")
    private static boolean booleanValue(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value instanceof Boolean b) {
            return b;
        }
        throw new IllegalArgumentException("Missing or invalid boolean field: " + key);
    }

    private static String stringValue(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            Object value = payload.get(key);
            if (value instanceof String s && !s.isBlank()) {
                return s;
            }
        }
        throw new IllegalArgumentException("Missing or invalid string field: " + String.join("/", keys));
    }

    @SuppressWarnings("SameParameterValue")
    private static RoomId roomIdValue(Map<String, Object> payload, String key, RoomId fallback) {
        Object value = payload.get(key);
        RoomId parsed = roomIdFromRaw(value);
        if (parsed != null) return parsed;
        if (fallback != null) {
            return fallback;
        }
        throw new IllegalArgumentException("Missing roomId field: " + key);
    }

    private static List<String> stringList(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException("Field is not a list: " + key);
        }
        List<String> result = new ArrayList<>();
        for (Object element : list) {
            if (!(element instanceof String text)) {
                throw new IllegalArgumentException("List field " + key + " contains non-string elements");
            }
            result.add(text);
        }
        return result;
    }

    @SuppressWarnings("SameParameterValue")
    private static RoomSummaryView roomSummaryValue(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Missing room field: " + key);
        }
        return roomSummaryFromRaw(value);
    }

    @SuppressWarnings("SameParameterValue")
    private static List<RoomSummaryView> roomSummaryList(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException("Field is not a list: " + key);
        }
        List<RoomSummaryView> rooms = new ArrayList<>();
        for (Object entry : list) {
            rooms.add(roomSummaryFromRaw(entry));
        }
        return rooms;
    }

    private static RoomSummaryView roomSummaryFromRaw(Object value) {
        if (value instanceof RoomSummaryView summary) {
            return summary;
        }
        if (!(value instanceof Map<?, ?> rawMap)) {
            throw new IllegalArgumentException("Room summary payload is invalid");
        }

        RoomId roomId = roomIdFromRaw(rawMap.get("roomId"));
        if (roomId == null) {
            throw new IllegalArgumentException("Missing roomId in room summary");
        }

        return new RoomSummaryView(
                roomId,
                rawString(rawMap.get("ownerNickname"), "ownerNickname"),
                rawInt(rawMap.get("targetPlayers"), "targetPlayers"),
                rawInt(rawMap.get("connectedPlayers"), "connectedPlayers"),
                rawInt(rawMap.get("minimumPlayersToStart"), "minimumPlayersToStart"),
                roomStateFromRaw(rawMap.get("state")),
                roomPlayerList(rawMap.get("players"))
        );
    }

    private static List<RoomPlayerView> roomPlayerList(Object rawPlayers) {
        if (rawPlayers == null) {
            return List.of();
        }
        if (!(rawPlayers instanceof List<?> list)) {
            throw new IllegalArgumentException("Room players payload is invalid");
        }
        List<RoomPlayerView> players = new ArrayList<>();
        for (Object entry : list) {
            if (entry instanceof RoomPlayerView player) {
                players.add(player);
                continue;
            }
            if (!(entry instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("Room player payload is invalid");
            }
            players.add(new RoomPlayerView(
                    rawString(map.get("nickname"), "nickname"),
                    rawBoolean(map.get("host"), "host"),
                    rawBoolean(map.get("ready"), "ready")
            ));
        }
        return players;
    }

    @SuppressWarnings("SameParameterValue")
    private static List<PlayerResourceView> playerResourceList(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException("Field is not a list: " + key);
        }

        List<PlayerResourceView> players = new ArrayList<>();
        for (Object entry : list) {
            if (entry instanceof PlayerResourceView player) {
                players.add(player);
                continue;
            }
            if (!(entry instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("Player list payload is invalid");
            }
            players.add(new PlayerResourceView(
                    rawString(map.get("nickname"), "nickname"),
                    rawInt(map.get("food"), "food"),
                    rawOptionalInt(map.get("prestige"))
            ));
        }
        return players;
    }

    @SuppressWarnings("SameParameterValue")
    private static List<TurnOrderEntryView> turnOrderList(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException("Field is not a list: " + key);
        }
        List<TurnOrderEntryView> entries = new ArrayList<>();
        for (Object entry : list) {
            if (entry instanceof TurnOrderEntryView turnOrderEntry) {
                entries.add(turnOrderEntry);
                continue;
            }
            if (!(entry instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("Turn-order payload is invalid");
            }
            entries.add(new TurnOrderEntryView(
                    rawInt(map.get("position"), "position"),
                    rawString(map.get("nickname"), "nickname"),
                    rawString(map.get("color"), "color"),
                    rawInt(map.get("food"), "food")
            ));
        }
        return entries;
    }

    @SuppressWarnings("SameParameterValue")
    private static List<EndGameScoreView> endGameScoreList(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException("Field is not a list: " + key);
        }
        List<EndGameScoreView> entries = new ArrayList<>();
        for (Object entry : list) {
            if (entry instanceof EndGameScoreView scoreView) {
                entries.add(scoreView);
                continue;
            }
            if (!(entry instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("End-game score payload is invalid");
            }
            entries.add(new EndGameScoreView(
                    rawString(map.get("nickname"), "nickname"),
                    rawInt(map.get("prestige"), "prestige"),
                    rawOptionalInt(map.get("food"))
            ));
        }
        return entries;
    }

    @SuppressWarnings("SameParameterValue")
    private static List<LeaderboardEntryView> leaderboardEntryList(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException("Field is not a list: " + key);
        }
        List<LeaderboardEntryView> entries = new ArrayList<>();
        for (Object entry : list) {
            if (entry instanceof LeaderboardEntryView lev) {
                entries.add(lev);
                continue;
            }
            if (!(entry instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("Leaderboard payload is invalid");
            }
            entries.add(new LeaderboardEntryView(
                    rawInt(map.get("rank"), "rank"),
                    rawString(map.get("nickname"), "nickname"),
                    rawInt(map.get("prestige"), "prestige"),
                    rawOptionalInt(map.get("food")),
                    map.get("gameDate") instanceof String s ? s : ""
            ));
        }
        return entries;
    }

    private static RoomId roomIdFromRaw(Object value) {
        if (value instanceof RoomId roomId) {
            return roomId;
        }
        if (value instanceof String roomIdValue && !roomIdValue.isBlank()) {
            return new RoomId(roomIdValue);
        }
        if (value instanceof Map<?, ?> map) {
            Object raw = map.get("value");
            if (raw instanceof String roomIdValue && !roomIdValue.isBlank()) {
                return new RoomId(roomIdValue);
            }
        }
        return null;
    }

    private static RoomState roomStateFromRaw(Object value) {
        if (value instanceof RoomState state) {
            return state;
        }
        if (value instanceof String stateValue) {
            try {
                return RoomState.valueOf(stateValue.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Invalid room state: " + stateValue);
            }
        }
        throw new IllegalArgumentException("Missing room state");
    }

    private static String rawString(Object value, String field) {
        if (value instanceof String text && !text.isBlank()) {
            return text;
        }
        throw new IllegalArgumentException("Missing or invalid string field: " + field);
    }

    private static int rawInt(Object value, String field) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text) {
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid int field: " + field);
            }
        }
        throw new IllegalArgumentException("Missing or invalid int field: " + field);
    }

    private static int rawOptionalInt(Object value) {
        if (value == null) {
            return 0;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text) {
            try {
                return Integer.parseInt(text);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid optional int field");
            }
        }
        throw new IllegalArgumentException("Invalid optional int field");
    }

    private static boolean rawBoolean(Object value, String field) {
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof String text) {
            return Boolean.parseBoolean(text);
        }
        throw new IllegalArgumentException("Missing or invalid boolean field: " + field);
    }

    @SuppressWarnings("unused")
    private static <T> T convertWithJackson(Object value, Class<T> type) {
        try {
            return JACKSON.convertValue(value, type);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unable to convert payload to " + type.getSimpleName(), ex);
        }
    }

    /**
     * Decodes a {@code List<CardView>} payload field. Each element may
     * arrive as a {@link CardView} record (RMI in-process) or as a
     * generic map (TCP via JSON). Both are handled.
     */
    private static List<CardView> cardViewList(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) return List.of();
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException("Field is not a list: " + key);
        }
        List<CardView> result = new ArrayList<>();
        for (Object element : list) {
            switch (element) {
                case CardView cv -> result.add(cv);
                case Map<?, ?> map -> result.add(JACKSON.convertValue(map, CardView.class));
                // Backward-compat: a legacy server may still send plain names.
                // Wrap them as a CardView with UNKNOWN kind; the CLI renders
                // the name anyway.
                case String text -> result.add(
                        new CardView(text, "UNKNOWN", null, null, null, new LinkedHashMap<>()));
                case null -> throw new IllegalArgumentException(
                        "List field " + key + " contains a null element");
                default -> throw new IllegalArgumentException(
                        "List field " + key + " contains an unsupported element: " + element);
            }
        }
        return result;
    }

    /**
     * Decodes a {@code List<OfferTileView>} payload field — same dual
     * shape (record or map) as {@link #cardViewList}.
     */
    @SuppressWarnings("SameParameterValue")
    private static List<OfferTileView> offerTileList(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) return List.of();
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException("Field is not a list: " + key);
        }
        List<OfferTileView> result = new ArrayList<>();
        for (Object element : list) {
            if (element instanceof OfferTileView ov) {
                result.add(ov);
            } else if (element instanceof Map<?, ?>) {
                result.add(JACKSON.convertValue(element, OfferTileView.class));
            } else {
                throw new IllegalArgumentException(
                        "List field " + key + " contains an unsupported element: " + element);
            }
        }
        return result;
    }
}
