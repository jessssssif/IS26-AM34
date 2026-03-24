package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.utility.factory.DashboardFactory;
import it.polimi.ingsw.model.dashboard.Dashboard;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class GameStartControllerTest {

    @Test
    void allPlayersChooseColorThenCallbackFires() {
        Player a = new Player("alice", null);
        Player b = new Player("bob",   null);
        Dashboard dashboard = DashboardFactory.create(2);

        AtomicInteger started = new AtomicInteger();
        GameStartController ctrl = new GameStartController(List.of(a, b), dashboard, started::incrementAndGet);

        ctrl.handleColorChoice("alice", Color.RED);
        assertEquals(0, started.get()); // not yet — only 1 of 2

        ctrl.handleColorChoice("bob", Color.BLUE);
        assertEquals(1, started.get()); // all chose → callback fired
    }

    @Test
    void colorAssignedToCorrectPlayer() {
        Player a = new Player("alice", null);
        Player b = new Player("bob",   null);
        Dashboard dashboard = DashboardFactory.create(2);

        GameStartController ctrl = new GameStartController(List.of(a, b), dashboard, () -> { });
        ctrl.handleColorChoice("alice", Color.RED);

        assertEquals(Color.RED, a.getColor());
        assertNull(b.getColor());
    }

    @Test
    void duplicateColorIsRejected() {
        Player a = new Player("alice", null);
        Player b = new Player("bob",   null);
        Dashboard dashboard = DashboardFactory.create(2);

        AtomicInteger started = new AtomicInteger();
        GameStartController ctrl = new GameStartController(List.of(a, b), dashboard, started::incrementAndGet);

        ctrl.handleColorChoice("alice", Color.RED);
        ctrl.handleColorChoice("bob",   Color.RED); // duplicate — must be rejected
        assertEquals(0, started.get()); // callback must not fire
        assertNull(b.getColor()); // bob has no color
    }

    @Test
    void unknownNicknameIsIgnored() {
        Player a = new Player("alice", null);
        Dashboard dashboard = DashboardFactory.create(1);

        AtomicInteger started = new AtomicInteger();
        GameStartController ctrl = new GameStartController(List.of(a), dashboard, started::incrementAndGet);

        ctrl.handleColorChoice("nobody", Color.RED); // unknown player
        assertEquals(0, started.get());
        assertNull(a.getColor()); // alice unaffected
    }
}
