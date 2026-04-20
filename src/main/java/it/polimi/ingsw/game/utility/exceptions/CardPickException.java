package it.polimi.ingsw.game.utility.exceptions;

import it.polimi.ingsw.game.controller.phases.PlayerController;

/**
 * Thrown by {@link PlayerController#pickCard} when a card cannot be picked.
 *
 * <ul>
 *   <li>{INSUFFICIENT_FOOD} — player cannot afford a BuildingCard.</li>
 *   <li>{UNSUPPORTED_CARD_TYPE} — card is not a Character or Building
 *       (e.g. an EventCard was passed directly).</li>
 *   <li>{NULL_ARGUMENT} — player or card parameter was null.</li>
 * </ul>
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