package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.utility.ConfigLoader;

import java.util.Collections;

/**
 * TotemBonus building.
 * When this player's totem is returned to a slot on the turn order tile
 * that carries a food bonus, they receive 1 additional food.
 * Has no effect on the last slot (penalty slot).
 *
 * The extra food is applied in Dashboard.returnTotem(), which checks
 * {@link it.polimi.ingsw.model.Player#getTotemExtraFoodFromBuildings()}.
 */
public class TotemBonus extends BuildingCard {

    public TotemBonus(CardType type, Era era, BuildingName name, int cost) {
        super(type, era, name, cost);
    }
    @Override
    public int getTotemBonusExtraFood() {
        return ConfigLoader.getInt("totem.extra.food", 1);
    }
}
