import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Rule tests for {@link GameEngine}. Every rubric rule is exercised here without
 * any console input, proving the game logic is independent of the CLI.
 */
public class GameEngineTest {

    /** Build a state with {@code botCount} bot players and a fixed RNG. */
    private GameState newState(int botCount) {
        GameState s = new GameState();
        for (int i = 1; i <= botCount; i++) {
            s.players.add(new Player("Bot" + i, false));
        }
        s.random = new Random(42);
        return s;
    }

    private GameEngine engineFor(GameState s) {
        return new GameEngine(s);
    }

    private void setHand(GameState s, int player, String... cards) {
        s.players.get(player).hand.clear();
        for (String c : cards) s.players.get(player).hand.add(c);
    }

    private void stackDeck(GameState s, String... topFirst) {
        s.deck.clear();
        for (String c : topFirst) s.deck.add(c);
    }

    // ── 1.1 Deck composition ─────────────────────────────────────────────────

    @Test
    void deckHas108Cards() {
        GameState s = newState(2);
        s.buildDeck();
        assertEquals(108, s.deck.size());
    }

    @Test
    void deckHasCorrectCardCounts() {
        GameState s = newState(2);
        s.buildDeck();

        long wild = s.deck.stream().filter(c -> c.equals("W")).count();
        long wild4 = s.deck.stream().filter(c -> c.equals("W4")).count();
        long redZero = s.deck.stream().filter(c -> c.equals("R0")).count();
        long redFive = s.deck.stream().filter(c -> c.equals("R5")).count();
        long greenSkip = s.deck.stream().filter(c -> c.equals("GS")).count();
        long blueReverse = s.deck.stream().filter(c -> c.equals("BR")).count();
        long yellowDrawTwo = s.deck.stream().filter(c -> c.equals("Y+2")).count();

        assertEquals(4, wild, "four Wild cards");
        assertEquals(4, wild4, "four Wild Draw Four cards");
        assertEquals(1, redZero, "one zero per color");
        assertEquals(2, redFive, "two of each number 1-9 per color");
        assertEquals(2, greenSkip, "two Skip per color");
        assertEquals(2, blueReverse, "two Reverse per color");
        assertEquals(2, yellowDrawTwo, "two Draw Two per color");
    }

    @Test
    void deckHasFourColors() {
        GameState s = newState(2);
        s.buildDeck();
        for (String color : new String[]{"R", "Y", "G", "B"}) {
            assertTrue(s.deck.stream().anyMatch(c -> Card.color(c).equals(color)),
                    "deck contains color " + color);
        }
    }

    // ── 1.2 Legal play validation ────────────────────────────────────────────

    @Test
    void legalByColorNumberActionAndWild() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        s.upCard = "R5";
        s.calledColor = "";
        assertTrue(e.isLegal("R9"), "same color");
        assertTrue(e.isLegal("G5"), "same number");
        assertTrue(e.isLegal("W"), "wild always legal");
        assertTrue(e.isLegal("W4"), "wild draw four always legal");
        assertFalse(e.isLegal("G7"), "different color and number is illegal");
    }

    @Test
    void legalByActionType() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        s.upCard = "GS"; // green skip
        assertTrue(e.isLegal("RS"), "skip on skip matches by action");
        assertFalse(e.isLegal("RR"), "reverse on skip does not match");
    }

    @Test
    void illegalPlayIsRejectedByPlayCard() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        s.upCard = "R5";
        setHand(s, 0, "G7");
        assertFalse(e.playCard(0, 0, ""), "illegal play returns false");
        assertEquals(1, s.players.get(0).hand.size(), "hand unchanged after rejected play");
        assertEquals("R5", s.upCard, "up card unchanged after rejected play");
    }

    @Test
    void legalPlayMovesCardToTop() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        s.upCard = "R5";
        setHand(s, 0, "R9", "B2");
        assertTrue(e.playCard(0, 0, ""));
        assertEquals("R9", s.upCard);
        assertEquals(1, s.players.get(0).hand.size());
        assertTrue(s.discard.contains("R5"), "old up card moved to discard");
    }

    // ── 1.3 Skip ─────────────────────────────────────────────────────────────

    @Test
    void skipMakesNextPlayerLoseTurn() {
        GameState s = newState(3);
        GameEngine e = engineFor(s);
        s.upCard = "R5";
        s.currentPlayer = 0;
        s.direction = 1;
        setHand(s, 0, "RS");
        assertTrue(e.playCard(0, 0, ""));
        e.applyEffect("RS");
        assertEquals(2, s.currentPlayer, "player 1 is skipped, play lands on player 2");
    }

    @Test
    void skipWrapsAroundInThreePlayerGame() {
        GameState s = newState(3);
        GameEngine e = engineFor(s);
        s.upCard = "R5";
        s.currentPlayer = 2;
        s.direction = 1;
        e.applyEffect("BS"); // skip player 0, land on player 1
        assertEquals(1, s.currentPlayer);
    }

    // ── 1.4 Reverse ──────────────────────────────────────────────────────────

    @Test
    void reverseFlipsDirectionInThreePlayerGame() {
        GameState s = newState(3);
        GameEngine e = engineFor(s);
        s.upCard = "R5";
        s.currentPlayer = 0;
        s.direction = 1;
        e.applyEffect("RR");
        assertEquals(-1, s.direction, "direction reverses");
        assertEquals(2, s.currentPlayer, "play moves counter-clockwise to player 2");
    }

    @Test
    void reverseActsAsSkipInTwoPlayerGame() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        s.upCard = "R5";
        s.currentPlayer = 0;
        s.direction = 1;
        e.applyEffect("RR");
        assertEquals(-1, s.direction, "direction still flips");
        assertEquals(0, s.currentPlayer, "in two-player game reverse returns play to the same player (skip)");
    }

    // ── 1.5 Draw Two ─────────────────────────────────────────────────────────

    @Test
    void drawTwoMakesNextPlayerDrawTwoAndLoseTurn() {
        GameState s = newState(3);
        GameEngine e = engineFor(s);
        s.upCard = "R5";
        s.currentPlayer = 0;
        s.direction = 1;
        stackDeck(s, "G1", "G2");
        setHand(s, 1); // victim starts empty for a clean count
        int victim = e.applyEffect("R+2");
        assertEquals(1, victim, "player 1 is the victim");
        assertEquals(2, s.players.get(1).hand.size(), "victim drew two cards");
        assertEquals(2, s.currentPlayer, "victim loses their turn; play lands on player 2");
    }

    // ── 1.6 Wild ─────────────────────────────────────────────────────────────

    @Test
    void wildSetsChosenColorAndAffectsLegality() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        s.upCard = "R5";
        setHand(s, 0, "W");
        assertTrue(e.playCard(0, 0, "B"), "wild is playable and chooses blue");
        assertEquals("B", s.calledColor);
        assertTrue(e.isLegal("B3"), "blue is now legal");
        assertFalse(e.isLegal("G3"), "non-blue color is now illegal");
    }

    // ── 1.7 Wild Draw Four ───────────────────────────────────────────────────

    @Test
    void wildDrawFourSetsColorDrawsFourAndSkips() {
        GameState s = newState(3);
        GameEngine e = engineFor(s);
        s.upCard = "R5";
        s.currentPlayer = 0;
        s.direction = 1;
        stackDeck(s, "G1", "G2", "G3", "G4");
        setHand(s, 0, "W4");
        setHand(s, 1); // victim empty for clean count
        assertTrue(e.playCard(0, 0, "Y"), "wild draw four playable, chooses yellow");
        assertEquals("Y", s.calledColor);
        int victim = e.applyEffect("W4");
        assertEquals(1, victim);
        assertEquals(4, s.players.get(1).hand.size(), "victim drew four cards");
        assertEquals(2, s.currentPlayer, "victim loses their turn; play lands on player 2");
    }

    // ── 1.8 Draw / pass behavior ─────────────────────────────────────────────

    @Test
    void drawCardAddsTopCardToHand() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        stackDeck(s, "R5", "G3");
        setHand(s, 0);
        String drawn = e.drawCard(0);
        assertEquals("R5", drawn, "draws top of deck");
        assertEquals(1, s.players.get(0).hand.size(), "drawn card is added to hand");
    }

    @Test
    void drawnCardIsPlayableOnlyWhenLegal() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        s.upCard = "R5";
        stackDeck(s, "R8"); // legal draw
        setHand(s, 0, "G7"); // no legal card in starting hand
        String drawn = e.drawCard(0);
        assertTrue(e.isLegal(drawn), "a matching drawn card may be played");

        s.upCard = "R5";
        stackDeck(s, "G8"); // illegal draw -> player must pass
        assertFalse(e.isLegal("G8"));
    }

    // ── 1.9 UNO call and missed-UNO penalty ──────────────────────────────────

    @Test
    void oneCardStateIsDetected() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        setHand(s, 0, "R5");
        assertTrue(e.hasUno(0));
        setHand(s, 0, "R5", "G3");
        assertFalse(e.hasUno(0));
    }

    @Test
    void callUnoOnlyCountsWithOneCard() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        setHand(s, 0, "R5", "G3");
        assertFalse(e.callUno(0), "cannot validly call UNO with two cards");
        assertFalse(s.players.get(0).calledUno);

        setHand(s, 0, "R5");
        assertTrue(e.callUno(0));
        assertTrue(s.players.get(0).calledUno);
    }

    @Test
    void missedUnoDrawsTwoPenaltyCards() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        stackDeck(s, "G1", "G2");
        setHand(s, 0, "R5");
        s.players.get(0).calledUno = false;
        assertTrue(e.penalizeMissedUno(0), "penalty applies");
        assertEquals(3, s.players.get(0).hand.size(), "one card + two penalty cards");
    }

    @Test
    void noPenaltyWhenUnoWasCalled() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        setHand(s, 0, "R5");
        e.callUno(0);
        assertFalse(e.penalizeMissedUno(0), "no penalty after a valid UNO call");
        assertEquals(1, s.players.get(0).hand.size());
    }

    @Test
    void noPenaltyWhenNotAtOneCard() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        setHand(s, 0, "R5", "G3");
        assertFalse(e.penalizeMissedUno(0));
    }

    // ── 1.10 Scoring and multi-round target ──────────────────────────────────

    @Test
    void roundScoreSumsOpponentHands() {
        GameState s = newState(3);
        GameEngine e = engineFor(s);
        setHand(s, 0); // winner, empty
        setHand(s, 1, "R5", "W");   // 5 + 50
        setHand(s, 2, "GS", "B9");  // 20 + 9
        assertEquals(84, e.roundScore(0));
    }

    @Test
    void scoreRoundAwardsPointsToWinner() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        setHand(s, 0);
        setHand(s, 1, "R7", "BR"); // 7 + 20
        int points = e.scoreRound(0);
        assertEquals(27, points);
        assertEquals(27, s.scores[0]);
        assertEquals(0, s.scores[1]);
    }

    @Test
    void roundWinnerIsEmptyHandedPlayer() {
        GameState s = newState(3);
        GameEngine e = engineFor(s);
        setHand(s, 0, "R5");
        setHand(s, 1);
        setHand(s, 2, "G3");
        assertEquals(1, e.roundWinner());
    }

    @Test
    void matchEndsWhenTargetReached() {
        GameState s = newState(2);
        GameEngine e = engineFor(s);
        s.scores[0] = 480;
        assertFalse(e.isMatchOver(500));
        s.scores[0] = 500;
        assertTrue(e.isMatchOver(500));
        s.scores[1] = 520;
        assertTrue(e.isMatchOver(500));
    }

    @Test
    void matchWinnerIsHighestScorer() {
        GameState s = newState(3);
        GameEngine e = engineFor(s);
        s.scores[0] = 120;
        s.scores[1] = 305;
        s.scores[2] = 88;
        assertEquals(1, e.matchWinner());
    }

    // ── round setup ──────────────────────────────────────────────────────────

    @Test
    void startRoundDealsSevenAndFlipsNonWildUpCard() {
        GameState s = newState(3);
        GameEngine e = engineFor(s);
        e.startRound();
        for (Player p : s.players) {
            assertEquals(7, p.hand.size(), "each player dealt seven cards");
            assertFalse(p.calledUno, "UNO flag reset at round start");
        }
        assertFalse(Card.isWild(s.upCard), "starting up card is never a wild");
        assertEquals(1, s.direction, "direction resets to clockwise");
    }

    // ── end-to-end: a full match reaches the target and picks a winner ────────

    @Test
    void fullMatchPlaysToTargetAndProducesWinner() {
        Display.quiet = true;
        Main.state = new GameState();
        Main.state.random = new Random(7);
        Main.engine = new GameEngine(Main.state);
        Main.setupPlayers(3, false);

        int rounds = Main.playMatch(200, false, 0);

        assertTrue(rounds >= 1, "at least one round was played");
        assertTrue(Main.engine.isMatchOver(200), "match continued until the target was reached");
        int winner = Main.engine.matchWinner();
        assertTrue(Main.state.scores[winner] >= 200, "winner reached the target score");
    }
}
