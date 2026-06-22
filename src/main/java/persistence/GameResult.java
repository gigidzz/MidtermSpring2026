package persistence;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Plain data carrier for a completed game session, decoupled from the game
 * model so the persistence layer has no dependency on gameplay classes.
 */
public class GameResult {
    public final Instant startedAt;
    public final Instant completedAt;
    public final int roundsPlayed;
    public final Map<String, Integer> scoresByPlayer = new LinkedHashMap<>();
    public final String winnerName;

    public GameResult(Instant startedAt, Instant completedAt, int roundsPlayed, String winnerName) {
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.roundsPlayed = roundsPlayed;
        this.winnerName = winnerName;
    }

    public void addScore(String playerName, int score) {
        scoresByPlayer.put(playerName, score);
    }
}
