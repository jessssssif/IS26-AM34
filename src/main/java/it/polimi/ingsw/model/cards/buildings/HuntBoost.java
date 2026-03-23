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

    public HuntBoost(CardType type, Era era, BuildingName name, int cost) {
        super(type, era, name, cost);
    }

    //TODO config for 1 food and 1 prestige
    @Override
    public int getHuntFoodBonus() {
        return 1;
    }

    @Override
    public int getHuntPrestigeBonus() {
        return 1;
    }
}
