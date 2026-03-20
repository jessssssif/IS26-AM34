package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.dashboard.Dashboard;

import java.util.List;

/**
 * Handles event resolution at the end of each round.
 *
 * Events in the lower row are resolved in the order defined by
 * {@link it.polimi.ingsw.model.cards.EventCard#getPriority()}:
 * <ul>
 *   <li>Hunt, Ritual, Paintings → priority 0 (natural left-to-right order)</li>
 *   <li>Sustentance → priority 1 (always last)</li>
 * </ul>
 *
 * After resolving events, triggers {@link ChangeDashboardController}.
 *
 */
public class EventStartController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private RoundController roundController;   // set post-construction to break circular dep
    private final ChangeDashboardController dashboardRefresh;

    public EventStartController(List<Player> players,
                                Dashboard dashboard,
                                RoundController roundController,
                                ChangeDashboardController dashboardRefresh) {
        this.players = players;
        this.dashboard = dashboard;
        this.roundController = roundController;
        this.dashboardRefresh = dashboardRefresh;
    }

    /**
     * Breaks the circular dependency: called by GameStateController immediately
     * after RoundController is constructed.
     *
     * BUG FIX: this method was commented out, leaving roundController always null.
     */
    public void setRoundController(RoundController roundController) {
        this.roundController = roundController;
    }

    /**
     * Resolves all events in the lower row, resets the action-phase turn counter,
     * then hands off to {@link ChangeDashboardController}.
     */
    public void handle() {
        System.out.println("[→ BROADCAST] {\"event\":\"ROUND_EVENTS_RESOLVING\"}");

        dashboard.resolveEvents(players);

        if (roundController != null) {
            roundController.resetForNewRound();
        }

        dashboardRefresh.handle();
    }
}