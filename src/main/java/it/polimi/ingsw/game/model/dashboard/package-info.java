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
 * <h2>Why the offer track is a separate structure from the card rows</h2>
 * The upper/lower card rows answer "what can be picked"; the offer track
 * answers "in what order, and with what starting resources, will players pick
 * it". Keeping {@code OfferTrace}/{@code OfferCard} and {@code PositionCard}
 * separate from the row state means the turn-order logic in
 * {@link it.polimi.ingsw.game.controller.phases} only ever touches totems and
 * offer tiles, never the cards themselves &mdash; a player's pick from the
 * rows and the totem move that grants/consumes an offer tile are two
 * independent {@code Dashboard} calls that the phase controllers sequence,
 * not one another's side effects. {@code returnTotem(player, lastSlot)}'s
 * {@code lastSlot} flag is how a disconnected player's totem is pushed to the
 * malus slot without the round/turn logic needing a separate "disconnected"
 * code path through the leaderboard.
 *
 * <h2>Building rows update only at era boundaries</h2>
 * {@code upperBuildingCard}/{@code lowerBuildingCard} are refreshed only from
 * {@code checkAndHandleNewEra}, when {@code Era.requiresBuildingUpdate()} is
 * true for the newly-detected era &mdash; not every round, unlike the main
 * upper/lower rows. This mirrors the rulebook's building deck, which is dealt
 * out in fixed batches per era rather than continuously like the tribal deck.
 * {@code getLowerRowTotal()} merges the two kinds of row back together for
 * callers (e.g. pickable-state broadcasts) that need "everything currently
 * offered" without caring which deck a card came from.
 *
 * @see it.polimi.ingsw.game.controller.phases
 * @see it.polimi.ingsw.game.model.listener.DashBoardListener
 * @see it.polimi.ingsw.game.utility.factory.DashboardFactory
 */
package it.polimi.ingsw.game.model.dashboard;
