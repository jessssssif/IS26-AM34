package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.cards.CharacterCard;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.List;

/**
 * Artist character card.
 * During Paintings event: gains or loses PP based on total Artist count.
 * At end of game: 10 PP per every 2 Artists.
 */
public class Artist extends CharacterCard {
    public Artist(Era era, CardType cardType, CharacterType characterType, int playersNumber) {
        super(era, cardType, characterType, playersNumber);
    }

    @Override
    public boolean isArtist() { return true; }
    public static int countIn(List<CharacterCard> cards) {
        return (int) cards.stream()
                .filter(CharacterCard::isArtist)
                .count();
    }
}