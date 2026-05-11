package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.server.db.GameResult;
import it.polimi.ingsw.server.db.GameResultRepository;
import it.polimi.ingsw.server.db.NoOpGameResultRepository;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;

import java.time.LocalDate;
import java.util.*;

/**
 * Handles the end-of-game sequence after the tribal deck is exhausted.
 * <p>Steps:
 * <ol>
 *   <li>Resolve all visible events (upper + lower row). Sustentance still last.</li>
 *   <li>Add end-game prestige to each player:
 *       Constructors PP + Inventors PP + Artists PP + Building PP</li>
 *   <li>Determine winner: highest total PP.
 *       Tiebreaker: most food. If still tied → shared victory.</li>
 *   <li>Notify via {@link DashBoardListener#onGameEnded} and broadcast winner JSON.</li>
 *   <li>Persist results to {@link GameResultRepository} and broadcast leaderboard.</li>
 * </ol>
 */
public class EndGameController {

    private final List<Player>          players;
    private final Dashboard             dashboard;
    private final DashBoardListener     listener;
    private final EventHandler          eventHandler;
    private final GameResultRepository  resultRepository;

    // ── Constructors ──────────────────────────────────────────────────────

    /** Convenience constructor without database persistence; wires a default EventHandler. */
    public EndGameController(List<Player> players, Dashboard dashboard,
                             DashBoardListener listener) {
        this(players, dashboard, listener, new EventHandlerImpl(), new NoOpGameResultRepository());
    }

    /** Convenience constructor for runs without database persistence. */
    public EndGameController(List<Player> players, Dashboard dashboard,
                             DashBoardListener listener, EventHandler eventHandler) {
        this(players, dashboard, listener, eventHandler, new NoOpGameResultRepository());
    }

    /** Full constructor. */
    public EndGameController(List<Player> players, Dashboard dashboard,
                             DashBoardListener listener, EventHandler eventHandler,
                             GameResultRepository resultRepository) {
        this.players          = players;
        this.dashboard        = dashboard;
        this.listener         = listener;
        this.eventHandler     = eventHandler;
        this.resultRepository = resultRepository;
    }

    // ── Main action ───────────────────────────────────────────────────────

    /**
     * Executes the full end-of-game sequence.
     * Called by {@link ChangeDashboardController} when {@code dashboard.isDeckEmpty()}.
     */
    public void handle() {
        // Step 1: resolve final-round events (upper + lower rows; Sustentance last)
        dashboard.resolveFinalRoundEvents(players);

        // Step 2: collect final scores
        Map<Player, Integer> finalScores = new LinkedHashMap<>();
        for (Player p : players) {
            int endGamePrestige = p.calculateEndGamePrestige();
            p.addPrestige(endGamePrestige);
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
                .toList();

        int maxFood = topScorers.stream()
                .mapToInt(Player::getFood)
                .max()
                .orElse(0);

        List<String> winners = topScorers.stream()
                .filter(p -> p.getFood() == maxFood)
                .map(Player::getNickname)
                .toList();

        // Step 4: notify listener (GameStateController.onGameEnded handles per-player events)
        listener.onGameEnded(finalScores);

        // Step 5: broadcast authoritative GAME_ENDED with full score data (including food)
        List<Map<String, Object>> scoreList = new ArrayList<>();
        for (Map.Entry<Player, Integer> e : finalScores.entrySet()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("nickname", e.getKey().getNickname());
            entry.put("prestige", e.getValue());
            entry.put("food",     e.getKey().getFood());
            scoreList.add(entry);
        }

        eventHandler.addEvent("event",   "GAME_ENDED");
        eventHandler.addEvent("winners", winners);
        eventHandler.addEvent("scores",  scoreList);
        eventHandler.sendAllEvents();

        // Step 6: persist results, compute each player's position, broadcast leaderboard
        LocalDate today = LocalDate.now();
        int playerCount = players.size();
        for (Player p : players) {
            resultRepository.save(new GameResult(
                    p.getNickname(), p.getPrestige(), p.getFood(), today, playerCount));
        }

        List<LeaderboardEntryView> ranking = resultRepository.getRanking(playerCount);
        if (!ranking.isEmpty()) {
            // Look up the rank of the entry we just inserted for each player.
            // A nickname can appear multiple times in the historic ranking, so
            // we identify the just-saved row by the unique tuple
            // (nickname, prestige, food, gameDate). The same tuple matches at
            // most one freshly inserted row per player. The map is broadcast
            // as part of LEADERBOARD_RESULT; each client extracts its own
            // position by nickname.
            String todayStr = today.toString();
            Map<String, Integer> myPositions = new LinkedHashMap<>();
            for (Player p : players) {
                ranking.stream()
                        .filter(e -> p.getNickname().equals(e.nickname())
                                && e.prestige() == p.getPrestige()
                                && e.food() == p.getFood()
                                && todayStr.equals(e.gameDate()))
                        .findFirst()
                        .ifPresent(e -> myPositions.put(p.getNickname(), e.rank()));
            }

            eventHandler.addEvent("event",       "LEADERBOARD_RESULT");
            eventHandler.addEvent("playerCount", playerCount);
            eventHandler.addEvent("entries",     ranking);
            eventHandler.addEvent("myPositions", myPositions);
            eventHandler.sendAllEvents();
        }
    }
}
