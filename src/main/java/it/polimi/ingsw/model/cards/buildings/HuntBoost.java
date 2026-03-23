package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.utility.ConfigLoader;

/**
 * HuntBoost building.
 * During the Hunt event, each Hunter grants 1 extra food and 1 extra PP
 * (on top of the base values from the event card).
 */
public class HuntBoost extends BuildingCard {

    public HuntBoost(CardType type, Era era, BuildingName name, int cost) {
        super(type, era, name, cost);
    }

    @Override
    public int getHuntFoodBonus() {
        return ConfigLoader.getInt("extra.food", 0);
    }

    @Override
    public int getHuntPrestigeBonus() {
        return ConfigLoader.getInt("extra.prestige", 0);
    }
}
