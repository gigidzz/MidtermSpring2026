package persistence;

import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Exercises the persistence layer against an isolated in-memory H2 database
 * (the "uno-test" persistence unit), so these tests never touch the
 * developer's real game history file.
 */
class GameRepositoryTest {

    @BeforeAll
    static void quietHibernateLogging() {
        Logger.getLogger("org.hibernate").setLevel(Level.WARNING);
    }

    private EntityManagerFactory emf;
    private GameRepository repository;

    @BeforeEach
    void setUp() {
        emf = JpaUtil.createFactory("uno-test");
        repository = new GameRepository(emf);
    }

    @AfterEach
    void tearDown() {
        emf.close();
    }

    private GameResult sampleResult(String winner, int winnerScore, int loserScore) {
        GameResult result = new GameResult(Instant.now().minusSeconds(60), Instant.now(), 3, winner);
        result.addScore(winner, winnerScore);
        result.addScore("Loser", loserScore);
        return result;
    }

    @Test
    void savesGameAndCreatesPlayersOnce() {
        repository.saveGameResult(sampleResult("Alice", 50, 10));
        repository.saveGameResult(sampleResult("Alice", 30, 5));

        List<GameSummary> recent = repository.listRecentGames(10);
        assertEquals(2, recent.size());
    }

    @Test
    void listRecentGamesOrdersNewestFirst() {
        Long firstId = repository.saveGameResult(sampleResult("Alice", 50, 10));
        Long secondId = repository.saveGameResult(sampleResult("Bob", 60, 20));

        List<GameSummary> recent = repository.listRecentGames(10);
        assertEquals(secondId, recent.get(0).id);
        assertEquals(firstId, recent.get(1).id);
    }

    @Test
    void playerWinCountsTallyByWinner() {
        repository.saveGameResult(sampleResult("Alice", 50, 10));
        repository.saveGameResult(sampleResult("Alice", 30, 5));
        repository.saveGameResult(sampleResult("Bob", 40, 5));

        Map<String, Long> winCounts = repository.playerWinCounts();
        assertEquals(2L, winCounts.get("Alice"));
        assertEquals(1L, winCounts.get("Bob"));
    }

    @Test
    void highestScoresOrderedDescending() {
        repository.saveGameResult(sampleResult("Alice", 50, 10));
        repository.saveGameResult(sampleResult("Bob", 90, 5));

        List<PlayerScore> scores = repository.highestScores(3);
        assertEquals(90, scores.get(0).score);
        assertEquals("Bob", scores.get(0).playerName);
    }

    @Test
    void savedGamePersistsRoundsPlayedAndTimestamps() {
        GameResult result = sampleResult("Alice", 50, 10);
        repository.saveGameResult(result);

        GameSummary summary = repository.listRecentGames(1).get(0);
        assertEquals(3, summary.roundsPlayed);
        assertEquals("Alice", summary.winnerName);
        assertNotNull(summary.startedAt);
        assertNotNull(summary.completedAt);
    }
}
