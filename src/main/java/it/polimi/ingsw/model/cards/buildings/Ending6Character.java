package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.Player;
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
 * Ending6Character building.
 * At end of game, grants 6 PP for every complete set of all 6 different character types
 * in the tribe (one of each: Hunter, Shaman, Artist, Constructor, Inventor, Picker).
 */
public class Ending6Character extends BuildingCard {
    private static final int POINTS_PER_SET = 6;
    /** Counts only characters acquired after this building is acquired. */
    private final Map<CharacterType, Integer> charactersPickedAfterBuilding = new EnumMap<>(CharacterType.class);
    private int lastComputedSets = 0;
    private int lastComputedPrestige = 0;

    public Ending6Character(CardType type, Era era, BuildingName name, int cost) {
        super(type, era, name, cost);
        for (CharacterType t : CharacterType.values()) {
            charactersPickedAfterBuilding.put(t, 0);
        }
    }

    @Override
    public void onBuildingAdded(Player player) {
        // Intentionally no pre-population: only cards picked after acquisition count.
    }

    @Override
    public void onCharacterAdded(Player player, CharacterCard card) {
        charactersPickedAfterBuilding.merge(card.getCharacterType(), 1, Integer::sum);
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        lastComputedSets = Collections.min(charactersPickedAfterBuilding.values());
        lastComputedPrestige = lastComputedSets * POINTS_PER_SET;
        return lastComputedPrestige;
    }

    public int getLastComputedSets() {
        return lastComputedSets;
    }

    public int getLastComputedPrestige() {
        return lastComputedPrestige;
    }

    public Map<CharacterType, Integer> getCharactersPickedAfterBuilding() {
        return Collections.unmodifiableMap(charactersPickedAfterBuilding);
    }
}
