/**
 * The card type hierarchy shared by all tribal-deck cards.
 *
 * <p>{@link it.polimi.ingsw.game.model.cards.Card} is the abstract root:
 * every card has an {@link it.polimi.ingsw.game.model.enums.Era} and a
 * {@link it.polimi.ingsw.game.model.enums.CardType}, can report whether it
 * {@link it.polimi.ingsw.game.model.cards.Card#isPickable(it.polimi.ingsw.game.model.Player)}
 * for a given player (must never throw — it is also used to build the
 * pickable-state broadcast), and can run an immediate
 * {@link it.polimi.ingsw.game.model.cards.Card#activateOnPickEffect(it.polimi.ingsw.game.model.Player)}
 * when picked (default no-op).
 *
 * <p>{@link it.polimi.ingsw.game.model.cards.CharacterCard} is the abstract
 * base for the six character types in
 * {@link it.polimi.ingsw.game.model.cards.character}: always pickable at no
 * food cost, with concrete subclasses contributing end-game prestige, star
 * icons, discounts, etc. {@link it.polimi.ingsw.game.model.cards.BuildingCard}
 * is the concrete base (directly instantiable, and further specialised) for
 * the buildings in {@link it.polimi.ingsw.game.model.cards.buildings}: each
 * has a food {@code cost} and a printed {@code basePrestige}, pickable only
 * if the player can afford it after Constructor discounts.
 * {@link it.polimi.ingsw.game.model.cards.EventCard} is the abstract base for
 * the four event types in {@link it.polimi.ingsw.game.model.cards.events}:
 * never pickable, resolved at end of round in
 * {@link it.polimi.ingsw.game.model.cards.EventCard#getPriority()} order
 * (Sustentance always last) via
 * {@link it.polimi.ingsw.game.model.cards.EventCard#activateEffect}, which
 * notifies every registered
 * {@link it.polimi.ingsw.game.model.listener.DashBoardListener}.
 *
 * <p>{@link it.polimi.ingsw.game.model.cards.ExtraPickCallback} is the
 * functional interface a building uses to request an extra card pick for its
 * owner (e.g. {@code ExtraTurn}) without depending on the controller layer,
 * keeping the model MVC-compliant.
 *
 * <h2>Design rationale: polymorphism over switch statements</h2>
 * Every card-specific rule from the rulebook — discounts, event bonuses,
 * end-game multipliers, extra turns, icon bonuses — is implemented as a
 * method override on the relevant concrete subclass in
 * {@link it.polimi.ingsw.game.model.cards.character},
 * {@link it.polimi.ingsw.game.model.cards.buildings} or
 * {@link it.polimi.ingsw.game.model.cards.events}, declared here as an
 * overridable hook with a no-op or trivial default on {@code Card}/
 * {@code CharacterCard}/{@code BuildingCard}/{@code EventCard}.
 * {@link it.polimi.ingsw.game.utility.factory} is the single place that maps
 * an enum constant ({@code CharacterType}/{@code BuildingName}/
 * {@code EventCardType}) to a concrete class; every other piece of code —
 * {@code Dashboard}, the phase controllers, {@code Player} — calls the
 * abstract hooks polymorphically and never {@code instanceof}-switches on
 * those enums. Adding a new building or character therefore means adding one
 * subclass and one factory branch, not touching every place that currently
 * lists "all building types".
 *
 * @see it.polimi.ingsw.game.model.cards.buildings
 * @see it.polimi.ingsw.game.model.cards.character
 * @see it.polimi.ingsw.game.model.cards.events
 */
package it.polimi.ingsw.game.model.cards;
