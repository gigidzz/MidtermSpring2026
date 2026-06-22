package persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.NoResultException;
import jakarta.persistence.TypedQuery;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data-access layer for game history. All persistence and querying for game
 * results goes through this class; gameplay code never issues SQL/JPQL
 * directly.
 */
public class GameRepository {

    private final EntityManagerFactory emf;

    public GameRepository(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public Long saveGameResult(GameResult result) {
        EntityManager em = emf.createEntityManager();
        try {
            em.getTransaction().begin();

            PlayerEntity winner = result.winnerName == null ? null : findOrCreatePlayer(em, result.winnerName);
            GameEntity game = new GameEntity(result.startedAt, result.completedAt, result.roundsPlayed, winner);

            for (Map.Entry<String, Integer> entry : result.scoresByPlayer.entrySet()) {
                PlayerEntity player = findOrCreatePlayer(em, entry.getKey());
                game.addScore(new GameScoreEntity(player, entry.getValue()));
            }

            em.persist(game);
            em.getTransaction().commit();
            return game.getId();
        } catch (RuntimeException e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw e;
        } finally {
            em.close();
        }
    }

    /** Report: most recently completed games, newest first. */
    public List<GameSummary> listRecentGames(int limit) {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<GameEntity> query = em.createQuery(
                    "SELECT g FROM GameEntity g ORDER BY g.completedAt DESC", GameEntity.class);
            query.setMaxResults(limit);
            List<GameSummary> summaries = new ArrayList<>();
            for (GameEntity g : query.getResultList()) {
                String winnerName = g.getWinner() == null ? null : g.getWinner().getName();
                summaries.add(new GameSummary(g.getId(), g.getStartedAt(), g.getCompletedAt(), g.getRoundsPlayed(), winnerName));
            }
            return summaries;
        } finally {
            em.close();
        }
    }

    /** Report: number of games won per player, highest win count first. */
    public Map<String, Long> playerWinCounts() {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<Object[]> query = em.createQuery(
                    "SELECT p.name, COUNT(g) FROM GameEntity g JOIN g.winner p " +
                            "GROUP BY p.name ORDER BY COUNT(g) DESC", Object[].class);
            Map<String, Long> winCounts = new LinkedHashMap<>();
            for (Object[] row : query.getResultList()) {
                winCounts.put((String) row[0], (Long) row[1]);
            }
            return winCounts;
        } finally {
            em.close();
        }
    }

    /** Report: highest individual per-game scores recorded, highest first. */
    public List<PlayerScore> highestScores(int limit) {
        EntityManager em = emf.createEntityManager();
        try {
            TypedQuery<Object[]> query = em.createQuery(
                    "SELECT p.name, s.score, g.id FROM GameScoreEntity s " +
                            "JOIN s.player p JOIN s.game g ORDER BY s.score DESC", Object[].class);
            query.setMaxResults(limit);
            List<PlayerScore> scores = new ArrayList<>();
            for (Object[] row : query.getResultList()) {
                scores.add(new PlayerScore((String) row[0], (Integer) row[1], (Long) row[2]));
            }
            return scores;
        } finally {
            em.close();
        }
    }

    private PlayerEntity findOrCreatePlayer(EntityManager em, String name) {
        try {
            TypedQuery<PlayerEntity> query = em.createQuery(
                    "SELECT p FROM PlayerEntity p WHERE p.name = :name", PlayerEntity.class);
            query.setParameter("name", name);
            return query.getSingleResult();
        } catch (NoResultException e) {
            PlayerEntity player = new PlayerEntity(name);
            em.persist(player);
            return player;
        }
    }
}
