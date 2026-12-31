# Effects from the film stand into the engine

The plan for #1144, stage one. The closed film experiment left building blocks in the testbed
that no mod can use. This note says which of them become kinds of Core's
[effects engine](../effects.md), in what order, how a Combat move names an effect, how damaged
ground becomes data, what stays a film tool, and what each step may cost. It ends with three
questions for the owner. Surveyed on 2026-12-31, after the cleanup (#1143).

What the owner decided, and what this plan is held to:

- The effects engine is the base. Effects are files that mobs, weapons and spells reuse.
- Weapon and combat effects come first: trails, shockwaves, ground damage, drag trails. Finish
  that only a shader gives comes last, if at all.
- Light comes from where the blade really was, never from a painted shape.
- Fire stays where it burned.
- Effects are scaled by weapon and move: no crater from a dagger.
- Measure before setting limits.

## 1. What is there today

More than the issue assumed. Three of its four examples need no new engine.

| Piece | Where | State |
|---|---|---|
| Shockwave | Core, `slop_core:ring` with a `radius`: a band that travels over the floor | Built. The film stand's rings already use Core's `ring` |
| Cracks, furrows, scorch | Core, `slop_core:mark` and `slop_core:disc`, in the floor's own texture | Built |
| Chips and dust thrown once | Core, `slop_core:burst`, from the struck block's texture | Built |
| Fire left in the world | Core, `slop_core:fire` | Built |
| A move names an effect | Combat, `cues` in a clip's support file: a tick, a file, `at` (`main`, `off`, `grip`, `tip`, a share of the blade, `feet`, `ground`), `on` (`time`, `hit`, `ground`), `strength`, `until` | Built. Stock moves have none |
| What the effect is told | `strength` (the player's setting × the cue × impact × contact speed), the struck block, the values `impact` and `normal_x/y/z` | Built |
| Weapon trails | Combat's own `Trail` with style files, from the real edge | Built, outside the engine |
| Who sees it | `GroundMessage` and `ContactMessage` reach the attacker and everybody who sees them. Late joiners get no old marks | Built |

So "one impact, one shockwave" on a trial move is a matter of writing effect files and cues.
What is missing: an effect cannot follow an **edge** (two points over time), nothing tells an
effect how **big the weapon** is, and lifted ground has no kind.

The film stand's blocks:

| Block | Code in the testbed | Written as |
|---|---|---|
| Sparks | `BlastEffects` (spray) | A kind with curves. **Moved to Core in this change** |
| Beam | `BlastEffects` (beam) | A kind with curves, one fixed picture |
| Flash over the view | `BlastEffects` (flash) | A kind with curves |
| Trails and slash arcs | `TrialRibbon`, `TrailSweep` | A layer, fed by code, bands fixed in a film sheet |
| Afterimages | `Echo`, `FrozenPose` | A kind; takes the pose from a hidden static |
| Damaged ground | `Paving`, `PavingStand` | Code with fixed numbers, outside the engine |
| Contact cues (cut, flare, pin, chip, puff, warm, loot) | `ContactCues`, `ContactPaint` | Code, own mesh, film clock |
| Barrage | `Barrage`, `BarrageTake` | A staged scene |
| Slash volumes and floor light (cage, field, chord) | `CourtLight`, `CourtRenderer` | Stage cues |
| Screen treatments, scene distortion | `ScreenCues`, `Fracture`, `FracturePass`, three post shaders | Kinds `lens` and `fracture`, shaders of the stand |

`ContactPaint`, `BarrageTake` and `CourtRenderer` were read for their shape only. The issue of
each begins with a closer reading.

## 2. Which blocks become kinds, and in what order

The order follows the owner's list: what a weapon does first.

| # | Kind | From | Is | Needs from the engine |
|---|---|---|---|---|
| 1 | `slop_core:sparks` | spray | Glowing sparks that stay where they were shed | Nothing. **Done here** |
| 2 | `slop_core:ribbon` | `TrialRibbon`, `TrailSweep`, Combat's `Ribbon` | The way an edge has gone: bands across it from tip to grip, each with paint, width, fade | An edge to follow (below) |
| 3 | `slop_core:rubble` | `Paving`, `PavingStand` | Lifted and tilted ground, chips and dust ([section 4](#4-damaged-ground)) | Nothing new: the ground sampler and `surface` are there |
| 4 | Files only: slam, crack, drag line, contact sparks | marks, rings, bursts, sparks | Effect files in Combat for impact 1, 2 and 3, and the drag line as a `mark` with one arm fed along the path | The value `weapon` (below) |
| 5 | `slop_core:beam` | beam | Light between `at` and `far`, or of a fixed `length` when there is no `far`: core, spill, width as a number, own picture | `far`, which the format has |
| 6 | Files only: the contact cues | `ContactPaint` | Cut and flare become a short `ribbon` or `beam`, chip a `burst`, puff and warm a `burst` of dust, pin `sparks`. `loot` is a film prop and is dropped | What is left after trying becomes one small kind, not seven |
| 7 | `slop_core:echo` | `Echo`, `FrozenPose` | Afterimages of a body | The pose handed over with the call instead of a static; a cost that fits ([section 6](#6-cost)) |
| 8 | `slop_core:flash` | flash | Light over the whole view | Own view only, never for others; bound to *Hide Lightning Flashes*; off by a setting |

Slash volumes and floor light need no kinds of their own once 2 and 5 exist: a chord is a `beam`
between two places, a field is rings, discs and marks, a cage is beams. They are checked in
step 5 and move as files.

Not promoted, see [section 5](#5-what-stays-a-film-tool): the barrage as a scene, the screen
treatments and the scene distortion.

### An edge to follow

A ribbon needs two points at every moment, sampled finer than ticks, also a little in the past.
Combat already knows this for every blade (`Run.track`, `Seen` with the last ten ticks), and
bosses give it through `MoveView.at`. The engine gets one addition, client side:

```java
/** Where an edge is at a time in ticks: its inner end and its tip. */
interface Fx.Edge { Vec3[] at(double time); }

Fx.Local Fx.play(world, effect, point, yaw, once, strength, surface, values, edge);
```

A layer reads it as `FxDraw.edge`. Without one, a `ribbon` follows `at` and `far` of its file,
tick by tick with the engine's `trail`, which is enough for a bone of a mob. `TrailSweep` moves
to Core with the ribbon: it samples twelve times a tick and splits where the path bends, so a
fast turn stays round. The path is never drawn from a shape in a file: a ribbon without a path
draws nothing.

Combat's own `Trail` stays as it is until the ribbon shows the same swing at least as well, side
by side on film. Then its style files become effect files. This is the last step for trails, not
the first.

## 3. How a move names an effect

Combat's cue format stays. It gains two `at` words and the effect gains two values.

```json
"cues": [
  { "tick": 4, "until": 9, "file": "slop_combat:trail/heavy", "at": "edge" },
  { "tick": 4, "file": "slop_combat:contact/sparks", "at": "contact", "on": "hit", "strength": 0.6 },
  { "tick": 0, "file": "slop_combat:ground/slam", "at": "ground" },
  { "tick": 2, "until": 12, "file": "slop_combat:ground/drag", "at": "drag" }
]
```

| Trigger | Written | Fires |
|---|---|---|
| A mark in the clip | `tick`, with `until` to follow | At that clip tick, as today |
| Contact | `"on": "hit"` | At the first confirmed damaging hit from that tick, as today |
| Ground | `"on": "ground"` or `"at": "ground"` | When the blade or a landing meets the floor, as today |

| `at` | Gives the effect |
|---|---|
| `main`, `off`, `grip`, `tip`, a number, `feet`, `ground` | A point, as today |
| `edge` *(new)* | The blade's solid section as an edge, from the same track the server sweeps. For `ribbon` |
| `contact` *(new)* | The place of the hit from `ContactMessage`, instead of the blade's point at that time |
| `drag` *(new)* | The point where the edge is within reach of the floor, dropped onto it; nothing while the blade is in the air |

| Input | Is | State |
|---|---|---|
| `strength` | Setting × cue × impact × contact speed (capped at 1) | there |
| `impact` | 0 to 3, of the move or the weapon | there |
| `normal_x`, `normal_y`, `normal_z` | The face that was struck | there |
| the struck block | For chips, rubble and marks in its texture | there |
| `weapon` *(new)* | The weapon class's scale: dagger 0.5, sword 1, axe 1.25, hammer 1.75, ultra greatsword 2, from the moveset, and a number a pack can change | to build |
| `reach` *(new)* | Blocks from grip to tip of the solid blade, so a ribbon's width and a ring's radius can follow the real weapon | to build |

An effect file names the values it uses, as today. One file serves every weapon: its curves
read `weapon`, `reach` and `impact`.

```json
{ "kind": "slop_core:ring", "speed": 0.3, "width": 0.35,
  "radius": { "by": "impact", "points": [[1, 0], [2, 1.5], [3, 3]], "times": { "by": "weapon", "points": [[0.5, 0.6], [2, 1.2]] } } }
```

**Defaults by weapon.** A moveset may name default cues by trigger (`swing`, `contact`,
`ground`), used by every move of that weapon that has none of its own. So a new weapon kind gets
its effects from one place, and a special move overrides them. Stock weapons get no cues until
the owner has seen the films: this plan changes no shipped move.

**Bosses, mobs and spells** use the same files through `Fx.play`, `Fx.once` and `Fx.attach` on
the server, with `strength` and the surface, as Morwenna's effects do. Nothing in a file knows
that Combat exists.

## 4. Damaged ground

Today `Paving` is a function with fixed numbers and a seed, drawn by `PavingStand` outside the
engine. It becomes the kind `slop_core:rubble`.

| Key | Meaning | From today's fixed number |
|---|---|---|
| `radius` | Blocks from the impact to the farthest lifted tile, a number, 8 at most | 3 |
| `hollow` | Blocks around the impact that stay flat | 1 |
| `ragged` | 0 a clean circle, 1 a torn edge | 0.35 |
| `lift`, `lip` | Blocks a tile jumps at most, and how high its rim stays until it settles | 0.63 to 0.95, 0.14 to 0.37 |
| `tilt` | Degrees a tile leans away from the impact per block of lift | 7 to 22 |
| `delay` | Ticks by which each block of distance rises later | 0.22 |
| `duration`, `settle` | Ticks until it lies flat again, and over how many of the last it sinks | 42, 5 |
| `chips`, `throw`, `chip_size` | Small pieces thrown, how high, how large | 48, 0.45 to 2.1, 0.04 to 0.125 |
| `dust`, `dust_color` | Puffs, and their color | 230, fixed violet |
| `falloff` | How fast lift and tilt drop with distance | none today |
| `seed` | Left out: worked out from the struck block's position and the effect's number | fixed in the cue |

Numbers may be curves, so `radius` and `lift` follow `impact` and `weapon`.

**It never changes the world.** The tiles are pictures of the real blocks under the impact:
each column's top block is drawn again, lifted and tilted, in its own model, texture and light.
No block is set, moved or hidden, nothing collides, nothing is saved. A tile is only lifted
where the block is a full block or a bottom slab with air above, no block entity and no fluid,
as the stand does today. Other columns stay flat, so a chest, a sign or water never jumps.

One thing to solve in its issue: under a lifted tile the real block still shows. The stand
gets away with it because tiles rise only a little and settle. The kind draws a dark `disc`
under the lifted ring by itself; if that is not enough on film, lift stays below half a block.

**Cleaning up.**

- The kind needs a finite `life`. A file without one is a mistake and is left out.
- It is over when its file's life is over. The owner's approved times stand: marks close after
  3, 6 and 8 seconds for impact 1, 2 and 3. The lifted tiles settle within the first two
  seconds; what stays that long is the `mark`.
- A tile is sampled anew every tick. If its block is broken, replaced or covered, that tile
  lies flat at once.
- Leaving the world, changing dimension, a pack reload and a disconnect clear every effect, as
  today. Nothing survives a restart, because nothing was written.
- It counts in the ground budget. At the limit the oldest fades, as marks do.

**Several players.** There is nothing to keep in step but the start, and that exists.

- A player's move: the server confirms the ground contact and sends `GroundMessage` to the
  attacker and to everybody who sees them, with place, face, block, impact and time. Each game
  plays the file locally. No game is believed: the message comes from the server's sweep.
- A boss or a spell: `Fx.play(level, effect, at, yaw, remembered, strength, surface)`. Who comes
  near within `remembered` ticks gets it at its age.
- The same picture for all: the seed comes from the block position and the effect's number,
  both in the message, and every shape is worked out from the age alone. A late viewer sees it
  where it has got to; a player's old marks are not replayed to who joins, as today.
- A player without the mods sees nothing and loses nothing.

## 5. What stays a film tool

| Stays in the testbed | Why |
|---|---|
| Camera, stage, actors, costumes, props, `Film`, the shot scripts | Tools of the films, the customer of the later cinematics tool |
| The barrage as a scene | Choreography. Its shots become `beam` and `sparks` files |
| Screen treatments (`lens`) and scene distortion (`fracture`), with their post shaders | They need shaders of our own, which a shader pack replaces or ignores ([how it is drawn](../effects.md#3-how-it-is-drawn)); they act on the whole picture, not on a weapon; and they flash. See question 2 |
| `loot` among the contact cues | A prop of one film |

The film cues call the promoted kinds as each one moves, so the stand keeps working: the
sunburst study plays Core's sparks from this change on.

This differs from the issue's "done when" in one point: the issue wants no kind left in the
testbed, this plan leaves `lens` and `fracture` there. That is question 2.

## 6. Cost

Nothing below is a limit yet. The numbers are worked out from the code or taken from the
experiment; none was measured for this note.

| Kind | Cost | Source |
|---|---|---|
| `sparks` | 4 vertices a living spark; half at level 1, a quarter at level 2. The example 192, the film stand's sunburst up to 9 480 | counted |
| `ring`, `disc`, `mark`, `burst` | As [Effects](../effects.md) says; a burst shares 48 pieces | counted earlier |
| `ribbon` | About 12 samples a tick × ticks of life × bands × 4 vertices: a three band trail of 6 ticks about 860 | worked out |
| `rubble` | One block model a lifted tile (up to 28 at radius 3), 24 vertices a chip, 4 a puff: about 2 700 at the stand's numbers | worked out |
| `echo` | 22.6 ms for twenty in the experiment: more than a whole frame at 60 FPS | measured in the experiment, on its machine |

**Budget to aim at**, to be confirmed by measuring: twenty effects of one kind at once add less
than 1.7 ms to the mean and to the 95th percentile of the frame time on Particles: All (the
"noticeable" line of the stress test), and no single effect of a player's move draws more than
2 000 vertices at level 0. A file for a boss may go higher, as there is one boss.

**How it is measured.** `/slop effect stress` gets one scene per promoted kind with twenty
instances, beside the empty scene, on all three Particles settings. It writes FPS, mean, 95th
and 99th percentile, client CPU per frame and vertices to `effects-<time>.csv`. Each promotion
names its row from a quiet machine with a real graphics card in its pull request; a run on the
build machine without one counts only for vertices and CPU. A kind over the line gets a lower
level of detail first, then a cap, then stays off for players' moves.

`echo` does not move before it meets the line: twenty at once is what five players with a
four-image dash give.

## 7. Follow-up issues

Each is one agent's work. Kinds first, Combat after, the stand last.

1. **Stress scenes for promoted kinds.** A scene of twenty `sparks`, and the pattern for the
   next kinds; first real numbers into this note.
2. **`slop_core:ribbon` and `Fx.Edge`.** The ribbon kind with bands as data, `TrailSweep` into
   Core, the film stand's ribbons on it. Film beside today's trail.
3. **`slop_core:rubble`.** Damaged ground as a kind as in section 4, with tests for the same
   picture from the same message, the stand's `paving` cue on it. `Paving` and `PavingStand` go.
4. **The values `weapon` and `reach` for cues.** Moveset field, both values at every cue, kit
   and docs.
5. **Cue places `edge`, `contact` and `drag`.** In Combat's cue format and the kit.
6. **Default cues by weapon in a moveset.** Off for stock weapons until approved.
7. **Effect files for impacts 1 to 3 and the four examples on trial moves.** One trail, one
   contact, one ground damage, one shockwave; a film of each. Needs 2 to 5.
8. **`slop_core:beam`.** With `far` or a `length`; the stand's beam, chords and cages on it.
9. **Contact cues as effect files.** Cut, flare, pin, chip, puff, warm; `ContactPaint` goes.
10. **`slop_core:echo`.** Pose handed over, cost under the line first, then the stand on it.
11. **`slop_core:flash`,** if question 2 allows: own view only, bound to the flash setting.
12. **Combat's trails onto `ribbon`.** Only when the film shows it is at least as good.
13. **Wiki: the effects page lists the kinds.** When the wiki is no longer paused (#641).

## 8. Questions for the owner

1. **How large is damaged ground by weapon?** Recommended: it follows the impact of the move,
   scaled a little by the weapon. Dagger: nothing, ever. Sword and axe: a crack up to half a
   block, no lifted ground. Hammer: lifted ground 1.5 blocks around an ordinary heavy blow, 3
   blocks for the vault slam. Ultra greatsword: 2.5 blocks for the flip slam, and a scored line
   where it is dragged. Nothing a player does lifts ground beyond 3 blocks; bosses may.
2. **May the screen treatments and the scene distortion stay film tools?** Recommended: yes.
   They need shaders of our own, vanish or break with a shader pack, and are finish on the whole
   picture, not a weapon's effect. The testbed then keeps two kinds, against the issue's wording.
   The flash over the view comes last and only for the player's own view.
3. **Should weapons get their effects from one default list per weapon kind,** with single
   moves overriding it? Recommended: yes. A new weapon then has trails, sparks and ground
   effects at once, and stock weapons stay as they are until you have seen the films.
