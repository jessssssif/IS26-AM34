package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.utility.ConfigLoader;

/**
 * ShamanDominance building.
 * Adds 3 virtual Shaman star icons to this player's total during the Ritual event.
 * These are not real stars on cards — they are added by {@link it.polimi.ingsw.model.Player#countShamanStars()}.
 */
public class ShamanDominance extends BuildingCard {


    public ShamanDominance(Era era, CardType cardType, BuildingName name, int cost) {
        super(era, cardType, name, cost);
    }

    @Override
    public int getShamanStarBonus() {
        return ConfigLoader.getInt("shaman.star.bonus", 0);
    }
}
