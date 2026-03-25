package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;

import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 * EndingBoost building.
 * At end of game, grants extra Prestige equal to the sum of all Constructor end-game PP values
 * (effectively doubling the Constructor Prestige, since the Constructors also contribute their own PP).
 */
public class EndingBoost extends BuildingCard {
    public EndingBoost(Era era, CardType cardType, BuildingName name, int cost) {
        super(era, cardType, name, cost);
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        return player.getCharacterDeque().stream()
                .mapToInt(c -> c.getEndGamePrestige(player))
                .sum();
    }
}
