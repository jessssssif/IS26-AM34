package it.polimi.ingsw.game.model.dashboard;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.EventCard;

import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.enums.EventCardType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;


/**
 * Test class for handling final round events in {@link Dashboard}.
 * Verifies the behavior of {@link Dashboard#resolveFinalRoundEvents(List)},
 * which should activate all visible EventCards (upper and lower rows)
 * **only if the tribal deck is empty**.
 *
 * Uses a special {@link TrackingEvent} to track the number of times events
 * are actually activated, using an AtomicInteger counter.
 */


class DashboardFinalRoundEventsTest {

    /**
     * Effectively verifies the "final round" condition in the Dashboard.
     *
     * Tests that {@link Dashboard#resolveFinalRoundEvents(List)}:
     * 1. Does not activate events if the tribal deck is non-empty.
     * 2. Activates all visible events (upper and lower rows) if the tribal deck is empty.
     */

    @Test
    void resolvesUpperAndLowerEventsOnlyWhenDeckIsEmpty() {
        AtomicInteger activations = new AtomicInteger();
        TrackingEvent upperEvent = new TrackingEvent(Era.I,  EventCardType.HUNT,   activations);
        TrackingEvent lowerEvent = new TrackingEvent(Era.II, EventCardType.RITUAL, activations);

        // Non-empty deck: resolveFinalRoundEvents must do nothing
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

        // Empty deck: resolve both upper and lower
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

    /**
     * Helper class for testing, extends {@link EventCard} and tracks
     *
     * Used to verify that events are only activated in the final round conditions.
     */

    private static final class TrackingEvent extends EventCard {
        private final AtomicInteger activations;

        private TrackingEvent(Era era, EventCardType type, AtomicInteger activations) {
            super(era, CardType.EVENT, type);
            this.activations = activations;
        }

        @Override
        public void activateEffect(List<Player> players,
                                   it.polimi.ingsw.game.controller.listener.DashBoardListener listener) {
            activations.incrementAndGet();
        }
    }
}
