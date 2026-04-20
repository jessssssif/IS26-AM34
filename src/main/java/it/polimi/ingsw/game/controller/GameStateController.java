package it.polimi.ingsw.game.controller;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.controller.listener.PlayerListener;
import it.polimi.ingsw.game.controller.phases.*;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.shared.match.ServerControllerApi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central coordinator for the MESOS game.
 * <h3>Full game flow</h3>
 * <pre>
 * PreparationController  (build dashboard, deal rows, create players)
 *      ↓
 * GameStartController    (all clients choose color concurrently)
 *      ↓ (all colors chosen, random turn order set)
 *
 * ──── ROUND LOOP ────────────────────────────────────────────────────────────
 * Phase 1 – Placement (turn-tile order, top → bottom)
 * Phase 2 – Actions   (offer-track order, left → right)
 * ExtraTurn check     (after all totems returned, before end-of-round)
 * EventStartController (resolve lower row events; Sustentance last)
 * ChangeDashboardController (refresh rows, era check, deck-empty check)
 *      ↓ (deck empty)
 * EndGameController    (final events + scoring + winner)
 * </pre>
 *
 * <h3>Output strategy</h3>
 * All state changes are funnelled through {@link EventHandler}:
 * each listener callback calls {@code eventHandler.AddEvent(key, value)}
 * for every field of the outgoing message, then calls
 * {@code eventHandler.SendAllEvents()} to flush a single serialised JSON
 * object to the transport layer.
 * Player-directed messages include a {@code "recipient"} field with the
 * target nickname; broadcast messages omit it.
 */
public class GameStateController implements ServerControllerApi, DashBoardListener, PlayerListener {

    private final List<Player> players;
    private final Dashboard dashboard;

    /** Single observer that serialises and dispatches outgoing events. */
    private final EventHandler eventHandler;
    private final GameStartController gameStartController;
    private final RoundController roundController;

    // ── Static factory ────────────────────────────────────────────────────

    /**
     * Constructor that creates a default {@link EventHandlerImpl}.
     * Kept for backward compatibility with existing tests and callers.
     */
    public GameStateController(List<Player> players, Dashboard dashboard) {
        this(players, dashboard, new EventHandlerImpl());
    }

    /**
     * Full constructor.  Pass a custom {@link EventHandler} for testing or to
     * plug in a real network transport.
     */
    public GameStateController(List<Player> players, Dashboard dashboard,
                               EventHandler eventHandler) {
        this.players      = players;
        this.dashboard    = dashboard;
        this.eventHandler = eventHandler;

        // Wire listeners before constructing phase controllers so any mutation
        // during setup is correctly observed.
        dashboard.setListener(this);
        for (Player p : players) {
            p.setListener(this);
        }

        EndGameController endGameController = new EndGameController(
                players, dashboard, this, eventHandler);

        ChangeDashboardController dashboardRefresh = new ChangeDashboardController(
                players, dashboard,
                this::onNewRoundReady,
                endGameController::handle,
                eventHandler
        );

        EventStartController eventStartController = new EventStartController(
                players, dashboard, null, dashboardRefresh, eventHandler
        );

        this.roundController = new RoundController(
                players, dashboard, eventStartController::handle, eventHandler
        );

        // Wire circular dependency
        eventStartController.setRoundController(roundController);

        // Wire roundController into dashboardRefresh for post-refresh pickable broadcast
        dashboardRefresh.setRoundController(roundController);

        this.gameStartController = new GameStartController(
                players, dashboard, this::onGameStarted, eventHandler
        );
    }

    // ═══════════════════════════════════════════════════════════════════════
    // ENTRY POINTS — called by the network / JSON layer
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    public void handleColorChoice(String nickname, Color color) {
        gameStartController.handleColorChoice(nickname, color);
    }

    @Override
    public void handleTotemPlacement(String nickname, OfferCard chosenOffer) {
        roundController.handleTotemPlacement(nickname, chosenOffer);
    }

    @Override
    public void handleExtraCardPick(String nickname, Card card) {
        roundController.handleExtraCardPick(nickname, card);
    }

    @Override
    public void handleExtraTurnSkip(String nickname) {
        roundController.handleExtraTurnSkip(nickname);
    }

    @Override
    public void handleCardPick(String nickname, Card card, boolean fromUpperRow) {
        roundController.handleCardPick(nickname, card, fromUpperRow);
    }

    @Override
    public void handleTurnEnd(String nickname) {
        roundController.handleTurnEnd(nickname);
    }

    // ── Internal callbacks ────────────────────────────────────────────────

    private void onGameStarted() {
        // Turn order already set by GameStartController; first player notified there.
    }

    private void onNewRoundReady() {
        // Broadcast: new round started
        eventHandler.AddEvent("event", "NEW_ROUND_READY");
        eventHandler.SendAllEvents();

        // Directed: prompt the first player to place their totem
        List<Player> order = dashboard.getPlayersInTurnOrder(players);
        if (!order.isEmpty()) {
            Player first = order.get(0);
            eventHandler.AddEvent("event",     "PLACE_YOUR_TOTEM");
            eventHandler.AddEvent("recipient", first.getNickname());
            eventHandler.AddEvent("food",      first.getFood());
            eventHandler.AddEvent("prestige",  first.getPrestige());
            eventHandler.SendAllEvents();
        }
    }

    // ── PlayerListener ────────────────────────────────────────────────────

    @Override
    public void onCharacterCardAdded(Player player, CharacterCard card) {
        eventHandler.AddEvent("event",     "CHARACTER_ADDED");
        eventHandler.AddEvent("recipient", player.getNickname());
        eventHandler.AddEvent("card",      card.getCharacterType().name());
        eventHandler.AddEvent("food",      player.getFood());
        eventHandler.SendAllEvents();
    }

    @Override
    public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) {
        eventHandler.AddEvent("event",     "BUILDING_ADDED");
        eventHandler.AddEvent("recipient", player.getNickname());
        eventHandler.AddEvent("card",      card.getName().name());
        eventHandler.AddEvent("costPaid",  actualCost);
        eventHandler.AddEvent("food",      player.getFood());
        eventHandler.SendAllEvents();
    }

    @Override
    public void onFoodChanged(Player player, int newFood) {
        eventHandler.AddEvent("event",     "FOOD_CHANGED");
        eventHandler.AddEvent("recipient", player.getNickname());
        eventHandler.AddEvent("food",      newFood);
        eventHandler.SendAllEvents();
    }

    @Override
    public void onPrestigeChanged(Player player, int newPrestige) {
        eventHandler.AddEvent("event",     "PRESTIGE_CHANGED");
        eventHandler.AddEvent("recipient", player.getNickname());
        eventHandler.AddEvent("prestige",  newPrestige);
        eventHandler.SendAllEvents();
    }

    @Override
    public void onEndGameBuildingEffectComputed(Player player, BuildingCard building,
                                                int computedPrestige) {
        eventHandler.AddEvent("event",            "ENDGAME_BUILDING_EFFECT");
        eventHandler.AddEvent("recipient",        player.getNickname());
        eventHandler.AddEvent("building",         building.getName().name());
        eventHandler.AddEvent("computedPrestige", computedPrestige);
        eventHandler.SendAllEvents();
    }

    // ── DashBoardListener — totem ─────────────────────────────────────────

    @Override
    public void onTotemPlaced(Player player, OfferCard offerCard) {
        eventHandler.AddEvent("event",     "TOTEM_PLACED");
        eventHandler.AddEvent("nickname",  player.getNickname());
        eventHandler.AddEvent("tileIndex", offerCard.getLetterOrder());
        eventHandler.SendAllEvents();
    }

    @Override
    public void onTotemReturned(Player player, int positionInOrderTile, int foodBonus) {
        eventHandler.AddEvent("event",     "TOTEM_RETURNED");
        eventHandler.AddEvent("nickname",  player.getNickname());
        eventHandler.AddEvent("position",  positionInOrderTile);
        eventHandler.AddEvent("foodBonus", foodBonus);
        eventHandler.SendAllEvents();
    }

    @Override
    public void onLastPositionPenalty(Player player) {
        eventHandler.AddEvent("event",    "LAST_POSITION_PENALTY");
        eventHandler.AddEvent("nickname", player.getNickname());
        eventHandler.AddEvent("prestige", player.getPrestige());
        eventHandler.SendAllEvents();
    }

    // ── DashBoardListener — rows ──────────────────────────────────────────

    @Override
    public void onCardRemovedFromUpper(Card card) {
        eventHandler.AddEvent("event", "CARD_REMOVED_UPPER");
        eventHandler.AddEvent("card",  card.getCardType().name());
        eventHandler.SendAllEvents();
    }

    @Override
    public void onCardRemovedFromLower(Card card) {
        eventHandler.AddEvent("event", "CARD_REMOVED_LOWER");
        eventHandler.AddEvent("card",  card.getCardType().name());
        eventHandler.SendAllEvents();
    }

    @Override
    public void onUpperRowMovedToLower(List<Card> movedCards) {
        eventHandler.AddEvent("event", "UPPER_MOVED_TO_LOWER");
        eventHandler.AddEvent("count", movedCards.size());
        eventHandler.SendAllEvents();
    }

    @Override
    public void onLowerRowDiscarded(List<Card> discardedCards) {
        eventHandler.AddEvent("event", "LOWER_DISCARDED");
        eventHandler.AddEvent("count", discardedCards.size());
        eventHandler.SendAllEvents();
    }

    @Override
    public void onUpperRowRefilled(List<Card> newCards) {
        eventHandler.AddEvent("event", "UPPER_REFILLED");
        eventHandler.AddEvent("count", newCards.size());
        eventHandler.SendAllEvents();
    }

    @Override
    public void onLowerRowRefilled(List<Card> newCards) {
        eventHandler.AddEvent("event", "LOWER_REFILLED");
        eventHandler.AddEvent("count", newCards.size());
        eventHandler.SendAllEvents();
    }

    @Override
    public void onRefreshPickableCard(List<Card> upperPickable, List<Card> lowerPickable) {
        // Collect pickable card names for upper row
        List<String> upperNames = new ArrayList<>();
        for (Card c : upperPickable) upperNames.add(c.toString());

        // Collect pickable card names for lower row
        List<String> lowerNames = new ArrayList<>();
        for (Card c : lowerPickable) lowerNames.add(c.toString());

        eventHandler.AddEvent("event",  "PICKABLE_UPDATED");
        eventHandler.AddEvent("upper",  upperNames);
        eventHandler.AddEvent("lower",  lowerNames);
        eventHandler.SendAllEvents();
    }

    // ── DashBoardListener — game events ───────────────────────────────────

    @Override
    public void onHuntResolved(Map<Player, Integer> foodGained,
                               Map<Player, Integer> prestigeGained) {
        List<Map<String, Object>> results = new ArrayList<>();
        for (Player p : foodGained.keySet()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("nickname", p.getNickname());
            entry.put("food",     foodGained.getOrDefault(p, 0));
            entry.put("prestige", prestigeGained.getOrDefault(p, 0));
            results.add(entry);
        }
        eventHandler.AddEvent("event",   "HUNT_RESOLVED");
        eventHandler.AddEvent("results", results);
        eventHandler.SendAllEvents();
    }

    @Override
    public void onRitualResolved(List<Player> winners, List<Player> losers,
                                 int gainPrestige, int losePrestige) {
        List<String> winnerNames = new ArrayList<>();
        for (Player p : winners) winnerNames.add(p.getNickname());
        List<String> loserNames = new ArrayList<>();
        for (Player p : losers)  loserNames.add(p.getNickname());

        eventHandler.AddEvent("event",        "RITUAL_RESOLVED");
        eventHandler.AddEvent("winners",      winnerNames);
        eventHandler.AddEvent("losers",       loserNames);
        eventHandler.AddEvent("gainPrestige", gainPrestige);
        eventHandler.AddEvent("losePrestige", losePrestige);
        eventHandler.SendAllEvents();
    }

    @Override
    public void onPaintingsResolved(Map<Player, Integer> prestigeChanged) {
        List<Map<String, Object>> changes = new ArrayList<>();
        for (Map.Entry<Player, Integer> e : prestigeChanged.entrySet()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("nickname",      e.getKey().getNickname());
            entry.put("prestigeDelta", e.getValue());
            changes.add(entry);
        }
        eventHandler.AddEvent("event",   "PAINTINGS_RESOLVED");
        eventHandler.AddEvent("changes", changes);
        eventHandler.SendAllEvents();
    }

    @Override
    public void onSustentanceResolved(HashMap<Player, Integer> foodPaid,
                                      HashMap<Player, Integer> prestigeLost) {
        List<Map<String, Object>> results = new ArrayList<>();
        for (Player p : foodPaid.keySet()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("nickname",     p.getNickname());
            entry.put("foodPaid",     foodPaid.getOrDefault(p, 0));
            entry.put("prestigeLost", prestigeLost.getOrDefault(p, 0));
            results.add(entry);
        }
        eventHandler.AddEvent("event",   "SUSTENTANCE_RESOLVED");
        eventHandler.AddEvent("results", results);
        eventHandler.SendAllEvents();
    }

    @Override
    public void onNewEraStarted(Era newEra, List<BuildingCard> newEraBuildings) {
        List<String> buildingNames = new ArrayList<>();
        for (BuildingCard b : newEraBuildings) buildingNames.add(b.getName().name());

        eventHandler.AddEvent("event",        "NEW_ERA");
        eventHandler.AddEvent("era",          newEra.name());
        eventHandler.AddEvent("newBuildings", buildingNames);
        eventHandler.SendAllEvents();
    }

    @Override
    public void onGameEnded(Map<Player, Integer> finalScores) {
        List<Map<String, Object>> scores = new ArrayList<>();
        for (Map.Entry<Player, Integer> e : finalScores.entrySet()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("nickname", e.getKey().getNickname());
            entry.put("prestige", e.getValue());
            scores.add(entry);
        }
        eventHandler.AddEvent("event",  "GAME_ENDED");
        eventHandler.AddEvent("scores", scores);
        eventHandler.SendAllEvents();
    }
}
