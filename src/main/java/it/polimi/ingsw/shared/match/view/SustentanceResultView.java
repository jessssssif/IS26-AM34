package it.polimi.ingsw.shared.match.view;

import java.io.Serial;
import java.io.Serializable;

/**
 * Per-player outcome of a {@code Sustentance} event resolution. Each
 * player pays one food per Character (mitigated by Pickers and
 * {@code DiscountSustentance} buildings); any character left unfed
 * costs the player {@code prestigeLost} PP. Carried by the
 * {@code "SUSTENTANCE_RESOLVED"} event's {@code results} list via
 * {@link it.polimi.ingsw.shared.match.VirtualView#notifySustentanceResolved}.
 * Sustentance is always the last event resolved in a round.
 *
 * @param nickname     the player's (normalised) nickname
 * @param foodPaid     food spent feeding this player's Characters
 * @param prestigeLost prestige lost for any Character left unfed (0 if all were fed)
 */
public record SustentanceResultView(
        String nickname,
        int foodPaid,
        int prestigeLost
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
