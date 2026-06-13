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
 * @see it.polimi.ingsw.server.match.GameEventAccumulator
 */
package it.polimi.ingsw.game.controller.listener;
