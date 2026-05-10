package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.ExtraPickCallback;
import it.polimi.ingsw.game.model.enums.BuildingName;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

/**
 * ExtraTurn building.
 * <p>
 * Once all totems have been returned to the turn order tile (but before the
 * end-of-round event phase), the owner may pick 1 additional Character or
 * Building card from the upper row, paying any cost normally.
 * <p>
 * Trigger point (per rulebook appendix):
 * "dopo aver risolto tutte le azioni (una volta che tutti i Totem sono
 *  tornati sulla tessera Ordine di Turno) e prima della fase Fine del Round"
 * <p>
 * The callback is supplied by RoundController so that the model does not
 * import any controller class directly.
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
