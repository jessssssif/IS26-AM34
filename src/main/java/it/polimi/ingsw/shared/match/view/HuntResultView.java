package it.polimi.ingsw.shared.match.view;

import java.io.Serial;
import java.io.Serializable;

/**
 * Per-player outcome of a {@code Hunt} event resolution. Carries the
 * food and prestige gained from hunters in the player's tribe (after
 * {@code HuntBoost} bonuses).
 */
public record HuntResultView(
        String nickname,
        int food,
        int prestige
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
