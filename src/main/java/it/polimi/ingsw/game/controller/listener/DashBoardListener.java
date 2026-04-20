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

    void onRefreshPickableCard(List<Card> upperCards, List<Card> lowerCards);

    /**
     * Chiamato da Hunt.activateEffect() al termine della risoluzione.
     * foodGained e prestigeGained contengono i delta per ogni player.
     */
    void onHuntResolved(Map<Player, Integer> foodGained, Map<Player, Integer> prestigeGained);
    /**
     * Chiamato da Ritual.activateEffect().
     * Gestisce anche il caso di parità — in quel caso winner e loser
     * possono essere la stessa lista, quindi passiamo le liste complete.
     */

    void onRitualResolved(List<Player> winners, List<Player> losers, int gainPrestige, int losePrestige);

    /**
     * Chiamato da Paintings.activateEffect().
     * Map<Player, Integer> può contenere valori negativi (perdita PP).
     */
    void onPaintingsResolved(Map<Player, Integer> prestigeChanged);
    /**
     * Chiamato da Sustentance.activateEffect() — sempre per ultimo.
     * foodPaid: quanto ha pagato ogni player
     * unfedCount: quanti personaggi non sfamati per ogni player
     * prestigeLost: PP persi per ogni player
     */
    void onSustentanceResolved(HashMap<Player, Integer> foodPaid, HashMap<Player, Integer> prestigeLost);
    // Era e fine partita
    void onNewEraStarted(Era newEra, List<BuildingCard> newEraBuildings);
    void onGameEnded(Map<Player, Integer> finalScores);
}
