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
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.CardViewBuilder;

/**
 * Pre-game setup: builds offer track, tribal deck (Era I→II→III + 2
 * Final Events at the bottom), initial rows, building decks, and starting
 * food assignments. Food is actually distributed in
 * {@link GameStartController#handleColorChoice} after turn order is set.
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
    /**
     * Builds all game state without sending any network events.
     * Call {@link #broadcastSetup(GameSetup)} separately after the
     * {@link it.polimi.ingsw.game.controller.GameStateController} has been
     * registered in the room directory, so the controller is ready to handle
     * the first player request (e.g. COLOR_CHOICE) the instant clients
     * receive PREPARATION_COMPLETE.
     */
    public GameSetup prepareState() {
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

        return new GameSetup(dashboard, players);
    }

    /** Broadcasts PREPARATION_COMPLETE + BOARD_ROWS_UPDATED to all clients. */
    public void broadcastSetup(GameSetup setup) {
        broadcastPreparationState(setup.dashboard, setup.players);
    }

    /**
     * <strong>Test-only.</strong> Builds state and broadcasts in one call.
     *
     * <p>Do <em>not</em> use in production: {@code PREPARATION_COMPLETE}
     * reaches clients before the caller can call
     * {@link it.polimi.ingsw.server.network.ServerRoomDirectory#storeController},
     * so any immediate client response (e.g. {@code COLOR_CHOICE}) would be
     * routed before the controller is registered. Production code must call
     * {@link #prepareState()}, register the controller, then
     * {@link #broadcastSetup(GameSetup)}.
     */
    public GameSetup prepare() {
        GameSetup setup = prepareState();
        broadcastPreparationState(setup.dashboard, setup.players);
        return setup;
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

        eventHandler.addEvent("event",       "PREPARATION_COMPLETE");
        eventHandler.addEvent("playerCount", playerCount);
        eventHandler.addEvent("players",     playerList);
        eventHandler.addEvent("upperRow",    dashboard.getUpperRowTotal().size());
        eventHandler.addEvent("lowerRow",    dashboard.getLowerRowTotal().size());
        eventHandler.sendAllEvents();

        // Push the full row snapshot so every client can render the
        // physical board (events, buildings, characters) right away,
        // without having to wait for a turn-related refresh.
        List<CardView> upper = new ArrayList<>();
        List<CardView> lower = new ArrayList<>();
        for (Card c : dashboard.getUpperRowTotal()) {
            upper.add(CardViewBuilder.fromCard(c));
        }
        for (Card c : dashboard.getLowerRowTotal()) {
            lower.add(CardViewBuilder.fromCard(c));
        }
        eventHandler.addEvent("event", "BOARD_ROWS_UPDATED");
        eventHandler.addEvent("upper", upper);
        eventHandler.addEvent("lower", lower);
        eventHandler.sendAllEvents();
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
