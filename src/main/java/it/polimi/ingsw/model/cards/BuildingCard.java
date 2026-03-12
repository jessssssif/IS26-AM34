package it.polimi.ingsw.model.cards;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;

/**
 * Base class for all Building cards.
 *
 * A BuildingCard has a food cost and may provide various effects:
 * passive discounts, event bonuses, or end-game prestige.
 *
 * Buildings that need to react to runtime events (e.g. a character being added)
 * override {@link #register(HookRegistry)} to subscribe to the relevant hooks.
 */
public class BuildingCard extends Card {

    private final BuildingName name;
    private final int cost;

    public BuildingCard(CardType type, Era era, Boolean isPickable, BuildingName name, int cost) {
        super(type, era, isPickable != null ? isPickable : true);
        this.name = name;
        this.cost = cost;
    }

    /**
     * Returns {@code true} iff the player can afford this building
     * after applying all Constructor discounts.
     */
    @Override
    public boolean isPickable(Player player) {
        return if(player.canAfford(this);
    }

    /**
     * No immediate effect on pick for a generic building.
     * Subclasses that trigger an effect on acquisition should override this.
     */
    public void activateOnPickEffect(Player player) {
        if(isPickable(player)){
            //do things
        }
    }

    /**
     * Called by {@link Player#addCharacterCard} after every CharacterCard is added
     * to the owner's tribe (Observer pattern — Player notifies its buildings).
     *
     * Default is a no-op. Override in buildings that must react to new characters
     * (e.g. {@link buildings.Set6Characters}, {@link buildings.InvertorPair}).
     *
     * @param player the player who owns this building
     * @param card   the CharacterCard that was just added
     */
    public void onCharacterAdded(Player player, CharacterCard card) {
        // no-op by default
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
    public boolean isRitualBoost() { return false; }

    /** Extra food per Artist during Paintings. Default: {@code 0}. Overridden by PaintingBoost. */
    public int getPaintingFoodPerArtist() { return 0; }

    /**
     * Sustentance food discount per character of the given type. Default: {@code 0}.
     * Overridden by DiscoutSustentance.
     */
    public int getSustentanceDiscountPerCharacterOfType(CharacterType type) { return 0; }

    /** Extra food when totem lands on a bonus slot. Default: {@code 0}. Overridden by TotemBonus. */
    public int getTotemBonusExtraFood() { return 0; }

    // ── Getters ──────────────────────────────────────────────────────────────

    public BuildingName getName() { return name; }

    public int getCost() { return cost; }
}
