package it.polimi.ingsw.model.cards.character;

import it.polimi.ingsw.Player;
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

    public Inventor(CardType cardType, Era era, boolean pickable,
                    CharacterType characterType, int playersNumber, InventorIcon icon) {
        super(cardType, era, pickable, characterType, playersNumber);
        this.icon = icon;
    }

    @Override
    public void activateOnPickEffect(Player player) { /* no-op */ }

    public InventorIcon getIcon() { return icon; }
}
