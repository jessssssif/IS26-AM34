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
 *  <li>Latch della final-round + no-op del successivo handle() quando il mazzo tribale è vuoto.</li>
 *  <li>Callback di nuovo round quando il mazzo tribale contiene ancora carte.</li>
 * <p>
 * La coverage include i principali branch condizionali in
 * {@link ChangeDashboardController#handle()}.
 */

class ChangeDashboardControllerTest {

    /**
     * Verifies the final-round latch mandated by the rulebook (pag.7):
     * "La partita finisce alla fine del 10° round, quando cioè il mazzo
     * Tribù è esaurito e non è più possibile ripristinare le file di
     * carte. Al termine di questo round risolvete tutti gli Eventi
     * visibili." → the refill that empties the deck still triggers a new
     * round (with whatever was just put on the board); the next handle()
     * is a no-op because the end-game flow is owned by GameStateController
     * (onAllPicksDone / handleNextRoundAck).
     */

    @Test
    void deckEmptyLatchesFinalRoundAndSecondHandleIsNoOp() {
        Dashboard dashboard = DashboardFactory.create(2);
        List<Player> players = List.of();
        AtomicInteger newRoundCalls = new AtomicInteger();

        ChangeDashboardController controller = new ChangeDashboardController(
                players, dashboard,
                newRoundCalls::incrementAndGet
        );

        // First handle() with empty deck → controller fires the final
        // ROUND_STARTED (lastRefillDone=true). Players still play this
        // last round with whatever the previous refill put on the board.
        controller.handle();
        assertEquals(1, newRoundCalls.get(),
                "final round must still fire onNewRoundReady");

        // Second handle() — end of that final round. With lastRefillDone
        // latched, the controller skips discard/move/refill and returns
        // immediately. End-game flow belongs to GameStateController.
        controller.handle();
        assertEquals(1, newRoundCalls.get(),
                "second handle() must NOT trigger another round");
    }


    /**
     * Ensures the controller correctly handles the scenario where a new round
     * should begin. Tests that when the tribal deck still contains cards, the
     * new-round callback is triggered.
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

        ChangeDashboardController controller = new ChangeDashboardController(
                players, dashboard,
                newRoundCalls::incrementAndGet
        );

        controller.handle();

        assertEquals(1, newRoundCalls.get());
    }
}