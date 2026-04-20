package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.enums.BuildingName;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.ConfigLoader;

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
