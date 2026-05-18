package it.polimi.ingsw.server.match;

import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.shared.protocol.NetworkEvent;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.match.VirtualView;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.HuntResultView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.PaintingsChangeView;
import it.polimi.ingsw.shared.match.view.PlayerResourceView;
import it.polimi.ingsw.shared.match.view.SustentanceResultView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Server-side VirtualView that dispatches typed notifications to client sinks.
 */
public class ServerMatchEventBroadcaster implements VirtualView {

    private final ServerConnectionRegistry connectionRegistry;
    private final RoomId roomId;

    public ServerMatchEventBroadcaster(ServerConnectionRegistry connectionRegistry, RoomId roomId) {
        this.connectionRegistry = Objects.requireNonNull(
                connectionRegistry,
                "connectionRegistry cannot be null"
        );
        this.roomId = Objects.requireNonNull(roomId, "roomId cannot be null");
    }

    public void broadcast(NetworkEvent event) {
        // Match events are room-scoped by definition: a broadcaster
        // is created per room, so events without an explicit recipient
        // must reach only that room's members, never the whole server.
        for (var sink : connectionRegistry.getRoomSinks(roomId)) {
            sink.pushEvent(event);
        }
    }

    public void sendTo(String nickname, NetworkEvent event) {
        // Disambiguate by room: with the multi-valued registry the same
        // nickname may map to several connections, but exactly one of
        // them is bound to this broadcaster's room.
        connectionRegistry.getSinkInRoom(nickname, roomId)
                .ifPresent(sink -> sink.pushEvent(event));
    }

    public void sendToRoom(RoomId roomId, NetworkEvent event) {
        for (var sink : connectionRegistry.getRoomSinks(roomId)) {
            sink.pushEvent(event);
        }
    }

    @Override
    public void showError(String recipientNickname, String message) {
        sendTo(recipientNickname, event("ERROR", recipientNickname, payload("message", message)));
    }

    @Override
    public void notifyPreparationComplete(
            int playerCount,
            List<PlayerResourceView> players,
            int upperRowSize,
            int lowerRowSize
    ) {
        sendToRoom(
                roomId,
                event(
                        "PREPARATION_COMPLETE",
                        null,
                        payload(
                                "playerCount", playerCount,
                                "players", players,
                                "upperRow", upperRowSize,
                                "lowerRow", lowerRowSize
                        )
                )
        );
    }

    @Override
    public void notifyColorAssigned(String recipientNickname, String colorName) {
        sendTo(
                recipientNickname,
                event("COLOR_ASSIGNED", recipientNickname, payload("color", colorName))
        );
    }

    @Override
    public void notifyColorTaken(String colorName, List<String> assignedColors) {
        sendToRoom(
                roomId,
                event(
                        "COLOR_TAKEN",
                        null,
                        payload("color", colorName, "assignedColors", assignedColors)
                )
        );
    }

    @Override
    public void notifyGameStarted(List<TurnOrderEntryView> turnOrder) {
        sendToRoom(roomId, event("GAME_STARTED", null, payload("turnOrder", turnOrder)));
    }

    @Override
    public void notifyPlaceYourTotem(String recipientNickname, int food, int prestige) {
        // Broadcast to the whole room so non-active players can render
        // "It's <X>'s turn to place" — the {@code recipient} field tells
        // everyone whose turn it is. {@code food}/{@code prestige} only
        // matter to the recipient; observers ignore them in the applier.
        sendToRoom(
                roomId,
                event(
                        "PLACE_YOUR_TOTEM",
                        recipientNickname,
                        payload("food", food, "prestige", prestige)
                )
        );
    }

    @Override
    public void notifyNewRoundReady() {
        sendToRoom(roomId, event("NEW_ROUND_READY", null, payload()));
    }

    @Override
    public void notifyYourTurn(String recipientNickname, int food, int prestige,
                               int picksUpper, int picksLower, String tileLabel) {
        // Broadcast to the whole room so non-active players can render
        // "It's <X>'s turn to pick" — the {@code recipient} field
        // tells everyone whose turn it is.
        sendToRoom(
                roomId,
                event(
                        "YOUR_TURN",
                        recipientNickname,
                        payload(
                                "food", food,
                                "prestige", prestige,
                                "picksUpper", picksUpper,
                                "picksLower", picksLower,
                                "tileLabel", tileLabel
                        )
                )
        );
    }

    @Override
    public void notifyAllTotemsPlaced() {
        sendToRoom(roomId, event("ALL_TOTEMS_PLACED", null, payload()));
    }

    @Override
    public void notifyTotemPlaced(String nickname, int tileIndex) {
        sendToRoom(
                roomId,
                event("TOTEM_PLACED", null, payload("nickname", nickname, "tileIndex", tileIndex))
        );
    }

    @Override
    public void notifyTotemReturned(String nickname, int positionInOrderTile, int foodBonus) {
        sendToRoom(
                roomId,
                event(
                        "TOTEM_RETURNED",
                        null,
                        payload("nickname", nickname, "position", positionInOrderTile, "foodBonus", foodBonus)
                )
        );
    }

    @Override
    public void notifyLastPositionPenalty(String nickname, int prestige) {
        sendToRoom(
                roomId,
                event("LAST_POSITION_PENALTY", null, payload("nickname", nickname, "prestige", prestige))
        );
    }

    @Override
    public void notifyCardRemovedFromUpper(String cardType) {
        sendToRoom(roomId, event("CARD_REMOVED_UPPER", null, payload("card", cardType)));
    }

    @Override
    public void notifyCardRemovedFromLower(String cardType) {
        sendToRoom(roomId, event("CARD_REMOVED_LOWER", null, payload("card", cardType)));
    }

    @Override
    public void notifyUpperMovedToLower(int movedCount) {
        sendToRoom(roomId, event("UPPER_MOVED_TO_LOWER", null, payload("count", movedCount)));
    }

    @Override
    public void notifyLowerDiscarded(int discardedCount) {
        sendToRoom(roomId, event("LOWER_DISCARDED", null, payload("count", discardedCount)));
    }

    @Override
    public void notifyUpperRefilled(int cardCount) {
        sendToRoom(roomId, event("UPPER_REFILLED", null, payload("count", cardCount)));
    }

    @Override
    public void notifyLowerRefilled(int cardCount) {
        sendToRoom(roomId, event("LOWER_REFILLED", null, payload("count", cardCount)));
    }

    @Override
    public void notifyPickableUpdated(int remainingUpper, int remainingLower,
                                      List<CardView> upperPickable, List<CardView> lowerPickable) {
        sendToRoom(
                roomId,
                event("PICKABLE_UPDATED", null,
                        payload("remainingUpper", remainingUpper, "remainingLower", remainingLower,
                                "upper", upperPickable, "lower", lowerPickable))
        );
    }

    @Override
    public void notifyBoardRowsUpdated(List<CardView> upperRow, List<CardView> lowerRow) {
        sendToRoom(
                roomId,
                event("BOARD_ROWS_UPDATED", null,
                        payload("upper", upperRow, "lower", lowerRow))
        );
    }

    @Override
    public void notifyOfferTilesAvailable(String recipientNickname, List<OfferTileView> tiles) {
        // Broadcast to the whole room so every client can show the
        // current placement state, but the {@code recipient} field
        // tells everyone whose turn it is.
        sendToRoom(
                roomId,
                event("OFFER_TILES_AVAILABLE", recipientNickname, payload("tiles", tiles))
        );
    }

    @Override
    public void notifyCardPicked(String recipientNickname, String cardType, CardView card,
                                 int food, int prestige) {
        sendToRoom(
                roomId,
                event(
                        "CARD_PICKED",
                        recipientNickname,
                        payload("cardType", cardType, "card", card,
                                "food", food, "prestige", prestige)
                )
        );
    }

    @Override
    public void notifyCharacterAdded(String recipientNickname, String characterType, CardView card,
                                     int food) {
        sendToRoom(
                roomId,
                event(
                        "CHARACTER_ADDED",
                        recipientNickname,
                        payload("characterType", characterType, "card", card, "food", food)
                )
        );
    }

    @Override
    public void notifyBuildingAdded(String recipientNickname, String buildingName, CardView card,
                                    int costPaid, int food) {
        sendToRoom(
                roomId,
                event(
                        "BUILDING_ADDED",
                        recipientNickname,
                        payload("buildingName", buildingName, "card", card,
                                "costPaid", costPaid, "food", food)
                )
        );
    }

    @Override
    public void notifyFoodChanged(String recipientNickname, int food) {
        sendToRoom(roomId, event("FOOD_CHANGED", recipientNickname, payload("food", food)));
    }

    @Override
    public void notifyPrestigeChanged(String recipientNickname, int prestige) {
        sendToRoom(
                roomId,
                event("PRESTIGE_CHANGED", recipientNickname, payload("prestige", prestige))
        );
    }

    @Override
    public void notifyNewEra(String eraName, List<String> newBuildings,
                             List<String> discardedBuildings, List<String> movedToLower) {
        sendToRoom(
                roomId,
                event("NEW_ERA", null, payload(
                        "era", eraName,
                        "newBuildings", newBuildings,
                        "discarded", discardedBuildings,
                        "movedToLower", movedToLower))
        );
    }

    @Override
    public void notifyHuntResolved(List<HuntResultView> results) {
        sendToRoom(roomId, event("HUNT_RESOLVED", null, payload("results", results)));
    }

    @Override
    public void notifyRitualResolved(List<String> winners, List<String> losers,
                                     int gainPrestige, int losePrestige) {
        sendToRoom(roomId, event("RITUAL_RESOLVED", null,
                payload("winners", winners, "losers", losers,
                        "gainPrestige", gainPrestige, "losePrestige", losePrestige)));
    }

    @Override
    public void notifyPaintingsResolved(List<PaintingsChangeView> changes) {
        sendToRoom(roomId, event("PAINTINGS_RESOLVED", null, payload("changes", changes)));
    }

    @Override
    public void notifySustentanceResolved(List<SustentanceResultView> results) {
        sendToRoom(roomId, event("SUSTENTANCE_RESOLVED", null, payload("results", results)));
    }

    @Override
    public void notifyExtraTurnAction(String recipientNickname) {
        // Broadcast (recipient set): non-active players see "It's X's extra turn".
        sendToRoom(roomId, event("EXTRA_TURN_ACTION", recipientNickname, payload()));
    }

    @Override
    public void notifyExtraTurnSkipped(String recipientNickname) {
        sendToRoom(roomId, event("EXTRA_TURN_SKIPPED", recipientNickname, payload()));
    }

    @Override
    public void notifyTurnEnded(String recipientNickname) {
        sendToRoom(roomId, event("TURN_ENDED", recipientNickname, payload()));
    }

    @Override
    public void notifyGameEnded(List<EndGameScoreView> scores) {
        sendToRoom(roomId, event("GAME_ENDED", null, payload("scores", scores)));
    }

    @Override
    public void notifyPlayerDisconnected(String nickname) {
        sendToRoom(roomId, event("PLAYER_DISCONNECTED", null, payload("nickname", nickname)));
    }

    @Override
    public void notifyPlayerReconnected(String nickname) {
        sendToRoom(roomId, event("PLAYER_RECONNECTED", null, payload("nickname", nickname)));
    }

    @Override
    public void notifyMatchTerminated(String reason) {
        sendToRoom(roomId, event("MATCH_TERMINATED", null, payload("reason", reason)));
    }

    @Override
    public void notifyMatchSuspended() {
        sendToRoom(roomId, event("MATCH_SUSPENDED", null, payload()));
    }

    @Override
    public void notifyMatchResumed() {
        sendToRoom(roomId, event("MATCH_RESUMED", null, payload()));
    }

    @Override
    public void notifyRoundEventsResolving() {
        sendToRoom(roomId, event("ROUND_EVENTS_RESOLVING", null, payload()));
    }

    @Override
    public void notifyNextRoundAckPending(List<String> pendingNicknames) {
        sendToRoom(roomId, event("NEXT_ROUND_ACK_PENDING", null,
                payload("pending", pendingNicknames)));
    }

    private NetworkEvent event(
            String eventType,
            String recipientNickname,
            Map<String, Object> payload
    ) {
        return new NetworkEvent(eventType, recipientNickname, roomId, payload);
    }

    private static Map<String, Object> payload(Object... kvPairs) {
        if (kvPairs.length % 2 != 0) {
            throw new IllegalArgumentException("payload key/value pairs must be even");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        for (int i = 0; i < kvPairs.length; i += 2) {
            String key = Objects.toString(kvPairs[i]);
            payload.put(key, kvPairs[i + 1]);
        }
        return payload;
    }
}
