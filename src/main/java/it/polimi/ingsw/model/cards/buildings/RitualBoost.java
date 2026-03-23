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

    public RitualBoost(CardType type, Era era, BuildingName name, int cost) {
        super(type, era, name, cost);
    }

    @Override
    public int applyRitualBoost(int prestige, boolean singleWinner){
        return singleWinner ? prestige * 2 : prestige;
    }
}
