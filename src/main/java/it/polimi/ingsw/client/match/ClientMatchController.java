package it.polimi.ingsw.client.match;

import it.polimi.ingsw.game.model.enums.Color;

/**
 * Client-side in-game command contract. All pick operations are
 * position-based: the caller passes the 1-based on-board index the
 * player saw on the display.
 *
 * <p>{@link #placeTotem} validates the {@code letterOrder} against
 * the model's last broadcast tile snapshot before sending.
 *
 * <p>All validation throws {@link IllegalArgumentException} with a
 * user-readable message; CLI/GUI layers surface that to the user.
 */
public interface ClientMatchController {

    void chooseColor(Color color);

    void placeTotem(int letterOrder);

    void pickCardByPosition(boolean fromUpperRow, int position);

    void pickExtraCardByPosition(boolean fromUpperRow, int position);

    void endTurn();

    void skipExtraTurn();
}
