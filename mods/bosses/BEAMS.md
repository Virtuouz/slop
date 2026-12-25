# Great beams

A beam large enough to change an arena. It gathers light, goes silent, draws a thin line and then
stands as a column, which may sweep. Fire follows along its path. The ground shows from the start
exactly what will be hit.

One fires by itself only in [Celophane's arrival](README.md#celophanes-arrival); otherwise the
command, a scene or a boss's fight does it.

## Commands

For operators.

| Command | What it does |
| --- | --- |
| `/slop_bosses beam <beam> <from> <to>` | Fires it from one place at another |
| `/slop_bosses beam <beam> <from> <to> <then>` | Sweeps from the first point to the second |
| `/slop_bosses beam <beam> <from> follow <entity> [speed]` | Goes after it, in blocks a second (4) |
| `/slop_bosses beam stop` | Takes every beam of the dimension away |

`slop_bosses:great` is the one that comes with the mod.

## A beam's file

`data/<namespace>/slop_beam/<name>.json`. A broken one is named in the server's log and left out.

| Setting | Default | Meaning |
| --- | --- | --- |
| `radius` | 6 | Of the column: what is hit and what is drawn |
| `source_radius` | none | For a beam out of a face or hand: how wide it is drawn there. It widens to `radius` on its way |
| `colors` | `blue` | `blue`, or `gold`: violet around it instead of blue, with gold in it and in its flames |
| `length` | 128 | From its start; for a beam [out of the sky](#out-of-the-sky) onward from what it aims at |
| `charge_seconds` | 7 | Light gathers, from blue (or violet) over pink to white |
| `silence_seconds` | 1 | All sounds stop |
| `line_seconds` | 0.75 | A thin line along the way |
| `column_seconds` | 5 | The column stands, or sweeps its way. Only this hurts |
| `fade_seconds` | 1.5 | It thins out |
| `fire_delay_seconds` | 1 | How long after the column a spot catches fire |
| `fire_seconds` | 6 | How long it burns there |
| `kill` | true | Whoever is hit dies. A totem still works |
| `damage` | 40 | What a hit is worth without `kill` |
| `knockback` | 0 | Along the beam's way |
| `burn_seconds` | 3 | How long who stands in its fire burns; 0 for fire that only looks |
| `blocks` | `none` | `fire`: sets real fire on what it passes, if mobs may change blocks |
| `cover` | none | A block tag that shelters from it. `great` uses `slop_bosses:beam_cover` |
| `damage_type` | `slop_bosses:great_beam` | With its own message of death |
| `charge_sound`, `line_sound`, `column_sound` | the game's | Named places for #175 |

## What is hit

The column is everything within `radius` of the line from its start through the point it aims at.
A body that touches it is hit, once in each beam. With `cover`, a body is safe when tagged blocks
stand between the beam's start and its feet, its middle and its head. The warning is worked out
from the same line: a body is hit when any part of it is over marked ground. A sweep is checked in
steps between two ticks, so a fast one skips nobody.

A following beam is marked where it first strikes from the start, and then goes after its target.
Its way is decided, and marked, 1.5 seconds before the column gets there.

## Out of the sky

`BeamSource.sky(yaw, elevation)` makes a beam that comes from no place but from a direction, such as
that of a [break in the sky](SKY.md). Its light falls the same way everywhere, as sunlight does, so
every player sees it come out of that one spot, and all shadows of what shelters lie side by side.
It takes a second to open to its full width. While it charges, its light already falls there, faint
and narrow, and widens over the ground where the column will come down. `BeamPath.glide` sweeps it
with a slow start and end.

A break in the same direction reacts: light shows in its cracks and the edge of the hole, and the
column tears splinters off it. A layer behind the hole can ask `ClientBeams.through(pane, tick)` how
far the beam is. Only Celophane's arrival uses this so far.

## In a scene

```json
{"at": 2, "type": "slop_bosses:beam", "beam": "slop_bosses:great",
 "target": "star", "part": "head", "to": [[-30, 0, 40], [30, 0, 40]], "hold": true}
```

`from` and `to` are offsets from the scene's origin. With `target`, the beam comes from that placed
boss (its hitbox `part`, or its feet), and `from` is to its right, up and ahead. `follow`, in
blocks a second, goes after the nearest player instead of `to`. With `hold` the scene's clock
stands until the beam is over, and a restart fires it again. A jump over the step fires nothing,
and stopping the scene takes its beam away.

## For a boss's fight

```java
GreatBeams.fire(level, SlopBosses.id("great"),
        BeamSource.of(boss, "head", Vec3.ZERO),
        BeamPath.sweep(List.of(left, right)), boss);
```

The source is asked every tick. `BeamSource.of` follows a boss's hitbox, which the fight moves
with `movePart`: the server knows no model bones. It ends the beam when the boss is gone.
`BeamPath.follow` takes any supplier of a place, so a fight can steer it. The returned
`BeamHandle` tells the phase and cancels. `GreatBeams.onSweep` is told where the column is, each
tick it stands, for what happens to blocks, such as clearing an arena (#172).

Beams are not saved: a restart ends them.

## A beam of an existing boss

The nearest is the Bone Sovereign's long shot, a thin line that locks and then one piercing ray.
To use a great beam for it, none of which is done here:

- Mob Affixes is a mod of its own and must not require Slop Bosses. The `beam` packages would have
  to move into the core, or Slop Bosses would have to register them there as something to ask for.
- A file with a small radius, short times, `kill` false and its damage, and `burn_seconds` 0.
- A `BeamSource` at the lance's tip and `BeamPath.at` the locked spot, with `cover` for the blocks
  that stop it today.
- There are two sets of `colors` and one of textures. Others would have to be added.
