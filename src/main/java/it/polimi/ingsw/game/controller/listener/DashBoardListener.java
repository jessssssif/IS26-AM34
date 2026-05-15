package it.polimi.ingsw.game.controller.listener;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public interface DashBoardListener {

    // Totem
    void onTotemPlaced(Player player, OfferCard offerCard);
    void onTotemReturned(Player player, int positionInOrderTile, int foodBonus);
    void onLastPositionPenalty(Player player);

    // File carte
    void onCardRemovedFromUpper(Card card);
    void onCardRemovedFromLower(Card card);
    void onUpperRowMovedToLower(List<Card> movedCards);
    void onLowerRowDiscarded(List<Card> discardedCards);
    void onUpperRowRefilled(List<Card> newCards);
    void onLowerRowRefilled(List<Card> newCards);

    // Risoluzione eventi

    void onRefreshPickableCard(Player player, int remainingUpperPicks, int remainingLowerPicks,
                               List<Card> upperCards, List<Card> lowerCards);

    /**
     * Called by Hunt.activateEffect() after resolution.
     * foodGained and prestigeGained contain the per-player deltas.
     */
    void onHuntResolved(Map<Player, Integer> foodGained, Map<Player, Integer> prestigeGained);
    /**
     * Called by Ritual.activateEffect().
     * Handles the tie case — when all players are tied, the same list may
     * appear as both winners and losers, so complete lists are always passed.
     */

    void onRitualResolved(List<Player> winners, List<Player> losers, int gainPrestige, int losePrestige);

    /**
     * Called by Paintings.activateEffect().
     * The map may contain negative values (prestige loss).
     */
    void onPaintingsResolved(Map<Player, Integer> prestigeChanged);
    /**
     * Called by Sustentance.activateEffect() — always resolved last.
     * foodPaid:      food each player paid this round
     * prestigeLost:  prestige points lost per player for unpaid characters
     */
    void onSustentanceResolved(HashMap<Player, Integer> foodPaid, HashMap<Player, Integer> prestigeLost);
    // Era e fine partita
    void onNewEraStarted(Era newEra, List<BuildingCard> newEraBuildings);
    void onGameEnded(Map<Player, Integer> finalScores);
}
