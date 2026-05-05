package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.cards.CharacterCard;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.InventorIcon;

/**
 * Inventor character card.
 * At end of game: contributes (inventorCount × distinctIconCount) PP.
 * There are 10 distinct invention icons.
 */
public class Inventor extends CharacterCard {
    private final InventorIcon icon;

    public Inventor(Era era, CardType cardType, CharacterType characterType, int playersNumber, InventorIcon icon) {
        super(era, cardType, characterType, playersNumber);
        this.icon = icon;
    }

    @Override
    public InventorIcon getIcon() {
        return icon;
    }
    @Override
    public boolean isInventor() { return true; }

    @Override
    protected void addCharacterExtras(java.util.Map<String, String> extras) {
        if (icon != null) extras.put("icon", icon.name());
    }
}
