package it.polimi.ingsw.game.model.cards;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.BuildingName;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.shared.match.view.CardView;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Base class for all Building cards. A BuildingCard has a food cost,
 * a printed end-game prestige value (the laurel-wreath number on the
 * card, may be {@code 0}), and may provide various effects: passive
 * discounts, event bonuses, or end-game prestige multipliers.
 *
 * <p>Per the rulebook (page 7, "Fine della partita"):
 * <em>"PP degli Edifici nella vostra tribù (i PP stampati sulle carte,
 * più i PP derivanti dagli eventuali effetti di fine partita)"</em> —
 * end-game scoring sums the {@link #getBasePrestige() printed PP} and
 * the contribution from the per-subclass effect.
 */
public class BuildingCard extends Card {

    private final BuildingName name;
    private final int cost;
    /**
     * Prestige stamped on the card (laurel wreath). Universal to every
     * Building, defaults to {@code 0} when nothing is printed.
     */
    private final int basePrestige;

    public BuildingCard(Era era, CardType cardType, BuildingName name, int cost, int basePrestige) {
        super(era, cardType);
        this.name = name;
        this.cost = cost;
        this.basePrestige = basePrestige;
    }

    /**
     * Convenience constructor for buildings with no printed PP. Equivalent
     * to {@code new BuildingCard(era, cardType, name, cost, 0)}.
     */
    public BuildingCard(Era era, CardType cardType, BuildingName name, int cost) {
        this(era, cardType, name, cost, 0);
    }

    @Override
    public boolean isBuildingCard() { return true; }

    /**
     * Returns {@code true} iff the player can afford this building
     * after applying all Constructor discounts.
     */
    @Override
    public boolean isPickable(Player player) {
        return player.getFood() >= player.getEffectiveCost(this);
    }

    /**
     * No immediate effect on pick for a generic building.
     * Subclasses that trigger an effect on acquisition should override this.
     */
    @Override
    public void activateOnPickEffect(Player player) {
        // no-op for generic building; subclasses override
    }

    /**
     * Called by {@link Player#addCharacterCard} after every CharacterCard is added
     * to the owner's tribe (Observer pattern).
     * Default is a no-op; override in buildings that react to new characters
     * (e.g. Set6Characters, InvertorPair).
     */
    public void onCharacterAdded(Player player, CharacterCard card) {
        // no-op by default
    }

    /** Called by {@link Player#addBuildingCard} when this building is acquired. */
    public void onBuildingAdded(Player player) {
        // default: nessuna reazione
    }

    // ── End-game prestige ────────────────────────────────────────────────────

    /**
     * Returns this building's contribution to the player's end-game
     * prestige. The base implementation returns the printed
     * {@link #getBasePrestige() basePrestige}; subclasses with an
     * end-game effect (Ending6Character, EndingCharacters, EndingBoost,
     * …) MUST override and add their effect to
     * {@code super.calculateEndGamePrestige(player)}.
     */
    public int calculateEndGamePrestige(Player player) {
        return basePrestige;
    }

    // ── Runtime building-effect hooks (queried by event cards / Dashboard) ──

    /** Extra food per Hunter during Hunt. Default: {@code 0}. Overridden by HuntBoost. */
    public int getHuntFoodBonus() { return 0; }

    /** Extra prestige per Hunter during Hunt. Default: {@code 0}. Overridden by HuntBoost. */
    public int getHuntPrestigeBonus() { return 0; }

    /** Additional Shaman star icons during Ritual. Default: {@code 0}. Overridden by ShamanDominance. */
    public int getShamanStarBonus() { return 0; }

    /** Shields from PP loss during Ritual. Default: {@code false}. Overridden by RitualShield. */
    public boolean isRitualShield() { return false; }

    /** Doubles PP for sole Ritual winner. Default: {@code false}. Overridden by RitualBoost. */
    public int applyRitualBoost(int prestige, boolean isSoleWinner) {
        return prestige; // nessun effetto
    }

    /** Extra food per Artist during Paintings. Default: {@code 0}. Overridden by PaintingBoost. */
    public int getPaintingFoodPerArtist() { return 0; }

    /**
     * Sustentance food discount per character of the given type. Default: {@code 0}.
     * Overridden by DiscountSustentance.
     */
    public int getSustentanceDiscount(Collection<CharacterCard> cards) { return 0; }

    /** Extra food when totem lands on a bonus slot. Default: {@code 0}. Overridden by TotemBonus. */
    public int getTotemBonusExtraFood() { return 0; }

    public void extraPickCard(Player player, ExtraPickCallback callback) {
        // default: no post-resolution effect
    }

    // ── Getters ──────────────────────────────────────────────────────────────

    public BuildingName getName() {
        return name;
    }

    public int getCost() { return cost; }

    public int getBasePrestige() { return basePrestige; }

    @Override
    public String toString() { return name.name(); }

    /**
     * Buildings expose {@code cost} and (if non-zero) the printed
     * {@code basePrestige} as common extras. Subclasses contribute
     * effect-specific entries through the {@link #addBuildingExtras}
     * hook (e.g. Set6Characters adds {@code foodPerSet}, EndingCharacters
     * adds {@code prestigePerCharacter} + {@code targetType}).
     * Top-level food/prestige are intentionally {@code null}: every
     * Building number is per-condition (cost, per-set food, per-character
     * PP, …) rather than a single canonical value of either.
     */
    @Override
    public final CardView toCardView() {
        Map<String, String> extras = new LinkedHashMap<>();
        extras.put("cost", String.valueOf(cost));
        if (basePrestige > 0) {
            extras.put("basePrestige", String.valueOf(basePrestige));
        }
        String desc = getEffectDescription();
        if (desc != null && !desc.isBlank()) {
            extras.put("effect", desc);
        }
        addBuildingExtras(extras);
        String era = getEra() == null ? null : getEra().name();
        return new CardView(
                name.name(), "BUILDING", era, null, null, extras);
    }

    /**
     * Hook for buildings that carry payload beyond {@code cost} and
     * {@code basePrestige} (e.g. Set6Characters.food,
     * EndingCharacters.prestigePerCharacter + targetType).
     * Default no-op.
     */
    protected void addBuildingExtras(Map<String, String> extras) {
        // generic building: only cost (and basePrestige if > 0) are exposed
    }

    /**
     * Human-readable description of the building's effect, surfaced as
     * the {@code "effect"} extra in {@link #toCardView()}. The CLI/UI
     * shows it verbatim so a player who doesn't have the rulebook open
     * can understand what the card does. Defaults to {@code null} (no
     * description); every subclass with a real effect should override.
     *
     * <p>Keep it short and active-voice — one sentence at most. Effect
     * triggers ("on pick", "during Hunt", "at end of game") matter more
     * than mechanics ("uses a Predicate matcher").
     */
    protected String getEffectDescription() {
        return null;
    }
}
