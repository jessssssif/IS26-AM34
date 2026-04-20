package it.polimi.ingsw.shared.match.view;

/**
 * Final score entry for one player.
 */
public record EndGameScoreView(
        String nickname,
        int prestige
) {
}
