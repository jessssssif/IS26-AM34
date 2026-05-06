package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;

import java.util.List;

/**
 * Handles the dashboard refresh sequence after events are resolved each round.
 * <p>Steps executed in order:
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
    private final Runnable onNewRoundReady;
    private final Runnable onGameOver;
    private final EventHandler eventHandler;

    private int currentRound = 0;

    // ── Constructors ──────────────────────────────────────────────────────

    /** Convenience constructor that wires a default {@link EventHandlerImpl}. */
    public ChangeDashboardController(List<Player> players,
                                     Dashboard dashboard,
                                     Runnable onNewRoundReady,
                                     Runnable onGameOver) {
        this(players, dashboard, onNewRoundReady, onGameOver, new EventHandlerImpl());
    }

    public ChangeDashboardController(List<Player> players,
                                     Dashboard dashboard,
                                     Runnable onNewRoundReady,
                                     Runnable onGameOver,
                                     EventHandler eventHandler) {
        this.players        = players;
        this.dashboard      = dashboard;
        this.onNewRoundReady = onNewRoundReady;
        this.onGameOver     = onGameOver;
        this.eventHandler   = eventHandler;
    }

    // ── Main action ───────────────────────────────────────────────────────

    /**
     * Executes the full board refresh sequence.
     * Called by {@link EventStartController} after event resolution.
     */
    public void handle() {
        currentRound++;

        eventHandler.AddEvent("event", "DASHBOARD_REFRESH");
        eventHandler.AddEvent("round", currentRound);
        eventHandler.SendAllEvents();

        // 1. Discard lower row
        dashboard.discardLowerRow();

        // 2. Move upper → lower
        dashboard.moveUpperToLower();

        // 3. Refill upper row
        dashboard.refillUpperRow(players.size());

        // 4. Era check (fires onNewEraStarted listener if a new era is revealed)
        dashboard.checkAndHandleNewEra();

        // 5. Game-over or new-round
        if (dashboard.isDeckEmpty()) {
            eventHandler.AddEvent("event", "GAME_OVER");
            eventHandler.SendAllEvents();
            onGameOver.run();
        } else {
            eventHandler.AddEvent("event", "ROUND_STARTED");
            eventHandler.AddEvent("round", currentRound);
            eventHandler.SendAllEvents();
            onNewRoundReady.run();
        }
    }
}