package it.polimi.ingsw.shared.match.view;

import java.io.Serial;
import java.io.Serializable;

/**
 * Per-player prestige delta from a {@code Paintings} event resolution.
 * Negative when the player had too few Artists (penalty), positive
 * when above the threshold (gain per Artist).
 */
public record PaintingsChangeView(
        String nickname,
        int prestigeDelta
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
