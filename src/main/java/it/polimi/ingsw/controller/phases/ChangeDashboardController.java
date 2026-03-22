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
    private RoundController roundController;  // set after construction for pickable broadcast

    private int currentRound = 0;

    public ChangeDashboardController(List<Player> players,
                                     Dashboard dashboard,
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
     * Wires the roundController so this class can trigger the pickable broadcast
     * after refreshing the dashboard.
     * Call this from GameStateController after all controllers are constructed.
     */
    public void setRoundController(RoundController roundController) {
        this.roundController = roundController;
    }

    /**
     * Executes the full board refresh sequence.
     * Called by {@link EventStartController} after event resolution.
     */
    public void handle() {
        currentRound++;
        System.out.println("[→ BROADCAST] {\"event\":\"DASHBOARD_REFRESH\",\"round\":"
                + currentRound + "}");

        // 1. Discard lower row
        dashboard.discardLowerRow(listener);

        // 2. Move upper → lower
        dashboard.moveUpperToLower(listener);

        // 3. Refill upper row
        dashboard.refillUpperRow(players.size(), listener);

        // 4. Era check
        dashboard.checkAndHandleNewEra(listener);

        // 5. Broadcast updated pickable state for ALL players so every client
        //    can update card lock states before the next round's picks start.
        //    This is the post-dashboard-refresh isPickable notification mentioned
        //    in the requirements.
        
        
    /*    if (roundController != null) {
            for (Player p : players) {
                roundController.broadcastPickableState(p);
            }
        }*/

        // 6. Game-over check
        if (dashboard.isDeckEmpty()) {
            System.out.println("[→ BROADCAST] {\"event\":\"GAME_OVER\"}");
            onGameOver.run();
        } else {
            System.out.println("[→ BROADCAST] {\"event\":\"ROUND_STARTED\",\"round\":"
                    + currentRound + "}");
            onNewRoundReady.run();
        }
    }

    public int getCurrentRound() { return currentRound; }

    public Player getCurrentPlayer() { return players.get(currentRound % players.size()); }
}
