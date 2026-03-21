package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.Player;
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
    private int lastComputedConstructorsPrestigeSum = 0;

    public EndingBoost(CardType type, Era era, BuildingName name, int cost) {
        super(type, era, name, cost);
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        lastComputedConstructorsPrestigeSum = player.getCharacterDeque().stream()
                .filter(c -> c instanceof Constructor)
                .mapToInt(c -> ((Constructor) c).getEndGamePrestige())
                .sum();
        return lastComputedConstructorsPrestigeSum;
    }

    public int getLastComputedConstructorsPrestigeSum() {
        return lastComputedConstructorsPrestigeSum;
    }
}
