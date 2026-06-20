package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

/**
 * RitualShield building.
 * During the Ritual Shamanic event, prevents this player from losing PP
 * even if they have the fewest star icons.
 */
public class RitualShield extends BuildingCard {
    public RitualShield(Era era, CardType cardType, BuildingCardType name, int cost) {
        super(era, cardType, name, cost);
    }

    public RitualShield(Era era, CardType cardType, BuildingCardType name, int cost, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
    }

    @Override
    public boolean isRitualShield() {
        return true;
    }

    @Override
    protected String getEffectDescription() {
        return "Ritual: shields you from PP loss when you have the fewest stars.";
    }
}
