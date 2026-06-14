/**
 * JSON resource loading for card configuration.
 *
 * <p>{@link it.polimi.ingsw.game.utility.json.JsonLoader} reads the
 * classpath resources {@code /cards/characters.json},
 * {@code /cards/buildings.json} and {@code /cards/events.json} with a
 * Jackson {@code ObjectMapper}, and for each entry reads the common fields
 * (type/name, {@link it.polimi.ingsw.game.model.enums.Era}, player count,
 * ...) before delegating to
 * {@link it.polimi.ingsw.game.utility.factory.CharacterFactory},
 * {@link it.polimi.ingsw.game.utility.factory.BuildingFactory} or
 * {@link it.polimi.ingsw.game.utility.factory.EventFactory} to construct the
 * concrete {@link it.polimi.ingsw.game.model.cards.Card} subclass with its
 * type-specific parameters. This is the single point where the static card
 * definitions are turned into the mutable model objects used by a running
 * match, invoked once at preparation time by
 * {@link it.polimi.ingsw.game.utility.factory.CardFactory}.
 *
 * <h2>JSON is read once, then forgotten</h2>
 * {@code JsonLoader} runs exactly once per match, during preparation; every
 * value it reads (cost, prestige, discounts, icons, star counts, ...) is
 * copied into a {@code final} field of the constructed {@code Card} subclass.
 * From that point on {@link it.polimi.ingsw.game.model} never touches Jackson
 * or the classpath again: the JSON dependency is fully contained in this
 * package and used only during that one preparation step, which is what lets
 * {@code game.model} and {@code game.controller} remain plain Java with no
 * serialisation imports.
 *
 * @see it.polimi.ingsw.game.utility.factory
 */
package it.polimi.ingsw.game.utility.json;
