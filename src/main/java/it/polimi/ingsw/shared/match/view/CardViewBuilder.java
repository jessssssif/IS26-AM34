package it.polimi.ingsw.shared.match.view;

import it.polimi.ingsw.game.model.cards.Card;

/**
 * Builds {@link CardView} wire snapshots from server-side {@link Card}
 * instances. This class is the single place that knows the
 * {@code CardView} shape — the model only exposes data through
 * {@link Card#getNormalName()}, {@link Card#getEra()},
 * {@link Card#isCharacterCard()} / {@link Card#isBuildingCard()} /
 * {@link Card#isEventCard()}, and {@link Card#getViewExtras()}.
 *
 * <p>Used by every {@code *Broadcaster} method whose
 * {@link it.polimi.ingsw.shared.match.VirtualView} signature carries a
 * {@link CardView}, so the wire representation of a card is computed
 * consistently regardless of which event it travels with.
 */
public final class CardViewBuilder {

    private CardViewBuilder() {}

    /**
     * Converts a model {@link Card} into its wire {@link CardView}.
     *
     * <p>{@link CardView#food()} and {@link CardView#prestige()} are
     * always {@code null} in the result — this builder does not populate
     * them; callers that need those values (e.g. cost-related
     * notifications) set them separately on the resulting record via its
     * canonical constructor, since {@code Card} alone does not expose a
     * single canonical food/prestige value applicable to every card kind.
     *
     * @param card the model card to snapshot, or {@code null}
     * @return the equivalent {@link CardView}, or {@code null} if {@code card} is {@code null}
     */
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

    /**
     * Classifies a card into its {@link CardView#kind()} string.
     *
     * @param card the card to classify (never {@code null})
     * @return {@code "CHARACTER"}, {@code "BUILDING"}, or {@code "EVENT"}
     *         per {@link Card}'s {@code is*Card()} predicates, or
     *         {@code "UNKNOWN"} if none match
     */
    private static String kindOf(Card card) {
        if (card.isCharacterCard()) return "CHARACTER";
        if (card.isBuildingCard())  return "BUILDING";
        if (card.isEventCard())     return "EVENT";
        return "UNKNOWN";
    }
}
