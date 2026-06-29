import java.util.ArrayList;
import java.util.logging.Logger;
import jakarta.persistence.EntityManagerFactory;
import persistence.GameRepository;
import persistence.GameResult;
import persistence.JpaUtil;

/**
 * Command-line driver for the UNO game.
 *
 * <p>Main owns argument parsing and the human-facing turn loop, delegating every
 * rule decision to {@link GameEngine} and every prompt/print to {@link Display}.
 * Keeping the rules in the engine means the game logic is exercised by tests
 * without any console interaction.
 */
public class Main {
    static GameState state = new GameState();
    static GameEngine engine = new GameEngine(state);
    private static final Logger log = GameLog.get();

    /** Default score a player must reach to win a match (classic UNO target). */
    static final int DEFAULT_TARGET = 500;

    public static void main(String[] args) {
        int bots = 3;
        int games = 0;            // 0 = not set; play to target instead of fixed rounds
        int target = DEFAULT_TARGET;
        boolean human = false;
        boolean quiet = false;
        boolean noPersist = false;
        long seed = System.currentTimeMillis();
        String reportMode = null;
        int reportLimit = 10;

        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--bots") && i + 1 < args.length) {
                bots = Integer.parseInt(args[++i]);
            } else if (args[i].equals("--games") && i + 1 < args.length) {
                games = Integer.parseInt(args[++i]);
            } else if (args[i].equals("--target") && i + 1 < args.length) {
                target = Integer.parseInt(args[++i]);
            } else if (args[i].equals("--human")) {
                human = true;
            } else if (args[i].equals("--quiet")) {
                quiet = true;
            } else if (args[i].equals("--seed") && i + 1 < args.length) {
                seed = Long.parseLong(args[++i]);
            } else if (args[i].equals("--no-persist")) {
                noPersist = true;
            } else if (args[i].equals("--report") && i + 1 < args.length) {
                reportMode = args[++i];
            } else if (args[i].equals("--limit") && i + 1 < args.length) {
                reportLimit = Integer.parseInt(args[++i]);
            } else if (args[i].equals("--self-test")) {
                selfTest();
                return;
            } else if (args[i].equals("--help")) {
                Display.usage();
                return;
            }
        }

        if (reportMode != null) {
            runReport(reportMode, reportLimit);
            return;
        }

        Display.quiet = quiet;
        state.random = new java.util.Random(seed);
        engine = new GameEngine(state);
        setupPlayers(bots, human);

        if (state.players.size() < 2 || state.players.size() > 4) {
            Display.invalidPlayerCount();
            return;
        }

        boolean fixedRounds = games > 0;
        log.info("Game start: players=" + state.players.size()
                + (fixedRounds ? " rounds=" + games : " target=" + target) + " seed=" + seed);
        java.time.Instant sessionStart = java.time.Instant.now();

        int roundsPlayed = playMatch(target, fixedRounds, games);

        java.time.Instant sessionEnd = java.time.Instant.now();
        ArrayList<String> names = new ArrayList<String>();
        for (Player p : state.players) names.add(p.name);
        Display.finalScores(names, state.scores);
        int winner = engine.matchWinner();
        Display.matchWinner(state.players.get(winner).name, state.scores[winner]);
        log.info("Session end: final scores=" + java.util.Arrays.toString(state.scores)
                + " winner=" + state.players.get(winner).name);

        if (!noPersist) {
            persistSession(sessionStart, sessionEnd, roundsPlayed);
        }
    }

    /**
     * Play rounds until the match ends, accumulating scores. In target mode the
     * match runs until a player reaches {@code target}; in fixed-rounds mode it
     * runs exactly {@code games} rounds. Returns the number of rounds played.
     */
    static int playMatch(int target, boolean fixedRounds, int games) {
        int round = 0;
        while (true) {
            round++;
            Display.roundHeader(round);
            playRound();

            ArrayList<String> names = new ArrayList<String>();
            for (Player p : state.players) names.add(p.name);
            Display.roundStandings(names, state.scores, target, fixedRounds);

            if (fixedRounds) {
                if (round >= games) break;
            } else if (engine.isMatchOver(target)) {
                break;
            }
        }
        return round;
    }

    /** Set up and play a single round to completion. */
    static void playRound() {
        engine.startRound();
        state.currentPlayer = state.random.nextInt(state.players.size());
        runTurnLoop();
    }

    static void runTurnLoop() {
        int guard = 0;
        while (guard < 3000) {
            guard++;
            int actor = state.currentPlayer;
            Player player = state.players.get(actor);

            log.info("Turn: player=" + player.name + " upCard=" + state.upCard);
            Display.upCardStatus(state.upCard, state.calledColor);
            Display.playerHand(player.name, player.hand);

            int chosen = chooseCardForTurn(player);

            if (chosen == -1) {
                // No legal card in hand: draw one (the draw/pass action).
                String drawn = engine.drawCard(actor);
                log.info("Card drawn: player=" + player.name + " card=" + drawn);
                Display.playerDraws(player.name, drawn);
                if (engine.isLegal(drawn) && (!player.human || Display.askPlayDrawnCard(drawn))) {
                    chosen = player.hand.size() - 1;
                }
            }

            if (chosen == -1) {
                // Nothing playable, or chose not to play the drawn card: pass.
                state.next();
                continue;
            }

            String card = player.hand.get(chosen);
            String chosenColor = "";
            if (Card.isWild(card)) {
                chosenColor = player.human ? Display.askColor() : BotStrategy.chooseColor(player.hand);
            }

            if (!engine.playCard(actor, chosen, chosenColor)) {
                // Defensive: an illegal selection slipped through (e.g. bad index).
                log.warning("Invalid input: player=" + player.name + " reason=illegal card " + card);
                Display.illegalCardPenalty(player.name, card);
                engine.drawCard(actor);
                state.next();
                continue;
            }

            log.info("Card played: player=" + player.name + " card=" + card);
            Display.playerPlays(player.name, card);
            if (Card.isWild(card)) {
                Display.playerCallsColor(player.name, chosenColor);
            }

            // UNO call: a player reaching one card must declare "UNO".
            if (engine.hasUno(actor)) {
                boolean called = !player.human || Display.askCallUno();
                if (called) {
                    engine.callUno(actor);
                    Display.playerCallsUno(player.name);
                }
            }

            if (engine.isRoundOver()) {
                int points = engine.scoreRound(actor);
                log.info("Round end: winner=" + player.name + " points=" + points);
                Display.playerWins(player.name, points);
                return;
            }

            int victim = engine.applyEffect(card);
            if (victim != -1) {
                if (Card.rank(card).equals("DRAW_TWO")) {
                    Display.playerDrawsTwo(state.players.get(victim).name);
                } else if (Card.rank(card).equals("WILD_DRAW_FOUR")) {
                    Display.playerDrawsFour(state.players.get(victim).name);
                }
            }

            // Missed-UNO penalty: checked at the end of the offending turn.
            if (engine.penalizeMissedUno(actor)) {
                log.info("Missed UNO penalty: player=" + player.name);
                Display.unoPenalty(player.name);
            }
        }
        log.warning("Round end: stopped at safety limit");
        Display.gameStopped();
    }

    /** Ask the current actor (human or bot) which card index to play, or -1 to draw. */
    static int chooseCardForTurn(Player player) {
        if (player.human) {
            return Display.askHuman(player.hand, state.upCard, state.calledColor);
        }
        return BotStrategy.chooseCard(player.hand, state.upCard, state.calledColor);
    }

    static void persistSession(java.time.Instant sessionStart, java.time.Instant sessionEnd, int roundsPlayed) {
        int winnerIndex = engine.matchWinner();
        String winnerName = state.players.get(winnerIndex).name;

        GameResult result = new GameResult(sessionStart, sessionEnd, roundsPlayed, winnerName);
        for (int i = 0; i < state.players.size(); i++) {
            result.addScore(state.players.get(i).name, state.scores[i]);
        }

        EntityManagerFactory emf = JpaUtil.createFactory("uno");
        try {
            Long gameId = new GameRepository(emf).saveGameResult(result);
            log.info("Persisted game session: id=" + gameId + " winner=" + winnerName);
        } finally {
            emf.close();
        }
    }

    static void runReport(String mode, int limit) {
        EntityManagerFactory emf = JpaUtil.createFactory("uno");
        try {
            GameRepository repo = new GameRepository(emf);
            if (mode.equals("recent")) {
                Display.reportRecentGames(repo.listRecentGames(limit));
            } else if (mode.equals("wins")) {
                Display.reportWinCounts(repo.playerWinCounts());
            } else if (mode.equals("scores")) {
                Display.reportHighestScores(repo.highestScores(limit));
            } else {
                Display.unknownReport(mode);
            }
        } finally {
            emf.close();
        }
    }

    static void setupPlayers(int bots, boolean human) {
        state.players.clear();
        if (human) {
            state.players.add(new Player("You", true));
        }
        for (int i = 1; i <= bots; i++) {
            state.players.add(new Player("Bot" + i, false));
        }
    }

    static void selfTest() {
        int passed = 0;
        if (Card.color("R5").equals("R")) passed++; else fail("color R5");
        if (Card.rank("G+2").equals("DRAW_TWO")) passed++; else fail("rank +2");
        if (Card.points("W4") == 50) passed++; else fail("wild points");
        if (Card.isLegal("R2", "R9", "")) passed++; else fail("same color");
        if (Card.isLegal("G9", "R9", "")) passed++; else fail("same number");
        if (Card.isLegal("B3", "W", "B")) passed++; else fail("called color");
        if (!Card.isLegal("B3", "R9", "")) passed++; else fail("illegal mismatch");

        ArrayList<String> h = new ArrayList<String>();
        h.add("B3");
        h.add("R4");
        h.add("W");
        if (BotStrategy.chooseCard(h, "R9", "") == 1) passed++; else fail("bot normal before wild");

        ArrayList<String> h2 = new ArrayList<String>();
        h2.add("B1");
        h2.add("B2");
        h2.add("R3");
        if (BotStrategy.chooseColor(h2).equals("B")) passed++; else fail("bot color");

        Display.selfTestResult(passed);
    }

    static void fail(String name) {
        throw new RuntimeException("Failed: " + name);
    }
}
