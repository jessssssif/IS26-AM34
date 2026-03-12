package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 * ShamanDominance building.
 * Adds 3 virtual Shaman star icons to this player's total during the Ritual event.
 * These are not real stars on cards — they are added by {@link it.polimi.ingsw.Player#countShamanStars()}.
 */
public class ShamanDominance extends BuildingCard {

    public ShamanDominance(CardType type, Era era, Boolean isPickable, BuildingName name, int cost) {
        super(type, era, isPickable, name, cost);
    }

    @Override
    public int getShamanStarBonus() {
        return 3;
    }
}
