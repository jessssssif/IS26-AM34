package it.polimi.ingsw.model.cards.character;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;

/**
 * Artist character card.
 * During Paintings event: gains or loses PP based on total Artist count.
 * At end of game: 10 PP per every 2 Artists.
 */
public class Artist extends CharacterCard {
    public Artist(CardType cardType, Era era, CharacterType characterType, int playersNumber) {
        super(cardType, era, characterType, playersNumber);
    }
}
