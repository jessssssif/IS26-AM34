package it.polimi.ingsw.model.cards;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;

/**
 * Base class for all Character cards (Hunters, Shamans, Artists, etc.).
 *
 * Character cards can always be picked at no food cost.
 * Their food requirement is deferred to the Sustentance event.
 *
 * The field {@code playersNumber} indicates the minimum player count
 * required for this card to be included in the tribal deck.
 */
public abstract class CharacterCard extends Card {

    private final CharacterType characterType;

    /**
     * Minimum number of players required for this card to be included in the tribal deck.
     */
    private final int playersNumber;

    protected CharacterCard(CardType cardType, Era era, boolean pickable,
                            CharacterType characterType, int playersNumber) {
        super(cardType, era, pickable);
        this.characterType = characterType;
        this.playersNumber = playersNumber;
    }

    /** Character cards are always pickable — no food cost at pick time. */
    @Override
    public boolean isPickable(Player player) {
        return true;
    }

    public CharacterType getCharacterType() { return characterType; }

    public int getPlayersNumber() { return playersNumber; }
}
