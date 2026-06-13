package it.polimi.ingsw.shared.match.view;

import java.io.Serializable;

import java.io.Serial;
/**
 * Minimal player resource snapshot for setup and turn notifications.
 * Carried by the {@code "PREPARATION_COMPLETE"} event's {@code players}
 * list via
 * {@link it.polimi.ingsw.shared.match.VirtualView#notifyPreparationComplete}.
 *
 * @param nickname the player's (normalised) nickname
 * @param food     the player's food at the time of this snapshot
 * @param prestige the player's prestige at the time of this snapshot
 */
public record PlayerResourceView(
        String nickname,
        int food,
        int prestige
) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}

