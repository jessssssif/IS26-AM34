package it.polimi.ingsw.shared.match;

import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;

/**
 * Network-facing game command surface, aligned with GameStateController entrypoints.
 */
public interface ServerControllerApi {

    void handleColorChoice(String nickname, Color color);

    void handleTotemPlacement(String nickname, OfferCard chosenOffer);

    void handleTotemPlacement(String nickname, int tileIndex);

    void handleExtraCardPick(String nickname, Card card);

    void handleExtraTurnSkip(String nickname);

    void handleCardPick(String nickname, Card card, boolean fromUpperRow);

    void handleTurnEnd(String nickname);
}
