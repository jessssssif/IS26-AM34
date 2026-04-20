package it.polimi.ingsw.game.model.cards.character;

import it.polimi.ingsw.game.model.cards.CharacterCard;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;

import java.util.List;

/**
 * Picker character card.
 * During Sustentance: provides a flat food discount of {@code discountOnFeedEvent} (always 3).
 * Note: Pickers never grant food directly.
 */
public class Picker extends CharacterCard {
    private final int discountOnFeedEvent;

    public Picker(Era era, CardType cardType, CharacterType characterType, int playersNumber, int discountOnFeedEvent) {
        super(era, cardType, characterType, playersNumber);
        this.discountOnFeedEvent = discountOnFeedEvent;
    }

    public int getDiscountOnFeedEvent() {
        return discountOnFeedEvent;
    }
    @Override
    public boolean isPicker() { return true; }
    public static int countIn(List<CharacterCard> cards) {
        return (int) cards.stream()
                .filter(CharacterCard::isPicker)
                .count();
    }
}
