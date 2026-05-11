package it.polimi.ingsw.shared.match.view;

import it.polimi.ingsw.game.model.cards.Card;

/**
 * Builds {@link CardView} wire snapshots from server-side {@link Card}
 * instances. This class is the single place that knows the
 * {@code CardView} shape — the model only exposes data through
 * {@link Card#getNormalName()}, {@link Card#getEra()},
 * {@link Card#isCharacterCard()} / {@link Card#isBuildingCard()} /
 * {@link Card#isEventCard()}, and {@link Card#getViewExtras()}.
 */
public final class CardViewBuilder {

    private CardViewBuilder() {}

    public static CardView fromCard(Card card) {
        if (card == null) return null;
        String era = card.getEra() == null ? null : card.getEra().name();
        return new CardView(
                card.getNormalName(),
                kindOf(card),
                era,
                null,
                null,
                card.getViewExtras());
    }

    private static String kindOf(Card card) {
        if (card.isCharacterCard()) return "CHARACTER";
        if (card.isBuildingCard())  return "BUILDING";
        if (card.isEventCard())     return "EVENT";
        return "UNKNOWN";
    }
}
