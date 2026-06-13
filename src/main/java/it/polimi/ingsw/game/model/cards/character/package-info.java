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
 * @see it.polimi.ingsw.game.model.cards.CharacterCard
 * @see it.polimi.ingsw.game.model.cards.events
 */
package it.polimi.ingsw.game.model.cards.character;
