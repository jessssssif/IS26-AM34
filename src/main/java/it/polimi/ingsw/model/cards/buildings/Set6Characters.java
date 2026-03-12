package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Set6Characters building.
 * From the moment this building is acquired, grants {@code food} food each time
 * the player completes a new full set of all 6 different character types.
 * Sets already completed at the time of acquisition do not count.
 *
 * Subscribes to {@link OnAddCharacter} via the {@link HookRegistry}.
 */
public class Set6Characters extends BuildingCard {

    /** Food granted each time a new complete set of 6 character types is formed. */
    private final int food;

    /** Counts characters of each type added since this building was acquired. */
    private final Map<CharacterType, Integer> characterCount = new EnumMap<>(CharacterType.class);

    /** How many complete sets have been rewarded so far. */
    private int setsCompleted = 0;

    public Set6Characters(Era era, Boolean isPickable, int food, int cost) {
        super(CardType.BUILDING, era, isPickable, BuildingName.SET6CHARACTER, cost);
        this.food = food;
        for (CharacterType t : CharacterType.values()) {
            characterCount.put(t, 0);
        }
    }

    /**
     * Called by {@link Player#addCharacterCard} after each character is added.
     * Checks if a new complete set of all 6 types has been formed and awards food.
     */
    @Override
    public void onCharacterAdded(Player player, CharacterCard card) {
        CharacterType type = card.getCharacterType();
        characterCount.merge(type, 1, Integer::sum);

        if (Collections.min(characterCount.values()) > setsCompleted) {
            setsCompleted++;
            player.addFood(food);
        }
    }

    public int getFood() { return food; }
}
