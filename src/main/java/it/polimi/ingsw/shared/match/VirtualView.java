package it.polimi.ingsw.shared.match;

import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.EndGameScoreView;
import it.polimi.ingsw.shared.match.view.HuntResultView;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.PaintingsChangeView;
import it.polimi.ingsw.shared.match.view.PlayerResourceView;
import it.polimi.ingsw.shared.match.view.SustentanceResultView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.util.List;

/**
 * Strongly-typed server-to-client notification contract for in-game events.
 *
 * <p>One method per game event: every method here corresponds to exactly
 * one {@code eventType} on the wire ({@link it.polimi.ingsw.shared.protocol.NetworkEvent}),
 * with the method name matching the event constant in
 * {@link it.polimi.ingsw.client.transport.ClientEventRouter}'s dispatch
 * switch (e.g. {@code notifyCardPicked} &harr; {@code "CARD_PICKED"}).
 * Implemented on the server by {@code ServerMatchEventBroadcaster}, which
 * turns each call into a {@code NetworkEvent} addressed to one player
 * ({@code recipientNickname} non-null), or broadcast to the whole room
 * ({@code recipientNickname} omitted from the signature). On the client
 * side, {@link it.polimi.ingsw.client.match.ClientMatchEventApplier}
 * implements this interface and updates the local
 * {@code ClientMatchModel}. See
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;4.2 and &sect;5.
 */
public interface VirtualView {

    /**
     * Delivers a {@code "ERROR"} event to one client — typically a
     * rejected action (illegal move, out-of-turn request, validation
     * failure) that the server wants to surface without changing any
     * shared state.
     *
     * @param recipientNickname the player to notify
     * @param message            human-readable error description
     */
    void showError(String recipientNickname, String message);

    /**
     * Broadcasts {@code "PREPARATION_COMPLETE"} once the dashboard has been
     * built and every player has their starting resources: the signal that
     * the GameStart phase (colour choice) can begin.
     *
     * @param playerCount  number of players in the match
     * @param players      starting food/prestige for every player, in seat order
     * @param upperRowSize number of cards initially dealt to the upper board row
     * @param lowerRowSize number of cards initially dealt to the lower board row
     */
    void notifyPreparationComplete(
            int playerCount,
            List<PlayerResourceView> players,
            int upperRowSize,
            int lowerRowSize
    );

    /**
     * Unicasts {@code "COLOR_ASSIGNED"}: the recipient's
     * {@code COLOR_CHOICE} request was accepted and {@code colorName} is
     * now their totem colour for the match.
     *
     * @param recipientNickname the player whose colour was assigned
     * @param colorName          the assigned colour, a
     *                           {@code game.model.enums.Color} name
     */
    void notifyColorAssigned(String recipientNickname, String colorName);

    /**
     * Broadcasts {@code "COLOR_TAKEN"}: a player's {@code COLOR_CHOICE}
     * request for {@code colorName} was rejected because it was already
     * assigned to another player. Sent to everyone so each client can
     * keep its picker UI in sync with the colours still available.
     *
     * @param colorName       the colour that was just rejected
     * @param assignedColors  all colours assigned so far, including {@code colorName}
     */
    void notifyColorTaken(String colorName, List<String> assignedColors);

    /**
     * Broadcasts {@code "GAME_STARTED"}: every player has chosen a colour
     * and the match transitions from GameStart to the first round. Carries
     * the initial turn order so clients can render the seat/colour/food
     * layout before the first totem placement.
     *
     * @param turnOrder one entry per player, in play order
     */
    void notifyGameStarted(List<TurnOrderEntryView> turnOrder);

    /**
     * Unicasts {@code "PLACE_YOUR_TOTEM"}: it is the recipient's turn to
     * place their totem on the offer trace. {@code food}/{@code prestige}
     * are the recipient's current resources, sent so the client can render
     * them alongside the offer tiles without a separate round trip.
     *
     * @param recipientNickname the player whose turn it is
     * @param food               the player's current food
     * @param prestige           the player's current prestige
     */
    void notifyPlaceYourTotem(String recipientNickname, int food, int prestige);

    /**
     * Broadcasts {@code "NEW_ROUND_READY"}: the previous round's events have
     * been fully resolved and a new round's totem-placement phase is about
     * to begin.
     */
    void notifyNewRoundReady();

    /**
     * Unicasts {@code "YOUR_TURN"}: start of the recipient's pick-action
     * turn. {@code food}/{@code prestige} are the player's current
     * resources; {@code picksUpper}/{@code picksLower} are the pick budget
     * granted by the offer tile the player's totem occupies.
     *
     * @param recipientNickname the player whose turn it is
     * @param food       the player's current food
     * @param prestige   the player's current prestige
     * @param picksUpper picks allowed from upper row (per offer tile)
     * @param picksLower picks allowed from lower row
     * @param tileLabel  tile letter ("A".."G") identifying the offer tile
     *                    the player's totem is on
     */
    void notifyYourTurn(String recipientNickname, int food, int prestige,
                        int picksUpper, int picksLower, String tileLabel);

    /**
     * Broadcasts {@code "ALL_TOTEMS_PLACED"}: every player has placed their
     * totem on the offer trace and the round transitions from
     * totem-placement to the pick-action phase.
     */
    void notifyAllTotemsPlaced();

    /**
     * Broadcasts {@code "TOTEM_PLACED"}: {@code nickname} placed their
     * totem on offer tile {@code tileIndex}. Sent for every placement so
     * every client can render the current occupancy of the offer trace.
     *
     * @param nickname  the player who placed their totem
     * @param tileIndex the server-side index of the chosen offer tile,
     *                  matching the {@code PLACE_TOTEM} payload's {@code tileIndex}
     */
    void notifyTotemPlaced(String nickname, int tileIndex);

    /**
     * Broadcasts {@code "TOTEM_RETURNED"}: {@code nickname}'s totem has
     * been returned from the offer trace to the turn-order tile after
     * their pick-action turn, at {@code positionInOrderTile}. Some
     * turn-order positions grant a {@code foodBonus}.
     *
     * @param nickname            the player whose totem was returned
     * @param positionInOrderTile the seat position on the turn-order tile
     *                            the totem now occupies
     * @param foodBonus           food granted by landing on this turn-order
     *                            position, or {@code 0} if none
     */
    void notifyTotemReturned(String nickname, int positionInOrderTile, int foodBonus);

    /**
     * Broadcasts {@code "LAST_POSITION_PENALTY"}: {@code nickname} occupies
     * the last turn-order position this round and loses {@code prestige}
     * points as the associated penalty.
     *
     * @param nickname the affected player
     * @param prestige the prestige amount lost (always non-negative; the
     *                 client subtracts it)
     */
    void notifyLastPositionPenalty(String nickname, int prestige);

    /**
     * Broadcasts {@code "CARD_REMOVED_UPPER"}: a card of kind
     * {@code cardType} was removed from the upper board row (picked by a
     * player, or discarded as part of board upkeep).
     *
     * @param cardType identity name of the removed card (e.g. CONSTRUCTOR, WALL, HUNT)
     */
    void notifyCardRemovedFromUpper(String cardType);

    /**
     * Broadcasts {@code "CARD_REMOVED_LOWER"}: a card of kind
     * {@code cardType} was removed from the lower board row.
     *
     * @param cardType identity name of the removed card (e.g. CONSTRUCTOR, WALL, HUNT)
     */
    void notifyCardRemovedFromLower(String cardType);

    /**
     * Broadcasts {@code "UPPER_MOVED_TO_LOWER"}: at era transition,
     * {@code movedCount} cards that were left in the upper row moved down
     * to the lower row.
     *
     * @param movedCount number of cards moved
     */
    void notifyUpperMovedToLower(int movedCount);

    /**
     * Broadcasts {@code "LOWER_DISCARDED"}: at era transition,
     * {@code discardedCount} cards remaining in the lower row were
     * discarded to make room for the new era's cards.
     *
     * @param discardedCount number of cards discarded
     */
    void notifyLowerDiscarded(int discardedCount);

    /**
     * Broadcasts {@code "UPPER_REFILLED"}: {@code cardCount} new cards were
     * dealt into the upper row (after picks/discards/era transition).
     *
     * @param cardCount number of cards added to the upper row
     */
    void notifyUpperRefilled(int cardCount);

    /**
     * Broadcasts {@code "LOWER_REFILLED"}: {@code cardCount} new cards were
     * dealt into the lower row.
     *
     * @param cardCount number of cards added to the lower row
     */
    void notifyLowerRefilled(int cardCount);

    /**
     * Unicasts {@code "PICKABLE_UPDATED"}: pushes the current pickable rows
     * to the recipient. {@code remainingUpper}/{@code remainingLower}
     * expose the pick budget left on the player's tile this turn — so the
     * client can render dynamic prompts and grey out cards once the budget
     * is exhausted.
     *
     * @param remainingUpper remaining picks allowed from the upper row this turn
     * @param remainingLower remaining picks allowed from the lower row this turn
     * @param upperPickable  the upper-row cards still affordable/eligible to pick
     * @param lowerPickable  the lower-row cards still affordable/eligible to pick
     */
    void notifyPickableUpdated(int remainingUpper, int remainingLower,
                               List<CardView> upperPickable, List<CardView> lowerPickable);

    /**
     * Broadcasts {@code "BOARD_ROWS_UPDATED"}: the full physical board
     * (events and unaffordable buildings included, unlike
     * {@link #notifyPickableUpdated}), so every client can re-render the
     * board layout. Pick attempts are still validated against the
     * recipient-specific {@link #notifyPickableUpdated} snapshot.
     *
     * @param upperRow all cards currently in the upper board row
     * @param lowerRow all cards currently in the lower board row
     */
    void notifyBoardRowsUpdated(List<CardView> upperRow, List<CardView> lowerRow);

    /**
     * Unicasts {@code "OFFER_TILES_AVAILABLE"}: sent when it is the
     * recipient's turn to place their totem, delivering the full
     * offer-track snapshot so the client can render the available tiles
     * with their picks/food/occupied state.
     *
     * @param recipientNickname the player about to place their totem
     * @param tiles              one entry per offer tile, in trace order
     */
    void notifyOfferTilesAvailable(String recipientNickname, List<OfferTileView> tiles);

    /**
     * Unicasts {@code "CARD_PICKED"}: confirms that the recipient's
     * {@code PICK_CARD}/{@code EXTRA_CARD_PICK} request succeeded, and
     * reports the resources left after paying the card's cost.
     *
     * @param recipientNickname the player who made the pick
     * @param cardType           identity name of the picked card (CONSTRUCTOR / WALL / HUNT …)
     * @param card               full {@link CardView} for rich rendering
     * @param food               the player's food after paying the card's cost
     * @param prestige           the player's prestige after paying the card's cost
     */
    void notifyCardPicked(String recipientNickname, String cardType, CardView card,
                          int food, int prestige);

    /**
     * Unicasts {@code "CHARACTER_ADDED"}: the picked card was a
     * {@code CHARACTER} and has been added to the recipient's tribe.
     *
     * @param recipientNickname the player who gained the character
     * @param characterType      identity name of the character
     * @param card               full {@link CardView} so {@code show <nick>} renders details
     * @param food               the player's food after the pick
     */
    void notifyCharacterAdded(String recipientNickname, String characterType, CardView card,
                              int food);

    /**
     * Unicasts {@code "BUILDING_ADDED"}: the picked card was a
     * {@code BUILDING} and has been added to the recipient's village.
     *
     * @param recipientNickname the player who gained the building
     * @param buildingName       identity name of the building
     * @param card               the {@link CardView} of the building — full details
     *                            so {@code show <nick>} can list it with cost and era
     * @param costPaid           food cost paid for the building
     * @param food               the player's food after paying {@code costPaid}
     */
    void notifyBuildingAdded(String recipientNickname, String buildingName, CardView card,
                             int costPaid, int food);

    /**
     * Unicasts {@code "FOOD_CHANGED"}: the recipient's food total changed
     * (e.g. from a tile bonus, event resolution, or building cost) outside
     * of a {@link #notifyCardPicked}/{@link #notifyBuildingAdded} call.
     *
     * @param recipientNickname the affected player
     * @param food               the player's new food total
     */
    void notifyFoodChanged(String recipientNickname, int food);

    /**
     * Unicasts {@code "PRESTIGE_CHANGED"}: the recipient's prestige total
     * changed (e.g. from an event resolution or penalty) outside of a
     * {@link #notifyCardPicked} call.
     *
     * @param recipientNickname the affected player
     * @param prestige           the player's new prestige total
     */
    void notifyPrestigeChanged(String recipientNickname, int prestige);

    /**
     * Broadcasts {@code "NEW_ERA"}: the board has transitioned to a new
     * era. Reports which buildings entered the board, which were
     * discarded, and which moved from the upper to the lower row as part
     * of the transition (see also {@link #notifyUpperMovedToLower} and
     * {@link #notifyLowerDiscarded} for the raw counts).
     *
     * @param eraName            the new era's name
     * @param newBuildings       identity names of buildings newly introduced this era
     * @param discardedBuildings identity names of buildings discarded at the transition
     * @param movedToLower       identity names of cards moved from upper to lower row
     */
    void notifyNewEra(String eraName, List<String> newBuildings,
                      List<String> discardedBuildings, List<String> movedToLower);

    /**
     * Broadcasts {@code "HUNT_RESOLVED"}: round-end Hunt resolution. Each
     * player gains food/prestige proportional to their Hunter count (plus
     * any HuntBoost bonus). Every client receives the full per-player
     * breakdown.
     *
     * @param results one entry per player with a non-zero outcome (or all players)
     */
    void notifyHuntResolved(List<HuntResultView> results);

    /**
     * Broadcasts {@code "RITUAL_RESOLVED"}: round-end Ritual resolution.
     * Player(s) with the most Shaman stars gain {@code gainPrestige};
     * player(s) with the fewest lose {@code losePrestige} (unless shielded
     * by a RitualShield). The winners/losers lists are nicknames in the
     * order produced by the model.
     *
     * @param winners      nicknames of players gaining prestige
     * @param losers       nicknames of players losing prestige (excluding shielded players)
     * @param gainPrestige prestige gained by each winner
     * @param losePrestige prestige lost by each (unshielded) loser
     */
    void notifyRitualResolved(List<String> winners, List<String> losers,
                              int gainPrestige, int losePrestige);

    /**
     * Broadcasts {@code "PAINTINGS_RESOLVED"}: round-end Paintings
     * resolution. Each player's prestige delta is negative (penalty) when
     * they have at most {@code penaltyThreshold} Artists, or positive
     * (gain per Artist) when they have more.
     *
     * @param changes one entry per player with the resulting prestige delta
     */
    void notifyPaintingsResolved(List<PaintingsChangeView> changes);

    /**
     * Broadcasts {@code "SUSTENTANCE_RESOLVED"}: round-end Sustentance
     * resolution. Each player pays one food per Character (less Picker /
     * DiscountSustentance offsets); any character left unfed costs
     * {@code prestigeLost} PP. Always the last event resolved in the round.
     *
     * @param results one entry per player with the food paid and prestige lost
     */
    void notifySustentanceResolved(List<SustentanceResultView> results);

    /**
     * Unicasts {@code "EXTRA_TURN_ACTION"}: the recipient is granted an
     * Extra Turn (from an {@code ExtraTurn} building they own): they may
     * pick 1 additional Character or Building card from the upper row,
     * paying any cost normally, or skip via {@code SKIP_EXTRA_TURN}.
     * Triggered after every totem has been returned to the turn-order
     * tile, before round-end events resolve.
     *
     * @param recipientNickname the player granted the extra turn
     */
    void notifyExtraTurnAction(String recipientNickname);

    /**
     * Unicasts {@code "EXTRA_TURN_SKIPPED"}: the recipient declined their
     * Extra Turn opportunity (sent {@code SKIP_EXTRA_TURN}).
     *
     * @param recipientNickname the player who skipped their extra turn
     */
    void notifyExtraTurnSkipped(String recipientNickname);

    /**
     * Unicasts {@code "TURN_ENDED"}: the recipient's normal turn has
     * finished. Sent after the player has placed their totem and any
     * on-pick effects have been resolved, so the client can clear
     * interaction state and wait for the next prompt.
     *
     * @param recipientNickname the player whose turn just ended
     */
    void notifyTurnEnded(String recipientNickname);

    /**
     * Broadcasts {@code "GAME_ENDED"}: the match is over. Carries the
     * final per-player score; clients transition to the end-of-match
     * screen (see {@code docs/NETWORK_ARCHITECTURE.md} &sect;8 step 5).
     * Typically preceded by a {@code "LEADERBOARD_RESULT"} event carrying
     * {@link LeaderboardEntryView} rows.
     *
     * @param scores final food/prestige for every player
     */
    void notifyGameEnded(List<EndGameScoreView> scores);

    /**
     * Broadcasts {@code "PLAYER_DISCONNECTED"}: {@code nickname} lost its
     * connection during the match (FA4 resilience flow, see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1). The match continues;
     * the disconnected player simply will not play another turn until they
     * reconnect.
     *
     * @param nickname the player who disconnected
     */
    void notifyPlayerDisconnected(String nickname);

    /**
     * Broadcasts {@code "PLAYER_RECONNECTED"}: part of the FA4 resilience
     * flow (&sect;8.1). Informs remaining players that {@code nickname}
     * has rejoined, e.g. so clients can dismiss the suspension overlay.
     *
     * @param nickname the player who reconnected
     */
    void notifyPlayerReconnected(String nickname);

    /**
     * Broadcasts {@code "MATCH_TERMINATED"} with a human-readable
     * {@code reason} (e.g. a player win, or all-but-one players
     * disconnecting per the &sect;8.1 timeout-winner rule), so clients can
     * show the appropriate end-of-match screen.
     *
     * @param reason human-readable termination reason
     */
    void notifyMatchTerminated(String reason);

    /**
     * Broadcasts {@code "MATCH_SUSPENDED"}, part of the FA4 resilience flow
     * (&sect;8.1): the match is paused (e.g. waiting on a disconnected
     * player) and clients should show a suspension overlay.
     */
    void notifyMatchSuspended();

    /**
     * Broadcasts {@code "MATCH_RESUMED"}, part of the FA4 resilience flow
     * (&sect;8.1): the match resumes after a suspension and clients should
     * dismiss the suspension overlay.
     */
    void notifyMatchResumed();

    /**
     * Broadcasts {@code "RESOLVING_ROUND_EVENTS"}: the round-end resolution
     * phase (Hunt, Ritual, Paintings, Sustentance, ...) is starting on the
     * server. Clients can show a "resolving..." indicator until the
     * individual {@code *_RESOLVED} events arrive.
     */
    void notifyRoundEventsResolving();

    /**
     * Broadcasts {@code "NEXT_ROUND_ACK_PENDING"}: the server is waiting
     * for the listed players to send a {@code NEXT_ROUND_ACK} before
     * advancing the round (see {@link it.polimi.ingsw.shared.protocol.Action#NEXT_ROUND_ACK}).
     *
     * @param pendingNicknames nicknames of players whose acknowledgement is still awaited
     */
    void notifyNextRoundAckPending(List<String> pendingNicknames);
}
