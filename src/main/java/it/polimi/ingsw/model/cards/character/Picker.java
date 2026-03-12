package it.polimi.ingsw.model.cards.character;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.CharacterType;
import it.polimi.ingsw.model.enums.Era;

/**
 * Picker character card.
 * During Sustentance: provides a flat food discount of {@code discountOnFeedEvent} (always 3).
 * Queried via {@link Player#countPickerDiscount()}.
 * Note: Pickers never grant food directly.
 */
public class Picker extends CharacterCard {
    private final int discountOnFeedEvent;

    public Picker(CardType cardType, Era era, boolean pickable,
                  CharacterType characterType, int playersNumber, int discountOnFeedEvent) {
        super(cardType, era, pickable, characterType, playersNumber);
        this.discountOnFeedEvent = discountOnFeedEvent;
    }

    @Override
    public void activateOnPickEffect(Player player) { /* no-op */ }

    public int getDiscountOnFeedEvent() { return discountOnFeedEvent; }
}
