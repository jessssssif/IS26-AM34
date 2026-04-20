package it.polimi.ingsw.game.model.cards.buildings;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.enums.BuildingName;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.function.Predicate;

/**
 * EndingCharacters building.
 * At end of game, grants {@code ppPerCharacter} for each character of {@code targetType}
 * in the player's tribe.
 */
public class EndingCharacters extends BuildingCard {

    /** PP awarded per character of {@code targetType}. */
    private final int prestigePerCharacter;
    /** Character type */
    private final Predicate<CharacterCard> matcher;

    public EndingCharacters(Era era, CardType cardType, BuildingName name, int cost, int prestigePerCharacter, Predicate<CharacterCard> matcher) {
        super(era, cardType, name, cost);
        this.prestigePerCharacter = prestigePerCharacter;
        this.matcher = matcher;
    }

    @Override
    public int calculateEndGamePrestige(Player player) {
        long count = player.getCharacterDeque().stream()
                .filter(matcher)
                .count();
        return (int) count * prestigePerCharacter;
    }
}
