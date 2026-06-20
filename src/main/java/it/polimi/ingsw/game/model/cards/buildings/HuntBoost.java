package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.ConfigLoader;

/**
 * HuntBoost building.
 * During the Hunt event, each Hunter grants 1 extra food and 1 extra PP
 * (on top of the base values from the event card).
 */
public class HuntBoost extends BuildingCard {
    public HuntBoost(Era era, CardType cardType, BuildingCardType name, int cost) {
        super(era, cardType, name, cost);
    }

    public HuntBoost(Era era, CardType cardType, BuildingCardType name, int cost, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
    }

    @Override
    public int getHuntFoodBonus() {
        return ConfigLoader.getInt("hunt.food.bonus", 1);
    }

    @Override
    public int getHuntPrestigeBonus() {
        return ConfigLoader.getInt("hunt.prestige.bonus", 1);
    }

    @Override
    protected String getEffectDescription() {
        return "During Hunt: each Hunter grants +1 food and +1 PP.";
    }
}
