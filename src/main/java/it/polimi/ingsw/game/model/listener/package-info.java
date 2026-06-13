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
 * @see it.polimi.ingsw.game.controller.GameStateController
 * @see it.polimi.ingsw.game.controller.listener.EventHandler
 */
package it.polimi.ingsw.game.model.listener;
