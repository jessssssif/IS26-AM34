package it.polimi.ingsw.server.bootstrap;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.network.ServerRoomDirectory;
import it.polimi.ingsw.shared.match.ServerControllerApi;

import java.util.Optional;

/**
 * {@link ServerControllerApi} that routes each call to the
 * {@link GameStateController} of the room the acting player currently belongs to.
 * If the player is not in an in-game room this class now throws an explicit
 * error so transport handlers can return feedback to the client instead of
 * silently dropping the command.
 * Lookup uses {@link ServerRoomDirectory#getControllerForPlayer(String)},
 * which is populated by {@link it.polimi.ingsw.server.lobby.LobbyServiceImpl}
 * when {@code startRoom()} is called.
 */
public class RoomRoutingControllerApi implements ServerControllerApi {

    private final ServerRoomDirectory roomDirectory;

    public RoomRoutingControllerApi(ServerRoomDirectory roomDirectory) {
        this.roomDirectory = roomDirectory;
    }

    @Override public void handleColorChoice(String nickname, Color color)                 { ctrl(nickname, "COLOR_CHOICE").handleColorChoice(nickname, color); }
    @Override public void handleTotemPlacement(String nickname, OfferCard chosenOffer)    { ctrl(nickname, "PLACE_TOTEM").handleTotemPlacement(nickname, chosenOffer); }
    @Override public void handleCardPick(String nickname, Card card, boolean fromUpperRow){ ctrl(nickname, "PICK_CARD").handleCardPick(nickname, card, fromUpperRow); }
    @Override public void handleExtraCardPick(String nickname, Card card)                  { ctrl(nickname, "EXTRA_CARD_PICK").handleExtraCardPick(nickname, card); }
    @Override public void handleExtraTurnSkip(String nickname)                             { ctrl(nickname, "SKIP_EXTRA_TURN").handleExtraTurnSkip(nickname); }
    @Override public void handleTurnEnd(String nickname)                                   { ctrl(nickname, "END_TURN").handleTurnEnd(nickname); }

    @Override public void handleTotemPlacement (String nickname , int tileIndex) {
        roomDirectory.getControllerForPlayer(nickname).ifPresent(c->c.handleTotemPlacement(nickname, tileIndex));
    }



    private GameStateController ctrl(String nickname, String action) {
        Optional<GameStateController> controller = roomDirectory.getControllerForPlayer(nickname);
        if (controller.isPresent()) {
            return controller.get();
        }
        throw new IllegalStateException(
                "Cannot route action " + action + ": no active game room for player " + nickname + "."
        );
    }
}
