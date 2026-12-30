# Drawing moves

A drawing is a glTF. The compiler turns it into the two files the game reads: the clip for the picture and the blade path that server, picture and trail share. [combat-engine.md](../../../docs/combat-engine.md) says how they are used.

| Folder | Compiled by | To |
|---|---|---|
| `clips/<pack>/<id>.gltf` | `./gradlew :mods:combat:compileClips` | `src/main/resources` |
| `test/<pack>/<id>.gltf` | `./gradlew :mods:combat:compileTestClips` | `src/gametest/resources` |

The stock sword and Passing Cut keep their original `main` sweep. The drawing
applies `main_roll` around local +Z after sampling that sweep. This extra
track only turns the edge in third person. Rolling each key before interpolation
would also move the tip between keys. For a new drawing, use the solver's
roll directly in the blade frame.

Commit the results too. A test fails if they don't fit the drawing.

## Sketch a sword cut

From the repository root, use Python 3.10+, the repository JDK and the film stand's
ffmpeg (set `FFMPEG` if it isn't on PATH).

```sh
art=mods/combat/art
python3 -B "$art/sketch.py" bake "$art/test/dash.py"
python3 -B "$art/sketch.py" bake "$art/test/dash.py" --context back --left
python3 -B "$art/sketch.py" bake "$art/test/dash.py" --all
python3 -B "$art/sketch.py" play "$art/test/dash.py"
```

The first call runs `:mods:combat:prepareSketch` through Gradle. Run that task
again after changing Java, switching checkouts or updating dependencies.
`SLOP_GRADLE` can name the stand's Gradle wrapper. The warm loop runs the
compiler and renderer in headless Java without starting Minecraft.
Use trusted Python files only. One file exports a variable called `move`.

Try this in `mods/combat/art/test/reversal.py` and run the first command
with that filename. The right hand winds left for four ticks. At six it
passes low across the middle. The point goes wide right and the hand
returns to guard by fourteen.

```python
from kit import Motion, Move, key

move = Move((
    key(0, "guard"),
    key(4, "coil", "wind"),
    key(6, "cross", "pass", blade=(0, -8)),
    key(8, "reap", "pass"),
    key(14, "guard"),
), live=(4, 8), versions={
    "still": Motion(),
    "forward": Motion((0, .5), plants=(("right_toe", 0, 4), ("left_toe", 8, 14))),
    "low": Motion(sink=1, edits={6: dict(lean=30)}),
}, markers={"ring": 6})
```

* Times are quarter-tick multiples on a single clock. Begin at zero. End on
  the same pose after danger so a buffered repeat catches. The profile gives
  light a repeat window from the end of danger to the last key, no late bridge.
  `markers` are cosmetic. The gameplay entry is `catch` at zero.
* The first version runs by default. `versions=CONTEXTS` gives still, forward,
  back, side, airborne, crouched and sprinting. Change one with
  `CONTEXTS | {"forward": Motion((0, 1))}`. A motion can change any key by
  tick, lower hips by `sink` pixels, add `lean` degrees, tuck knees by `tuck`
  pixels, and step (left, forward) in blocks during the live interval. The
  graph and support take the same quarter-tick samples. Tuck assumes an
  existing jump. Use a [movement table](#build-a-movement-table) to route
  openers and returns, including crouch.
* `plants` names toe or heel, start, end and optionally plant, pivot, slide
  or release. Gaps are free. By default the right toe drives until danger
  and the left catches at the end of danger. Tuck defaults to both free.
  The solver aims at the middle of a plant in room space. If the packed
  foot slips, shorten the plant, reduce the step or soften the twist.
* `key` takes a tick, a pose name, the ease **into** it and overrides. Use
  `wind` to accelerate, `strike` for a fast start, `pass` through contact,
  `over` to go beyond a target and brake, `settle` for a soft stop.
  `cut(4, 6, 14)` builds a guard, draw, cross, bury, overshoot and return.
  Change `chamber` and `follow` by name. See [the vocabulary](kit/__init__.py).
  For a different style pass `style=SWORD | {"guard": my_pose}` to Move.
* In a Pose, height is hip pixels. Twist, lean and bank turn the chest.
  Arm and free are heading right, dip, elbow plane and fold. Blade points
  are heading right and elevation in degrees. The grip solver shares the
  wrist correction with the arm. The compiler derives the exact path from
  the result. Eye gives fist right, up and ahead in blocks, then blade
  heading and elevation. It has its own elbow solve. Only the world path hits.
* Read `build/sketch/<filename without suffix>/<context>/report.txt`.
  Beside it are the glTF source, assets and data trees, a three-beat
  `sheet.png` and a quarter-speed `quarter.mp4`. Red marks the sword side,
  blue the free side. Gold steel means live. Dots trace the last tick.
  `--left` mirrors both views through the engine. Use the same right-handed
  files for either arm. P1 checks the packed grip and feet. A sampled
  torso capsule warns about self-intersection. This rehearsal omits terrain,
  armor, camera effects and actual accepted travel.
* `play` bakes first, stages a temporary light-only iron sword trial,
  uses the stand's two quick cameras and records three stills around the middle beat per view in
  `testbed/run/shots/screenshots`. Use a disposable BossShots world.
  For a queue use `--helper path/to/ask.py`. Pick one context and use
  the client's main arm setting. Neither command installs a stock move.
  Each pack uses the same sketch ID and the stock straight sword calibration.
  The generated resource pack replaces the iron sword model while loaded.
  Its original box model and the preview share [one outline](kit/StudySword.java).
  The grip-to-tip distance comes from the straight sword calibration at base
  length. The rear camera sits eight blocks away. Compare its colour view
  with the black silhouettes at first live, midpoint and end of danger.
  The preview solves standard arms, waist, knees and planted feet on a
  clear floor with full requested travel. A line marks floor height at
  the root. A foot nearer the lens can project below it.
* Run `python3 -B -m unittest discover -s mods/combat/art/test` for the Python checks.

## Build a movement table

```sh
art=mods/combat/art
python3 -B "$art/sketch.py" set "$art/test/phrase.py"
cat build/sketch/phrase/set/report.txt
```

[phrase.py](test/phrase.py) is a two-tap trial. Each named row of `steps`
is one light press, in Python insertion order. Give every row the following
columns, listed here in dispatch order.

```python
dash = .8
steps = {"one": dict(
    roll="fallback one forward", rising="spin.py", falling="hop.py",
    landed="fallback one still", crouch="sweep.py", sprint="dash.py forward",
    back="carry", left="carry", right="mirror one left", forward="carry",
    still="dash.py still",
)}
```

* A filename relative to the table chooses that drawing's first version.
  Add a space and the version name to pick another. An authored file can
  serve several cells. Choose a different file for a different strike.
* `carry` gives Still a directional step, leg lift and lean. It works for
  forward, back, left, right and sprint. The dash covers 0.5 to 1.5 blocks
  in the last six ticks of load or less. Set `dash` in blocks. The strike
  keeps its clock and facing. Adapt plants if a foot lifts or slides.
* `mirror one left` reflects the cut and sideways step while keeping the
  grip in the main hand. It generates a distinct clip. The client's own
  left-handed setting still applies once, to the entire result.
* `fallback one rising` reuses that cell's clip and support unchanged.
  The destination gets its own node so the next tap advances from the
  current row. Do not send held directions to a stationary strike.
* Check `report.txt` for each authored, carried, fallback or missing cell.
  A missing reference or a cycle fails the command. The engine accepts
  up to 64 nodes, enough for five full rows of eleven cells.
* `data/sketch/slop_combat` contains the graph, profile, manifest, paths,
  supports and iron sword trial. `assets` holds the matching clips, supports
  and study model. Openers sample row one. Every light return samples the
  following row at dispatch, wrapping after the last. Graph links describe
  connectivity. The ordered profile exits select the attack. These are
  light-only sketch packs with trial damage and timing. Test one at a time.

## Pose a turn or a step

```python
from kit import Move, corkscrew, cut, drag, flip, low_sweep, lunge, spin

move = Move(cut(6, 7, 14), (6, 8), {
    "level": spin(), "over": flip(), "twist": corkscrew(),
    "advance": lunge(.8), "trail": drag(6),
})
low = Move(cut(6, 7, 14, "coil", "reap"), (6, 8), {"low": low_sweep(6, 7)})
```

The helpers return Motion values. Any weapon can use them. The three turns
rotate the pelvis, trunk, head, limbs and grip together. They tuck free
feet, take up to eight ticks and finish at the live midpoint. Allow enough
load to open danger in the last quarter turn. They assume air and add no
launch or camera rotation. Change `tuck` in pixels, use `reverse=True` or
supply `edits` by tick. [spin.py](test/spin.py) shows a different load.

Lunge throws the chest behind a step before the hit. Drag trails the point
at the named load key. Low sweep sinks the body and changes the named load
and crossing keys. Tune the grip and contact times to the drawing. The
trial exporter supplies one straight sword and a separate eye drawing.

## By script

`bake.py` has curves, turns, arms, legs that stand on the ground, and the writer. It needs only Python 3. `test/cross.py` is a small example, `clips/sword.py` the sword's whole phrase with feet that stand and an own view: `python3 mods/combat/art/test/cross.py` writes its glTF. Kinds that share a blow share its curves in the script; each kind still gets a clip of its own, as length and beat differ.

## With any other program

Bake it down to this:

- glTF 2.0, one buffer inside the file, linear keys, at most 4 MiB. Time begins at 0, 20 ticks are a second.
- Nodes without children, scale or a rest turn. +X is the player's left, +Y up, +Z forward.
- One animation for the body. Each of these nodes turns: `hips`, `chest`, `head`, and with `_r` and `_l`: `arm`, `elbow`, `leg`, `knee`, `blade`. Leave `blade_l` out for a single weapon. Turns are in the body's space, but elbows and knees bend about X from the part above them. Limbs hang down at rest.
- `hips` also moves, in units of 16 of the model's pixels above the ground.
- A blade points along -Z, with its flat side to X, and has its keys when hips, chest and arm have theirs. Where its fist is follows from the arm.
- Optional: a second animation called `own` for the own view, with `hand_r`, `hand_l`, `elbow_r`, `elbow_l`. Hands are the closed fists in blocks from the eye, and turn with the blade along +Z. An elbow's place says where the arm comes from. It is a wish: the closed fist holds a weapon within 28° of square to the forearm, and the game turns the forearm if a drawing asks for more. Keep the wish close to that, or the arm swings about by itself.
- Outside, the game puts fists and weapons on the blade path. If one is out of the arm's reach, the shoulders and then the hips go after it. A drawing that needs this by more than 6 pixels fails a test, with its node and tick.
- A node called `track_<name>` with a place and a turn becomes a path of its own: a thrown weapon, a claw, a tail. Along +Z, in blocks from the feet. A file may have only these, for a creature.

What isn't right is refused with the reason.

## Support for version 2

[The test drawing](test/support.py) holds one implement in two hands. Run
`python3 mods/combat/art/test/support.py` to rebuild its unit test fixture.
For a new drawing pass `support=support(...)` to `bake`. Without that argument the
compiler emits only the existing path and SLCP v1 clip. With it, the glTF carries
`extras.slop_support` and the compiler also writes
`data/<pack>/slop_combat/support/<id>.json`. Use that ID in the node's
`motion.support`. No weapon opts in by shipping this file.

Use clip ticks throughout, including across nodes. The input becomes the sidecar's
`art` object. Use version 2 and supply all the following fields, even empty maps.

* `root(t)` returns cumulative position and turn from the start of the room drawing.
  Start at the origin. Use the same function to subtract travel when drawing the legs.
  For a node's travel take differences from its start. Do not add travel to the blade path.
* `spans` lists `point`, `mode`, `from`, `to` for each foot in time order. Cover each
  foot from zero to the end without gaps. The point is `left_heel`, `left_toe`,
  `right_heel` or `right_toe`. Use `plant` for load, `pivot` for turning about the point,
  `slide` for deliberate travel and `release` for a free foot. Switch at the named tick.
* `sockets` maps each held hand (`main` right, `off` left) to a path track name and
  a function of time returning a position and turn in that track's grip space.
  In JSON each value has `track` and `offset`. Use zero offset and identity rotation
  at the primary fist. For a second hand on the shaft use the same track and draw
  its offset, including any slide. For twins use separate tracks.
* `strike` and `solid` map section names to capsules with `track`, local xyz
  `start` and `end`, and `radius`. +Z follows the implement. Include harmless
  shaft in the solid check. Match the profile's surface and solid names.
* `entries` maps gameplay names to clip ticks. `cosmetic` is a separate map for cues.
  Checking whether an entry skips danger, needs a bridge or matches another node
  requires the graph and belongs to bundle validation.

The compiler derives `pelvis` and `feet` (the four named points) from the packed
clip, relative to the root. Heel and toe are the centres of the sole's back and
front edges. All transforms use quarter-tick rows
`[tick,x,y,z,qx,qy,qz,qw]`, blocks and unit quaternions. +X left, +Y up, +Z forward.
One source hip unit is 16 pixels, so multiply by .9375 to get blocks. The sidecar
has already done this. Mirror once on playback.

Read with `Support.CODEC`. Run `SupportBake.validate(support, clip, path)` with the
unpacked SLCP and matching path. It checks eighth ticks and marker and span boundaries,
including both ends of a plant. Allow one model pixel of grip or body position error,
two degrees of body rotation error, one pixel of height change for a loaded point and
three pixels of drift per plant or pivot. These are drawing checks. A wall, moving
floor or jump still needs playback checks against the accepted movement.

## First-person companions for version 2

The test profile in [eye_profile.py](test/eye_profile.py) uses the stock sword graph.
Only the local hands change. The client looks up two optional SLCP v1 clips by
the node's clip ID and node name. For clip `slop_combat:sword`, node `middle`,
the files under `assets/slop_combat/slop_combat/clip/` are

* `eye_v2/sword/middle.clip` for the ordinary cut
* `eye_v2/sword/middle/shield.clip` for both hands with a vanilla shield in the off hand

Only the second takes over the shield. Without it the plain cut still works and an
untracked occupied hand stays with the game. Without either the existing embedded
`own` animation or path estimate plays, including its turn with the body. Item use
and scoping still take priority. A brace is a drawing and grants no block or cancel.

A3 should bake the four `own` tracks described above. Draw right-handed once.
Use clip ticks from zero through at least `from + ticks` (8–21 for the middle).
Keep the same clock through recovery. The last key holds beyond the drawing.
Match the preceding catch, the next pickup and the rest span. The renderer uses
the existing blend and grip limits, mirrors once and skips the body yaw offset.
For the shield, +Z runs up the handle and −Y faces out through the plate.
The compiler still requires a body. Install only the companion clip from that bake,
never its path. No companion body, support or damage data is read by this lookup.

To reproduce the trial, run `python3 -B mods/combat/art/test/eye_profile.py`
with the study's dependencies and run Combat's `OwnHoldTest`. For a local client
pack put the middle and shield files from `mods/combat/build/eye/` at the paths above.
For the test catch also install `wrath.clip` as
`eye_v2/sword/wrath.clip` and `eye_v2/sword/wrath/shield.clip`. This bridges
the last three ticks of wrath into V6 and holds it through the gap between
taps. Without it the stock recovery can carry the sword across aim on entry.
Leave all four out of the release. Compare two taps with a diamond sword, first
alone and then with a shield, in both main arm settings. The test ending
folds at middle tick 4 whenever the shield is equipped. It exercises no guard input.

## Draw a stance

Keep the usual animation file, including `light`. Add `locomotion` at its
root for solo play or inside `pair` for two weapons. For example, this
fragment gives a sword two steps and a resting pose.

```json
{
  "locomotion": {
    "rows": [{"when":["moved"],"pose":"walk"},{"pose":"rest"}],
    "poses": {
      "rest": {"base":"ready","pose":{"empty_arm":[-112,72,0,22]}},
      "walk": {"cycle":[
        {"phase":0,"pose":{"hand":[6,13,4],"view_hand":[0.5,-0.4,0.8]}},
        {"phase":0.5,"pose":{"hand":[6,13,1],"view_hand":[0.5,-0.43,0.8]}}
      ],"variants":{"shield":{"pose":{"hand":[7,14,3]}}}}
    }
  }
}
```

* Give 1–64 local names using graph spelling. The optional file rows follow
  [the profile rules](../../../docs/combat-engine.md#context-stances).
  Object bindings supply their own rows. Without a profile the plunge threshold is 3 blocks.
* Each pose takes `base` (`ready` by default or `fight`) and exactly one
  `pose` or `cycle`. Use 2–16 strictly increasing phases from 0 up to but
  excluding 1. The last returns to the first. Every key overlays the same
  base. One cycle spans a pair of steps. Set `period` to 1–1200 game ticks
  for a timed cycle such as breathing. There is no live span.
* Use the [drawn animation channels](../README.md#drawn-animations) for body
  and eyes in the same key. `empty_arm` gives heading, dip, elbow plane and
  fold in degrees. Zero fold leaves the solver in charge. It applies only
  to a free arm. Keep its fist near the hip and below the own view.
* A pose can also supply `fight`, `block` and `perfect` over the corresponding
  set targets. Without these, the carry stays in a fight and guard uses the
  normal set. Each variant replaces the entire pose definition. Solo accepts
  `free`, `support` (two fists on one weapon), `shield` and `occupied`.
  Paired art accepts `pair`. A missing variant inherits its section's common
  pose. Draw both weapons and their view channels in the pair section.
* Pass `animation="trial:load", drawing=animation_dict, rows=rows` to
  `kit.export.bundle`. The writer stages the animation once and hashes the
  bytes it wrote. The revision includes the rules. Keep the manifest stance
  scalar even when the binding has rows.

### Try the stance pack

From the repository root run
`python3 -B mods/combat/art/test/stances.py testbed/run/shots`. In a new
BossShots world include `1 packs file/stance921` and `15 pack stance921 on`.
Allow time for reload. The iron sword gets the stock moves under a separate
style so guard reply manifests keep the original animation bytes. Try an
empty hand, a shield, then a torch. Use a two-handed hammer and two daggers
for the other layouts. The dagger uses temporary sword light tracks.
The hammer keys are the seven carry targets exported with `stance(p)`
from the #903 study. They have no attack or support intervals. These are
review fixtures. Remove the two `stance921` folders for stock play.

To check a v2 binding separately, run `:mods:combat:prepareSketch` and
repeat the Python command with `--bound`. Use `bound921` in both stand
commands in a fresh world. This trial uses one kit cut, the study sword
and the same stance keys. The light graph is `sketch:cut`, the animation
is `stance_trial:load` and the ordered rows live only in the profile.
Remove both `bound921` folders after review.
