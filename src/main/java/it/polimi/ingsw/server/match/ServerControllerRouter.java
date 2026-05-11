package it.polimi.ingsw.server.match;

import it.polimi.ingsw.game.controller.GameStateController;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.server.network.ServerRoomDirectory;
import it.polimi.ingsw.shared.match.ServerControllerApi;

import java.util.Optional;

/**
 * The single {@link ServerControllerApi} bean used by all transport
 * handlers. Each incoming request carries a player nickname; this
 * router looks up which game room that player is currently in and
 * forwards the call to the {@link GameStateController} owned by that
 * room. The lookup goes through {@link ServerRoomDirectory}, which
 * {@link it.polimi.ingsw.server.lobby.LobbyServiceImpl} populates when
 * a room starts.
 *
 * <p>Why this class exists: there is one {@code GameStateController}
 * per active room, but transports must accept commands from any
 * player without knowing which room they belong to. The router
 * resolves that mapping per-call so transport code stays room-agnostic.
 *
 * <p>If the player is not in an in-game room the router throws
 * {@link IllegalStateException}; the transport handler turns that
 * into a client-facing error rather than silently dropping the
 * command.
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
