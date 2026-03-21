package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.enums.BuildingName;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;

/**
 * EndingCharacters building.
 * At end of game, grants {@code ppPerCharacter} for each character of {@code targetType}
 * in the player's tribe.
 */
public class EndingCharacters extends BuildingCard {

    /** The character type that scores PP at end of game. */
    private final CharacterType targetType;

    /** PP awarded per character of {@code targetType}. */
    private final int ppPerCharacter;
    private int lastComputedMatchingCharacters = 0;
    private int lastComputedPrestige = 0;

    public EndingCharacters(CardType type, Era era, BuildingName name,
                            int cost, CharacterType targetType, int ppPerCharacter) {
        super(type, era, name, cost);
        this.targetType = targetType;
        this.ppPerCharacter = ppPerCharacter;
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        lastComputedMatchingCharacters = player.countCharactersByType(targetType);
        lastComputedPrestige = lastComputedMatchingCharacters * ppPerCharacter;
        return lastComputedPrestige;
    }

    public int getLastComputedMatchingCharacters() {
        return lastComputedMatchingCharacters;
    }

    public int getLastComputedPrestige() {
        return lastComputedPrestige;
    }
}
