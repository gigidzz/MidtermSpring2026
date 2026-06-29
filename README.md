# UNO CLI

A standalone command-line UNO game, built and run as a standard Maven project.
It supports a fuller UNO rule set — all four colours and the full deck, the four
action cards (Skip, Reverse, Draw Two), Wild and Wild Draw Four, draw/pass,
the UNO call with a missed-UNO penalty, round scoring, and multi-round play to a
score target.

The game logic lives in a console-free rule engine so the rules can be tested
without any keyboard input:

* `Card` — pure card facts (colour, rank, points, legality).
* `GameState` — the mutable model (players, deck, discard, scores, direction).
* `GameEngine` — the rules: dealing, legal plays, action-card effects, the UNO
  call/penalty, round scoring, and the score target. No console I/O.
* `BotStrategy` — bot decision-making (pure functions).
* `Display` — every prompt and every line of console output.
* `Main` — the CLI driver: it parses arguments and runs the turn loop, asking
  `Display` for input and `GameEngine` for rule decisions.

Tests live in `src/test/java` (`GameEngineTest` covers the rules, `MainTest`
covers cards/bots/state). Logging uses `java.util.logging` (configured in
`src/main/resources/logging.properties`): game events are written to `uno.log`,
while the console only shows warnings/errors so player-facing output stays clean.

For the full final-project write-up see [`docs/final-report.md`](docs/final-report.md),
and for exactly which rules are implemented see
[`docs/rules-supported.md`](docs/rules-supported.md).

## Requirements

* JDK 17+
* Maven 3.8+ (or use the system-installed `mvn`)
* Docker (optional, for containerized runs)

## Local Build

```bash
mvn compile
```

## Local Test

```bash
mvn test
```

Runs all tests in `src/test/java` through Maven/Surefire — no manual classpath setup needed.

## Package

```bash
mvn package
```

Produces `target/uno-cli.jar`, a runnable jar with the main class set in its manifest.

## Local Run

```bash
mvn package
java -jar target/uno-cli.jar --bots 3            # play to 500 points (default)
```

Interactive game with a human player against two bots, first to 300 points:

```bash
java -jar target/uno-cli.jar --human --bots 2 --target 300
```

### Options

```text
--bots N      number of bot players (default 3)
--human       add a human player called "You"
--target N    play rounds until a player reaches N points (default 500)
--games N     instead of a target, play exactly N rounds (batch/simulation)
--quiet       suppress turn-by-turn output (final scores only)
--seed N      deterministic shuffle (reproducible games)
--no-persist  do not save the session to the game-history database
--help        print usage
```

Run `--help` at any time for this list. UNO supports 2–4 players total.

### How To Play

On your turn the game shows the up card and your hand with an index next to each
card. Enter either the **index** (`0`, `1`, …) or the **card code** to play it,
or type `draw` to draw a card. If the card you draw is playable you are asked
whether to play it. When you play your second-to-last card you are asked whether
to **call UNO** — if you decline, you draw two penalty cards. After a Wild you
choose the next colour.

Card codes:

```text
R5   red 5
YS   yellow skip
BR   blue reverse
G+2  green draw two
W    wild
W4   wild draw four
draw draw a card
```

Game events (start, turns, cards played/drawn, UNO calls, penalties, round/match
end) are appended to `uno.log` in the working directory.

## Game History And Statistics

Each completed CLI session (the rounds played to reach the score target, or the configured number of `--games` rounds) is persisted to a local H2 database via Hibernate/JPA. Pass `--no-persist` to skip saving a given run.

```bash
java -jar target/uno-cli.jar --report recent          # most recent games
java -jar target/uno-cli.jar --report wins             # win count per player
java -jar target/uno-cli.jar --report scores --limit 5 # highest scores recorded
```

See [`docs/database.md`](docs/database.md) for schema details, persistence test instructions, and full report documentation.

## Docker Build

```bash
docker build -t uno-cli .
```

## Docker Run

```bash
docker run --rm uno-cli --bots 3 --games 5 --quiet
```

For an interactive human game, run with `-it`:

```bash
docker run --rm -it uno-cli --human --bots 2 --games 1
```

`--rm` discards the container (and its local `data/` and `uno.log` files) after each run. To keep game history across runs, mount a volume:

```bash
docker run --rm -v uno-data:/app/data uno-cli --bots 3 --games 5 --quiet
docker run --rm -v uno-data:/app/data uno-cli --report recent
```

## Rules

* [`docs/rules-supported.md`](docs/rules-supported.md) — which UNO rules are
  implemented and the variants/simplifications used, mapped to
  [`Final_Project_UNO_rules_reference.md`](Final_Project_UNO_rules_reference.md).
* `docs/rules.html` — illustrated rule summary from the midterm.

## Reference Materials

* [`docs/final-report.md`](docs/final-report.md): final-project report (rules, CLI, architecture, tests, limitations)
* [`docs/rules-supported.md`](docs/rules-supported.md): supported-rules checklist
* [`Final_Project_UNO_rules_reference.md`](Final_Project_UNO_rules_reference.md): the rule reference graded against
* `docs/database.md`: persistence/ORM, schema, and game history report documentation
* `docs/midterm-exam.md`: midterm brief
* `docs/rubric.md`: grading rubric
* `docs/refactoring-guide.md`: suggested refactoring path
* `docs/refactoring-report.md`: refactoring report
* `docs/extension-readiness.md`: extension readiness notes
