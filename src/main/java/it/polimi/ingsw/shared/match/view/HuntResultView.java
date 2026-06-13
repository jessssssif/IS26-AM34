package it.polimi.ingsw.shared.match.view;

import java.io.Serial;
import java.io.Serializable;

/**
 * Per-player outcome of a {@code Hunt} event resolution. Carries the
 * food and prestige gained from hunters in the player's tribe (after
 * {@code HuntBoost} bonuses). Carried by the {@code "HUNT_RESOLVED"}
 * event's {@code results} list via
 * {@link it.polimi.ingsw.shared.match.VirtualView#notifyHuntResolved}.
 *
 * @param nickname the player's (normalised) nickname
 * @param food     food gained from this Hunt resolution
 * @param prestige prestige gained from this Hunt resolution
 */
public record HuntResultView(
        String nickname,
        int food,
        int prestige
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
