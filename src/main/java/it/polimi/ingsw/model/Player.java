package it.polimi.ingsw;

import it.polimi.ingsw.controller.listener.PlayerListener;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.cards.character.Constructor;
import it.polimi.ingsw.model.cards.character.Inventor;
import it.polimi.ingsw.model.cards.character.Shaman;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Color;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents a player in the game.
 *
 * Holds the player's tribe (character and building cards), resources (food and prestige),
 * and color. Notifies a {@link PlayerListener} on every state change so that the
 * controller can forward updates to the view.
 *
 * Owns a {@link HookRegistry} that building cards register into when added, allowing
 * buildings to react to subsequent game events (e.g. {@link it.polimi.ingsw.model.cards.buildings.Set6Characters}
 * reacting to each character card added).
 */
public class Player {

    private String nickname;
    private int food;
    private int prestige;
    private final List<CharacterCard> characterDeque;
    private final List<BuildingCard> buildingDeque;
    private Color color;

    /** Observer notified on every food / prestige / card change. */
    private PlayerListener listener;

    public Player(String nickname, Color color) {
        this.nickname = nickname;
        this.color = color;
        this.food = 0;
        this.prestige = 0;
        this.characterDeque = new ArrayList<>();
        this.buildingDeque = new ArrayList<>();
    }

    // ── Card management ──────────────────────────────────────────────────────

    /**
     * Adds a CharacterCard to the tribe, notifies the listener, then fires
     * any registered {@link it.polimi.ingsw.model.hook.OnAddCharacter} hooks
     * (used by buildings like Set6Characters and InvertorPair).
     *
     * The on-pick effect (e.g. Hunter meal bonus) is NOT triggered here —
     * {@link it.polimi.ingsw.controller.phasees.PlayerController} calls
     * {@code card.activateOnPickEffect(player)} after this method.
     */
    public void addCharacterCard(CharacterCard card) {
        characterDeque.add(card);
        if (listener != null) {
            listener.onCharacterCardAdded(this, card);
        }
        // Notify all owned buildings so they can react (Observer pattern).
        // e.g. Set6Characters tracks set completion, InvertorPair tracks pairs.
        for (BuildingCard b : buildingDeque) {
            b.onCharacterAdded(this, card);
        }
    }

    /**
     * Adds a BuildingCard to the tribe, deducts the effective food cost,
     * notifies the listener, then registers the building's hooks.
     *
     * The on-pick effect is NOT triggered here — the controller calls
     * {@code card.activateOnPickEffect(player)} after this method.
     */
    public void addBuildingCard(BuildingCard card) {
        int actualCost = getEffectiveCost(card);
        removeFood(actualCost);
        buildingDeque.add(card);
        if (listener != null) {
            listener.onBuildingCardAdded(this, card, actualCost);
        }
    }

    // ── Resource management ──────────────────────────────────────────────────

    /** Adds food to the player's reserve. Notifies the listener. */
    public void addFood(int amount) {
        this.food += amount;
        if (listener != null) {
            listener.onFoodChanged(this, this.food);
        }
    }

    /** Removes food (minimum 0). Notifies the listener. */
    public void removeFood(int amount) {
        this.food = Math.max(0, this.food - amount);
        if (listener != null) {
            listener.onFoodChanged(this, this.food);
        }
    }

    /** Adds prestige points. Notifies the listener. */
    public void addPrestige(int amount) {
        this.prestige += amount;
        if (listener != null) {
            listener.onPrestigeChanged(this, this.prestige);
        }
    }

    /** Removes prestige points (can go negative). Notifies the listener. */
    public void removePrestige(int amount) {
        this.prestige -= amount;
        if (listener != null) {
            listener.onPrestigeChanged(this, this.prestige);
        }
    }

    // ── Building-cost queries ────────────────────────────────────────────────

    /**
     * Returns the total food discount from all Constructor cards in the tribe.
     * Multiple Constructors stack; enforced minimum of 0 in {@link #getEffectiveCost}.
     */
    public int getTotalConstructorDiscount() {
        int discount = 0;
        for (BuildingCard b : buildingDeque) {
            discount += b.givesDiscountOnBuildingAcquisto();
        }
        return discount;
    }

    /**
     * Returns the effective food cost for a building after applying Constructor discounts.
     * Minimum is {@code 0}.
     */
    public int getEffectiveCost(BuildingCard card) {
        return Math.max(0, card.getCost() - getTotalConstructorDiscount());
    }

    /** Returns {@code true} iff the player has enough food to afford the building. */
    public boolean canAfford(BuildingCard card) {
        return food >= getEffectiveCost(card);
    }

    // ── Hunter meal bonus ────────────────────────────────────────────────────

    /**
     * Awards 1 food for each Hunter in the tribe (including the one just added).
     * Called by {@link it.polimi.ingsw.model.cards.character.Hunter#activateOnPickEffect}
     * when a Hunter with the meal icon is picked.
     */
    public void triggerHunterMealBonus() {
        int hunters = countCharactersByType(CharacterType.HUNTER);
        addFood(hunters);
    }

    // ── Event-resolution queries ─────────────────────────────────────────────

    /** Counts characters of the given type in the tribe. */
    public int countCharactersByType(CharacterType type) {
        int count = 0;
        for (CharacterCard c : characterDeque) {
            if (c.getCharacterType() == type) count++;
        }
        return count;
    }

    /**
     * Returns the total Shaman star icons in the tribe, including bonus stars
     * from ShamanDominance buildings.
     */
    public int countShamanStars() {
        int stars = 0;
        for (CharacterCard c : characterDeque) {
            if (c instanceof Shaman shaman) stars += shaman.getStar();
        }
        for (BuildingCard b : buildingDeque) {
            stars += b.getShamanStarBonus();
        }
        return stars;
    }

    /**
     * Returns the total food discount from Picker cards during Sustentance.
     * Each Picker provides 3 food discount.
     */
    public int countPickerDiscount() {
        return countCharactersByType(CharacterType.PICKER) * 3;
    }

    /**
     * Returns the net food needed to feed the tribe during Sustentance,
     * after Picker and DiscoutSustentance building discounts. Minimum: {@code 0}.
     */
    public int getFoodNeededForSustentance() {
        int needed = characterDeque.size() - countPickerDiscount();
        for (BuildingCard b : buildingDeque) {
            for (CharacterType type : CharacterType.values()) {
                needed -= b.getSustentanceDiscountPerCharacterOfType(type)
                        * countCharactersByType(type);
            }
        }
        return Math.max(0, needed);
    }

    /** Returns total extra food per Hunter from HuntBoost buildings. */
    public int getHuntFoodBonusFromBuildings() {
        int bonus = 0;
        for (BuildingCard b : buildingDeque) bonus += b.getHuntFoodBonus();
        return bonus;
    }

    /** Returns total extra prestige per Hunter from HuntBoost buildings. */
    public int getHuntPrestigeBonusFromBuildings() {
        int bonus = 0;
        for (BuildingCard b : buildingDeque) bonus += b.getHuntPrestigeBonus();
        return bonus;
    }

    /** Returns {@code true} if the player owns a RitualShield building. */
    public boolean hasRitualShield() {
        for (BuildingCard b : buildingDeque) {
            if (b.isRitualShield()) return true;
        }
        return false;
    }

    /** Returns {@code true} if the player owns a RitualBoost building. */
    public boolean hasRitualBoost() {
        for (BuildingCard b : buildingDeque) {
            if (b.isRitualBoost()) return true;
        }
        return false;
    }

    /**
     * Returns total extra food from PaintingBoost buildings during the Paintings event.
     * (1 extra food per Artist, per PaintingBoost building owned)
     */
    public int getPaintingFoodBonusFromBuildings() {
        int bonus = 0;
        for (BuildingCard b : buildingDeque) {
            bonus += b.getPaintingFoodPerArtist() * countCharactersByType(CharacterType.ARTIST);
        }
        return bonus;
    }

    /**
     * Returns total extra food from TotemBonus buildings when the totem
     * lands on a food-bonus slot on the turn order tile.
     */
    public int getTotemExtraFoodFromBuildings() {
        int bonus = 0;
        for (BuildingCard b : buildingDeque) bonus += b.getTotemBonusExtraFood();
        return bonus;
    }

    // ── End-game scoring ─────────────────────────────────────────────────────

    /**
     * Calculates and returns all end-game prestige points earned by this player
     * from character and building cards (PP accumulated during play not included).
     *
     * Contributions:
     * <ul>
     *   <li>Each Constructor: its printed end-game PP value</li>
     *   <li>Inventors: inventorCount × distinct invention icon count</li>
     *   <li>Artists: 10 PP per every 2 Artists</li>
     *   <li>Each Building: its {@code calculateEndGamePrestige(player)} value</li>
     * </ul>
     */
    public int calculateEndGamePrestige() {
        int total = 0;

        for (CharacterCard c : characterDeque) {
            if (c instanceof Constructor constructor) {
                total += constructor.getEndGamePrestige();
            }
        }

        long inventorCount = characterDeque.stream()
                .filter(c -> c instanceof Inventor).count();
        long distinctIcons = characterDeque.stream()
                .filter(c -> c instanceof Inventor)
                .map(c -> ((Inventor) c).getIcon())
                .distinct().count();
        total += (int) (inventorCount * distinctIcons);

        int artistCount = countCharactersByType(CharacterType.ARTIST);
        total += (artistCount / 2) * 10;

        for (BuildingCard b : buildingDeque) {
            total += b.calculateEndGamePrestige(this);
        }

        return total;
    }

    // ── Listener / registry wiring ───────────────────────────────────────────

    public void setListener(PlayerListener listener) {
        this.listener = listener;
    }

    // ── Getters ──────────────────────────────────────────────────────────────

    public String getNickname() { return nickname; }

    public int getFood() { return food; }

    public int getPrestige() { return prestige; }

    public Color getColor() { return color; }

    public void setColor(Color color) { this.color = color; }

    /** Returns an unmodifiable view of the character tribe. */
    public List<CharacterCard> getCharacterDeque() {
        return Collections.unmodifiableList(characterDeque);
    }

    /** Returns an unmodifiable view of the building tribe. */
    public List<BuildingCard> getBuildingDeque() {
        return Collections.unmodifiableList(buildingDeque);
    }
}
