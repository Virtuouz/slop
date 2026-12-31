# Draw the hammer head first

Start with a slow heave from rest. Let the head pass over the shoulder,
glance down across the front and carry the fighter left. Spend the
remaining speed on a rising return past the target. Leave the weight
high on the right. This is one offline study with no gameplay timing.

From the repository root, after `:mods:combat:prepareSketch`, point
`FFMPEG` at ffmpeg if it isn't on PATH and run

```sh
python3 -B mods/combat/art/trial/paths/compare.py
```

Watch `build/review/paths.mp4` at speed and then at quarter speed.
The left column uses the path. The right uses twelve poses selected
from that solve with the kit's ordinary easing between them. This holds
silhouettes and timing at those keys constant. Compare the spacing
through the crown and the low turn. The bars below show head speed on
a shared scale. White marks the current frame. Each version keeps
`sheet.png`, `clearance.txt` and `head.tsv` under
`build/sketch/{paths,poses}/still`. The table samples the compiled
main track every quarter tick and measures distance to the intended
centre in model pixels. Check the film too. Small errors don't tell
you whether the body sold the blow.

## Change the drawing

Edit `swing()` in [compare.py](compare.py). Give `kit.paths.Path` two lists.

* Draw points in model pixels right, up from the floor and forward
  from the standing root. The Catmull-Rom spline passes through them.
  Its length table uses 48 chords per span by default.
* Give ticks and relative speeds. Linear ramps integrate to distance,
  scaled to cover the whole path. Equal speeds travel equal distances
  per tick even across unevenly spaced points. Two zeros hold still.
  Here speed peaks on the descent and falls through the second blow.
  Moving either blow changes the spacing of both.

`keys, motion = solve(path)` gives ordinary hammer keys and foot contacts.
Use `HAMMER`, `STYLE` and `open=True` as in the example. The example's
quiet live interval is scaffolding for Preview. Update its sample beats
and the comparison keys if you change duration. The kit checks quarter
ticks and at most 400 ticks per node in `Move.poses`.

## Where the solve needs help

The head alone leaves many possible bodies. This sketch assumes one
planted lunge, braced at the highest point. Hips aim three ticks ahead,
shoulders one and a half. Change the leads to suit the drawing.
A local search trades those preferences against arm reach and clearance,
smooths the body and points the haft back at the requested centre.
The roll follows the haft with one constant offset set for the fastest pass.
The usual arm solve can still move the fists and the leg solve can lower
the hips. The search estimates clearance and cannot guarantee it.

Before using this as the normal workflow, give animators editable step,
grip and face direction marks along the spline. Solve across frames with
the final leg, spine and hand transforms and flag missed targets and
intersections in the packed preview. Support travel and multiple changes
of footing, keep pose overrides for acting, and review transitions and
first person separately before deriving game events.
