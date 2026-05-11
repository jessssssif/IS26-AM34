package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;

import java.util.List;

/**
 * Handles event resolution at the end of each round.
 * <p>Events in the lower row are resolved in the order defined by
 * {@link it.polimi.ingsw.game.model.cards.EventCard#getPriority()}:
 * <ul>
 *   <li>Hunt, Ritual, Paintings → priority 0 (natural left-to-right order)</li>
 *   <li>Sustentance → priority 1 (always last)</li>
 * </ul>
 * After resolving events, triggers {@link ChangeDashboardController}.
 */
public class EventStartController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private final ChangeDashboardController dashboardRefresh;
    private final EventHandler eventHandler;

    private RoundController roundController;

    // ── Constructors ──────────────────────────────────────────────────────

    /** Convenience constructor that wires a default {@link EventHandlerImpl}. */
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
     * Wires the {@link RoundController} after both controllers have been
     * constructed; called by {@link it.polimi.ingsw.game.controller.GameStateController}
     * during setup.
     */
    public void setRoundController(RoundController roundController) {
        this.roundController = roundController;
    }

    // ── Main action ───────────────────────────────────────────────────────

    /**
     * Resolves all events in the lower row, resets the action-phase turn counter,
     * then hands off to {@link ChangeDashboardController}.
     *
     * <p><b>Final round special case</b>: when the tribal deck is already empty
     * (we're at the end of round 10 — see
     * {@link ChangeDashboardController#handle()} and the rulebook excerpt
     * quoted there), the lower-row event resolution is skipped. The era X
     * events that just appeared on the upper row during the last refill
     * have not been resolved either, and the rulebook says <em>all visible
     * events</em> must be resolved at the end of round 10 — Sustentance
     * still last. This is done by
     * {@link it.polimi.ingsw.game.model.dashboard.Dashboard#resolveFinalRoundEvents(List)}
     * in {@link EndGameController#handle()}, which iterates over upper +
     * lower together (using {@link it.polimi.ingsw.game.model.cards.EventCard#getPriority()}
     * for ordering).
     * Skipping {@code resolveEvents} here avoids resolving the lower-row
     * events twice.
     */
    public void handle() {
        eventHandler.addEvent("event", "ROUND_EVENTS_RESOLVING");
        eventHandler.sendAllEvents();

        if (!dashboard.isDeckEmpty()) {
            dashboard.resolveEvents(players);
        }

        if (roundController != null) {
            roundController.resetForNewRound();
        }

        dashboardRefresh.handle();
    }
}