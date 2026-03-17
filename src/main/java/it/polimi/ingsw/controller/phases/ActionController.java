package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.controller.listener.PlayerListener;
import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.cards.Card;
import it.polimi.ingsw.model.dashboard.Dashboard;
import it.polimi.ingsw.model.dashboard.OfferCard;

import java.util.List;

/**
 * Manages the action phase of a round: cycles through all players
 * in offer-track order (left to right) and delegates each turn
 * to {@link PlayerController}.
 *
 * When all players have completed their turn, the {@code onRoundEnded}
 * callback is triggered.
 */
public class ActionController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private final PlayerController playerTurn;
    private final Runnable onRoundEnded;

    private int actionsResolvedThisRound = 0;

    /**
     * @param players           all players
     * @param dashboard         the game dashboard
     * @param dashBoardListener the dashboard listener (passed through to PlayerController)
     * @param onRoundEnded      callback invoked when all players have acted
     */
    public ActionController(List<Player> players, Dashboard dashboard,
                            DashBoardListener dashBoardListener,
                            Runnable onRoundEnded, PlayerListener playerListener) {
        this.players = players;
        this.dashboard = dashboard;
        this.onRoundEnded = onRoundEnded;
        this.playerTurn = new PlayerController(dashboard, dashBoardListener, playerListener);
    }

    /** Handles totem placement for a player (step 1 of their turn). */
    public void handleTotemPlacement(String nickname, OfferCard chosenOffer) {
        Player player = findByNickname(nickname);
        if (player == null) return;
        playerTurn.placeTotem(player, chosenOffer);
    }

    /**
     * Handles a card pick for a player (step 2 of their turn).
     * May be called multiple times if the offer tile grants more than one pick.
     */
    //TODO controllo su quante azioni può fare il giocatore in base alla carta offerta
    public void handleCardPick(String nickname, Card card, boolean fromUpperRow) throws Exception {
        Player player = findByNickname(nickname);
        if (player == null || !isCurrentTurnPlayer(player)) {
            throw new Exception("Invalid player action: not their turn");
        }else {
            playerTurn.pickCard(player, card, fromUpperRow);
        };
    }

    /**
     * Signals that the player has finished picking cards (step 3).
     * Returns their totem and advances to the next player.
     * Triggers {@code onRoundEnded} when all players have acted.
     */
    public void handleTurnEnd(String nickname) {
        Player player = findByNickname(nickname);
        if (player == null || !isCurrentTurnPlayer(player)) return;
        playerTurn.returnTotem(player);
        advanceTurn();
    }

    /**
     * Resets turn counters for the next round.
     * Called by {@link EventStartController} after event resolution.
     */
    public void resetForNewRound() {
        actionsResolvedThisRound = 0;
    }

    //TODO passo solo giocatore ma dashboard richiede lista??
    private boolean isCurrentTurnPlayer(Player player) {
        List<Player> order = dashboard.getPlayersInOfferOrder();
        if (actionsResolvedThisRound >= order.size()) return false;
        return order.get(actionsResolvedThisRound).equals(player);
    }

    private void advanceTurn() {
        actionsResolvedThisRound++;
        if (actionsResolvedThisRound == players.size()) {
            onRoundEnded.run();
        }
        // else: view.notifyCurrentPlayerTurn(...); // TODO: notify view
    }

    private Player findByNickname(String nickname) {
        return players.stream()
                .filter(p -> p.getNickname().equals(nickname))
                .findFirst()
                .orElse(null);
    }
}
