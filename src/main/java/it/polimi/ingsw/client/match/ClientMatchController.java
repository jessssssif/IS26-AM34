package it.polimi.ingsw.client.match;

import it.polimi.ingsw.game.model.enums.Color;

/**
 * Client-side in-game command contract: the UI-agnostic surface shared by
 * the CLI and GUI front ends (see {@code client.match} package Javadoc).
 * Picks are 1-based positions matching the display the player sees.
 * Validation throws {@link IllegalArgumentException} with user-readable
 * messages — implementations check against the local
 * {@link ClientMatchModel} snapshot for immediate feedback, mirroring rules
 * the server also enforces (see
 * {@code DefaultClientMatchController.validatePickPosition}).
 *
 * <p>Every method forwards the corresponding {@code VirtualServer} call;
 * resulting state changes arrive asynchronously as {@code NetworkResponse}s and
 * are applied to {@link ClientMatchModel} by {@link ClientMatchEventApplier}.
 */
public interface ClientMatchController {

    /** Submits this player's totem-colour choice during the GameStart phase. */
    void chooseColor(Color color);

    /**
     * Places this player's totem on the offer tile identified by
     * {@code letterOrder} (the tile's position, matching
     * {@code OfferTileView.letterOrder()}).
     *
     * @throws IllegalArgumentException if {@code letterOrder} does not match
     *                                   a tile in the last broadcast snapshot,
     *                                   or the tile is already occupied
     */
    void placeTotem(int letterOrder);

    /**
     * Picks the card at 1-based {@code position} in the upper or lower row,
     * as displayed to the player.
     *
     * @throws IllegalArgumentException if the position is out of range,
     *                                   refers to an event card, or refers to
     *                                   a card not currently pickable
     */
    void pickCardByPosition(boolean fromUpperRow, int position);

    /**
     * Picks an extra card (granted by an Inventor/ExtraTurn effect) at
     * 1-based {@code position}, with the same validation as
     * {@link #pickCardByPosition}.
     */
    void pickExtraCardByPosition(boolean fromUpperRow, int position);

    /** Ends this player's current turn. */
    void endTurn();

    /** Declines an optional extra turn. */
    void skipExtraTurn();

    /** Tells the server this client has read the round-end resolution
     *  overlay and is ready for the next round. The server holds the
     *  round until every connected player has acked. */
    void sendNextRoundAck();
}
