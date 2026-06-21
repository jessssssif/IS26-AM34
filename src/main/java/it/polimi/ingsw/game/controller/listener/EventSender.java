package it.polimi.ingsw.game.controller.listener;

/**
 * Observer for outgoing game events. Caller builds the event with
 * {@link #addEvent} then flushes via {@link #sendAllEvents}.
 *
 * <p>Convention: every event has an {@code "event"} field; directed
 * events carry a {@code "recipient"} (omitted for broadcast).
 * {@link #sendAllEvents} clears the accumulator.
 */

public interface EventSender {

    /**
     * Adds (or replaces) a field in the event under construction.
     * @param key   JSON field name
     * @param value any Jackson-serialisable value
     */
    void addEvent(String key, Object value);

    /**
     * Serialises all fields accumulated since the last call, sends the
     * resulting message to the transport layer, and clears the accumulator.* <p>Does nothing if no fields have been added since the last flush.</p>
     */
    void sendAllEvents();
}
