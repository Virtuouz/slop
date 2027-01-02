# Drawing moves

Read the [animation directive](../../../docs/animation/creative-constitution.md)
first. Draw the full performance, watch it through the links and have someone
else look at it without an explanation. Set gameplay marks from that motion.
This exporter still needs provisional marks. Change them as the drawing evolves.
All timing, height, travel, return and fast-start targets here are withdrawn as
creative requirements, including the sword, roll, guard and hammer examples.
The [audit](../../../docs/animation/hammer-audit.md) identifies current code
limits. The [plan](../../../docs/combat-animation-upgrade-plan.md#withdrawn-authoring-rules-and-where-they-came-from)
lists the old budgets and their origins.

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

For an eased vault and the limits of the packed format see [flight](../../../docs/combat-flight.md).

Use [marks.py](marks.md) to draft editable move timings and steps from a finished
drawing. The guide compares both trial chains and the sprint vault with their hand-set marks.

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

* Begin at zero and end on a quarter tick. Interior keys may fall between
  samples. End in the pose the performance needs. For a seamless repeat,
  match the first pose. Danger may reach either endpoint. See the
  [illustrated review and technical limits](gates.md).
  The default light repeat window runs from the end of danger to the last key.
  `markers` are cosmetic. The gameplay entry is `catch` at zero.
* Set `impact=0` through `impact=3` on `Move` for the maximum ground impact.
  Omit it to inherit the weapon's [default](../../../docs/combat-engine.md#ground-contacts).
  Contact comes from the live sweep or landing. No marker is needed.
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
  and the left catches at the end of danger. Tuck, turn and explicit
  travel default to both free. For any move use
  `plants=(("left_toe", 0, end, "release"),)` to release both feet.
  The compiler checks every declared plant against the packed foot.
* `key` takes a tick, a pose name, the ease **into** it and overrides. Use
  `wind` to accelerate, `strike` to decelerate, `pass` through contact,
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
  Beside it are the illustrated `review.html`, source, assets, data, a three-beat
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

### Bend the middle of a move

Give a pose or key `waist=(twist, lean, bank)` in degrees. Like the chest, the
waist turns from the facing of the drawing. Positive values turn right, bow
forward and tip the top to the left. For example, `lean=-78, waist=(4, -30, 0)`
spreads the arch across both joints. Keep the arm directions you want in the
drawing's space. Both shoulder pivots travel with
the chest. The head keeps its own orientation at the new neck position.

The kit writes a body-space rotation named `waist` at the blade sample times.
At keys without a value in that move it follows the chest. Omit it throughout
for the original rig and file layout. The renderer turns from chest to waist
to hips over two four-pixel spans, keeping the two pixels at either end rigid.
Rebake the clip, path and support together when changing the waist. The own
view has separate hands and elbows. Stage those independently.

Compare `art/test/spine.py` with `--context before` and `--context after`.
The three held poses are at ticks 15, 35 and 49. The lift belongs to the
drawing only. The study changes no stock attacks.

## Turn a wrist

Use `wrist=(bend, turn, bank)` for the main fist and `off_wrist` for the other.
The three numbers are degrees in the forearm's local model axes. The kit composes
Y turn × X bend × Z bank. In a straight hanging arm, positive bend tips a grip
pointing forward down the arm. For example, the contact in [wrist_cut.py](test/wrist_cut.py)
uses `arm=(0, 0, 0, 0), blade=(0, 0), wrist=(90, 0, 0)`. The fist turns around
its centre. Draw the blade direction separately. It still sets the item and hit path.
Both hands can rotate on the same shaft, as in [wrist_haft.py](test/wrist_haft.py).

A single key opts that hand into wrist control for the clip. Other keys default to
zero wrist rotation. The arm and blade keep the directions you give them instead of
sharing the old 26° correction. Give `held` and both ends of `swing` the wrist angles
when using those helpers so they also preserve the hand aim. Omit the channel
everywhere to retain the old solve. The kit colours the last two pixels of a turned
fist for inspection. The game deforms the existing skin and sleeves.

Export either or both optional body nodes `wrist_r`, `wrist_l` as local rotations
after the elbow in file axes. Each uses the usual quaternion track through the end
of the clip. Add intermediate keys to specify long turns. The existing track reader
rejects neighbouring rotations over 170°. See [derived arms](#derive-the-first-person-view) for moves without separate hand keys.

```sh
art=mods/combat/art
python3 -B "$art/sketch.py" bake "$art/test/wrist_cut.py" --beats 12 14 16
SKETCH_REAR=-2.22 SKETCH_ZOOM=2.3 python3 -B "$art/sketch.py" bake "$art/test/wrist_haft.py" --beats 4 16 25
```

## Several blows in one drawing

Give `Move.live` one pair as before, a sequence of pairs, or named spans.
For a finished drawing long enough for two sweeps and a slam, try these
provisional marks. Use the actual drawing's timings when they change.

```python
from dataclasses import replace
from kit import Span

move = replace(move, live=(
    Span("low", 29.5, 33, contact=31, sound="minecraft:entity.player.attack.sweep"),
    Span("high", 41.5, 45, contact=43, sound="minecraft:entity.player.attack.strong"),
    Span("slam", 53.5, 56.5, contact=56.5, weight=2,
         sound="minecraft:block.anvil.land", cue="slop_core:burst"),
), leave=56.5)
```

Each span has its own graph ID and profile stroke. Plain pairs in a sequence
get names `hit1`, `hit2` and so on. Positive weights default to one and divide
the node budget, including stagger and wear. Here the shares are a quarter,
a quarter and a half. The contact mark defaults to the midpoint. A mark can
be at either endpoint and never forces a hit. Use `hand="off"` for a paired
weapon's other blade. Existing paired `blows` rows still supply their own spans.

`move.spans` gives every pass. Only the intervals themselves turn the steel gold.
`move.window` gives the first start and last end for step and exit defaults.
Set `leave` earlier to let a link skip later passes. Use `Motion(over=...)` or `travel`
to set the step independently. The graph no longer limits blows to sixteen.
The separate limit on distinct victims per action still applies.

## Effect cues

Import `fx` from `kit`. Add `cues` to a version 2 `Move`, alongside `markers`.
This example uses two [Core effect files](../../../docs/effects.md) from your pack.

```python
from kit import Motion, Move, cut, fx

move = Move(cut(4, 6, 18), live=(4, 8), versions={"still": Motion()}, impact=2,
            cues=[fx(1, "mine:ember", at="main", until=4),
                  fx(4, "mine:ember", at="tip", until=8),
                  fx(4, "mine:ember", at=.75, on="hit", strength=.6),
                  fx(0, "mine:ring", at="ground")])
```

Put `mine:ring` at `assets/mine/slop_core/effect/ring.json`. The kit checks file
existence in the repository's main resources and in unpacked pack folders listed
in `SLOP_FX_PACKS` (use the system path separator). Enable the pack in the game too.
A missing or broken file there logs once and skips the effect. The compiler keeps
the cues under `art.cues` in the support file. Ship its matching asset copy
as for the pose. `review.py` lists the packed cues beside the beats and in the report.

- Times are clip ticks. Without `until`, a cue plays once at that world point.
  With it, the effect follows the socket up to that exclusive tick, the end of
  the visit or cancellation, whichever comes first. Its own file can end sooner.
- Choose `main` (default) or `off` for a fist, `grip` for the weapon origin,
  `tip` for the far end of the solid blade, a number from 0 to 1 along that
  section, or `feet` for the body origin. These use the world drawing even
  in first person. The effect faces the action's yaw. Set layer offsets and
  turns in the effect file.
- `on="hit"` waits for the first confirmed damaging hit from that tick.
  `on="ground"` waits for ground contact. `at="ground"` also puts the effect
  at the exact face touched by the weapon or under a flight landing. Put
  landing cues on the flight clip. The server reports the first face in each
  blow interval. Impact 0, landings below impact 2 and misses play nothing.
  Use a downward cut that actually reaches the floor to test a ground cue.
- `strength` runs from 0 to 10, default 1. The player's `trail` scales timed
  cues and `sparks` scales contact cues. Ground strength also multiplies the
  result by the node or weapon impact times the contact speed capped at 1.
  The effect receives the block state. Declare values named `impact`,
  `normal_x`, `normal_y` and `normal_z` to use the impact and face normal in curves.
- To play at each victim's contact point, set `"cue": "mine:ember"` on the
  graph blow. It also plays at that blow’s reported block contact. This leaves hit rules and ordinary
  reactions alone.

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
  forward, back, left, right and sprint. The dash covers the chosen distance
  in the last six ticks of load or less. Set `dash` in blocks. The strike
  keeps its clock and facing. Adapt plants if a foot lifts or slides.
* `mirror one left` reflects the cut and sideways step while keeping the
  grip in the main hand. It generates a distinct clip. The client's own
  left-handed setting still applies once, to the entire result.
* `fallback one rising` reuses that cell's clip and support unchanged.
  The destination gets its own node so the next tap advances from the
  current row. The report labels a stationary directional fallback.
* Check `report.txt` for each authored, carried, fallback or missing cell.
  A missing reference or a cycle fails the command.
* `data/sketch/slop_combat` contains the graph, profile, manifest, paths,
  supports and iron sword trial. `assets` holds the matching clips, supports
  and study model. Openers sample row one. Every light return samples the
  following row at dispatch, wrapping after the last. Graph links describe
  connectivity. The ordered profile exits select the attack. These are
  light-only sketch packs with trial damage and timing. Test one at a time.

## Chart motion

Use the same JDK and `prepareSketch` as above. From the repository root, run
one command per chain. Each writes a 1280 × 720 PNG and a CSV beside it.

```sh
art=mods/combat/art
python3 -B "$art/motion.py" "$art/trial/hammer/scoop.py" build/review/scoop.png --chain still
python3 -B "$art/motion.py" "$art/trial/hammer/slice.py" build/review/vault.png
python3 -B "$art/motion.py" "$art/trial/hammer/slice.py" build/review/matching.png \
    --chain "one still" "two still@3" "three still@1.5"
python3 -B "$art/motion.py" "$art/trial/sword/slice.py" build/review/sword.png
```

Choose versions of a single Move or cells of a table, including repeats.
Omit `--chain` for the first version, the table's own chain or, failing that,
the standing light rows. Each link runs from its table entry (default zero)
to `leave` if set. The last clip finishes its recovery. Append `@start:stop`
in clip ticks (multiples of 0.125) to override either end, e.g. `"two still@3:12"`.
Use `@0` to see a skipped pickup and `--hand off` for the other blade of a pair.

Read across in clip ticks. These are packed tracks on a level floor, with
fixed aim, no hit stop and no blend. Each CSV row ends an eighth-tick interval.

- Gold follows the centre of the hammer head or the calibrated blade tip.
  Blue follows the pelvis. Both speeds include root movement. Acceleration
  is signed change of head speed per tick, assuming rest only before the chain.
- Roll is the signed twist of each relative rotation about the moving shaft
  (+Z). Net roll adds these increments within clips. A half-turn still counts
  on a two-faced head. Compare the roll gap at a join with the roll rate
  inside each clip before deciding what to redraw.
- Green measures root height above the initial floor and cumulative horizontal
  path length. The lower strips count time above that floor and time with both
  feet released separately. Free feet alone say nothing about actual clearance.
- Pink marks each cut. Align the new root to the old one. Compare the last
  velocity before and first after, keeping the position gap separate.
  A stationary side has no direction. For more than four joins the bottom
  rows plot speed jumps and direction changes against time. The CSV keeps
  all values on the first interval after each join.

These are observations for review. The chart sets no pass marks and cannot
tell which part of a gap the in-game transition will show.

Use [`--take`](truth.md) to record the client path and damage beside the chart.

## Draw a cut the body can hold

[trial/sword](trial/sword) is the sword's first slice, drawn with the parts below.
`python3 -B "$art/sketch.py" set "$art/trial/sword/slice.py" --stage` builds it and leaves it in
the film stand as data and resource packs called `sketch`, bound to the iron sword. Nothing
of it ships.

After `:mods:combat:prepareSketch`, run these from the repository root. Set
`FFMPEG` to the encoder path for the offline sheet if needed.

```sh
art=mods/combat/art
sword=$art/trial/sword
mkdir -p build/film
python3 -B -m unittest discover -s "$art/test"
python3 -B "$art/review.py" "$sword/slice.py" build/review/sword.png \
    --chain "one rising" "two landed" "three crouch" "one rising"
python3 -B "$art/sketch.py" set "$sword/slice.py" --stage
python3 -B "$sword/film_slice.py" > build/film/trial.shots
python3 -B "$sword/film_slice.py" --stock > build/film/stock.shots
```

For the empty-hand comparison, run the two commands below once for each
of `armed`, `tucked` and `balance`, changing `style`. Film each before staging
the next. The armed pass uses the original sketch with no stance override.
The tucked pass holds the fist close. Balance adds a counter-swing and
sets `empty_swing` on the five sword poses.

```sh
style=balance
SLOP_OFF="$style" python3 -B "$art/sketch.py" set "$sword/slice.py" --stage
python3 -B "$sword/film_slice.py" --arms > "build/film/$style.shots"
```

The close cameras face the empty arm. The last three presses are Forward 1,
a second standing light and Crouch 3. Keep the second light in the script
to reach the circle. The target in the hop chain starts 4.2 blocks away,
measured centre to centre before the run.

Give each script to [BossShots](../../../testbed/film/README.md) in a separate
disposable world. Move the first recording out of `testbed/run/shots/film/slice`
before starting the next. The scripts use a rear view about four blocks back,
a closer side view and first person against a stationary husk, with combat effects turned down. Encode each
numbered PNG sequence at 60 fps for normal speed or 24 fps for 0.4×. Check
`ticks.jsonl` on both sides before labelling a take. The trial needs both packs.
If the client joins before the resource pack loads it can initially report
missing clips. Wait for the reload before equipping the sword.

The landing cut takes a tap within four ticks of touchdown. Automatic landing
would spend no tap. The trial uses light returns so each of the four presses
chooses a step. For the standing phrase, tap after danger closes at 7.5 and
6.5 ticks into the first two cuts. Buffered taps leave at 10 and 9.
Standing 1 uses the table option `tap = 2` with a heavy row. A light
settles on release. For a two-tick tap the standing opener picks up at
clip tick 2, so first live still falls 5.5 ticks after down. This is a
fixed entry offset. A longer tap delays first live by the extra time held.
An entry may skip part of a step. The reader rejects skipped danger or launch.
Leave it out for a full wind-up. Links default to the catch. To join two poses, set `entries` in the table file.
Set `buffer` on a Move for a custom early window in game ticks.
Keys are pairs of source and destination node names. Values are node ticks or
gameplay marks. Add marks by original drawing cell, including for fallbacks.

```python
marks = {"two still": {"high": 3}}
entries = {("s1_still", "s2_still"): "high", ("s2_still", "s3_still"): 1.5}
```

For the hammer use `film_slice.py --study buffered --rate 8` and
`links.py --entries` on the take directories. The older `flow` script and
plain `links.py` assume zero offsets. Remove the table overrides to replay it.

Hold through six samples for the heavy at default settings. Try jumping
as you press for the flip, or hold sneak and attack for the upward draw.
During a linked attack the engine checks the movement at dispatch.
The damage is for rehearsal. The graph can warn about balance.

```python
from kit import Motion, Move, full, held, key, swing

HIGH = full(height=11.6, twist=62, hand=(70, -52, 80), blade=(152, 28), feet=((0, 0, 0), (0, 1, -2.5)))
LOW = full(height=8, twist=-62, hand=(-30, 76, 35), blade=(-95, -14), feet=((0, 0, 0), (2, 0, 5)))
keys = (key(0, "guard"), held(3, "strike", **HIGH),
        *swing(5, 7.5, HIGH, LOW, via=(5, 20), parts=5, past=.06, brake=2,
               mid=dict(hand=(10, 55, 25))),
        key(18, "guard"))
move = Move(keys, live=(5.5, 7.5), leave=10, versions={"still": Motion((0, .2), over=(4, 7))})
```

* `swing` keeps the blade on one flat circle through its start, `via` and its end (`arc`),
  at an even pace, so the edge leads. `full` is the guard with your changes. Give the fist
  as `hand=(right, down, fold)` from the shoulder. `square` slides it the least way off the
  blade's line and `grip` picks the elbow, because a closed fist holds the blade within 26°
  of square to the forearm. The hand goes first and the blade follows a quarter turn behind.
  Supply `arm` and `blade` in a pose to choose another line. Inspect the packed grip.
* A Pose also takes `feet` (right then left, pixels left, up and forward of its mark),
  `shift` (hips left and forward) and `head` (degrees right and down). A planted foot stays
  on the floor where it came down while the body travels over it. A free one flies to its
  next mark. The hips sink by themselves as far as a planted leg needs.
* `Motion(over=(from, to))` eases the step across those ticks instead of the live interval.
  `Move(leave=tick)` lets a saved press go at that tick. The rest of the clip stays open as
  the late window, so a chain never waits for the return to guard.
* A table may say `landing = "supported"`. After an aerial cell the next press on the
  ground then takes the Landed cell. `landed` lasts four ticks including touchdown.
* `sketch.py bake file.py --beats 3 5.5 6.5 9.5` draws those ticks as the rows of the sheet.
  `review.py table.py out.png --chain "one rising" "two landed"` draws five beats of every
  cell, the chain as a strip, and writes the counted bars beside it as `out.txt`: load
  against live span, tip speeds, stillness, chest and hips, kinks, edge, flat-floor crossings and grip. A line
  starting with FLAG needs a look.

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
feet by default, take up to eight ticks and finish at the live midpoint. They assume air and add no
launch or camera rotation. Change `tuck` in pixels, use `reverse=True` or
supply `edits` by tick. [spin.py](test/spin.py) shows a different load.

Lunge throws the chest behind a step before the hit. Drag trails the point
at the named load key. Low sweep sinks the body and changes the named load
and crossing keys. Tune the grip and contact times to the drawing. The
trial exporter supplies one straight sword and a separate eye drawing.

### Turn around a joint

[turns.py](test/turns.py) rehearses a forward flip, a sideways wheel and a
fall that ends on the back.

```sh
art=mods/combat/art
python3 -B "$art/sketch.py" bake "$art/test/turns.py" --all --beats 4 9 12 15 20 25
```

```python
from kit import Attitude, Motion, Turn

twice = Motion(turn=Turn((
    Attitude(0),
    Attitude(5, pitch=74, yaw=180, winding=True, ease="wind"),
    Attitude(11, pitch=74, yaw=540, winding=True),
    Attitude(16, yaw=720, winding=True, ease="strike"),
), pivot="hips"))
```

- Times are clip ticks. The first and last attitudes hold outside their keys.
  The incoming key chooses the ease and path. By default quaternion interpolation
  takes the short arc, so yaw 170 to -170 travels 20 degrees. With `winding=True`
  the signed degree values run continuously, including every revolution.
  Compose yaw about the body's length, then roll, then pitch. Positive yaw
  turns right, roll tips the head left and pitch tips it forward.
- Choose `hips`, `feet` (between soles), `foot_r`, `foot_l`, `hand_r` or `hand_l`.
  The turn leaves that point where the underlying pose put it. To pivot on a
  planted grip keep that fist still in world space. Changing its underlying
  position moves the pivot too. Feet default to released. No tuck is required.
- `Attitude.lift` raises just the drawing in pixels. For player movement use
  `Motion.step` or supply `travel` rows of tick, height and forward distance
  in blocks. With a Turn these rows carry the drawing and retain the sideways
  step. Collision follows accepted travel upright. The weapon follows the
  rotated grip. Set [`hurt=True`](../README.md#taking-hits-in-a-drawn-pose)
  on the move to let incoming attacks follow the turned body too.
- First person turns both hands and elbows together around the selected hand
  or an authored `Turn.eye` point (left, up, forward in blocks from the eye,
  default `(0, -.25, .8)`). The camera stays level with the player's look.
- The bake adds samples between quarter ticks to preserve winding. The current
  packed Track allows 512 reduced keys and 170 degrees per interval. Keep the
  root and sockets on quarter ticks. The compiler keeps extra samples in the
  derived pelvis and feet when the packed hips turn between quarters. Use a
  matching client and server for packs with these extra samples. Older readers
  expect exactly one sample per quarter tick.

## By script

`bake.py` has curves, turns, arms, legs that stand on the ground, and the writer. It needs only Python 3. `test/cross.py` is a small example, `clips/sword.py` the sword's whole phrase with feet that stand and an own view: `python3 mods/combat/art/test/cross.py` writes its glTF. Kinds that share a blow share its curves in the script; each kind still gets a clip of its own, as length and beat differ.

## With any other program

[Edit a sword cut as a glTF scene](exchange.md) to work with a visible fighter, then return the take to the kit preview.

Bake it down to this:

- glTF 2.0, one buffer inside the file, linear keys, at most 4 MiB. Time begins at 0, 20 ticks are a second.
- Nodes without children, scale or a rest turn. +X is the player's left, +Y up, +Z forward.
- One animation for the body. Each of these nodes turns: `hips`, `chest`, `head`, and with `_r` and `_l`: `arm`, `elbow`, `leg`, `knee`, `blade`. Leave `blade_l` out for a single weapon. Turns are in the body's space, but elbows and knees bend about X from the part above them. Limbs hang down at rest.
- Add an optional [`waist`](#bend-the-middle-of-a-move) rotation at the blade key times to control the middle of the trunk.
- `hips` also moves, in units of 16 of the model's pixels above the ground.
- A blade points along -Z, with its flat side to X, and has its keys when hips, chest and arm have theirs. Where its fist is follows from the arm.
- Optional: a second animation called `own` for the own view, with `hand_r`, `hand_l`, `elbow_r`, `elbow_l`. Hands are the closed fists in blocks from the eye, and turn with the blade along +Z. An elbow's place says where the arm comes from. The client turns the forearm to keep a weapon within `wrist_degrees` of square (28° by default, 0–90°).
- Outside, the game puts fists and weapons on the blade path. If one is out of the arm's reach, the shoulders and then the hips go after it. Check the reach notes and the packed socket validation.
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
  at a fixed primary fist. For a [sliding grip](#sliding-and-letting-go), match its
  Z offset to the `main_grip` track. For a second hand on the shaft use the same
  weapon track and draw its offset, including any slide. For twins use separate tracks.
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

## First-person swings

Finish the third-person take first. In a node for one weapon held in one
or both hands, give every main-track blow a `swing` and a `contact` in
increasing node ticks. For example, add `"swing": "right"` beside
`"contact": 12` in the graph. In the kit, omit the embedded hands like this.

```python
from dataclasses import replace
from kit import Span

move = replace(move, derive_eye=True, live=(
    Span("sweep", 11, 14, 12, swing="right"),
    Span("cross", 31, 33.5, 32, swing="fall_left"),
))
```

The side names where the weapon starts for a right-handed player.
Use `right` or `left` for the stock hammer's light cut or its mirror.
Use `fall_right` or `fall_left` for the same path tilted 36 degrees down
from that side. The client mirrors the result for a left-handed player.
Use the off-hand socket on the main track for two hands.

The client samples the hands, forearms and weapon orientation together
from `assets/slop_combat/slop_combat/animation/hammer.json`. The striking
centre crosses the screen centre line on the contact tick. The weapon
waits on the next starting side between blows. Closely spaced marks
shorten the motion to fit.

For a two-handed model with a long shaft, set `view_fit` on the ready
pose to three distances in blocks. Give the displayed grip-to-tip
length, the main fist's slide from the model grip toward the tip, and
the distance from the fist to the striking centre. The [hammer
trial](trial/hammer/main/pack.py) calculates the slide from its model.
Leave this out for the usual carry size and grip.

A companion or embedded `own` drawing still wins. Leave out all `swing`
fields to keep the usual body view. Neither choice changes the sweep or damage.

## Derive the first-person view

Set `derive_eye=True` on a kit `Move` to omit the `own` animation.
Existing drawings still export their hand keys by default. Without a companion,
embedded hands or named swings, the client samples the body elbows, free fist
and weapon path. Shared grips use both socket offsets, including slides and releases.
The forearms can point back and the wrist can turn through the whole stroke.
The sleeves extend out of frame, opening to the weapon side as the haft points down.

The preview and game translate both fists and the weapon together. They
estimate a broad head centred four fifths of the way along the weapon, with
a radius of 56% of its length. This framing choice fits the study hammer.
Check the actual model, especially through the transition from carry.
For a different composition supply a companion. Guard clips still need `own`.

After `:mods:combat:prepareSketch`, run
`python3 -B mods/combat/art/sketch.py set mods/combat/art/trial/eye.py --stage`.
Enable both sketch packs in a disposable world. Use the [move camera](../README.md#trying-a-camera-for-one-move)
example with `wide` for `sketch:cut#s1_sprint`. Sprint and tap with a mace.
Compare with three taps of an iron sword, which keeps its own drawing.

## First-person companions for version 2

The test profile in [eye_profile.py](test/eye_profile.py) uses the stock sword graph.
Only the local hands change. The client looks up two optional SLCP v1 clips by
the node's clip ID and node name. For clip `slop_combat:sword`, node `middle`,
the files under `assets/slop_combat/slop_combat/clip/` are

* `eye_v2/sword/middle.clip` for the ordinary cut
* `eye_v2/sword/middle/shield.clip` for both hands with a vanilla shield in the off hand

Only the second takes over the shield. Without it the plain cut still works and an
untracked occupied hand stays with the game. Without either, the embedded `own`
animation takes precedence over the derived view. Item use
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

## Turn the way, and give the held press its own row

- `Motion(orbit=(far, degrees))` bends the step into a part of a circle to the left around a
  point `far` blocks ahead. The drawn body turns to keep that point in front of it and comes
  back with the return. The action's own facing does not change: the engine's step has no turn.
  A mirrored cell goes around to the right.
- `Pose(face=degrees)` turns the whole drawn body right of the action's facing for one key.
- `swing(..., ramp=.3)` lets the blade gather speed over the first part of its way and then
  keep it. `ramp=0` is the old even pace.
- A part edited at two ticks of a version is carried through the keys between them.
- Set `markers={"blend_end": 1.25}` on a Move to finish the incoming blend
  by that clip tick in both views. The marker can shorten or extend the
  default three game ticks. Choose it after the linked entry. For example,
  entering at 3 with `blend_end` at 8 gives five clip ticks to carry the
  previous motion into the new drawing. The blade still locks half a game
  tick before danger. A late arrival can leave less time or none.
- A table may have `heavy = {...}` beside `steps`: the held press's cells by column. They are
  packed as a second graph, `sketch:heavy`, which the trial moveset names for the heavy. Every
  light cell can leave into it, and a heavy leaves into step one.
- The review counts two more bars for the own view: no fist over the aim, and no steel lying
  on the aim for more than a tick outside danger.

## Weapons with a drawn animation file (two hands, a long blade, the drag)

`kit/drawn.py` bakes moves of a weapon whose stock moves are an animation file. `Legacy.java`
plays that file through the game's own solver, key presses and steps included, so a wrapped
stroke is the stock stroke; new strokes are more tracks in the same file's words. The weapon is
a track of its own (`track_main`) with two sockets on it, `main` and `off`. `Weapon` holds the
blade's outline and thickness: `floor_gap` and `ground` keep it out of the floor, the `drag`
channel lays it on it, and `Slab.java` rehearses the packed table with both fists on the sockets
and draws side, rear and black pictures with the real outline. The ultra greatsword's table is
`trial/ultra/moves.py` (`--stage` leaves it in the film stand), its sheet `trial/ultra/sheet.py`,
its film scripts `trial/ultra/film.py`.

### Rehearsing the ultra

After `:mods:combat:prepareSketch`, run from the repository root with Slop Weapons
sources present. The film generator reads the local U1 control archive (set `ULTRA_CONTROL` to its directory). The stand
uses a flat world with seed 1. Save the film folder between runs, since a remote
run can replace it.

```sh
ultra=mods/combat/art/trial/ultra
python3 -B "$ultra/moves.py" --probe
python3 -B "$ultra/film.py" build/film
python3 -B "$ultra/moves.py" --preserve --stage
# Run stock.shots and trial.shots as separate BossShots sessions.
python3 -B "$ultra/moves.py" --stage
# Run new.shots in a third session.
```

Keep the scripts separate. BossShots enables every requested data pack when
creating the world, even if its line occurs after a recording. `pack sketch off`
only removes the resource pack. The stock script uses neither pack. The comparison pack selects the original two
side finishes. The default trial brings their blade beat forward four ticks.
Both packs reuse the ultra's moveset ID so that the resting pose stays the same.
Check the recording's route for `light=sketch:cut` and `heavy=Optional[sketch:heavy]`.
The light chain dispatches on whole ticks at stock speed. Stroke four takes 38
ticks to hand over and stroke five takes 32, keeping their combined 70 ticks.
The travel curves include the flat stand's friction after a push from rest.
Incoming walking speed and collision with a target can still change the result.
Both use a separate graph for the thrust. A failed main grip stops the bake.
The probe reports each packed arm's largest error in model pixels and its clip
tick, sampling every eighth tick before the optional off-hand socket is removed.

Run `check.py STOCK_TAKE TRIAL_TAKE OUTPUT.json` with two directories containing
the stand's recordings. Each travel row holds the tick and both server positions.
A legacy start is inferred from the first end-of-tick sample with a changed swing
deadline. The graph reports its own start. Each tip row holds both render times
and the distance in blocks between tips at the same output frame number, relative
to the feet or in eye space. Missing tips give null. Repeated pictures count
as displayed. Compare the recorded routes and selected nodes before judging a take.

### Ultra spacing runs

Stage the default trial, then run `python3 -B mods/combat/art/trial/ultra/ranges.py build/film/r3`.
Run stock.shots, trial.shots and owner.shots separately and save each output before
the next session. The two spacing runs reset the stationary husk during recovery
to measure from the next stroke, as in `reach.py`. Directional inputs can still
move the player before dispatch. The owner takes leave the husk where it spawned.
The default trial follows the edge down to the heel in the weapon outline.
The preservation pack keeps the draft calibration.

## Watch a chain offline

For timed contact sheets, a leg close-up and an orthographic floor, see
[the six-view commands](films.md) for the kit and BossShots.

Use an existing checkout prepared with `:mods:combat:prepareSketch` after the
last Java changes. The command uses Python, headless Java and ffmpeg. It
never runs Gradle, starts a game or stages packs. As with bake, use trusted
sources and set `FFMPEG` if needed.

```sh
art=mods/combat/art
python3 -B "$art/sketch.py" chain "$art/trial/hammer/slice.py"
python3 -B "$art/sketch.py" chain "$art/trial/hammer/slice.py" --route s1_still s2_still s3_still
```

Watch `build/sketch/slice/set/chain.mp4` at speed and `slow.mp4` at quarter
speed. Each run replaces both. Side, rear three-quarter and front share the
clip clock. The green line traces two ticks of head centre (tip on a sword)
in world space. Floor marks are a block apart. Add `--left` for the mirror.
The default follows the table's `chain` list of row and column names.
For a different route give node names, counting light rows from `s1`, or
use `heavy_left` and the other heavy columns.

The rehearsal assumes the selected context, a buffered press at every yield,
the named entry and full travel on clear ground. The last visit plays out.
It uses packed paths, the game's timing map (speed 1.6 where scaled), easing
and stance correction from the last displayed pose. It starts in the first
clip. It cannot show wind-up input, missed or late taps, base stance fades,
network corrections, terrain, actual socket locks, aim, walking layers,
hit stop, targets or effects. Confirm in the client.

## Two hands on a haft

`kit/hammer.py` teaches the kit an implement held in both fists. The large hammer is its
first: `HAMMER`, measured from the weapon's own model and calibration.

A pose with `grip` and `hold` is solved for both arms. `grip` is the main fist in pixels
right, up and ahead of the hips. `hold` is the other fist's place along the haft and the
head's roll. `blade` stays the haft's line, heading and elevation, and may run past 90 for
a haft that goes over the top. Older keys leave the main fist at the painted grip and
let the other fist slide to help both arms reach.

```python
from kit import Motion, Move
from kit.hammer import HAMMER, STYLE, feet, hold, home, onto, phrase

keys = phrase(hold(0), hold(4, "wind", grip=(8, 4, 5), blade=(98, -6), off=-6, faces="ahead"),
              ..., hold(19, "over"))
move = Move(keys, live=(5, 7), leave=9, weapon=HAMMER, style=STYLE,
            versions={"still": Motion((0, .3), over=(2, 7))})
```

- `hold(tick, ease, pose="carry", **changes)` is a key of a carry stance with changes.
  `off` places the other fist, `faces` turns the striking faces: `"across"`, `"up"`,
  `"ahead"` or a direction. `feet(right, left)` takes soles where they stand.
- `phrase(*keys)` preserves keys. Old `calm=` calls no longer insert a turn.
  Export compares complete orientations after edits and interpolates the
  shortest rotation. Give intermediate keys to describe a longer arc.
  Set `Weapon.half_turn=True` only when either face is interchangeable
  about local +Z. The hammer opts in. Export writes the cosmetic marker
  `main_half_turn` at zero so the client also recognizes the symmetry
  during pickup. A change from ahead to across still asks for a real turn.
- On legacy keys the fists move as little as it takes for the haft's butt to clear the
  chest and both arms to reach. The head stays where the key put it. `exact=True` keeps a
  key as written before the sampled arm solve. `trial/hammer/depth.py` lists where the haft still lies in the chest.
- `onto(grip, head)` gives the fist and line that put the head at a place, for a head
  that must stay in the ground while the body moves. `home(tick, over=, face=)` is the
  optional carry after the haft went over the top or the body once round.
- `STYLE` holds the carry by what the feet do: `carry`, `walk`, `walk2`, `run`, `run2`,
  `crouch`, `air`. The staged stance file binds rest and run only.
- `markers=dict(plant=, lift=)` name the ticks between which the head may be in the ground.

Preview measures head and haft against the body and the head against the floor every
eighth tick. In `clearance.txt` negative pixels mean overlap. A turn in the air goes
around a point between fighter and head.

### Sliding and letting go

[The grip study](trial/grips/draw.py) brings the forward hand down to the hand at the
butt. The rear hand then leaves the haft, swings wide and catches it again.

```sh
python3 -B mods/combat/art/sketch.py bake mods/combat/art/trial/grips/draw.py --beats 0 12 17 24 29 42
```

Use these arguments on `hold` keys. Each key starts from its stance. The same easing
as the rest of the pose carries the hands between keys.

- `slide=6` places the main fist six model pixels toward the head from the painted
  grip. Negative slides go toward the butt. The weapon keeps its size.
- `spread=-13` places the other fist thirteen pixels toward the butt **from the main
  fist**, so here it sits at −7. Use this instead of `off` for authored spacing.
- `release=(-9, 1, -4)` moves that fist nine pixels left, one up and four back from
  its place on the shaft in the fighter's facing. Return to `(0, 0, 0)` to catch.
  While free, only that arm adjusts for its reach. Give it room at both ends.

Authored spacing applies through the clip. The solver can move both hands together
for reach while attached. These keys skip automatic chest avoidance by default.
The sketch command adds pictures at the closest head and haft approaches to
`sheet.png` and lists the distances, parts and ticks in `report.txt`. A crossing
can still be rendered. Packed socket and foot checks still apply.

```sh
python3 -B mods/combat/art/trial/hammer/review.py build/review/903.png
python3 -B mods/combat/art/sketch.py set mods/combat/art/trial/hammer/slice.py --stage
python3 -B mods/combat/art/trial/hammer/film_slice.py > shots.txt
```

The staged pack gives `minecraft:mace` the hammer's reach, moves, stance and a study model.

Set `SLOP_HAMMER_CARRY=A` before baking for faces across (heading 171°, elevation
−4°, roll 84°). The second study, `B`, is the kit default (168°, +6°, 30°). The
same angular difference applies through the stride. The two studies share the
behind-the-hip carry. The #903 standing scoop used a live span of 5–7
clip ticks. A light settles on release, so count the press separately.

For the grip comparison set `SLOP_HAMMER_GRIP=6` with B. The main fist moves
six of the model's 32 texels per block toward the butt. Zero is the original
grip. This moves the calibration, head and wraps together, shortens the slide
available to the other hand and keeps the 2.3375 by 1.4875 block dimensions.
The trial geometry in `kit/hammer.py` scales the drums and cage to 85%
about the socket and shortens the shaft ahead of the hands by .05 block.
Rebuild both the Blender scene and the clip after changing it. The exported
support data includes the strike and shaft sections.
Use `trial/hammer/depth.py` for the chest estimate before packing. Use the
packed `clearance.txt` for the worst overlap including the head and legs.

Run each rehearsal in a new BossShots world. Move `testbed/run/shots/film/slice`
aside after each one. Stage A and B separately for `film_slice.py --carry`.
It records five starts without a target from behind, rear three-quarter,
side and first person. Without a flag the script records the chain on open
ground and the attacks against a husk. A hit ends sprint and can change the drop. Use
`--both` to record the carry and attacks in one game. The `--rate` option
sets game ticks per second during recording (default 5). Use `--grip` for the shorter set
with the grip variant. Use `--stock` for the shipped hammer and a mace
control with both sketch packs off. Check the profile in `recording.json` and both clocks in `ticks.jsonl` before cutting
the film. The numbered frames play at 60 fps or at 24 fps for 0.4×.

For the sprint vault and wheel, use `--study solo --rate 8` with B. Repeat
`--study vault --rate 8` with each carry for the fixed side camera. The
three takes use open ground, a husk and a longer run or later tap. Use
`--study flow --rate 8` with B for the early links. A direction held through
the next press can select another drop where releasing it gets the finisher.

The vault solves the feet against its original eased step. After that solve,
`Motion.travel` gives the player a path of (tick, lift, forward) in blocks,
linearly interpolated over the whole clip. The kit subtracts the change
from the hips so the drawing keeps its world path. Use this for a forward
step on clear level ground. It uses ordinary movement and collisions.
There is no separate flight node to check overhead room or pick a landing.

Pass third-person take folders to `trial/hammer/links.py` for a table of
leave times, server entries and visible pickups. Check the node sequence
first. The script assumes the default grip, normal timing and uninterrupted
links. It samples the head centre in world space and reports the distance
per tick from two ticks before leave to four after client receipt. The slow
count uses 0.1 block per tick. The motion column measures ticks from leave
until the head moves 0.05 block from its position at receipt or leave,
whichever is later.

## The empty hand

The arm without a weapon is unarmed, relaxed and working for balance. With nothing in it there
is no reason to hold it up as if it had a grip, and no reason to pin it to the hip either: it
hangs a little off the body, swings against the sword arm from the shoulder a beat behind the
chest, opens on big cuts and settles back. `full()` and `rest(tick)` give it the rest pose, and
`swing()` lets it follow one tick late and swing 12 % past its end while the blade brakes;
`mid=peak((...))` says where it opens to at the height of the cut.

The review flags a key by its phase. At rest (first and last key): elbow 25 to 45 degrees, fist
at most 7 pixels out from under the shoulder. Between cuts: 12 to 50 degrees, 9 pixels. While it
counters a cut (a tick and a half before danger to three after): 10 to 50 degrees, 11.5 pixels.
Always: fist at least 2 pixels below the shoulder, and never held up in front (more than 3
pixels ahead and less than 6 below). A move that needs more says so with
`Move(..., off=((from, to, "reason"),))`, and the review prints the reason and the widest reach
and deepest bend of every move.

These treatments stay reachable so they can be compared by eye: `off = "balance"` in the table
(the default and what the rule describes), `"tucked"` (pinned to the hip) and `"armed"` (cocked
and held up, with the stock stance). A pose names all three with `free=off(armed, tucked,
balance)`. `SLOP_OFF=tucked` in the environment wins over the table, for `sketch.py set` and
`review.py` alike. `SLOP_FREE_ARM=ff5cc8` colours the arm and dots its fist's way through the
move, `review.py --treatments "one still" ...` adds a row with the three side by side, and
`review.py --before <kept folder>` a row of each move's load and follow-through then and now.

A fourth, `"loose"`, keeps the movement of `armed` and changes only the arm's articulation: the
upper arm goes exactly where `armed` has it, the elbow is nearly open (about 20 degrees hanging,
10 as the arm swings out level, answering the shoulder a tick and a half late) and the forearm
hangs from it as far down as that bend allows. Between moves the fist rests 3 pixels behind the
shoulder line by the hip. The figure has no wrist, so the hand itself cannot be turned.

`home(tick, finish)` is a key on the way back to the guard whose own view dips under the
picture, so no forearm sweeps across it on the return.

### Carry the free arm between cuts

Set `balance = True` in a sword table. The kit writes a stance under
`assets/sketch/slop_combat/animation/cut.json` matching the moveset ID,
then binds both graphs and hashes those bytes in the manifest. The stock
sword stays untouched. The ready, fight, sprint, block and perfect block
poses use `empty_arm` with the four angles of the treatment's rest pose
(none for `armed`, which keeps the stock stance). Heading, dip,
elbow plane and fold are in degrees. Walking and sprinting swing the
shoulder slightly. A nonpositive fold leaves the regular hand target in
charge. The channel only takes effect on a free second arm with an empty
slot. Keep `other_hand` for an item in that slot.

Clips starting with the kit's free arm get the `balance_arm` cosmetic
marker at zero. The client follows the drawn upper arm and elbow on
the solved shoulder. This prevents the elbow from folding further when
the trunk shifts to reach the sword. Reversing the cut keeps that arm
on its own side. A second weapon or shared grip still uses its path.

## The whole arm cuts

A cut is driven from the shoulder. In the load the upper arm lifts and winds, and the elbow
may be cocked. Through the cut the upper arm sweeps and the elbow opens, to 10 to 25 degrees
at or just before contact. The follow-through carries the shoulder's arc on past the body.
No pose pins the upper arm to the ribs with the forearm carrying the blade: the guard itself
holds the upper arm 35 degrees off them.

The fist holds the blade within 26 degrees of square to the forearm, and there is no wrist.
So a straight arm cannot lie along its own blade. `trail(hand, toward, lean)` gives the blade
line square to a stretched arm, as near to `toward` as that allows, tipped up to 24 degrees
along the arm for reach. Let the blade trail the arm through the whole cut: a blade that
overtakes a straight arm has to pass through the arm's line, and the grip breaks there.

A stretched arm carries the edge further out, past a target that stands against the fighter.
Keep the elbow half bent at the first live tick, so that the edge sweeps the near space on
its way out. Count both:

    python3 -B mods/combat/art/trial/sword/measure.py

It lists the upper arm's lift and the elbow's bend at five beats of every cell, marks the
cuts where the elbow does the work, and gives the edge's least distance to a husk at 0.6,
1.5, 2.5 and 3.5 blocks.

`firm` is a fifth treatment of the empty arm: `loose`, with a runner's arm at a sprint and
the poses that name their own `firm=` arm in `off()`.

## A weapon in each hand

[trial/daggers](trial/daggers) is the dual daggers' first slice. Its dual style matches
`slop_combat:dagger` in both hands. The stand equips two Slop Weapons iron shivs. A single
dagger, a mixed pair and swords keep their usual moves. Run from the repository root after
`:mods:combat:prepareSketch`. Use a fresh world for each script.

```sh
art=mods/combat/art
pair=$art/trial/daggers
mkdir -p build/film
python3 -B "$art/sketch.py" set "$pair/daggers.py" --stage
python3 -B "$pair/film_daggers.py" > build/film/daggers.shots
python3 -B "$pair/film_daggers.py" --stock > build/film/stock.shots
```

Use `--views side` or `--takes ground dodge` for a shorter run. In the dodge take the husk
owns the incoming arrow. Leave resistance off so the roll can intercept a damaging shot.

- [kit/twin.py](kit/twin.py): a move for a pair is three tracks on one clock, `body()` keys
  and `hand()` keys for the right and the left, and `phrase()` reads them at every quarter
  tick. Headings are to the right for either hand. `Pose.twin` is the left blade, and with
  it `Pose.free` is the arm that holds it. The compiler then gets `blade_l`, the path the
  track `off`, the support both sockets.
- `Move(kind=...)` names the weapon: its calibration, which goes into the sketch pack, its
  length and whether it is a pair. `Move(blows=((name, hand, from, to, share), ...))` gives
  each blade its own danger. In the pictures a blade is gold only through its own blows, and
  the review counts each hand against its own.
- A reverse grip is the same closed fist with the blade out of its other end.
  `phrase()` reports large corrections to the fist during danger. The last body
  and hand keys can differ from the first.
- A mirrored cell of a pair changes hands: the left does what the right did, and the blows
  go with it.
- `barrel()` lays the body level and turns it once about its own long axis. `level()` lays
  it level without a turn: draw it upright, and what is above the head is ahead in the air.
  In any turn free feet now stay with the body while it travels.
- In `responses`, `"perfect_dodge": "heavy roll"` gives the reply its own milestone and
  keeps the destination cell's exits. For a mirrored pair see
  [the dagger table](trial/daggers/daggers.py). Its `cell` borrows pass and turn
  from the named graph. `side` selects the default and `beside` sets the crossing.
  The opposite side gets its own mirrored drawing and blade tracks.
  `"roll": "stock roll/dagger/slop_combat/dagger"`
  keeps the shipped roll cut. Its eight ticks use the start of a twelve-tick drawing.
  The manifest records the length of the drawing.
- `Move(beats=...)` picks the five ticks a review shows.

A `Kind` carries its own kink bar for the review (`kink`, 40 degrees a quarter tick unless
set). The dagger's is 65: at .55 of a block on a folded arm its tip goes round a circle about
six tenths the sword's at the same hand speed, so an honest hook turns that much faster a
quarter tick, and the sword's bar flagged every one of them. Real corners still show: a
reversal inside danger reads 110 and more.

`dive()` is the third turn drawn upright: as `level()`, but tipped past level, head down.

Append `pass roll/dagger/slop_combat/dagger` to the perfect dodge cell to borrow the
stock reply's `pass` and `face`. The drawing still sets the distance and timing. A tap during the
spin can now take the light exit on landing, before the recovery turn.

The dash after a perfect dodge is the pinwheel (`trial/daggers/dash.py`, turn `pinwheel()`):
one turn about the body's long axis over the pass while it tips to 74 degrees and back, arms
open, a blade trailing each fist. The level lunge it replaced is `trial/daggers/lunge.py`
and stays as the sprint opener. `trial/daggers/strips.py build/review/911-dash.png` draws
both large. For such sheets Preview reads three environment switches: `SKETCH_FOLLOW` keeps a
far-travelling fighter in the middle, `SKETCH_REAR` turns the rear camera (radians, 0 is
straight behind) and `SKETCH_ZOOM` enlarges.

## Draw a roll

A roll belongs to the weapon in the main hand ([the plan](../../../docs/combat-animation-upgrade-plan.md#the-roll-belongs-to-the-weapon)).
It is a whole-body drawing that turns over, so it has a kit of its own, [kit/roll.py](kit/roll.py),
which needs only Python 3: no Gradle, no Java.

```sh
art=mods/combat/art
python3 -B "$art/roll.py" check "$art/rolls/dagger.py"
python3 -B "$art/roll.py" sheet build/review/907-dagger.png "$art/rolls/dagger.py"
python3 -B "$art/roll.py" close build/review/close.png "$art/rolls/dagger.py" --only "dagger left" --view rear
python3 -B "$art/roll.py" bake "$art/rolls/dagger.py"
python3 -B -m unittest discover -s "$art/test" -p "test_roll.py"
```

[rolls/dagger.py](rolls/dagger.py) is the worked example. A file exports `rolls`, a dict from a
name to a `Roll`, one for each direction.

```python
from kit.roll import Roll, Shape, level

READY = level(Shape(twist=18, legs=((-10, 6, 12), (14, 6, 16))))
LEFT = Roll(
    keys=((0, READY), (2, Shape(turn=(40, 0, 0), ...)), ..., (9, replace(READY, turn=(360, 0, 0)))),
    plants=(("foot_r", 0, 1), ("foot_l", 1, 2), ("foot_r", 6, 7.5), ("foot_l", 7.5, 9)),
    hops={2: (14.5, .95)}, brushes=(("hand_l", 3.5, 4.75, "why it holds nothing"),),
    way="left", protect=(1, 6), cost=25, rest=5, leave=7,
    strokes=(dict(name="over", at=(3, 5.5)),), exits=("after roll",), blade=8.5)
rolls = {"dagger left": LEFT, "dagger forward": LEFT.face(90, (0, 1.5), (6.5, 9), way="forward")}
```

* A `Shape` is one key, in the body's own frame. `turn` is how far the whole body has turned
  so far, in degrees: `(wheel, tumble, face)`. Wheel is about the forward axis, head to the
  left: a cartwheel. Tumble is about the side axis, head forward. Face is about the up axis,
  to the right. They add up over the roll, so the last key says 360 where the first says 0.
  Everything else turns along: `twist`, `lean`, `bank` and `head` for the trunk, `arm`, `free`
  and `blade` as in a cut (heading right, dip, elbow plane, fold; heading and elevation),
  `legs` as swing forward, splay out and knee, right then left, and `eye`, `eye_l` for the own
  view, which never turns. Keys are joined by smooth curves. `level(shape)` bends one knee
  until both soles are at one height. `grip(heading, dip, fold, blade)` picks the elbow that
  keeps the fist closed.
* `plants` says what stands on the floor and holds the body: `hand_l`, `hand_r`, `foot_l`,
  `foot_r`, each from a tick to a tick. **The body pivots over whatever is planted**, so a
  planted hand or foot stays where it came down and the body's height and travel follow from
  the drawing. The newest plant holds. `body` is a third kind: the figure lies on its lowest
  corner and rolls over it without sliding, for a tumble over the shoulder and back. A gap
  between plants is a flight: the hips keep the speed they left with and land where the next
  plant needs them. `hops={tick the last plant ends: pixels}` lifts the flight, and
  `(pixels, part)` also says what part of its speed it keeps. `brushes` names a hand that
  reaches for the floor and holds nothing, with the reason: it is marked and measured, not
  held to the plant bars. `show` picks the three ticks to fill black.
* Travel is not given. It is what the movement covers, and `check` says how far and how many
  degrees off its `way`. Change a reach, a step or a hop to change it.
* `mirror()` gives the other side with the arms swapped, for a pair. `mirror().edit({tick:
  fields})` gives it new arms where the weapon stays in the main hand. `face(degrees, into,
  out)` turns the whole body over the ticks `into` and back over `out`: a cartwheel to the
  left turned a quarter to the right goes forward. `reverse()` runs a roll backwards, which
  makes a forward tumble a backward one. `paced(ticks)` moves the keys to other ticks.
* These roll flags describe the old study. `check` prints one row a bar. A row starting with FLAG needs a look: nothing under the
  floor, each plant within 1.5 px of the floor when it takes the weight, a planted hand with
  its shoulder passing within 15 degrees of plumb over it and the elbow under 40, the same
  stance at both ends, hips within 8 px of the player's own way, at most 100 degrees a tick,
  fist closed, point of the blade over the floor, a stroke that travels a block, and time and
  travel within a quarter of the base roll (8 ticks, 3.5 blocks, protected 0 to 6, 25 stamina,
  rest 8).
* `sheet` draws for each roll ten ticks from the play view (behind and 35 degrees round), the
  rear and the side with the floor, a mark
  under whatever is planted, a line over the protected ticks and gold steel inside a stroke,
  the own view with a level horizon, three keys filled black from the play view, five moments where
  they really are, and the floor from above with the player's way and every plant. `close`
  draws one view twice as large. The painter is [kit/rollsheet.py](kit/rollsheet.py). It
  draws straight boxes hinged at elbow and knee, within about a pixel of the game's bent ones.

### The roll file

`bake` writes two files a roll to `build/roll/<file>/`. Nothing of them ships yet.

**`<name>.gltf`** is a drawing like any other here: a `body` animation with every joint at
quarter ticks and an `own` animation with `hand_r`, `hand_l`, `elbow_r`, `elbow_l`.
The whole turn is already in the joints, as the kit's spins and flips have it, and `hips`
carries the height and what the hips are off the player's own way. Today's `ClipCompiler`
packs it. A pair has `blade_l`. Play it as drawn: no foot solver, no stance blend inside it.

**`<name>.json`** is the same object as `extras.slop_roll` in the glTF:

| Field | Meaning |
|---|---|
| `version` | 1 |
| `clip` | The clip's ID. |
| `ticks` | How long the roll lasts. |
| `way` | `left`, `right`, `forward` or `back`: the held direction it answers, before mirroring for a left-handed player. |
| `travel` | Where the player ends, in blocks: left, up, forward of the start, for a look straight ahead. |
| `step` | Rows `[tick, x, y, z]` at quarter ticks: the player's own way, as a graph node's `step`. It never goes back. |
| `turn` | Rows `[tick, qx, qy, qz, qw]`: the whole-body turn alone, in the file's axes, should the engine want to turn a hit box or take the turn out. |
| `height` | Rows `[tick, blocks]`: how tall the figure stands over the floor, for a hit box that follows it. |
| `protect` | `[from, to]` ticks in which no hit lands. |
| `cost`, `rest` | Stamina, and ticks until the next roll. |
| `leave` | The tick from which a saved press may leave into an exit. |
| `plants` | `point`, `from`, `to` and `at` (blocks left and forward of the start): for steps, dust and a floor that is not there. |
| `brushes` | `point`, `from`, `to`: a hand that reaches for the floor without standing on it. |
| `air` | `[from, to]` spans with nothing on the floor. |
| `may_begin_in_air` | Whether the roll may start without the floor. |
| `strokes` | `name`, `at` `[from, to]`, `hand` (`main` or `off`), `optional`: where the weapon may cut on the way. The blade path comes from the clip. |
| `exits` | The attack contexts it hands over to. |

All ticks are clip ticks. +X left, +Y up, +Z forward. Mirror once on playback.

## Guard clips

[trial/guard](trial/guard) holds the guard, the block recoil, the perfect block and its two
replies for the sword with an empty hand (`sword_*.py`) and the sword with a shield
(`shield_*.py`). Every file exports one `move`, so `sketch.py bake` and `play` take them.
[poses.py](trial/guard/poses.py) has the poses they share.

```sh
guard=mods/combat/art/trial/guard
python3 -B "$guard/sheet.py"      # build/review/912.png and 912.txt
python3 -B "$guard/replies.py"    # build/guard: the two replies with a track for either hand
python3 -B mods/combat/art/sketch.py set "$guard/sword_set.py" --stage
python3 -B "$guard/film_guard.py" sword_set > build/film/guard.shots
```

* Older guards use `Move(open=True)`. Every move can now end in another pose. `Move(quiet=True)` says nothing in it is dangerous:
  `live` then only names the beat the clip is about, the steel is never drawn live, and the
  blade keeps the roll the pose gives it. `Pose(turn=degrees)` rolls the blade about itself.
* `Pose(shield=(heading, elevation, roll))` puts a shield in the other hand, held like a
  weapon: the handle points that way, and the plate faces forward when the handle stands
  up at heading 0. The rehearsal draws a plate of 12 by 22 pixels. `Pose(eye_off=(right,
  up, ahead))` places that fist in the own view. Name the arm in `Move(off=...)`, as it
  carries something.
* `draw(move, motion, off=True, entries={...})` keeps a track and a socket for the other
  hand, with the shield's face as a surface, and names the gameplay entries. `replies.py`
  uses it for the bundle that binds a sword and a shield.
* The four `*_set.py` tables play the clips in order, one attack tap each, as attack nodes
  on the iron sword. That is how to film them before the guard itself can play a clip.
  A table of all of them has more nodes than a version 1 graph takes, so there are two
  per kind.

### Playing the guard trial

Run `:mods:combat:prepareSketch`, then use a disposable BossShots world.

```sh
mkdir -p build/film
guard=mods/combat/art/trial/guard
python3 -B "$guard/stage.py"
python3 -B "$guard/compare.py" > build/film/guard.shots
./gradlew :testbed:runBossShots -Pshots="@$PWD/build/film/guard.shots"
```

The `guard` data and resource packs in `testbed/run/shots` give the iron sword
its [guard slots](../README.md#guard-clips). Enable both together. Only the
reply nodes use their authored steps. The guard clips use local poses and
the walk uses distance travelled. The shield's off-hand track supplies the
plate angle in both views.

Stock and trial use the same seven-tick counter with contact from 3 to 4.
The shield shove keeps contact from 1 to 2 and ends at 5. To refresh the
stock cut, copy `build/guard/source/slop_combat/counter_reply.gltf` from
`replies.py` to `art/clips/slop_combat`, run `:mods:combat:compileClips` and
update the counter step from the support root and the manifest clip hash.

Pass `side,own stock sword` to `compare.py` to compare those views with
and without the drawn guard slots. Start without either pack for stock play.
The script uses the real Use key and server damage commands. The kit's
earlier tap tables are still useful for rehearsing one drawing without a hit.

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
