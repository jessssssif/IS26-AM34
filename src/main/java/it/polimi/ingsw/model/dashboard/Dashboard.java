package it.polimi.ingsw.model.dashboard;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.cards.EventCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.utility.CardUtility;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Represents the central game board (dashboard).
 *
 * Holds the upper row, lower row, offer track, turn order tile, building decks,
 * and the tribal deck. All state-changing operations notify the {@link DashBoardListener}.
 *
 * @invariant The tribal deck ({@code deque}) must not contain Building cards —
 *            buildings live in {@code buildingDeque} and are placed directly
 *            into the rows at era boundaries.
 */
public class Dashboard {

    private final List<Card> upperRow;
    private final List<Card> lowerRow;
    private final OfferTrace offerTrace;
    private final List<PositionCard> leaderboard;
    private final List<Card> deque;
    private final List<BuildingCard> buildingDeque;

    public Dashboard(List<Card> upperRow, List<Card> lowerRow, OfferTrace offerTrace, List<PositionCard> leaderboard, List<Card> deque, List<BuildingCard> buildingDeque, DashBoardListener listener) {
        this.upperRow = upperRow;
        this.lowerRow = lowerRow;
        this.offerTrace = offerTrace;
        this.leaderboard = leaderboard;
        this.deque = deque;
        this.buildingDeque = buildingDeque;
        this.listener = listener;
    }

    /** Single observer for all dashboard-level model changes. */

    private DashBoardListener listener;

    // ── Listener wiring ──────────────────────────────────────────────────────

    /**
     * Sets the dashboard listener. Called once during setup by
     * {@link it.polimi.ingsw.controller.GameStateController}.
     */
    public void setListener(DashBoardListener listener) {
        this.listener = listener;
    }

    // ── Turn order / totem setup ─────────────────────────────────────────────

    /**
     * Initialises the turn order tile with the given player order (randomly shuffled
     * by {@link it.polimi.ingsw.controller.phases.GameStartController}).
     * Defines the turn order for the first round.
     */
    public void initializeTurnOrderTile(List<Player> orderedPlayers) {
        // TODO: implement
    }

    /**
     * Returns the list of players ordered by their totem position on the offer track
     * (left to right). Used by ActionController to determine whose turn it is.
     */
    public List<Player> getPlayersInOfferOrder() {
        // TODO: implement
        return List.of();
    }

    /**
     * Returns {@code true} if no other player's totem is currently on this offer tile.
     */
    public boolean isOfferCardFree(OfferCard offerCard) {
        // TODO: implement
        return false;
    }

    // ── Phase 1: Totem placement ─────────────────────────────────────────────

    /**
     * Places the player's totem on the chosen offer tile.
     * Notifies the listener via {@link DashBoardListener#onTotemPlaced}.
     */
    public void placeTotem(Player player, OfferCard offerCard, DashBoardListener listener) {
        // TODO: implement
    }

    // ── Phase 2: Card picks ──────────────────────────────────────────────────

    /** Returns the cards pickable from the upper row for a given offer tile. */
    public List<Card> getPickableCardsFromUpper(OfferCard offerCard) {
        // TODO: implement
        return List.of();
    }

    /** Returns the cards pickable from the lower row for a given offer tile. */
    public List<Card> getPickableCardsFromLower(OfferCard offerCard) {
        // TODO: implement
        return List.of();
    }

    /** Removes a card from the upper row. Notifies listener. */
    public void removeCardFromUpper(Card card, DashBoardListener listener) {
        upperRow.remove(card);
        if (listener != null) listener.onCardRemovedFromUpper(card);
    }

    /** Removes a card from the lower row. Notifies listener. */
    public void removeCardFromLower(Card card, DashBoardListener listener) {
        lowerRow.remove(card);
        if (listener != null) listener.onCardRemovedFromLower(card);
    }

    // ── Phase 3: Return totem ────────────────────────────────────────────────

    /**
     * Removes the player's totem from the offer track and places it in the first
     * free slot on the turn order tile. Applies food bonus or last-slot penalty.
     * Also applies extra food from TotemBonus buildings via
     * {@link Player#getTotemExtraFoodFromBuildings()}.
     * Notifies listener via onTotemReturned or onLastPositionPenalty.
     */
    public void returnTotem(Player player, DashBoardListener listener) {
        // TODO: implement
    }

    // ── Phase 4: End of round ────────────────────────────────────────────────

    /**
     * Resolves all event cards in the lower row in the correct order:
     * same event type → Era I before Era II; Sustentance always last.
     */
    public void resolveEvents(List<Player> players) {
        List<EventCard> events = getLowerRow().stream()
                .filter(c -> c.getCardType() == CardType.EVENT)
                .map(c -> (EventCard) c)
                .sorted(Comparator.comparingInt(EventCard::getPriority))
                .collect(Collectors.toList());
        for (EventCard event : events) {
            event.activateEffect(players, listener);
        }
    }

    /**
     * Discards all Character and Event cards from the lower row.
     * Building cards remain in place.
     * Notifies listener.
     */
    public void discardLowerRow(DashBoardListener listener) {
        // TODO: implement
    }

    /**
     * Moves all Character and Event cards from the upper row to the lower row.
     * Building cards remain in place.
     * Notifies listener.
     */
    public void moveUpperToLower(DashBoardListener listener) {
        // TODO: implement
    }

    /**
     * Draws (numPlayers + 4) cards from the tribal deck and adds them to the upper row.
     * Notifies listener.
     */
    public void refillUpperRow(int numPlayers, DashBoardListener listener) {
        // TODO: implement
    }

    /**
     * Checks if the last draw triggered a new era. If so, applies the era change:
     * discards old-era buildings from lower row (Era III only), moves new-era
     * buildings into position.
     * Notifies listener via onNewEraStarted if triggered.
     */
    public void checkAndHandleNewEra(DashBoardListener listener) {
        // TODO: implement
    }

    // ── End game ─────────────────────────────────────────────────────────────

    /**
     * Resolves all visible events (both upper and lower rows) at the end of the
     * final round. Sustentance still resolves last.
     */
    public void resolveFinalRoundEvents(List<Player> players, DashBoardListener listener) {
        // TODO: implement — collect events from both rows, sort, resolve
    }

    // ── Queries ──────────────────────────────────────────────────────────────

    public boolean isUpperRowEmpty() {
        return upperRow.isEmpty();
    }

    public boolean isDeckEmpty() {
        return deque.isEmpty();
    }

    /** Returns an unmodifiable view of the upper row. */
    public List<Card> getUpperRow() {
        return List.copyOf(upperRow);
    }

    /** Returns an unmodifiable view of the lower row. */
    public List<Card> getLowerRow() {
        return List.copyOf(lowerRow);
    }

    public Era getCurrentEra() {
        // TODO: implement
        return Era.I;
    }
}
