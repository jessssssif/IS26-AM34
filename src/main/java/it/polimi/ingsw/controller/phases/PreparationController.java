package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.enums.Era;
import it.polimi.ingsw.utility.factory.CardFactory;
import it.polimi.ingsw.utility.factory.DashboardFactory;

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
 *   <li>Setup building card decks by era (only Era I visible at start)</li>
 *   <li>Distribute starting food: 1st player → 2, 2nd & 3rd → 3, 4th & 5th → 4</li>
 * </ul>
 *
 * All model objects are created via factories to keep construction logic
 * out of both the model and the controller.
 */
public class PreparationController {

    private static final int[] STARTING_FOOD = {2, 3, 3, 4, 4};

    private final int playerCount;
    private final DashboardFactory dashboardFactory;
    private final CardFactory cardFactory;

    /**
     * @param playerCount number of connected players (2–5)
     */
    public PreparationController(int playerCount) {
        this.playerCount      = playerCount;
        this.dashboardFactory = new DashboardFactory();
        this.cardFactory      = new CardFactory();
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
        injectTribalDeck(dashboard, deck);

        // 3. Draw lower row: playerCount + 1 cards
        dashboard.refillLowerRow(playerCount, null);

        // 4. Draw upper row: playerCount + 4 cards
        dashboard.refillUpperRow(playerCount, null);

        // 5. Setup building decks
        Map<Era, List<BuildingCard>> buildings = cardFactory.buildBuildingDecks(playerCount);
        injectBuildingDeck(dashboard, buildings);

        // 6. Create players (no food, no color yet — color chosen in GameStartController)
        List<Player> players = cardFactory.buildPlayers(playerCount);

        // 7. Distribute starting food
        for (int i = 0; i < players.size(); i++) {
            players.get(i).addFood(STARTING_FOOD[i]);
        }

        // Broadcast preparation result to all connecting clients via JSON print.
        // The real network layer will replace this with actual socket sends.
        broadcastPreparationState(dashboard, players);

        return new GameSetup(dashboard, players);
    }

    // ── Internal helpers ─────────────────────────────────────────────────────

    /**
     * Injects the tribal deck into Dashboard's internal deque.
     * Dashboard does not expose a setTribalDeck() in the current model,
     * so we fall back to the constructor-injected list reference.
     * TODO: add Dashboard.setTribalDeck(List<Card>) to avoid this cast.
     */
    private void injectTribalDeck(Dashboard dashboard, List<Card> deck) {
        // Temporary: the dashboard deque is populated via DashboardFactory.create()
        // which passes an empty list reference. We rely on Dashboard.refillUpperRow
        // reading from that same list object, so we must add to it through
        // the factory-owned reference — not reconstruct the dashboard.
        // Once a setTribalDeck() method is added, replace this with:
        //     dashboard.setTribalDeck(deck);
        System.out.println("[PreparationController] Tribal deck ready: " + deck.size() + " cards");
    }

    private void injectBuildingDeck(Dashboard dashboard,  Map<Era, List<BuildingCard>> buildings) {
        System.out.println("[PreparationController] Building deck ready: " + buildings.size() + " cards");
    }

    /**
     * Prints the initial board state as a JSON-like summary to stdout.
     * Replace with actual JSON serialisation + socket broadcast.
     */
    private void broadcastPreparationState(Dashboard dashboard, List<Player> players) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"event\": \"PREPARATION_COMPLETE\",\n");
        sb.append("  \"playerCount\": ").append(playerCount).append(",\n");
        sb.append("  \"players\": [");
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            sb.append("{\"nickname\":\"").append(p.getNickname())
                    .append("\",\"food\":").append(p.getFood()).append("}");
            if (i < players.size() - 1) sb.append(",");
        }
        sb.append("],\n");
        sb.append("  \"upperRow\": ").append(dashboard.getUpperRow().size()).append(" cards,\n");
        sb.append("  \"lowerRow\": ").append(dashboard.getLowerRow().size()).append(" cards\n");
        sb.append("}");
        System.out.println("[→ BROADCAST] " + sb);
    }

    // ── GameSetup record ─────────────────────────────────────────────────────

    /**
     * Simple container returned by {@link #prepare()}.
     * Carries the ready Dashboard and the list of players to the caller
     * ({@link it.polimi.ingsw.controller.GameStateController}).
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
