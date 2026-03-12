package it.polimi.ingsw.model.cards.character;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;

/**
 * Hunter character card.
 * On pick: if {@code meal == true}, grants 1 food per Hunter in the tribe
 * (including this one) via {@link Player#triggerHunterMealBonus()}.
 * During Hunt event: food and prestige awarded per Hunter by
 * {@link it.polimi.ingsw.model.cards.events.Hunt}.
 */
public class Hunter extends CharacterCard {
    private final boolean meal;

    public Hunter(CardType cardType, Era era, boolean pickable,
                  CharacterType characterType, int playersNumber, boolean meal) {
        super(cardType, era, pickable, characterType, playersNumber);
        this.meal = meal;
    }

    @Override
    public void activateOnPickEffect(Player player) {
        if (meal) player.triggerHunterMealBonus();
    }

    public boolean hasMeal() { return meal; }
}
