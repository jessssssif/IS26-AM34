package it.polimi.ingsw.game.model.cards;

import it.polimi.ingsw.game.model.Player;

/**
 * Callback invoked by a {@link BuildingCard} when it wants to grant the
 * owning player an extra card pick (e.g. {@link it.polimi.ingsw.game.model.cards.buildings.ExtraTurn}).
 *
 * Using this interface instead of a direct reference to RoundController keeps
 * the model layer free of controller dependencies (MVC compliance).
 */
@FunctionalInterface
public interface ExtraPickCallback {

    /**
     * Called when a building grants an extra pick to {@code player}.
     * The controller implementation is responsible for pausing the normal
     * round flow and waiting for the player's extra pick message.
     *
     * @param player the player who is entitled to the extra pick
     */
    void onExtraPickRequested(Player player);
}
