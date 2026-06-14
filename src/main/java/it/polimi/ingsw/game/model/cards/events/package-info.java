/**
 * Concrete {@link it.polimi.ingsw.game.model.cards.EventCard} subclasses,
 * one per {@link it.polimi.ingsw.game.model.enums.EventCardType}. Event
 * cards are never pickable; each is resolved for every player at the end of
 * a round by {@link it.polimi.ingsw.game.controller.phases.EventStartController}
 * via {@link it.polimi.ingsw.game.model.cards.EventCard#activateEffect}, in
 * priority order with Sustentance always last.
 *
 * <p>{@link it.polimi.ingsw.game.model.cards.events.Hunt} grants each player
 * food and prestige proportional to their Hunter count, boosted by any
 * {@link it.polimi.ingsw.game.model.cards.buildings.HuntBoost} buildings and
 * reported via {@code DashBoardListener.onHuntResolved}.
 * {@link it.polimi.ingsw.game.model.cards.events.Paintings} (Pitture
 * Rupestri) compares each player's Artist count against a threshold: at or
 * below it the player loses prestige, above it the player gains prestige per
 * Artist, reported via {@code onPaintingsResolved}.
 *
 * <p>{@link it.polimi.ingsw.game.model.cards.events.Ritual} (Rituale
 * Sciamanico) compares total Shaman star icons (including any
 * {@link it.polimi.ingsw.game.model.cards.buildings.ShamanDominance} bonus):
 * the player(s) with the most stars gain prestige (doubled by
 * {@link it.polimi.ingsw.game.model.cards.buildings.RitualBoost} for a sole
 * winner), the player(s) with the fewest lose prestige (blocked by
 * {@link it.polimi.ingsw.game.model.cards.buildings.RitualShield}); a total
 * tie applies both effects to everyone. Reported via {@code onRitualResolved}.
 *
 * <p>{@link it.polimi.ingsw.game.model.cards.events.Sustentance} (Sostentamento)
 * always resolves last: each player pays 1 food per tribe character (reduced
 * by Picker characters and {@link it.polimi.ingsw.game.model.cards.buildings.DiscountSustentance}
 * buildings); any character that cannot be fed costs the player a fixed
 * prestige penalty instead of being removed. Reported via
 * {@code onSustentanceResolved}.
 *
 * <h2>Why a numeric priority instead of a fixed list</h2>
 * {@code getPriority()} returns {@code getEra().toNumber()} by default, so
 * Hunt/Paintings/Ritual cards resolve in the same order their era was
 * revealed. {@link it.polimi.ingsw.game.model.cards.events.Sustentance}
 * overrides it to {@code 100 + getEra().toNumber()}, a value guaranteed to
 * exceed any era's number, so it always sorts last regardless of how many
 * eras have been played. {@code EventStartController} therefore needs no
 * special-casing for "the food event": it simply sorts the round's revealed
 * event cards by priority and calls {@code activateEffect} in that order.
 *
 * <h2>Resolution is uniform, effects are not</h2>
 * Every event's {@code activateEffect} receives the same
 * {@code List<Player>}/{@code List<DashBoardListener>} pair and is free to
 * mutate every player's food/prestige and call back into the listeners; the
 * controller does not know which event is which. What differs is how each
 * event reads the tribe: Hunt and Paintings count one character type, Ritual
 * sums an icon total across the whole tribe (and can apply both the gain and
 * the loss to the same player on a total tie), and Sustentance is the only
 * event that can remove resources unconditionally &mdash; a prestige penalty
 * in place of an unfed character, never a removed card. Buildings hook into
 * this uniform resolution from the outside (see
 * {@link it.polimi.ingsw.game.model.cards.buildings}) rather than each event
 * needing to know which buildings exist.
 *
 * @see it.polimi.ingsw.game.model.cards.EventCard
 * @see it.polimi.ingsw.game.controller.phases.EventStartController
 * @see it.polimi.ingsw.game.model.listener.DashBoardListener
 */
package it.polimi.ingsw.game.model.cards.events;
