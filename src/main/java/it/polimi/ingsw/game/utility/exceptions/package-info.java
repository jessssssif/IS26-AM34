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
 * @see it.polimi.ingsw.game.controller.phases.PlayerController
 */
package it.polimi.ingsw.game.utility.exceptions;
