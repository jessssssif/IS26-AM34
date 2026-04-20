package it.polimi.ingsw.game.controller.listener;

/**
 * Observer interface for outgoing game events.
 *
 * <p>Any state change that must be communicated to the clients goes through
 * this interface. The caller builds the event field by field with
 * {@link #AddEvent}, then calls {@link #SendAllEvents} to flush everything
 * as a single serialised message.</p>
 *
 * <p>Typical usage inside a listener callback:</p>
 * <pre>
 *   eventHandler.AddEvent("event",     "FOOD_CHANGED");
 *   eventHandler.AddEvent("recipient", player.getNickname()); // omit for broadcasts
 *   eventHandler.AddEvent("food",      newFood);
 *   eventHandler.SendAllEvents();
 * </pre>
 *
 * <p>The concrete implementation ({@link EventHandlerImpl}) serialises the
 * accumulated fields with Jackson and writes one JSON line per
 * {@code SendAllEvents} call.  When the real network layer is ready, a
 * different implementation can be injected without touching any game logic.</p>
 *
 * <p><strong>Convention:</strong></p>
 * <ul>
 *   <li>Every event must have an {@code "event"} field (the event type name).</li>
 *   <li>Player-directed events must also have a {@code "recipient"} field with
 *       the target player's nickname.  Broadcast events omit it.</li>
 *   <li>{@link #SendAllEvents} always clears the accumulator, so the next
 *       {@code AddEvent} call starts a fresh event.</li>
 * </ul>
 */
public interface EventHandler {

    /**
     * Adds (or replaces) a single field in the event currently being built.
     *
     * @param key   JSON field name (e.g. {@code "event"}, {@code "food"})
     * @param value any Jackson-serialisable value: String, int, boolean,
     *              {@code List<Map<String,Object>>}, etc.
     */
    void AddEvent(String key, Object value);

    /**
     * Serialises all fields accumulated since the last call, sends the
     * resulting message to the transport layer, and clears the accumulator.
     *
     * <p>Does nothing if no fields have been added since the last flush.</p>
     */
    void SendAllEvents();
}