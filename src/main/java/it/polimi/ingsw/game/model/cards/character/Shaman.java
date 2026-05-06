package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.CharacterCard;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;


import java.util.Map;
/**
 * Shaman character card.
 * Carries 1–3 star icons used in the Ritual Shamanic event.
 * Stars summed via {@link Player#countShamanStars()}.
 */
public class Shaman extends CharacterCard {
    private final int stars;

    public Shaman(Era era, CardType cardType, CharacterType characterType, int playersNumber, int stars) {
        super(era, cardType, characterType, playersNumber);
        this.stars = stars;
    }

    @Override
    public int getStars() { return stars; }
    @Override
    public boolean isShaman() { return true; }

    @Override
    protected void addCharacterExtras(Map<String, String> extras) {
        extras.put("stars", String.valueOf(stars));
    }
}
