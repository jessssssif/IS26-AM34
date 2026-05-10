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
 * {@link EventHandler} (EventHandler.AddEvent → SendAllEvents →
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
 * {@code AddEvent(key, value)}, then calls {@code SendAllEvents()} to flush a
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
        dashboard.setListener(this);
        for (Player p : players) p.setListener(this);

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

    /**
     * Resolves the real {@link Card} reference from the dashboard rows before
     * delegating to the phase controller.* When the TCP handler sends only a {@code cardName}, it creates a
     * {@link it.polimi.ingsw.server.middleware.CardStub} carrying just the
     * name.  This method replaces the stub with the actual card in the row.
     */
    @Override
    public void handleCardPick(String nickname, Card card, boolean fromUpperRow) {
        Card resolved = resolveCard(card, fromUpperRow);
        roundController.handleCardPick(nickname, resolved, fromUpperRow);
    }

    @Override
    public void handleExtraCardPick(String nickname, Card card) {
        Card resolved = resolveCard(card, true);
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
        eventHandler.AddEvent("event", "MATCH_TERMINATED");
        eventHandler.AddEvent("reason", reason);
        eventHandler.SendAllEvents();
    }

    // ── Card / OfferCard resolution ────────────────────────────────────────

    /**
     * Returns the OfferCard from the OfferTrace that matches the given
     * {@code letterOrder}.  Falls back to {@code chosenOffer} if not found
     * (should not happen in normal play).
     */
    private OfferCard resolveOfferCard(OfferCard chosenOffer) {
        if (chosenOffer == null) return null;
        return dashboard.getOfferTrace().getOfferCards().stream()
                .filter(oc -> oc.getLetterOrder() == chosenOffer.getLetterOrder())
                .findFirst()
                .orElse(chosenOffer);
    }

    /**
     * Returns the Card from the dashboard rows that matches the given card.
     * Resolution strategy, in order of priority:
     * <ol>
     *   <li>{@link Card#getPickPosition()} &gt; 0 — use the position as the
     *       authoritative identifier on the row indicated by {@code fromUpperRow}.
     *       This is the primary path for TCP requests, where the wire payload
     *       carries the on-board position. Position is unique by construction;
     *       names collapse to the character type ("INVENTOR" for all three
     *       Inventor variants on a row), so name-only lookup would silently
     *       pick the wrong card.</li>
     *   <li>Identity equality — works for RMI / full-object serialisation
     *       where the same {@link Card} reference is round-tripped.</li>
     *   <li>Name-based fallback via {@link Card#toString()} — kept for tests
     *       that drive the controller directly with a stub built without a
     *       position, and for backward-compat with hypothetical legacy clients.</li>
     * </ol>
     * Returns the original {@code card} if no match is found, so the
     * downstream pickability check produces a {@code CardPickException}
     * with a useful message instead of a confusing NPE.
     */
    private Card resolveCard(Card card, boolean fromUpperRow) {
        if (card == null) return null;
        List<Card> primary   = fromUpperRow ? dashboard.getUpperRowTotal() : dashboard.getLowerRowTotal();
        List<Card> secondary = fromUpperRow ? dashboard.getLowerRowTotal() : dashboard.getUpperRowTotal();

        // Position-based resolution: authoritative when the request supplies it.
        int position = card.getPickPosition();
        if (position > 0 && position <= primary.size()) {
            Card byPosition = primary.get(position - 1);
            // Sanity check: if the wire-sent name matches what's at that
            // position, we're golden. If it doesn't, the player's view of
            // the row is out of sync with the server's — fall through to
            // identity/name match instead of returning the wrong card silently.
            String expected = card.toString();
            if (byPosition != null
                    && (expected == null || expected.equals(byPosition.toString()))) {
                return byPosition;
            }
        }

        // Identity match (RMI or full-object serialisation).
        for (Card c : primary)   if (c == card) return c;
        for (Card c : secondary) if (c == card) return c;

        // Name-based fallback for stubs without position: subclasses override
        // toString() to return their canonical name (characterType.name(),
        // BuildingName.name(), etc.). Cards sharing a name resolve to the
        // first match — caller is expected to disambiguate via position.
        String name = card.toString();
        if (name != null) {
            for (Card c : primary)   if (name.equals(c.toString())) return c;
            for (Card c : secondary) if (name.equals(c.toString())) return c;
        }

        // Return original if no match — CardPickException will follow.
        return card;
    }

    // ── Internal callbacks ─────────────────────────────────────────────────

    private void onGameStarted() {
        // Turn order is already set and first-player notification sent
        // by GameStartController.placeTotemRandomly().
    }

    private void onNewRoundReady() {
        eventHandler.AddEvent("event", "NEW_ROUND_READY");
        eventHandler.SendAllEvents();

        List<Player> order = dashboard.getPlayersInTurnOrder(players);
        if (!order.isEmpty()) {
            Player first = order.get(0);
            broadcastOfferTilesAvailable(first.getNickname());
            broadcastRowsSnapshot();
            eventHandler.AddEvent("event",     "PLACE_YOUR_TOTEM");
            eventHandler.AddEvent("recipient", first.getNickname());
            eventHandler.AddEvent("scope",     "ROOM");
            eventHandler.AddEvent("food",      first.getFood());
            eventHandler.AddEvent("prestige",  first.getPrestige());
            eventHandler.SendAllEvents();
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
        eventHandler.AddEvent("event",     "OFFER_TILES_AVAILABLE");
        eventHandler.AddEvent("recipient", recipientNickname);
        eventHandler.AddEvent("tiles",     tiles);
        eventHandler.SendAllEvents();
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
        eventHandler.AddEvent("event", "BOARD_ROWS_UPDATED");
        eventHandler.AddEvent("upper", upper);
        eventHandler.AddEvent("lower", lower);
        eventHandler.SendAllEvents();
    }

    // ── PlayerListener ─────────────────────────────────────────────────────

    @Override public void onCharacterCardAdded(Player player, CharacterCard card) {
        eventHandler.AddEvent("event",     "CHARACTER_ADDED");
        eventHandler.AddEvent("recipient", player.getNickname());
        eventHandler.AddEvent("scope",     "ROOM");
        eventHandler.AddEvent("card",      card.getCharacterType().name());
        eventHandler.AddEvent("cardView",  CardViewBuilder.fromCard(card));
        eventHandler.AddEvent("food",      player.getFood());
        eventHandler.SendAllEvents();
    }

    @Override public void onBuildingCardAdded(Player player, BuildingCard card, int actualCost) {
        eventHandler.AddEvent("event",     "BUILDING_ADDED");
        eventHandler.AddEvent("recipient", player.getNickname());
        eventHandler.AddEvent("scope",     "ROOM");
        eventHandler.AddEvent("card",      card.getName().name());
        eventHandler.AddEvent("cardView",  CardViewBuilder.fromCard(card));
        eventHandler.AddEvent("costPaid",  actualCost);
        eventHandler.AddEvent("food",      player.getFood());
        eventHandler.SendAllEvents();
    }

    @Override public void onFoodChanged(Player player, int newFood) {
        eventHandler.AddEvent("event",     "FOOD_CHANGED");
        eventHandler.AddEvent("recipient", player.getNickname());
        eventHandler.AddEvent("scope",     "ROOM");
        eventHandler.AddEvent("food",      newFood);
        eventHandler.SendAllEvents();
    }

    @Override public void onPrestigeChanged(Player player, int newPrestige) {
        eventHandler.AddEvent("event",     "PRESTIGE_CHANGED");
        eventHandler.AddEvent("recipient", player.getNickname());
        eventHandler.AddEvent("scope",     "ROOM");
        eventHandler.AddEvent("prestige",  newPrestige);
        eventHandler.SendAllEvents();
    }

    @Override public void onEndGameBuildingEffectComputed(Player player, BuildingCard building,
                                                          int computedPrestige) {
        eventHandler.AddEvent("event",            "ENDGAME_BUILDING_EFFECT");
        eventHandler.AddEvent("recipient",        player.getNickname());
        eventHandler.AddEvent("scope",     "ROOM");
        eventHandler.AddEvent("building",         building.getName().name());
        eventHandler.AddEvent("computedPrestige", computedPrestige);
        eventHandler.SendAllEvents();
    }

    // ── DashBoardListener — totem ──────────────────────────────────────────

    @Override public void onTotemPlaced(Player player, OfferCard offerCard) {
        eventHandler.AddEvent("event",     "TOTEM_PLACED");
        eventHandler.AddEvent("nickname",  player.getNickname());
        eventHandler.AddEvent("tileIndex", offerCard.getLetterOrder());
        eventHandler.SendAllEvents();
    }

    @Override public void onTotemReturned(Player player, int positionInOrderTile, int foodBonus) {
        eventHandler.AddEvent("event",     "TOTEM_RETURNED");
        eventHandler.AddEvent("nickname",  player.getNickname());
        eventHandler.AddEvent("position",  positionInOrderTile);
        eventHandler.AddEvent("foodBonus", foodBonus);
        eventHandler.SendAllEvents();
    }

    @Override public void onLastPositionPenalty(Player player) {
        eventHandler.AddEvent("event",    "LAST_POSITION_PENALTY");
        eventHandler.AddEvent("nickname", player.getNickname());
        eventHandler.AddEvent("prestige", player.getPrestige());
        eventHandler.SendAllEvents();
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
        eventHandler.AddEvent("event", "CARD_REMOVED_UPPER");
        eventHandler.AddEvent("card",  card.toString());
        eventHandler.SendAllEvents();
    }

    @Override public void onCardRemovedFromLower(Card card) {
        eventHandler.AddEvent("event", "CARD_REMOVED_LOWER");
        eventHandler.AddEvent("card",  card.toString());
        eventHandler.SendAllEvents();
    }

    @Override public void onUpperRowMovedToLower(List<Card> movedCards) {
        eventHandler.AddEvent("event", "UPPER_MOVED_TO_LOWER");
        eventHandler.AddEvent("count", movedCards.size());
        eventHandler.SendAllEvents();
    }

    @Override public void onLowerRowDiscarded(List<Card> discardedCards) {
        eventHandler.AddEvent("event", "LOWER_DISCARDED");
        eventHandler.AddEvent("count", discardedCards.size());
        eventHandler.SendAllEvents();
    }

    @Override public void onUpperRowRefilled(List<Card> newCards) {
        eventHandler.AddEvent("event", "UPPER_REFILLED");
        eventHandler.AddEvent("count", newCards.size());
        eventHandler.SendAllEvents();
    }

    @Override public void onLowerRowRefilled(List<Card> newCards) {
        eventHandler.AddEvent("event", "LOWER_REFILLED");
        eventHandler.AddEvent("count", newCards.size());
        eventHandler.SendAllEvents();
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
        eventHandler.AddEvent("event",     "PICKABLE_UPDATED");
        eventHandler.AddEvent("recipient", player.getNickname());
        eventHandler.AddEvent("upper",     upper);
        eventHandler.AddEvent("lower",     lower);
        eventHandler.SendAllEvents();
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
        eventHandler.AddEvent("event",   "HUNT_RESOLVED");
        eventHandler.AddEvent("results", results);
        eventHandler.SendAllEvents();
    }

    @Override public void onRitualResolved(List<Player> winners, List<Player> losers,
                                           int gainPrestige, int losePrestige) {
        List<String> win = new ArrayList<>(), lose = new ArrayList<>();
        for (Player p : winners) win.add(p.getNickname());
        for (Player p : losers)  lose.add(p.getNickname());
        eventHandler.AddEvent("event",        "RITUAL_RESOLVED");
        eventHandler.AddEvent("winners",      win);
        eventHandler.AddEvent("losers",       lose);
        eventHandler.AddEvent("gainPrestige", gainPrestige);
        eventHandler.AddEvent("losePrestige", losePrestige);
        eventHandler.SendAllEvents();
    }

    @Override public void onPaintingsResolved(Map<Player, Integer> prestigeChanged) {
        List<PaintingsChangeView> changes = new ArrayList<>();
        for (var entry : prestigeChanged.entrySet()) {
            changes.add(new PaintingsChangeView(
                    entry.getKey().getNickname(), entry.getValue()));
        }
        eventHandler.AddEvent("event",   "PAINTINGS_RESOLVED");
        eventHandler.AddEvent("changes", changes);
        eventHandler.SendAllEvents();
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
        eventHandler.AddEvent("event",   "SUSTENTANCE_RESOLVED");
        eventHandler.AddEvent("results", results);
        eventHandler.SendAllEvents();
    }

    @Override public void onNewEraStarted(Era newEra, List<BuildingCard> newEraBuildings) {
        List<String> names = new ArrayList<>();
        for (BuildingCard b : newEraBuildings) names.add(b.getName().name());
        eventHandler.AddEvent("event",        "NEW_ERA");
        eventHandler.AddEvent("era",          newEra.name());
        eventHandler.AddEvent("newBuildings", names);
        eventHandler.SendAllEvents();
    }

    @Override public void onGameEnded(Map<Player, Integer> finalScores) {
        // The authoritative GAME_ENDED event (with food + winners) is sent by
        // EndGameController.handle() after this callback returns. Nothing to do here.
    }
}
