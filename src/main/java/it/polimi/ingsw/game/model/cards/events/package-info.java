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
 * @see it.polimi.ingsw.game.model.cards.EventCard
 * @see it.polimi.ingsw.game.controller.phases.EventStartController
 * @see it.polimi.ingsw.game.model.listener.DashBoardListener
 */
package it.polimi.ingsw.game.model.cards.events;
