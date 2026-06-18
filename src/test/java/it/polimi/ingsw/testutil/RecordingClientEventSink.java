package it.polimi.ingsw.testutil;

import it.polimi.ingsw.shared.protocol.ClientEventSink;
import it.polimi.ingsw.shared.protocol.NetworkResponse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Test double for {@link ClientEventSink} that records every
 * {@link NetworkResponse} pushed to a simulated client connection.
 *
 * <p>Used by network/resilience scenario tests that register real
 * {@link it.polimi.ingsw.server.network.ServerConnectionRegistry} connections
 * and need to inspect what {@link it.polimi.ingsw.server.match.ServerMatchEventBroadcaster}
 * actually pushes to each player — e.g. {@code PLAYER_DISCONNECTED},
 * {@code MATCH_SUSPENDED}, {@code GAME_STATE_SNAPSHOT}.
 *
 * <p>Mirrors the dual-queue design of {@link RecordingEventHandler}:
 * {@link #events()} is a full, append-only history (never mutated, so
 * {@link #has}/{@link #count}/{@link #allOf} always see everything ever
 * pushed), while {@link #consume(String)} drains a separate FIFO queue for
 * "pop the next X and inspect it" style assertions without losing history
 * other assertions may still need.
 *
 * <p>{@code pushEvent} can be called from a background thread (e.g. the
 * suspend-timeout scheduler in {@code ConnectionLifecycleHandler}), so all
 * methods are synchronized.
 */
public final class RecordingClientEventSink implements ClientEventSink {

    private final List<NetworkResponse> history = new ArrayList<>();
    private final List<NetworkResponse> pending = new ArrayList<>();

    @Override
    public synchronized void pushEvent(NetworkResponse event) {
        history.add(event);
        pending.add(event);
    }

    /** Full, never-mutated history of every pushed event, in push order. */
    public synchronized List<NetworkResponse> events() {
        return Collections.unmodifiableList(new ArrayList<>(history));
    }

    /** Whether an event of type {@code eventType} was pushed at least once. */
    public synchronized boolean has(String eventType) {
        return history.stream().anyMatch(e -> eventType.equals(e.eventType()));
    }

    /** Number of times an event of type {@code eventType} was pushed. */
    public synchronized int count(String eventType) {
        return (int) history.stream().filter(e -> eventType.equals(e.eventType())).count();
    }

    /** All events of type {@code eventType}, in push order. */
    public synchronized List<NetworkResponse> allOf(String eventType) {
        return history.stream().filter(e -> eventType.equals(e.eventType())).toList();
    }

    /**
     * Removes and returns the first not-yet-consumed event of type
     * {@code eventType}, or {@code null} if none remain. Does not affect
     * {@link #events()}.
     */
    public synchronized NetworkResponse consume(String eventType) {
        for (int i = 0; i < pending.size(); i++) {
            if (eventType.equals(pending.get(i).eventType())) {
                return pending.remove(i);
            }
        }
        return null;
    }

    /** Clears the full history and the pending queue. */
    public synchronized void reset() {
        history.clear();
        pending.clear();
    }
}
