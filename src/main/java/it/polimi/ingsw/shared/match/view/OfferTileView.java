package it.polimi.ingsw.shared.match.view;

import java.io.Serial;
import java.io.Serializable;

/**
 * Snapshot of one offer tile (placement options during the totem phase).
 * Carried by the {@code "OFFER_TILES_AVAILABLE"} event's {@code tiles} list
 * via {@link it.polimi.ingsw.shared.match.VirtualView#notifyOfferTilesAvailable}.
 *
 * @param letterOrder     the server-side index of this tile, used as the
 *                        {@code tileIndex} payload value of a
 *                        {@code PLACE_TOTEM} request
 *                        ({@link it.polimi.ingsw.shared.protocol.Action#PLACE_TOTEM})
 * @param letterLabel     user-friendly label for this tile ({@code "A"}, {@code "B"}, ...),
 *                        matching the {@code tileLabel} reported by
 *                        {@link it.polimi.ingsw.shared.match.VirtualView#notifyYourTurn}
 * @param free            {@code true} if no totem currently occupies this tile
 * @param occupiedByColor the colour name of the totem occupying this tile,
 *                        or {@code null} when {@link #free()} is {@code true}
 * @param picksFromUpper  number of upper-row picks granted to whoever places
 *                        their totem here
 * @param picksFromLower  number of lower-row picks granted to whoever places
 *                        their totem here
 * @param foodAction      food granted directly by landing on this tile
 *                        (only tile A grants this today; {@code 0} for other tiles)
 */
public record OfferTileView(
        int letterOrder,
        String letterLabel,
        boolean free,
        String occupiedByColor,
        int picksFromUpper,
        int picksFromLower,
        int foodAction
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
