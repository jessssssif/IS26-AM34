package it.polimi.ingsw.game.controller.listener;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;

public interface PlayerListener {
    // Carte
    void onCharacterCardAdded(Player player, CharacterCard card);
    /** @param actualCost the food actually paid after Constructor discounts */
    void onBuildingCardAdded(Player player, BuildingCard card, int actualCost);
    // Risorse
    void onFoodChanged(Player player, int newFood);
    void onPrestigeChanged(Player player, int newPrestige);

    /**
     * Called when a building updates internal end-game effect state during
     * scoring computation. The controller can forward this to the view layer.
     *
     * @param player the building owner
     * @param building the building that updated its internal state
     * @param computedPrestige the building contribution computed for end-game scoring
     */
    void onEndGameBuildingEffectComputed(Player player, BuildingCard building, int computedPrestige);
}
