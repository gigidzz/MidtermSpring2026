# UNO CLI

A standalone CLI UNO-like game, built and run as a standard Maven project.

The code lives in `src/main/java`, with characterization tests in `src/test/java`. Logging is implemented with `java.util.logging` (configured in `src/main/resources/logging.properties`): game events are written to `uno.log`, while the console only shows warnings/errors so player-facing CLI output stays unaffected.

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
java -jar target/uno-cli.jar --bots 3 --games 5 --quiet
```

Interactive game with a human player:

```bash
java -jar target/uno-cli.jar --human --bots 2 --games 1
```

Card input examples:

```text
R5   red 5
YS   yellow skip
BR   blue reverse
G+2  green draw two
W    wild
W4   wild draw four
draw draw a card
```

Game events (start, turns, cards played/drawn, invalid input, round/game end) are appended to `uno.log` in the working directory.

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

## Rules

See `docs/rules.html` for the implemented game rules.

## Reference Materials

* `docs/midterm-exam.md`: midterm brief
* `docs/rubric.md`: grading rubric
* `docs/refactoring-guide.md`: suggested refactoring path
* `docs/refactoring-report.md`: refactoring report
* `docs/extension-readiness.md`: extension readiness notes
