package it.polimi.ingsw.client.match;

import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.middleware.ServerProxy;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.util.List;
import java.util.Objects;

/**
 * Default in-game controller. Validates user intent against the
 * client-side model before forwarding to the server, so both CLI
 * and GUI fail with the same message for the same mistake (out-of-
 * range positions, occupied tiles, ...).
 *
 * <p>This is the right place for client-side validation: the
 * controller is the single entry point both UIs use, and it has
 * access to the model. The View just renders; the EventApplier just
 * mutates state from server events.
 */
public class DefaultClientMatchController implements ClientMatchController {

    private final ServerProxy serverProxy;
    private final ClientMatchModel model;
    private final RoomId roomId;

    public DefaultClientMatchController(ServerProxy serverProxy, ClientMatchModel model, RoomId roomId) {
        this.serverProxy = Objects.requireNonNull(serverProxy, "serverProxy");
        this.model = Objects.requireNonNull(model, "model");
        this.roomId = Objects.requireNonNull(roomId, "roomId");
    }

    @Override
    public void chooseColor(Color color) {
        Objects.requireNonNull(color, "color");
        serverProxy.chooseColor(roomId, color);
    }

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
        serverProxy.placeTotem(roomId, letterOrder);
    }

    @Override
    public void pickCardByPosition(boolean fromUpperRow, int position) {
        validatePickPosition(fromUpperRow, position);
        serverProxy.pickCard(roomId, fromUpperRow, position);
    }

    @Override
    public void pickExtraCardByPosition(boolean fromUpperRow, int position) {
        validatePickPosition(fromUpperRow, position);
        serverProxy.pickExtraCard(roomId, position);
    }

    @Override
    public void endTurn() {
        serverProxy.endTurn(roomId);
    }

    @Override
    public void skipExtraTurn() {
        serverProxy.skipExtraTurn(roomId);
    }

    /**
     * Client-side range / pickability check before sending the request to
     * the server. Throws {@link IllegalArgumentException} when:
     * <ul>
     *   <li>the position is out of range for the row</li>
     *   <li>the card at that position is an event (never pickable)</li>
     *   <li>the card is otherwise not in the pickable set — e.g. a
     *       building the player cannot afford, or no picks remaining
     *       from that row for the current tile</li>
     * </ul>
     * The server enforces the same rules; this gives the user immediate
     * feedback rather than waiting for a server rejection.
     */
    private void validatePickPosition(boolean fromUpperRow, int position) {
        List<CardView> displayed = fromUpperRow ? model.getUpperDisplay() : model.getLowerDisplay();
        List<CardView> pickable  = fromUpperRow ? model.getUpperPickable() : model.getLowerPickable();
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
