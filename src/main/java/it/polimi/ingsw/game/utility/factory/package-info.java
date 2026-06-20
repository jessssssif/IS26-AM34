/**
 * Factories that construct model objects from the JSON resources loaded by
 * {@link it.polimi.ingsw.game.utility.json.JsonParser}.
 *
 * <p>{@link it.polimi.ingsw.game.utility.factory.CharacterFactory},
 * {@link it.polimi.ingsw.game.utility.factory.BuildingFactory} and
 * {@link it.polimi.ingsw.game.utility.factory.EventFactory} are stateless
 * dispatchers: each takes a type enum
 * ({@link it.polimi.ingsw.game.model.enums.CharacterType},
 * {@link it.polimi.ingsw.game.model.enums.BuildingCardType} or
 * {@link it.polimi.ingsw.game.model.enums.EventCardType}), the card's
 * {@link it.polimi.ingsw.game.model.enums.Era}, and the corresponding
 * {@code JsonNode}, and {@code switch} on the type to construct the matching
 * concrete subclass from {@link it.polimi.ingsw.game.model.cards.character},
 * {@link it.polimi.ingsw.game.model.cards.buildings} or
 * {@link it.polimi.ingsw.game.model.cards.events} with its JSON-supplied
 * parameters (cost, prestige, discounts, icons, ...).
 *
 * <p>{@link it.polimi.ingsw.game.utility.factory.CardFactory} is the
 * higher-level entry point used by
 * {@link it.polimi.ingsw.game.controller.phases.PreparationController}: it
 * loads characters/events/buildings via {@code JsonLoader}, filters them by
 * player count, and assembles the per-era tribal deck (Eras I→II→III with the
 * two Final Events stacked at the bottom) and the building decks, plus the
 * initial {@link it.polimi.ingsw.game.model.Player} list.
 * {@link it.polimi.ingsw.game.utility.factory.DashboardFactory} builds the
 * {@link it.polimi.ingsw.game.model.dashboard.Dashboard} and its
 * sub-components (offer track tiles A-G, leaderboard/turn-order tile) for a
 * given player count, leaving the rows and decks for
 * {@code PreparationController} to fill.
 * <h2>Two layers: "build one card" vs "build a match"</h2>
 * The per-type factories ({@code CharacterFactory}/{@code BuildingFactory}/
 * {@code EventFactory}) know only how to turn one {@code JsonNode} plus its
 * type enum and {@code Era} into one {@code Card} subclass instance — they
 * have no notion of player count, deck order, or how many copies exist.
 * {@code CardFactory}/{@code DashboardFactory} own that policy: filtering by
 * {@code playersNumber}, ordering Eras I&rarr;II&rarr;III with the Final
 * Events at the bottom, and sizing the offer track/leaderboard for the actual
 * player count. This split means the JSON schema and the per-card
 * constructors can change independently of match-setup rules — a future
 * variant with a different deck-assembly order would only touch
 * {@code CardFactory}, not the per-type factories or the JSON resources.
 *
 * @see it.polimi.ingsw.game.utility.json.JsonParser
 * @see it.polimi.ingsw.game.controller.phases.PreparationController
 */
package it.polimi.ingsw.game.utility.factory;
