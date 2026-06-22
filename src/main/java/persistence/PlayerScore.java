package persistence;

/** Read-only projection used by the "highest scores" report. */
public class PlayerScore {
    public final String playerName;
    public final int score;
    public final Long gameId;

    public PlayerScore(String playerName, int score, Long gameId) {
        this.playerName = playerName;
        this.score = score;
        this.gameId = gameId;
    }
}
