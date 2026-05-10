package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.ConfigLoader;

/**
 * SetEndingPoints building.
 * At end of game, unconditionally grants the printed {@code basePrestige}
 * (typically 25 — the wreath value on the card).
 *
 * <p>The 4-arg constructor reads the default prestige value from
 * {@code config.properties} (key {@code flat.prestige.bonus}); the 5-arg
 * constructor takes the value explicitly, as parsed from the card JSON.
 */
public class SetEndingPoints extends BuildingCard {
    public SetEndingPoints(Era era, CardType cardType, BuildingName name, int cost) {
        super(era, cardType, name, cost, ConfigLoader.getInt("flat.prestige.bonus", 25));
    }

    public SetEndingPoints(Era era, CardType cardType, BuildingName name, int cost, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
    }

    @Override
    protected String getEffectDescription() {
        return "End of game: +" + getBasePrestige() + " PP, unconditional.";
    }
}
