package it.polimi.ingsw.model.cards.buildings;

import it.polimi.ingsw.Player;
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

    public EndingCharacters(CardType type, Era era, Boolean isPickable, BuildingName name,
                            int cost, CharacterType targetType, int ppPerCharacter) {
        super(type, era, isPickable, name, cost);
        this.targetType = targetType;
        this.ppPerCharacter = ppPerCharacter;
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        return player.countCharactersByType(targetType) * ppPerCharacter;
    }
}
