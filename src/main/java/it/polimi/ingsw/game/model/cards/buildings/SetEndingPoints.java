package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.ConfigLoader;

/**
 * SetEndingPoints building. End of game: unconditional +basePrestige
 * (4-arg ctor: default from {@code flat.prestige.bonus} config;
 * 5-arg ctor: value from card JSON).
 */
public class SetEndingPoints extends BuildingCard {
    public SetEndingPoints(Era era, CardType cardType, BuildingCardType name, int cost) {
        super(era, cardType, name, cost, ConfigLoader.getInt("flat.prestige.bonus", 25));
    }

    public SetEndingPoints(Era era, CardType cardType, BuildingCardType name, int cost, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
    }

    @Override
    protected String getEffectDescription() {
        return "End of game: +" + getBasePrestige() + " PP, unconditional.";
    }
}
