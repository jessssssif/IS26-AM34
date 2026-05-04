package it.polimi.ingsw.client.match;

import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.middleware.ServerProxy;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.Objects;

/**
 * Default in-game controller: a thin wrapper around {@link ServerProxy} that
 * implements the {@link ClientMatchController} contract used by the CLI/GUI.
 *
 * <p>The {@code cardType} parameter from the legacy
 * {@code pickCard(cardType, cardName, fromUpperRow)} signature is dropped
 * because it was never used by the server — the dashboard resolves cards by
 * name. The {@link ClientMatchController} interface preserves the parameter
 * for binary compatibility with existing CLI/GUI code, but this implementation
 * simply ignores it.
 */
public class DefaultClientMatchController implements ClientMatchController {

    private final ServerProxy serverProxy;
    @SuppressWarnings("unused") // kept for symmetry; nickname lives in the proxy
    private final ClientMatchModel model;
    private final RoomId roomId;

    public DefaultClientMatchController(ServerProxy serverProxy, ClientMatchModel model, RoomId roomId) {
        this.serverProxy = Objects.requireNonNull(serverProxy, "serverProxy");
        this.model = Objects.requireNonNull(model, "model");
        this.roomId = Objects.requireNonNull(roomId, "roomId");
    }

    @Override
    public void chooseColor(Color color) {
        serverProxy.chooseColor(roomId, color);
    }

    @Override
    public void placeTotem(int tileIndex) {
        serverProxy.placeTotem(roomId, tileIndex);
    }

    @Override
    public void pickCard(String cardType, String cardName, boolean fromUpperRow) {
        // cardType is intentionally ignored — see class javadoc.
        serverProxy.pickCard(roomId, cardName, fromUpperRow);
    }

    @Override
    public void pickExtraCard(String cardType, String cardName) {
        serverProxy.pickExtraCard(roomId, cardName);
    }

    @Override public void endTurn() { serverProxy.endTurn(roomId); }
    @Override public void skipExtraTurn() { serverProxy.skipExtraTurn(roomId); }
}
