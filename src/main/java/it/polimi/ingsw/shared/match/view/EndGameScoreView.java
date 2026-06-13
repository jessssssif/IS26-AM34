package it.polimi.ingsw.shared.match.view;

import java.io.Serializable;

import java.io.Serial;
/**
 * Final score entry for one player, carried by the {@code "GAME_ENDED"}
 * event's {@code scores} list via
 * {@link it.polimi.ingsw.shared.match.VirtualView#notifyGameEnded}.
 *
 * @param nickname the player's (normalised) nickname
 * @param prestige the player's final prestige total
 * @param food     the player's final food total
 */
public record EndGameScoreView(
        String nickname,
        int prestige,
        int food
) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}
