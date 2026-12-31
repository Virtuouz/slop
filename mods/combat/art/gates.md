# Reading a move review

From the repository root, with ffmpeg on the path or in `FFMPEG`, run

```sh
art=mods/combat/art
SKETCH_FOLLOW=1 SKETCH_ZOOM=.84 python3 -B "$art/sketch.py" bake "$art/test/long_fall.py" --beats 0 22 36 53 65 72
```

Open `build/sketch/long_fall/flight/review.html`. Each note has side, rear and
first-person pictures from the nearest recorded quarter tick. A general note
uses the live midpoint. Watch `quarter.mp4` through the transitions too. The
camera follows the requested step, including its rise. The floor line moves
with the player. The example puts the fist over the sight, the point below
the floor and the body face down at the end. It tests the tools.

For a table run `review.py table.py out.png`. Follow the paths in `out.txt` to
each distinct drawing. A fallback shares its source picture. The hammer
review uses the same strips and adds head and haft clearance. For rolls use
`roll.py sheet`. The standalone studies write the first example of each
crossed guide beside their PNG in a text file of the same name.

## Where the guides came from

The owner's requirement is “the animation engine exists to enable creative
expression; creative expression does not exist to accommodate the animation
engine.” Review the complete performance for weight, continuity and intent.
Either hammer face works. Speed needs momentum. A fall may be the exit.
No owner requirement for any of the numerical visual thresholds below was
found. The old hammer timing targets were withdrawn. A FLAG calls attention
to the drawing. The decision belongs to the reviewer.

| Origin in Combat | Class | What to look at |
|---|---|---|
| First sword sketch, `184648915`, `Move.poses`, `draw` | Assumption | Three keys, quarter-tick interior poses, time before and after danger, identical catch and exit, elbow fold 0–149°. Two endpoints suffice. The first elbow and edge roll are picked up only on a repeat. |
| Movement tables, `f19703464`, `kit/table.py` and `Preview.check` | Assumption | Dash .5–1.5 blocks, moving fallbacks on directions, blade within 3 px of the hip-to-neck line. The torso estimate samples both hands at eighth ticks. |
| Sword slice and tap entry, `aa06fdb4b` through `bd6423800` | Assumption | Leaving only after danger, missing no step on tap, free tucked feet for every turn, first live in the last quarter turn, and 11.2 px sideways reach of a loaded leg. A link requested during danger opens at its yield tick. A tap may start at the first live tick. |
| Sword review, `review.measure_hand` | Preference | Load twice danger, speed contrast 3×, two ticks below 12% of peak, chest 60°, hips 3 px, path corner 40° (65° for daggers, plus turn allowance), edge 30°, grip 8° beyond the wrist solver, tip below the floor. Close reach is the horizontal gap to the strike section, including radius, sampled relative to the moving player. It predicts no hit. |
| Own view and balance arm, `review.py`, `c032640d7` | Preference | Fist within .3 of aim in projected coordinates or steel within .06 for over a tick outside danger. The original 10–35° elbow and 6.5/9.5 px reach guides became phase comparisons in #918. Rest, between cuts and counter use 25–45°, 12–50°, 10–50° and 7, 9, 11.5 px respectively. The fist hangs at least 2 px down, or 6 if more than 3 px ahead. The eye estimate samples authored keys with their easing. Inspect the rendered view. |
| Hammer trial #903, `kit/hammer.py`, `trial/hammer/review.py` | Preference | Grip shift 0–6 texels, fist adjustment, head within .5 px, haft overlap, head below floor outside marked contact, chest 90°, half-block directional step, opener 5–6 and follow-up 9+. The timing numbers describe that study only. |
| Hammer #903, `flow.py` and `links.py` | Preference | Head and hips quiet for a tick, pickup displacement .05 blocks, slow samples under .1 blocks/tick and closest earlier pose. Compare the corresponding cell or recorded take. A stationary pickup can stay still. Trace visits must agree for a comparison. |
| Dagger pair #911, `kit/twin.py` | Assumption | Both hands finish at the start. Live fist shift over 48° or opening over 12° used to stop the solve. Keep the authored exit and show the largest correction. |
| Roll trial #906, `kit/roll.py`, `test_roll.py` | Assumption | Support at both ends. A free start uses 12 px hip height and zero incoming speed. Without a landing mark the arc ends at its launch height. Use `hops[0]` for lift from a free start. |
| Same roll trial | Preference | Within 25% of 8 ticks and 3.5 blocks, 10° direction, floor (including the former −2.5 px test), landing, plant drift and height, hand angle, brush, stance, hip offset, turn speed, grip, stroke length, protection and silhouette. The sheet prints measurements. Tests check the solver, measurements and file contents. |
| Earlier sheets in `test/*_study.py` | Preference | Carry and head compare reach, body, boot, floor and roof. Eye compares the 12 px aim circle, wrist, elbow and depth. Guard checks plate, skull, blade and feet. Return checks wrist and plants. Tuck compares support, floor, silhouette and the target plane 17 px ahead. Ultra compares grip, wrist, elbow, sole, tip and pommel. |

The presets still offer help. For example, the turn helper times a revolution
over up to eight ticks, the sword grip helper seeks square, and automatic eye
poses steer away from the sight. These are preferences. Supply pose keys and
eye values directly to draw another path. The arm and leg solvers can move a
mark. Review the packed result. Fixed guard reply, mirror, repeat, routing and
file round-trip tests check those specific fixtures and transformations.

## Technical limits checked in the readers

* `Graph.Node`, `Graph.Span.fits` and `Graph.stepProblem` read 1–400 ticks
  per node, nonempty danger within it, and increasing step times from the
  origin with each point within 32 blocks in 3D. These apply to the single
  node the sketch emits. With #936, a separate lift replaces step Y and
  runs from zero to zero with positive interior heights up to 32 blocks.
  The step is a request. Collision and acceptance
  need a game test.
* `Profile.Exit` requires open ≤ yield and late 0–40. The kit caps the late
  input window at 40. Recovery can continue. For pairs the trial derives
  damage from duration. Above 125 ticks it keeps damage at 10, the maximum
  in `Profile.Budget` and `Graph.Blow`, and preserves the whole drawing. `Plan` checks entries, bridges,
  skipped danger or launch, section names, hands and bundle references.
* `Support.Art`, `SAMPLES` and `SupportBake.validate` require continuous
  per-foot metadata (release counts), aligned quarter-tick tracks through
  the end, matching sockets, paths and packed joints. A declared load may
  lift one model pixel and a plant or pivot drift three. Packed position
  tolerance is one pixel, rotation two degrees. `Rig.fist` checks socket
  reach against the arm plus its pivot offset. Use release for free motion.
  Retain errors for contradictory metadata.
* `Gltf`, `ClipCompiler`, `Track.checked` and `Support` check the 4 MiB input,
  finite transforms, joint names and shared key times, normalized turns,
  at most 170° between track samples, 1200 ticks per track and 512 keys
  on a reduced track. Dense support allows 4801 samples. These are format
  limits on the result. Source pose count has no separate ceiling.
* `Calibration` checks lengths .01–32 blocks and section points within base.
  `Graph` and `Support` check impact 0–3, up to 64 cues, strength 0–10,
  point 0–1, cue times, sockets and triggers. Keep identifier, file,
  stance, table reference and roll sidecar consistency checks. A missing
  edit target or a degenerate three-point circle has no defined result
  in that helper. Direct keys can describe a straight path.
