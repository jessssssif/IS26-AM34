package it.polimi.ingsw.server.db;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract tests for {@link NoOpResultRepository}: every operation must be a
 * silent no-op so the game runs normally without a database, regardless of
 * input shape (including {@code null}).
 */
class NoOpResultRepositoryTest {

    @Test
    void saveAcceptsAnyResultWithoutThrowing() {
        ResultRepository repository = new NoOpResultRepository();
        GameResult result = new GameResult("alice", 42, 7, LocalDate.now(), 3);

        assertDoesNotThrow(() -> repository.save(result));
    }

    @Test
    void saveAcceptsNullWithoutThrowing() {
        ResultRepository repository = new NoOpResultRepository();

        assertDoesNotThrow(() -> repository.save(null));
    }

    @Test
    void getRankingReturnsEmptyListForAnyPlayerCount() {
        ResultRepository repository = new NoOpResultRepository();

        List<?> ranking = repository.getRanking(4);

        assertNotNull(ranking);
        assertTrue(ranking.isEmpty(), "No-op repository must never report any ranking entries");
    }

    @Test
    void getRankingReturnsEmptyListForNegativePlayerCount() {
        ResultRepository repository = new NoOpResultRepository();

        List<?> ranking = repository.getRanking(-1);

        assertNotNull(ranking);
        assertTrue(ranking.isEmpty(), "No-op repository must never report any ranking entries, even for invalid input");
    }
}
