package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.ConfigLoader;

/**
 * ShamanDominance building.
 * Adds 3 virtual Shaman star icons to this player's total during the Ritual event.
 * These are not real stars on cards — they are added by {@link it.polimi.ingsw.game.model.Player#countShamanStars()}.
 */
public class ShamanDominance extends BuildingCard {


    public ShamanDominance(Era era, CardType cardType, BuildingCardType name, int cost) {
        super(era, cardType, name, cost);
    }

    public ShamanDominance(Era era, CardType cardType, BuildingCardType name, int cost, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
    }

    @Override
    public int getShamanStarBonus() {
        return ConfigLoader.getInt("shaman.star.bonus", 0);
    }

    @Override
    protected String getEffectDescription() {
        return "Adds 3 virtual Shaman star icons to your total during Ritual.";
    }
}
