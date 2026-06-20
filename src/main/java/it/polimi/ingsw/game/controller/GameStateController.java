package it.polimi.ingsw.game.controller;

import it.polimi.ingsw.game.controller.listener.EventSender;
import it.polimi.ingsw.game.controller.listener.EventSenderImpl;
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
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.PaintingsChangeView;
import it.polimi.ingsw.shared.match.view.PlayerSnapshotView;
import it.polimi.ingsw.shared.match.view.SustentanceResultView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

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
 * ERROR event via {@link EventSender}; unexpected exceptions in the
 * TCP read loop are caught by
 * {@link it.polimi.ingsw.server.transport.tcp.TcpClientSession}.
 *
 * <p>Card resolution: clients send only the tile index / card name;
 * {@link #handlePlaceTotem} and {@link #handlePickCard} resolve to
 * the real object via the dashboard before delegating.
 */
public class GameStateController implements ServerControllerApi, DashBoardListener, PlayerListener {

    private final List<Player> players;
    private final Dashboard    dashboard;
    private final EventSender eventSender;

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

    /** Creates a controller with the default {@link EventSenderImpl}. */
    public GameStateController(List<Player> players, Dashboard dashboard) {
        this(players, dashboard, new EventSenderImpl(), new NoOpResultRepository());
    }

    /** Convenience constructor for runs without database persistence. */
    public GameStateController(List<Player> players, Dashboard dashboard,
                               EventSender eventSender) {
        this(players, dashboard, eventSender, new NoOpResultRepository());
    }

    /**
     * Full constructor. Pass a custom {@link EventSender} to wire the game
     * to a real network transport and a {@link ResultRepository} to persist results.
     */
    public GameStateController(List<Player> players, Dashboard dashboard,
                               EventSender eventSender,
                               ResultRepository resultRepository) {
        this.players = players;
        this.dashboard = dashboard;
        this.eventSender = eventSender;

        // Wire listeners before constructing phase controllers so any
        // mutation during setup is correctly observed.
        dashboard.addListener(this);
        for (Player p : players) p.addListener(this);

        this.endGameController = new EndGameController(
                players, this, eventSender, resultRepository);

        this.dashboardRefresh = new ChangeDashboardController(
                players, dashboard,
                this::onNewRoundReady,
                eventSender);

        EventStartController eventStartCtrl = new EventStartController(
                players, dashboard, null, dashboardRefresh, eventSender);

        this.roundController = new RoundController(
                players, dashboard, this::onAllPicksDone, eventSender);

        // Break circular dependency: EventStartController ↔ RoundController.
        eventStartCtrl.setRoundController(roundController);
        this.eventStartController = eventStartCtrl;

        this.gameStartController = new GameStartController(
                players, dashboard, this::onGameStarted, eventSender);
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
    public void handlePlaceTotem(String nickname, OfferCard chosenOffer) {
        OfferCard resolved = resolveOfferCard(chosenOffer);
        roundController.handlePlaceTotem(nickname, resolved);
    }

    @Override
    public void handlePickCard(String nickname, Card card, boolean fromUpperRow) {
        Card resolved = resolveCard(card, fromUpperRow);
        roundController.handlePickCard(nickname, resolved, fromUpperRow);
    }

    @Override
    public void handlePickCardByPosition(String nickname, boolean fromUpperRow, int position) {
        Card resolved = resolveByPosition(fromUpperRow, position);
        if (resolved == null) {
            eventSender.addEvent("event", "ERROR");
            eventSender.addEvent("recipient", nickname);
            eventSender.addEvent("scope", "PLAYER");
            eventSender.addEvent("message",
                    "Invalid pick position " + position + " on " + (fromUpperRow ? "upper" : "lower") + " row.");
            eventSender.sendAllEvents();
            return;
        }
        roundController.handlePickCard(nickname, resolved, fromUpperRow);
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
            eventSender.addEvent("event", "ERROR");
            eventSender.addEvent("recipient", nickname);
            eventSender.addEvent("scope", "PLAYER");
            eventSender.addEvent("message",
                    "Invalid extra-pick position " + position + " on upper row.");
            eventSender.sendAllEvents();
            return;
        }
        roundController.handleExtraCardPick(nickname, resolved);
    }

    @Override
    public void handleSkipExtraTurn(String nickname) {
        roundController.handleSkipExtraTurn(nickname);
    }

    @Override
    public void handleEndTurn(String nickname) {
        roundController.handleEndTurn(nickname);
    }

    public void terminateMatch(String reason) {
        eventSender.addEvent("event", "MATCH_TERMINATED");
        eventSender.addEvent("reason", reason);
        eventSender.sendAllEvents();
    }

    /**
     * Sends a full game-state snapshot to the reconnecting player only.
     * The event is targeted (no scope=ROOM) so it reaches exactly that
     * connection without re-adding cards to already-connected clients.
     */
    public void sendReconnectSnapshot(String nickname) {
        ReconnectViews views = buildReconnectViews();

        String currentActor = currentActor();
        String interactionState = currentInteractionState(nickname, currentActor);

        System.out.println("[reconnect] " + nickname
                + " era=" + dashboard.getCurrentEra().name()
                + " round=" + dashboardRefresh.getCurrentRound()
                + " actor=" + currentActor
                + " state=" + interactionState
                + " suspended=" + suspended
                + " pendingAcks=" + pendingNextRoundAcks);

        List<String> disconnected = new ArrayList<>();
        for (Player p : players) if (!p.isOnline()) disconnected.add(p.getNickname());

        // No scope=ROOM → GameEventAccumulator routes this only to `nickname`.
        eventSender.addEvent("event", "GAME_STATE_SNAPSHOT");
        eventSender.addEvent("recipient", nickname);
        eventSender.addEvent("players", views.players());
        eventSender.addEvent("upperRow", views.upperRow());
        eventSender.addEvent("lowerRow", views.lowerRow());
        eventSender.addEvent("turnOrder", views.turnOrder());
        eventSender.addEvent("offerTiles", views.offerTiles());
        eventSender.addEvent("currentEraName", dashboard.getCurrentEra().name());
        eventSender.addEvent("currentRound", dashboardRefresh.getCurrentRound() + 1);
        eventSender.addEvent("currentActor", currentActor);
        eventSender.addEvent("gameEnded", gameEnded);
        eventSender.addEvent("pendingNextRoundAcks", new ArrayList<>(pendingNextRoundAcks));
        eventSender.addEvent("disconnectedPlayers", disconnected);
        eventSender.addEvent("interactionState", interactionState);
        eventSender.addEvent("suspended", suspended);
        eventSender.sendAllEvents();
    }

    /** Display view-models that make up a reconnection snapshot. */
    private record ReconnectViews(
            List<PlayerSnapshotView> players,
            List<CardView> upperRow,
            List<CardView> lowerRow,
            List<TurnOrderEntryView> turnOrder,
            List<OfferTileView> offerTiles) {}

    /** Converts the current game state into the snapshot view-models. */
    private ReconnectViews buildReconnectViews() {
        List<PlayerSnapshotView> snapshots = new ArrayList<>();
        for (Player p : players) {
            List<CardView> chars = new ArrayList<>();
            for (CharacterCard c : p.getCharacterDeque())
                chars.add(CardViewBuilder.fromCard(c));
            List<CardView> buildings = new ArrayList<>();
            for (BuildingCard b : p.getBuildingDeque())
                buildings.add(CardViewBuilder.fromCard(b));
            snapshots.add(new PlayerSnapshotView(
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

        List<TurnOrderEntryView> turnOrder = new ArrayList<>();
        List<Player> ordered = dashboard.getPlayersInTurnOrder(players);
        for (int i = 0; i < ordered.size(); i++) {
            Player p = ordered.get(i);
            turnOrder.add(new TurnOrderEntryView(
                    i + 1, p.getNickname(),
                    p.getColor() == null ? null : p.getColor().name(),
                    p.getFood()));
        }

        List<OfferTileView> tiles = new ArrayList<>();
        for (OfferCard oc : dashboard.getOfferTrace().getOfferCards()) {
            String label = (oc.getLetterOrder() >= 0 && oc.getLetterOrder() <= 25)
                    ? String.valueOf((char) ('A' + oc.getLetterOrder()))
                    : String.valueOf(oc.getLetterOrder());
            String occupiedColor = oc.getColor() == null ? null : oc.getColor().name();
            tiles.add(new OfferTileView(
                    oc.getLetterOrder(), label, oc.getColor() == null, occupiedColor,
                    oc.getPicksFromUpper(), oc.getPicksFromLower(), oc.getFood()));
        }

        return new ReconnectViews(snapshots, upper, lower, turnOrder, tiles);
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
     * goes through {@link #handlePickCardByPosition}.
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
        eventSender.addEvent("event", "NEW_ROUND_READY");
        eventSender.sendAllEvents();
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
                eventSender.addEvent("event", "RESOLVING_ROUND_EVENTS");
                eventSender.sendAllEvents();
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
        eventSender.addEvent("event", "NEXT_ROUND_ACK_PENDING");
        eventSender.addEvent("pending", new java.util.ArrayList<>(pendingNextRoundAcks));
        eventSender.sendAllEvents();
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
        eventSender.addEvent("event", "BOARD_ROWS_UPDATED");
        eventSender.addEvent("upper", upper);
        eventSender.addEvent("lower", lower);
        eventSender.sendAllEvents();
    }

    // ── PlayerListener ─────────────────────────────────────────────────────

    @Override public void onCharacterCardAdded(Player player, CharacterCard card) {
        eventSender.addEvent("event", "CHARACTER_ADDED");
        eventSender.addEvent("recipient", player.getNickname());
        eventSender.addEvent("scope", "ROOM");
        eventSender.addEvent("card", card.getCharacterType().name());
        eventSender.addEvent("cardView", CardViewBuilder.fromCard(card));
        eventSender.addEvent("food", player.getFood());
        eventSender.sendAllEvents();
    }

    @Override public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) {
        eventSender.addEvent("event", "BUILDING_ADDED");
        eventSender.addEvent("recipient", player.getNickname());
        eventSender.addEvent("scope", "ROOM");
        eventSender.addEvent("card", card.getName().name());
        eventSender.addEvent("cardView", CardViewBuilder.fromCard(card));
        eventSender.addEvent("costPaid", actualCost);
        eventSender.addEvent("food", player.getFood());
        eventSender.sendAllEvents();
    }

    @Override public void onFoodChanged(Player player, int newFood) {
        eventSender.addEvent("event", "FOOD_CHANGED");
        eventSender.addEvent("recipient", player.getNickname());
        eventSender.addEvent("scope", "ROOM");
        eventSender.addEvent("food", newFood);
        eventSender.sendAllEvents();
    }

    @Override public void onPrestigeChanged(Player player, int newPrestige) {
        eventSender.addEvent("event", "PRESTIGE_CHANGED");
        eventSender.addEvent("recipient", player.getNickname());
        eventSender.addEvent("scope", "ROOM");
        eventSender.addEvent("prestige", newPrestige);
        eventSender.sendAllEvents();
    }

    @Override public void onEndGameBuildingEffectComputed(Player player, BuildingCard building,
                                                          int computedPrestige) {
        eventSender.addEvent("event", "ENDGAME_BUILDING_EFFECT");
        eventSender.addEvent("recipient", player.getNickname());
        eventSender.addEvent("scope", "ROOM");
        eventSender.addEvent("building", building.getName().name());
        eventSender.addEvent("computedPrestige", computedPrestige);
        eventSender.sendAllEvents();
    }

    // ── DashBoardListener — totem ──────────────────────────────────────────

    @Override public void onTotemPlaced(Player player, OfferCard offerCard) {
        eventSender.addEvent("event", "TOTEM_PLACED");
        eventSender.addEvent("nickname", player.getNickname());
        eventSender.addEvent("tileIndex", offerCard.getLetterOrder());
        eventSender.sendAllEvents();
    }

    @Override public void onTotemReturned(Player player, int positionInOrderTile, int foodBonus) {
        eventSender.addEvent("event", "TOTEM_RETURNED");
        eventSender.addEvent("nickname", player.getNickname());
        eventSender.addEvent("position", positionInOrderTile);
        eventSender.addEvent("foodBonus", foodBonus);
        eventSender.sendAllEvents();
    }

    @Override public void onLastPositionPenalty(Player player) {
        eventSender.addEvent("event", "LAST_POSITION_PENALTY");
        eventSender.addEvent("nickname", player.getNickname());
        eventSender.addEvent("prestige", player.getPrestige());
        eventSender.sendAllEvents();
    }

    // ── DashBoardListener — rows ───────────────────────────────────────────

    @Override public void onCardRemovedFromUpper(Card card) {
        eventSender.addEvent("event", "CARD_REMOVED_UPPER");
        eventSender.addEvent("card", card.getNormalName());
        eventSender.sendAllEvents();
    }

    @Override public void onCardRemovedFromLower(Card card) {
        eventSender.addEvent("event", "CARD_REMOVED_LOWER");
        eventSender.addEvent("card", card.getNormalName());
        eventSender.sendAllEvents();
    }

    @Override public void onUpperRowMovedToLower(List<Card> movedCards) {
        eventSender.addEvent("event", "UPPER_MOVED_TO_LOWER");
        eventSender.addEvent("count", movedCards.size());
        eventSender.sendAllEvents();
        // Bulk mutation: re-broadcast snapshot so pick-by-position resolves correctly.
        broadcastRowsSnapshot();
    }

    @Override public void onLowerRowDiscarded(List<Card> discardedCards) {
        eventSender.addEvent("event", "LOWER_DISCARDED");
        eventSender.addEvent("count", discardedCards.size());
        eventSender.sendAllEvents();
        broadcastRowsSnapshot();
    }

    @Override public void onUpperRowRefilled(List<Card> newCards) {
        eventSender.addEvent("event", "UPPER_REFILLED");
        eventSender.addEvent("count", newCards.size());
        eventSender.sendAllEvents();
        broadcastRowsSnapshot();
    }

    @Override public void onLowerRowRefilled(List<Card> newCards) {
        eventSender.addEvent("event", "LOWER_REFILLED");
        eventSender.addEvent("count", newCards.size());
        eventSender.sendAllEvents();
        broadcastRowsSnapshot();
    }

    @Override public void onRefreshPickableCard(Player player, int remainingUpperPicks, int remainingLowerPicks,
                                                List<Card> upperPickable, List<Card> lowerPickable) {
        List<CardView> upper = new ArrayList<>();
        List<CardView> lower = new ArrayList<>();
        for (Card c : upperPickable) upper.add(CardViewBuilder.fromCard(c));
        for (Card c : lowerPickable) lower.add(CardViewBuilder.fromCard(c));
        eventSender.addEvent("event", "PICKABLE_UPDATED");
        eventSender.addEvent("recipient", player.getNickname());
        eventSender.addEvent("remainingUpper", remainingUpperPicks);
        eventSender.addEvent("remainingLower", remainingLowerPicks);
        eventSender.addEvent("upper", upper);
        eventSender.addEvent("lower", lower);
        eventSender.sendAllEvents();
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
        eventSender.addEvent("event", "HUNT_RESOLVED");
        eventSender.addEvent("results", results);
        eventSender.sendAllEvents();
    }

    @Override public void onRitualResolved(List<Player> winners, List<Player> losers,
                                           int gainPrestige, int losePrestige) {
        List<String> win = new ArrayList<>(), lose = new ArrayList<>();
        for (Player p : winners) win.add(p.getNickname());
        for (Player p : losers)  lose.add(p.getNickname());
        eventSender.addEvent("event", "RITUAL_RESOLVED");
        eventSender.addEvent("winners", win);
        eventSender.addEvent("losers", lose);
        eventSender.addEvent("gainPrestige", gainPrestige);
        eventSender.addEvent("losePrestige", losePrestige);
        eventSender.sendAllEvents();
    }

    @Override public void onPaintingsResolved(Map<Player, Integer> prestigeChanged) {
        List<PaintingsChangeView> changes = new ArrayList<>();
        for (var entry : prestigeChanged.entrySet()) {
            changes.add(new PaintingsChangeView(
                    entry.getKey().getNickname(), entry.getValue()));
        }
        eventSender.addEvent("event", "PAINTINGS_RESOLVED");
        eventSender.addEvent("changes", changes);
        eventSender.sendAllEvents();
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
        eventSender.addEvent("event", "SUSTENTANCE_RESOLVED");
        eventSender.addEvent("results", results);
        eventSender.sendAllEvents();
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
        eventSender.addEvent("event", "NEW_ERA");
        eventSender.addEvent("era", newEra.name());
        eventSender.addEvent("newBuildings", names);
        eventSender.addEvent("discarded", discarded);
        eventSender.addEvent("movedToLower", movedToLower);
        eventSender.sendAllEvents();
    }

    @Override public void onGameEnded(Map<Player, Integer> finalScores) {
        // The authoritative GAME_ENDED event (with food + winners) is sent by
        // EndGameController.handle() after this callback returns. Latch the
        // end-of-game flag so a post-game disconnect can't auto-advance the
        // round flow and trigger a second EndGameController.handle().
        gameEnded = true;
    }
}