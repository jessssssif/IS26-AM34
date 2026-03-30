package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;

import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.utility.ConfigLoader;

/**
 * SetEndingPoints building.
 * At end of game, unconditionally grants 25 prestige points.
 */
public class SetEndingPoints extends BuildingCard {
    private int lastComputedPrestige = 0;

    public SetEndingPoints(Era era, CardType cardType, BuildingName name, int cost) {
        super(era, cardType, name, cost);
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        lastComputedPrestige = ConfigLoader.getInt("flat.prestige.bonus", 25);
        return lastComputedPrestige;
    }
}
