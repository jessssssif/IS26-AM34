package it.polimi.ingsw.game.controller.phases;

import it.polimi.ingsw.game.controller.listener.DashBoardListener;
import it.polimi.ingsw.game.controller.listener.EventHandler;
import it.polimi.ingsw.game.controller.listener.EventHandlerImpl;
import it.polimi.ingsw.game.model.Player;
import it.polimi.ingsw.game.model.dashboard.Dashboard;
import it.polimi.ingsw.server.db.GameResult;
import it.polimi.ingsw.server.db.ResultRepository;
import it.polimi.ingsw.server.db.NoOpResultRepository;
import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;
import it.polimi.ingsw.shared.protocol.RoomId;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * End-of-game sequence (deck exhausted): resolves all visible events
 * (Sustentance last), adds end-game prestige, picks the winner
 * (tiebreak: food, then shared victory), notifies via
 * {@link DashBoardListener#onGameEnded}, persists to
 * {@link ResultRepository}, broadcasts leaderboard, then runs
 * an optional cleanup callback wired by the launching service.
 */
public class EndGameController {

    private final List<Player> players;
    private final Dashboard dashboard;
    private final DashBoardListener listener;
    private final EventHandler eventHandler;
    private final ResultRepository resultRepository;

    private RoomId roomId;
    private Runnable onComplete = () -> {};

    /** Convenience constructor without database persistence; wires a default EventHandler. */
    public EndGameController(List<Player> players, Dashboard dashboard,
                             DashBoardListener listener) {
        this(players, dashboard, listener, new EventHandlerImpl(), new NoOpResultRepository());
    }

    /** Convenience constructor for runs without database persistence. */
    public EndGameController(List<Player> players, Dashboard dashboard,
                             DashBoardListener listener, EventHandler eventHandler) {
        this(players, dashboard, listener, eventHandler, new NoOpResultRepository());
    }

    /** Full constructor. */
    public EndGameController(List<Player> players, Dashboard dashboard,
                             DashBoardListener listener, EventHandler eventHandler,
                             ResultRepository resultRepository) {
        this.players = players;
        this.dashboard = dashboard;
        this.listener = listener;
        this.eventHandler = eventHandler;
        this.resultRepository = resultRepository;
    }

    /** Wires the room id persisted with each {@link GameResult}. */
    public void setRoomId(RoomId roomId) {
        this.roomId = roomId;
    }

    /** Wires the callback run once persistence and broadcasting are done. */
    public void setOnComplete(Runnable onComplete) {
        this.onComplete = onComplete != null ? onComplete : () -> {};
    }

    /**
     * Executes the full end-of-game sequence.
     * Called by {@link ChangeDashboardController} when {@code dashboard.isDeckEmpty()}.
     */
    public void handle() {

        // dashboard.resolveFinalRoundEvents(players);

        Map<Player, Integer> finalScores = new LinkedHashMap<>();
        for (Player p : players) {
            int endGamePrestige = p.calculateEndGamePrestige();
            p.addPrestige(endGamePrestige);
            finalScores.put(p, p.getPrestige());
        }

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

        listener.onGameEnded(finalScores);

        List<Map<String, Object>> scoreList = new ArrayList<>();
        for (Map.Entry<Player, Integer> e : finalScores.entrySet()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("nickname", e.getKey().getNickname());
            entry.put("prestige", e.getValue());
            entry.put("food", e.getKey().getFood());
            scoreList.add(entry);
        }

        eventHandler.addEvent("event", "GAME_ENDED");
        eventHandler.addEvent("winners", winners);
        eventHandler.addEvent("scores", scoreList);
        eventHandler.sendAllEvents();

        LocalDate today = LocalDate.now();
        String endTime = LocalDateTime.now().toString();
        String roomIdValue = roomId != null ? roomId.value() : null;
        int playerCount = players.size();
        for (Player p : players) {
            resultRepository.save(new GameResult(
                    roomIdValue, endTime,
                    p.getNickname(), p.getPrestige(), p.getFood(), today, playerCount));
        }

        List<LeaderboardEntryView> ranking = resultRepository.getRanking(playerCount);
        if (!ranking.isEmpty()) {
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

            eventHandler.addEvent("event", "LEADERBOARD_RESULT");
            eventHandler.addEvent("playerCount", playerCount);
            eventHandler.addEvent("entries", ranking);
            eventHandler.addEvent("myPositions", myPositions);
            eventHandler.sendAllEvents();
        }

        onComplete.run();
    }
}
