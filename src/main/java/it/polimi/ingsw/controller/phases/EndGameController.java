package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.controller.listener.DashBoardListener;
import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.dashboard.Dashboard;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Handles the end-of-game sequence after the tribal deck is exhausted.
 *
 * Steps:
 * <ol>
 *   <li>Resolve all visible events (upper + lower row). Sustentance still last.</li>
 *   <li>Add end-game prestige to each player:
 *       Constructors PP + Inventors PP + Artists PP + Building PP</li>
 *   <li>Determine winner: highest total PP.
 *       Tiebreaker: most food. If still tied, victory is shared.</li>
 *   <li>Notify via {@link DashBoardListener#onGameEnded} and print winner JSON.</li>
 * </ol>
 *
 */
public class EndGameController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private final DashBoardListener listener;

    /**
     * @param players   all players
     * @param dashboard the game dashboard
     * @param listener  DashBoardListener (GameStateController) — must not be null
     */
    public EndGameController(List<Player> players, Dashboard dashboard,
                             DashBoardListener listener) {
        this.players   = players;
        this.dashboard = dashboard;
        this.listener  = listener;
    }

    /**
     * Executes the full end-of-game sequence.
     * Called by {@link ChangeDashboardController} when {@code dashboard.isDeckEmpty()}.
     */
    public void handle() {

        // Step 1: resolve all remaining events (upper + lower row)
        // BUG FIX: was passing null — NPE in every event's activateEffect()
        dashboard.resolveFinalRoundEvents(players, listener);

        // Step 2: collect final scores
        Map<Player, Integer> finalScores = new LinkedHashMap<>();
        for (Player p : players) {
            int endGamePP = p.calculateEndGamePrestige();
            p.addPrestige(endGamePP);
            finalScores.put(p, p.getPrestige());
        }

        // Step 3: determine winner(s) — primary: most PP; tiebreaker: most food
        int maxScore = finalScores.values().stream()
                .mapToInt(Integer::intValue)
                .max()
                .orElse(0);

        List<Player> topScorers = finalScores.entrySet().stream()
                .filter(e -> e.getValue() == maxScore)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());

        // Among those tied on PP, the one with most food wins; if still tied → shared victory
        int maxFood = topScorers.stream()
                .mapToInt(Player::getFood)
                .max()
                .orElse(0);

        List<String> winners = topScorers.stream()
                .filter(p -> p.getFood() == maxFood)
                .map(Player::getNickname)
                .collect(Collectors.toList());

        // Step 4: notify listener and broadcast to clients
        // BUG FIX: onGameEnded was never called
        listener.onGameEnded(finalScores);

        printWinnerJson(winners, finalScores);
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    private void printWinnerJson(List<String> winners, Map<Player, Integer> scores) {
        String winnersJson = winners.stream()
                .map(n -> "\"" + n + "\"")
                .collect(Collectors.joining(",", "[", "]"));

        String scoresJson = scores.entrySet().stream()
                .map(e -> "{\"nickname\":\"" + e.getKey().getNickname()
                        + "\",\"prestige\":" + e.getValue()
                        + ",\"food\":" + e.getKey().getFood() + "}")
                .collect(Collectors.joining(",", "[", "]"));

        System.out.println("[→ BROADCAST] {\"event\":\"GAME_ENDED\","
                + "\"winners\":" + winnersJson
                + ",\"scores\":" + scoresJson + "}");
    }
}