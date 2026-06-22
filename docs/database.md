# Game History Persistence

## Database and ORM

* **Database:** [H2](https://www.h2database.com/), an embedded database suitable for local development and testing. No server install or credentials beyond H2's default local dev user are required.
* **ORM:** [Hibernate](https://hibernate.org/) via the Jakarta Persistence API (JPA). Configuration lives in [`src/main/resources/META-INF/persistence.xml`](../src/main/resources/META-INF/persistence.xml).

Two persistence units are declared:

| Unit       | Database                                  | Schema strategy | Used by                          |
|------------|--------------------------------------------|------------------|-----------------------------------|
| `uno`      | file-based H2 at `./data/uno` (relative to the working directory) | `update` (auto-creates/updates tables on startup) | the running game (`Main`)        |
| `uno-test` | in-memory H2 (`jdbc:h2:mem:unotest`)       | `create-drop` (fresh schema per JVM run) | `persistence.GameRepositoryTest` |

The `uno` database file lives under `data/`, which is git-ignored — every developer gets their own local history file, created automatically on first run.

## Schema

Three tables, mapped from the entity classes in [`src/main/java/persistence`](../src/main/java/persistence):

* **`players`** (`PlayerEntity`) — `id`, `name` (unique)
* **`games`** (`GameEntity`) — `id`, `started_at`, `completed_at`, `rounds_played`, `winner_id` (FK to `players`)
* **`game_scores`** (`GameScoreEntity`) — `id`, `game_id` (FK to `games`), `player_id` (FK to `players`), `score`

One game session (one invocation of the CLI playing N rounds) becomes one row in `games`, with one `game_scores` row per player holding their cumulative score for that session, and the session winner referenced by `winner_id`.

Hibernate creates/updates this schema automatically on startup (`hibernate.hbm2ddl.auto=update`) — no manual setup step is required.

## Persistence Layer

All database access goes through `persistence.GameRepository` (a DAO over `EntityManager`). Game logic (`Main`, `GameState`, etc.) never issues SQL or JPQL directly — it builds a plain `persistence.GameResult` data carrier and hands it to the repository.

## Recording Game Results

After a CLI session finishes (the configured number of `--games` rounds have been played), `Main` persists the session automatically:

```bash
java -jar target/uno-cli.jar --bots 3 --games 5 --quiet
```

To skip persistence (e.g. for a quick throwaway run):

```bash
java -jar target/uno-cli.jar --bots 3 --games 5 --quiet --no-persist
```

## Viewing Game History and Statistics

Three report modes are available via `--report`:

```bash
# Most recently completed games
java -jar target/uno-cli.jar --report recent --limit 10

# Win count per player
java -jar target/uno-cli.jar --report wins

# Highest individual game scores recorded
java -jar target/uno-cli.jar --report scores --limit 10
```

`--limit` is optional (defaults to 10) and applies to `recent` and `scores`.

## Running Persistence Tests

```bash
mvn test
```

`persistence.GameRepositoryTest` runs against the isolated in-memory `uno-test` unit, so it never reads or writes the real `data/uno` file and does not depend on any developer's private machine state.
