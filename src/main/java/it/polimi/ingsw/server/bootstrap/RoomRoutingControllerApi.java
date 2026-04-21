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
 * If the player is not in an in-game room the call is silently ignored:
 * the network handler already separates lobby requests from room requests before
 * they reach this class, so a missing controller is a transient edge case
 * (player just joined, game not yet initialised) rather than a bug.
 * Lookup uses {@link ServerRoomDirectory#getControllerForPlayer(String)},
 * which is populated by {@link it.polimi.ingsw.server.lobby.LobbyServiceImpl}
 * when {@code startRoom()} is called.
 */
public class RoomRoutingControllerApi implements ServerControllerApi {

    private final ServerRoomDirectory roomDirectory;

    public RoomRoutingControllerApi(ServerRoomDirectory roomDirectory) {
        this.roomDirectory = roomDirectory;
    }

    @Override public void handleColorChoice(String nickname, Color color)                      { ctrl(nickname).ifPresent(c -> c.handleColorChoice(nickname, color)); }
    @Override public void handleTotemPlacement(String nickname, OfferCard chosenOffer)          { ctrl(nickname).ifPresent(c -> c.handleTotemPlacement(nickname, chosenOffer)); }
    @Override public void handleCardPick(String nickname, Card card, boolean fromUpperRow)      { ctrl(nickname).ifPresent(c -> c.handleCardPick(nickname, card, fromUpperRow)); }
    @Override public void handleExtraCardPick(String nickname, Card card)                       { ctrl(nickname).ifPresent(c -> c.handleExtraCardPick(nickname, card)); }
    @Override public void handleExtraTurnSkip(String nickname)                                  { ctrl(nickname).ifPresent(c -> c.handleExtraTurnSkip(nickname)); }
    @Override public void handleTurnEnd(String nickname)                                        { ctrl(nickname).ifPresent(c -> c.handleTurnEnd(nickname)); }

    private Optional<GameStateController> ctrl(String nickname) {
        return roomDirectory.getControllerForPlayer(nickname);
    }
}
