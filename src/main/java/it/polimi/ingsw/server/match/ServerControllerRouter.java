package it.polimi.ingsw.server.match;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.network.ServerRoomDirectory;
import it.polimi.ingsw.shared.match.ServerControllerApi;

import java.util.Optional;

/**
 * The single {@link ServerControllerApi} bean shared by all transport
 * handlers. Routes each request to the {@link GameStateController}
 * owned by the player's current room (resolved via
 * {@link ServerRoomDirectory}).
 *
 * <p>If the player is not in an in-game room, throws
 * {@link IllegalStateException}; the transport surfaces it as a
 * client-facing error.
 */
public class ServerControllerRouter implements ServerControllerApi {

    private final ServerRoomDirectory roomDirectory;

    public ServerControllerRouter(ServerRoomDirectory roomDirectory) {
        this.roomDirectory = roomDirectory;
    }

    @Override public void handleColorChoice(String nickname, Color color) {
        GameStateController c = route(nickname, "COLOR_CHOICE");
        synchronized (c) { c.handleColorChoice(nickname, color); }
    }
    @Override public void handleTotemPlacement(String nickname, OfferCard chosenOffer) {
        GameStateController c = route(nickname, "PLACE_TOTEM");
        synchronized (c) { c.handleTotemPlacement(nickname, chosenOffer); }
    }
    @Override public void handleCardPick(String nickname, Card card, boolean fromUpperRow) {
        GameStateController c = route(nickname, "PICK_CARD");
        synchronized (c) { c.handleCardPick(nickname, card, fromUpperRow); }
    }
    @Override public void handleCardPickByPosition(String nickname, boolean fromUpperRow, int position) {
        GameStateController c = route(nickname, "PICK_CARD");
        synchronized (c) { c.handleCardPickByPosition(nickname, fromUpperRow, position); }
    }
    @Override public void handleExtraCardPick(String nickname, Card card) {
        GameStateController c = route(nickname, "EXTRA_CARD_PICK");
        synchronized (c) { c.handleExtraCardPick(nickname, card); }
    }
    @Override public void handleExtraCardPickByPosition(String nickname, int position) {
        GameStateController c = route(nickname, "EXTRA_CARD_PICK");
        synchronized (c) { c.handleExtraCardPickByPosition(nickname, position); }
    }
    @Override public void handleExtraTurnSkip(String nickname) {
        GameStateController c = route(nickname, "SKIP_EXTRA_TURN");
        synchronized (c) { c.handleExtraTurnSkip(nickname); }
    }
    @Override public void handleTurnEnd(String nickname) {
        GameStateController c = route(nickname, "END_TURN");
        synchronized (c) { c.handleTurnEnd(nickname); }
    }
    @Override public void handleNextRoundAck(String nickname) {
        GameStateController c = route(nickname, "NEXT_ROUND_ACK");
        synchronized (c) { c.handleNextRoundAck(nickname); }
    }

    private GameStateController route(String nickname, String action) {
        Optional<GameStateController> controller = roomDirectory.getControllerForPlayer(nickname);
        if (controller.isPresent()) {
            return controller.get();
        }
        throw new IllegalStateException(
                "Cannot route action " + action + ": no active game room for player " + nickname + "."
        );
    }
}
