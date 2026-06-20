package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.controller.listener.EventSender;
import it.polimi.ingsw.game.controller.listener.EventSenderImpl;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;

import java.util.List;

/**
 * Dashboard refresh after end-of-round events: discard lower
 * (characters+events), move upper to lower, refill upper, check era
 * transition + deck-empty (latches the final-round flag). End-game
 * flow is owned by {@link it.polimi.ingsw.game.controller.GameStateController}.
 */
public class ChangeDashboardController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private final Runnable onNewRoundReady;
    private final EventSender eventSender;

    private int currentRound = 0;
    /** Latched when the refill empties the deck; next handle() is a no-op. */
    private boolean lastRefillDone = false;

    // ── Constructors ──────────────────────────────────────────────────────

    /** Convenience constructor that wires a default {@link EventSenderImpl}. */
    public ChangeDashboardController(List<Player> players,
                                     Dashboard dashboard,
                                     Runnable onNewRoundReady) {
        this(players, dashboard, onNewRoundReady, new EventSenderImpl());
    }

    public ChangeDashboardController(List<Player> players,
                                     Dashboard dashboard,
                                     Runnable onNewRoundReady,
                                     EventSender eventSender) {
        this.players = players;
        this.dashboard = dashboard;
        this.onNewRoundReady = onNewRoundReady;
        this.eventSender = eventSender;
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
        // End-game flow runs from GameStateController; here we just stop.
        if (lastRefillDone) return;

        currentRound++;

        eventSender.addEvent("event", "DASHBOARD_REFRESH");
        eventSender.addEvent("round", currentRound);
        eventSender.sendAllEvents();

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
        eventSender.addEvent("event", "ROUND_STARTED");
        eventSender.addEvent("round", currentRound);
        if (dashboard.isDeckEmpty()) {
            lastRefillDone = true;
            eventSender.addEvent("isFinalRound", true);
        }
        eventSender.sendAllEvents();
        onNewRoundReady.run();
    }
}