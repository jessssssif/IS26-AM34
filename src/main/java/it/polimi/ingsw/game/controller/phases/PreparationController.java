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
import java.util.logging.Logger;

/**
 * Handles the game preparation phase, executed once before the game starts.
 * <p>
 * Responsibilities:
 * <ul>
 *   <li>Filter offer tiles and build the offer track based on player count</li>
 *   <li>Build the tribal deck: Era I on top, then II, then III,
 *       with the 2 Final Event cards at the bottom</li>
 *   <li>Draw the initial lower row (players + 1 cards, events go to upper)</li>
 *   <li>Draw the initial upper row (players + 4 cards)</li>
 *   <li>Setup building card decks by era (Era I placed in upper row immediately)</li>
 *   <li>Distribute starting food: 1st player → 2, 2nd &amp; 3rd → 3, 4th &amp; 5th → 4
 *       (actual food distribution happens in
 *       {@link GameStartController#handleColorChoice}, after colours are chosen
 *       and turn order is fixed).</li>
 * </ul>
 */
public class PreparationController {

    private static final Logger LOGGER = Logger.getLogger(PreparationController.class.getName());

    private final int playerCount;
    private final CardFactory cardFactory;
    private final EventHandler eventHandler;
    private final List<String> playerNicknames;

    /**
     * @param playerCount number of connected players (2–5)
     */
    public PreparationController(int playerCount) {
        this(playerCount, null, new EventHandlerImpl());
    }

    /**
     * @param playerCount  number of connected players (2–5)
     * @param eventHandler handler used to broadcast the preparation result
     */
    public PreparationController(int playerCount, EventHandler eventHandler) {
        this(playerCount, null, eventHandler);
    }

    /**
     * @param playerCount      number of connected players (2–5)
     * @param playerNicknames  optional ordered nicknames to assign before broadcasting setup
     * @param eventHandler     handler used to broadcast the preparation result
     */
    public PreparationController(int playerCount, List<String> playerNicknames, EventHandler eventHandler) {
        this.playerCount  = playerCount;
        this.cardFactory  = new CardFactory();
        this.eventHandler = eventHandler;
        this.playerNicknames = playerNicknames == null ? List.of() : List.copyOf(playerNicknames);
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
        assignNicknames(players);

        // Broadcast preparation result to all connecting clients.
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
        eventHandler.AddEvent("upperRow",    dashboard.getUpperRowTotal().size());
        eventHandler.AddEvent("lowerRow",    dashboard.getLowerRowTotal().size());
        eventHandler.SendAllEvents();

        // Push the full row snapshot so every client can render the
        // physical board (events, buildings, characters) right away,
        // without having to wait for a turn-related refresh.
        List<it.polimi.ingsw.shared.match.view.CardView> upper = new ArrayList<>();
        List<it.polimi.ingsw.shared.match.view.CardView> lower = new ArrayList<>();
        for (it.polimi.ingsw.game.model.cards.Card c : dashboard.getUpperRowTotal()) {
            upper.add(it.polimi.ingsw.shared.match.view.CardViewBuilder.fromCard(c));
        }
        for (it.polimi.ingsw.game.model.cards.Card c : dashboard.getLowerRowTotal()) {
            lower.add(it.polimi.ingsw.shared.match.view.CardViewBuilder.fromCard(c));
        }
        eventHandler.AddEvent("event", "BOARD_ROWS_UPDATED");
        eventHandler.AddEvent("upper", upper);
        eventHandler.AddEvent("lower", lower);
        eventHandler.SendAllEvents();
        LOGGER.info(() -> "[Preparation] BOARD_ROWS_UPDATED emitted: upper="
                + upper.size() + " lower=" + lower.size());
    }

    private void assignNicknames(List<Player> players) {
        if (playerNicknames.isEmpty()) {
            return;
        }
        if (playerNicknames.size() != players.size()) {
            throw new IllegalArgumentException("playerNicknames size must match playerCount");
        }
        for (int i = 0; i < players.size(); i++) {
            players.get(i).setNickname(playerNicknames.get(i));
        }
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
