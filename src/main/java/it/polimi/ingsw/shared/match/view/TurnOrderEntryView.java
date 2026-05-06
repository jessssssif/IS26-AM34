package it.polimi.ingsw.shared.match.view;

import java.io.Serializable;

import java.io.Serial;
/**
 * Turn-order entry shown to clients when the match starts.
 */
public record TurnOrderEntryView(
        int position,
        String nickname,
        String color,
        int food
) implements Serializable {
    @Serial

    private static final long serialVersionUID = 1L;
}

