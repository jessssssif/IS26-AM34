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
//class EventStartControllerTest {
//
//    @Test
//    void resolvesEventsAndTriggersDashboardRefresh() {
//        Dashboard dashboard = DashboardFactory.create(2);
//        List<Player> players = List.of();
//        AtomicInteger refreshCalls = new AtomicInteger();
//
//        ChangeDashboardController refresh = new ChangeDashboardController(
//                players, dashboard, null,
//                refreshCalls::incrementAndGet,
//                refreshCalls::incrementAndGet
//        );
//
//        EventStartController eventStart = new EventStartController(players, dashboard, null, refresh);
//        eventStart.handle();
//
//        assertEquals(1, refreshCalls.get());
//    }
//}
