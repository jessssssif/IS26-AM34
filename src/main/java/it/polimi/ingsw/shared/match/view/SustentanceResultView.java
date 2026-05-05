package it.polimi.ingsw.shared.match.view;

import java.io.Serial;
import java.io.Serializable;

/**
 * Per-player outcome of a {@code Sustentance} event resolution. Each
 * player pays one food per Character (mitigated by Pickers and
 * {@code DiscountSustentance} buildings); any character left unfed
 * costs the player {@code prestigeLost} PP.
 */
public record SustentanceResultView(
        String nickname,
        int foodPaid,
        int prestigeLost
) implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
}
