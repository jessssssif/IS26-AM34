package it.polimi.ingsw.controller;

import it.polimi.ingsw.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.controller.listener.PlayerListener;
import it.polimi.ingsw.controller.phasees.*;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.cards.CharacterCard;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.model.enums.Color;
import it.polimi.ingsw.model.enums.Era;

import java.util.List;
import java.util.Map;

/**
 * Central coordinator for the MESOS game.
 *
 * Implements both {@link DashBoardListener} and {@link PlayerListener}.
 * All model notifications flow here. When the JavaFX view is implemented,
 * each TODO stub below will forward the event to the view.
 *
 * Game flow:
 * <pre>
 * GameStartController  (color choice + random totem placement)
 *      ↓
 * ActionController ──► PlayerController (per player: placeTotem → pickCard(s) → returnTotem)
 *      ↓ (all players done)
 * EndRoundController   (resolve events)
 *      ↓
 * ChangeDashboardController (discard lower, move upper→lower, refill, era check)
 *      ↓ (deck empty)
 * EndGameController    (final scoring + winner)
 * </pre>
 *
 * Construction note: ActionController ↔ EndRoundController have a circular dependency
 * (each needs a reference to the other). This is resolved by constructing
 * EndRoundController with a {@code null} actionPhase first, then calling
 * {@link EndRoundController#setActionPhase} after ActionController is built.
 */
public class GameStateController implements DashBoardListener, PlayerListener {

    private final List<Player> players;
    private final Dashboard dashboard;

    private final GameStartController gameStartPhase;
    private final ActionController actionPhase;
    private final EndRoundController endRoundPhase;
    private final ChangeDashboardController dashboardRefresh;
    private final EndGameController endGamePhase;

    public GameStateController(List<Player> players, Dashboard dashboard) {
        this.players = players;
        this.dashboard = dashboard;

        // Wire listener before constructing phase controllers so that
        // any model mutation during setup is correctly observed.
        dashboard.setListener(this);
        for (Player p : players) {
            p.setListener(this);
        }

        // Build phase chain (leaf → root to avoid forward references)
        this.endGamePhase = new EndGameController(players, dashboard);

        this.dashboardRefresh = new ChangeDashboardController(
                players, dashboard, this,
                this::onNewRoundReady,
                endGamePhase::handle
        );

        // Circular dependency: EndRoundController needs ActionController.
        // Construct with null first; wire after ActionController is built.
        this.endRoundPhase = new EndRoundController(
                players, dashboard, null, dashboardRefresh
        );

        this.actionPhase = new ActionController(
                players, dashboard, this, endRoundPhase::handle
        );

        endRoundPhase.setActionPhase(actionPhase);

        this.gameStartPhase = new GameStartController(
                players, dashboard, this::onGameStarted
        );
    }

    // ═══════════════════════════════════════════════════════════════════════
    // ENTRY POINTS — called by the network / JSON layer
    // ═══════════════════════════════════════════════════════════════════════

    /** Called when a player chooses their totem color. */
    public void handleColorChoice(String nickname, Color color) {
        gameStartPhase.handleColorChoice(nickname, color);
    }

    /** Called when a player places their totem on an offer tile (step 1). */
    public void handleTotemPlacement(String nickname, OfferCard chosenOffer) {
        actionPhase.handleTotemPlacement(nickname, chosenOffer);
    }

    /** Called when a player picks a card (step 2, possibly multiple times). */
    public void handleCardPick(String nickname, Card card, boolean fromUpperRow) {
        actionPhase.handleCardPick(nickname, card, fromUpperRow);
    }

    /** Called when a player signals they are done picking cards (step 3). */
    public void handleTurnEnd(String nickname) {
        actionPhase.handleTurnEnd(nickname);
    }

    // ═══════════════════════════════════════════════════════════════════════
    // INTERNAL CALLBACKS
    // ═══════════════════════════════════════════════════════════════════════

    private void onGameStarted() {
        // TODO: view.notifyCurrentPlayerTurn(dashboard.getFirstPlayerInTurnOrder().getNickname());
    }

    private void onNewRoundReady() {
        // TODO: view.notifyCurrentPlayerTurn(dashboard.getFirstPlayerInTurnOrder().getNickname());
    }

    // ═══════════════════════════════════════════════════════════════════════
    // PlayerListener
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    public void onCharacterCardAdded(Player player, CharacterCard card) {
        // TODO: view.updateCharacterHand(player.getNickname(), player.getCharacterDeque());
    }

    @Override
    public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) {
        // TODO: view.updateBuildingHand(player.getNickname(), player.getBuildingDeque());
    }

    @Override
    public void onFoodChanged(Player player, int newFood) {
        // TODO: view.updateFoodDisplay(player.getNickname(), newFood);
    }

    @Override
    public void onPrestigeChanged(Player player, int newPrestige) {
        // TODO: view.updatePrestigeDisplay(player.getNickname(), newPrestige);
    }

    // ═══════════════════════════════════════════════════════════════════════
    // DashBoardListener — totem
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    public void onTotemPlaced(Player player, OfferCard offerCard) {
        // TODO: view.showTotemPlaced(player.getNickname(), offerCard);
    }

    @Override
    public void onTotemReturned(Player player, int positionInOrderTile, int foodBonus) {
        // TODO: view.showTotemReturned(player.getNickname(), positionInOrderTile, foodBonus);
    }

    @Override
    public void onLastPositionPenalty(Player player) {
        // TODO: view.showLastPositionPenalty(player.getNickname());
    }

    // ═══════════════════════════════════════════════════════════════════════
    // DashBoardListener — rows
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    public void onCardRemovedFromUpper(Card card) {
        // TODO: view.removeCardFromUpperRow(card);
    }

    @Override
    public void onCardRemovedFromLower(Card card) {
        // TODO: view.removeCardFromLowerRow(card);
    }

    @Override
    public void onUpperRowMovedToLower(List<Card> movedCards) {
        // TODO: view.refreshLowerRow(movedCards);
    }

    @Override
    public void onLowerRowDiscarded(List<Card> discardedCards) {
        // TODO: view.clearLowerRow();
    }

    @Override
    public void onUpperRowRefilled(List<Card> newCards) {
        // TODO: view.refreshUpperRow(newCards);
    }

    // ═══════════════════════════════════════════════════════════════════════
    // DashBoardListener — events
    // ═══════════════════════════════════════════════════════════════════════

    @Override
    public void onHuntResolved(Map<Player, Integer> foodGained, Map<Player, Integer> prestigeGained) {
        // TODO: view.showHuntSummary(foodGained, prestigeGained);
    }

    @Override
    public void onRitualResolved(Player winner, Player loser, int ppWon, int ppLost) {

    }

    @Override
    public void onRitualResolved(List<Player> winners, List<Player> losers, int ppWon, int ppLost) {
        // TODO: view.showRitualSummary(winners, losers, ppWon, ppLost);
    }

    @Override
    public void onPaintingsResolved(Map<Player, Integer> prestigeChanged) {
        // TODO: view.showPaintingsSummary(prestigeChanged);
    }

    @Override
    public void onSustentanceResolved(Map<Player, Integer> foodPaid,
                                      Map<Player, Integer> unfedCount,
                                      Map<Player, Integer> prestigeLost) {
        // TODO: view.showSustentanceSummary(foodPaid, unfedCount, prestigeLost);
    }

    @Override
    public void onNewEraStarted(Era newEra, List<BuildingCard> newEraBuildings) {
        // TODO: view.showNewEra(newEra, newEraBuildings);
    }

    @Override
    public void onGameEnded(Map<Player, Integer> finalScores) {
        // TODO: view.showFinalScores(finalScores);
    }
}
