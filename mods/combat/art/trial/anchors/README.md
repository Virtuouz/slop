# Hold a point in the room

After `:mods:combat:prepareSketch`, run this from the repository root with
ffmpeg on PATH or `FFMPEG` set to its path.

```sh
python3 -B mods/combat/art/trial/anchors/study.py
```

In `build/sketch/anchor_sweep/drawn` and `build/sketch/anchor_pole/drawn`,
look at `sheet.png` and `quarter.mp4`. The study sets `SKETCH_CONTACTS=1`
for an orthographic side view and gold dots on loaded toes, heels and the
head centre. Watch the red and blue legs trade support. In the pole study
the hips pass the dot, the haft leans on and the head comes free at 12.
These are third-person excerpts. The eye view stays in carry. The pole's
height is drawn, only forward travel goes on the player. The live spans
are placeholders for the compiler.

## Draw a plant

```python
from kit import Anchor, Motion

step = Motion(anchors=(
    Anchor("right_toe", 0, 7, (4, 0, -3), lift=2),
    Anchor("right_toe", 14, 20, (-4, 0, 6)),
))
vault = Motion(anchors=(Anchor("head", 6, 9.75, (4, 9, 64), approach=1, depart=2),))
```

Give the point, plant tick, release tick and position in **model pixels**
right, up and ahead from the clip's starting floor. The position includes
travel. The bake samples both keys even between quarter ticks. Use `approach` and
`depart` for ticks of easing on either side of a hold, zero by default.
Match the free pose at either end for an immediate catch or release.
When one hold ends on the same tick another begins on that foot or haft,
the new mark owns that sample. Match the two poses there for a smooth handoff.
A mirrored version reflects the room marks too.

* For either `left` or `right`, plant the `_toe` or `_heel` at height zero.
  This takes over that foot's spans. Without explicit plants the other
  foot follows its drawing. Between two holds of the same edge it steps
  along a smooth arc with the first hold's `lift` (default 1.8 pixels).
  A pinned point allows the rest of the block foot to tilt. Watch its
  corners. The kit solves the curved knee after the body turns and reports
  unreachable legs with the tick. Move the hips, change the step or lift
  the foot sooner if the rig cannot reach.
* On a shared haft choose one pivot at a time. Use `main` or `off` for a
  loaded fist, or `head` for the centre on the calibrated hammer. The
  kit translates the fitted body and both grips together after slide,
  rotation and root extraction, then solves any planted legs. To drag
  the fighter around a slam, hold the head through recovery and turn
  the haft. A gripped point leaves the orientation free. A released
  off hand cannot also be a pivot.
* In third person the version 2 client takes the first visible world
  position of each hold. It corrects both sockets together until the
  release key. A late observer can pick up a different spot. Feet still
  require a supporting floor. Use reachable poses and check blocked
  travel separately. The corrections are visual and send no hit data.

## Find low swings

Preview writes `floor.tsv` beside `clearance.txt` for studies with a head
box. Every eighth tick outside the main weapon's blows it measures the
lowest of the eight oriented corners above the flat floor, in model
pixels. Quiet studies report the whole clip. Negative means penetration.
Use those ticks to draw a drag or bounce. The report leaves the path
alone. A fixed centre can leave daylight under a rotating box, especially
as the haft crosses vertical. Check the mesh in the game too.
