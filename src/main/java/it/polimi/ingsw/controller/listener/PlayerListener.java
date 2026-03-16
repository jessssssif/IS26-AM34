package it.polimi.ingsw.controller.listener;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.CharacterCard;

public interface PlayerListener {
    // Carte
    void onCharacterCardAdded(Player player, CharacterCard card);
    /** @param actualCost the food actually paid after Constructor discounts */
    void onBuildingCardAdded(Player player, BuildingCard card, int actualCost);
    // Risorse
    void onFoodChanged(Player player, int newFood);
    void onPrestigeChanged(Player player, int newPrestige);
}
