package it.polimi.ingsw.shared.match.view;


import java.io.Serial;
/**
 * Final score entry for one player.
 */
public record EndGameScoreView(
        String nickname,
        int prestige,
        int food
) implements java.io.Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}
