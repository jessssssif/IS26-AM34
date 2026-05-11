package it.polimi.ingsw.game.controller;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.controller.phases.*;
import it.polimi.ingsw.server.db.GameResultRepository;
import it.polimi.ingsw.server.db.NoOpGameResultRepository;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.BuildingCard;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.cards.CharacterCard;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;
import it.polimi.ingsw.game.model.enums.Color;
import it.polimi.ingsw.game.model.enums.Era;
import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.controller.listener.PlayerListener;
import it.polimi.ingsw.shared.match.ServerControllerApi;
import it.polimi.ingsw.game.model.dashboard.OfferTrace;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.CardViewBuilder;
import it.polimi.ingsw.shared.match.view.HuntResultView;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.PaintingsChangeView;
import it.polimi.ingsw.shared.match.view.SustentanceResultView;

import java.util.*;

/**
 * Central coordinator for the MESOS game.
 * <h3>Full game flow</h3>
 * <pre>
 * PreparationController   (build dashboard, deal rows, create players)
 *      ↓
 * GameStartController     (clients choose colour concurrently)
 *      ↓ (all colours chosen, random turn order set)
 *
 * ──── ROUND LOOP ────────────────────────────────────────────────────────────
 * Phase 1 – Placement (turn-tile order, top → bottom)
 * Phase 2 – Actions   (offer-track order, left → right)
 * ExtraTurn check     (after all totems returned, before end-of-round events)
 * EventStartController  (resolve lower row events; Sustentance last)
 * ChangeDashboardController (refresh rows, era check, deck-empty check)
 *      ↓ deck empty AFTER full round
 * EndGameController    (final events + scoring + winner)
 * </pre>
 *
 * <h3>End-game timing</h3>
 * The game ends when {@link ChangeDashboardController} detects that the tribal
 * deck is empty <em>after</em> attempting to refill the upper row for the next
 * round.  This check happens after all players have completed their turns and
 * all events have been resolved, so the current round is always played in full.
 * This matches the rulebook: "the game ends when the tribal deck is exhausted
 * and it is no longer possible to replenish the card rows."
 * <h3>Exception handling</h3>
 * In-game commands ({@code handleCardPick}, etc.) catch every expected
 * exception internally and report errors to the client via the
 * {@link EventHandler} (EventHandler.addEvent → sendAllEvents →
 * GameEventBroadcaster → MatchEventBroadcaster → pushEvent).
 * Nothing is propagated to the network layer.
 * Unexpected exceptions in the TCP read loop are caught by
 * {@link it.polimi.ingsw.server.transport.tcp.TcpClientSession}, which
 * sends an ERROR event and keeps the session alive.
 * <h3>OfferCard / Card resolution</h3>
 * The TCP client sends only an index (tileIndex) or a name (cardName) to keep
 * payloads small.  The handler creates a lightweight stub carrying just that
 * identity value.  {@link #handleTotemPlacement} and {@link #handleCardPick}
 * resolve the real object reference from the dashboard before delegating to
 * the phase controller.  This is required because {@link Dashboard} tracks
 * totems by reference, not by value.
 * <h3>EventHandler output</h3>
 * Every state change is funnelled through {@link EventHandler}:
 * the listener callback builds the event field-by-field with
 * {@code addEvent(key, value)}, then calls {@code sendAllEvents()} to flush a
 * single serialised JSON object to the transport layer.
 */
public class GameStateController implements ServerControllerApi, DashBoardListener, PlayerListener {

    private final List<Player> players;
    private final Dashboard    dashboard;
    private final EventHandler eventHandler;

    private final GameStartController        gameStartController;
    private final RoundController            roundController;

    // ── Constructors ───────────────────────────────────────────────────────

    /** Creates a controller with the default {@link EventHandlerImpl}. */
    public GameStateController(List<Player> players, Dashboard dashboard) {
        this(players, dashboard, new EventHandlerImpl(), new NoOpGameResultRepository());
    }

    /** Convenience constructor for runs without database persistence. */
    public GameStateController(List<Player> players, Dashboard dashboard,
                               EventHandler eventHandler) {
        this(players, dashboard, eventHandler, new NoOpGameResultRepository());
    }

    /**
     * Full constructor. Pass a custom {@link EventHandler} to wire the game
     * to a real network transport and a {@link GameResultRepository} to persist results.
     */
    public GameStateController(List<Player> players, Dashboard dashboard,
                               EventHandler eventHandler,
                               GameResultRepository resultRepository) {
        this.players      = players;
        this.dashboard    = dashboard;
        this.eventHandler = eventHandler;

        // Wire listeners before constructing phase controllers so any
        // mutation during setup is correctly observed.
        dashboard.addListener(this);
        for (Player p : players) p.addListener(this);

        EndGameController endGameCtrl = new EndGameController(
                players, dashboard, this, eventHandler, resultRepository);

        ChangeDashboardController dashboardRefresh = new ChangeDashboardController(
                players, dashboard,
                this::onNewRoundReady,
                endGameCtrl::handle,
                eventHandler);

        EventStartController eventStartCtrl = new EventStartController(
                players, dashboard, null, dashboardRefresh, eventHandler);

        this.roundController = new RoundController(
                players, dashboard, eventStartCtrl::handle, eventHandler);

        // Break circular dependency: EventStartController ↔ RoundController.
        eventStartCtrl.setRoundController(roundController);

        this.gameStartController = new GameStartController(
                players, dashboard, this::onGameStarted, eventHandler);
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
        List<Card> primary   = fromUpperRow ? dashboard.getUpperRowTotal() : dashboard.getLowerRowTotal();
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

        List<Player> order = dashboard.getPlayersInTurnOrder(players);
        if (!order.isEmpty()) {
            Player first = order.get(0);
            broadcastOfferTilesAvailable(first.getNickname());
            broadcastRowsSnapshot();
            eventHandler.addEvent("event",     "PLACE_YOUR_TOTEM");
            eventHandler.addEvent("recipient", first.getNickname());
            eventHandler.addEvent("scope",     "ROOM");
            eventHandler.addEvent("food",      first.getFood());
            eventHandler.addEvent("prestige",  first.getPrestige());
            eventHandler.sendAllEvents();
        }
    }

    /**
     * Emits the {@code OFFER_TILES_AVAILABLE} event with a fresh
     * snapshot of every offer tile (free or occupied) so the
     * recipient client can render its placement options.
     */
    private void broadcastOfferTilesAvailable(String recipientNickname) {
        List<OfferTileView> tiles = new ArrayList<>();
        OfferTrace trace =
                dashboard == null ? null : dashboard.getOfferTrace();
        if (trace != null) {
            for (OfferCard oc : trace.getOfferCards()) {
                String label = oc.getLetterOrder() >= 0 && oc.getLetterOrder() <= 25
                        ? String.valueOf((char) ('A' + oc.getLetterOrder()))
                        : String.valueOf(oc.getLetterOrder());
                String occupiedColor = oc.getColor() == null ? null : oc.getColor().name();
                boolean free = oc.getColor() == null;
                tiles.add(new OfferTileView(
                        oc.getLetterOrder(), label, free, occupiedColor,
                        oc.getPicksFromUpper(), oc.getPicksFromLower(), oc.getFood()));
            }
        }
        eventHandler.addEvent("event",     "OFFER_TILES_AVAILABLE");
        eventHandler.addEvent("recipient", recipientNickname);
        eventHandler.addEvent("tiles",     tiles);
        eventHandler.sendAllEvents();
    }

    /**
     * Emits a {@code BOARD_ROWS_UPDATED} event carrying the full
     * visible content of upper and lower rows — every card on the
     * physical board, including events (never pickable) and
     * unaffordable buildings. The client uses this to render the
     * board exactly as it would look on the tabletop, while still
     * validating pick attempts against the filtered
     * {@code PICKABLE_UPDATED} event. Broadcast to the whole room:
     * every player sees the same board.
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
        eventHandler.addEvent("event",     "CHARACTER_ADDED");
        eventHandler.addEvent("recipient", player.getNickname());
        eventHandler.addEvent("scope",     "ROOM");
        eventHandler.addEvent("card",      card.getCharacterType().name());
        eventHandler.addEvent("cardView",  CardViewBuilder.fromCard(card));
        eventHandler.addEvent("food",      player.getFood());
        eventHandler.sendAllEvents();
    }

    @Override public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) {
        eventHandler.addEvent("event",     "BUILDING_ADDED");
        eventHandler.addEvent("recipient", player.getNickname());
        eventHandler.addEvent("scope",     "ROOM");
        eventHandler.addEvent("card",      card.getName().name());
        eventHandler.addEvent("cardView",  CardViewBuilder.fromCard(card));
        eventHandler.addEvent("costPaid",  actualCost);
        eventHandler.addEvent("food",      player.getFood());
        eventHandler.sendAllEvents();
    }

    @Override public void onFoodChanged(Player player, int newFood) {
        eventHandler.addEvent("event",     "FOOD_CHANGED");
        eventHandler.addEvent("recipient", player.getNickname());
        eventHandler.addEvent("scope",     "ROOM");
        eventHandler.addEvent("food",      newFood);
        eventHandler.sendAllEvents();
    }

    @Override public void onPrestigeChanged(Player player, int newPrestige) {
        eventHandler.addEvent("event",     "PRESTIGE_CHANGED");
        eventHandler.addEvent("recipient", player.getNickname());
        eventHandler.addEvent("scope",     "ROOM");
        eventHandler.addEvent("prestige",  newPrestige);
        eventHandler.sendAllEvents();
    }

    @Override public void onEndGameBuildingEffectComputed(Player player, BuildingCard building,
                                                          int computedPrestige) {
        eventHandler.addEvent("event",            "ENDGAME_BUILDING_EFFECT");
        eventHandler.addEvent("recipient",        player.getNickname());
        eventHandler.addEvent("scope",     "ROOM");
        eventHandler.addEvent("building",         building.getName().name());
        eventHandler.addEvent("computedPrestige", computedPrestige);
        eventHandler.sendAllEvents();
    }

    // ── DashBoardListener — totem ──────────────────────────────────────────

    @Override public void onTotemPlaced(Player player, OfferCard offerCard) {
        eventHandler.addEvent("event",     "TOTEM_PLACED");
        eventHandler.addEvent("nickname",  player.getNickname());
        eventHandler.addEvent("tileIndex", offerCard.getLetterOrder());
        eventHandler.sendAllEvents();
    }

    @Override public void onTotemReturned(Player player, int positionInOrderTile, int foodBonus) {
        eventHandler.addEvent("event",     "TOTEM_RETURNED");
        eventHandler.addEvent("nickname",  player.getNickname());
        eventHandler.addEvent("position",  positionInOrderTile);
        eventHandler.addEvent("foodBonus", foodBonus);
        eventHandler.sendAllEvents();
    }

    @Override public void onLastPositionPenalty(Player player) {
        eventHandler.addEvent("event",    "LAST_POSITION_PENALTY");
        eventHandler.addEvent("nickname", player.getNickname());
        eventHandler.addEvent("prestige", player.getPrestige());
        eventHandler.sendAllEvents();
    }

    // ── DashBoardListener — rows ───────────────────────────────────────────
    //
    // The delta events below (CARD_REMOVED, UPPER_MOVED_TO_LOWER,
    // LOWER_DISCARDED, *_REFILLED) are sufficient for the client to
    // keep its row state in sync incrementally. The full-snapshot
    // event {@code BOARD_ROWS_UPDATED} is reserved for phase
    // boundaries (preparation, totem placement, round transitions),
    // not for every single mutation — that would be redundant
    // chatter on the wire.

    @Override public void onCardRemovedFromUpper(Card card) {
        eventHandler.addEvent("event", "CARD_REMOVED_UPPER");
        eventHandler.addEvent("card",  card.getNormalName());
        eventHandler.sendAllEvents();
    }

    @Override public void onCardRemovedFromLower(Card card) {
        eventHandler.addEvent("event", "CARD_REMOVED_LOWER");
        eventHandler.addEvent("card",  card.getNormalName());
        eventHandler.sendAllEvents();
    }

    @Override public void onUpperRowMovedToLower(List<Card> movedCards) {
        eventHandler.addEvent("event", "UPPER_MOVED_TO_LOWER");
        eventHandler.addEvent("count", movedCards.size());
        eventHandler.sendAllEvents();
        // The bulk move mutated both rows: re-broadcast the snapshot so
        // every client refreshes upperDisplay/lowerDisplay. Otherwise
        // pick-by-position would resolve against a stale display.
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

    @Override public void onRefreshPickableCard(Player player, List<Card> upperPickable, List<Card> lowerPickable) {
        // Wrap each card as a CardView so the client can render it
        // with kind, era and per-kind extras (meal, stars, discount,
        // icon, cost, ...). The previous String-only path lost all
        // that detail.
        List<CardView> upper = new ArrayList<>();
        List<CardView> lower = new ArrayList<>();
        for (Card c : upperPickable) upper.add(CardViewBuilder.fromCard(c));
        for (Card c : lowerPickable) lower.add(CardViewBuilder.fromCard(c));
        eventHandler.addEvent("event",     "PICKABLE_UPDATED");
        eventHandler.addEvent("recipient", player.getNickname());
        eventHandler.addEvent("upper",     upper);
        eventHandler.addEvent("lower",     lower);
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
        eventHandler.addEvent("event",   "HUNT_RESOLVED");
        eventHandler.addEvent("results", results);
        eventHandler.sendAllEvents();
    }

    @Override public void onRitualResolved(List<Player> winners, List<Player> losers,
                                           int gainPrestige, int losePrestige) {
        List<String> win = new ArrayList<>(), lose = new ArrayList<>();
        for (Player p : winners) win.add(p.getNickname());
        for (Player p : losers)  lose.add(p.getNickname());
        eventHandler.addEvent("event",        "RITUAL_RESOLVED");
        eventHandler.addEvent("winners",      win);
        eventHandler.addEvent("losers",       lose);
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
        eventHandler.addEvent("event",   "PAINTINGS_RESOLVED");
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
        eventHandler.addEvent("event",   "SUSTENTANCE_RESOLVED");
        eventHandler.addEvent("results", results);
        eventHandler.sendAllEvents();
    }

    @Override public void onNewEraStarted(Era newEra, List<BuildingCard> newEraBuildings) {
        List<String> names = new ArrayList<>();
        for (BuildingCard b : newEraBuildings) names.add(b.getName().name());
        // Era transitions also shuffle the building rows: the lower-row
        // buildings the players didn't buy in time are DISCARDED, and
        // the upper-row buildings of the previous era SLIDE DOWN to the
        // lower row (now at "discount cost"). Surface those two lists
        // so the client can show players exactly what just happened on
        // the board.
        List<String> discarded = new ArrayList<>();
        for (BuildingCard b : dashboard.getLastDiscardedBuildings()) {
            discarded.add(b.getName().name());
        }
        List<String> movedToLower = new ArrayList<>();
        for (BuildingCard b : dashboard.getLastMovedToLowerBuildings()) {
            movedToLower.add(b.getName().name());
        }
        eventHandler.addEvent("event",         "NEW_ERA");
        eventHandler.addEvent("era",           newEra.name());
        eventHandler.addEvent("newBuildings",  names);
        eventHandler.addEvent("discarded",     discarded);
        eventHandler.addEvent("movedToLower",  movedToLower);
        eventHandler.sendAllEvents();
    }

    @Override public void onGameEnded(Map<Player, Integer> finalScores) {
        // The authoritative GAME_ENDED event (with food + winners) is sent by
        // EndGameController.handle() after this callback returns. Nothing to do here.
    }
}