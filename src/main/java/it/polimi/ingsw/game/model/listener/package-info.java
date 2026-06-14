/**
 * Model-side Observer interfaces, implemented by
 * {@link it.polimi.ingsw.game.controller.GameStateController} to receive
 * mutation notifications from {@link it.polimi.ingsw.game.model.Player} and
 * {@link it.polimi.ingsw.game.model.dashboard.Dashboard}.
 *
 * <p>{@link it.polimi.ingsw.game.model.listener.PlayerListener} covers
 * per-player changes: cards added to the tribe
 * ({@code onCharacterCardAdded}/{@code onBuildingCardAdded}), resource
 * changes ({@code onFoodChanged}/{@code onPrestigeChanged}), and end-game
 * building effect computations. {@link it.polimi.ingsw.game.model.listener.DashBoardListener}
 * (note the capitalisation) covers board-wide changes: totem placement and
 * return, row mutations (cards removed, moved, refilled), pickable-card
 * refreshes, the per-event resolution callbacks
 * ({@code onHuntResolved}, {@code onRitualResolved},
 * {@code onPaintingsResolved}, {@code onSustentanceResolved}), era
 * transitions, and game end.
 *
 * <p>Neither interface depends on the network: the model calls these methods
 * purely to report what changed, and
 * {@link it.polimi.ingsw.game.controller.GameStateController} translates each
 * call into one or more outgoing messages via
 * {@link it.polimi.ingsw.game.controller.listener.EventHandler}. This keeps
 * {@link it.polimi.ingsw.game.model} free of any controller or transport
 * dependency.
 *
 * <h2>Why two interfaces instead of one</h2>
 * {@code PlayerListener} and {@code DashBoardListener} are split along the
 * same line as the model itself: {@code GameStateController} registers once
 * per {@code Player} and once on the shared {@code Dashboard} when the match
 * is set up, so a per-player callback (food/prestige changed, a card joined
 * this player's tribe) and a board-wide callback (a row refilled, an event
 * resolved for the whole table) can never be confused — the interface a
 * method belongs to says which object fired it, and therefore who the
 * notification is about. Both lists are plain {@code ArrayList}s holding
 * exactly one listener in practice (the controller), but the Observer shape
 * keeps the model classes from importing {@code GameStateController}
 * directly.
 *
 * <h2>One callback, one network event — but the shape varies</h2>
 * Each listener method maps to exactly one
 * {@code eventHandler.addEvent(...)}/{@code sendAllEvents()} batch in
 * {@code GameStateController}, but the payload follows the rulebook concept,
 * not a fixed envelope: {@code onFoodChanged} addresses a single
 * {@code recipient} with a {@code ROOM}-scoped value, while
 * {@code onSustentanceResolved} sends one event whose payload is a
 * per-player results list. The listener interfaces stay rulebook-shaped —
 * one method per kind of thing that can happen to a player or to the board —
 * while {@code GameStateController} and
 * {@link it.polimi.ingsw.game.controller.listener.EventHandler} own the
 * wire-format decision for each one.
 *
 * @see it.polimi.ingsw.game.controller.GameStateController
 * @see it.polimi.ingsw.game.controller.listener.EventHandler
 */
package it.polimi.ingsw.game.model.listener;
