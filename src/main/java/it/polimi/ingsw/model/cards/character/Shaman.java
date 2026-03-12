package it.polimi.ingsw.model.cards.character;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;

/**
 * Shaman character card.
 * Carries 1–3 star icons used in the Ritual Shamanic event.
 * Stars summed via {@link Player#countShamanStars()}.
 */
public class Shaman extends CharacterCard {
    private final int stars;

    public Shaman(CardType cardType, Era era, boolean pickable,
                  CharacterType characterType, int playersNumber, int stars) {
        super(cardType, era, pickable, characterType, playersNumber);
        this.stars = stars;
    }

    public int getStars() {
        return stars;
    }
}
