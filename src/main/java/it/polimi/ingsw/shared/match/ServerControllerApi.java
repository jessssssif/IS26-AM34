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

    void handleExtraCardPick(String nickname, Card card);

    void handleExtraCardPickByPosition(String nickname, int position);

    void handleExtraTurnSkip(String nickname);

    void handleCardPick(String nickname, Card card, boolean fromUpperRow);

    void handleCardPickByPosition(String nickname, boolean fromUpperRow, int position);

    void handleTurnEnd(String nickname);

    void handleNextRoundAck(String nickname);
}
