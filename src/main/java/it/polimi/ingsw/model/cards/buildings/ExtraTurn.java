package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.controller.phases.PlayerController;
import it.polimi.ingsw.controller.phases.RoundController;
import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 *
 * ExtraTurn building.
 * From the moment this building is acquired, after all totems have been returned
 * to the turn order tile (but before the end-of-round phase), the player may pick
 * 1 additional Character or Building card from the upper row (paying any cost).
 *
 */
public class ExtraTurn extends BuildingCard {

    public ExtraTurn(CardType type, Era era, BuildingName name, int cost) {
        super(type, era, name, cost);
    }
    @Override
    public void extraPickCard(Player player, RoundController controller){
        controller.startExtraTurnAction(player);
    }
}
