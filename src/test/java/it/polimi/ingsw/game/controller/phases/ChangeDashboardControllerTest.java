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
     * Verifies the two-phase end-of-game flow mandated by the rulebook
     * (pag.7): "La partita finisce alla fine del 10° round, quando cioè
     * il mazzo Tribù è esaurito e non è più possibile ripristinare le
     * file di carte. Al termine di questo round risolvete tutti gli
     * Eventi visibili." → the refill that empties the deck still triggers
     * a new round (with whatever was just put on the board); GAME_OVER
     * only fires at the END of THAT round.
     *
     * <p>Therefore one {@link ChangeDashboardController#handle()} call
     * with an empty deck must fire the new-round callback (final round
     * starts), and the SECOND call — at the end of that round — must
     * fire the game-over callback.
     */

    @Test
    void deckEmptyFiresFinalRoundFirstThenGameOver() {
        Dashboard dashboard = DashboardFactory.create(2);
        List<Player> players = List.of();
        AtomicInteger newRoundCalls = new AtomicInteger();
        AtomicInteger gameOverCalls = new AtomicInteger();

        ChangeDashboardController controller = new ChangeDashboardController(
                players, dashboard,
                newRoundCalls::incrementAndGet,
                gameOverCalls::incrementAndGet
        );

        // First handle() with empty deck → controller fires the final
        // ROUND_STARTED (lastRefillDone=true), not GAME_OVER. Players
        // would play this round with the cards currently on the board.
        controller.handle();
        assertEquals(1, newRoundCalls.get(),
                "final round must still fire onNewRoundReady");
        assertEquals(0, gameOverCalls.get(),
                "game over must not fire on the first handle() — the final round still has to be played");

        // Second handle() — end of that final round. With lastRefillDone
        // latched, the controller skips discard/move/refill (to keep era
        // X events on the board for EndGameController.resolveFinalRoundEvents)
        // and fires GAME_OVER.
        controller.handle();
        assertEquals(1, newRoundCalls.get(),
                "second handle() must NOT trigger another round");
        assertEquals(1, gameOverCalls.get(),
                "game over must fire at the end of the final round");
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