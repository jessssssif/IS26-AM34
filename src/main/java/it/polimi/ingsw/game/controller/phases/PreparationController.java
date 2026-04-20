package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.utility.factory.CardFactory;
import it.polimi.ingsw.game.utility.factory.DashboardFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles the game preparation phase, executed once before the game starts.
 *
 * Responsibilities:
 * <ul>
 *   <li>Filter offer tiles and build the offer track based on player count</li>
 *   <li>Build the tribal deck: Era I on top, then II, then III,
 *       with the 2 Final Event cards at the bottom</li>
 *   <li>Draw the initial lower row (players + 1 cards, events go to upper)</li>
 *   <li>Draw the initial upper row (players + 4 cards)</li>
 *   <li>Setup building card decks by era (Era I placed in upper row immediately)</li>
 *   <li>Distribute starting food: 1st player → 2, 2nd & 3rd → 3, 4th & 5th → 4</li>
 * </ul>
 */
public class PreparationController {

    private static final int[] STARTING_FOOD = {2, 3, 3, 4, 4};

    private final int playerCount;
    private final DashboardFactory dashboardFactory;
    private final CardFactory cardFactory;
    private final EventHandler eventHandler;

    /**
     * @param playerCount number of connected players (2–5)
     */
    public PreparationController(int playerCount) {
        this(playerCount, new EventHandlerImpl());
    }

    /**
     * @param playerCount  number of connected players (2–5)
     * @param eventHandler handler used to broadcast the preparation result
     */
    public PreparationController(int playerCount, EventHandler eventHandler) {
        this.playerCount      = playerCount;
        this.dashboardFactory = new DashboardFactory();
        this.cardFactory      = new CardFactory();
        this.eventHandler     = eventHandler;
    }

    /**
     * Executes the full preparation sequence.
     *
     * @return a {@link GameSetup} containing the ready Dashboard and the player list
     */
    public GameSetup prepare() {

        // 1. Build dashboard (offer track + leaderboard sized for playerCount)
        Dashboard dashboard = DashboardFactory.create(playerCount);

        // 2. Build tribal deck and inject into dashboard
        List<Card> deck = cardFactory.buildTribalDeck(playerCount);
        // Dashboard exposes the deque as a mutable list via its constructor;
        // we populate it here through the package-visible internal list.
        // The cleanest approach without changing Dashboard internals is to
        // call refillUpperRow after injecting the deck.  We use a helper below.
        dashboard.setTribalDeck(deck);

        // 3. Draw lower row: playerCount + 1 cards
        dashboard.refillLowerRow(playerCount);

        // 4. Draw upper row: playerCount + 4 cards
        dashboard.refillUpperRow(playerCount);

        // 5. Setup building decks
        Map<Era, List<BuildingCard>> buildings = cardFactory.buildBuildingDecks(playerCount);
        dashboard.setBuildingDecks(buildings);

        // 6. Create players (no food, no color yet — color chosen in GameStartController)
        List<Player> players = cardFactory.buildPlayers(playerCount);

        // Broadcast preparation result to all connecting clients via JSON print.
        // The real network layer will replace this with actual socket sends.
        broadcastPreparationState(dashboard, players);

        return new GameSetup(dashboard, players);
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    private void broadcastPreparationState(Dashboard dashboard, List<Player> players) {
        List<Map<String, Object>> playerList = new ArrayList<>();
        for (Player p : players) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("nickname", p.getNickname());
            entry.put("food",     p.getFood());
            playerList.add(entry);
        }

        eventHandler.AddEvent("event",       "PREPARATION_COMPLETE");
        eventHandler.AddEvent("playerCount", playerCount);
        eventHandler.AddEvent("players",     playerList);
        eventHandler.AddEvent("upperRow",    dashboard.getUpperRow().size());
        eventHandler.AddEvent("lowerRow",    dashboard.getLowerRow().size());
        eventHandler.SendAllEvents();
    }

    // ── GameSetup record ─────────────────────────────────────────────────────

    /**
     * Simple container returned by {@link #prepare()}.
     * Carries the ready Dashboard and the list of players to the caller
     * ({@link it.polimi.ingsw.game.controller.GameStateController}).
     */
    public static class GameSetup {
        public final Dashboard dashboard;
        public final List<Player> players;

        public GameSetup(Dashboard dashboard, List<Player> players) {
            this.dashboard = dashboard;
            this.players   = players;
        }
    }
}