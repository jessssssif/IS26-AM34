package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

/**
 * EndingBoost building.
 * At end of game, grants extra Prestige equal to the sum of all Constructor end-game PP values
 * (effectively doubling the Constructor Prestige, since the Constructors also contribute their own PP).
 * Plus the printed {@code basePrestige} on the card (default 0).
 */
public class EndingBoost extends BuildingCard {
    public EndingBoost(Era era, CardType cardType, BuildingCardType name, int cost) {
        super(era, cardType, name, cost);
    }

    public EndingBoost(Era era, CardType cardType, BuildingCardType name, int cost, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        int constructorContribution = player.getCharacterDeque().stream()
                .mapToInt(c -> c.getEndGamePrestige(player))
                .sum();
        return super.calculateEndGamePrestige(player) + constructorContribution;
    }

    @Override
    protected String getEffectDescription() {
        return "End of game: matches the total end-game PP earned by your Constructors.";
    }
}
