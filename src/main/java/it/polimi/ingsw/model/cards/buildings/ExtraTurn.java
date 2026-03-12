package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Era;

/**
 * ExtraTurn building.
 * From the moment this building is acquired, after all totems have been returned
 * to the turn order tile (but before the end-of-round phase), the player may pick
 * 1 additional Character or Building card from the upper row (paying any cost).
 *
 * TODO: The extra pick must be triggered by the ActionController after all players
 * have completed their turns, before EndRoundController.handle() is called.
 * This requires a dedicated phase step wired through GameStateController.
 */
public class ExtraTurn extends BuildingCard {

    public ExtraTurn(CardType type, Era era, Boolean isPickable, BuildingName name, int cost) {
        super(type, era, isPickable, name, cost);
    }
}
