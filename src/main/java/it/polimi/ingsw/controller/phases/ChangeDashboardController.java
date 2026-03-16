package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.dashboard.Dashboard;

import java.util.List;

/**
 * Handles the dashboard refresh sequence after events are resolved each round.
 *
 * Steps executed in order:
 * <ol>
 *   <li>Discard all Character and Event cards from the lower row (Buildings stay)</li>
 *   <li>Move all Character and Event cards from the upper row to the lower row (Buildings stay)</li>
 *   <li>Refill the upper row by drawing (players + 4) cards from the tribal deck</li>
 *   <li>Check if the newly drawn cards triggered a new era; apply era change if so</li>
 *   <li>Check if the tribal deck is now empty; trigger end of game if so</li>
 * </ol>
 */
public class ChangeDashboardController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private final DashBoardListener listener;
    private final Runnable onNewRoundReady;
    private final Runnable onGameOver;

    private int currentRound = 0;

    /**
     * @param players         all players
     * @param dashboard       the game dashboard
     * @param listener        the dashboard listener (GameStateController)
     * @param onNewRoundReady callback when the board is ready for the next round
     * @param onGameOver      callback when the tribal deck is exhausted
     */
    public ChangeDashboardController(List<Player> players, Dashboard dashboard,
                                     DashBoardListener listener,
                                     Runnable onNewRoundReady,
                                     Runnable onGameOver) {
        this.players = players;
        this.dashboard = dashboard;
        this.listener = listener;
        this.onNewRoundReady = onNewRoundReady;
        this.onGameOver = onGameOver;
    }

    /**
     * Executes the full board refresh sequence.
     * Called by {@link EventStartController} after event resolution.
     */
    public void handle() {
        currentRound++;

        dashboard.discardLowerRow(listener);
        // → DashBoardListener.onLowerRowDiscarded()

        dashboard.moveUpperToLower(listener);
        // → DashBoardListener.onUpperRowMovedToLower()

        dashboard.refillUpperRow(players.size(), listener);
        // → DashBoardListener.onUpperRowRefilled()

        dashboard.checkAndHandleNewEra(listener);
        // → DashBoardListener.onNewEraStarted() if triggered

        if (dashboard.isDeckEmpty()) {
            onGameOver.run();
        } else {
            // TODO: view.notifyRoundStarted(currentRound);
            onNewRoundReady.run();
        }
    }

    /** Returns the number of completed rounds (1-based). */
    public int getCurrentRound() {
        return currentRound;
    }
}
