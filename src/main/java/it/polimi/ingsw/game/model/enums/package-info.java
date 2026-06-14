/**
 * Plain enumerations for the game-domain model: card classification,
 * eras, colours, and the small per-character/per-building discriminators.
 *
 * <p>{@link it.polimi.ingsw.game.model.enums.CardType} (CHARACTER, BUILDING,
 * EVENT) and {@link it.polimi.ingsw.game.model.enums.Era} classify every
 * card in the tribal deck. {@code Era} has four values: {@code I}, {@code II}
 * and {@code III} are the three regular eras (II and III also trigger a
 * building-row update via {@link it.polimi.ingsw.game.model.enums.Era#requiresBuildingUpdate()}),
 * and {@code X} marks the two Final Event cards stacked at the bottom of the
 * deck. {@link it.polimi.ingsw.game.model.enums.CharacterType},
 * {@link it.polimi.ingsw.game.model.enums.EventCardType} and
 * {@link it.polimi.ingsw.game.model.enums.BuildingName} enumerate the
 * concrete subclasses in {@link it.polimi.ingsw.game.model.cards.character},
 * {@link it.polimi.ingsw.game.model.cards.events} and
 * {@link it.polimi.ingsw.game.model.cards.buildings} respectively, and are
 * the canonical wire identifiers returned by {@code Card.getNormalName()}.
 *
 * <p>{@link it.polimi.ingsw.game.model.enums.Color} is the set of player
 * totem colours; {@link it.polimi.ingsw.game.model.enums.InventorIcon} is the
 * set of ten invention icons used by
 * {@link it.polimi.ingsw.game.model.cards.character.Inventor} cards; and
 * {@link it.polimi.ingsw.game.model.enums.CardChoice} (UP/DOWN) marks
 * whether an {@link it.polimi.ingsw.game.model.dashboard.OfferCard} grants
 * picks from the upper or lower row.
 *
 * <p>These are game-domain enums only — the network action catalogue
 * ({@code Action}) lives in {@code it.polimi.ingsw.shared.protocol} and is
 * unrelated to this package.
 *
 * <h2>Enums carry behaviour, not just labels</h2>
 * Several of these enums are more than plain discriminators:
 * {@code Era}'s {@code requiresBuildingUpdate()}, {@code isInitiallyVisible()}
 * and {@code toNumber()} encode rulebook timing decisions directly on the
 * enum constant, so {@code Dashboard.checkAndHandleNewEra} and
 * {@code EventCard.getPriority()} (Sustentance's
 * {@code 100 + era.toNumber()}) never need an external lookup table or switch
 * to ask "does this era refresh the building rows?" or "which era comes
 * first?". This mirrors the polymorphism-over-switch design of
 * {@link it.polimi.ingsw.game.model.cards}: the rule lives where the data
 * lives.
 *
 * <h2>One enum constant, one factory branch, one class</h2>
 * {@code CharacterType}, {@code EventCardType} and {@code BuildingName} are
 * the join between three things that must always agree: the JSON deck
 * definition (each card's printed name maps to an enum constant), the
 * {@link it.polimi.ingsw.game.utility.factory} dispatch (each constant maps
 * to exactly one concrete subclass), and the wire identifier returned by
 * {@code Card.getNormalName()} (each constant's name is what the client
 * displays and what the deck-loading JSON references). Adding a new
 * character or building therefore touches exactly one constant here, one
 * factory branch and one new class &mdash; never a scattered set of
 * {@code instanceof} or {@code switch} blocks elsewhere.
 *
 * @see it.polimi.ingsw.game.model.cards
 */
package it.polimi.ingsw.game.model.enums;
