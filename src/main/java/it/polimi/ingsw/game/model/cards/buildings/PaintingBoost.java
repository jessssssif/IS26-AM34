package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.ConfigLoader;

/**
 * PaintingBoost building.
 * During the Paintings event, this player gains 1 additional food per Artist in their tribe.
 */
public class PaintingBoost extends BuildingCard {
    public PaintingBoost(Era era, CardType cardType, BuildingCardType name, int cost) {
        super(era, cardType, name, cost);
    }

    public PaintingBoost(Era era, CardType cardType, BuildingCardType name, int cost, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
    }

    @Override
    public int getPaintingFoodPerArtist() {
        return ConfigLoader.getInt("painting.food.per.artist", 1);
    }

    @Override
    protected String getEffectDescription() {
        return "During Paintings: +1 food per Artist in your tribe.";
    }
}
