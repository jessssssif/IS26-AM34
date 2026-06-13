/**
 * Phase controllers that implement the MESOS match sequence:
 * preparation &rarr; per-round play &rarr; end game.
 *
 * <p>{@link it.polimi.ingsw.game.controller.phases.PreparationController}
 * builds the initial {@link it.polimi.ingsw.game.model.dashboard.Dashboard}
 * (offer track, tribal deck, building decks, starting rows) and the
 * {@link it.polimi.ingsw.game.model.Player} list, then broadcasts
 * {@code PREPARATION_COMPLETE} / {@code BOARD_ROWS_UPDATED}.
 * {@link it.polimi.ingsw.game.controller.phases.GameStartController} then
 * collects each player's colour choice and randomly places the totems on
 * the turn-order tile, fixing the first round's order and starting food.
 *
 * <p>Each round runs in three steps, each owned by a dedicated controller:
 * {@link it.polimi.ingsw.game.controller.phases.RoundController} cycles
 * through every player in offer-track order, delegating the per-turn totem
 * placement / card pick / totem return to
 * {@link it.polimi.ingsw.game.controller.phases.PlayerController} and
 * resolving any {@code ExtraTurn} building once all totems have returned;
 * {@link it.polimi.ingsw.game.controller.phases.EventStartController}
 * resolves the lower row's event cards in rulebook priority order
 * (Sustentance always last); and
 * {@link it.polimi.ingsw.game.controller.phases.ChangeDashboardController}
 * then discards the spent lower row, slides the upper row down, refills the
 * upper row, and detects era transitions or tribal-deck exhaustion. When the
 * deck is empty after refilling,
 * {@link it.polimi.ingsw.game.controller.phases.EndGameController} resolves
 * any remaining visible events, computes end-game prestige, determines the
 * winner(s), persists the result and broadcasts the final leaderboard.
 *
 * <p>{@link it.polimi.ingsw.game.controller.phases.PhaseCallback} is the
 * small synchronous callback used to hand control back to
 * {@link it.polimi.ingsw.game.controller.GameStateController} when a phase
 * controller finishes its work. Every phase controller is constructed with
 * the shared {@link it.polimi.ingsw.game.controller.listener.EventHandler}
 * and {@link it.polimi.ingsw.game.model.dashboard.Dashboard}/
 * {@link it.polimi.ingsw.game.model.Player} references owned by
 * {@code GameStateController}, and emits its own subset of events (e.g.
 * {@code PREPARATION_COMPLETE}, {@code TOTEM_PLACED}, {@code RESOLVING_ROUND_EVENTS},
 * {@code NEW_ERA}, {@code GAME_ENDED}) through that handler.
 *
 * @see it.polimi.ingsw.game.controller.GameStateController
 * @see it.polimi.ingsw.game.model.dashboard
 * @see it.polimi.ingsw.game.utility.exceptions.CardPickException
 */
package it.polimi.ingsw.game.controller.phases;
