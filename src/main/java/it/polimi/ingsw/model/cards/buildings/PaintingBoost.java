package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;

import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.utility.ConfigLoader;

/**
 * PaintingBoost building.
 * During the Paintings event, this player gains 1 additional food per Artist in their tribe.
 */
public class PaintingBoost extends BuildingCard {
    public PaintingBoost(Era era, CardType cardType, BuildingName name, int cost) {
        super(era, cardType, name, cost);
    }

    @Override
    public int getPaintingFoodPerArtist() {
        return ConfigLoader.getInt("painting.food.per.artist", 1);
    }
}
