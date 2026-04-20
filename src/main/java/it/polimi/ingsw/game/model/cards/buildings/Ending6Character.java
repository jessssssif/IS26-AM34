package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingName;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;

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
    private int lastComputedSets = 0;
    private int lastComputedPrestige = 0;

    public Ending6Character(Era era, CardType cardType, BuildingName name, int cost) {
        super(era, cardType, name, cost);
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        Map<CharacterType, Integer> counts = new EnumMap<>(CharacterType.class);
        for (CharacterType t : CharacterType.values()) {
            counts.put(t, 0);
        }
        for (CharacterCard c : player.getCharacterDeque()) {
            counts.merge(c.getCharacterType(), 1, Integer::sum);
        }
        lastComputedSets = Collections.min(counts.values());
        lastComputedPrestige = lastComputedSets * POINTS_PER_SET;
        return lastComputedPrestige;
    }

    public int getLastComputedSets() {
        return lastComputedSets;
    }
}
