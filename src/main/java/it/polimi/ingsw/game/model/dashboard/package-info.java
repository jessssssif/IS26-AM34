/**
 * Shared board state: the upper and lower card rows, the offer track, the
 * turn-order tile, and the building/tribal decks.
 *
 * <p>{@link it.polimi.ingsw.game.model.dashboard.Dashboard} is the central
 * board object. It exposes the visible {@code upperRow}/{@code lowerRow}
 * (characters, buildings and events drawn from the tribal deck), drives the
 * per-round row refresh ({@code discardLowerRow}, {@code moveUpperToLower},
 * {@code refillUpperRow}/{@code refillLowerRow}), detects era transitions and
 * tribal-deck exhaustion ({@code checkAndHandleNewEra},
 * {@code isDeckEmpty}), and resolves end-of-round event cards
 * ({@code resolveEvents}, {@code resolveFinalRoundEvents}). All of these
 * mutations are reported to registered
 * {@link it.polimi.ingsw.game.model.listener.DashBoardListener}s via
 * {@code addListener}, following the same Observer pattern as
 * {@link it.polimi.ingsw.game.model.Player}.
 *
 * <p>{@link it.polimi.ingsw.game.model.dashboard.OfferTrace} is the ordered
 * collection of {@link it.polimi.ingsw.game.model.dashboard.OfferCard} offer
 * tiles (the "offer track"): each tile records how many upper/lower-row picks
 * and how much starting food it grants, and which player's totem (if any)
 * currently occupies it. {@code Dashboard.placeTotem}/{@code returnTotem}
 * mutate the trace as players take their turn in offer-track order, and
 * {@code Dashboard.isOfferCardFree} / {@code getOfferCardForPlayer} let the
 * controller validate and resolve a player's chosen tile.
 * {@link it.polimi.ingsw.game.model.dashboard.PositionCard} models one slot
 * of the turn-order tile (a food bonus or malus plus the colour/queue of
 * totems occupying it), used to compute next round's turn order and the
 * last-position penalty.
 *
 * @see it.polimi.ingsw.game.controller.phases
 * @see it.polimi.ingsw.game.model.listener.DashBoardListener
 * @see it.polimi.ingsw.game.utility.factory.DashboardFactory
 */
package it.polimi.ingsw.game.model.dashboard;
