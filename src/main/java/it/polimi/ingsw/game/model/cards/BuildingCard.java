package it.polimi.ingsw.game.model.cards;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.enums.BuildingName;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.Collection;

/**
 * Base class for all Building cards. A BuildingCard has a food cost
 * and may provide various effects: passive discounts, event bonuses,
 * or end-game prestige.
 */
public class BuildingCard extends Card {

    private final BuildingName name;
    private final int cost;

    public BuildingCard(Era era, CardType cardType, BuildingName name, int cost) {
        super(era, cardType);
        this.name = name;
        this.cost = cost;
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
     * Calculates the end-game prestige contribution of this building for the given player.
     * Default is {@code 0}; override in subclasses that award end-game PP.
     */
    public int calculateEndGamePrestige(Player player) {
        return 0;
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
     * Sustentance food discount per character of the given type. Default: {@code null}.
     * Overridden by DiscoutSustentance.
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
    @Override
    public String toString() { return name.name(); }

    /**
     * Buildings expose their cost as the only kind-specific extra.
     * No top-level food/prestige: the building's effects are
     * deferred to event resolution / end of game.
     */
    @Override
    public it.polimi.ingsw.shared.match.view.CardView toCardView() {
        java.util.Map<String, String> extras = new java.util.LinkedHashMap<>();
        extras.put("cost", String.valueOf(cost));
        String era = getEra() == null ? null : getEra().name();
        return new it.polimi.ingsw.shared.match.view.CardView(
                name.name(), "BUILDING", era, null, null, extras);
    }
}
