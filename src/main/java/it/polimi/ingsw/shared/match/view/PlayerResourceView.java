package it.polimi.ingsw.shared.match.view;

import java.io.Serializable;

import java.io.Serial;
/**
 * Minimal player resource snapshot for setup and turn notifications.
 */
public record PlayerResourceView(
        String nickname,
        int food,
        int prestige
) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}

