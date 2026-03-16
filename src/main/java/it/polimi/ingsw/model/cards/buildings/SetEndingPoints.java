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

    public SetEndingPoints(CardType type, Era era, BuildingName name, int cost) {
        super(type, era, name, cost);
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        return 25;
    }
}
