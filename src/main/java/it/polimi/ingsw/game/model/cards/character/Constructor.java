package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.CharacterCard;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;


import java.util.Map;
/**
 * Constructor character card.
 * During game: reduces every Building food cost by {@code discountFood}.
 * Multiple Constructors stack (see {@link Player#getTotalConstructorDiscount()}).
 * At end of game: provides {@code endGamePrestige} PP.
 */
public class Constructor extends CharacterCard {
    private final int discountFood;
    private final int endGamePrestige;

    public Constructor(Era era, CardType cardType, CharacterType characterType, int playersNumber, int discountFood, int endGamePrestige) {
        super(era, cardType, characterType, playersNumber);
        this.discountFood = discountFood;
        this.endGamePrestige = endGamePrestige;
    }

    @Override
    public int givesDiscountOnBuildingPurchase() { return discountFood; }

    @Override
    public int getEndGamePrestige(Player player) {
        return this.endGamePrestige;
    }
    @Override
    public boolean isConstructor() { return true; }

    @Override
    protected void addCharacterExtras(Map<String, String> extras) {
        extras.put("discount", String.valueOf(discountFood));
        extras.put("endGamePP", String.valueOf(endGamePrestige));
    }
}
