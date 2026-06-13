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

    /**
     * @param roomDirectory directory used by {@link #route} to resolve a
     *                       player's current in-game room and controller
     */
    public ServerControllerRouter(ServerRoomDirectory roomDirectory) {
        this.roomDirectory = roomDirectory;
    }

    /**
     * Routes a {@code COLOR_CHOICE} request to {@code nickname}'s room
     * controller, holding the controller's monitor for the duration (see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;7.2: per-room locking
     * ensures the controller's mutation is not interleaved with another
     * player's request in the same room).
     *
     * @throws IllegalStateException if {@code nickname} is not currently in
     *         an in-game room (propagated from {@link #route})
     */
    @Override public void handleColorChoice(String nickname, Color color) {
        GameStateController c = route(nickname, "COLOR_CHOICE");
        synchronized (c) { c.handleColorChoice(nickname, color); }
    }
    /**
     * Routes a {@code PLACE_TOTEM} request to {@code nickname}'s room
     * controller under the controller's monitor (see &sect;7.2).
     *
     * @throws IllegalStateException if {@code nickname} is not currently in
     *         an in-game room
     */
    @Override public void handleTotemPlacement(String nickname, OfferCard chosenOffer) {
        GameStateController c = route(nickname, "PLACE_TOTEM");
        synchronized (c) { c.handleTotemPlacement(nickname, chosenOffer); }
    }
    /**
     * Routes a {@code PICK_CARD} (by card reference) request to
     * {@code nickname}'s room controller under the controller's monitor
     * (see &sect;7.2).
     *
     * @throws IllegalStateException if {@code nickname} is not currently in
     *         an in-game room
     */
    @Override public void handleCardPick(String nickname, Card card, boolean fromUpperRow) {
        GameStateController c = route(nickname, "PICK_CARD");
        synchronized (c) { c.handleCardPick(nickname, card, fromUpperRow); }
    }
    /**
     * Routes a {@code PICK_CARD} (by board position) request to
     * {@code nickname}'s room controller under the controller's monitor
     * (see &sect;7.2).
     *
     * @throws IllegalStateException if {@code nickname} is not currently in
     *         an in-game room
     */
    @Override public void handleCardPickByPosition(String nickname, boolean fromUpperRow, int position) {
        GameStateController c = route(nickname, "PICK_CARD");
        synchronized (c) { c.handleCardPickByPosition(nickname, fromUpperRow, position); }
    }
    /**
     * Routes an {@code EXTRA_CARD_PICK} (by card reference) request to
     * {@code nickname}'s room controller under the controller's monitor
     * (see &sect;7.2).
     *
     * @throws IllegalStateException if {@code nickname} is not currently in
     *         an in-game room
     */
    @Override public void handleExtraCardPick(String nickname, Card card) {
        GameStateController c = route(nickname, "EXTRA_CARD_PICK");
        synchronized (c) { c.handleExtraCardPick(nickname, card); }
    }
    /**
     * Routes an {@code EXTRA_CARD_PICK} (by board position) request to
     * {@code nickname}'s room controller under the controller's monitor
     * (see &sect;7.2).
     *
     * @throws IllegalStateException if {@code nickname} is not currently in
     *         an in-game room
     */
    @Override public void handleExtraCardPickByPosition(String nickname, int position) {
        GameStateController c = route(nickname, "EXTRA_CARD_PICK");
        synchronized (c) { c.handleExtraCardPickByPosition(nickname, position); }
    }
    /**
     * Routes a {@code SKIP_EXTRA_TURN} request to {@code nickname}'s room
     * controller under the controller's monitor (see &sect;7.2).
     *
     * @throws IllegalStateException if {@code nickname} is not currently in
     *         an in-game room
     */
    @Override public void handleExtraTurnSkip(String nickname) {
        GameStateController c = route(nickname, "SKIP_EXTRA_TURN");
        synchronized (c) { c.handleExtraTurnSkip(nickname); }
    }
    /**
     * Routes an {@code END_TURN} request to {@code nickname}'s room
     * controller under the controller's monitor (see &sect;7.2).
     *
     * @throws IllegalStateException if {@code nickname} is not currently in
     *         an in-game room
     */
    @Override public void handleTurnEnd(String nickname) {
        GameStateController c = route(nickname, "END_TURN");
        synchronized (c) { c.handleTurnEnd(nickname); }
    }
    /**
     * Routes a {@code NEXT_ROUND_ACK} request to {@code nickname}'s room
     * controller under the controller's monitor (see &sect;7.2).
     *
     * @throws IllegalStateException if {@code nickname} is not currently in
     *         an in-game room
     */
    @Override public void handleNextRoundAck(String nickname) {
        GameStateController c = route(nickname, "NEXT_ROUND_ACK");
        synchronized (c) { c.handleNextRoundAck(nickname); }
    }

    /**
     * Resolves the {@link GameStateController} for {@code nickname}'s
     * current in-game room via
     * {@link ServerRoomDirectory#getControllerForPlayer}.
     *
     * @param nickname player whose room controller is being resolved
     * @param action   the wire-protocol action being routed, used only to
     *                  build a descriptive error message
     * @return the player's room controller
     * @throws IllegalStateException if {@code nickname} is not currently a
     *         member of any in-game room (e.g. the request arrived after
     *         the match ended, or the player was never in a room)
     */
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
