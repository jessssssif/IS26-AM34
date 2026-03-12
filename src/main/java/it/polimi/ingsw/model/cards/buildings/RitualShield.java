package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 * RitualShield building.
 * During the Ritual Shamanic event, prevents this player from losing PP
 * even if they have the fewest star icons.
 */
public class RitualShield extends BuildingCard {

    public RitualShield(CardType type, Era era, Boolean isPickable, BuildingName name, int cost) {
        super(type, era, isPickable, name, cost);
    }

    @Override
    public boolean isRitualShield() {
        return true;
    }
}
