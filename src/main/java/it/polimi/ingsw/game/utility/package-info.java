/**
 * Top-level utility classes shared across the game domain: configuration
 * loading and basic runtime diagnostics.
 *
 * <p>{@link it.polimi.ingsw.game.utility.ConfigLoader} loads
 * {@code config.properties} from the classpath once at class-init time and
 * exposes typed accessors ({@code getInt}, {@code getLong}, {@code getString},
 * {@code getBoolean}) with caller-supplied defaults. It is used throughout
 * {@link it.polimi.ingsw.game.model.cards.buildings} to read tunable rule
 * constants (e.g. {@code hunt.food.bonus}, {@code flat.prestige.bonus}) so
 * those values are not hard-coded into the card classes.
 * {@link it.polimi.ingsw.game.utility.SystemInfo} is a tiny helper that
 * reports the running Java and JavaFX versions, useful for diagnostics and
 * about-screens.
 *
 * <p>The sub-packages {@link it.polimi.ingsw.game.utility.exceptions},
 * {@link it.polimi.ingsw.game.utility.factory} and
 * {@link it.polimi.ingsw.game.utility.json} provide, respectively, the
 * game-domain exception types, the card/dashboard object factories, and the
 * JSON loading machinery used to build a match's initial state.
 *
 * @see it.polimi.ingsw.game.utility.factory
 * @see it.polimi.ingsw.game.utility.json
 */
package it.polimi.ingsw.game.utility;
