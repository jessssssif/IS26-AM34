package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;

import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 * SetEndingPoints building.
 * At end of game, unconditionally grants 25 prestige points.
 */
public class SetEndingPoints extends BuildingCard {
    //TODO config
    private static final int FLAT_ENDGAME_PRESTIGE = 25;
    private int lastComputedPrestige = 0;

    public SetEndingPoints(Era era, CardType cardType, BuildingName name, int cost) {
        super(era, cardType, name, cost);
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        lastComputedPrestige = FLAT_ENDGAME_PRESTIGE;
        return lastComputedPrestige;
    }
}
