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
    private final int star;

    public Shaman(CardType cardType, Era era, boolean pickable,
                  CharacterType characterType, int playersNumber, int star) {
        super(cardType, era, pickable, characterType, playersNumber);
        this.star = star;
    }

    @Override
    public void activateOnPickEffect(Player player) { /* no-op */ }

    public int getStar() { return star; }
}
