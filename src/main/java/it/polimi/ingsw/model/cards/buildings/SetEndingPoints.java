package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 * SetEndingPoints building.
 * At end of game, unconditionally grants 25 prestige points.
 */
public class SetEndingPoints extends BuildingCard {

    public SetEndingPoints(CardType type, Era era, Boolean isPickable, BuildingName name, int cost) {
        super(type, era, isPickable, name, cost);
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        return 25;
    }
}
