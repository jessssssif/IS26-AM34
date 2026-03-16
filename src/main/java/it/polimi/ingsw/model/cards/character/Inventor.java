package it.polimi.ingsw.model.cards.character;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.InventorIcon;

/**
 * Inventor character card.
 * At end of game: contributes (inventorCount × distinctIconCount) PP.
 * There are 10 distinct invention icons.
 */
public class Inventor extends CharacterCard {
    private final InventorIcon icon;
    public Inventor(CardType cardType, Era era, CharacterType characterType, int playersNumber, InventorIcon icon) {
        super(cardType, era, characterType, playersNumber);
        this.icon = icon;
    }
    public InventorIcon getIcon() { return icon; }
}
