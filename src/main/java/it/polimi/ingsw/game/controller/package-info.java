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
 * <h2>Why a thin translation layer</h2>
 * The phase controllers in {@link it.polimi.ingsw.game.controller.phases}
 * operate purely on model objects ({@code Player}, {@code Dashboard},
 * {@code Card}); they never see a nickname string or a row/tile index.
 * {@code GameStateController} is the only place that bridges the two worlds:
 * each {@code handleXxx} method resolves the caller's identifiers (nickname
 * &rarr; {@code Player}, tile index &rarr; {@code OfferCard}, card
 * position/name &rarr; {@code Card}) via {@code Dashboard}, then calls
 * straight into the relevant phase controller. If a phase controller ever
 * needs a new piece of information, it asks for the model object it actually
 * needs — the translation step is the only place that has to change to keep
 * supplying it.
 *
 * <h2>Resilience state lives alongside the game state</h2>
 * {@code suspended} and {@code pendingNextRoundAcks} are not transport
 * concerns bolted on afterwards: they are fields on
 * {@code GameStateController} that the round-advancement logic itself
 * consults. A match is {@code suspended} when too few players remain
 * connected to continue (round logic pauses rather than auto-advances);
 * {@code pendingNextRoundAcks} tracks which connected players still owe an
 * explicit "I've seen the resolved events" acknowledgement before the next
 * round can start, and {@code markDisconnected} treats a disconnect during
 * that window as an implicit ack rather than a turn-skip. On reconnect,
 * {@code currentInteractionState} reconstructs exactly which of
 * {@code TURN_ACTION}/{@code PLACE_TOTEM}/{@code WAITING_NEXT_ROUND_ACK}/
 * {@code WAITING}/{@code SUSPENDED}/{@code GAME_ENDED} the returning player is
 * in, purely from this state, so a {@code GAME_STATE_SNAPSHOT} can be rebuilt
 * without the phase controllers tracking "who is mid-turn" anywhere else.
 *
 * @see it.polimi.ingsw.game.controller.phases
 * @see it.polimi.ingsw.game.controller.listener
 * @see it.polimi.ingsw.game.model.dashboard.Dashboard
 */
package it.polimi.ingsw.game.controller;
