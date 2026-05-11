package it.polimi.ingsw.game.controller.listener;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Concrete implementation of {@link EventHandler}.
 *
 * <p>Accumulates key/value pairs via {@link #addEvent} into a single
 * {@link LinkedHashMap} (ordered so the JSON output is stable), then
 * serialises the whole map to one JSON line via Jackson when
 * {@link #sendAllEvents} is called.</p>
 *
 * <p>Usage pattern inside a listener callback:</p>
 * <pre>
 *   eventHandler.addEvent("event",     "FOOD_CHANGED");
 *   eventHandler.addEvent("recipient", player.getNickname()); // omit for broadcasts
 *   eventHandler.addEvent("food",      newFood);
 *   eventHandler.sendAllEvents();
 * </pre>
 *
 * <p>The output is one JSON object per {@code sendAllEvents()} call,
 * printed to {@code System.out}. This is the standalone/test default
 * implementation: in server runs the controller is wired to
 * {@link it.polimi.ingsw.server.match.GameEventBroadcaster} instead,
 * which dispatches each event over the network.</p>
 *
 * <p><strong>Thread safety:</strong> not thread-safe — each game session
 * should own one instance, accessed from a single thread.</p>
 */
public class EventHandlerImpl implements EventHandler {

    private final ObjectMapper mapper = new ObjectMapper();

    /**
     * Accumulator for the event currently being built.
     * LinkedHashMap preserves insertion order, giving readable JSON output.
     */
    private final Map<String, Object> current = new LinkedHashMap<>();

    // ── EventHandler ──────────────────────────────────────────────────────

    /**
     * Adds (or replaces) a single field in the event being built.* @param key   JSON field name
     * @param value any Jackson-serialisable value (String, int, List, Map, …)
     */
    @Override
    public void addEvent(String key, Object value) {
        current.put(key, value);
    }

    /**
     * Serialises all accumulated fields as one JSON object and prints
     * it. Clears the accumulator afterwards so the next event starts
     * fresh. Does nothing if no fields have been added since the
     * last flush.
     *
     * <p>This default implementation prints to {@code System.out} —
     * useful for tests and standalone debug runs. In production
     * server runs the controller is wired to
     * {@link it.polimi.ingsw.server.match.GameEventBroadcaster}
     * instead, which dispatches the event over the network.
     */
    @Override
    public void sendAllEvents() {
        if (current.isEmpty()) return;
        try {
            System.out.println(mapper.writeValueAsString(current));
        } catch (Exception e) {
            System.err.println("[EventHandler] Serialisation error: " + e.getMessage());
        } finally {
            current.clear();
        }
    }
}