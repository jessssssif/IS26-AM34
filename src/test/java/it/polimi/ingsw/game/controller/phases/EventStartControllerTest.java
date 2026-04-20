package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.utility.factory.DashboardFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class EventStartControllerTest {

    @Test
    void resolvesEventsAndTriggersDashboardRefresh() {
        Dashboard dashboard = DashboardFactory.create(2);
        List<Player> players = List.of();
        AtomicInteger refreshCalls = new AtomicInteger();

        ChangeDashboardController refresh = new ChangeDashboardController(
                players, dashboard,
                refreshCalls::incrementAndGet,
                refreshCalls::incrementAndGet
        );

        EventStartController eventStart = new EventStartController(players, dashboard, null, refresh);
        eventStart.handle();

        assertEquals(1, refreshCalls.get());
    }
}
