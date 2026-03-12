package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 * HuntBoost building.
 * During the Hunt event, each Hunter grants 1 extra food and 1 extra PP
 * (on top of the base values from the event card).
 */
public class HuntBoost extends BuildingCard {

    public HuntBoost(CardType type, Era era, Boolean isPickable, BuildingName name, int cost) {
        super(type, era, isPickable, name, cost);
    }

    @Override
    public int getHuntFoodBonus() {
        return 1;
    }

    @Override
    public int getHuntPrestigeBonus() {
        return 1;
    }
}
