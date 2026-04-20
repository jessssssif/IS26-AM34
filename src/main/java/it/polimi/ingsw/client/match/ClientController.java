package it.polimi.ingsw.client.match;

import it.polimi.ingsw.game.model.enums.Color;

/**
 * Client-side in-game command contract.
 */
public interface ClientController {

    void chooseColor(Color color);

    void placeTotem(int tileIndex);

    void pickCard(String cardType, String cardName, boolean fromUpperRow);

    void pickExtraCard(String cardType, String cardName);

    void endTurn();

    void skipExtraTurn();
}

