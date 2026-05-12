package it.polimi.ingsw.game.controller.listener;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Default {@link EventHandler}: serialises one JSON line per
 * {@link #sendAllEvents} call to {@code System.out}.
 *
 * <p>Standalone/test default; server runs wire to
 * {@link it.polimi.ingsw.server.match.GameEventAccumulator} instead.
 * Not thread-safe: one instance per game session.
 */
public class EventHandlerImpl implements EventHandler {

    private final ObjectMapper mapper = new ObjectMapper();

    /** LinkedHashMap to keep insertion order in the output. */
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
     * Flushes accumulated fields as one JSON object to {@code System.out}
     * and clears them. No-op if nothing has been added since last flush.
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