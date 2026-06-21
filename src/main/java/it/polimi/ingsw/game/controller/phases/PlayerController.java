package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.utility.exceptions.CardPickException;

/**
 * Single player's turn: place totem on a free offer tile → pick cards
 * per the tile's allowance → return totem to the turn order tile.
 */
public class PlayerController {

    private final Dashboard dashboard;

    public PlayerController(Dashboard dashboard) {
        this.dashboard = dashboard;
    }

    // ── Step 1 ───────────────────────────────────────────────────────────────

    /**
     * Places the player's totem on the chosen free offer tile.
     * Silently logs and returns if the tile is already occupied —
     * RoundController validates availability before invoking this.
     */
    public void placeTotem(Player player, OfferCard chosenOffer) {
        if (!dashboard.isOfferCardFree(chosenOffer)) {
            System.err.println("[PlayerController] Tile already occupied — " + player.getNickname());
            return;
        }
        dashboard.placeTotem(player, chosenOffer);
    }

    // ── Step 2 ───────────────────────────────────────────────────────────────

    /**
     * Picks a single card from a row and adds it to the player's tribe.* @param player       the acting player (must not be null)
     * @param card         the card to pick (must not be null)
     * @param fromUpperRow {@code true} if the card comes from the upper row
     * @throws CardPickException if player or card is null, the player cannot
     *                           afford a building, or the card type is unsupported
     */
    public void pickCard(Player player, Card card, boolean fromUpperRow)
            throws CardPickException {

        validateArguments(player, card);

        if (card.isBuildingCard()) {
            acquireBuilding(player, (BuildingCard) card);
        } else if (card.isCharacterCard()) {
            acquireCharacter(player, (CharacterCard) card);
        } else {
            throw new CardPickException(
                    CardPickException.Reason.UNSUPPORTED_CARD_TYPE,
                    "Card type not supported for picking: " + card.getCardType()
            );
        }

        card.activateOnPickEffect(player);
        dashboard.removeCard(card, player, fromUpperRow);
    }

    // ── Step 3 ───────────────────────────────────────────────────────────────

    /**
     * Returns the player's totem to the first free slot on the turn order tile.
     * Food bonus or last-slot penalty is applied inside {@link Dashboard#returnTotem}.
     */
    public void returnTotem(Player player) {
        dashboard.returnTotem(player);
    }

    /**
     * Returns the player's totem to the last (malus) slot on the turn order
     * tile. Used for disconnected players so they never keep a good slot.
     */
    public void returnTotemToLastSlot(Player player) {
        dashboard.returnTotem(player, true);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private void validateArguments(Player player, Card card) throws CardPickException {
        if (player == null || card == null) {
            throw new CardPickException(
                    CardPickException.Reason.NULL_ARGUMENT,
                    "player and card must not be null"
            );
        }
    }

    private void acquireBuilding(Player player, BuildingCard building)
            throws CardPickException {
        if (!player.canAfford(building)) {
            throw new CardPickException(
                    CardPickException.Reason.INSUFFICIENT_FOOD,
                    "Player " + player.getNickname()
                            + " cannot afford building (cost "
                            + player.getEffectiveCost(building)
                            + ", food " + player.getFood() + ")"
            );
        }
        player.addBuildingCard(building);
    }

    private void acquireCharacter(Player player, CharacterCard character) {
        player.addCharacterCard(character);
    }
}
