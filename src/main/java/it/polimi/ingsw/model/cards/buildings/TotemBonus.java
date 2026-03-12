package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 * TotemBonus building.
 * When this player's totem is returned to a slot on the turn order tile
 * that carries a food bonus, they receive 1 additional food.
 * Has no effect on the last slot (penalty slot).
 *
 * The extra food is applied in Dashboard.returnTotem(), which checks
 * {@link it.polimi.ingsw.Player#getTotemExtraFoodFromBuildings()}.
 */
public class TotemBonus extends BuildingCard {

    public TotemBonus(CardType type, Era era, Boolean isPickable, BuildingName name, int cost) {
        super(type, era, isPickable, name, cost);
    }

    @Override
    public int getTotemBonusExtraFood() {
        return 1;
    }
}
