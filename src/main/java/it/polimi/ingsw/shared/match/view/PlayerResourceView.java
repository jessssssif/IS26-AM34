package it.polimi.ingsw.shared.match.view;

/**
 * Minimal player resource snapshot for setup and turn notifications.
 */
public record PlayerResourceView(
        String nickname,
        int food,
        int prestige
) {
}

