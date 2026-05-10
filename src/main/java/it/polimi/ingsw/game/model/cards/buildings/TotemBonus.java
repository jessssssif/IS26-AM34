package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.ConfigLoader;

/**
 * TotemBonus building.
 * When this player's totem is returned to a slot on the turn order tile
 * that carries a food bonus, they receive 1 additional food.
 * Has no effect on the last slot (penalty slot).
 * <p>
 * The extra food is applied in Dashboard.returnTotem(), which checks
 * {@link it.polimi.ingsw.game.model.Player#getTotemExtraFoodFromBuildings()}.
 */
public class TotemBonus extends BuildingCard {
    public TotemBonus(Era era, CardType cardType, BuildingName name, int cost) {
        super(era, cardType, name, cost);
    }

    public TotemBonus(Era era, CardType cardType, BuildingName name, int cost, int basePrestige) {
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
