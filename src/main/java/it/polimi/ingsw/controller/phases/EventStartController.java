package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.dashboard.Dashboard;

import java.util.List;

/**
 * Handles event resolution at the end of each round.
 *
 * Events in the lower row are resolved in this order:
 * <ul>
 *   <li>If two events of the same type exist in different eras,
 *       Era I is resolved before Era II</li>
 *   <li>{@link it.polimi.ingsw.model.cards.events.Sustentance} is always resolved last</li>
 *   <li>All other events maintain their natural left-to-right order in the lower row</li>
 * </ul>
 *
 * After resolving events, triggers {@link ChangeDashboardController}.
 *
 * Note: this class has a circular dependency with {@link ActionController}.
 * Construct with {@code actionPhase = null} and call {@link #setActionPhase} immediately
 * after ActionController is built (see {@link it.polimi.ingsw.controller.GameStateController}).
 */
public class EventStartController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private ActionController actionPhase;   // set post-construction to break circular dep
    private final ChangeDashboardController dashboardRefresh;

    public EventStartController(List<Player> players, Dashboard dashboard,
                                ActionController actionPhase,
                                ChangeDashboardController dashboardRefresh) {
        this.players = players;
        this.dashboard = dashboard;
        this.actionPhase = actionPhase;
        this.dashboardRefresh = dashboardRefresh;
    }

    /** Called by GameStateController to break the circular dependency. */
//    public void setActionPhase(ActionController actionPhase) {
//        this.actionPhase = actionPhase;
//    }

    /**
     * Resolves all events in the lower row, resets the action phase counter,
     * then hands off to {@link ChangeDashboardController}.
     */
    public void handle() {
        dashboard.resolveEvents(players);
        //reset player rounds counter for the new round
        if (actionPhase != null) {
            actionPhase.resetForNewRound();
        }
        // triggers the dashboard changes for the new round
        dashboardRefresh.handle();
    }
}
