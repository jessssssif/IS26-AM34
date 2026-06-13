/**
 * Central per-match controller that drives one game of MESOS from
 * preparation to end game.
 *
 * <p>{@link it.polimi.ingsw.game.controller.GameStateController} is the
 * single object the server (or a standalone test) talks to: it implements
 * {@code ServerControllerApi} for incoming player actions, and
 * {@link it.polimi.ingsw.game.model.listener.DashBoardListener} /
 * {@link it.polimi.ingsw.game.model.listener.PlayerListener} to receive
 * mutation notifications from the model. It owns the {@link it.polimi.ingsw.game.model.Player}
 * list, the {@link it.polimi.ingsw.game.model.dashboard.Dashboard}, and a shared
 * {@link it.polimi.ingsw.game.controller.listener.EventHandler}, and wires
 * itself as a listener on both before constructing the phase controllers in
 * {@link it.polimi.ingsw.game.controller.phases} so that no mutation during
 * setup is missed.
 *
 * <p>Actual game logic is delegated to the phase controllers
 * ({@code GameStartController}, {@code RoundController},
 * {@code EventStartController}, {@code ChangeDashboardController},
 * {@code EndGameController}): {@code GameStateController} resolves
 * client-supplied identifiers (tile index, card position/name) to the real
 * model objects via {@link it.polimi.ingsw.game.model.dashboard.Dashboard}
 * before forwarding the call, and wires the small callbacks
 * ({@code onGameStarted}, {@code onAllPicksDone}, {@code onNewRoundReady})
 * that let each phase controller hand control back once it is done.
 *
 * <p>Every model callback is translated into one or more outgoing events
 * using the {@link it.polimi.ingsw.game.controller.listener.EventHandler}
 * accumulator pattern: each handler calls
 * {@code eventHandler.addEvent(key, value)} for every field of the event,
 * then a single {@code eventHandler.sendAllEvents()} flushes and clears the
 * accumulator. This keeps every logical game action (a pick, a totem
 * placement, an event resolution, ...) as one self-contained outgoing
 * message. The controller also tracks connection state
 * ({@code markDisconnected}/{@code markReconnected}), match suspension, and
 * the {@code NEXT_ROUND_ACK} gate that pauses between rounds until every
 * connected player has reviewed the resolved events.
 *
 * @see it.polimi.ingsw.game.controller.phases
 * @see it.polimi.ingsw.game.controller.listener
 * @see it.polimi.ingsw.game.model.dashboard.Dashboard
 */
package it.polimi.ingsw.game.controller;
