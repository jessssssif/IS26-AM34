package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.listener.DashBoardListener;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.EventCard;
import it.polimi.ingsw.game.model.enums.*;
import it.polimi.ingsw.game.utility.ConfigLoader;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Central game board. Holds upper/lower rows, offer track, turn-order
 * tile, building and tribal decks. State changes fan out to listeners
 * registered via {@link #addListener}. The tribal deck holds no
 * Building cards (those live in {@code buildingDeque} and enter rows
 * at era boundaries).
 */
public class Dashboard {

    private final List<Card> upperRow;
    private final List<Card> lowerRow;
    private final OfferTrace offerTrace;
    private final List<PositionCard> leaderboard;
    private final List<Card> deque;
    private final List<BuildingCard> buildingDeque;

    private final List<BuildingCard> upperBuildingCard;
    private final List<BuildingCard> lowerBuildingCard;
    private Era lastKnownEra;

    private final List<DashBoardListener> listeners = new ArrayList<>();

    public Dashboard(List<Card> upperRow, List<Card> lowerRow, OfferTrace offerTrace, List<PositionCard> leaderboard, List<Card> deque, List<BuildingCard> buildingDeque, DashBoardListener listener, List<BuildingCard> upperBuildingCard, List<BuildingCard> lowerBuildingCard, Era lastKnownEra) {
        this.upperRow = upperRow;
        this.lowerRow = lowerRow;
        this.offerTrace = offerTrace;
        this.leaderboard = leaderboard;
        this.deque = deque;
        this.buildingDeque = buildingDeque;

        this.upperBuildingCard = upperBuildingCard;
        this.lowerBuildingCard = lowerBuildingCard;
        this.lastKnownEra = lastKnownEra;

        if (listener != null) this.listeners.add(listener);
    }

    /**
     * Buildings that were on the lower row at the moment of the last
     * era transition — i.e. the ones that got <em>discarded</em>
     * because they hadn't been bought in time. Captured by
     * {@link #setBuildingUpperRowAndLowerRow()} and read by the
     * controller so the {@code NEW_ERA} broadcast can tell players
     * exactly which buildings left the board.
     */
    private List<BuildingCard> lastDiscardedBuildings = new ArrayList<>();
    /**
     * Buildings that were on the upper row at the moment of the last
     * era transition — i.e. the ones that just <em>moved down</em>
     * to the lower row and are now available at a discount for the
     * new era.
     */
    private List<BuildingCard> lastMovedToLowerBuildings = new ArrayList<>();

    /** @see #lastDiscardedBuildings */
    public List<BuildingCard> getLastDiscardedBuildings() {
        return Collections.unmodifiableList(lastDiscardedBuildings);
    }

    /** @see #lastMovedToLowerBuildings */
    public List<BuildingCard> getLastMovedToLowerBuildings() {
        return Collections.unmodifiableList(lastMovedToLowerBuildings);
    }
    // ── Deck injection (called by PreparationController) ─────────────────────

    /**
     * Injects the full tribal deck built by CardFactory.
     * Clears any previously loaded cards.
     */
    public void setTribalDeck(List<Card> deck) {
        this.deque.clear();
        this.deque.addAll(deck);
    }
    /**
     * Injects the building decks (Era I, II, III) and immediately places
     * Era I buildings into the upper row (step 6a of setup).
     * Era II and III decks stay in {@code buildingDeque} until era transitions.
     * @param decksByEra map returned by CardFactory.buildBuildingDecks()
     */
    public void setBuildingDecks(Map<Era, List<BuildingCard>> decksByEra) {
        this.buildingDeque.clear();
        this.upperBuildingCard.clear();
        this.lowerBuildingCard.clear();

        for (Era era : Era.values()) {
            buildingDeque.addAll(decksByEra.getOrDefault(era, Collections.emptyList()));
        }

        if (!buildingDeque.isEmpty()) {
            Era firstEra = buildingDeque.get(0).getEra();
            while (!buildingDeque.isEmpty() && buildingDeque.get(0).getEra() == firstEra) {
                upperBuildingCard.add(buildingDeque.remove(0));
            }
        }

        for (DashBoardListener l : listeners) {
            l.onUpperRowRefilled(getUpperRowTotal());
        }
    }
    // ── Turn order / totem setup ─────────────────────────────────────────────

    /**
     * Initialises the turn order tile with the given color player order (randomly
     * shuffled by GameStartController). Defines the turn order for the first round.
     */
    public void initializeTurnOrderTile(List<Player> orderedPlayers) {
        for (int i = 0; i < leaderboard.size() && i < orderedPlayers.size(); i++) {
            leaderboard.get(i).setColor(orderedPlayers.get(i).getColor());
        }
    }
    /**
     * Returns players ordered by their current position on the leaderboard
     * (slot 0 first → slot n last), i.e. the Phase 1 placement order.
     * */
    public List<Player> getPlayersInTurnOrder(List<Player> players) {
        List<Player> ordered = new ArrayList<>();
        for (PositionCard slot : leaderboard) {
            if (slot.getColor() != null) {
                for (Player p : players) {
                    if (p.getColor() == slot.getColor()) {
                        ordered.add(p);
                        break;
                    }
                }
            }
        }
        return ordered;
    }

    /**
     * Returns the list of players ordered by their totem position on the offer track
     * (left to right). Used by ActionController to determine whose turn it is.
     */
    public List<Player> getPlayersInOfferOrder(List<Player> players) {
        List<Player> ordered = new ArrayList<>();
        for (OfferCard offerCard : offerTrace.getOfferCards()) {
            if (offerCard.getColor() != null) {
                for (Player player : players) {
                    if (offerCard.getColor() == player.getColor()) {
                        ordered.add(player);
                        break;
                    }
                }
            }
        }
        return ordered;
    }

    /**
     * Returns {@code true} if no other player's totem is currently on this offer tile.
     */
    public boolean isOfferCardFree(OfferCard offerCard) {
        return offerCard.getColor() == null;
    }

    /**
     * Returns the OfferCard currently occupied by the player, or null if none.
     * Used by ActionController to read the tile action (food + pick counts).
     */
    public OfferCard getOfferCardForPlayer(Player player) {
        for (OfferCard oc : offerTrace.getOfferCards()) {
            if (oc.getColor() == player.getColor()) return oc;
        }
        return null;
    }

    // ── Phase 1: Totem placement ─────────────────────────────────────────────

    /**
     * Places the player's totem on the chosen offer tile.
     * Notifies via {@link DashBoardListener#onTotemPlaced}.
     */
    public void placeTotem(Player player, OfferCard offerCard) {
        if (isOfferCardFree(offerCard)) {
            clearLeaderboardSlot(player);
            offerCard.setColor(player.getColor());
            for (DashBoardListener l : listeners) {
            l.onTotemPlaced(player, offerCard);
        }
        } else {
            System.err.println("[Dashboard] placeTotem: offer tile already occupied.");
        }
    }

    /** Clears the leaderboard slot that currently holds this player. */
    private void clearLeaderboardSlot(Player player) {
        for (PositionCard slot : leaderboard) {
            if (slot.getColor() == player.getColor()) {
                slot.setColor(null);
                return;
            }
        }
    }

    /** Removes a card from the upper (true) and lower row (false). Notifies listeners. */
    public void removeCard(Card card, Player player, boolean fromUpper) {
        if (card.isBuildingCard()) {
            BuildingCard bc = (BuildingCard) card;
            if (fromUpper) upperBuildingCard.remove(bc);
            else lowerBuildingCard.remove(bc);
        } else {
            if (fromUpper) upperRow.remove(card);
            else lowerRow.remove(card);
        }

        boolean affectsPickability = card.isBuildingCard()
                || (card.isCharacterCard()
                && card.givesDiscountOnBuildingPurchase() > 0);

        if (affectsPickability) {
            OfferCard offerCard = getOfferCardForPlayer(player);
            if (offerCard != null) {
                refreshPickableCards(player, offerCard);
            }
        }

        for (DashBoardListener l : listeners) {
            if (fromUpper) l.onCardRemovedFromUpper(card);
            else l.onCardRemovedFromLower(card);
        }
    }

    // ── Phase 3: Return totem ────────────────────────────────────────────────

    /**
     * Removes the player's totem from the offer track and places it in the first
     * free slot on the turn order tile. Applies food bonus or last-slot penalty.
     * Also applies extra food from TotemBonus buildings.
     * Notifies via onTotemReturned or onLastPositionPenalty.
     */
    public void returnTotem(Player player) {
        returnTotem(player, false);
    }

    /**
     * Returns the player's totem to the turn order tile. When {@code lastSlot}
     * is true the totem goes to the last free slot (the malus position) instead
     * of the first, so a disconnected player never keeps a good slot.
     * Applies the food bonus or last-slot penalty and notifies listeners.
     */
    public void returnTotem(Player player, boolean lastSlot) {
        // Remove the player's totem from the offer track
        for (OfferCard card : offerTrace.getOfferCards()) {
            if (card.getColor() == player.getColor()) {
                card.setColor(null);
                break;
            }
        }
        int i = lastSlot ? lastFreeSlot() : firstFreeSlot();
        if (i < 0) return;
        PositionCard slot = leaderboard.get(i);
        slot.setColor(player.getColor());
        int foodBonus = slot.getFoodBonus();
        int malus = slot.getMalus();
        if (malus < 0) {
            if (player.getFood() >= 1) {
                player.removeFood(1);
                for (DashBoardListener l : listeners) l.onTotemReturned(player, i, -1);
            } else {
                player.removePrestige(-malus); // perde 2 PP
                for (DashBoardListener l : listeners) l.onLastPositionPenalty(player);
            }
        } else {
            if (foodBonus > 0) {
                player.addFood(foodBonus + player.getTotemExtraFoodFromBuildings());
            }
            for (DashBoardListener l : listeners) l.onTotemReturned(player, i, foodBonus);
        }
    }

    private int firstFreeSlot() {
        for (int i = 0; i < leaderboard.size(); i++) {
            if (leaderboard.get(i).getColor() == null) return i;
        }
        return -1;
    }

    private int lastFreeSlot() {
        for (int i = leaderboard.size() - 1; i >= 0; i--) {
            if (leaderboard.get(i).getColor() == null) return i;
        }
        return -1;
    }

    // ── Phase 4: End of round ────────────────────────────────────────────────

    /**
     * Resolves all event cards in the lower row in the correct order:
     * same event type → Era I before Era II; Sustentance always last.
     */
    public void resolveEvents(List<Player> players) {
        for (EventCard event : extractEvents(getLowerRow())) {
            event.activateEffect(players, listeners);
        }
    }

    public boolean hasLowerRowEvents() {
        return getLowerRow().stream().anyMatch(Card::isEventCard);
    }

    public boolean hasUpperRowEvents() {
        return getUpperRow().stream().anyMatch(Card::isEventCard);
    }
    // Extract only event cards from the given row and sort them by priority.
    private List<EventCard> extractEvents(List<Card> row) {
        return row.stream()
                .filter(Card::isEventCard)
                .map(c -> (EventCard) c)
                .sorted(Comparator.comparingInt(EventCard::getPriority))
                .collect(Collectors.toList());
    }
    /**
     * Discards all Character and Event cards from the lower row.
     * Building cards remain. Notifies listeners.
     */
    public void discardLowerRow() {
        List<Card> discarded = new ArrayList<>(lowerRow);
        lowerRow.clear();
        for (DashBoardListener l : listeners) {
            l.onLowerRowDiscarded(discarded);
        }
    }

    /**
     * Moves all Character and Event cards from the upper row to the lower row.
     * Building cards remain. Notifies listeners.
     */
    public void moveUpperToLower() {
        if (lowerRow.isEmpty() && !upperRow.isEmpty()) {
            lowerRow.addAll(upperRow);
            upperRow.clear();
            for (DashBoardListener l : listeners) {
            l.onUpperRowMovedToLower(new ArrayList<>(lowerRow));
        }
        }
    }

    /**
     * Draws (numPlayers + 4) cards from the tribal deck and adds them to the
     * upper row. Events are moved to the front. Notifies listeners.
     */
    public void refillUpperRow(int numPlayers) {
        while (upperRow.size() < numPlayers + ConfigLoader.getInt("default.upper.row", 4) && !deque.isEmpty()) {
            upperRow.add(deque.remove(0));
        }
        for (DashBoardListener l : listeners) {
            l.onUpperRowRefilled(new ArrayList<>(upperRow));
        }
    }

    /**
     * Draws (numPlayers + 1) non-Event cards from the tribal deck to fill the
     * lower row. Any Event cards drawn are placed in the upper row instead.
     * Notifies listeners.
     */
    public void refillLowerRow(int numPlayers) {
        while (lowerRow.size() < numPlayers + ConfigLoader.getInt("default.lower.row", 1) && !deque.isEmpty()) {
            Card card = deque.remove(0);
            if (card.isEventCard()) {
                upperRow.add(card);
                for (DashBoardListener l : listeners) {
            l.onUpperRowRefilled(new ArrayList<>(upperRow));
        }
            } else {
                lowerRow.add(card);
            }
        }
        for (DashBoardListener l : listeners) {
            l.onLowerRowRefilled(new ArrayList<>(lowerRow));
        }
    }

    /**
     * Checks if the last draw triggered a new era and applies the era change
     * if so: moves era buildings between rows. Notifies listeners via onNewEraStarted.
     */
    public void checkAndHandleNewEra() {
        Era calculatedEra = getCurrentEra();
        if (calculatedEra != null && calculatedEra.compareTo(lastKnownEra) > 0) {
            this.lastKnownEra = calculatedEra;
            List<BuildingCard> newEraBuildings = new ArrayList<>();
            if (calculatedEra.requiresBuildingUpdate()) {
                setBuildingUpperRowAndLowerRow();
                newEraBuildings = new ArrayList<>(upperBuildingCard);
            }
            for (DashBoardListener l : listeners) {
            l.onNewEraStarted(calculatedEra, newEraBuildings);
        }
        }
    }

    public void setBuildingUpperRowAndLowerRow() {
        // Capture the era-transition shape BEFORE mutating the rows, so
        // GameStateController.onNewEraStarted can broadcast it to the
        // clients. Three lists are surfaced via getters:
        //   - lastDiscardedBuildings = what was on the lower row and is
        //                                being thrown away (unbought)
        //   - lastMovedToLowerBuildings = what was on the upper row and
        //                                 just slid down (discount-buy now)
        //   - newEraBuildings = revealed on the new upper row
        //                                 (already returned by getLowerBuildingCard()
        //                                  via Dashboard.checkAndHandleNewEra)
        lastDiscardedBuildings = new ArrayList<>(lowerBuildingCard);
        lastMovedToLowerBuildings = new ArrayList<>(upperBuildingCard);

        lowerBuildingCard.clear();

        if(!upperBuildingCard.isEmpty()) {
            lowerBuildingCard.addAll(upperBuildingCard);
            upperBuildingCard.clear();
        }

        while (!buildingDeque.isEmpty()&&buildingDeque.get(0).getEra() == lastKnownEra) {
            upperBuildingCard.add(buildingDeque.remove(0));
        }
    }

    // ── End game ─────────────────────────────────────────────────────────────

    /**
     * Resolves all visible events (both upper and lower rows) at the end of the
     * final round. Sustentance still resolves last.
     */
    public void resolveFinalRoundEvents(List<Player> players) {
        if (deque.isEmpty()) {
            List<Card> allVisible = new ArrayList<>(lowerRow);
            allVisible.addAll(upperRow);
            for (EventCard event : extractEvents(allVisible)) {
                event.activateEffect(players, listeners);
            }
        }
    }

    // ── Queries ──────────────────────────────────────────────────────────────


    public boolean isDeckEmpty() {
        return deque.isEmpty();
    }

    /**
     * Returns the lower row's pure-Card slice (events + characters).
     * Building cards on the lower row are kept separately in
     * {@link #getLowerBuildingCard()} and exposed through
     * {@link #getLowerRowTotal()} when both are needed together.
     */
    public List<Card> getLowerRow() {
        return Collections.unmodifiableList(lowerRow);
    }

    public Era getCurrentEra() {
        Era currentMaxEra = Era.I;
        for (Card card : this.upperRow){
            if (card.getEra().compareTo(currentMaxEra) > 0){
                currentMaxEra = card.getEra();
            }
        }
        return currentMaxEra;
    }

    public List<Card> getUpperRowTotal(){
        List<Card> upperRowTotal = new ArrayList<>(upperRow);
        upperRowTotal.addAll (upperBuildingCard);
        return upperRowTotal;
    }

    public List<Card> getLowerRowTotal(){
        List<Card> lowerRowTotal = new ArrayList<>(lowerRow);
        lowerRowTotal.addAll(lowerBuildingCard);
        return lowerRowTotal;
    }

    // Unified replacement for the former getPickableCardsFromUpper/Lower pair.
    /**
     * Updates all card pickability flags for the current player.* @param player              the active player
     * @param remainingUpperPicks picks still available from the upper row (tile limit - already used)
     * @param remainingLowerPicks picks still available from the lower row
     */
    public void refreshPickableCards(Player player, int remainingUpperPicks, int remainingLowerPicks) {
        List<Card> upperPickable = new ArrayList<>();
        if (remainingUpperPicks > 0) {
            for (Card card : getUpperRowTotal()) {
                if (card.isPickable(player)) upperPickable.add(card);
            }
        }

        List<Card> lowerPickable = new ArrayList<>();
        if (remainingLowerPicks > 0) {
            for (Card card : getLowerRowTotal()) {
                if (card.isPickable(player)) lowerPickable.add(card);
            }
        }

        for (DashBoardListener l : listeners) {
            l.onRefreshPickableCard(player, remainingUpperPicks, remainingLowerPicks,
                    upperPickable, lowerPickable);
        }
    }

    /**
     * Convenience overload that derives the remaining-pick counts directly
     * from the offer tile (assumes any row with picks &gt; 0 still has picks
     * available). The 3-arg variant is preferred when the controller already
     * tracks remaining picks precisely.
     */
    public void refreshPickableCards(Player player, OfferCard offerCard) {
        if (offerCard == null) return;
        refreshPickableCards(player,
                offerCard.getPicksFromUpper(),
                offerCard.getPicksFromLower());
    }

    /** Registers a listener. Same-instance duplicates are ignored. */
    public void addListener(DashBoardListener listener) {
        if (listener != null && !listeners.contains(listener)) listeners.add(listener);
    }

    /** Counterpart of {@link #addListener}. Kept for Observer API completeness. */
    @SuppressWarnings("unused")
    public void removeListener(DashBoardListener listener) {
        listeners.remove(listener);
    }

    // ── Setup API ───────────────────────────────────────────────────────────
    // Direct placement used by preparation and by tests; runtime gameplay
    // goes through removeCard / refreshLowerRow / promoteEra.

    /** Appends one or more cards to the upper row. */
    public void placeOnUpperRow(Card... cards) {
        Collections.addAll(upperRow, cards);
    }

    /** Appends one or more cards to the lower row. */
    public void placeOnLowerRow(Card... cards) {
        Collections.addAll(lowerRow, cards);
    }

    /** Appends one or more building cards to the upper building slot. */
    public void placeOnUpperBuildings(BuildingCard... buildings) {
        Collections.addAll(upperBuildingCard, buildings);
    }

    /** Appends one or more cards to the central deck. */
    public void addToDeque(Card... cards) {
        Collections.addAll(deque, cards);
    }

    /** Empties the upper row (events + characters slice). */
    public void clearUpperRow() {
        upperRow.clear();
    }

    /** Empties the lower row (events + characters slice). */
    public void clearLowerRow() {
        lowerRow.clear();
    }

    /** Empties the central deck. */
    public void clearDeque() {
        deque.clear();
    }

    // ── Getters ─────────────────────────────────────────────────────────────

    public List<Card> getUpperRow()                     { return Collections.unmodifiableList(upperRow); }
    public OfferTrace getOfferTrace()                   { return offerTrace; }
    public List<PositionCard> getLeaderboard()          { return Collections.unmodifiableList(leaderboard); }
    public List<Card> getDeque()                        { return Collections.unmodifiableList(deque); }
    public DashBoardListener getListener()              { return listeners.isEmpty() ? null : listeners.get(0); }
    public List<DashBoardListener> getListeners()       { return Collections.unmodifiableList(listeners); }
    public List<BuildingCard> getLowerBuildingCard()    { return Collections.unmodifiableList(lowerBuildingCard); }
    public List<BuildingCard> getUpperBuildingCard()    { return Collections.unmodifiableList(upperBuildingCard); }
    public List<BuildingCard> getBuildingDeque()        { return Collections.unmodifiableList(buildingDeque); }
}