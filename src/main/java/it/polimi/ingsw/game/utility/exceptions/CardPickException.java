package it.polimi.ingsw.game.utility.exceptions;

import it.polimi.ingsw.game.controller.phases.PlayerController;

/**
 * Thrown by {@link PlayerController#pickCard} when a card cannot be
 * picked. Carries a {@link Reason} (INSUFFICIENT_FOOD,
 * UNSUPPORTED_CARD_TYPE, NULL_ARGUMENT).
 */
public class CardPickException extends Exception {

    public enum Reason {
        INSUFFICIENT_FOOD,
        UNSUPPORTED_CARD_TYPE,
        NULL_ARGUMENT
    }

    private final Reason reason;

    public CardPickException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }
}
