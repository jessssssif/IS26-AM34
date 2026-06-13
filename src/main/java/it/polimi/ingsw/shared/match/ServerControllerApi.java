package it.polimi.ingsw.shared.match;

import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;

/**
 * Network-facing game command surface, aligned one-to-one with
 * {@code GameStateController}'s entry points.
 *
 * <p>Implemented on the server by {@code ServerControllerRouter}, which
 * routes each call to the {@code GameStateController} that owns the
 * calling player's room (resolved via the room directory, then
 * synchronised on the controller's monitor — see
 * {@code docs/NETWORK_ARCHITECTURE.md} &sect;7.2). Each method here
 * corresponds to one MATCH-scoped {@link it.polimi.ingsw.shared.protocol.Action}:
 * {@code ServerRequestRouter} coerces the validated
 * {@link it.polimi.ingsw.shared.protocol.NetworkRequest} payload into the
 * typed parameters used here before dispatching.
 *
 * <p>All methods take the calling player's normalised {@code nickname} as
 * the first parameter; the corresponding {@link VirtualView} notifications
 * are the asynchronous replies sent back to one or more clients once the
 * domain has processed the command.
 */
public interface ServerControllerApi {

    /**
     * Handles a {@code COLOR_CHOICE} request during the GameStart phase.
     * On success the server replies with {@link VirtualView#notifyColorAssigned};
     * if the colour is already taken, with {@link VirtualView#notifyColorTaken}.
     *
     * @param nickname the requesting player
     * @param color    the chosen totem colour
     */
    void handleColorChoice(String nickname, Color color);

    /**
     * Handles a {@code PLACE_TOTEM} request: the player places their totem
     * on {@code chosenOffer}'s tile of the offer trace. Replies with
     * {@link VirtualView#notifyTotemPlaced} and, once every player has
     * placed, {@link VirtualView#notifyAllTotemsPlaced}.
     *
     * @param nickname    the requesting player
     * @param chosenOffer the offer-trace tile the player chose
     */
    void handleTotemPlacement(String nickname, OfferCard chosenOffer);

    /**
     * Handles an {@code EXTRA_CARD_PICK} request by card reference: the
     * player spends their granted Extra Turn (see
     * {@link VirtualView#notifyExtraTurnAction}) picking {@code card} from
     * the upper row.
     *
     * @param nickname the requesting player
     * @param card     the card picked for the extra turn
     */
    void handleExtraCardPick(String nickname, Card card);

    /**
     * Handles an {@code EXTRA_CARD_PICK} request by board position: same
     * as {@link #handleExtraCardPick(String, Card)} but the card is
     * identified by its 1-based {@code position} in the upper row as
     * displayed to the player.
     *
     * @param nickname the requesting player
     * @param position 1-based index of the card in the upper row
     */
    void handleExtraCardPickByPosition(String nickname, int position);

    /**
     * Handles a {@code SKIP_EXTRA_TURN} request: the player declines their
     * granted Extra Turn. Replies with {@link VirtualView#notifyExtraTurnSkipped}.
     *
     * @param nickname the requesting player
     */
    void handleExtraTurnSkip(String nickname);

    /**
     * Handles a {@code PICK_CARD} request by card reference: the player
     * picks {@code card} from the upper or lower row during their
     * pick-action turn, paying its cost if any.
     *
     * @param nickname     the requesting player
     * @param card         the card picked
     * @param fromUpperRow {@code true} if {@code card} is in the upper row,
     *                     {@code false} if in the lower row
     */
    void handleCardPick(String nickname, Card card, boolean fromUpperRow);

    /**
     * Handles a {@code PICK_CARD} request by board position: same as
     * {@link #handleCardPick(String, Card, boolean)} but the card is
     * identified by its 1-based {@code position} in the chosen row as
     * displayed to the player.
     *
     * @param nickname     the requesting player
     * @param fromUpperRow {@code true} to pick from the upper row,
     *                     {@code false} for the lower row
     * @param position     1-based index of the card in that row
     */
    void handleCardPickByPosition(String nickname, boolean fromUpperRow, int position);

    /**
     * Handles an {@code END_TURN} request: the player's pick-action turn
     * is complete. Replies with {@link VirtualView#notifyTurnEnded}.
     *
     * <p>Also synthesised by the server's connection-lifecycle handler when
     * a player disconnects mid-match (see
     * {@code docs/NETWORK_ARCHITECTURE.md} &sect;8.1), so the match can
     * proceed without the disconnected player.
     *
     * @param nickname the player ending their turn
     */
    void handleTurnEnd(String nickname);

    /**
     * Handles a {@code NEXT_ROUND_ACK} request: the player has reviewed the
     * round-end resolution overlay and is ready to proceed. The server
     * advances to the next round only once every connected player has
     * acked (see {@link VirtualView#notifyNextRoundAckPending}).
     *
     * @param nickname the acknowledging player
     */
    void handleNextRoundAck(String nickname);
}
