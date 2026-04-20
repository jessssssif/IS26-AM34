package it.polimi.ingsw.client.match;

import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.client.handler.ClientNetworkHandler;
import it.polimi.ingsw.client.view.ClientView;
import it.polimi.ingsw.shared.protocol.RoomId;

/**
 * Skeleton in-game client controller implementation.
 */
public class DefaultClientController implements ClientController {

    public DefaultClientController(
            ClientNetworkHandler networkHandler,
            ClientModel model,
            ClientView view,
            RoomId roomId
    ) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void chooseColor(Color color) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void placeTotem(int tileIndex) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void pickCard(String cardType, String cardName, boolean fromUpperRow) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void pickExtraCard(String cardType, String cardName) {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void endTurn() {
        throw new UnsupportedOperationException("Not implemented yet");
    }

    @Override
    public void skipExtraTurn() {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
