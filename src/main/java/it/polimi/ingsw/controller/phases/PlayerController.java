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
 * The player's {@link it.polimi.ingsw.controller.listener.PlayerListener} is wired
 * directly on the Player object by {@link it.polimi.ingsw.controller.GameStateController},
 * so no separate PlayerListener reference is needed here.
 */
public class PlayerController {

    private final Dashboard dashboard;

    /**
     * Listener passed to all Dashboard method calls.
     * {@link it.polimi.ingsw.controller.GameStateController} implements this interface,
     * so all totem/row changes are forwarded to the view stub automatically.
     */
    private final DashBoardListener dashBoardListener;
    private final PlayerListener playerListener;

    // private final GameView view; // TODO: wire view when implementing GUI

    /**
     * @param dashboard         the game dashboard
     * @param dashBoardListener the dashboard listener (typically GameStateController)
     * @param playerListener
     */
    public PlayerController(Dashboard dashboard, DashBoardListener dashBoardListener, PlayerListener playerListener) {
        this.dashboard = dashboard;
        this.dashBoardListener = dashBoardListener;
        this.playerListener = playerListener;
    }

    // ── Step 1 ───────────────────────────────────────────────────────────────

    /**
     * Places the player's totem on the chosen free offer tile.
     * Silently returns if the tile is already occupied.
     */
    public void placeTotem(Player player, OfferCard chosenOffer) {
        if (!dashboard.isOfferCardFree(chosenOffer)) return;
        dashboard.placeTotem(player, chosenOffer, dashBoardListener);
        // → DashBoardListener.onTotemPlaced()
    }

    // ── Step 2 ───────────────────────────────────────────────────────────────

    /**
     * Picks a single card from a row and adds it to the player's tribe.
     * May be called multiple times if the offer tile allows multiple picks.
     * <p>
     * Guards:
     * <ul>
     *   <li>Card must pass {@link Card#isPickable(Player)} — EventCards always fail</li>
     *   <li>BuildingCards: player must be able to afford it</li>
     * </ul>
     * <p>
     * After adding the card, its on-pick effect is triggered (e.g. Hunter meal bonus).
     *
     * @return
     */
    public Exception pickCard(Player player, Card card, boolean fromUpperRow) throws Exception {
        if (!card.isPickable(player)) return new Exception("Player can only pick Character or Building cards");
        if (card.getCardType().equals(CardType.BUILDING)){
            BuildingCard buildingCard = (BuildingCard) card;
            if (!player.canAfford(buildingCard)) {
                player.addBuildingCard(buildingCard);
            } else {
                return new Exception("Player cannot afford this building card, chose another card");
            }
            //TODO food deducted inside addBuildingCard
            // playerListener.onBuildingCardAdded() ;
        } else if (card.getCardType().equals(CardType.CHARACTER)) {
            CharacterCard characterCard = (CharacterCard) card;
            player.addCharacterCard(characterCard);
            //playerListener.onCharacterCardAdded();
        }

        // Trigger on-pick effect (e.g. Hunter meal bonus, no-op for most cards)
        card.activateOnPickEffect(player);
        if (fromUpperRow) {
            dashboard.removeCardFromUpper(card, dashBoardListener);
        } else {
            dashboard.removeCardFromLower(card, dashBoardListener);
        }
       // dashBoardListener.onCardRemovedFromUpper();
       // dashBoardListener.onCardRemovedFromLower();
        return null;
    }

    // ── Step 3 ───────────────────────────────────────────────────────────────

    /**
     * Returns the player's totem to the first free slot on the turn order tile.
     * Food bonus or last-slot penalty is applied inside Dashboard.returnTotem().
     * Extra food from TotemBonus buildings is also applied there via
     * {@link Player#getTotemExtraFoodFromBuildings()}.
     */
    public void returnTotem(Player player) {
        dashboard.returnTotem(player, dashBoardListener);
        // → DashBoardListener.onTotemReturned() or onLastPositionPenalty()
    }
}
