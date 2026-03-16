package it.polimi.ingsw.controller.phases;

import it.polimi.ingsw.model.Player;
import it.polimi.ingsw.model.dashboard.Dashboard;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Handles the end-of-game sequence after the tribal deck is exhausted (round 10).
 *
 * Steps:
 * <ol>
 *   <li>Resolve all visible events (upper + lower row). Sustentance still last.</li>
 *   <li>Add end-game prestige to each player:
 *       Constructors PP + Inventors PP + Artists PP + Building PP</li>
 *   <li>Determine winner: highest total PP.
 *       Tiebreaker: most food. If still tied, victory is shared.</li>
 *   <li>Notify the view with final scores and winner(s).</li>
 * </ol>
 */
public class EndGameController {

    private final List<Player> players;
    private final Dashboard dashboard;

    public EndGameController(List<Player> players, Dashboard dashboard) {
        this.players = players;
        this.dashboard = dashboard;
    }

    /**
     * Executes the full end-of-game sequence.
     * Called by {@link ChangeDashboardController} when {@code dashboard.isDeckEmpty()}.
     */
    public void handle() {

        // Step 1: resolve all remaining events (upper + lower row)
        dashboard.resolveFinalRoundEvents(players, null);
        // each event calls DashBoardListener summary callbacks (wired via GameStateController)

        // Step 2: collect final scores (calculateEndGamePrestige adds to each player's total)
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

        List<String> winners = finalScores.entrySet().stream()
                .filter(e -> e.getValue() == maxScore)
                .sorted((a, b) -> Integer.compare(b.getKey().getFood(), a.getKey().getFood()))
                .map(e -> e.getKey().getNickname())
                .collect(Collectors.toList());

        // Step 4: notify view
        // TODO: view.showFinalScores(finalScores);
        // TODO: view.showWinners(winners, maxScore);
    }
}
