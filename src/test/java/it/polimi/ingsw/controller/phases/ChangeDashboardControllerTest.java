//package it.polimi.ingsw.controller.phases;
//
//import it.polimi.ingsw.model.Player;
//import it.polimi.ingsw.model.dashboard.Dashboard;
//import it.polimi.ingsw.utility.factory.DashboardFactory;
//import org.junit.jupiter.api.Test;
//
//import java.util.List;
//import java.util.concurrent.atomic.AtomicInteger;
//
//import static org.junit.jupiter.api.Assertions.assertEquals;
//
//class ChangeDashboardControllerTest {
//
//    @Test
//    void callsOnGameOverWhenDeckIsEmpty() {
//        Dashboard dashboard = DashboardFactory.create(2);
//        List<Player> players = List.of();
//        AtomicInteger newRoundCalls = new AtomicInteger();
//        AtomicInteger gameOverCalls = new AtomicInteger();
//
//        ChangeDashboardController controller = new ChangeDashboardController(
//                players, dashboard, null,
//                newRoundCalls::incrementAndGet,
//                gameOverCalls::incrementAndGet
//        );
//
//        controller.handle();
//
//        assertEquals(0, newRoundCalls.get());
//        assertEquals(1, gameOverCalls.get());
//        assertEquals(1, controller.getCurrentRound());
//    }
//
//    @Test
//    void callsOnNewRoundWhenDeckNotEmpty() {
//        Dashboard dashboard = DashboardFactory.create(2);
//        // Ensure deck remains non-empty even after refillUpperRow draws (players+4 = 6).
//        for (int i = 0; i < 7; i++) {
//            dashboard.getDeque().add(new it.polimi.ingsw.model.cards.character.Hunter(
//                    it.polimi.ingsw.model.enums.CardType.CHARACTER,
//                    it.polimi.ingsw.model.enums.Era.I,
//                    it.polimi.ingsw.model.enums.CharacterType.HUNTER,
//                    2,
//                    false
//            ));
//        }
//        List<Player> players = List.of();
//        AtomicInteger newRoundCalls = new AtomicInteger();
//        AtomicInteger gameOverCalls = new AtomicInteger();
//
//        ChangeDashboardController controller = new ChangeDashboardController(
//                players, dashboard, null,
//                newRoundCalls::incrementAndGet,
//                gameOverCalls::incrementAndGet
//        );
//
//        controller.handle();
//
//        assertEquals(1, newRoundCalls.get());
//        assertEquals(0, gameOverCalls.get());
//        assertEquals(1, controller.getCurrentRound());
//    }
//}
