package it.polimi.ingsw.controller.phases;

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
    private final GameView view;

    /**
     * @param playerCount      number of connected players (2–5)
     * @param dashboardFactory factory that builds the dashboard for a given player count
     * @param cardFactory      factory that builds and shuffles all card decks
     * @param view             the view to notify once preparation is complete
     */
    public PreparationPhaseController(int playerCount,
                                      DashboardFactory dashboardFactory,
                                      CardFactory cardFactory,
                                      GameView view) {
        this.playerCount = playerCount;
        this.dashboardFactory = dashboardFactory;
        this.cardFactory = cardFactory;
        this.view = view;
    }

    /**
     * Executes the full preparation sequence and returns the ready-to-use
     * {@link Dashboard} and the list of {@link Player} objects.
     *
     * @return a {@link GameSetup} record containing dashboard and players
     */
    public GameSetup prepare() {
        // 1. build offer track filtered by player count
        Dashboard dashboard = dashboardFactory.buildForPlayerCount(playerCount);

        // 2. build tribal deck: Era I / II / III + Final Events at bottom
        List<Card> tribalDeck = cardFactory.buildTribalDeck(playerCount);
        dashboard.setTribalDeck(tribalDeck);

        // 3. draw lower row: players+1 cards (events go to upper)
        dashboard.drawInitialLowerRow(playerCount);

        // 4. draw upper row: players+4 cards
        dashboard.drawInitialUpperRow(playerCount);

        // 5. setup building decks — only Era I face up
        dashboard.setupBuildingDecks(cardFactory.buildBuildingDecks(playerCount));

        // 6. create players (no food yet, no color — assigned in GameStartPhase)
        List<Player> players = cardFactory.buildPlayers(playerCount);

        // 7. distribute starting food based on turn order position
        for (int i = 0; i < players.size(); i++) {
            players.get(i).addFood(STARTING_FOOD[i]);
        }

        view.notifyPreparationComplete(dashboard, players);
        return new GameSetup(dashboard, players);
}
}
