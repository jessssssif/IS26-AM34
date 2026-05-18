package it.polimi.ingsw.client.match;

import it.polimi.ingsw.game.model.enums.Color;

/**
 * Client-side in-game command contract. Picks are 1-based positions
 * matching the display the player sees. Validation throws
 * {@link IllegalArgumentException} with user-readable messages.
 */
public interface ClientMatchController {

    void chooseColor(Color color);

    void placeTotem(int letterOrder);

    void pickCardByPosition(boolean fromUpperRow, int position);

    void pickExtraCardByPosition(boolean fromUpperRow, int position);

    void endTurn();

    void skipExtraTurn();

    /** Tells the server this client has read the round-end resolution
     *  overlay and is ready for the next round. The server holds the
     *  round until every connected player has acked. */
    void sendNextRoundAck();
}
