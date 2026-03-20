package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.CharacterCard;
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
    private int counter;

    public Ending6Character(CardType type, Era era, BuildingName name, int cost) {
        super(type, era, name, cost);
    }

    /*@Override
    public int calculateEndGamePrestige(Player player) {
        //TODO da property
        food= 5;
        int minCount = Integer.MAX_VALUE;
        for (CharacterType type : CharacterType.values()) {
            counter = type.
            minCount = Math.min(minCount, player.countCharactersByType(type));
        }
        return (minCount == Integer.MAX_VALUE ? 0 : minCount) * counter;
    }*/


}
