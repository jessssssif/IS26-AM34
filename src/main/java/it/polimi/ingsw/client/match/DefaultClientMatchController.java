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
        String cardName = resolveCardName(fromUpperRow, position);
        serverProxy.pickCard(roomId, cardName, fromUpperRow);
    }

    @Override
    public void pickCard(String cardName, boolean fromUpperRow) {
        if (cardName == null || cardName.isBlank()) {
            throw new IllegalArgumentException("cardName cannot be blank");
        }
        serverProxy.pickCard(roomId, cardName, fromUpperRow);
    }

    @Override
    public void pickExtraCardByPosition(boolean fromUpperRow, int position) {
        String cardName = resolveCardName(fromUpperRow, position);
        serverProxy.pickExtraCard(roomId, cardName);
    }

    @Override
    public void pickExtraCard(String cardName) {
        if (cardName == null || cardName.isBlank()) {
            throw new IllegalArgumentException("cardName cannot be blank");
        }
        serverProxy.pickExtraCard(roomId, cardName);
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
     * Translates a 1-based position into a card name by looking up
     * the local model. Throws an {@link IllegalArgumentException}
     * with a user-readable message when the position is out of range.
     */
    private String resolveCardName(boolean fromUpperRow, int position) {
        List<CardView> row = fromUpperRow ? model.getUpperPickable() : model.getLowerPickable();
        if (position < 1 || position > row.size()) {
            String label = fromUpperRow ? "upper" : "lower";
            throw new IllegalArgumentException("Invalid position " + position
                    + " for " + label + " row (currently has " + row.size() + " cards). "
                    + "Use \"show " + label + "\" to list them.");
        }
        return row.get(position - 1).name();
    }
}
