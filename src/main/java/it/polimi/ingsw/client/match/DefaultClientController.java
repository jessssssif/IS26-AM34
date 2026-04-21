package it.polimi.ingsw.client.match;

import it.polimi.ingsw.client.handler.ClientNetworkHandler;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.protocol.*;

import java.util.Map;
import java.util.Objects;

/**
 * Default in-game controller: encodes each player action as a
 * {@link NetworkRequest} and sends it via the {@link ClientNetworkHandler}.
 */
public class DefaultClientController implements ClientController {

    private final ClientNetworkHandler networkHandler;
    private final ClientModel          model;
    private final RoomId               roomId;

    public DefaultClientController(
            ClientNetworkHandler networkHandler,
            ClientModel model,
            RoomId roomId
    ) {
        this.networkHandler = Objects.requireNonNull(networkHandler);
        this.model          = Objects.requireNonNull(model);
        this.roomId         = Objects.requireNonNull(roomId);
    }

    @Override
    public void chooseColor(Color color) {
        Objects.requireNonNull(color);
        send("COLOR_CHOICE", Map.of("color", color.name()));
    }

    @Override
    public void placeTotem(int tileIndex) {
        send("PLACE_TOTEM", Map.of("tileIndex", tileIndex));
    }

    @Override
    public void pickCard(String cardType, String cardName, boolean fromUpperRow) {
        Objects.requireNonNull(cardName);
        send("PICK_CARD", Map.of(
                "cardType",     cardType != null ? cardType : "",
                "cardName",     cardName,
                "fromUpperRow", fromUpperRow));
    }

    @Override
    public void pickExtraCard(String cardType, String cardName) {
        Objects.requireNonNull(cardName);
        send("EXTRA_CARD_PICK", Map.of(
                "cardType", cardType != null ? cardType : "",
                "cardName", cardName));
    }

    @Override public void endTurn()        { send("END_TURN",        Map.of()); }
    @Override public void skipExtraTurn()  { send("SKIP_EXTRA_TURN", Map.of()); }

    private void send(String action, Map<String, Object> payload) {
        networkHandler.sendRoomRequest(roomId,
                new NetworkRequest(action, model.getNickname(), roomId, payload));
    }
}
