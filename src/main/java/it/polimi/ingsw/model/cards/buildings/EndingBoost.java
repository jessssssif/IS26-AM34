package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.character.Constructor;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 * EndingBoost building.
 * At end of game, grants extra PP equal to the sum of all Constructor end-game PP values
 * (effectively doubling the Constructor PP, since the Constructors also contribute their own PP).
 */
public class EndingBoost extends BuildingCard {

    public EndingBoost(CardType type, Era era, Boolean isPickable, BuildingName name, int cost) {
        super(type, era, isPickable, name, cost);
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        return player.getCharacterDeque().stream()
                .filter(c -> c instanceof Constructor)
                .mapToInt(c -> ((Constructor) c).getEndGamePrestige())
                .sum();
    }
}
