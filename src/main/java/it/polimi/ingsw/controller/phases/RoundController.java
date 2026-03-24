package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.controller.listener.PlayerListener;
import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.cards.BuildingCard;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;
import it.polimi.ingsw.model.enums.CardType;

import java.util.List;
/**
 * Manages the action phase of a round: cycles through all players
 * in offer-track order (left to right) and delegates each turn
 * to {@link PlayerController}.
 *
 * When all players have completed their turn, ExtraTurn buildings are resolved
 * (per rulebook: after all totems returned, before end-of-round events), then
 * the {@code onRoundEnded} callback is triggered.
 */
public class RoundController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private final PlayerController playerTurn;
    private final PhaseCallback onRoundEnded;
    private Player extraTurnPlayer = null;

    // ── Phase tracking ────────────────────────────────────────────────────
    /** Counts how many players have completed Phase 1 (totem placement). */
    private int placementsThisRound = 0;

    /** Counts how many players have completed Phase 2 (action + return). */
    private int actionsResolvedThisRound = 0;

    /**
     * Tracks how many cards the current Phase-2 player has picked so far
     * from each row. Reset when a new Phase-2 turn begins.
     * Key: playerNickname → [pickedFromUpper, pickedFromLower]
     */
    private int currentPlayerUpperPicks  = 0;
    private int currentPlayerLowerPicks  = 0;
    /** Fixed left-to-right offer-track order captured at Phase-2 start. */
    private List<Player> actionOrder = List.of();

    public RoundController(List<Player> players,
                            Dashboard dashboard,
                            DashBoardListener dashBoardListener,
                            PhaseCallback onRoundEnded,
                            PlayerListener playerListener) {
        this.players      = players;
        this.dashboard    = dashboard;
        this.onRoundEnded = onRoundEnded;
        this.playerTurn   = new PlayerController(dashboard, playerListener);
    }

    // ── Public entry points ───────────────────────────────────────────────

    /**
     * Phase 1: handles totem placement for a player.
     * Order: determined by current leaderboard positions (top→bottom).
     */
    public void startExtraTurnAction(Player player) {
        extraTurnPlayer = player;
        System.out.println("[→ " + player.getNickname() + "] {\"event\":\"EXTRA_TURN_ACTION\"}");
    }
    // called by client when he picks the card for the extra turn action
    public void handleExtraCardPick(String nickname, Card card) {
        if (extraTurnPlayer == null || !extraTurnPlayer.getNickname().equals(nickname)) {
            sendError(nickname, "Not your extra turn.");
            return;
        }
        try {
            //always upperRow
            playerTurn.pickCard(extraTurnPlayer, card, true);
            extraTurnPlayer = null;
            onRoundEnded.execute();
        } catch (Exception e) {
            sendError(nickname, e.getMessage());
        }
    }

    /**
     * Phase 1: handles totem placement for a player.
     * Order: determined by current leaderboard positions (top → bottom).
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

        System.out.println("[→ BROADCAST] {\"event\":\"TOTEM_PLACED\","
                + "\"nickname\":\"" + nickname
                + "\",\"tileIndex\":" + chosenOffer.getLetterOrder() + "}");

        if (placementsThisRound < players.size()) {
            // Notify next player to place
            List<Player> order = dashboard.getPlayersInTurnOrder(players);
            if (!order.isEmpty()) {
                Player next = order.get(0);
                System.out.println("[→ " + next.getNickname() + "] "
                        + "{\"event\":\"PLACE_YOUR_TOTEM\"}");
            }
        } else {
            startPhase2();
        }
    }

    /**
     * Phase 2: handles a card pick for a player.
     * Order: offer-track order (left→right).
     * Enforces pick limits per tile (picksFromUpper / picksFromLower).
     */
    public void handleCardPick(String nickname, Card card, boolean fromUpperRow) {
        Player player = findByNickname(nickname);
        if (player == null) { sendError(nickname, "Unknown player."); return; }

        if (!isCurrentActionPlayer(player)) {
            sendError(nickname, "Not your turn to pick cards.");
            return;
        }

        OfferCard tile = dashboard.getOfferCardForPlayer(player);
        if (tile == null) {
            sendError(nickname, "You have not placed your totem yet.");
            return;
        }

        // Enforce pick limits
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

        try {
            playerTurn.pickCard(player, card, fromUpperRow);

            if (fromUpperRow) currentPlayerUpperPicks++;
            else              currentPlayerLowerPicks++;

            System.out.println("[→ " + nickname + "] "
                    + "{\"event\":\"CARD_PICKED\","
                    + "\"card\":\"" + card.getCardType()
                    + "\",\"food\":" + player.getFood()
                    + ",\"prestige\":" + player.getPrestige() + "}");

        } catch (Exception e) {
            sendError(nickname, e.getMessage());
        }
    }

    /**
     * Phase 2: signals end of this player's action turn.
     * Returns the totem and advances to the next player (or ends the round).
     */
    public void handleTurnEnd(String nickname) {
        Player player = findByNickname(nickname);
        if (player == null) { sendError(nickname, "Unknown player."); return; }

        if (!isCurrentActionPlayer(player)) {
            sendError(nickname, "Not your turn.");
            return;
        }
        //TODO capire se utile
        // Mandatory pick enforcement
//        OfferCard tile = dashboard.getOfferCardForPlayer(player);
//        if (tile != null) {
//            boolean upperSatisfied = currentPlayerUpperPicks >= tile.getPicksFromUpper()
//                    || dashboard.getUpperRowTotal().stream()
//                    .noneMatch(c -> c.getCardType() == CardType.CHARACTER);
//            boolean lowerSatisfied = currentPlayerLowerPicks >= tile.getPicksFromLower()
//                    || dashboard.getLowerRowTotal().stream()
//                    .noneMatch(c -> c.getCardType() == CardType.CHARACTER);
//            if (!upperSatisfied || !lowerSatisfied) {
//                sendError(nickname,
//                        "You must pick all available Character cards before ending your turn.");
//                return;
//            }
//        }

        playerTurn.returnTotem(player);

        System.out.println("[→ " + nickname + "] "
                + "{\"event\":\"TURN_ENDED\","
                + "\"food\":" + player.getFood() + "}");

        advanceAction();
    }

    /**
     * Resets phase counters for a new round.
     * Called by {@link EventStartController} after event resolution.
     */
    public void resetForNewRound() {
        placementsThisRound       = 0;
        actionsResolvedThisRound  = 0;
        currentPlayerUpperPicks   = 0;
        currentPlayerLowerPicks   = 0;
        actionOrder               = List.of();
    }

   /* *//**
     * Broadcasts the pickable state for all visible cards to a player.
     * Called after every pick and after every dashboard refresh.
     *//*
    public void broadcastPickableState(Player player) {
        List<CardPickableState> states = dashboard.getPickableStates(player);
        String cardsJson = states.stream()
                .map(s -> "{\"label\":\"" + s.card.getLabel()
                        + "\",\"pickable\":" + s.pickable
                        + ",\"row\":\"" + (s.fromUpperRow ? "UPPER" : "LOWER") + "\"}")
                .collect(Collectors.joining(",", "[", "]"));

        System.out.println("[→ " + player.getNickname() + "] "
                + "{\"event\":\"PICKABLE_STATE\",\"cards\":" + cardsJson + "}");
    }*/

    // ── Private helpers ───────────────────────────────────────────────────

    /**
     * Transition from Phase 1 to Phase 2.
     * Notifies the first player in offer-track order to begin their action.
     */
    private void startPhase2() {
        System.out.println("[→ BROADCAST] {\"event\":\"ALL_TOTEMS_PLACED\"}");
        actionOrder = dashboard.getPlayersInOfferOrder(players);
        if (!actionOrder.isEmpty()) {
            Player first = actionOrder.get(0);
            applyOfferTileFood(first);
            notifyYourTurn(first);
        }
    }

    /**
     * Applies the offer tile's food action (tile A only: 3 food).
     * All other tiles have foodAction = 0.
     */
    private void applyOfferTileFood(Player player) {
        OfferCard tile = dashboard.getOfferCardForPlayer(player);
        if (tile != null && tile.getFood() > 0) {
            player.addFood(tile.getFood());
            System.out.println("[→ " + player.getNickname() + "] "
                    + "{\"event\":\"TILE_FOOD\",\"food\":" + player.getFood() + "}");
        }
    }

    private void advanceAction() {
        actionsResolvedThisRound++;
        currentPlayerUpperPicks = 0;
        currentPlayerLowerPicks = 0;

        if (actionsResolvedThisRound >= players.size()) {
            // All players have resolved their actions.
            // Check ExtraTurn buildings NOW — after all totems returned, before end-of-round.
            // (Rulebook appendix: "dopo aver risolto tutte le azioni ... e prima della fase Fine del Round")
            checkExtraTurns();
        } else {
            if (actionsResolvedThisRound < actionOrder.size()) {
                Player next = actionOrder.get(actionsResolvedThisRound);
                applyOfferTileFood(next);
                notifyYourTurn(next);
            }
        }
    }

    /**
     * Checks all players for ExtraTurn buildings.
     * If any player is granted an extra pick, flow pauses here until
     * handleExtraCardPick is called for that player, which then calls onRoundEnded.
     * If no extra turn is triggered, proceeds directly to onRoundEnded.
     */
    private void checkExtraTurns() {
        for (Player p : players) {
            p.getBuildingDeque().forEach(b -> b.extraPickCard(p, this::startExtraTurnAction));
        }
        if (extraTurnPlayer == null) {
            onRoundEnded.execute();
        }
        // If extraTurnPlayer != null, flow resumes via handleExtraCardPick → onRoundEnded
    }

    private void notifyYourTurn(Player player) {
        System.out.println("[→ " + player.getNickname() + "] "
                + "{\"event\":\"YOUR_TURN\","
                + "\"food\":" + player.getFood()
                + ",\"prestige\":" + player.getPrestige() + "}");
        //broadcastPickableState(player);
    }

    /**
     * Phase 1 turn check: is it this player's turn to PLACE their totem?
     * Uses the leaderboard order (top→bottom), which is STILL populated
     * at the start of Phase 1 (slots cleared one by one as players place).
     */
    private boolean isCurrentPlacementPlayer(Player player) {
        List<Player> order = dashboard.getPlayersInTurnOrder(players);
        if (order.isEmpty()) return false;
        return order.get(0).equals(player);
    }

    /**
     * Phase 2 turn check: is it this player's turn to RESOLVE their action?
     * Uses the offer-track order (left→right).
     */
    private boolean isCurrentActionPlayer(Player player) {
        if (actionsResolvedThisRound >= actionOrder.size()) return false;
        return actionOrder.get(actionsResolvedThisRound).equals(player);
    }

    private Player findByNickname(String nickname) {
        return players.stream()
                .filter(p -> p.getNickname().equals(nickname))
                .findFirst()
                .orElse(null);
    }

    private void sendError(String nickname, String message) {
        System.out.println("[→ " + nickname + "] "
                + "{\"event\":\"ERROR\",\"message\":\"" + message + "\"}");
    }
}
