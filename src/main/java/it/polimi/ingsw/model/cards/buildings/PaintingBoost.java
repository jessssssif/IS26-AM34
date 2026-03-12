package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 * PaintingBoost building.
 * During the Paintings event, this player gains 1 additional food per Artist in their tribe.
 * Queried via {@link it.polimi.ingsw.Player#getPaintingFoodBonusFromBuildings()}.
 */
public class PaintingBoost extends BuildingCard {

    public PaintingBoost(CardType type, Era era, Boolean isPickable, BuildingName name, int cost) {
        super(type, era, isPickable, name, cost);
    }

    @Override
    public int getPaintingFoodPerArtist() {
        return 1;
    }
}
