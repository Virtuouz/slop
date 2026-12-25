title: Facts and gates
state: done
issues: 219, 220

The world remembers what has happened, and other things can wait for it. That is how one boss comes after another, without the mods knowing each other.

{{diagram memory}}

### Remember something
A **signal** says what happened. A file `data/<pack>/slop_fact/<name>.json` says which signals become which **facts**. Words in braces are filled in from the signal.

{{example core/src/gametest/resources/data/slop_core_test/slop_fact/counted.json}}

A fact has a number, how often it happened, and when it did first and last. The world has its facts, and each player has a record of what they took part in. They stay if a mod is removed.

### Wait for something
A **gate** is a file `data/<pack>/slop_gate/<name>.json`. It says what has to have happened, and what a player reads who is too early.

{{example core/src/gametest/resources/data/slop_core_test/slop_gate/door.json}}

This is a real one, for a boss that waits for three of seven others:

{{example mods/bosses/src/main/resources/data/slop_bosses/slop_gate/spawn/aveline.json}}

| Condition | Holds if |
|---|---|
| `fact` | It happened. With `at_least` so many times, with `"whose": "player"` in the record of the one who tries |
| `all`, `any` | All of a list hold, or one of them |
| `not` | It doesn't hold |
| `at_least` and `of` | So many of a list hold |

### When something is wrong
A gate never locks a world by mistake. One that nobody defined is open, and so is one with a mistake in its file. A condition that waits for a missing mod is left out. `/slop gates list` names the broken files.

### In Java
{{example core/src/gametest/java/io/github/virtuouz/slop/core/test/FactGameTest.java from new Signal(id("thing"), Map.of("what", "somemod:" + name), Set.of())}}

{{example core/src/gametest/java/io/github/virtuouz/slop/core/test/GateGameTest.java from Gates.Answer closed = Gates.check(server, id("door"))}}

[The commands](/commands/#slop) set facts and hold gates open, to try things out.
