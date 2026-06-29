/**
 * Executes UNO rules against a {@link GameState}.
 *
 * <p>This is the rule engine: it advances turns, applies action-card effects,
 * handles the UNO call and missed-UNO penalty, scores rounds, and tracks the
 * multi-round score target. It performs no console input or output, so every
 * rule here can be unit-tested without simulating a player at a keyboard.
 *
 * <p>The CLI driver ({@link Main}) owns all prompting and printing (through
 * {@link Display}) and calls into this engine to actually change game state.
 */
public class GameEngine {
    final GameState state;

    GameEngine(GameState state) {
        this.state = state;
    }

    // ── round setup ──────────────────────────────────────────────────────────

    /**
     * Deal a fresh round: rebuild and shuffle the deck, give every player seven
     * cards, and flip a non-wild starting up card. A wild flipped as the first
     * up card is buried and re-drawn so the round always starts on a coloured
     * card (a documented simplification of the optional "apply the effect" rule).
     */
    void startRound() {
        state.buildDeck();
        state.discard.clear();
        for (Player p : state.players) {
            p.hand.clear();
            p.calledUno = false;
        }
        for (Player p : state.players) {
            for (int j = 0; j < 7; j++) p.hand.add(state.draw());
        }
        state.upCard = state.draw();
        while (Card.isWild(state.upCard)) {
            state.discard.add(state.upCard);
            state.upCard = state.draw();
        }
        state.calledColor = "";
        state.direction = 1;
    }

    // ── legality and playing ─────────────────────────────────────────────────

    /** True when {@code card} may legally be played on the current up card. */
    boolean isLegal(String card) {
        return Card.isLegal(card, state.upCard, state.calledColor);
    }

    /**
     * Play the card at {@code cardIndex} from {@code playerIndex}'s hand: move it
     * onto the discard pile and make it the new up card. For wild cards the
     * {@code chosenColor} ("R"/"Y"/"G"/"B") becomes the active colour; it is
     * ignored for coloured cards. Returns {@code false} and changes nothing when
     * the play would be illegal.
     */
    boolean playCard(int playerIndex, int cardIndex, String chosenColor) {
        Player player = state.players.get(playerIndex);
        String card = player.hand.get(cardIndex);
        if (!isLegal(card)) return false;
        player.hand.remove(cardIndex);
        state.discard.add(state.upCard);
        state.upCard = card;
        state.calledColor = Card.isWild(card) ? chosenColor : "";
        return true;
    }

    /**
     * Apply an action card's side effects after it has been placed as the up
     * card: advance turn order and force draws as the rules require. Returns the
     * index of the player forced to draw cards (Draw Two / Wild Draw Four), or
     * {@code -1} for cards that force no draw.
     */
    int applyEffect(String card) {
        String rank = Card.rank(card);
        if (rank.equals("SKIP")) {
            state.next();   // step onto the player being skipped
            state.next();   // and past them
            return -1;
        }
        if (rank.equals("REVERSE")) {
            state.direction = -state.direction;
            if (state.players.size() == 2) {
                // In a two-player game Reverse acts as Skip (documented).
                state.next();
                state.next();
            } else {
                state.next();
            }
            return -1;
        }
        if (rank.equals("DRAW_TWO")) {
            state.next();
            int victim = state.currentPlayer;
            state.players.get(victim).hand.add(state.draw());
            state.players.get(victim).hand.add(state.draw());
            state.next();   // victim loses their turn
            return victim;
        }
        if (rank.equals("WILD_DRAW_FOUR")) {
            state.next();
            int victim = state.currentPlayer;
            for (int i = 0; i < 4; i++) {
                state.players.get(victim).hand.add(state.draw());
            }
            state.next();   // victim loses their turn
            return victim;
        }
        // Number cards and plain Wilds just pass play to the next player.
        state.next();
        return -1;
    }

    /**
     * Draw a single card for {@code playerIndex} (the draw/pass action) and add
     * it to their hand. Returns the drawn card so the caller can decide whether
     * the player may immediately play it.
     */
    String drawCard(int playerIndex) {
        String card = state.draw();
        state.players.get(playerIndex).hand.add(card);
        return card;
    }

    // ── UNO call and missed-UNO penalty ──────────────────────────────────────

    /** A player is in the UNO state when exactly one card remains in hand. */
    boolean hasUno(int playerIndex) {
        return state.players.get(playerIndex).hand.size() == 1;
    }

    /**
     * Record a valid UNO call. Only counts when the player genuinely holds one
     * card; calling at any other time has no effect and returns {@code false}.
     */
    boolean callUno(int playerIndex) {
        if (hasUno(playerIndex)) {
            state.players.get(playerIndex).calledUno = true;
            return true;
        }
        return false;
    }

    /**
     * Apply the missed-UNO penalty to a player who is down to one card but never
     * called UNO: they draw two penalty cards. Returns {@code true} when the
     * penalty was applied. Timing: the driver runs this at the end of the
     * offending player's turn, just before play passes on.
     */
    boolean penalizeMissedUno(int playerIndex) {
        Player player = state.players.get(playerIndex);
        if (player.hand.size() == 1 && !player.calledUno) {
            player.hand.add(state.draw());
            player.hand.add(state.draw());
            return true;
        }
        return false;
    }

    // ── round end, scoring, and the multi-round target ───────────────────────

    /** True once any player has emptied their hand. */
    boolean isRoundOver() {
        for (Player p : state.players) {
            if (p.hand.size() == 0) return true;
        }
        return false;
    }

    /** Index of the player who emptied their hand this round, or {@code -1}. */
    int roundWinner() {
        for (int i = 0; i < state.players.size(); i++) {
            if (state.players.get(i).hand.size() == 0) return i;
        }
        return -1;
    }

    /** Total point value of all cards still held by players other than the winner. */
    int roundScore(int winnerIndex) {
        int points = 0;
        for (int i = 0; i < state.players.size(); i++) {
            if (i != winnerIndex) {
                for (String card : state.players.get(i).hand) {
                    points += Card.points(card);
                }
            }
        }
        return points;
    }

    /** Award the round's points to the winner and return the points awarded. */
    int scoreRound(int winnerIndex) {
        int points = roundScore(winnerIndex);
        state.scores[winnerIndex] += points;
        return points;
    }

    /** True once any player's running total has reached the score target. */
    boolean isMatchOver(int target) {
        for (int i = 0; i < state.players.size(); i++) {
            if (state.scores[i] >= target) return true;
        }
        return false;
    }

    /** Index of the highest-scoring player — the overall match winner. */
    int matchWinner() {
        int best = -1;
        int bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < state.players.size(); i++) {
            if (state.scores[i] > bestScore) {
                bestScore = state.scores[i];
                best = i;
            }
        }
        return best;
    }
}
