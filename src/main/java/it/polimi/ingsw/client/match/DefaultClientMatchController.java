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
        serverProxy.pickCard(roomId, cardName, fromUpperRow, position);
    }

    @Override
    public void pickCard(String cardName, boolean fromUpperRow) {
        if (cardName == null || cardName.isBlank()) {
            throw new IllegalArgumentException("cardName cannot be blank");
        }
        // Name-based variant: legacy entry point used by tests/scripts that
        // don't know the on-board position. Card names are not unique within
        // a row (e.g. multiple INVENTORs differing only by icon), so this
        // resolves to the FIRST matching position. Prefer
        // {@link #pickCardByPosition} for unambiguous picks.
        int position = firstPositionByName(fromUpperRow, cardName);
        serverProxy.pickCard(roomId, cardName, fromUpperRow, position);
    }

    @Override
    public void pickExtraCardByPosition(boolean fromUpperRow, int position) {
        // The wire protocol for EXTRA_CARD_PICK assumes upper-row only — the
        // {@code fromUpperRow} parameter is kept on this controller method
        // for symmetry with {@link #pickCardByPosition} but isn't propagated.
        String cardName = resolveCardName(fromUpperRow, position);
        serverProxy.pickExtraCard(roomId, cardName, position);
    }

    @Override
    public void pickExtraCard(String cardName) {
        if (cardName == null || cardName.isBlank()) {
            throw new IllegalArgumentException("cardName cannot be blank");
        }
        // See note on {@link #pickCard}: same first-match disambiguation
        // limitation. Extra picks are upper-row only.
        int position = firstPositionByName(true, cardName);
        serverProxy.pickExtraCard(roomId, cardName, position);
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
     * Translates a 1-based position (the index the player sees on the
     * board, including events and unaffordable buildings) into a card
     * name to send to the server. Throws an {@link
     * IllegalArgumentException} with a user-readable message when:
     * <ul>
     *   <li>the position is out of range</li>
     *   <li>the card at that position is an event (never pickable)</li>
     *   <li>the card at that position is otherwise not pickable —
     *       e.g. a building the player cannot afford, or no picks
     *       remaining from that row for the current tile</li>
     * </ul>
     * The server enforces the same rules on its side; this client-side
     * check just gives the player an immediate, specific error
     * message instead of a generic server rejection.
     */
    private String resolveCardName(boolean fromUpperRow, int position) {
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
        // Multiset check: identical names may appear more than once
        // (e.g. two HUNTERs in upper). The card is pickable iff the
        // pickable list contains a matching (name, kind) entry, even
        // if at a different position.
        boolean isPickable = pickable.stream().anyMatch(c ->
                c != null && target.name().equals(c.name())
                && target.kind().equalsIgnoreCase(c.kind()));
        if (!isPickable) {
            throw new IllegalArgumentException("Cannot pick " + target.name()
                    + " right now — it's not in your pickable set "
                    + "(maybe it's a building you can't afford, or you have no picks left from the "
                    + label + " row).");
        }
        return target.name();
    }

    /**
     * Resolves a card name to the 1-based position of the first match in
     * the given row. Used by the name-based pick variants
     * ({@link #pickCard}, {@link #pickExtraCard}) when the caller didn't
     * specify a position. Throws {@link IllegalArgumentException} if no
     * card with that name is on the row at all.
     */
    private int firstPositionByName(boolean fromUpperRow, String cardName) {
        List<CardView> displayed = fromUpperRow ? model.getUpperDisplay() : model.getLowerDisplay();
        for (int i = 0; i < displayed.size(); i++) {
            CardView c = displayed.get(i);
            if (c != null && cardName.equals(c.name())) {
                return i + 1;
            }
        }
        throw new IllegalArgumentException("Card '" + cardName + "' is not on the "
                + (fromUpperRow ? "upper" : "lower") + " row right now.");
    }
}
