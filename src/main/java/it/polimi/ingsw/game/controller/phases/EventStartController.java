package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.controller.listener.EventSender;
import it.polimi.ingsw.game.controller.listener.EventSenderImpl;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import java.util.List;

/**
 * Resolves end-of-round events in lower row, ordered by
 * {@link it.polimi.ingsw.game.model.cards.EventCard#getPriority()}
 * (Sustentance always last). Then triggers
 * {@link ChangeDashboardController}.
 */
public class EventStartController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private final ChangeDashboardController dashboardRefresh;
    private final EventSender eventSender;

    private RoundController roundController;

    // ── Constructors ──────────────────────────────────────────────────────

    /** Convenience constructor that wires a default {@link EventSenderImpl}. */
    public EventStartController(List<Player> players,
                                Dashboard dashboard,
                                RoundController roundController,
                                ChangeDashboardController dashboardRefresh) {
        this(players, dashboard, roundController, dashboardRefresh, new EventSenderImpl());
    }

    public EventStartController(List<Player> players,
                                Dashboard dashboard,
                                RoundController roundController,
                                ChangeDashboardController dashboardRefresh,
                                EventSender eventSender) {
        this.players = players;
        this.dashboard = dashboard;
        this.roundController = roundController;
        this.dashboardRefresh = dashboardRefresh;
        this.eventSender = eventSender;
    }

    /**
     * Wires the {@link RoundController} after both controllers have been
     * constructed; called by {@link it.polimi.ingsw.game.controller.GameStateController}
     * during setup.
     */
    public void setRoundController(RoundController roundController) {
        this.roundController = roundController;
    }

    // ── Main action ───────────────────────────────────────────────────────

    /** Emits {@code RESOLVING_ROUND_EVENTS} and the per-event
     *  {@code *_RESOLVED} broadcasts, then returns without advancing
     *  the round. The caller waits for client acks before invoking
     *  {@link #proceedToNextRound()}. */
    public void resolveAndPause() {
        eventSender.addEvent("event", "RESOLVING_ROUND_EVENTS");
        eventSender.sendAllEvents();

        if (!dashboard.isDeckEmpty()) {
            dashboard.resolveEvents(players);
        }
    }

    /** Advances to the next round: resets the round counter, refills
     *  the board and emits {@code NEW_ROUND_READY}. */
    public void proceedToNextRound() {
        if (roundController != null) {
            roundController.resetForNewRound();
        }
        dashboardRefresh.handle();
    }

    /** Back-compat shim: resolves and advances in one step, without
     *  waiting for client acks. */
    public void handle() {
        resolveAndPause();
        proceedToNextRound();
    }
}
