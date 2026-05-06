package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.utility.factory.DashboardFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import it.polimi.ingsw.game.model.cards.character.Hunter;
import it.polimi.ingsw.game.model.enums.CardType;
import it.polimi.ingsw.game.model.enums.CharacterType;
import it.polimi.ingsw.game.model.enums.Era;

/**
 * Unit tests for {@link ChangeDashboardController}.
 * <p>
 * This test class verifies the behavior of the dashboard refresh sequence
 * after each round in the game. It specifically checks if the controller
 * correctly triggers the appropriate callbacks depending on the state of
 * the tribal deck.
 * <p>
 * Comportamenti principali testati:
 *  <li>Callback di fine partita quando il mazzo tribale è vuoto.</li>
 *  <li>Callback di nuovo round quando il mazzo tribale contiene ancora carte.</li>
 * <p>
 * La coverage include i principali branch condizionali in
 * {@link ChangeDashboardController#handle()}.
 */

class ChangeDashboardControllerTest {

/**
 * This ensures the controller correctly handles the end-of-game scenario.
 * Tests that when the tribal deck is empty, the game-over callback is triggered,
 * and the new-round callback is not called.
 *
 */

    @Test
    void callsOnGameOverWhenDeckIsEmpty() {
        Dashboard dashboard = DashboardFactory.create(2);
        List<Player> players = List.of();
        AtomicInteger newRoundCalls = new AtomicInteger();
        AtomicInteger gameOverCalls = new AtomicInteger();

        ChangeDashboardController controller = new ChangeDashboardController(
                players, dashboard,
                newRoundCalls::incrementAndGet,
                gameOverCalls::incrementAndGet
        );

        controller.handle();

        assertEquals(0, newRoundCalls.get());
        assertEquals(1, gameOverCalls.get());
    }


/**
 * Ensures the controller correctly handles the scenario where a new round
 * hould begin.
 * Tests that when the tribal deck still contains cards, the new-round callback
 * is triggered, and the game-over callback is not called.
 */
    @Test
    void callsOnNewRoundWhenDeckNotEmpty() {
        Dashboard dashboard = DashboardFactory.create(2);
        // 0 players → refillUpperRow draws 0+4=4 cards; add 5 so 1 remains after the draw.
        for (int i = 0; i < 5; i++) {
            dashboard.addToDeque(new Hunter(
                    Era.I,
                    CardType.CHARACTER,
                    CharacterType.HUNTER,
                    2,
                    false
            ));
        }
        List<Player> players = List.of();
        AtomicInteger newRoundCalls = new AtomicInteger();
        AtomicInteger gameOverCalls = new AtomicInteger();

        ChangeDashboardController controller = new ChangeDashboardController(
                players, dashboard,
                newRoundCalls::incrementAndGet,
                gameOverCalls::incrementAndGet
        );

        controller.handle();

        assertEquals(1, newRoundCalls.get());
        assertEquals(0, gameOverCalls.get());
    }
}