package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 * RitualBoost building.
 * During the Ritual event, if this player is the sole winner (most stars, no tie),
 * the PP gained are doubled.
 * If PP are shared with another player (tie for most stars), this building has no effect.
 */
public class RitualBoost extends BuildingCard {

    public RitualBoost(CardType type, Era era, Boolean isPickable, BuildingName name, int cost) {
        super(type, era, isPickable, name, cost);
    }

    @Override
    public boolean isRitualBoost() {
        return true;
    }
}
