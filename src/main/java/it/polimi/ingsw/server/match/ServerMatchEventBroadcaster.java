package it.polimi.ingsw.server.match;

import it.polimi.ingsw.server.network.ServerConnectionRegistry;
import it.polimi.ingsw.shared.protocol.NetworkResponse;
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
 * Server-side {@link VirtualView} implementation: one instance per in-game
 * room, translating each {@code GameStateController} callback into a typed
 * {@link NetworkResponse} and pushing it to the appropriate client sink(s) via
 * {@link ServerConnectionRegistry}.
 *
 * <p>Most {@code notify*} methods are room-wide broadcasts (via
 * {@link #sendToRoom}): even when an event concerns a single player (e.g.
 * whose turn it is), every member of the room receives it so observers can
 * render the shared game state — the {@code recipientNickname} field on the
 * resulting {@link NetworkResponse} tells clients which player the event is
 * "about", as opposed to who should receive it. A handful of methods
 * (e.g. {@link #showError}, {@link #notifyColorAssigned}) are instead
 * unicast to a single connection via {@link #sendTo}, where the event is
 * meaningless to anyone but that recipient.
 *
 * @see GameEventAccumulator
 * @see it.polimi.ingsw.server.network.ServerConnectionRegistry
 */
public class ServerMatchEventBroadcaster implements VirtualView {

    private final ServerConnectionRegistry connectionRegistry;
    private final RoomId roomId;

    /**
     * @param connectionRegistry registry used to resolve client sinks for
     *                            {@link #broadcast}/{@link #sendTo}/{@link #sendToRoom}
     * @param roomId              the room this broadcaster serves; all
     *                            {@link #broadcast} and {@link #sendTo} calls
     *                            are scoped to this room
     * @throws NullPointerException if either argument is {@code null}
     */
    public ServerMatchEventBroadcaster(ServerConnectionRegistry connectionRegistry, RoomId roomId) {
        this.connectionRegistry = Objects.requireNonNull(
                connectionRegistry,
                "connectionRegistry cannot be null"
        );
        this.roomId = Objects.requireNonNull(roomId, "roomId cannot be null");
    }

    /**
     * Pushes {@code event} to every connection currently bound to this
     * broadcaster's room.
     *
     * @param event the event to deliver; its own {@code roomId}/{@code recipient}
     *               fields (if any) are not consulted for routing — only
     *               this broadcaster's {@link #roomId} matters
     */
    public void broadcast(NetworkResponse event) {
        // Match events are room-scoped by definition: a broadcaster
        // is created per room, so events without an explicit recipient
        // must reach only that room's members, never the whole server.
        for (var sink : connectionRegistry.getRoomSinks(roomId)) {
            sink.pushEvent(event);
        }
    }

    /**
     * Pushes {@code event} to the single connection registered under
     * {@code nickname} <em>within this broadcaster's room</em>. No-op if
     * {@code nickname} has no connection bound to this room.
     *
     * @param nickname the intended recipient
     * @param event    the event to deliver
     */
    public void sendTo(String nickname, NetworkResponse event) {
        // Disambiguate by room: with the multi-valued registry the same
        // nickname may map to several connections, but exactly one of
        // them is bound to this broadcaster's room.
        connectionRegistry.getSinkInRoom(nickname, roomId)
                .ifPresent(sink -> sink.pushEvent(event));
    }

    /**
     * Pushes {@code event} to every connection bound to {@code roomId}.
     * Unlike {@link #broadcast}, the target room is taken from the
     * parameter rather than this broadcaster's own {@link #roomId} — in
     * practice the two always coincide, since each broadcaster instance is
     * scoped to a single room, but this overload lets {@code notify*}
     * methods below pass {@link #roomId} explicitly for clarity.
     *
     * @param roomId room whose member connections receive {@code event}
     * @param event  the event to deliver
     */
    public void sendToRoom(RoomId roomId, NetworkResponse event) {
        for (var sink : connectionRegistry.getRoomSinks(roomId)) {
            sink.pushEvent(event);
        }
    }

    /** Unicasts an {@code ERROR} event with {@code message} to {@code recipientNickname}. */
    @Override
    public void showError(String recipientNickname, String message) {
        sendTo(recipientNickname, event("ERROR", recipientNickname, payload("message", message)));
    }

    /**
     * Broadcasts {@code PREPARATION_COMPLETE} once initial setup (board
     * rows, player resources) is ready, so clients can render the starting
     * state before the first turn begins.
     */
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

    /** Unicasts {@code COLOR_ASSIGNED} to {@code recipientNickname} with the color they were assigned. */
    @Override
    public void notifyColorAssigned(String recipientNickname, String colorName) {
        sendTo(
                recipientNickname,
                event("COLOR_ASSIGNED", recipientNickname, payload("color", colorName))
        );
    }

    /** Broadcasts {@code COLOR_TAKEN} so every client can update which colors are still available. */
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

    /** Broadcasts {@code GAME_STARTED} with the resolved turn order once color selection completes. */
    @Override
    public void notifyGameStarted(List<TurnOrderEntryView> turnOrder) {
        sendToRoom(roomId, event("GAME_STARTED", null, payload("turnOrder", turnOrder)));
    }

    /**
     * Broadcasts {@code PLACE_YOUR_TOTEM} announcing whose turn it is to
     * place their totem.
     */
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

    /** Broadcasts {@code NEW_ROUND_READY} once the previous round's bookkeeping has settled. */
    @Override
    public void notifyNewRoundReady() {
        sendToRoom(roomId, event("NEW_ROUND_READY", null, payload()));
    }

    /**
     * Broadcasts {@code YOUR_TURN} announcing whose turn it is to pick a
     * card, along with the recipient's current resources and pick
     * allowances.
     */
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

    /** Broadcasts {@code ALL_TOTEMS_PLACED} once every player has placed their totem. */
    @Override
    public void notifyAllTotemsPlaced() {
        sendToRoom(roomId, event("ALL_TOTEMS_PLACED", null, payload()));
    }

    /** Broadcasts {@code TOTEM_PLACED} reporting which player placed at which tile index. */
    @Override
    public void notifyTotemPlaced(String nickname, int tileIndex) {
        sendToRoom(
                roomId,
                event("TOTEM_PLACED", null, payload("nickname", nickname, "tileIndex", tileIndex))
        );
    }

    /** Broadcasts {@code TOTEM_RETURNED} reporting a player's totem return and resulting food bonus. */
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

    /** Broadcasts {@code LAST_POSITION_PENALTY} reporting the prestige penalty applied to the last-placed player. */
    @Override
    public void notifyLastPositionPenalty(String nickname, int prestige) {
        sendToRoom(
                roomId,
                event("LAST_POSITION_PENALTY", null, payload("nickname", nickname, "prestige", prestige))
        );
    }

    /** Broadcasts {@code CARD_REMOVED_UPPER} reporting a card type removed from the upper row. */
    @Override
    public void notifyCardRemovedFromUpper(String cardType) {
        sendToRoom(roomId, event("CARD_REMOVED_UPPER", null, payload("card", cardType)));
    }

    /** Broadcasts {@code CARD_REMOVED_LOWER} reporting a card type removed from the lower row. */
    @Override
    public void notifyCardRemovedFromLower(String cardType) {
        sendToRoom(roomId, event("CARD_REMOVED_LOWER", null, payload("card", cardType)));
    }

    /** Broadcasts {@code UPPER_MOVED_TO_LOWER} reporting how many cards moved from the upper to the lower row. */
    @Override
    public void notifyUpperMovedToLower(int movedCount) {
        sendToRoom(roomId, event("UPPER_MOVED_TO_LOWER", null, payload("count", movedCount)));
    }

    /** Broadcasts {@code LOWER_DISCARDED} reporting how many cards were discarded from the lower row. */
    @Override
    public void notifyLowerDiscarded(int discardedCount) {
        sendToRoom(roomId, event("LOWER_DISCARDED", null, payload("count", discardedCount)));
    }

    /** Broadcasts {@code UPPER_REFILLED} reporting how many new cards were dealt into the upper row. */
    @Override
    public void notifyUpperRefilled(int cardCount) {
        sendToRoom(roomId, event("UPPER_REFILLED", null, payload("count", cardCount)));
    }

    /** Broadcasts {@code LOWER_REFILLED} reporting how many new cards were dealt into the lower row. */
    @Override
    public void notifyLowerRefilled(int cardCount) {
        sendToRoom(roomId, event("LOWER_REFILLED", null, payload("count", cardCount)));
    }

    /** Broadcasts {@code PICKABLE_UPDATED} with the refreshed upper/lower row contents and remaining-pick counts. */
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

    /** Broadcasts {@code BOARD_ROWS_UPDATED} with the full current contents of both board rows. */
    @Override
    public void notifyBoardRowsUpdated(List<CardView> upperRow, List<CardView> lowerRow) {
        sendToRoom(
                roomId,
                event("BOARD_ROWS_UPDATED", null,
                        payload("upper", upperRow, "lower", lowerRow))
        );
    }

    /**
     * Broadcasts {@code OFFER_TILES_AVAILABLE} announcing whose turn it is
     * to place a totem, along with the offer tiles currently available.
     */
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

    /** Broadcasts {@code CARD_PICKED} reporting which card {@code recipientNickname} picked and its resource effects. */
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

    /** Broadcasts {@code CHARACTER_ADDED} reporting a character card added to {@code recipientNickname}'s dashboard. */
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

    /** Broadcasts {@code BUILDING_ADDED} reporting a building added to {@code recipientNickname}'s dashboard and its cost. */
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

    /** Broadcasts {@code FOOD_CHANGED} reporting {@code recipientNickname}'s updated food total. */
    @Override
    public void notifyFoodChanged(String recipientNickname, int food) {
        sendToRoom(roomId, event("FOOD_CHANGED", recipientNickname, payload("food", food)));
    }

    /** Broadcasts {@code PRESTIGE_CHANGED} reporting {@code recipientNickname}'s updated prestige total. */
    @Override
    public void notifyPrestigeChanged(String recipientNickname, int prestige) {
        sendToRoom(
                roomId,
                event("PRESTIGE_CHANGED", recipientNickname, payload("prestige", prestige))
        );
    }

    /** Broadcasts {@code NEW_ERA} reporting the new era and the buildings it added, discarded, and moved to the lower row. */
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

    /** Broadcasts {@code HUNT_RESOLVED} with the per-player results of the hunt phase. */
    @Override
    public void notifyHuntResolved(List<HuntResultView> results) {
        sendToRoom(roomId, event("HUNT_RESOLVED", null, payload("results", results)));
    }

    /** Broadcasts {@code RITUAL_RESOLVED} with the winners/losers of the ritual phase and the prestige swing applied to each. */
    @Override
    public void notifyRitualResolved(List<String> winners, List<String> losers,
                                     int gainPrestige, int losePrestige) {
        sendToRoom(roomId, event("RITUAL_RESOLVED", null,
                payload("winners", winners, "losers", losers,
                        "gainPrestige", gainPrestige, "losePrestige", losePrestige)));
    }

    /** Broadcasts {@code PAINTINGS_RESOLVED} with the per-player effects of the paintings phase. */
    @Override
    public void notifyPaintingsResolved(List<PaintingsChangeView> changes) {
        sendToRoom(roomId, event("PAINTINGS_RESOLVED", null, payload("changes", changes)));
    }

    /** Broadcasts {@code SUSTENTANCE_RESOLVED} with the per-player results of the sustentance (food upkeep) phase. */
    @Override
    public void notifySustentanceResolved(List<SustentanceResultView> results) {
        sendToRoom(roomId, event("SUSTENTANCE_RESOLVED", null, payload("results", results)));
    }

    /** Broadcasts {@code EXTRA_TURN_ACTION} announcing that {@code recipientNickname} is taking an extra turn. */
    @Override
    public void notifyExtraTurnAction(String recipientNickname) {
        // Broadcast (recipient set): non-active players see "It's X's extra turn".
        sendToRoom(roomId, event("EXTRA_TURN_ACTION", recipientNickname, payload()));
    }

    /** Broadcasts {@code EXTRA_TURN_SKIPPED} announcing that {@code recipientNickname} skipped their extra turn. */
    @Override
    public void notifyExtraTurnSkipped(String recipientNickname) {
        sendToRoom(roomId, event("EXTRA_TURN_SKIPPED", recipientNickname, payload()));
    }

    /** Broadcasts {@code TURN_ENDED} announcing that {@code recipientNickname}'s turn has ended. */
    @Override
    public void notifyTurnEnded(String recipientNickname) {
        sendToRoom(roomId, event("TURN_ENDED", recipientNickname, payload()));
    }

    /** Broadcasts {@code GAME_ENDED} with the final scores for every player. */
    @Override
    public void notifyGameEnded(List<EndGameScoreView> scores) {
        sendToRoom(roomId, event("GAME_ENDED", null, payload("scores", scores)));
    }

    /**
     * Broadcasts {@code PLAYER_DISCONNECTED}, part of the FA4 resilience
     * flow: informs remaining players that {@code nickname} has dropped,
     * e.g. so clients can render a suspension overlay.
     */
    @Override
    public void notifyPlayerDisconnected(String nickname) {
        sendToRoom(roomId, event("PLAYER_DISCONNECTED", null, payload("nickname", nickname)));
    }

    /**
     * Broadcasts {@code PLAYER_RECONNECTED}, part of the FA4 resilience
     * flow: informs remaining players that {@code nickname}
     * has rejoined, e.g. so clients can dismiss the suspension overlay.
     */
    @Override
    public void notifyPlayerReconnected(String nickname) {
        sendToRoom(roomId, event("PLAYER_RECONNECTED", null, payload("nickname", nickname)));
    }

    /**
     * Broadcasts {@code MATCH_TERMINATED} with a human-readable
     * {@code reason} (e.g. a player win, or all-but-one players
     * disconnecting per the FA4 all-but-one-disconnected timeout rule),
     * so clients can show the appropriate end-of-match screen.
     */
    @Override
    public void notifyMatchTerminated(String reason) {
        sendToRoom(roomId, event("MATCH_TERMINATED", null, payload("reason", reason)));
    }

    /**
     * Broadcasts {@code MATCH_SUSPENDED}, part of the FA4 resilience flow:
     * the match is paused (e.g. waiting on a disconnected
     * player) and clients should show a suspension overlay.
     */
    @Override
    public void notifyMatchSuspended() {
        sendToRoom(roomId, event("MATCH_SUSPENDED", null, payload()));
    }

    /**
     * Broadcasts {@code MATCH_RESUMED}, part of the FA4 resilience flow:
     * play resumes after a suspension, and clients should
     * dismiss the suspension overlay.
     */
    @Override
    public void notifyMatchResumed() {
        sendToRoom(roomId, event("MATCH_RESUMED", null, payload()));
    }

    /** Broadcasts {@code RESOLVING_ROUND_EVENTS} while end-of-round phases (hunt, ritual, etc.) are being resolved. */
    @Override
    public void notifyRoundEventsResolving() {
        sendToRoom(roomId, event("RESOLVING_ROUND_EVENTS", null, payload()));
    }

    /** Broadcasts {@code NEXT_ROUND_ACK_PENDING} listing the players whose acknowledgement is still awaited before the next round starts. */
    @Override
    public void notifyNextRoundAckPending(List<String> pendingNicknames) {
        sendToRoom(roomId, event("NEXT_ROUND_ACK_PENDING", null,
                payload("pending", pendingNicknames)));
    }

    /**
     * Builds a {@link NetworkResponse} stamped with this broadcaster's
     * {@link #roomId}.
     *
     * @param eventType         wire-protocol event name (e.g. {@code "GAME_STARTED"})
     * @param recipientNickname the player the event is "about" (not
     *                           necessarily the only recipient — see the
     *                           class-level doc), or {@code null} if the
     *                           event is not player-specific
     * @param payload           event-specific key/value data, typically
     *                           built via {@link #payload}
     * @return the constructed event, ready to push to one or more sinks
     */
    private NetworkResponse event(
            String eventType,
            String recipientNickname,
            Map<String, Object> payload
    ) {
        return new NetworkResponse(eventType, recipientNickname, roomId, payload);
    }

    /**
     * Builds an ordered payload map from alternating key/value arguments,
     * e.g. {@code payload("food", 3, "prestige", 7)}.
     *
     * @param kvPairs alternating {@code key, value, key, value, ...}
     *                arguments; keys are converted to {@link String} via
     *                {@link Objects#toString}
     * @return an insertion-ordered map suitable for {@link NetworkResponse}'s payload
     * @throws IllegalArgumentException if {@code kvPairs} has an odd length
     */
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
