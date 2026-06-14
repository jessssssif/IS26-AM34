/**
 * Concrete {@link it.polimi.ingsw.game.model.cards.CharacterCard} subclasses,
 * one per character type in {@link it.polimi.ingsw.game.model.enums.CharacterType}.
 * All character cards are always pickable at no food cost; their gameplay
 * effect is either immediate (on pick), deferred to an end-of-round event in
 * {@link it.polimi.ingsw.game.model.cards.events}, or counted at end of game.
 *
 * <p>{@link it.polimi.ingsw.game.model.cards.character.Hunter} grants, on
 * pick, 1 food per Hunter already in the tribe (if {@code meal} is set) via
 * {@code Player.triggerHunterMealBonus()}, and contributes food/prestige
 * during the Hunt event. {@link it.polimi.ingsw.game.model.cards.character.Shaman}
 * carries 1-3 star icons, summed via {@code Player.countShamanStars()} to
 * decide the Ritual event's winners and losers.
 * {@link it.polimi.ingsw.game.model.cards.character.Artist} is counted during
 * the Paintings event and contributes end-game prestige per pair of Artists.
 *
 * <p>{@link it.polimi.ingsw.game.model.cards.character.Constructor} reduces
 * every building's food cost by a fixed {@code discountFood} for as long as
 * it is in the tribe (multiple Constructors stack via
 * {@code Player.getTotalConstructorDiscount()}) and contributes a fixed
 * end-game prestige value.
 * {@link it.polimi.ingsw.game.model.cards.character.Inventor} carries one of
 * ten {@link it.polimi.ingsw.game.model.enums.InventorIcon} values and
 * contributes end-game prestige proportional to the number of distinct icons
 * collected. {@link it.polimi.ingsw.game.model.cards.character.Picker} grants
 * a flat food discount during the Sustentance event but never grants food
 * directly.
 *
 * <h2>Why "always pickable, no food cost"</h2>
 * Unlike {@link it.polimi.ingsw.game.model.cards.BuildingCard}, every
 * character card's {@code isPickable} returns {@code true} unconditionally:
 * the phase controller offering the character row never computes a discount
 * or compares against the player's food before allowing the pick. The cost
 * of having taken characters is paid later, collectively, by the Sustentance
 * event, so a player can never be "locked out" of the character row the way
 * an empty-handed player can be locked out of an unaffordable building.
 *
 * <h2>When each effect fires</h2>
 * The six classes above cover every timing a character effect can use:
 * <ul>
 *   <li><b>Immediate, on pick</b> &mdash; {@code Hunter}'s meal bonus fires
 *       the instant the card joins the tribe, via
 *       {@code activateOnPickEffect}/{@code Player.triggerHunterMealBonus()}.</li>
 *   <li><b>Continuously queryable</b> &mdash; {@code Constructor}'s building
 *       discount and {@code Picker}'s Sustentance discount do nothing on
 *       their own; they are read on demand whenever a building is priced or
 *       Sustentance resolves, and stack additively across multiple cards via
 *       {@code Player.getTotalConstructorDiscount()}.</li>
 *   <li><b>Deferred to an event</b> &mdash; {@code Shaman} star icons and
 *       {@code Artist} attendance are summed only when the matching
 *       {@link it.polimi.ingsw.game.model.cards.events event} resolves at end
 *       of round.</li>
 *   <li><b>Counted at end of game</b> &mdash; {@code Constructor}'s flat
 *       prestige, {@code Inventor}'s distinct-icon bonus and {@code Artist}'s
 *       per-pair prestige are computed once, during final scoring, from the
 *       final composition of the tribe.</li>
 * </ul>
 * A single card can combine several of these (e.g. {@code Constructor} is
 * both continuously queryable and end-game scored), but every rulebook
 * effect for this card type fits one of the four.
 *
 * @see it.polimi.ingsw.game.model.cards.CharacterCard
 * @see it.polimi.ingsw.game.model.cards.events
 */
package it.polimi.ingsw.game.model.cards.character;
