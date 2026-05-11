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
    /**
     * Latched on the refill that empties the tribal deck. After that
     * round still plays out normally; the next {@link #handle()} call
     * skips discard/move/refill so the era-X event cards already on the
     * upper row are preserved for
     * {@link Dashboard#resolveFinalRoundEvents}, then fires GAME_OVER.
     */
    private boolean lastRefillDone = false;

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
        // Final-round end: events have already been resolved (see
        // EventStartController.handle() — it skips resolveEvents when
        // the deck is empty, leaving final-event resolution to
        // EndGameController.resolveFinalRoundEvents which sees BOTH
        // rows in one shot, so no double-resolution). We MUST NOT do
        // discard/move here or we'd wipe the era X events that are
        // sitting on the upper row waiting to be resolved.
        if (lastRefillDone) {
            eventHandler.addEvent("event", "GAME_OVER");
            eventHandler.sendAllEvents();
            onGameOver.run();
            return;
        }

        currentRound++;

        eventHandler.addEvent("event", "DASHBOARD_REFRESH");
        eventHandler.addEvent("round", currentRound);
        eventHandler.sendAllEvents();

        // 1. Discard lower row
        dashboard.discardLowerRow();

        // 2. Move upper → lower
        dashboard.moveUpperToLower();

        // 3. Refill upper row
        dashboard.refillUpperRow(players.size());

        // 4. Era check (fires onNewEraStarted listener if a new era is revealed)
        dashboard.checkAndHandleNewEra();

        // 5. Final-round detection vs new-round. The round where the deck
        //    cannot be refilled IS the last round — it gets played normally
        //    with whatever the last refill just put on the board.
        eventHandler.addEvent("event", "ROUND_STARTED");
        eventHandler.addEvent("round", currentRound);
        if (dashboard.isDeckEmpty()) {
            lastRefillDone = true;
            eventHandler.addEvent("isFinalRound", true);
        }
        eventHandler.sendAllEvents();
        onNewRoundReady.run();
    }
}