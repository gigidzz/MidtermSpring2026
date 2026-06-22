package persistence;

import java.time.Instant;

/** Read-only projection of a game row, used by report queries. */
public class GameSummary {
    public final Long id;
    public final Instant startedAt;
    public final Instant completedAt;
    public final int roundsPlayed;
    public final String winnerName;

    public GameSummary(Long id, Instant startedAt, Instant completedAt, int roundsPlayed, String winnerName) {
        this.id = id;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.roundsPlayed = roundsPlayed;
        this.winnerName = winnerName;
    }
}
