package it.polimi.ingsw.shared.match.view;

import java.io.Serial;
import java.io.Serializable;

/**
 * Client-facing snapshot of one offer tile (the placement options
 * during the totem-placement phase). The server broadcasts the full
 * list of tiles whenever it is a player's turn to place, so every
 * client can render a "show tiles" view.
 *
 * <p>{@code letterOrder} matches the server-side index used in the
 * {@code PLACE_TOTEM} request. The server maps it back to the actual
 * {@code OfferCard} via {@code letterOrder} equality.
 *
 * <p>{@code occupiedByColor} is {@code null} when the tile is free.
 * When non-null, the tile was already chosen by another player in
 * this round and cannot be selected.
 */
public record OfferTileView(
        int letterOrder,
        String letterLabel,        // "A", "B", ..., user-friendly label
        boolean free,
        String occupiedByColor,    // null when free
        int picksFromUpper,
        int picksFromLower,
        int foodAction             // food granted directly by the tile (tile A only, today)
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
