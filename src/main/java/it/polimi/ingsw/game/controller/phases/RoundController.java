package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.utility.exceptions.CardPickException;

import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.cards.Card;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.game.model.dashboard.OfferCard;

import java.util.List;
import java.util.logging.Logger;
import it.polimi.ingsw.game.model.dashboard.OfferTrace;
import it.polimi.ingsw.shared.match.view.CardView;
import it.polimi.ingsw.shared.match.view.CardViewBuilder;
import it.polimi.ingsw.shared.match.view.OfferTileView;
import it.polimi.ingsw.shared.match.view.TurnOrderEntryView;

import java.util.ArrayList;

/**
 * Manages the action phase of a round: cycles through all players
 * in offer-track order (left to right) and delegates each turn
 * to {@link PlayerController}.
 * When all players have completed their turn, ExtraTurn buildings are resolved
 * (per rulebook: after all totems returned, before end-of-round events), then
 * the {@code onRoundEnded} callback is triggered.
 */
public class RoundController {

    private static final Logger LOGGER = Logger.getLogger(RoundController.class.getName());

    private final List<Player> players;
    private final Dashboard dashboard;
    private final PlayerController playerTurn;
    private final PhaseCallback onRoundEnded;
    private final EventHandler eventHandler;

    private Player extraTurnPlayer = null;

    // ── Phase tracking ────────────────────────────────────────────────────

    /** Counts how many players have completed Phase 1 (totem placement). */
    private int placementsThisRound = 0;

    /** Counts how many players have completed Phase 2 (action + return). */
    private int actionsResolvedThisRound = 0;

    private int currentPlayerUpperPicks = 0;
    private int currentPlayerLowerPicks = 0;

    /** Fixed left-to-right offer-track order captured at Phase-2 start. */
    private List<Player> actionOrder = List.of();

    // ── Constructors ──────────────────────────────────────────────────────

    /** Convenience constructor that wires a default {@link EventHandlerImpl}. */
    public RoundController(List<Player> players,
                           Dashboard dashboard,
                           PhaseCallback onRoundEnded) {
        this(players, dashboard, onRoundEnded, new EventHandlerImpl());
    }

    public RoundController(List<Player> players,
                           Dashboard dashboard,
                           PhaseCallback onRoundEnded,
                           EventHandler eventHandler) {
        this.players      = players;
        this.dashboard    = dashboard;
        this.onRoundEnded = onRoundEnded;
        this.eventHandler = eventHandler;
        this.playerTurn   = new PlayerController(dashboard);
    }

    // ── Public entry points ───────────────────────────────────────────────

    /**
     * Notifies a player that they have an extra pick (ExtraTurn building).
     * Called by {@link it.polimi.ingsw.game.model.cards.buildings.ExtraTurn}.
     */
    public void startExtraTurnAction(Player player) {
        extraTurnPlayer = player;
        eventHandler.addEvent("event",     "EXTRA_TURN_ACTION");
        eventHandler.addEvent("recipient", player.getNickname());
        eventHandler.addEvent("scope",     "ROOM");
        eventHandler.sendAllEvents();

        // Refresh: extra turn grants 1 upper pick from the upper row.
        dashboard.refreshPickableCards(player, 1, 0);
    }

    /** Called by client when they pick the card for the extra turn. */
    public void handleExtraCardPick(String nickname, Card card) {
        if (extraTurnPlayer == null || !extraTurnPlayer.getNickname().equals(nickname)) {
            sendError(nickname, "Not your extra turn.");
            return;
        }
        try {
            playerTurn.pickCard(extraTurnPlayer, card, true);  // always upper row
            extraTurnPlayer = null;
            onRoundEnded.execute();
        } catch (CardPickException e) {
            sendError(nickname, e.getMessage());
        }
    }

    /** Called by client when they skip the optional extra turn. */
    public void handleExtraTurnSkip(String nickname) {
        if (extraTurnPlayer == null || !extraTurnPlayer.getNickname().equals(nickname)) {
            sendError(nickname, "Not your extra turn.");
            return;
        }
        extraTurnPlayer = null;
        eventHandler.addEvent("event",     "EXTRA_TURN_SKIPPED");
        eventHandler.addEvent("recipient", nickname);
        eventHandler.addEvent("scope",     "ROOM");
        eventHandler.sendAllEvents();
        onRoundEnded.execute();
    }

    /**
     * Phase 1: handles totem placement.
     * Order: leaderboard (top → bottom).
     */
    public void handleTotemPlacement(String nickname, OfferCard chosenOffer) {
        Player player = findByNickname(nickname);
        if (player == null) { sendError(nickname, "Unknown player."); return; }

        if (!isCurrentPlacementPlayer(player)) {
            sendError(nickname, "Not your turn to place — wait for your turn order slot.");
            return;
        }

        playerTurn.placeTotem(player, chosenOffer);
        placementsThisRound++;

        // {@code TOTEM_PLACED} is emitted by the model listener
        // ({@code GameStateController.onTotemPlaced}) — emitting it
        // again here would double-print to every client.

        if (placementsThisRound < players.size()) {
            // Prompt the next player in leaderboard order
            List<Player> order = dashboard.getPlayersInTurnOrder(players);
            if (!order.isEmpty()) {
                Player next = order.get(0);
                broadcastOfferTilesAvailable(next.getNickname());
                broadcastRowsSnapshot();
                eventHandler.addEvent("event",     "PLACE_YOUR_TOTEM");
                eventHandler.addEvent("recipient", next.getNickname());
                eventHandler.addEvent("scope",     "ROOM");
                eventHandler.addEvent("food",  next.getFood());
                eventHandler.addEvent("prestige",  next.getPrestige());
                eventHandler.sendAllEvents();
            }
        } else {
            startPhase2();
        }
    }

    /**
     * Builds and broadcasts the {@code OFFER_TILES_AVAILABLE} event,
     * carrying a snapshot of every offer tile (free or occupied) so the
     * recipient client can render its placement options. Sent right
     * before {@code PLACE_YOUR_TOTEM}.
     */
    private void broadcastOfferTilesAvailable(String recipientNickname) {
        List<OfferTileView> tiles =
                new ArrayList<>();
        OfferTrace trace =
                dashboard == null ? null : dashboard.getOfferTrace();
        if (trace != null) {
            for (OfferCard oc : trace.getOfferCards()) {
                String label = letterLabelFor(oc.getLetterOrder());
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
     * Emits a {@code BOARD_ROWS_UPDATED} event with the full visible
     * row contents — broadcast to the whole room so every player can
     * render the board, with events visible (never pickable) and
     * unaffordable buildings visible. Pick legality is enforced via
     * {@code PICKABLE_UPDATED}, which carries the filtered subset.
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

    private static String letterLabelFor(int letterOrder) {
        if (letterOrder >= 0 && letterOrder <= 25) {
            return String.valueOf((char) ('A' + letterOrder));
        }
        return String.valueOf(letterOrder);
    }

    /**
     * Phase 2: handles a card pick.
     * Order: offer-track order (left → right).
     * Enforces pick limits per tile.
     */
    public void handleCardPick(String nickname, Card card, boolean fromUpperRow) {
        Player player = findByNickname(nickname);
        if (player == null) { sendError(nickname, "Unknown player."); return; }

        if (card == null) {
            sendError(nickname, "No card selected.");
            return;
        }
        LOGGER.info(() -> "[RoundController] handleCardPick: " + nickname
                + " " + card + " from " + (fromUpperRow ? "upper" : "lower"));

        if (isNotCurrentActionPlayer(player)) {
            sendError(nickname, "Not your turn to pick cards.");
            return;
        }

        OfferCard tile = dashboard.getOfferCardForPlayer(player);
        if (tile == null) {
            sendError(nickname, "You have not placed your totem yet.");
            return;
        }

        if (fromUpperRow && currentPlayerUpperPicks >= tile.getPicksFromUpper()) {
            sendError(nickname, "You have already picked the maximum "
                    + tile.getPicksFromUpper() + " card(s) from the upper row.");
            return;
        }
        if (!fromUpperRow && currentPlayerLowerPicks >= tile.getPicksFromLower()) {
            sendError(nickname, "You have already picked the maximum "
                    + tile.getPicksFromLower() + " card(s) from the lower row.");
            return;
        }
        if (fromUpperRow && !dashboard.getUpperRowTotal().contains(card)) {
            sendError(nickname, "Selected card is not available in the upper row.");
            return;
        }
        if (!fromUpperRow && !dashboard.getLowerRowTotal().contains(card)) {
            sendError(nickname, "Selected card is not available in the lower row.");
            return;
        }

        try {
            playerTurn.pickCard(player, card, fromUpperRow);

            if (fromUpperRow) currentPlayerUpperPicks++;
            else              currentPlayerLowerPicks++;

            // {@code card.getNormalName()} returns the specific identity
            // ("CONSTRUCTOR", "HUNT", "WALL"). The {@code cardView}
            // payload carries the full {@link CardView} so the client
            // can render kind / era / per-kind extras inline.
            eventHandler.addEvent("event",     "CARD_PICKED");
            eventHandler.addEvent("recipient", nickname);
            eventHandler.addEvent("scope",     "ROOM");
            eventHandler.addEvent("card",      card.getNormalName());
            eventHandler.addEvent("cardView",  CardViewBuilder.fromCard(card));
            eventHandler.addEvent("food",      player.getFood());
            eventHandler.addEvent("prestige",  player.getPrestige());
            eventHandler.sendAllEvents();

            // Refresh pickability: a pick was consumed (remaining count changed)
            // or food changed (buying a building may make others unaffordable).
            OfferCard tile2 = dashboard.getOfferCardForPlayer(player);
            if (tile2 != null) {
                int remainingUpper = tile2.getPicksFromUpper() - currentPlayerUpperPicks;
                int remainingLower = tile2.getPicksFromLower() - currentPlayerLowerPicks;
                dashboard.refreshPickableCards(player, remainingUpper, remainingLower);
            }

            // Auto-end the turn when the player has no more legal
            // moves. The rulebook (p.4) makes Character picks
            // mandatory — Buildings are always optional. So the turn
            // is over as soon as both rows have either run out of
            // picks on the tile, or have no remaining mandatory
            // characters within reach.
            if (shouldAutoEndTurn(tile2, player)) {
                handleTurnEnd(nickname);
            }

        } catch (CardPickException e) {
            sendError(nickname, e.getMessage());
        }
    }

    /**
     * True when the active player has no more legal moves on their
     * current tile and the turn should end automatically.
     *
     * <p>The rule is:
     * <ul>
     *   <li>Character picks are <strong>mandatory</strong> if any
     *       character is reachable in a row with picks remaining;</li>
     *   <li>Building picks are <strong>always optional</strong>;</li>
     *   <li>Event cards are <strong>never pickable</strong>.</li>
     * </ul>
     * Auto-end fires when no row has both (a) picks remaining on the
     * tile and (b) anything pickable by this player. "Pickable" is
     * asked of the {@link Card} itself via {@link Card#isPickable(Player)}:
     * characters always pickable, buildings pickable iff affordable,
     * events never pickable.
     *
     * <p>Note: this does NOT affect the {@code ExtraTurn} building.
     * That building grants an additional pick after all action turns
     * have finished — it lives in a separate phase driven by
     * {@link #startExtraTurnAction}, not in this method.
     */
    private boolean shouldAutoEndTurn(OfferCard tile, Player player) {
        if (tile == null || dashboard == null) return false;
        int remainingUpper = tile.getPicksFromUpper() - currentPlayerUpperPicks;
        int remainingLower = tile.getPicksFromLower() - currentPlayerLowerPicks;
        // {@code getUpperRowTotal} / {@code getLowerRowTotal} may
        // return null in test setups with stubbed dashboards — fall
        // back to "no pickable card" rather than NPE.
        List<Card> upperRow = dashboard.getUpperRowTotal();
        List<Card> lowerRow = dashboard.getLowerRowTotal();
        boolean upperHasPickable = remainingUpper > 0
                && upperRow != null
                && upperRow.stream().anyMatch(c -> c != null && c.isPickable(player));
        boolean lowerHasPickable = remainingLower > 0
                && lowerRow != null
                && lowerRow.stream().anyMatch(c -> c != null && c.isPickable(player));
        return !upperHasPickable && !lowerHasPickable;
    }

    /**
     * Phase 2: signals end of this player's action turn.
     * Returns the totem and advances to the next player (or ends the round).
     */
    public void handleTurnEnd(String nickname) {
        Player player = findByNickname(nickname);
        if (player == null) { sendError(nickname, "Unknown player."); return; }

        if (isNotCurrentActionPlayer(player)) {
            sendError(nickname, "Not your turn.");
            return;
        }

        // Mandatory pick enforcement: if picks remain on the tile AND
        // character cards are available in the row, the player must pick.
        // Buildings are always optional, but do NOT exempt from picking
        // characters.
        OfferCard tile = dashboard.getOfferCardForPlayer(player);
        if (tile != null) {
            boolean upperViolation = currentPlayerUpperPicks < tile.getPicksFromUpper()
                    && dashboard.getUpperRowTotal().stream().anyMatch(Card::isCharacterCard);
            boolean lowerViolation = currentPlayerLowerPicks < tile.getPicksFromLower()
                    && dashboard.getLowerRowTotal().stream().anyMatch(Card::isCharacterCard);
            if (upperViolation || lowerViolation) {
                sendError(nickname, "You must pick all available Character cards before ending your turn.");
                return;
            }
        }

        playerTurn.returnTotem(player);

        eventHandler.addEvent("event",     "TURN_ENDED");
        eventHandler.addEvent("recipient", nickname);
        eventHandler.addEvent("scope",     "ROOM");
        eventHandler.addEvent("food",      player.getFood());
        eventHandler.sendAllEvents();

        advanceAction();
    }

    /**
     * Resets phase counters for a new round.
     * Called by {@link EventStartController} after event resolution.
     */
    public void resetForNewRound() {
        placementsThisRound      = 0;
        actionsResolvedThisRound = 0;
        currentPlayerUpperPicks  = 0;
        currentPlayerLowerPicks  = 0;
        actionOrder              = List.of();
    }

    // ── Private helpers ───────────────────────────────────────────────────

    /** Transition from Phase 1 to Phase 2. */
    private void startPhase2() {
        eventHandler.addEvent("event", "ALL_TOTEMS_PLACED");
        eventHandler.sendAllEvents();
        // Push a fresh row snapshot at the boundary: every client gets
        // a coherent picture of the board (including buildings) before
        // the first action prompt fires.
        broadcastRowsSnapshot();
        refreshTurnOrderDisplay();

        actionOrder = dashboard.getPlayersInOfferOrder(players);
        if (!actionOrder.isEmpty()) {
            Player first = actionOrder.get(0);
            applyOfferTileFood(first);
            notifyYourTurn(first);
            // Same auto-end as advanceAction: if the player landed on
            // a tile with no useful pick action, end immediately.
            OfferCard tile = dashboard.getOfferCardForPlayer(first);
            if (shouldAutoEndTurn(tile, first)) {
                handleTurnEnd(first.getNickname());
            }
        }
    }

    /**
     * Applies the food bonus from the offer tile (tile A: 3 food in 5-player games).
     * All other tiles have food = 0.
     */
    private void applyOfferTileFood(Player player) {
        OfferCard tile = dashboard.getOfferCardForPlayer(player);
        if (tile != null && tile.getFood() > 0) {
            player.addFood(tile.getFood());
            // onFoodChanged listener will fire automatically via Player → PlayerListener
        }
    }

    private void advanceAction() {
        actionsResolvedThisRound++;
        currentPlayerUpperPicks = 0;
        currentPlayerLowerPicks = 0;

        if (actionsResolvedThisRound >= players.size()) {
            refreshTurnOrderDisplay();
            // All players resolved — check ExtraTurn buildings before end-of-round events
            checkExtraTurns();
        } else {
            if (actionsResolvedThisRound < actionOrder.size()) {
                Player next = actionOrder.get(actionsResolvedThisRound);
                applyOfferTileFood(next);
                notifyYourTurn(next);
                // If the player's tile grants no useful action — e.g.
                // the food-only tile A — auto-end the turn at once.
                // Without this, the player would sit in TURN_ACTION
                // with picksUpper=0 picksLower=0 and no command would
                // make progress.
                OfferCard tile = dashboard.getOfferCardForPlayer(next);
                if (shouldAutoEndTurn(tile, next)) {
                    handleTurnEnd(next.getNickname());
                }
            }
        }
    }

    /**
     * Checks all players for ExtraTurn buildings (rulebook appendix).
     * If any player is granted an extra pick, flow pauses until
     * {@link #handleExtraCardPick} is called; otherwise proceeds to onRoundEnded.
     */
    private void checkExtraTurns() {
        extraTurnPlayer = null;
        for (Player p : players) {
            p.getBuildingDeque().forEach(b -> b.extraPickCard(p, this::startExtraTurnAction));
        }
        if (extraTurnPlayer == null) {
            onRoundEnded.execute();
        }
        // If extraTurnPlayer != null, flow resumes via handleExtraCardPick → onRoundEnded
    }

    private void notifyYourTurn(Player player) {
        OfferCard tile = dashboard.getOfferCardForPlayer(player);
        int picksUpper = tile == null ? 0 : tile.getPicksFromUpper();
        int picksLower = tile == null ? 0 : tile.getPicksFromLower();
        String tileLabel = tile == null
                ? "?"
                : (tile.getLetterOrder() >= 0 && tile.getLetterOrder() <= 25
                ? String.valueOf((char) ('A' + tile.getLetterOrder()))
                : String.valueOf(tile.getLetterOrder()));

        eventHandler.addEvent("event",      "YOUR_TURN");
        eventHandler.addEvent("recipient",  player.getNickname());
        eventHandler.addEvent("scope",     "ROOM");
        eventHandler.addEvent("food",       player.getFood());
        eventHandler.addEvent("prestige",   player.getPrestige());
        eventHandler.addEvent("picksUpper", picksUpper);
        eventHandler.addEvent("picksLower", picksLower);
        eventHandler.addEvent("tileLabel",  tileLabel);
        eventHandler.sendAllEvents();

        // Refresh pickable state at the start of every action turn so the client
        // knows which cards are enabled/disabled before the player acts.
        if (tile != null) {
            int remainingUpper = tile.getPicksFromUpper() - currentPlayerUpperPicks;
            int remainingLower = tile.getPicksFromLower() - currentPlayerLowerPicks;
            dashboard.refreshPickableCards(player, remainingUpper, remainingLower);
        }
    }

    // refresh food for Turn Order
    public void refreshTurnOrderDisplay(){
        List<TurnOrderEntryView> turnOrder = new ArrayList<>();
        List<Player> ordered = dashboard.getPlayersInTurnOrder(players);
        for (int i = 0; i < ordered.size(); i++) {
            Player p = ordered.get(i);
            turnOrder.add(new TurnOrderEntryView (
                    i+1,
                    p.getNickname(),
                    p.getColor().name(),
                    p.getFood()
            ));
        }
        eventHandler.addEvent("event", "TURN_ORDER_REFRESH");
        eventHandler.addEvent("turnOrder", turnOrder);
        eventHandler.sendAllEvents();
    }

    private boolean isCurrentPlacementPlayer(Player player) {
        List<Player> order = dashboard.getPlayersInTurnOrder(players);
        return !order.isEmpty() && order.get(0).equals(player);
    }

    /**
     * True when the given player is <em>not</em> the one expected to
     * resolve their action right now. Exposed in this inverted form
     * because every caller is a guard that bails out when the player
     * is out of turn — phrasing the predicate negatively keeps the
     * call sites readable ({@code if (isNotCurrentActionPlayer(p))
     * sendError(...)}).
     */
    private boolean isNotCurrentActionPlayer(Player player) {
        if (actionsResolvedThisRound >= actionOrder.size()) return true;
        return !actionOrder.get(actionsResolvedThisRound).equals(player);
    }

    private Player findByNickname(String nickname) {
        return players.stream()
                .filter(p -> p.getNickname().equals(nickname))
                .findFirst()
                .orElse(null);
    }

    private void sendError(String nickname, String message) {
        LOGGER.info(() -> "[RoundController] sendError to " + nickname + ": " + message);
        eventHandler.addEvent("event",     "ERROR");
        eventHandler.addEvent("recipient", nickname);
        eventHandler.addEvent("message",   message);
        eventHandler.sendAllEvents();
    }
}