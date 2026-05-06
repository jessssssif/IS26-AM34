package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.CharacterCard;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.List;

import java.util.Map;
/**
 * Hunter character card.
 * On pick: if {@code meal == true}, grants 1 food per Hunter in the tribe
 * (including this one) via {@link Player#triggerHunterMealBonus()}.
 * During Hunt event: food and prestige awarded per Hunter by
 * {@link it.polimi.ingsw.game.model.cards.events.Hunt}.
 */
public class Hunter extends CharacterCard {
    private final boolean meal;

    public Hunter(Era era, CardType cardType, CharacterType characterType, int playersNumber, boolean meal) {
        super(era, cardType, characterType, playersNumber);
        this.meal = meal;
    }

    public void activateOnPickEffect(Player player) {
        if (meal) player.triggerHunterMealBonus();
    }
    public static int countIn(List<CharacterCard> cards) {
        return (int) cards.stream()
                .filter(CharacterCard::isHunter)
                .count();
    }
    public boolean isHunter() { return true; }

    @Override
    protected void addCharacterExtras(Map<String, String> extras) {
        extras.put("meal", String.valueOf(meal));
    }
}
