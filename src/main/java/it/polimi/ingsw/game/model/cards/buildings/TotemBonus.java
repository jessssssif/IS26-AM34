package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.ConfigLoader;

/**
 * TotemBonus building. +1 food when this player's totem returns to a
 * food-bonus slot on the turn order tile (no effect on penalty slot).
 * Applied in Dashboard.returnTotem via
 * {@link it.polimi.ingsw.game.model.Player#getTotemExtraFoodFromBuildings()}.
 */
public class TotemBonus extends BuildingCard {
    public TotemBonus(Era era, CardType cardType, BuildingCardType name, int cost) {
        super(era, cardType, name, cost);
    }

    public TotemBonus(Era era, CardType cardType, BuildingCardType name, int cost, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
    }

    @Override
    public int getTotemBonusExtraFood() {
        return ConfigLoader.getInt("totem.extra.food", 1);
    }

    @Override
    protected String getEffectDescription() {
        return "Totem returns to a food-bonus slot: +1 food extra.";
    }
}
