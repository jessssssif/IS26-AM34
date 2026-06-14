/**
 * The outgoing-event accumulator contract used by every controller in
 * {@link it.polimi.ingsw.game.controller} and
 * {@link it.polimi.ingsw.game.controller.phases}.
 *
 * <p>{@link it.polimi.ingsw.game.controller.listener.EventHandler} has two
 * methods: {@link it.polimi.ingsw.game.controller.listener.EventHandler#addEvent(String, Object)}
 * adds (or replaces) one field of the event currently being built, and
 * {@link it.polimi.ingsw.game.controller.listener.EventHandler#sendAllEvents()}
 * serialises and flushes all fields accumulated since the last call, then
 * clears the accumulator. The convention is that controllers call
 * {@code addEvent} once per field — including the mandatory {@code "event"}
 * type field and, for directed messages, a {@code "recipient"} — and then
 * call {@code sendAllEvents()} exactly once per logical player action or
 * model notification, so each network message corresponds to one coherent
 * game event.
 *
 * <p>{@link it.polimi.ingsw.game.controller.listener.EventHandlerImpl} is the
 * default, dependency-free implementation: it serialises the accumulated map
 * to a single JSON line on {@code System.out}, useful for standalone runs
 * and as the fallback default in every controller constructor. The two real
 * implementations used elsewhere in the project are
 * {@code it.polimi.ingsw.testutil.RecordingEventHandler} (a test double that
 * records every flushed event for assertions) and
 * {@code it.polimi.ingsw.server.match.GameEventAccumulator} (the production
 * adapter that routes each flush to the correct room/recipient over the
 * network).
 *
 * <h2>Why an accumulator instead of a return value</h2>
 * A return-value design would need either one shared "Event" class with a
 * field for every possible payload (Hunt results, Sustentance results, era
 * transitions, ...) or a parallel class hierarchy mirroring every event type.
 * The accumulator sidesteps both: each handler calls {@code addEvent} only
 * for the fields its event actually has, building a
 * {@code Map<String, Object>} one entry at a time, and
 * {@code sendAllEvents()} both flushes that map and clears it — so the next
 * handler starts from an empty accumulator without any handler needing to
 * remember to reset shared state.
 *
 * <h2>One interface, three runtimes</h2>
 * Because every controller depends only on this interface, the exact same
 * {@code GameStateController}/phase-controller code runs unchanged in three
 * configurations: a standalone demo using {@code EventHandlerImpl} (prints
 * each flushed map as one JSON line), a unit test using
 * {@code RecordingEventHandler} (collects the flushed maps for assertions,
 * with no I/O at all), and a live server using
 * {@code GameEventAccumulator} (routes each flush to the correct room and,
 * when present, {@code recipient} over the network). Swapping the
 * implementation is the only thing that changes between "play a game in a
 * terminal", "assert on a sequence of events in a test" and "serve a real
 * match" — the domain and controller code is identical.
 *
 * @see it.polimi.ingsw.server.match.GameEventAccumulator
 */
package it.polimi.ingsw.game.controller.listener;
