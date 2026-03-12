package it.polimi.ingsw.model.cards.character;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;

/**
 * Constructor character card.
 * During game: reduces every Building food cost by {@code discountFood}.
 * Multiple Constructors stack (see {@link Player#getTotalConstructorDiscount()}).
 * At end of game: provides {@code endGamePrestige} PP.
 */
public class Constructor extends CharacterCard {
    private final int discountFood;
    private final int endGamePrestige;

    public Constructor(CardType cardType, Era era, boolean pickable,
                       CharacterType characterType, int playersNumber,
                       int discountFood, int endGamePrestige) {
        super(cardType, era, pickable, characterType, playersNumber);
        this.discountFood = discountFood;
        this.endGamePrestige = endGamePrestige;
    }

    @Override
    public void activateOnPickEffect(Player player) { /* no-op */ }

    @Override
    public int givesDiscountOnBuildingAcquisto() { return discountFood; }

    public int getEndGamePrestige() { return endGamePrestige; }
}
