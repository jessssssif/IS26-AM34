package it.polimi.ingsw.model.dashboard;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.EventCard;

import it.polimi.ingsw.model.enums.CardType;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.model.enums.EventCardType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class FinalRoundEventsTest {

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

    private static final class TrackingEvent extends EventCard {
        private final AtomicInteger activations;

        private TrackingEvent(Era era, EventCardType type, AtomicInteger activations) {
            super(era, CardType.EVENT, type);
            this.activations = activations;
        }

        @Override
        public void activateEffect(List<Player> players,
                                   it.polimi.ingsw.controller.listener.DashBoardListener listener) {
            activations.incrementAndGet();
        }
    }
}
