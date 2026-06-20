package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

/**
 * RitualBoost building.
 * During the Ritual event, if this player is the sole winner (most stars, no tie),
 * the PP gained are doubled.
 * If PP are shared with another player (tie for most stars), this building has no effect.
 */
public class RitualBoost extends BuildingCard {
    public RitualBoost(Era era, CardType cardType, BuildingCardType name, int cost) {
        super(era, cardType, name, cost);
    }

    public RitualBoost(Era era, CardType cardType, BuildingCardType name, int cost, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
    }

    @Override
    public int applyRitualBoost(int prestige, boolean singleWinner){
        return singleWinner ? prestige * 2 : prestige;
    }

    @Override
    protected String getEffectDescription() {
        return "Ritual: if you are the sole winner (most stars, no tie), PP gained are doubled.";
    }
}
