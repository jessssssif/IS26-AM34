package it.polimi.ingsw.shared.match.view;

import it.polimi.ingsw.game.model.cards.Card;

/**
 * Thin façade for building {@link CardView} snapshots from server-side
 * {@link Card} instances. The actual view shape is decided by each
 * card subclass through {@link Card#toCardView()} — no central switch
 * on the card type lives here.
 */
public final class CardViewBuilder {

    private CardViewBuilder() {}

    /**
     * Returns the {@link CardView} for {@code card}, or {@code null}
     * when {@code card} is itself null. Pure delegation to
     * {@link Card#toCardView()}: each subclass owns its own view
     * description.
     */
    public static CardView fromCard(Card card) {
        return card == null ? null : card.toCardView();
    }
}
