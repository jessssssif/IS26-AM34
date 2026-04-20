package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;

import java.util.List;

/**
 * Handles event resolution at the end of each round.
 *
 * Events in the lower row are resolved in the order defined by
 * {@link it.polimi.ingsw.game.model.cards.EventCard#getPriority()}:
 * <ul>
 *   <li>Hunt, Ritual, Paintings → priority 0 (natural left-to-right order)</li>
 *   <li>Sustentance → priority 1 (always last)</li>
 * </ul>
 *
 * After resolving events, triggers {@link ChangeDashboardController}.
 */
public class EventStartController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private final ChangeDashboardController dashboardRefresh;
    private final EventHandler eventHandler;

    private RoundController roundController;   // set post-construction to break circular dep

    // ── Constructors ──────────────────────────────────────────────────────

    /** Backward-compatible constructor — creates a default {@link EventHandlerImpl}. */
    public EventStartController(List<Player> players,
                                Dashboard dashboard,
                                RoundController roundController,
                                ChangeDashboardController dashboardRefresh) {
        this(players, dashboard, roundController, dashboardRefresh, new EventHandlerImpl());
    }

    public EventStartController(List<Player> players,
                                Dashboard dashboard,
                                RoundController roundController,
                                ChangeDashboardController dashboardRefresh,
                                EventHandler eventHandler) {
        this.players          = players;
        this.dashboard        = dashboard;
        this.roundController  = roundController;
        this.dashboardRefresh = dashboardRefresh;
        this.eventHandler     = eventHandler;
    }

    /**
     * Breaks the circular dependency: called by GameStateController immediately
     * after RoundController is constructed.
     */
    public void setRoundController(RoundController roundController) {
        this.roundController = roundController;
    }

    // ── Main action ───────────────────────────────────────────────────────

    /**
     * Resolves all events in the lower row, resets the action-phase turn counter,
     * then hands off to {@link ChangeDashboardController}.
     */
    public void handle() {
        eventHandler.AddEvent("event", "ROUND_EVENTS_RESOLVING");
        eventHandler.SendAllEvents();

        dashboard.resolveEvents(players);

        if (roundController != null) {
            roundController.resetForNewRound();
        }

        dashboardRefresh.handle();
    }
}