package it.polimi.ingsw.shared.match.view;

import java.io.Serial;
import java.io.Serializable;

/**
 * Snapshot of one offer tile (placement options during totem phase).
 * {@code letterOrder} is the server-side index used in PLACE_TOTEM.
 * {@code occupiedByColor} is null when the tile is free.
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
