# From a planned kind to a weapon that fights with moves

[combat-moves.md](../combat-moves.md) says what each kind of weapon does, `data/<kind>.json` holds it as
numbers, [combat-engine.md](../combat-engine.md) is the contract for the files below. The sword went
this way first; its files are the example to copy.

## 1. As a trial, until the owner approves the films

Nothing a player holds changes in this step.

| What | Where | Example |
|---|---|---|
| The drawing: body, blade, own view | `mods/combat/art/test/<kind>.py`, written with `bake.py` | `art/clips/sword.py` |
| Clip and blade path | `./gradlew :mods:combat:compileTestClips` writes them into `src/gametest/resources` | |
| The phrase and the heavy blow | `src/gametest/resources/data/slop_combat_test/slop_combat/graph/<kind>.json`, `<kind>_heavy.json` | `graph/sword.json` |
| A moveset that only names them | `.../moveset/<kind>_trial.json`: the kind's moveset plus `"moves": {"light": …, "heavy": …}` | |

Take ticks, blows and steps from `data/<kind>.json`. Film it with `"setup": ["trial <item> <moveset>"]`
([testbed/film](../../testbed/film/README.md)) from the side and in the own view, at normal and at
quarter speed, and look at the frames yourself.

## 2. Onto the real weapon

1. `git mv` the drawing to `art/clips/`, and clip, path and graphs to `src/main/resources` under
   `slop_combat`. Change the IDs inside. Delete the trial moveset. Bake again: the files must not change.
2. Add `"moves"` to `moveset/<kind>.json`. **Keep its `light`, `heavy` and `block`:** a pair weaves the
   swings, and they are the balance's yardstick.
3. Make it as strong as the swings: `python3 docs/combat-moves/balance.py <kind> [speed]`.
   - For abilities, compare [damage over a long fight](abilities.md) with and without the ability.
   - The phrase lasts as long as the combo and does the same damage. The game refuses a file that is
     more than 2 % off, or a blow outside 0.74 to 1.26 of its share of the time.
   - The heavy blow keeps the old `ticks` (`duration` × 20 / speed), damage and `stagger`. If the
     drawing is longer, the node ends when the old one did and `rest` draws on.
   - Reach is where the blade is. Don't lengthen steps to match an arc; write the difference down.
4. Tests. Whatever swung this kind through `Swings.attack` is refused now.
   - What tests the swing engine itself takes another weapon: `SwingingSword` is one that still swings.
   - What tests the kind presses the key: `Cuts` in the testbed, `Fight` in `SwordGameTest`. A test
     player needs ground and answered teleports for its step, and a place of its own, as a blade
     hurts whatever it passes.
   - Copy `SwordGameTest` for the kind: rhythm, damage over time against the swings for each tier,
     heavy blow, reach, roll, guard, enchantments, Creative, downed, animals.
   - Change other tests only where the behaviour is meant to change, and list each in the pull request.
5. Film the real items: a plain one, a Legendary one of ours, vanilla's if it has one, against one
   enemy and against three. Trails come from the rarity by themselves.
6. `mods/combat/README.md` gets a section like "Swords", the changelog a line with the numbers that
   changed, the wiki the kind's text and clips (`wiki/README.md`).

## What to watch

- Nothing else may change in `mods/combat/src/main`: a kind is files. If the engine lacks something,
  ask first.
- Guessed items and other mods' weapons that resolve to the kind get the moves too. Say which.
- A step stops before a creature, not before a thing: something close that isn't alive is stepped past.
- Hits count by damage for wear, effects and gems, where a swing is 1, and a blow above 1 wears as 1.
