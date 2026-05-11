package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.ExtraPickCallback;
import it.polimi.ingsw.game.model.enums.BuildingName;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

/**
 * ExtraTurn building. After all totems return (before end-of-round
 * events), the owner picks 1 additional Character/Building from the
 * upper row, paying normally. Callback injected by RoundController so
 * the model has no controller dependency.
 */
public class ExtraTurn extends BuildingCard {
    public ExtraTurn(Era era, CardType cardType, BuildingName name, int cost) {
        super(era, cardType, name, cost);
    }

    public ExtraTurn(Era era, CardType cardType, BuildingName name, int cost, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
    }

    @Override
    public void extraPickCard(Player player, ExtraPickCallback callback) {
        callback.onExtraPickRequested(player);
    }

    @Override
    protected String getEffectDescription() {
        return "End of round, before events: pick 1 extra card from the upper row.";
    }
}
