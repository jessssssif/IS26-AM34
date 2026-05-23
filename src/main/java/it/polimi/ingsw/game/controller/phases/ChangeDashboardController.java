package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;

import java.util.List;

/**
 * Dashboard refresh after end-of-round events: discard lower
 * (characters+events), move upper to lower, refill upper, check era
 * transition + deck-empty (→ game over).
 */
public class ChangeDashboardController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private final Runnable onNewRoundReady;
    private final Runnable onGameOver;
    private final EventHandler eventHandler;

    private int currentRound = 0;
    /** Latched when the refill empties the deck; next handle() fires GAME_OVER. */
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
        this.players = players;
        this.dashboard = dashboard;
        this.onNewRoundReady = onNewRoundReady;
        this.onGameOver = onGameOver;
        this.eventHandler = eventHandler;
    }

    /** Cumulative round count since the start of the match. */
    public int getCurrentRound() { return currentRound; }

    // ── Main action ───────────────────────────────────────────────────────
    /**
     * Executes the full board refresh sequence.
     * Called by {@link EventStartController} after event resolution.
     */
    public void handle() {
        // Final round: don't discard/move or we'd wipe pending era-X events on upper.
        if (lastRefillDone) {
            //eventHandler.addEvent("event", "GAME_ENDED");
            //eventHandler.sendAllEvents();
            //onGameOver.run();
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


        if (dashboard.isDeckEmpty()){
            lastRefillDone = true;
            eventHandler.addEvent("isFinalRound", true);
        }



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