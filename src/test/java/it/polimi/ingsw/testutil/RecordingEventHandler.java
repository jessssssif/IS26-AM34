package it.polimi.ingsw.testutil;

import it.polimi.ingsw.game.controller.listener.EventHandler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Test double for {@link EventHandler} that records every flushed event for
 * later inspection.
 *
 * <p>Two views of the recorded events are kept:
 * <ul>
 *     <li>{@link #events()} — the full, append-only history. Nothing is ever
 *     removed from it, so assertions like {@link #has}, {@link #count} and
 *     {@link #allOf} always see everything that was ever sent, regardless of
 *     what other assertions have already consumed.</li>
 *     <li>{@link #consume(String)} — a separate FIFO queue, seeded with the
 *     same events as they are flushed but drained as they are consumed. This
 *     supports the "pop the next X, inspect its payload, then assert no
 *     further X was sent" style of assertion without losing the full history
 *     that other assertions in the same test may still need.</li>
 * </ul>
 * The two queues are independent: consuming an event does not remove it from
 * {@link #events()}, and reading {@link #events()} does not affect what
 * {@link #consume} returns next.
 */
public final class RecordingEventHandler implements EventHandler {

    private final List<Map<String, Object>> history = new ArrayList<>();
    private final List<Map<String, Object>> pending = new ArrayList<>();
    private final Map<String, Object> current = new LinkedHashMap<>();

    @Override
    public void addEvent(String key, Object value) {
        current.put(key, value);
    }

    @Override
    public void sendAllEvents() {
        if (current.isEmpty()) return;
        Map<String, Object> snapshot = new LinkedHashMap<>(current);
        history.add(snapshot);
        pending.add(snapshot);
        current.clear();
    }

    /** Full, never-mutated history of every flushed event, in send order. */
    public List<Map<String, Object>> events() {
        return Collections.unmodifiableList(history);
    }

    /** Whether an event named {@code eventName} was sent at least once. */
    public boolean has(String eventName) {
        return history.stream().anyMatch(e -> eventName.equals(e.get("event")));
    }

    /** Number of times an event named {@code eventName} was sent. */
    public int count(String eventName) {
        return (int) history.stream().filter(e -> eventName.equals(e.get("event"))).count();
    }

    /** All events named {@code eventName}, in send order. */
    public List<Map<String, Object>> allOf(String eventName) {
        return history.stream().filter(e -> eventName.equals(e.get("event"))).toList();
    }

    /**
     * Removes and returns the first not-yet-consumed event named
     * {@code eventName}, or {@code null} if none remain. Does not affect
     * {@link #events()}.
     */
    public Map<String, Object> consume(String eventName) {
        for (int i = 0; i < pending.size(); i++) {
            if (eventName.equals(pending.get(i).get("event"))) {
                return pending.remove(i);
            }
        }
        return null;
    }

    /** Clears the full history, the pending queue, and any in-progress event. */
    public void reset() {
        history.clear();
        pending.clear();
        current.clear();
    }
}
