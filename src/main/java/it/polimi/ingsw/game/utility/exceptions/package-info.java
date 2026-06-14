/**
 * Custom checked exceptions for the game domain.
 *
 * <p>{@link it.polimi.ingsw.game.utility.exceptions.CardPickException} is
 * thrown by
 * {@link it.polimi.ingsw.game.controller.phases.PlayerController#pickCard}
 * when a card cannot be picked, carrying a
 * {@link it.polimi.ingsw.game.utility.exceptions.CardPickException.Reason}
 * ({@code INSUFFICIENT_FOOD}, {@code UNSUPPORTED_CARD_TYPE} or
 * {@code NULL_ARGUMENT}) describing why. Callers in
 * {@link it.polimi.ingsw.game.controller.phases} catch this exception and
 * forward an {@code ERROR} event to the requesting player via
 * {@link it.polimi.ingsw.game.controller.listener.EventHandler} instead of
 * propagating it further.
 *
 * <h2>Why a checked exception with a Reason enum</h2>
 * {@code CardPickException} is checked, not a boolean return or a
 * {@code null} sentinel, so the compiler forces every {@code pickCard} call
 * site to decide what happens on failure — there is no path where an invalid
 * pick is silently ignored. The {@code Reason} enum lets the catch sites in
 * {@link it.polimi.ingsw.game.controller.phases} translate the failure into
 * a specific {@code ERROR} message for the requesting client ("not enough
 * food", "that card cannot be picked this way", ...) without each call site
 * building its own error string, and without the model layer — which has no
 * concept of network messages — needing to format one either.
 *
 * @see it.polimi.ingsw.game.controller.phases.PlayerController
 */
package it.polimi.ingsw.game.utility.exceptions;
