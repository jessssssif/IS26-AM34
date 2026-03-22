package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.controller.listener.PlayerListener;
import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.model.enums.CardType;

/**
 * Handles a single player's turn within a round.
 *
 * A turn consists of:
 * <ol>
 *   <li><b>Place totem</b>: the player picks a free offer tile</li>
 *   <li><b>Pick cards</b>: the player takes cards as allowed by their offer tile</li>
 *   <li><b>Return totem</b>: the totem goes back to the turn order tile</li>
 * </ol>
 *
 */
public class PlayerController {

    private final Dashboard dashboard;
    private final DashBoardListener dashBoardListener;
    private final PlayerListener playerListener;

    public PlayerController(Dashboard dashboard,
                            DashBoardListener dashBoardListener,
                            PlayerListener playerListener) {
        this.dashboard         = dashboard;
        this.dashBoardListener = dashBoardListener;
        this.playerListener    = playerListener;
    }

    // ── Step 1 ───────────────────────────────────────────────────────────────

    /**
     * Places the player's totem on the chosen free offer tile.
     * Silently returns if the tile is already occupied.
     */
    public void placeTotem(Player player, OfferCard chosenOffer) {
        if (!dashboard.isOfferCardFree(chosenOffer)) {
            System.err.println("[PlayerController] Tile already occupied — " + player.getNickname());
            return;
        }
        dashboard.placeTotem(player, chosenOffer, dashBoardListener);
        // → DashBoardListener.onTotemPlaced()
    }

    // ── Step 2 ───────────────────────────────────────────────────────────────

    /**
     * Picks a single card from a row and adds it to the player's tribe.
     * May be called multiple times if the offer tile allows multiple picks.
     *
     * Guards:
     * <ul>
     *   <li>Card must be CHARACTER or BUILDING (EventCards are always rejected).</li>
     *   <li>BuildingCards: player must have enough food (canAfford).</li>
     * </ul>
     *
     * After adding the card its on-pick effect is triggered (e.g. Hunter meal bonus).
     *
     */
    public void pickCard(Player player, Card card, boolean fromUpperRow) throws Exception {
        //TODO card not pickable in the begin

        if (card.getCardType() == CardType.BUILDING) {
            BuildingCard buildingCard = (BuildingCard) card;
            if (!player.canAfford(buildingCard)) {
                //TODO exception message not good for client
                throw new Exception("Player " + player.getNickname()
                        + " cannot afford building card (cost "
                        + player.getEffectiveCost(buildingCard) + ", food "
                        + player.getFood() + ").");
            }
            player.addBuildingCard(buildingCard);
            // food deducted inside addBuildingCard; listener notified there

        }  else if (card.getCardType() == CardType.CHARACTER) {
            CharacterCard characterCard = (CharacterCard) card;
            player.addCharacterCard(characterCard);
            // listener notified inside addCharacterCard
        }

        // Trigger on-pick effect (e.g. Hunter meal bonus; no-op for most cards)
        card.activateOnPickEffect(player);

        // Remove from the appropriate row and notify listener
        if (fromUpperRow) {
            dashboard.removeCardFromUpper(card, player, dashBoardListener);
        } else {
            dashboard.removeCardFromLower(card, player, dashBoardListener);
        }
    }

    // ── Step 3 ───────────────────────────────────────────────────────────────

    /**
     * Returns the player's totem to the first free slot on the turn order tile.
     * Food bonus or last-slot penalty is applied inside {@link Dashboard#returnTotem}.
     */
    public void returnTotem(Player player) {
        dashboard.returnTotem(player, dashBoardListener);
        // → DashBoardListener.onTotemReturned() or onLastPositionPenalty()
    }
}