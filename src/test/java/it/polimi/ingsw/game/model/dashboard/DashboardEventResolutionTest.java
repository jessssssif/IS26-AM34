package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.EventCard;
import it.polimi.ingsw.game.model.cards.events.Hunt;
import it.polimi.ingsw.game.model.cards.events.Sustentance;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for event resolution on {@link Dashboard}.
 *
 * <p>Per Mesos rulebook pag. 7 ("FINE DELLA PARTITA"):
 * <blockquote>
 * "La partita finisce alla fine del 10° round, quando cioè il mazzo
 * Tribù è esaurito e non è più possibile ripristinare le file di carte.
 * Al termine di questo round risolvete tutti gli Eventi visibili,
 * <b>anche quelli che si trovano nella fila superiore</b>. Come di
 * consueto, l'Evento Sostentamento deve essere risolto per ultimo."
 * </blockquote>
 *
 * <p>Coverage:
 * <ul>
 *   <li>{@link Dashboard#resolveEvents(List)} (regular round): same-type
 *       events resolve in Era order, Sustentance last.</li>
 *   <li>{@link Dashboard#resolveFinalRoundEvents(List)} (final round):
 *       no-op when the deck is non-empty; when empty, resolves every
 *       visible event across upper AND lower rows, preserving the same
 *       Era + Sustentance-last ordering.</li>
 * </ul>
 */
class DashboardEventResolutionTest {

    /**
     * Regular round, single row: same-type events ordered by Era,
     * Sustentance always last (rulebook pag. 5).
     */
    @Test
    void sameTypeOrderByEraSustentanceLast() {
        List<String> order = new ArrayList<>();
        OrderingHunt huntII = new OrderingHunt(Era.II, "HUNT-II", order);
        OrderingHunt huntI = new OrderingHunt(Era.I, "HUNT-I", order);
        OrderingSustenance sustI = new OrderingSustenance("SUST-I", order);

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(),
                new ArrayList<>(List.of(huntII, sustI, huntI)),
                new OfferTrace(List.of()),
                new ArrayList<>(),
                new ArrayList<>(),
                new ArrayList<>(),
                null,
                new ArrayList<>(),
                new ArrayList<>(),
                Era.I
        );
        dashboard.addListener(mock(DashBoardListener.class));

        dashboard.resolveEvents(List.of(new Player("p", Color.RED)));

        assertEquals(List.of("HUNT-I", "HUNT-II", "SUST-I"), order);
    }

    /**
     * Final round (deck empty): events from BOTH rows resolve, with the
     * same Era + Sustentance-last ordering. Verifies the explicit
     * rulebook directive "anche quelli che si trovano nella fila
     * superiore".
     */
    @Test
    void finalRoundResolvesUpperAndLowerWithSustentanceLast() {
        List<String> order = new ArrayList<>();
        OrderingHunt huntII = new OrderingHunt(Era.II, "HUNT-II", order);
        OrderingHunt huntI = new OrderingHunt(Era.I, "HUNT-I", order);
        OrderingSustenance sustI = new OrderingSustenance("SUST-I", order);

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(List.of(sustI)),
                new ArrayList<>(List.of(huntII, huntI)),
                new OfferTrace(List.of()),
                new ArrayList<>(),
                new ArrayList<>(), // empty deck → final-round resolution enabled
                new ArrayList<>(),
                null,
                new ArrayList<>(),
                new ArrayList<>(),
                Era.I
        );
        dashboard.addListener(mock(DashBoardListener.class));

        dashboard.resolveFinalRoundEvents(List.of(new Player("p", Color.BLUE)));

        assertEquals(List.of("HUNT-I", "HUNT-II", "SUST-I"), order);
    }

    /**
     * {@link Dashboard#resolveFinalRoundEvents(List)} is a no-op when
     * the tribal deck still has cards (it is the deck-emptiness, not
     * just being called, that triggers resolution). With an empty deck
     * every visible event activates exactly once.
     */
    @Test
    void resolvesEventsOnlyWhenDeckEmpty() {
        AtomicInteger activations = new AtomicInteger();
        CountingEvent upperEvent = new CountingEvent(Era.I, EventCardType.HUNT, activations);
        CountingEvent lowerEvent = new CountingEvent(Era.II, EventCardType.RITUAL, activations);

        // Non-empty deck: no resolution must happen.
        Dashboard notFinal = new Dashboard(
                new ArrayList<>(List.of(upperEvent)),
                new ArrayList<>(List.of(lowerEvent)),
                new OfferTrace(List.of()),
                new ArrayList<>(),
                new ArrayList<>(List.of(upperEvent)), // non-empty deck
                new ArrayList<>(),
                null,
                new ArrayList<>(),
                new ArrayList<>(),
                Era.I
        );
        notFinal.resolveFinalRoundEvents(List.of(new Player("p", Color.RED)));
        assertEquals(0, activations.get());

        // Empty deck: every visible event (upper + lower) resolves.
        Dashboard finalRound = new Dashboard(
                new ArrayList<>(List.of(upperEvent)),
                new ArrayList<>(List.of(lowerEvent)),
                new OfferTrace(List.of()),
                new ArrayList<>(),
                new ArrayList<>(), // empty deck
                new ArrayList<>(),
                null,
                new ArrayList<>(),
                new ArrayList<>(),
                Era.I
        );
        finalRound.resolveFinalRoundEvents(List.of(new Player("p", Color.BLUE)));
        assertEquals(2, activations.get());
    }

    // ── Helpers ────────────────────────────────────────────────────────────

    /** Hunt that records its tag on resolution to verify ordering. */
    private static final class OrderingHunt extends Hunt {
        private final String tag;
        private final List<String> sink;

        OrderingHunt(Era era, String tag, List<String> sink) {
            super(era, CardType.EVENT, EventCardType.HUNT, 0);
            this.tag = tag;
            this.sink = sink;
        }

        @Override
        public void activateEffect(List<Player> players, List<DashBoardListener> listeners) {
            sink.add(tag);
        }
    }

    /** Sustentance that records its tag on resolution to verify ordering. */
    private static final class OrderingSustenance extends Sustentance {
        private final String tag;
        private final List<String> sink;

        OrderingSustenance(String tag, List<String> sink) {
            super(Era.I, CardType.EVENT, EventCardType.SUSTENANCE, 1);
            this.tag = tag;
            this.sink = sink;
        }

        @Override
        public void activateEffect(List<Player> players, List<DashBoardListener> listeners) {
            sink.add(tag);
        }
    }

    /** Bare EventCard that counts activations; used when ordering doesn't matter. */
    private static final class CountingEvent extends EventCard {
        private final AtomicInteger activations;

        CountingEvent(Era era, EventCardType type, AtomicInteger activations) {
            super(era, CardType.EVENT, type);
            this.activations = activations;
        }

        @Override
        public void activateEffect(List<Player> players, List<DashBoardListener> listeners) {
            activations.incrementAndGet();
        }
    }
}
