# Supported Rules

This document lists which rules from
[`Final_Project_UNO_rules_reference.md`](../Final_Project_UNO_rules_reference.md)
are implemented, and the variants or simplifications used. Code references point
at the class that owns each rule.

Cards are represented as short strings: a colour letter (`R`/`Y`/`G`/`B`) plus a
rank — e.g. `R5` (red 5), `YS` (yellow Skip), `BR` (blue Reverse), `G+2` (green
Draw Two), `W` (Wild), `W4` (Wild Draw Four).

## Summary Table

| Reference rule | Status | Where |
| --- | --- | --- |
| Deck composition (108 cards) | ✅ Implemented | `GameState.buildDeck` |
| Legal play validation | ✅ Implemented | `Card.isLegal`, `GameEngine.isLegal` |
| Skip | ✅ Implemented | `GameEngine.applyEffect` |
| Reverse | ✅ Implemented (2-player = Skip) | `GameEngine.applyEffect` |
| Draw Two | ✅ Implemented (no stacking) | `GameEngine.applyEffect` |
| Wild | ✅ Implemented | `GameEngine.playCard` |
| Wild Draw Four | ✅ Implemented (no challenge) | `GameEngine.playCard` + `applyEffect` |
| Draw / pass behavior | ✅ Implemented (draw-then-play-if-legal) | `Main.runTurnLoop`, `GameEngine.drawCard` |
| UNO call + missed-UNO penalty | ✅ Implemented (draw two) | `GameEngine.callUno` / `penalizeMissedUno` |
| Round scoring | ✅ Implemented (standard values) | `GameEngine.roundScore` / `scoreRound` |
| Multi-round target score | ✅ Implemented (default 500) | `GameEngine.isMatchOver` / `matchWinner`, `Main.playMatch` |

## Details And Variants

### Deck composition
The standard 108-card deck: four colours; one `0` and two each of `1`–`9` per
colour; two Skip, two Reverse, two Draw Two per colour; four Wild and four Wild
Draw Four. Built and shuffled in `GameState.buildDeck`. When the draw pile is
exhausted it is refilled by reshuffling the discard pile (`GameState.draw`).

### Legal play validation
A card is legal if it is a Wild/Wild Draw Four, matches the active colour, matches
the up card's number, or matches the up card's action type. The active colour is
the colour chosen after a Wild, otherwise the colour of the up card. Implemented
in `Card.isLegal`; illegal plays are rejected by `GameEngine.playCard` (returns
`false` and changes nothing), and the human input loop in `Display.askHuman` will
not accept an illegal card.

### Skip
The next player loses their turn; play continues with the player after them. Works
for any direction and player count.

### Reverse
Turn direction flips (clockwise ↔ counter-clockwise). **Two-player variant:** with
two players Reverse acts as a Skip (it returns play to the player who played it),
as the reference permits.

### Draw Two
The next player draws two cards and loses their turn; play continues with the
following player. **Simplification:** Draw Two cards do **not** stack — the penalty
is applied immediately and is not passed on.

### Wild
The player chooses the new active colour, which is then used by all subsequent
legal-play checks. The next player takes a normal turn. Bots choose the colour they
hold the most of (`BotStrategy.chooseColor`).

### Wild Draw Four
The player chooses the new active colour, the next player draws four cards and
loses their turn. **Simplification:** the optional *challenge* rule is not
implemented, and Wild Draw Four may be played at any time (no "only when you have
no matching colour" restriction).

### Draw / pass behavior
Variant used: **draw one card, then play it immediately if it is legal, otherwise
pass.** A human is asked whether to play a legal drawn card; a bot plays it
automatically when legal. If the drawn card is not legal (or a human declines),
the turn passes. Implemented in `Main.runTurnLoop` using `GameEngine.drawCard`.

### Starting up card
If the first flipped up card is a Wild, it is buried and another card is drawn so
every round starts on a coloured number/action card (`GameEngine.startRound`).
This is the "redraw a normal starting card" option from the reference.

### UNO call and missed-UNO penalty
The one-card state is detected by `GameEngine.hasUno`. A player reaching one card
is given the chance to call UNO (`GameEngine.callUno`; humans are prompted, bots
call automatically). **Timing rule:** the missed-UNO check
(`GameEngine.penalizeMissedUno`) runs at the **end of the offending player's own
turn**, immediately before play passes on. A player who is at one card and did not
call UNO draws **two** penalty cards.

### Round scoring
When a player empties their hand the round ends and they score the total value of
all cards still held by the other players. Values: number cards = face value;
Skip/Reverse/Draw Two = 20; Wild/Wild Draw Four = 50 (`Card.points`).

### Multi-round target score
By default the match continues round after round until a player's running total
reaches the target score (`--target`, default **500**). The match winner is the
highest scorer (`GameEngine.matchWinner`). A fixed-round batch mode is also
available via `--games N` for simulation, which plays exactly N rounds instead of
using a target.

## Bots And Simplifications At A Glance

- Bots use a simple priority heuristic (Draw Two → Skip → Reverse → Number → Wild)
  and discard a colour for Wilds based on their hand (`BotStrategy`).
- Text-only CLI interaction.
- No Draw Two / Wild Draw Four stacking.
- No Wild Draw Four challenge.
- Deterministic games are available with `--seed` for reproducible runs and tests.
