package it.polimi.ingsw.controller;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.controller.listener.PlayerListener;
import it.polimi.ingsw.controller.phases.*;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Central coordinator for the MESOS game.
 *
 * <h3>Full game flow</h3>
 * <pre>
 * PreparationController  (build dashboard, deal rows, create players)
 *      ↓
 * GameStartController    (all clients choose color concurrently)
 *      ↓ (all colors chosen, random turn order set,
 *         first player notified to place totem)
 *
 * ──── ROUND LOOP ────────────────────────────────────────────────────────────
 * Phase 1 – Placement (ActionController, turn-tile order)
 *   Each player in leaderboard order places their totem on a free offer tile.
 *   ActionController sends PLACE_YOUR_TOTEM after each placement.
 *
 * Phase 2 – Actions (ActionController, offer-track order, left→right)
 *   Each player resolves their tile:
 *     - Tile A (5p): receive 3 food
 *     - Other tiles: pick N cards from upper/lower row per tile definition
 *   After all picks: player sends END_TURN → totem returned to leaderboard.
 *      ↓ (all players done)
 *
 * EventStartController   (resolve events in lower row; Sustentance last)
 *      ↓
 * ChangeDashboardController
 *   discard lower → move upper to lower → refill upper → era check
 *   → broadcast PICKABLE_STATE to all players for new round
 *      ↓ (deck empty → end game)
 * EndGameController      (final events + scoring + winner)
 * 
 */
public class GameStateController implements DashBoardListener, PlayerListener {
    private final List<Player> players;
    private final Dashboard dashboard;

    private final GameStartController gameStartController;
    private final RoundController roundController;
    private final EventStartController eventStartController;
    private final ChangeDashboardController dashboardRefresh;
    private final EndGameController endGameController;
    private final PreparationController preparationController;

    // ── Static factory ────────────────────────────────────────────────────

    /**
     * Runs preparation controller ready to accept
     * COLOR_CHOICE messages from connecting clients.
     */
    public static GameStateController prepare(int playerCount) {
        PreparationController prep  = new PreparationController(playerCount);
        PreparationController.GameSetup setup = prep.prepare();
        return new GameStateController(setup.players, setup.dashboard);
    }
    public GameStateController(List<Player> players, Dashboard dashboard) {
        this.players = players;
        this.dashboard = dashboard;

        // Wire listener before constructing so any model mutation during setup is correctly observed.
        dashboard.setListener(this);
        for (Player p : players) {
            p.setListener(this);
        }
        this.preparationController = new PreparationController(players.size());
        this.endGameController = new EndGameController(players, dashboard, this);

        this.dashboardRefresh = new ChangeDashboardController(
                players, dashboard, this,
                this::onNewRoundReady,
                endGameController::handle
        );
        this.eventStartController = new EventStartController(
                players, dashboard, null, dashboardRefresh
        );

        this.roundController = new RoundController(
                players, dashboard, this, eventStartController::handle, this
        );

        // Wire circular dep
        eventStartController.setRoundController(roundController);

        // Wire actionController into dashboardRefresh for post-refresh pickable broadcast
        dashboardRefresh.setRoundController(roundController);

        this.gameStartController = new GameStartController(
                players, dashboard, this::onGameStarted
        );
    }

    // ═══════════════════════════════════════════════════════════════════════
    // ENTRY POINTS — called by the network / JSON layer
    // ═══════════════════════════════════════════════════════════════════════

    /** Called when a player chooses their totem color. */
    public void handleColorChoice(String nickname, Color color) {
        gameStartController.handleColorChoice(nickname, color);
    }

    /** Called when a player places their totem on an offer tile (step 1). */
    public void handleTotemPlacement(String nickname, OfferCard chosenOffer) {
        roundController.handleTotemPlacement(nickname, chosenOffer);
    }
    public void handleExtraCardPick(String nickname, Card card) {
        roundController.handleExtraCardPick(nickname, card);
    }

    /** Called when a player picks a card (step 2, possibly multiple times). */
    public void handleCardPick(String nickname, Card card, boolean fromUpperRow){
        roundController.handleCardPick(nickname, card, fromUpperRow);
    }

    /** Called when a player signals they are done picking cards (step 3). */
    public void handleTurnEnd(String nickname) {
        roundController.handleTurnEnd(nickname);
    }

    // ── Internal callbacks ────────────────────────────────────────────────
    
    private void onGameStarted() {
        // Phase 1 already kicked off by GameStartController — no extra broadcast needed.
    }

    private void onNewRoundReady() {
        System.out.println("{\"event\":\"NEW_ROUND_READY\"}");

        List<Player> order = dashboard.getPlayersInTurnOrder(players);
        if (!order.isEmpty()) {
            Player first = order.get(0);
            System.out.println("[→ " + first.getNickname() + "] "
                    + "{\"event\":\"PLACE_YOUR_TOTEM\","
                    + "\"food\":" + first.getFood()
                    + ",\"prestige\":" + first.getPrestige() + "}");
        }
    }

    // ── PlayerListener ────────────────────────────────────────────────────

    @Override
    public void onCharacterCardAdded(Player player, CharacterCard card) {
        System.out.println("[→ " + player.getNickname() + "] "
                + "{\"event\":\"CHARACTER_ADDED\",\"card\":\"" + card.getCharacterType()
                + "\",\"food\":" + player.getFood() + "}");
    }

    @Override
    public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) {
        System.out.println("[→ " + player.getNickname() + "] "
                + "{\"event\":\"BUILDING_ADDED\",\"card\":\"" + card.getCardType()
                + "\",\"costPaid\":" + actualCost
                + ",\"food\":" + player.getFood() + "}");
    }

    @Override
    public void onFoodChanged(Player player, int newFood) {
        System.out.println("[→ " + player.getNickname() + "] "
                + "{\"event\":\"FOOD_CHANGED\",\"food\":" + newFood + "}");
    }

    @Override
    public void onPrestigeChanged(Player player, int newPrestige) {
        System.out.println("[→ " + player.getNickname() + "] "
                + "{\"event\":\"PRESTIGE_CHANGED\",\"prestige\":" + newPrestige + "}");
    }

    @Override
    public void onEndGameBuildingEffectComputed(Player player, BuildingCard building, int computedPrestige) {
        System.out.println("[→ " + player.getNickname() + "] "
                + "{\"event\":\"ENDGAME_BUILDING_EFFECT\","
                + "\"building\":\"" + building.getName() + "\","
                + "\"computedPrestige\":" + computedPrestige + "}");
    }

    // ── DashBoardListener — totem ─────────────────────────────────────────

    @Override
    public void onTotemPlaced(Player player, OfferCard offerCard) {
        System.out.println(""
                + "{\"event\":\"TOTEM_PLACED\","
                + "\"nickname\":\"" + player.getNickname()
                + "\",\"tileIndex\":" + offerCard.getLetterOrder() + "}");
    }

    @Override
    public void onTotemReturned(Player player, int positionInOrderTile, int foodBonus) {
        System.out.println(""
                + "{\"event\":\"TOTEM_RETURNED\","
                + "\"nickname\":\"" + player.getNickname()
                + "\",\"position\":" + positionInOrderTile
                + ",\"foodBonus\":" + foodBonus + "}");
    }

    @Override
    public void onLastPositionPenalty(Player player) {
        System.out.println(""
                + "{\"event\":\"LAST_POSITION_PENALTY\","
                + "\"nickname\":\"" + player.getNickname()
                + "\",\"prestige\":" + player.getPrestige() + "}");
    }
    
    // ── DashBoardListener — rows ──────────────────────────────────────────

    @Override
    public void onCardRemovedFromUpper(Card card) {
        System.out.println(""
                + "{\"event\":\"CARD_REMOVED_UPPER\",\"card\":\"" + card.getCardType() + "\"}");
    }

    @Override
    public void onCardRemovedFromLower(Card card) {
        System.out.println(""
                + "{\"event\":\"CARD_REMOVED_LOWER\",\"card\":\"" + card.getCardType() + "\"}");
    }

    @Override
    public void onUpperRowMovedToLower(List<Card> movedCards) {
        System.out.println(""
                + "{\"event\":\"UPPER_MOVED_TO_LOWER\",\"count\":" + movedCards.size() + "}");
    }

    @Override
    public void onLowerRowDiscarded(List<Card> discardedCards) {
        System.out.println(""
                + "{\"event\":\"LOWER_DISCARDED\",\"count\":" + discardedCards.size() + "}");
    }

    @Override
    public void onUpperRowRefilled(List<Card> newCards) {
        System.out.println(""
                + "{\"event\":\"UPPER_REFILLED\",\"count\":" + newCards.size() + "}");
    }

    @Override
    public void onLowerRowRefilled(List<Card> newCards) {
        System.out.println(""
                + "{\"event\":\"UPPER_REFILLED\",\"count\":" + newCards.size() + "}");
    }

    @Override
    public void onRefreshPickableCard(List<Card> upperPickable, List<Card> lowerPickable) {
        System.out.println("{\"event\":\"PICKABLE_UPDATED\","
                + "\"upperCount\":" + upperPickable.size()
                + ",\"lowerCount\":" + lowerPickable.size() + "}");
    }
    
    // ── DashBoardListener — events ────────────────────────────────────────

    @Override
    public void onHuntResolved(Map<Player, Integer> foodGained,
                               Map<Player, Integer> prestigeGained) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"event\":\"HUNT_RESOLVED\",\"results\":[");
        boolean first = true;
        for (Player p : foodGained.keySet()) {
            if (!first) sb.append(",");
            sb.append("{\"nickname\":\"").append(p.getNickname())
                    .append("\",\"food\":").append(foodGained.getOrDefault(p, 0))
                    .append(",\"prestige\":").append(prestigeGained.getOrDefault(p, 0))
                    .append("}");
            first = false;
        }
        sb.append("]}");
        System.out.println(sb);
    }

    @Override
    public void onRitualResolved(List<Player> winners, List<Player> losers,
                                 int gainPrestige, int losePrestige) {
        System.out.println("{\"event\":\"RITUAL_RESOLVED\","
                + "\"gainPrestige\":" + gainPrestige
                + ",\"losePrestige\":" + losePrestige + "}");
    }

    @Override
    public void onPaintingsResolved(Map<Player, Integer> prestigeChanged) {
        System.out.println("{\"event\":\"PAINTINGS_RESOLVED\","
                + "\"changes\":" + prestigeChanged.size() + "}");
    }

    @Override
    public void onSustentanceResolved(HashMap<Player, Integer> foodPaid,
                                      HashMap<Player, Integer> prestigeLost) {
        System.out.println("{\"event\":\"SUSTENTANCE_RESOLVED\"}");
    }

    @Override
    public void onNewEraStarted(Era newEra, List<BuildingCard> newEraBuildings) {
        System.out.println("{\"event\":\"NEW_ERA\","
                + "\"era\":\"" + newEra.name()
                + "\",\"newBuildings\":" + newEraBuildings.size() + "}");
    }

    @Override
    public void onGameEnded(Map<Player, Integer> finalScores) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"event\":\"GAME_ENDED\",\"scores\":[");
        boolean first = true;
        for (Map.Entry<Player, Integer> e : finalScores.entrySet()) {
            if (!first) sb.append(",");
            sb.append("{\"nickname\":\"").append(e.getKey().getNickname())
                    .append("\",\"prestige\":").append(e.getValue()).append("}");
            first = false;
        }
        sb.append("]}");
        System.out.println(sb);
    }
}
