package it.polimi.ingsw.game.model;

import it.polimi.ingsw.game.controller.listener.PlayerListener;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.utility.ConfigLoader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Represents a player in the game.
 * Holds the player's tribe (character and building cards), resources (food and prestige),
 * and color. Notifies a {@link PlayerListener} on every state change so that the
 * controller can forward updates to the view.
 *
 */
public class Player {

    private String nickname;
    private int food;
    private int prestige;
    private final List<CharacterCard> characterDeque;
    private final List<BuildingCard> buildingDeque;
    private Color color;
    /** Connection state. Defaults to true; flipped by the controller on
     *  disconnect/reconnect so the round flow can skip offline players. */
    private boolean online = true;
    /** True for one placement round after a reconnect: the player gets
     *  auto-placed on the first free offer tile instead of being prompted. */
    private boolean pendingReconnect = false;

    /** Observer notified on every food / prestige / card change. */
    private final List<PlayerListener> listeners = new ArrayList<>();

    public Player(String nickname, Color color) {
        this.nickname = nickname;
        this.color = color;
        this.food = 0;
        this.prestige = 0;
        this.characterDeque = new ArrayList<>();
        this.buildingDeque = new ArrayList<>();
    }

    public boolean isOnline() { return online; }
    public void setOnline(boolean online) { this.online = online; }

    public boolean isPendingReconnect() { return pendingReconnect; }
    public void setPendingReconnect(boolean pendingReconnect) { this.pendingReconnect = pendingReconnect; }

    // ── Card management ──────────────────────────────────────────────────────

    /**
     * Adds a CharacterCard to the tribe, notifies the listener,
     * (used by buildings like Set6Characters and InvertorPair).
     * The on-pick effect (e.g. Hunter meal bonus) is NOT triggered here —
     * {@link it.polimi.ingsw.game.controller.phases.PlayerController} calls
     * {@code card.activateOnPickEffect(player)} after this method.
     */
    public void addCharacterCard(CharacterCard card) {
        characterDeque.add(card);
        for (PlayerListener __l : listeners) {
            __l.onCharacterCardAdded(this, card);
        }
        // Notify all owned buildings so they can react (Observer pattern).
        for (BuildingCard b : buildingDeque) {
            b.onCharacterAdded(this, card);
        }
    }

    /**
     * Adds a BuildingCard to the tribe, deducts the effective food cost,
     * notifies the listener, then registers the building's hooks.
     * The on-pick effect is NOT triggered here — the controller calls
     * {@code card.activateOnPickEffect(player)} after this method.
     */
    public void addBuildingCard(BuildingCard card) {
        int actualCost = getEffectiveCost(card);
        removeFood(actualCost);
        buildingDeque.add(card);
        for (PlayerListener __l : listeners) {
            __l.onBuildingCardAdded(this, card, actualCost);
        }
        card.onBuildingAdded(this);
    }

    // ── Resource management ──────────────────────────────────────────────────

    /** Adds food to the player's reserve. Notifies listenerss. */
    public void addFood(int amount) {
        this.food += amount;
        for (PlayerListener __l : listeners) {
            __l.onFoodChanged(this, this.food);
        }
    }

    /** Removes food (minimum 0). Notifies listenerss. */
    public void removeFood(int amount) {
        this.food = Math.max(0, this.food - amount);
        for (PlayerListener __l : listeners) {
            __l.onFoodChanged(this, this.food);
        }
    }
    /** Adds prestige points. Notifies listenerss. */
    public void addPrestige(int amount) {
        this.prestige += amount;
        for (PlayerListener __l : listeners) {
            __l.onPrestigeChanged(this, this.prestige);
        }
    }

    /** Removes prestige points (can go negative). Notifies listenerss. */
    public void removePrestige(int amount) {
        this.prestige -= amount;
        for (PlayerListener __l : listeners) {
            __l.onPrestigeChanged(this, this.prestige);
        }
    }
    public boolean canAfford(BuildingCard card) {
        return food >= getEffectiveCost(card);
    }

    // ── Building-cost queries ────────────────────────────────────────────────

    /**
     * Returns the total food discount from all Constructor cards in the tribe.
     * Multiple Constructors stack; enforced minimum of 0 in {@link #getEffectiveCost}.
     */
    public int getTotalConstructorDiscount() {
        int discount = 0;
        for (CharacterCard c : characterDeque) {
            discount += c.givesDiscountOnBuildingPurchase();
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

    // ── Hunter meal bonus ────────────────────────────────────────────────────

    /**
     * Awards 1 food for each Hunter in the tribe (including the one just added).
     * Called by {@link it.polimi.ingsw.game.model.cards.character.Hunter#activateOnPickEffect}
     * when a Hunter with the meal icon is picked.
     */
    public void triggerHunterMealBonus() {
        int hunters = (int) characterDeque.stream()
                .filter(CharacterCard::isHunter)
                .count();
        addFood(hunters);
    }

    // ── Event-resolution queries ─────────────────────────────────────────────

    /**
     * Returns the total Shaman star icons in the tribe,
     * here because needed also for buildings
     */
    public int countShamanStars() {
        int stars = 0;
        for (CharacterCard c : characterDeque) {
            stars += c.getStars();
        }
        for (BuildingCard b : buildingDeque) {
            stars += b.getShamanStarBonus();
        }
        return stars;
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
    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    public boolean hasRitualShield() {
        for (BuildingCard b : buildingDeque) {
            if (b.isRitualShield()) return true;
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
            int artists = (int) characterDeque.stream()
                    .filter(CharacterCard::isArtist)
                    .count();
            bonus += b.getPaintingFoodPerArtist() * artists;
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
     * End-game PP: Constructors' printed PP, Inventors (count × distinct
     * icons), Artists (10 per pair), plus each Building's contribution.
     * Excludes PP accumulated during play.
     */
    public int calculateEndGamePrestige() {
        int total = 0;

        // Constructors: printed end-game PP on each Constructor.
        for (CharacterCard c : characterDeque) {
            total += c.getEndGamePrestige(this);
        }

        // Inventors: inventorCount * distinct invention icon count.
        // getIcon() returns null for non-Inventor cards, so filtering non-null values isolates Inventors directly
        long inventorCount = characterDeque.stream()
                .map(CharacterCard::getIcon)
                .filter(Objects::nonNull)
                .count();
        long distinctIcons = characterDeque.stream()
                .map(CharacterCard::getIcon)
                .filter(Objects::nonNull)
                .distinct().count();
        total += (int) (inventorCount * distinctIcons);

        // Artists: 10 Prestige every 2 Artists.
        int artistCount = (int) characterDeque.stream()
                .filter(CharacterCard::isArtist)
                .count();
        total += (artistCount / 2) * ConfigLoader.getInt("painting.prestige.per.couple", 10);

        // Buildings: delegate to each building and notify listener for MVC updates.
        for (BuildingCard b : buildingDeque) {
            int buildingPrestige = b.calculateEndGamePrestige(this);
            total += buildingPrestige;
            for (PlayerListener __l : listeners) {
            __l.onEndGameBuildingEffectComputed(this, b, buildingPrestige);
        }
        }
        return total;
    }

    // ── Listener / registry wiring ───────────────────────────────────────────

    public void addListener(PlayerListener listener) {
        if (listener != null && !listeners.contains(listener)) listeners.add(listener);
    }

    /** Counterpart of {@link #addListener}. Kept for Observer API completeness. */
    @SuppressWarnings("unused")
    public void removeListener(PlayerListener listener) {
        listeners.remove(listener);
    }

    // ── Getters ──────────────────────────────────────────────────────────────

    public String getNickname() { return nickname; }

    public int getFood() { return food; }

    public int getPrestige() { return prestige; }

    public Color getColor() { return color; }

    public void setColor(Color color) { this.color = color; }

    public void setNickname(String nickname) { this.nickname = nickname; }

    /** Returns an unmodifiable view of the character tribe. */
    public List<CharacterCard> getCharacterDeque() {
        return Collections.unmodifiableList(characterDeque);
    }

    /** Returns an unmodifiable view of the building tribe. */
    public List<BuildingCard> getBuildingDeque() {
        return Collections.unmodifiableList(buildingDeque);
    }

    /**
     * Players are identified by nickname. Two {@code Player} instances
     * with the same nickname are considered the same player — this
     * keeps {@code Map<Player, …>} keys robust even if a player object
     * is rebuilt during reconnection.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Player other = (Player) o;
        return Objects.equals(this.nickname, other.nickname);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(nickname);
    }
}
