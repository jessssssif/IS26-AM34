package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;

/**
 * Ending6Character building.
 * At end of game, grants 6 PP for every complete set of all 6 different character types
 * in the tribe (one of each: Hunter, Shaman, Artist, Constructor, Inventor, Picker).
 */
public class Ending6Character extends BuildingCard {

    private static final int PP_PER_SET = 6;

    public Ending6Character(CardType type, Era era, Boolean isPickable, BuildingName name, int cost) {
        super(type, era, isPickable, name, cost);
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        int minCount = Integer.MAX_VALUE;
        for (CharacterType type : CharacterType.values()) {
            minCount = Math.min(minCount, player.countCharactersByType(type));
        }
        return (minCount == Integer.MAX_VALUE ? 0 : minCount) * PP_PER_SET;
    }
}
