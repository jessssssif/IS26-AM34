package it.polimi.ingsw.client.handler;

import it.polimi.ingsw.client.lobby.ClientLobbyViewAdapter;
import it.polimi.ingsw.client.match.ClientVirtualViewAdapter;
import it.polimi.ingsw.shared.lobby.RoomSummaryView;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.PlayerResourceView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Decodes inbound network events and dispatches them to typed adapters.
 */
public class ClientEventDispatcher {

    private final ClientVirtualViewAdapter virtualViewAdapter;
    private final ClientLobbyViewAdapter lobbyViewAdapter;

    public ClientEventDispatcher(
            ClientVirtualViewAdapter virtualViewAdapter,
            ClientLobbyViewAdapter lobbyViewAdapter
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

        switch (event.eventType()) {
            case "ROOM_LIST" -> lobbyViewAdapter.notifyRoomList(
                    recipientNickname,
                    listValue(payload, "rooms", RoomSummaryView.class)
            );
            case "ROOM_CREATED" -> lobbyViewAdapter.notifyRoomCreated(
                    objectValue(payload, "room", RoomSummaryView.class)
            );
            case "ROOM_UPDATED" -> lobbyViewAdapter.notifyRoomUpdated(
                    objectValue(payload, "room", RoomSummaryView.class)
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
                    listValue(payload, "players", PlayerResourceView.class),
                    intValue(payload, "upperRow"),
                    intValue(payload, "lowerRow")
            );
            case "COLOR_ASSIGNED" -> virtualViewAdapter.notifyColorAssigned(
                    recipientNickname,
                    stringValue(payload, "color")
            );
            case "COLOR_TAKEN" -> virtualViewAdapter.notifyColorTaken(
                    stringValue(payload, "color"),
                    listValue(payload, "assignedColors", String.class)
            );
            case "GAME_STARTED" -> virtualViewAdapter.notifyGameStarted(
                    listValue(payload, "turnOrder", TurnOrderEntryView.class)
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
                    listValue(payload, "upper", String.class),
                    listValue(payload, "lower", String.class)
            );
            case "CARD_PICKED" -> virtualViewAdapter.notifyCardPicked(
                    recipientNickname,
                    stringValue(payload, "cardType"),
                    intValue(payload, "food"),
                    intValue(payload, "prestige")
            );
            case "CHARACTER_ADDED" -> virtualViewAdapter.notifyCharacterAdded(
                    recipientNickname,
                    stringValue(payload, "characterType"),
                    intValue(payload, "food")
            );
            case "BUILDING_ADDED" -> virtualViewAdapter.notifyBuildingAdded(
                    recipientNickname,
                    stringValue(payload, "buildingName"),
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
                    listValue(payload, "newBuildings", String.class)
            );
            case "GAME_ENDED" -> virtualViewAdapter.notifyGameEnded(
                    listValue(payload, "scores", EndGameScoreView.class)
            );
            default -> {
                // Unknown events are ignored to keep transport compatibility simple.
            }
        }
    }

    private static int intValue(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        throw new IllegalArgumentException("Missing or invalid int field: " + key);
    }

    private static boolean booleanValue(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value instanceof Boolean b) {
            return b;
        }
        throw new IllegalArgumentException("Missing or invalid boolean field: " + key);
    }

    private static String stringValue(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value instanceof String s) {
            return s;
        }
        throw new IllegalArgumentException("Missing or invalid string field: " + key);
    }

    private static RoomId roomIdValue(Map<String, Object> payload, String key, RoomId fallback) {
        Object value = payload.get(key);
        if (value instanceof RoomId roomId) {
            return roomId;
        }
        if (value instanceof String roomIdValue) {
            return new RoomId(roomIdValue);
        }
        if (fallback != null) {
            return fallback;
        }
        throw new IllegalArgumentException("Missing roomId field: " + key);
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> listValue(Map<String, Object> payload, String key, Class<T> type) {
        Object value = payload.get(key);
        if (value == null) {
            return List.of();
        }
        if (!(value instanceof List<?> list)) {
            throw new IllegalArgumentException("Field is not a list: " + key);
        }
        for (Object element : list) {
            if (!type.isInstance(element)) {
                throw new IllegalArgumentException(
                        "List field " + key + " contains non-" + type.getSimpleName() + " elements"
                );
            }
        }
        return (List<T>) list;
    }

    private static <T> T objectValue(Map<String, Object> payload, String key, Class<T> type) {
        Object value = payload.get(key);
        if (type.isInstance(value)) {
            return type.cast(value);
        }
        throw new IllegalArgumentException("Field " + key + " is not " + type.getSimpleName());
    }
}
