package it.polimi.ingsw.shared.match.view;

import java.io.Serial;
import java.io.Serializable;

/**
 * Per-player prestige delta from a {@code Paintings} event resolution.
 * Negative when the player had too few Artists (penalty), positive
 * when above the threshold (gain per Artist). Carried by the
 * {@code "PAINTINGS_RESOLVED"} event's {@code changes} list via
 * {@link it.polimi.ingsw.shared.match.VirtualView#notifyPaintingsResolved}.
 *
 * @param nickname       the player's (normalised) nickname
 * @param prestigeDelta  the signed prestige change: negative for a
 *                       below-threshold penalty, positive for an
 *                       above-threshold gain
 */
public record PaintingsChangeView(
        String nickname,
        int prestigeDelta
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
