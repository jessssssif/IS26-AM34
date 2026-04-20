package it.polimi.ingsw.shared.match.view;

/**
 * Turn-order entry shown to clients when the match starts.
 */
public record TurnOrderEntryView(
        int position,
        String nickname,
        String color,
        int food
) {
}

