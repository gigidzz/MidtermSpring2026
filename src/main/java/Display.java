import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.logging.Logger;
import persistence.GameSummary;
import persistence.PlayerScore;


public class Display {
    static boolean quiet = false;
    private static final Scanner scanner = new Scanner(System.in);
    private static final Logger log = GameLog.get();

    static void roundHeader(int roundNumber) {
        if (!quiet) System.out.println("\n=== Round " + roundNumber + " ===");
    }

    static void upCardStatus(String upCard, String calledColor) {
        if (!quiet) {
            String suffix = calledColor.equals("") ? "" : " called " + calledColor;
            System.out.println("\nUp card: " + upCard + suffix);
        }
    }

    static void playerHand(String name, ArrayList<String> hand) {
        if (!quiet) System.out.println(name + " hand: " + join(hand));
    }

    static void playerDraws(String name, String card) {
        if (!quiet) System.out.println(name + " draws " + card);
    }

    static void playerPlays(String name, String card) {
        if (!quiet) System.out.println(name + " plays " + card);
    }

    static void playerCallsColor(String name, String color) {
        if (!quiet) System.out.println(name + " calls " + color);
    }

    static void playerCallsUno(String name) {
        if (!quiet) System.out.println(name + " calls UNO!");
    }

    static void unoPenalty(String name) {
        if (!quiet) System.out.println(name + " forgot to call UNO and draws two penalty cards.");
    }

    static void playerWins(String name, int points) {
        if (!quiet) System.out.println(name + " wins the round and scores " + points);
    }

    static void playerDrawsTwo(String name) {
        if (!quiet) System.out.println(name + " draws two.");
    }

    static void playerDrawsFour(String name) {
        if (!quiet) System.out.println(name + " draws four.");
    }

    static void illegalCardPenalty(String name, String card) {
        if (!quiet) System.out.println(name + " tried illegal card " + card + " and draws a penalty card.");
    }

    static void gameStopped() {
        if (!quiet) System.out.println("Game stopped at safety limit.");
    }

    static void roundStandings(ArrayList<String> names, int[] scores, int target, boolean fixedRounds) {
        if (quiet) return;
        StringBuilder sb = new StringBuilder("Scores");
        if (!fixedRounds) sb.append(" (target ").append(target).append(")");
        sb.append(": ");
        for (int i = 0; i < names.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(names.get(i)).append("=").append(scores[i]);
        }
        System.out.println(sb.toString());
    }

    static void finalScores(ArrayList<String> names, int[] scores) {
        System.out.println("\nFinal scores:");
        for (int i = 0; i < names.size(); i++) {
            System.out.println(names.get(i) + ": " + scores[i]);
        }
    }

    static void matchWinner(String name, int score) {
        System.out.println(name + " wins the match with " + score + " points!");
    }

    static void invalidPlayerCount() {
        System.out.println("UNO needs 2 to 4 players.");
    }

    static void usage() {
        System.out.println("Usage: java -jar target/uno-cli.jar [--bots N] [--human] [--target N] [--games N] [--quiet] [--seed N] [--no-persist]");
        System.out.println("       java -jar target/uno-cli.jar --report recent|wins|scores [--limit N]");
        System.out.println();
        System.out.println("  --bots N      number of bot players (default 3)");
        System.out.println("  --human       add a human player ('You')");
        System.out.println("  --target N    play rounds until a player reaches N points (default 500)");
        System.out.println("  --games N     instead of a target, play exactly N rounds");
        System.out.println("  --quiet       suppress turn-by-turn output (final scores only)");
        System.out.println("  --seed N      deterministic shuffle/seed");
        System.out.println("  --no-persist  do not save the session to the game-history database");
    }

    static void reportRecentGames(List<GameSummary> games) {
        System.out.println("Recent games:");
        for (GameSummary g : games) {
            System.out.println("#" + g.id + " " + g.completedAt + " rounds=" + g.roundsPlayed + " winner=" + g.winnerName);
        }
    }

    static void reportWinCounts(Map<String, Long> winCounts) {
        System.out.println("Player win counts:");
        for (Map.Entry<String, Long> entry : winCounts.entrySet()) {
            System.out.println(entry.getKey() + ": " + entry.getValue());
        }
    }

    static void reportHighestScores(List<PlayerScore> scores) {
        System.out.println("Highest scores:");
        for (PlayerScore s : scores) {
            System.out.println(s.playerName + ": " + s.score + " (game #" + s.gameId + ")");
        }
    }

    static void unknownReport(String mode) {
        System.out.println("Unknown report: " + mode + ". Use recent, wins, or scores.");
    }

    static void selfTestResult(int passed) {
        System.out.println("Passed " + passed + " characterization checks.");
    }

    // prompts — always print regardless of quiet (human is waiting for input)
    static void promptChooseCard() {
        System.out.print("Choose card index/code or draw: ");
    }

    static void promptPlayDrawnCard(String card) {
        System.out.print("Play drawn card " + card + "? y/n: ");
    }

    static void cardNotLegal() {
        log.warning("Invalid input: not a legal card");
        System.out.println("That card is not legal.");
    }

    static void cardNotFound() {
        log.warning("Invalid input: card not found in hand");
        System.out.println("Card not found.");
    }

    static void promptColor() {
        System.out.print("Call color R/Y/G/B: ");
    }

    static void badColor() {
        log.warning("Invalid input: bad color selection");
        System.out.println("Bad color.");
    }

    // input methods — all console reading lives here
    static int askHuman(ArrayList<String> hand, String upCard, String calledColor) {
        while (true) {
            promptChooseCard();
            String input = scanner.nextLine().trim().toUpperCase();
            if (input.equals("DRAW")) return -1;
            try {
                int index = Integer.parseInt(input);
                if (index >= 0 && index < hand.size()) return index;
            } catch (Exception ignored) {
            }
            for (int i = 0; i < hand.size(); i++) {
                if (hand.get(i).equals(input)) {
                    if (Card.isLegal(hand.get(i), upCard, calledColor)) return i;
                    cardNotLegal();
                }
            }
            cardNotFound();
        }
    }

    static String askColor() {
        while (true) {
            promptColor();
            String input = scanner.nextLine().trim().toUpperCase();
            if (input.equals("R")) return "R";
            if (input.equals("Y")) return "Y";
            if (input.equals("G")) return "G";
            if (input.equals("B")) return "B";
            badColor();
        }
    }

    static boolean askPlayDrawnCard(String card) {
        promptPlayDrawnCard(card);
        String answer = scanner.nextLine();
        return answer.equalsIgnoreCase("y") || answer.equalsIgnoreCase("yes");
    }

    /** Ask a human down to their last card whether they call UNO. Declining
     *  leaves them open to the missed-UNO penalty. */
    static boolean askCallUno() {
        System.out.print("You have one card left. Call UNO? y/n: ");
        String answer = scanner.nextLine();
        return answer.equalsIgnoreCase("y") || answer.equalsIgnoreCase("yes");
    }

    private static String join(ArrayList<String> cards) {
        String out = "";
        for (int i = 0; i < cards.size(); i++) {
            out += i + ":" + cards.get(i);
            if (i < cards.size() - 1) out += " ";
        }
        return out;
    }
}
