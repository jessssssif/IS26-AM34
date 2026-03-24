//package it.polimi.ingsw.model.dashboard;
//
//import it.polimi.ingsw.model.Player;
//import it.polimi.ingsw.model.cards.EventCard;
//import it.polimi.ingsw.model.cards.events.Hunt;
//import it.polimi.ingsw.model.cards.events.Sustentance;
//import it.polimi.ingsw.model.enums.CardType;
//import it.polimi.ingsw.model.enums.Color;
//import it.polimi.ingsw.model.enums.Era;
//import it.polimi.ingsw.model.enums.EventCardType;
//import org.junit.jupiter.api.Test;
//
//import java.util.ArrayList;
//import java.util.List;
//
//import static org.junit.jupiter.api.Assertions.assertEquals;
//
//class EventOrderingTest {
//
//    @Test
//    void sameTypeEventsResolveByEraAndSustentanceAlwaysLast() {
//        TrackingEvent huntII = new TrackingEvent(Era.II, EventCardType.HUNT, 2);
//        TrackingEvent huntI = new TrackingEvent(Era.I, EventCardType.HUNT, 1);
//        TrackingSustenance sustI = new TrackingSustenance(Era.I, 3);
//
//        List<String> order = new ArrayList<>();
//        huntII.setOrderSink(order);
//        huntI.setOrderSink(order);
//        sustI.setOrderSink(order);
//
//        Dashboard dashboard = new Dashboard(
//                new ArrayList<>(),
//                new ArrayList<>(List.of(huntII, sustI, huntI)),
//                new OfferTrace(List.of()),
//                new ArrayList<>(),
//                new ArrayList<>(),
//                new ArrayList<>(),
//                null,
//                new ArrayList<>(),
//                new ArrayList<>(),
//                Era.I
//        );
//
//        dashboard.resolveEvents(List.of(new Player("p", Color.RED)));
//
//        assertEquals(List.of("HUNT-I", "HUNT-II", "SUST-I"), order);
//    }
//
//    @Test
//    void finalRoundOrderingAcrossUpperAndLowerStillKeepsSustentanceLast() {
//        TrackingEvent huntII = new TrackingEvent(Era.II, EventCardType.HUNT, 2);
//        TrackingEvent huntI = new TrackingEvent(Era.I, EventCardType.HUNT, 1);
//        TrackingSustenance sustI = new TrackingSustenance(Era.I, 3);
//
//        List<String> order = new ArrayList<>();
//        huntII.setOrderSink(order);
//        huntI.setOrderSink(order);
//        sustI.setOrderSink(order);
//
//        Dashboard dashboard = new Dashboard(
//                new ArrayList<>(List.of(sustI)),
//                new ArrayList<>(List.of(huntII, huntI)),
//                new OfferTrace(List.of()),
//                new ArrayList<>(),
//                new ArrayList<>(), // empty deck => final round resolution enabled
//                new ArrayList<>(),
//                null,
//                new ArrayList<>(),
//                new ArrayList<>(),
//                Era.I
//        );
//
//        dashboard.resolveFinalRoundEvents(List.of(new Player("p", Color.BLUE)), null);
//        assertEquals(List.of("HUNT-I", "HUNT-II", "SUST-I"), order);
//    }
//
//    private static final class TrackingEvent extends Hunt {
//        private final int tag;
//        private List<String> sink;
//
//        private TrackingEvent(Era era, EventCardType type, int tag) {
//            super(CardType.EVENT, era, type, 0);
//            this.tag = tag;
//        }
//
//        private void setOrderSink(List<String> sink) {
//            this.sink = sink;
//        }
//
//        @Override
//        public void activateEffect(List<Player> players, it.polimi.ingsw.controller.listener.DashBoardListener listener) {
//            sink.add("HUNT-" + (tag == 1 ? "I" : "II"));
//        }
//    }
//
//    private static final class TrackingSustenance extends Sustentance {
//        private final int tag;
//        private List<String> sink;
//
//        private TrackingSustenance(Era era, int tag) {
//            super(CardType.EVENT, era, EventCardType.SUSTENANCE, 1);
//            this.tag = tag;
//        }
//
//        private void setOrderSink(List<String> sink) {
//            this.sink = sink;
//        }
//
//        @Override
//        public void activateEffect(List<Player> players, it.polimi.ingsw.controller.listener.DashBoardListener listener) {
//            sink.add("SUST-" + (tag == 3 ? "I" : "X"));
//        }
//    }
//}
