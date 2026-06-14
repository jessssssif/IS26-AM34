/**
 * Concrete {@link it.polimi.ingsw.game.model.cards.BuildingCard} subclasses,
 * one per distinct building effect defined by the rulebook.
 *
 * <p>End-game scoring buildings:
 * {@link it.polimi.ingsw.game.model.cards.buildings.Ending6Character} grants
 * prestige for every complete set of all six character types acquired after
 * the building itself;
 * {@link it.polimi.ingsw.game.model.cards.buildings.EndingBoost} adds extra
 * prestige equal to the sum of the player's Constructor end-game values;
 * {@link it.polimi.ingsw.game.model.cards.buildings.EndingCharacters} grants
 * a fixed amount per tribe character matching a configured type; and
 * {@link it.polimi.ingsw.game.model.cards.buildings.SetEndingPoints} is an
 * unconditional flat prestige bonus.
 *
 * <p>Event-modifier buildings:
 * {@link it.polimi.ingsw.game.model.cards.buildings.HuntBoost} adds food and
 * prestige per Hunter during the Hunt event;
 * {@link it.polimi.ingsw.game.model.cards.buildings.PaintingBoost} adds food
 * per Artist during the Paintings event;
 * {@link it.polimi.ingsw.game.model.cards.buildings.RitualBoost} doubles
 * prestige gained during the Ritual event for a sole winner;
 * {@link it.polimi.ingsw.game.model.cards.buildings.RitualShield} prevents
 * prestige loss during the Ritual event; and
 * {@link it.polimi.ingsw.game.model.cards.buildings.DiscountSustentance}
 * reduces the Sustentance food cost for tribe characters of a configured
 * type.
 *
 * <p>Acquisition-time and turn-flow buildings:
 * {@link it.polimi.ingsw.game.model.cards.buildings.InventorPair} grants food
 * whenever a new matching pair of Inventor icons is completed after
 * acquisition; {@link it.polimi.ingsw.game.model.cards.buildings.Set6Characters}
 * grants food whenever a new complete set of six character types is formed
 * after acquisition; {@link it.polimi.ingsw.game.model.cards.buildings.ShamanDominance}
 * adds virtual Shaman star icons during the Ritual event;
 * {@link it.polimi.ingsw.game.model.cards.buildings.TotemBonus} grants extra
 * food when the totem returns to a food-bonus slot; and
 * {@link it.polimi.ingsw.game.model.cards.buildings.ExtraTurn} grants the
 * owner one additional card pick after all totems have returned, via
 * {@link it.polimi.ingsw.game.model.cards.ExtraPickCallback}.
 *
 * <h2>Why three categories</h2>
 * The grouping above is not just descriptive: each category overrides a
 * different set of {@code BuildingCard} hooks, all of which default to a
 * no-op/zero/false so every other building can ignore them.
 * <ul>
 *   <li>End-game scoring buildings override
 *       {@code calculateEndGamePrestige(Player)}, called once per building in
 *       the tribe during final scoring.</li>
 *   <li>Event-modifier buildings override the per-event hooks
 *       ({@code getHuntFoodBonus}/{@code getHuntPrestigeBonus},
 *       {@code getShamanStarBonus}, {@code isRitualShield}/
 *       {@code applyRitualBoost}, {@code getPaintingFoodPerArtist},
 *       {@code getSustentanceDiscount}), each called by the matching
 *       {@link it.polimi.ingsw.game.model.cards.events event} while it
 *       resolves.</li>
 *   <li>Acquisition-time and turn-flow buildings override
 *       {@code onCharacterAdded}/{@code onBuildingAdded} (fired immediately
 *       when a new card joins the tribe), {@code getTotemBonusExtraFood}
 *       (consulted when a totem returns to its slot), or
 *       {@code extraPickCard} (consulted once all totems have returned).</li>
 * </ul>
 * Because every hook is invoked uniformly across the whole
 * {@code buildingDeque}, the event/round/scoring code never needs to know
 * which building, if any, actually contributes a non-default value.
 *
 * @see it.polimi.ingsw.game.model.cards.BuildingCard
 * @see it.polimi.ingsw.game.model.cards.events
 */
package it.polimi.ingsw.game.model.cards.buildings;
