package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingCardType;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Set6Characters building.
 * From the moment this building is acquired, grants {@code food} food each time
 * the player completes a new full set of all 6 different character types.
 * Sets already completed at the time of acquisition do not count.
 *
 */
public class Set6Characters extends BuildingCard {

    /** Food granted each time a new complete set of 6 character types is formed. */
    private final int food;

    /** Counts characters of each type added since this building was acquired. */
    private final Map<CharacterType, Integer> characterCount = new EnumMap<>(CharacterType.class);

    /** How many complete sets have been rewarded so far. */
    private int setsCompleted = 0;

    public Set6Characters(Era era, CardType cardType, BuildingCardType name, int cost, int food) {
        super(era, cardType, name, cost);
        this.food = food;
        initialiseCounters();
    }

    public Set6Characters(Era era, CardType cardType, BuildingCardType name, int cost, int food, int basePrestige) {
        super(era, cardType, name, cost, basePrestige);
        this.food = food;
        initialiseCounters();
    }

    /** Initialise all character-type counts to 0 so missing types correctly prevent set completion. */
    private void initialiseCounters() {
        for (CharacterType t : CharacterType.values()) {
            characterCount.put(t, 0);
        }
    }

    /**
     * Called once by {@link Player#addBuildingCard} right after this building is added.
     * Pre-populates {@code characterCount} and {@code setsCompleted} with the current
     * state so that pre-existing sets are never rewarded.
     */
    @Override
    public void onBuildingAdded(Player player) {
        for (CharacterCard c : player.getCharacterDeque()) {
            characterCount.merge(c.getCharacterType(), 1, Integer::sum);
        }
        // Count complete sets already present at the time this building was acquired.
        // These pre-existing sets must not be rewarded again.
        setsCompleted = characterCount.isEmpty() ? 0 : Collections.min(characterCount.values());
    }
    /**
     * Called by {@link Player#addCharacterCard} for every building owned.
     * Awards food whenever the newly added character completes a new full set.
     */
    @Override
    public void onCharacterAdded(Player player, CharacterCard card) {
        // If the type is not yet in the map it is inserted with value 1;
        // if it already exists the count is incremented by 1.
        characterCount.merge(card.getCharacterType(), 1, Integer::sum);
        // The minimum counter across all types equals the number of complete sets.
        // If that minimum is greater than the previously recorded count, a new set was formed.
        if (Collections.min(characterCount.values()) > setsCompleted) {
            // Record the new completed set and reward the player with food.
            setsCompleted++;
            player.addFood(food);
        }
    }
    @Override
    protected void addBuildingExtras(Map<String, String> extras) {
        extras.put("foodPerSet", String.valueOf(food));
    }
    public int getFood() { return food; }

    @Override
    protected String getEffectDescription() {
        return "Each new full set of 6 different character types: +" + food + " food.";
    }
}