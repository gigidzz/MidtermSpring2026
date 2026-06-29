# Final Project Report: UNO

## Overview

This project extends the midterm UNO CLI into a fuller, testable UNO product. It
implements the standard 108-card deck, all action cards, both wild cards, the
draw/pass action, the UNO call with a missed-UNO penalty, round scoring, and
multi-round play to a score target — with the rules living in a console-free
engine so they can be unit-tested without simulating input.

## 1. UNO Rules Implemented

All rules from
[`Final_Project_UNO_rules_reference.md`](../Final_Project_UNO_rules_reference.md)
are implemented. See [`rules-supported.md`](rules-supported.md) for the rule-by-rule
checklist and variants; this is a summary.

- **Deck composition** — full 108-card deck (four colours; one `0` and two each of
  `1`–`9` per colour; two Skip/Reverse/Draw Two per colour; four Wild; four Wild
  Draw Four). `GameState.buildDeck`.
- **Legal play validation** — match by colour, number, or action type, plus wilds;
  the active colour follows a wild. Illegal plays are rejected. `Card.isLegal`,
  `GameEngine.isLegal`/`playCard`.
- **Skip** — next player loses their turn. `GameEngine.applyEffect`.
- **Reverse** — flips direction; in a two-player game it acts as a Skip (documented
  variant). `GameEngine.applyEffect`.
- **Draw Two** — next player draws two and loses their turn; no stacking.
- **Wild** — player chooses the active colour, which then drives legality.
- **Wild Draw Four** — player chooses colour, next player draws four and loses their
  turn; no challenge rule.
- **Draw/pass** — draw one card and play it immediately if legal, otherwise pass.
- **UNO call + penalty** — one-card state detected; player may call UNO; a player who
  fails to call before play passes on draws two penalty cards.
- **Round scoring** — round winner scores the value of all cards left in opponents'
  hands (numbers = face value; Skip/Reverse/Draw Two = 20; wilds = 50).
- **Multi-round target** — rounds continue until a player reaches the target score
  (default 500); the highest scorer wins the match.

## 2. How The Game Is Played From The CLI

Build and run:

```bash
mvn package
java -jar target/uno-cli.jar --human --bots 2 --target 300
```

Useful flags (`--help` prints them all):

- `--bots N` — number of bots (2–4 players total).
- `--human` — add a human player ("You").
- `--target N` — play until a player reaches N points (default 500).
- `--games N` — instead, play exactly N rounds (batch/simulation).
- `--quiet`, `--seed N`, `--no-persist` — quiet output, deterministic shuffle, skip saving.

On a turn the CLI prints the up card and the player's hand with an index beside each
card. The human types a card **index** or **card code** (e.g. `R5`, `G+2`, `W4`) to
play, or `draw` to draw. A legal drawn card prompts "play it? y/n". Playing the
second-to-last card prompts "call UNO? y/n" — declining draws two penalty cards.
After a wild, the player picks the next colour. Invalid input is re-prompted rather
than crashing, and illegal cards are rejected. A full game can be completed entirely
from the CLI without reading the source.

## 3. Architecture: Game Logic vs. CLI

The rules do not live in the CLI. Responsibilities are split so the rule logic is
exercisable with no console interaction:

- **`Card`** — pure card facts: colour, rank, points, and `isLegal`. No state.
- **`GameState`** — the mutable model: players, deck, discard, scores, current
  player, direction, up card, called colour. Low-level operations (`buildDeck`,
  `draw`, `next`, `activeColor`).
- **`GameEngine`** — the rule engine over a `GameState`: `startRound`, `playCard`,
  `applyEffect`, `drawCard`, the UNO call/penalty (`hasUno`, `callUno`,
  `penalizeMissedUno`), round scoring (`roundScore`, `scoreRound`, `roundWinner`),
  and the match target (`isMatchOver`, `matchWinner`). **It performs no input or
  output.**
- **`BotStrategy`** — pure bot decisions (which card / which colour).
- **`Display`** — every prompt and every printed line; the only class that reads
  from `System.in` or writes to `System.out`.
- **`Main`** — the thin CLI driver: parse arguments, run the turn loop, ask
  `Display` for input and `GameEngine` for rule decisions, and loop rounds until the
  match ends.

Because `GameEngine` and `Card` never touch the console, the entire rule set is
tested directly. `Main`'s loop only orchestrates calls between `Display` and
`GameEngine`.

## 4. Tests Added

Run with `mvn test`. The suite has **74 tests** across three files:

- **`GameEngineTest` (28 tests)** — the rule engine, with no console input:
  - deck composition (108 cards, per-card counts, four colours)
  - legality by colour / number / action / wild, and rejection of illegal plays
  - Skip (turn lost; wrap-around in 3-player flow)
  - Reverse (direction flip in 3-player; acts as Skip in 2-player)
  - Draw Two (victim draws two and loses turn)
  - Wild (chosen colour changes which cards are legal)
  - Wild Draw Four (chosen colour, victim draws four and loses turn)
  - draw/pass (drawn card added to hand; playable only when legal)
  - UNO call + missed-UNO penalty (detection, valid-call rule, two-card penalty,
    no penalty after a valid call)
  - round scoring and round winner
  - match target reached and match winner
  - round setup (deal seven, non-wild up card)
  - an end-to-end match played to a target that produces a winner
- **`MainTest` (41 tests)** — card facts, legality, scoring, deck draw/reshuffle,
  turn advancement, and bot decisions — including a regression test that bots now
  play legal Reverse cards (see Limitations).
- **`GameRepositoryTest` (5 tests)** — game-history persistence (H2/JPA).

## 5. Bug Fixed During The Final Project

The midterm bot strategy never selected **Reverse** cards (it handled Draw Two,
Skip, Number, and Wild, but omitted Reverse). A bot left holding only Reverse cards
could never play them, so all-bot rounds occasionally cycled until the safety limit
and ended with "Game stopped at safety limit." `BotStrategy.chooseCard` now plays
legal Reverse cards; a 40-seed sweep of full games shows zero stalls. Regression
tests: `MainTest.botPlaysLegalReverse`, `MainTest.botPlaysReverseRatherThanDraw`.

## 6. Limitations

- **No stacking** of Draw Two or Wild Draw Four — the penalty is applied immediately,
  not passed along.
- **No Wild Draw Four challenge** — it may be played at any time and is never
  challenged.
- **Simple bots** — a fixed priority heuristic (Draw Two → Skip → Reverse → Number →
  Wild), not strategic play.
- **Bots always call UNO**, so the missed-UNO penalty only arises for a human who
  declines the prompt; the penalty logic itself is covered by deterministic engine
  tests.
- **Fixed two-player Reverse = Skip** convention (documented).
- A 3000-turn **safety guard** ends a round defensively; normal games end well before
  it.

## 7. Where To Look

| Concern | File |
| --- | --- |
| Card facts / legality | `src/main/java/Card.java` |
| Mutable game state | `src/main/java/GameState.java` |
| Rules (engine) | `src/main/java/GameEngine.java` |
| Bot decisions | `src/main/java/BotStrategy.java` |
| CLI prompts / output | `src/main/java/Display.java` |
| CLI driver | `src/main/java/Main.java` |
| Rule tests | `src/test/java/GameEngineTest.java` |
| Card/bot/state tests | `src/test/java/MainTest.java` |
| Supported-rules checklist | `docs/rules-supported.md` |
