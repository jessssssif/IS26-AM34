package it.polimi.ingsw.server.db;

import it.polimi.ingsw.shared.match.view.LeaderboardEntryView;

import java.util.List;

/**
 * No-op {@link ResultRepository} used when {@code db.enabled=false}.
 * All operations are silent no-ops so the game runs normally without a database.
 */
public class NoOpResultRepository implements ResultRepository {

    @Override public void save(GameResult result) {}

    @Override public List<LeaderboardEntryView> getRanking(int playerCount) { return List.of(); }
}
