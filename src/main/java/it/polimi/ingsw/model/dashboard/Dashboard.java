package it.polimi.ingsw.model.dashboard;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.EventCard;
import it.polimi.ingsw.model.enums.*;
import it.polimi.ingsw.utility.CardUtility;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Represents the central game board (dashboard).
 *
 * Holds the upper row, lower row, offer track, turn order tile, building decks,
 * and the tribal deck. All state-changing operations notify {@link #listener}.
 *
 * Design: the listener is set once by GameStateController and is used internally
 * by all methods. No method accepts a listener parameter — all notifications
 * go through the single registered observer.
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

    private List<BuildingCard> upperBuildingCard;
    private List<BuildingCard> lowerBuildingCard;
    private Era lastKnownEra = Era.I;

    /** Single observer for all dashboard-level model changes. */
    private DashBoardListener listener;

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

        this.listener = listener;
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
     *
     * Era II and III decks stay in {@code buildingDeque} until era transitions.
     *
     * @param decksByEra map returned by CardFactory.buildBuildingDecks()
     */
    public void setBuildingDecks(Map<Era, List<BuildingCard>> decksByEra) {
        this.buildingDeque.clear();
        this.upperBuildingCard.clear();
        this.lowerBuildingCard.clear();
        // Add Era I first so index-0 draws are always Era I cards
        for (Era era : new Era[]{Era.I, Era.II, Era.III}) {
            List<BuildingCard> cards = decksByEra.getOrDefault(era, Collections.emptyList());
            this.buildingDeque.addAll(cards);
        }
        // Place Era I buildings into the upper row immediately (rulebook step 6a)
        while (!buildingDeque.isEmpty() && buildingDeque.get(0).getEra() == Era.I) {
            upperBuildingCard.add(buildingDeque.remove(0));
        }
        if (listener != null) {
            listener.onUpperRowRefilled(getUpperRowTotal());
        }
    }

    // ── Turn order / totem setup ─────────────────────────────────────────────

    /**
     * Initialises the turn order tile with the given color player order (randomly
     * shuffled by GameStartController). Defines the turn order for the first round.
     */
    public void initializeTurnOrderTile(List<Player> orderedPlayers) {;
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
            if (listener != null) {
                listener.onTotemPlaced(player, offerCard);
            }
        } else {
            System.err.println("Error: The offered card is already taken!");//debug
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
    // ── Phase 2: Card picks ──────────────────────────────────────────────────
// TODO DA DECIDERE QUALE SCEGLIERE :
    // DUPLICAZIONE DEL METODO REFRESH
    // USO RFRESH NEL METODO "removeCardFromUpper / Lower "
    // DA DECISIONE :  EVENTUALE DI CANCELLARE UNA DELLE DUE DUBLICAZIONI.

    /** Returns the cards pickable from the upper row for a given offer tile. */
   /*  public List<Card> getPickableCardsFromUpper(OfferCard offerCard, Player player) {
        List<Card> pickableCards = new ArrayList<>();
        if (offerCard.getPicksFromUpper() > 0) {
            for (Card card : getUpperRowTotal()) {
                if (card.getCardType() != CardType.EVENT && card.isPickable(player)) {
                    if (card.getCardType() == CardType.BUILDING) {
                        BuildingCard building = (BuildingCard) card;
                        int playerFood = player.getFood();
                        int finalCost = Math.max(0, building.getCost() - player.getTotalConstructorDiscount());

                        if (playerFood >= finalCost) {
                            pickableCards.add(card);
                        }
                    } else if (card.isPickable(player)) {
                        pickableCards.add(card);
                    }
                }
            }
        } else {
            System.err.println(" You can't take the card from upper row");
        }
        return pickableCards;
    }*/

    /** Returns the cards pickable from the lower row for a given offer tile. */
    /* public List<Card> getPickableCardsFromLower(OfferCard offerCard, Player player) {
        List<Card> pickableCards = new ArrayList<>();

        if (offerCard.getPicksFromLower() > 0) {
            for (Card card : getLowerRowTotal()) {
                if (card.getCardType() != CardType.EVENT && card.isPickable(player)) {
                    //TODO building card con costo maggiore di cibo restituisce false}
                    if (card.getCardType() == CardType.BUILDING) {
                        BuildingCard building = (BuildingCard) card;
                        int playerFood = player.getFood();
                        int finalCost = Math.max(0, building.getCost() - player.getTotalConstructorDiscount());

                        if (playerFood >= finalCost) {
                            pickableCards.add(card);
                        }
                    } else if (card.isPickable(player)) {
                        pickableCards.add(card);
                    }
                }
            }
        } else {
            System.err.println(" You can't take the card from the lower row");
        }
         return pickableCards;
    }*/

    /** Removes a card from the upper (true) and lower row (false). Notifies listener. */
    public void removeCard(Card card, Player player, boolean fromUpper) {
        if (card.getCardType() == CardType.BUILDING) {
            if (fromUpper) upperBuildingCard.remove(card);
            else lowerBuildingCard.remove(card);
        } else {
            if (fromUpper) upperRow.remove(card);
            else lowerRow.remove(card);
        }

        boolean affectsPickability = card.getCardType() == CardType.BUILDING
                || (card.getCardType() == CardType.CHARACTER
                && card.givesDiscountOnBuildingPurchase() > 0);

        if (affectsPickability) {
            OfferCard offerCard = getOfferCardForPlayer(player);
            if (offerCard != null) {
                refreshPickableCards(player, offerCard);
            }
        }

        if (listener != null) {
            if (fromUpper) listener.onCardRemovedFromUpper(card);
            else listener.onCardRemovedFromLower(card);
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
        //remove form offer track
        for (OfferCard card : offerTrace.getOfferCards()) {
            if (card.getColor() == player.getColor()) {
                card.setColor(null);
                break;
            }
        }
        int foodBonus = 0;
        for (int i = 0; i < leaderboard.size(); i++) {
            PositionCard slot = leaderboard.get(i);
            if (slot.getColor() == null) {
                slot.setColor(player.getColor());
                foodBonus = slot.getFoodBonus();
                int malus = slot.getMalus();
                if (malus < 0) {
                    if (player.getFood() >= 1) {
                        player.removeFood(1);
                        if (listener != null) listener.onTotemReturned(player, i, -1);
                    } else {
                        player.removePrestige(-malus); // perde 2 PP
                        if (listener != null) listener.onLastPositionPenalty(player);
                    }
                } else {
                    if(foodBonus > 0) {
                        player.addFood(foodBonus + player.getTotemExtraFoodFromBuildings());
                    }
                    if (listener != null) listener.onTotemReturned(player, i, foodBonus);
                }
                break;
            }
        }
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
     * Building cards remain. Notifies listener.
     */
    public void discardLowerRow() {
        List<Card> discarded = new ArrayList<>(lowerRow);
        lowerRow.clear();
        if (listener != null) {
            listener.onLowerRowDiscarded(discarded);
        }
    }

    /**
     * Moves all Character and Event cards from the upper row to the lower row.
     * Building cards remain. Notifies listener.
     */
    public void moveUpperToLower() {
        if (lowerRow.isEmpty() && !upperRow.isEmpty()) {
            lowerRow.addAll(upperRow);
            upperRow.clear();
            if (listener != null) {
                listener.onUpperRowMovedToLower(new ArrayList<>(lowerRow));
            }
        }
    }

    /**
     * Draws (numPlayers + 4) cards from the tribal deck and adds them to the
     * upper row. Events are moved to the front. Notifies listener.
     */
    public void refillUpperRow(int numPlayers) {
        while (upperRow.size() < numPlayers + 4 && !deque.isEmpty()) {
            upperRow.add(deque.remove(0));
        }
        // Reorder: events first, then characters
        int eventInsertPos = 0;
        for (int i = 0; i < upperRow.size(); i++) {
            Card card = upperRow.get(i);
            if (card.getCardType() == CardType.EVENT) {
                upperRow.remove(i);
                upperRow.add(eventInsertPos, card);
                eventInsertPos++;
                i--;
            }
        }
        if (listener != null) {
            listener.onUpperRowRefilled(new ArrayList<>(upperRow));
        }
    }

    /**
     * Draws (numPlayers + 1) non-Event cards from the tribal deck to fill the
     * lower row. Any Event cards drawn are placed in the upper row instead.
     * Notifies listener.
     */
    public void refillLowerRow(int numPlayers) {
        while (lowerRow.size() < numPlayers + 1 && !deque.isEmpty()) {
            Card card = deque.remove(0);
            if (card.getCardType() == CardType.EVENT) {
                upperRow.add(card);
                if (listener != null) {
                    listener.onUpperRowRefilled(new ArrayList<>(upperRow));
                }
            } else {
                lowerRow.add(card);
            }
        }
        if (listener != null) {
            listener.onLowerRowRefilled(new ArrayList<>(lowerRow));
        }
    }

    /**
     * Checks if the last draw triggered a new era and applies the era change
     * if so: moves era buildings between rows. Notifies listener via onNewEraStarted.
     */
    public void checkAndHandleNewEra() {
        Era calculatedEra = getCurrentEra();
        if (calculatedEra != null && calculatedEra.compareTo(lastKnownEra) > 0) {
            this.lastKnownEra = calculatedEra;
            List<BuildingCard> newEraBuildings = new ArrayList<>();
            if (calculatedEra == Era.II || calculatedEra == Era.III) {
                setBuildingUpperRowAndLowerRow();
                newEraBuildings = new ArrayList<>(lowerBuildingCard);
            }
            if (listener != null) {
                listener.onNewEraStarted(calculatedEra, newEraBuildings);
            }
        }
    }

    public void setBuildingUpperRowAndLowerRow() {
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
            List<EventCard> events = Stream.concat(lowerRow.stream(), upperRow.stream())
                    .filter(c -> c.getCardType() == CardType.EVENT)
                    .map(c -> (EventCard) c)
                    .sorted(Comparator.comparingInt(EventCard::getPriority))
                    .collect(Collectors.toList());
            for (EventCard event : events) {
                event.activateEffect(players, listener);
            }
        }
    }

    // ── Queries ──────────────────────────────────────────────────────────────


    public boolean isDeckEmpty() {
        return deque.isEmpty();
    }

    /** Returns an unmodifiable view of the lower row. */
    public List<Card> getLowerRow() {
        return List.copyOf(lowerRow);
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

    // STESSA FUNZIONALITà DELLA getPickableCardsFromUpper /lower --> Unisco in una unica funzione
    /** Upadates all card pikability flags for the current player **/
    public void refreshPickableCards(Player player, OfferCard offerCard) {
        if (offerCard == null) return;

        List<Card> upperPickable = new ArrayList<>();
        if (offerCard.getPicksFromUpper() > 0) {
            for (Card card : getUpperRowTotal()) {
                if (card.isPickable(player)) upperPickable.add(card);
            }
        }

        List<Card> lowerPickable = new ArrayList<>();
        if (offerCard.getPicksFromLower() > 0) {
            for (Card card : getLowerRowTotal()) {
                if (card.isPickable(player)) lowerPickable.add(card);
            }
        }

        if (listener != null) {
            listener.onRefreshPickableCard(upperPickable, lowerPickable);
        }
    }

    /**
     * Sets the dashboard listener. Called once during setup by GameStateController.
     */
    public void setListener(DashBoardListener listener) {
        this.listener = listener;
    }

    // ── Getters ──────────────────────────────────────────────────────────────

    public List<Card> getUpperRow() { return upperRow; }
    public OfferTrace getOfferTrace() { return offerTrace; }
    public List<PositionCard> getLeaderboard() { return leaderboard; }
    public List<Card> getDeque() { return deque; }
    public List<BuildingCard> getBuildingDeque() { return buildingDeque; }
    public List<BuildingCard> getUpperBuildingCard() { return upperBuildingCard; }
    public List<BuildingCard> getLowerBuildingCard() { return lowerBuildingCard; }
    public Era getLastKnownEra() { return lastKnownEra; }
    public DashBoardListener getListener() { return listener; }
}
