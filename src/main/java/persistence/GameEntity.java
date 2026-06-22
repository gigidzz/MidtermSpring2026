package persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "games")
public class GameEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant startedAt;

    @Column(nullable = false)
    private Instant completedAt;

    @Column(nullable = false)
    private int roundsPlayed;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "winner_id")
    private PlayerEntity winner;

    @OneToMany(mappedBy = "game", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<GameScoreEntity> scores = new ArrayList<>();

    protected GameEntity() {
    }

    public GameEntity(Instant startedAt, Instant completedAt, int roundsPlayed, PlayerEntity winner) {
        this.startedAt = startedAt;
        this.completedAt = completedAt;
        this.roundsPlayed = roundsPlayed;
        this.winner = winner;
    }

    public void addScore(GameScoreEntity score) {
        scores.add(score);
        score.setGame(this);
    }

    public Long getId() {
        return id;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public int getRoundsPlayed() {
        return roundsPlayed;
    }

    public PlayerEntity getWinner() {
        return winner;
    }

    public List<GameScoreEntity> getScores() {
        return scores;
    }
}
