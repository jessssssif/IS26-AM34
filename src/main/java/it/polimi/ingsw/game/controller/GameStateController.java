package it.polimi.ingsw.game.controller;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.controller.phases.*;
import it.polimi.ingsw.server.db.ResultRepository;
import it.polimi.ingsw.server.db.NoOpResultRepository;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.model.listener.DashBoardListener;
import it.polimi.ingsw.game.model.listener.PlayerListener;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.shared.protocol.RoomId;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.CardViewBuilder;
import it.polimi.ingsw.shared.match.view.HuntResultView;
import it.polimi.ingsw.shared.match.view.PaintingsChangeView;
import it.polimi.ingsw.shared.match.view.SustentanceResultView;

import java.util.*;

/**
 * Central coordinator for the MESOS game. Owns the round loop and
 * delegates phase work to RoundController, GameStartController,
 * EventStartController, ChangeDashboardController, EndGameController.
 *
 * <p>End-of-game: triggered by ChangeDashboardController when the tribal
 * deck is empty after refilling, so the current round is always played
 * in full (rulebook rule).
 *
 * <p>Errors: in-game handlers catch expected exceptions and forward an
 * ERROR event via {@link EventHandler}; unexpected exceptions in the
 * TCP read loop are caught by
 * {@link it.polimi.ingsw.server.transport.tcp.TcpClientSession}.
 *
 * <p>Card resolution: clients send only the tile index / card name;
 * {@link #handleTotemPlacement} and {@link #handleCardPick} resolve to
 * the real object via the dashboard before delegating.
 */
public class GameStateController implements ServerControllerApi, DashBoardListener, PlayerListener {

    private final List<Player> players;
    private final Dashboard    dashboard;
    private final EventHandler eventHandler;

    private final GameStartController gameStartController;
    private final RoundController roundController;
    private final EndGameController endGameController;

    /** Latched once {@link #onGameEnded} fires; suppresses further
     *  round-advancement triggered by post-game disconnects. */
    private boolean gameEnded = false;
    private boolean suspended = false;
    private final EventStartController eventStartController;
    private final ChangeDashboardController dashboardRefresh;
    private final java.util.Set<String> pendingNextRoundAcks = new java.util.HashSet<>();

    // ── Constructors ───────────────────────────────────────────────────────

    /** Creates a controller with the default {@link EventHandlerImpl}. */
    public GameStateController(List<Player> players, Dashboard dashboard) {
        this(players, dashboard, new EventHandlerImpl(), new NoOpResultRepository());
    }

    /** Convenience constructor for runs without database persistence. */
    public GameStateController(List<Player> players, Dashboard dashboard,
                               EventHandler eventHandler) {
        this(players, dashboard, eventHandler, new NoOpResultRepository());
    }

    /**
     * Full constructor. Pass a custom {@link EventHandler} to wire the game
     * to a real network transport and a {@link ResultRepository} to persist results.
     */
    public GameStateController(List<Player> players, Dashboard dashboard,
                               EventHandler eventHandler,
                               ResultRepository resultRepository) {
        this.players = players;
        this.dashboard = dashboard;
        this.eventHandler = eventHandler;

        // Wire listeners before constructing phase controllers so any
        // mutation during setup is correctly observed.
        dashboard.addListener(this);
        for (Player p : players) p.addListener(this);

        this.endGameController = new EndGameController(
                players, this, eventHandler, resultRepository);

        this.dashboardRefresh = new ChangeDashboardController(
                players, dashboard,
                this::onNewRoundReady,
                eventHandler);

        EventStartController eventStartCtrl = new EventStartController(
                players, dashboard, null, dashboardRefresh, eventHandler);

        this.roundController = new RoundController(
                players, dashboard, this::onAllPicksDone, eventHandler);

        // Break circular dependency: EventStartController ↔ RoundController.
        eventStartCtrl.setRoundController(roundController);
        this.eventStartController = eventStartCtrl;

        this.gameStartController = new GameStartController(
                players, dashboard, this::onGameStarted, eventHandler);
    }

    /** Wires the room id propagated to end-game persistence. */
    public void setRoomId(RoomId roomId) {
        endGameController.setRoomId(roomId);
    }

    /** Wires the callback run by the end-game controller once persistence completes. */
    public void setOnGameCompletedCallback(Runnable callback) {
        endGameController.setOnComplete(callback);
    }

    public void setSuspended(boolean suspended) {
        this.suspended = suspended;
    }

    // ── ServerControllerApi ────────────────────────────────────────────────

    @Override
    public void handleColorChoice(String nickname, Color color) {
        gameStartController.handleColorChoice(nickname, color);
    }

    /**
     * Resolves the real {@link OfferCard} reference from the dashboard
     * OfferTrace before delegating to the phase controller.* This is necessary because {@link Dashboard#placeTotem} modifies the
     * object that sits inside the OfferTrace — passing a detached copy would
     * leave the trace unmodified and break turn-order tracking.* When the TCP handler sends only a {@code tileIndex}, it creates a
     * stub OfferCard carrying just the {@code letterOrder} field.  This method
     * replaces the stub with the actual tile object from the OfferTrace.
     */
    @Override
    public void handleTotemPlacement(String nickname, OfferCard chosenOffer) {
        OfferCard resolved = resolveOfferCard(chosenOffer);
        roundController.handleTotemPlacement(nickname, resolved);
    }

    @Override
    public void handleCardPick(String nickname, Card card, boolean fromUpperRow) {
        Card resolved = resolveCard(card, fromUpperRow);
        roundController.handleCardPick(nickname, resolved, fromUpperRow);
    }

    @Override
    public void handleCardPickByPosition(String nickname, boolean fromUpperRow, int position) {
        Card resolved = resolveByPosition(fromUpperRow, position);
        if (resolved == null) {
            eventHandler.addEvent("event", "ERROR");
            eventHandler.addEvent("recipient", nickname);
            eventHandler.addEvent("scope", "PLAYER");
            eventHandler.addEvent("message",
                    "Invalid pick position " + position + " on " + (fromUpperRow ? "upper" : "lower") + " row.");
            eventHandler.sendAllEvents();
            return;
        }
        roundController.handleCardPick(nickname, resolved, fromUpperRow);
    }

    @Override
    public void handleExtraCardPick(String nickname, Card card) {
        Card resolved = resolveCard(card, true);
        roundController.handleExtraCardPick(nickname, resolved);
    }

    @Override
    public void handleExtraCardPickByPosition(String nickname, int position) {
        Card resolved = resolveByPosition(true, position);
        if (resolved == null) {
            eventHandler.addEvent("event", "ERROR");
            eventHandler.addEvent("recipient", nickname);
            eventHandler.addEvent("scope", "PLAYER");
            eventHandler.addEvent("message",
                    "Invalid extra-pick position " + position + " on upper row.");
            eventHandler.sendAllEvents();
            return;
        }
        roundController.handleExtraCardPick(nickname, resolved);
    }

    @Override
    public void handleExtraTurnSkip(String nickname) {
        roundController.handleExtraTurnSkip(nickname);
    }

    @Override
    public void handleTurnEnd(String nickname) {
        roundController.handleTurnEnd(nickname);
    }

    public void terminateMatch(String reason) {
        eventHandler.addEvent("event", "MATCH_TERMINATED");
        eventHandler.addEvent("reason", reason);
        eventHandler.sendAllEvents();
    }

    /**
     * Sends a full game-state snapshot to the reconnecting player only.
     * The event is targeted (no scope=ROOM) so it reaches exactly that
     * connection without re-adding cards to already-connected clients.
     */
    public void sendReconnectSnapshot(String nickname) {
        List<it.polimi.ingsw.shared.match.view.PlayerSnapshotView> snapshots = new ArrayList<>();
        for (Player p : players) {
            List<CardView> chars = new ArrayList<>();
            for (it.polimi.ingsw.game.model.cards.CharacterCard c : p.getCharacterDeque())
                chars.add(CardViewBuilder.fromCard(c));
            List<CardView> buildings = new ArrayList<>();
            for (it.polimi.ingsw.game.model.cards.BuildingCard b : p.getBuildingDeque())
                buildings.add(CardViewBuilder.fromCard(b));
            snapshots.add(new it.polimi.ingsw.shared.match.view.PlayerSnapshotView(
                    p.getNickname(),
                    p.getColor() == null ? null : p.getColor().name(),
                    p.getFood(),
                    p.getPrestige(),
                    chars,
                    buildings));
        }

        List<CardView> upper = new ArrayList<>();
        for (Card c : dashboard.getUpperRowTotal()) upper.add(CardViewBuilder.fromCard(c));
        List<CardView> lower = new ArrayList<>();
        for (Card c : dashboard.getLowerRowTotal()) lower.add(CardViewBuilder.fromCard(c));

        List<it.polimi.ingsw.shared.match.view.TurnOrderEntryView> turnOrder = new ArrayList<>();
        List<Player> ordered = dashboard.getPlayersInTurnOrder(players);
        for (int i = 0; i < ordered.size(); i++) {
            Player p = ordered.get(i);
            turnOrder.add(new it.polimi.ingsw.shared.match.view.TurnOrderEntryView(
                    i + 1, p.getNickname(),
                    p.getColor() == null ? null : p.getColor().name(),
                    p.getFood()));
        }

        List<it.polimi.ingsw.shared.match.view.OfferTileView> tiles = new ArrayList<>();
        for (it.polimi.ingsw.game.model.dashboard.OfferCard oc
                : dashboard.getOfferTrace().getOfferCards()) {
            String label = (oc.getLetterOrder() >= 0 && oc.getLetterOrder() <= 25)
                    ? String.valueOf((char) ('A' + oc.getLetterOrder()))
                    : String.valueOf(oc.getLetterOrder());
            String occupiedColor = oc.getColor() == null ? null : oc.getColor().name();
            tiles.add(new it.polimi.ingsw.shared.match.view.OfferTileView(
                    oc.getLetterOrder(), label, oc.getColor() == null, occupiedColor,
                    oc.getPicksFromUpper(), oc.getPicksFromLower(), oc.getFood()));
        }

        String currentActor = currentActor();
        String interactionState = currentInteractionState(nickname, currentActor);

        System.out.println("[reconnect] " + nickname
                + " era=" + dashboard.getCurrentEra().name()
                + " round=" + dashboardRefresh.getCurrentRound()
                + " actor=" + currentActor
                + " state=" + interactionState
                + " suspended=" + suspended
                + " pendingAcks=" + pendingNextRoundAcks);

        // No scope=ROOM → GameEventAccumulator routes this only to `nickname`.
        eventHandler.addEvent("event", "GAME_STATE_SNAPSHOT");
        eventHandler.addEvent("recipient", nickname);
        eventHandler.addEvent("players", snapshots);
        eventHandler.addEvent("upperRow", upper);
        eventHandler.addEvent("lowerRow", lower);
        eventHandler.addEvent("turnOrder", turnOrder);
        eventHandler.addEvent("offerTiles", tiles);
        eventHandler.addEvent("currentEraName", dashboard.getCurrentEra().name());
        eventHandler.addEvent("currentRound", dashboardRefresh.getCurrentRound() + 1);
        eventHandler.addEvent("currentActor", currentActor);
        eventHandler.addEvent("gameEnded", gameEnded);
        eventHandler.addEvent("pendingNextRoundAcks", new ArrayList<>(pendingNextRoundAcks));
        List<String> disconnected = new ArrayList<>();
        for (Player p : players) if (!p.isOnline()) disconnected.add(p.getNickname());
        eventHandler.addEvent("disconnectedPlayers", disconnected);
        eventHandler.addEvent("interactionState", interactionState);
        eventHandler.addEvent("suspended", suspended);
        eventHandler.sendAllEvents();
    }

    private String currentActor() {
        if (gameEnded || !pendingNextRoundAcks.isEmpty()) return null;
        return roundController.getCurrentActor();
    }

    private String currentInteractionState(String reconnector, String currentActor) {
        if (gameEnded) return "GAME_ENDED";
        if (suspended) return "SUSPENDED";
        if (pendingNextRoundAcks.contains(reconnector)) return "WAITING_NEXT_ROUND_ACK";
        if (!pendingNextRoundAcks.isEmpty()) return "WAITING";
        if (currentActor == null || !currentActor.equals(reconnector)) return "WAITING";
        return roundController.isActionPhase() ? "TURN_ACTION" : "PLACE_TOTEM";
    }

    /**
     * Marks a player as disconnected so the round flow can skip their
     * turns. Also force-ends the turn if it is currently theirs.
     */
    public void markDisconnected(String nickname) {
        Player p = findByNickname(nickname);
        if (p == null) return;
        p.setOnline(false);
        // Game already over: EndGameController has persisted scores
        // and broadcast the leaderboard. Don't auto-advance.
        if (gameEnded) return;
        // Match suspended (only one player left connected): the round flow
        // is paused, not advanced. resendCurrentPrompt restores the correct
        // current actor on resume, so don't auto-skip/advance here — doing so
        // would leave the lone player prompted while nominally suspended.
        if (suspended) return;
        // Post-events review phase: the player owes an explicit
        // "next" ack but disconnected first. Treat it as an implicit
        // ack and do NOT call onPlayerDisconnected — its placement/
        // action auto-skip checks isCurrentPlacementPlayer (first in
        // turn order), which is also true outside placement and
        // would mis-fire here, advancing a phantom round.
        if (pendingNextRoundAcks.remove(nickname)) {
            if (pendingNextRoundAcks.isEmpty()) {
                eventStartController.proceedToNextRound();
            } else {
                broadcastPendingAcks();
            }
            return;
        }
        // Mid-round (placement or action): auto-skip so the flow
        // doesn't stall waiting for input that will never arrive.
        roundController.onPlayerDisconnected(nickname);
    }

    /**
     * Marks a player as reconnected.
     */
    public void markReconnected(String nickname) {
        Player p = findByNickname(nickname);
        if (p == null) return;
        p.setOnline(true);
    }

    /**
     * Re-sends the pending prompt (PLACE_YOUR_TOTEM or YOUR_TURN) to the
     * currently active player. Called after MATCH_RESUMED so the waiting
     * player is never left hanging if they didn't receive their original prompt.
     */
    public void resendCurrentPrompt() {
        if (gameEnded) return;
        roundController.resendCurrentPrompt();
    }

    private Player findByNickname(String nickname) {
        for (Player p : players) if (p.getNickname().equals(nickname)) return p;
        return null;
    }

    // ── Card / OfferCard resolution ────────────────────────────────────────

    private OfferCard resolveOfferCard(OfferCard chosenOffer) {
        if (chosenOffer == null) return null;
        return dashboard.getOfferTrace().getOfferCards().stream()
                .filter(oc -> oc.getLetterOrder() == chosenOffer.getLetterOrder())
                .findFirst()
                .orElse(chosenOffer);
    }

    /**
     * Returns the Card at the 1-based {@code position} on the indicated row,
     * or {@code null} if the position is out of range. The card lookup is
     * authoritative — names are not unique within a row.
     */
    private Card resolveByPosition(boolean fromUpperRow, int position) {
        List<Card> row = fromUpperRow ? dashboard.getUpperRowTotal() : dashboard.getLowerRowTotal();
        if (row == null || position < 1 || position > row.size()) return null;
        return row.get(position - 1);
    }

    /**
     * Resolves a Card by identity match against the dashboard rows. Used by
     * test entry points that pass a real model object; production traffic
     * goes through {@link #handleCardPickByPosition}.
     */
    private Card resolveCard(Card card, boolean fromUpperRow) {
        if (card == null) return null;
        List<Card> primary = fromUpperRow ? dashboard.getUpperRowTotal() : dashboard.getLowerRowTotal();
        List<Card> secondary = fromUpperRow ? dashboard.getLowerRowTotal() : dashboard.getUpperRowTotal();
        for (Card c : primary)   if (c == card) return c;
        for (Card c : secondary) if (c == card) return c;
        return card;
    }

    // ── Internal callbacks ─────────────────────────────────────────────────

    private void onGameStarted() {
        // Turn order is already set and first-player notification sent
        // by GameStartController.placeTotemRandomly().
    }

    private void onNewRoundReady() {
        eventHandler.addEvent("event", "NEW_ROUND_READY");
        eventHandler.sendAllEvents();
        // Delegate to the round controller so offline / just-reconnected
        // players are auto-placed instead of being prompted.
        roundController.startPlacementRound();
    }

    /** Callback from {@link RoundController} when every player has
     *  finished their picks. Resolves the round-end events, then
     *  pauses until every connected player sends {@code NEXT_ROUND_ACK}. */
    private void onAllPicksDone() {
        // Skip the ack gate when there's nothing to review: no event
        // cards in the lower row means no resolution overlay would show,
        // so blocking on a click would just stall the game.

        if (dashboard.isDeckEmpty()){
            // Per rulebook pag. 7: final round resolves every visible
            // event, lower AND upper. Emit the overlay only if there
            // is actually something to resolve.
            if (dashboard.hasLowerRowEvents() || dashboard.hasUpperRowEvents()) {
                eventHandler.addEvent("event", "RESOLVING_ROUND_EVENTS");
                eventHandler.sendAllEvents();
            }
            dashboard.resolveFinalRoundEvents(players);
            pendingNextRoundAcks.clear();
            for (Player p : players) {
                if (p.isOnline())
                    pendingNextRoundAcks.add(p.getNickname());
            }
            if (pendingNextRoundAcks.isEmpty()) {
                endGameController.handle();
            }else{
                broadcastPendingAcks();
            }
            return;
        }

        if (!dashboard.hasLowerRowEvents()) {
            eventStartController.proceedToNextRound();
            return;
        }
        eventStartController.resolveAndPause();
        pendingNextRoundAcks.clear();
        for (Player p : players) {
            if (p.isOnline()) pendingNextRoundAcks.add(p.getNickname());
        }
        if (pendingNextRoundAcks.isEmpty()) {
            eventStartController.proceedToNextRound();
        } else {
            broadcastPendingAcks();
        }
    }

    @Override
    public void handleNextRoundAck(String nickname) {
        if (!pendingNextRoundAcks.remove(nickname)) return;
        if (pendingNextRoundAcks.isEmpty()) {
            if (dashboard.isDeckEmpty()) {
                endGameController.handle();
            }else{
                eventStartController.proceedToNextRound();
            }
        } else {
            broadcastPendingAcks();
        }
    }

    private void broadcastPendingAcks() {
        eventHandler.addEvent("event", "NEXT_ROUND_ACK_PENDING");
        eventHandler.addEvent("pending", new java.util.ArrayList<>(pendingNextRoundAcks));
        eventHandler.sendAllEvents();
    }

    /**
     * Broadcasts the full physical board (events and unaffordable
     * buildings included) as {@code BOARD_ROWS_UPDATED}. Picks are
     * validated against the filtered {@code PICKABLE_UPDATED} event.
     */
    private void broadcastRowsSnapshot() {
        if (dashboard == null) return;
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
    }

    // ── PlayerListener ─────────────────────────────────────────────────────

    @Override public void onCharacterCardAdded(Player player, CharacterCard card) {
        eventHandler.addEvent("event", "CHARACTER_ADDED");
        eventHandler.addEvent("recipient", player.getNickname());
        eventHandler.addEvent("scope", "ROOM");
        eventHandler.addEvent("card", card.getCharacterType().name());
        eventHandler.addEvent("cardView", CardViewBuilder.fromCard(card));
        eventHandler.addEvent("food", player.getFood());
        eventHandler.sendAllEvents();
    }

    @Override public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) {
        eventHandler.addEvent("event", "BUILDING_ADDED");
        eventHandler.addEvent("recipient", player.getNickname());
        eventHandler.addEvent("scope", "ROOM");
        eventHandler.addEvent("card", card.getName().name());
        eventHandler.addEvent("cardView", CardViewBuilder.fromCard(card));
        eventHandler.addEvent("costPaid", actualCost);
        eventHandler.addEvent("food", player.getFood());
        eventHandler.sendAllEvents();
    }

    @Override public void onFoodChanged(Player player, int newFood) {
        eventHandler.addEvent("event", "FOOD_CHANGED");
        eventHandler.addEvent("recipient", player.getNickname());
        eventHandler.addEvent("scope", "ROOM");
        eventHandler.addEvent("food", newFood);
        eventHandler.sendAllEvents();
    }

    @Override public void onPrestigeChanged(Player player, int newPrestige) {
        eventHandler.addEvent("event", "PRESTIGE_CHANGED");
        eventHandler.addEvent("recipient", player.getNickname());
        eventHandler.addEvent("scope", "ROOM");
        eventHandler.addEvent("prestige", newPrestige);
        eventHandler.sendAllEvents();
    }

    @Override public void onEndGameBuildingEffectComputed(Player player, BuildingCard building,
                                                          int computedPrestige) {
        eventHandler.addEvent("event", "ENDGAME_BUILDING_EFFECT");
        eventHandler.addEvent("recipient", player.getNickname());
        eventHandler.addEvent("scope", "ROOM");
        eventHandler.addEvent("building", building.getName().name());
        eventHandler.addEvent("computedPrestige", computedPrestige);
        eventHandler.sendAllEvents();
    }

    // ── DashBoardListener — totem ──────────────────────────────────────────

    @Override public void onTotemPlaced(Player player, OfferCard offerCard) {
        eventHandler.addEvent("event", "TOTEM_PLACED");
        eventHandler.addEvent("nickname", player.getNickname());
        eventHandler.addEvent("tileIndex", offerCard.getLetterOrder());
        eventHandler.sendAllEvents();
    }

    @Override public void onTotemReturned(Player player, int positionInOrderTile, int foodBonus) {
        eventHandler.addEvent("event", "TOTEM_RETURNED");
        eventHandler.addEvent("nickname", player.getNickname());
        eventHandler.addEvent("position", positionInOrderTile);
        eventHandler.addEvent("foodBonus", foodBonus);
        eventHandler.sendAllEvents();
    }

    @Override public void onLastPositionPenalty(Player player) {
        eventHandler.addEvent("event", "LAST_POSITION_PENALTY");
        eventHandler.addEvent("nickname", player.getNickname());
        eventHandler.addEvent("prestige", player.getPrestige());
        eventHandler.sendAllEvents();
    }

    // ── DashBoardListener — rows ───────────────────────────────────────────

    @Override public void onCardRemovedFromUpper(Card card) {
        eventHandler.addEvent("event", "CARD_REMOVED_UPPER");
        eventHandler.addEvent("card", card.getNormalName());
        eventHandler.sendAllEvents();
    }

    @Override public void onCardRemovedFromLower(Card card) {
        eventHandler.addEvent("event", "CARD_REMOVED_LOWER");
        eventHandler.addEvent("card", card.getNormalName());
        eventHandler.sendAllEvents();
    }

    @Override public void onUpperRowMovedToLower(List<Card> movedCards) {
        eventHandler.addEvent("event", "UPPER_MOVED_TO_LOWER");
        eventHandler.addEvent("count", movedCards.size());
        eventHandler.sendAllEvents();
        // Bulk mutation: re-broadcast snapshot so pick-by-position resolves correctly.
        broadcastRowsSnapshot();
    }

    @Override public void onLowerRowDiscarded(List<Card> discardedCards) {
        eventHandler.addEvent("event", "LOWER_DISCARDED");
        eventHandler.addEvent("count", discardedCards.size());
        eventHandler.sendAllEvents();
        broadcastRowsSnapshot();
    }

    @Override public void onUpperRowRefilled(List<Card> newCards) {
        eventHandler.addEvent("event", "UPPER_REFILLED");
        eventHandler.addEvent("count", newCards.size());
        eventHandler.sendAllEvents();
        broadcastRowsSnapshot();
    }

    @Override public void onLowerRowRefilled(List<Card> newCards) {
        eventHandler.addEvent("event", "LOWER_REFILLED");
        eventHandler.addEvent("count", newCards.size());
        eventHandler.sendAllEvents();
        broadcastRowsSnapshot();
    }

    @Override public void onRefreshPickableCard(Player player, int remainingUpperPicks, int remainingLowerPicks,
                                                List<Card> upperPickable, List<Card> lowerPickable) {
        List<CardView> upper = new ArrayList<>();
        List<CardView> lower = new ArrayList<>();
        for (Card c : upperPickable) upper.add(CardViewBuilder.fromCard(c));
        for (Card c : lowerPickable) lower.add(CardViewBuilder.fromCard(c));
        eventHandler.addEvent("event", "PICKABLE_UPDATED");
        eventHandler.addEvent("recipient", player.getNickname());
        eventHandler.addEvent("remainingUpper", remainingUpperPicks);
        eventHandler.addEvent("remainingLower", remainingLowerPicks);
        eventHandler.addEvent("upper", upper);
        eventHandler.addEvent("lower", lower);
        eventHandler.sendAllEvents();
    }

    // ── DashBoardListener — game events ───────────────────────────────────

    @Override public void onHuntResolved(Map<Player, Integer> foodGained, Map<Player, Integer> prestigeGained) {
        List<HuntResultView> results = new ArrayList<>();
        for (Player p : foodGained.keySet()) {
            results.add(new HuntResultView(
                    p.getNickname(),
                    foodGained.getOrDefault(p, 0),
                    prestigeGained.getOrDefault(p, 0)));
        }
        eventHandler.addEvent("event", "HUNT_RESOLVED");
        eventHandler.addEvent("results", results);
        eventHandler.sendAllEvents();
    }

    @Override public void onRitualResolved(List<Player> winners, List<Player> losers,
                                           int gainPrestige, int losePrestige) {
        List<String> win = new ArrayList<>(), lose = new ArrayList<>();
        for (Player p : winners) win.add(p.getNickname());
        for (Player p : losers)  lose.add(p.getNickname());
        eventHandler.addEvent("event", "RITUAL_RESOLVED");
        eventHandler.addEvent("winners", win);
        eventHandler.addEvent("losers", lose);
        eventHandler.addEvent("gainPrestige", gainPrestige);
        eventHandler.addEvent("losePrestige", losePrestige);
        eventHandler.sendAllEvents();
    }

    @Override public void onPaintingsResolved(Map<Player, Integer> prestigeChanged) {
        List<PaintingsChangeView> changes = new ArrayList<>();
        for (var entry : prestigeChanged.entrySet()) {
            changes.add(new PaintingsChangeView(
                    entry.getKey().getNickname(), entry.getValue()));
        }
        eventHandler.addEvent("event", "PAINTINGS_RESOLVED");
        eventHandler.addEvent("changes", changes);
        eventHandler.sendAllEvents();
    }

    @Override public void onSustentanceResolved(HashMap<Player, Integer> foodPaid,
                                                HashMap<Player, Integer> prestigeLost) {
        List<SustentanceResultView> results = new ArrayList<>();
        for (Player p : foodPaid.keySet()) {
            results.add(new SustentanceResultView(
                    p.getNickname(),
                    foodPaid.getOrDefault(p, 0),
                    prestigeLost.getOrDefault(p, 0)));
        }
        eventHandler.addEvent("event", "SUSTENTANCE_RESOLVED");
        eventHandler.addEvent("results", results);
        eventHandler.sendAllEvents();
    }

    @Override public void onNewEraStarted(Era newEra, List<BuildingCard> newEraBuildings) {
        List<String> names = new ArrayList<>();
        for (BuildingCard b : newEraBuildings) names.add(b.getName().name());
        // Era transition: lower-row buildings discarded, upper slides to lower.
        List<String> discarded = new ArrayList<>();
        for (BuildingCard b : dashboard.getLastDiscardedBuildings()) {
            discarded.add(b.getName().name());
        }
        List<String> movedToLower = new ArrayList<>();
        for (BuildingCard b : dashboard.getLastMovedToLowerBuildings()) {
            movedToLower.add(b.getName().name());
        }
        eventHandler.addEvent("event", "NEW_ERA");
        eventHandler.addEvent("era", newEra.name());
        eventHandler.addEvent("newBuildings", names);
        eventHandler.addEvent("discarded", discarded);
        eventHandler.addEvent("movedToLower", movedToLower);
        eventHandler.sendAllEvents();
    }

    @Override public void onGameEnded(Map<Player, Integer> finalScores) {
        // The authoritative GAME_ENDED event (with food + winners) is sent by
        // EndGameController.handle() after this callback returns. Latch the
        // end-of-game flag so a post-game disconnect can't auto-advance the
        // round flow and trigger a second EndGameController.handle().
        gameEnded = true;
    }
}
