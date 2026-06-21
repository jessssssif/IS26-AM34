package it.polimi.ingsw.client.match;

import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.protocol.VirtualServer;
import it.polimi.ingsw.shared.protocol.RoomId;
import java.util.List;
import java.util.Objects;

/**
 * Default in-game controller. Validates user intent against the local
 * model before forwarding to the server, so CLI and GUI surface the
 * same error for the same mistake.
 */
public class DefaultClientMatchController implements ClientMatchController {

    private final VirtualServer virtualServer;
    private final ClientMatchModel model;
    private final RoomId roomId;

    /**
     * @param virtualServer the proxy used to forward every command to the server
     * @param model       the match model, used for client-side validation
     *                     (offer-tile occupancy, pickable cards)
     * @param roomId      the room this controller's commands are scoped to;
     *                     bound once the player's room transitions to
     *                     {@code IN_GAME} (see {@code JavaFXApp.setMatchController}
     *                     / {@code ClientMain.createGameController})
     */
    public DefaultClientMatchController(VirtualServer virtualServer, ClientMatchModel model, RoomId roomId) {
        this.virtualServer = Objects.requireNonNull(virtualServer, "virtualServer");
        this.model = Objects.requireNonNull(model, "model");
        this.roomId = Objects.requireNonNull(roomId, "roomId");
    }

    /** Forwards to {@code virtualServer.chooseColor}. */
    @Override
    public void chooseColor(Color color) {
        Objects.requireNonNull(color, "color");
        virtualServer.chooseColor(roomId, color);
    }

    /**
     * Validates {@code letterOrder} against the last
     * {@code OFFER_TILES_AVAILABLE} snapshot before forwarding to
     * {@code virtualServer.placeTotem}. If the snapshot is empty (the player
     * is acting before any snapshot arrived), validation is skipped and the
     * server is left to reject the request.
     *
     * @throws IllegalArgumentException if no tile with this
     *                                   {@code letterOrder} exists in the
     *                                   snapshot, or the matching tile is
     *                                   already occupied
     */
    @Override
    public void placeTotem(int letterOrder) {
        // Look the tile up in the last broadcast snapshot. If the
        // snapshot is empty the user is acting before
        // OFFER_TILES_AVAILABLE — let the server reject.
        List<OfferTileView> tiles = model.getAvailableOfferTiles();
        if (!tiles.isEmpty()) {
            OfferTileView match = tiles.stream()
                    .filter(t -> t.letterOrder() == letterOrder)
                    .findFirst()
                    .orElse(null);
            if (match == null) {
                throw new IllegalArgumentException("Unknown tile letterOrder: " + letterOrder
                        + ". Type \"show tiles\" to see your options.");
            }
            if (!match.free()) {
                throw new IllegalArgumentException("Tile " + match.letterLabel()
                        + " is already occupied by " + match.occupiedByColor()
                        + ". Pick a free one.");
            }
        }
        virtualServer.placeTotem(roomId, letterOrder);
    }

    /** Validates via {@link #validatePickPosition}, then forwards to {@code virtualServer.pickCard}. */
    @Override
    public void pickCardByPosition(boolean fromUpperRow, int position) {
        validatePickPosition(fromUpperRow, position);
        virtualServer.pickCard(roomId, fromUpperRow, position);
    }

    /** Validates via {@link #validatePickPosition}, then forwards to {@code virtualServer.pickExtraCard}. */
    @Override
    public void pickExtraCardByPosition(boolean fromUpperRow, int position) {
        validatePickPosition(fromUpperRow, position);
        virtualServer.pickExtraCard(roomId, position);
    }

    /** Forwards to {@code virtualServer.endTurn}. */
    @Override
    public void endTurn() {
        virtualServer.endTurn(roomId);
    }

    /** Forwards to {@code virtualServer.skipExtraTurn}. */
    @Override
    public void skipExtraTurn() {
        virtualServer.skipExtraTurn(roomId);
    }

    /** Forwards to {@code virtualServer.sendNextRoundAck}. */
    @Override
    public void sendNextRoundAck() {
        virtualServer.sendNextRoundAck(roomId);
    }

    /**
     * Client-side pickability check. Throws if the position is out of
     * range, points to an event, or to a card not in the pickable set.
     * Server enforces the same rules; this is for immediate feedback.
     *
     * @param fromUpperRow whether {@code position} indexes the upper or lower row
     * @param position     1-based index into the displayed row
     * @throws IllegalArgumentException with a user-readable message describing the problem
     */
    private void validatePickPosition(boolean fromUpperRow, int position) {
        List<CardView> displayed = fromUpperRow ? model.getUpperDisplay() : model.getLowerDisplay();
        List<CardView> pickable = fromUpperRow ? model.getUpperPickable() : model.getLowerPickable();
        String label = fromUpperRow ? "upper" : "lower";
        if (position < 1 || position > displayed.size()) {
            throw new IllegalArgumentException("Invalid position " + position
                    + " for " + label + " row (currently has " + displayed.size() + " cards). "
                    + "Use \"show " + label + "\" to list them.");
        }
        CardView target = displayed.get(position - 1);
        if ("EVENT".equalsIgnoreCase(target.kind())) {
            throw new IllegalArgumentException("Event cards (" + target.name()
                    + ") are never pickable — they stay on the board to be resolved at end of round.");
        }
        boolean isPickable = pickable.stream().anyMatch(c ->
                c != null && target.name().equals(c.name())
                && target.kind().equalsIgnoreCase(c.kind()));
        if (!isPickable) {
            throw new IllegalArgumentException("Cannot pick " + target.name()
                    + " right now — it's not in your pickable set "
                    + "(maybe it's a building you can't afford, or you have no picks left from the "
                    + label + " row).");
        }
    }
}
