package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.events.Hunt;
import it.polimi.ingsw.game.model.cards.events.Sustentance;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;


/**
 *
 * Unit tests for verifying the correct ordering and resolution of Event cards
 * in the Dashboard class, according to the rules of Crenio Mesos.
 *
 * Specifically, these tests check:
 * 1. Events of the same type resolve in order of Era (lower → higher).
 * 2. Sustentance events always resolve last.
 * 3. Final round resolution respects the ordering across upper and lower rows.
 *
 * Tested Dashboard methods:
 * - {@link Dashboard#resolveEvents(List)}
 * - {@link Dashboard#resolveFinalRoundEvents(List)}
 *
 * Test Methods :
 * {@link #sameTypeEventsResolveByEraAndSustentanceAlwaysLast()}:
 * {@link #finalRoundOrderingAcrossUpperAndLowerStillKeepsSustentanceLast()}:
 *
 */


class EventOrderingTest {

    /**
     * Verifies that events of the same type (e.g., Hunt) are resolved by Era,
     * and Sustentance events are always resolved last.
     * Uses helper classes TrackingEvent and TrackingSustenance to capture
     * the activation order.
     *
     * Tested method:
     * - {@link Dashboard#resolveEvents(List)}
     *
     */


    @Test
    void sameTypeEventsResolveByEraAndSustentanceAlwaysLast() {
        TrackingEvent huntII = new TrackingEvent(Era.II, EventCardType.HUNT, 2);
        TrackingEvent huntI  = new TrackingEvent(Era.I,  EventCardType.HUNT, 1);
        TrackingSustenance sustI = new TrackingSustenance(Era.I, 3);

        List<String> order = new ArrayList<>();
        huntII.setOrderSink(order);
        huntI.setOrderSink(order);
        sustI.setOrderSink(order);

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

        DashBoardListener listener = mock(DashBoardListener.class);
        dashboard.setListener(listener);

        dashboard.resolveEvents(List.of(new Player("p", Color.RED)));

        assertEquals(List.of("HUNT-I", "HUNT-II", "SUST-I"), order);
    }

    /**
     * Verifies that during the final round, events from both upper and lower rows
     * are resolved correctly, with Sustentance events always last.
     *
     * Tested method:
     * - {@link Dashboard#resolveFinalRoundEvents(List)}

     */


    @Test
    void finalRoundOrderingAcrossUpperAndLowerStillKeepsSustentanceLast() {
        TrackingEvent huntII = new TrackingEvent(Era.II, EventCardType.HUNT, 2);
        TrackingEvent huntI  = new TrackingEvent(Era.I,  EventCardType.HUNT, 1);
        TrackingSustenance sustI = new TrackingSustenance(Era.I, 3);

        List<String> order = new ArrayList<>();
        huntII.setOrderSink(order);
        huntI.setOrderSink(order);
        sustI.setOrderSink(order);

        Dashboard dashboard = new Dashboard(
                new ArrayList<>(List.of(sustI)),
                new ArrayList<>(List.of(huntII, huntI)),
                new OfferTrace(List.of()),
                new ArrayList<>(),
                new ArrayList<>(), // empty deck → final round resolution enabled
                new ArrayList<>(),
                null,
                new ArrayList<>(),
                new ArrayList<>(),
                Era.I
        );

        DashBoardListener listener = mock(DashBoardListener.class);
        dashboard.setListener(listener);

        // resolveFinalRoundEvents now takes only (players) — listener is stored on Dashboard
        dashboard.resolveFinalRoundEvents(List.of(new Player("p", Color.BLUE)));

        assertEquals(List.of("HUNT-I", "HUNT-II", "SUST-I"), order);
    }

    private static final class TrackingEvent extends Hunt {
        private final int tag;
        private List<String> sink;

        private TrackingEvent(Era era, EventCardType type, int tag) {
            super(era, CardType.EVENT, type, 0);
            this.tag = tag;
        }

        void setOrderSink(List<String> sink) { this.sink = sink; }

        @Override
        public void activateEffect(List<Player> players,
                                   it.polimi.ingsw.game.controller.listener.DashBoardListener listener) {
            sink.add("HUNT-" + (tag == 1 ? "I" : "II"));
        }
    }

    private static final class TrackingSustenance extends Sustentance {
        private final int tag;
        private List<String> sink;

        private TrackingSustenance(Era era, int tag) {
            super(era, CardType.EVENT, EventCardType.SUSTENANCE, 1);
            this.tag = tag;
        }

        void setOrderSink(List<String> sink) { this.sink = sink; }

        @Override
        public void activateEffect(List<Player> players,
                                   it.polimi.ingsw.game.controller.listener.DashBoardListener listener) {
            sink.add("SUST-" + (tag == 3 ? "I" : "X"));
        }
    }
}
