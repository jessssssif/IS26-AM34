package it.polimi.ingsw.game.utility;

import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.EventCard;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class CardUtility {
    public static List<Card> sortByEra(List<Card> cardList) {
        return cardList.stream()
                .sorted(Comparator.comparing(Card::getEra))
                .collect(Collectors.toList());
    }
}
