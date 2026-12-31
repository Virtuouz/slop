# Edit a sword cut as a glTF scene

Use a trusted sketch and one of its contexts. Run from the repository root.
The first command makes an animated, self-contained glTF with twelve rigid
objects for this dash. A sketch with a waist or wrists adds a rigid object
for each of those joints. Rotate a shoulder and the elbow and sword follow. Red is the
sword arm. The gold sword has the study sword's dimensions and points
along local −Z. One unit is a block, +X left, +Y up, +Z forward.

```sh
a=mods/combat/art
d=build/review/sword
python3 -B "$a/exchange.py" "$a/test/dash.py" forward "$d"
```

## Try a change without an editor

Run `:mods:combat:prepareSketch` first and put ffmpeg on PATH or set
`FFMPEG`. Use fresh output directories. The middle command is a standalone
Node script that edits the scene, without importing the kit. Its curve lifts
the sword shoulder through the draw, then banks the other way in recovery.

```sh
python3 -B "$a/exchange.py" "$a/test/dash.py" forward "$d/before" --take "$d/fighter.gltf"
node "$a/test/bank.mjs" "$d/fighter.gltf" "$d/bank.gltf"
python3 -B "$a/exchange.py" "$a/test/dash.py" forward "$d/after" --take "$d/bank.gltf"
```

Compare `sheet.png` at tick 4 and watch both `quarter.mp4` files through
recovery. Inspect `source/sketch/cut.gltf`, the compiled clip under
`assets/sketch/slop_combat/clip` and the new path under
`data/sketch/slop_combat/path`. The original sketch still owns travel,
contacts, grip sockets, marks, entries, danger and the separate first-person
drawing. Always use the same sketch and context on return. Revisit that
drawing and the gameplay beats after a performance change.

## Headless Blender study

**Status** The kit round trip works with the deep bend study. The Blender
script still needs a run on a machine with Blender, the glTF importer and
exporter, and Cycles. Record the Blender version with both films.

Prepare `:mods:combat:prepareSketch` and set `FFMPEG` to the encoder or put
ffmpeg on PATH. From the repository root use a new directory. Run the
control first so a discrepancy already present in the rigid scene can be
distinguished from an export problem.

```sh
a=mods/combat/art
d=build/review/arch
move=$a/test/bend_cut.py
python3 -B "$a/exchange.py" "$move" arch "$d"
python3 -B "$a/exchange.py" "$move" arch "$d/control" --take "$d/fighter.gltf"
python3 -B "$a/deviation.py" "$d/fighter.gltf" "$d/control"
blender --version
blender --background --factory-startup --python-exit-code 1 --python "$a/blender_cut.py" -- "$d"
"${FFMPEG:-ffmpeg}" -framerate 40 -pattern_type glob -i "$d/frames/cut-*.png" \
    -c:v libx264 -crf 18 -pix_fmt yuv420p "$d/blender.mp4"
python3 -B "$a/exchange.py" "$move" arch "$d/returned" --take "$d/edited.gltf"
python3 -B "$a/deviation.py" "$d/edited.gltf" "$d/returned" --probes "$d/probes.json"
```

[blender_cut.py](blender_cut.py) starts empty at 80 fps. Frame zero is
the opening sample and frame 272 ends this study. Change the two lists
in `follow` calls to edit local X turns in (tick, degrees). Each empty
has a Bézier F-curve with clamped handles. A local Copy Rotation constraint
adds it after the imported joint turn. The waist leads at tick 45 and the
wrist follows through at 49. Inspect the arch at 35, the fold at 46 and
the tip through 54. Watch the whole take before changing the marks.

Keep the fighter names, parents and pivots. Only hips can translate.
Elbows and knees bend on local X. Each wrist turns about the fist centre.
The sword inherits the right wrist and keeps its own local blade turn.
Export only the fighter as one sampled scene animation, linear keys every
frame, Y up, separate glTF with its adjacent binary. The preview renders
every other frame at 720p. Compare it at quarter speed against
`returned/quarter.mp4` and check `returned/sheet.png`. Remove the PNG
sequence after checking the film.

### Reading the errors

[deviation.py](deviation.py) writes `deviation.csv` in the preview directory
and prints RMS and peak distances in blocks. Each row is one quarter tick.
The probes come from Blender's evaluated world matrices before export,
converted to glTF axes as (x, z, −y). The scene column uses the returned
hierarchy. The packed column uses the game's path sampler in MotionSheet,
including travel. Compare the grip centre and calibrated point 0.9 blocks
out along local −Z in the scene and +Z on the packed path.

* If Blender and scene differ, check the bake, axes and frame rate.
* If the scene and pack differ, inspect the curved torso and elbow against
  the rigid pivots. For the unedited arch control, 273 samples gave RMS
  0.02459 blocks at the grip and 0.02465 at the tip. Both peaked at tick
  12 (0.03990 and 0.04071). Those are observations for this drawing.
* If the tip departs much farther than the hand, check the wrist and
  blade rotations. A spin around the blade axis can escape both measures.
  Inspect the edge visually. These numbers cover sampled positions only.

## What crosses the boundary

* **Owner requirement.** “Stock weapons and stock traces stay unchanged”.
  Outputs stay in the chosen rehearsal directory. The preview uses the
  existing compiler, support checks and renderer.
* **Technical limits.** The current kit samples support every quarter
  tick (`bake.py`). `ClipCompiler.blade` needs matching joint clocks.
  The importer samples linear translations and shortest-arc quaternion
  turns on that clock. Key fast turns along the arc. Between-sample detail,
  curve handles, constraints, meshes and materials do not enter the clip.
  The flat clip keeps elbows, knees and wrists local. Other rotations
  become body-space turns. The scene adds the player's travel to the scaled
  hips and the importer subtracts it again. Moving hips changes the pose,
  never the player's step.
* **Design preferences for this adapter.** One straight sword, rigid segments, one animation,
  dense float accessors, one embedded or adjacent buffer, no scale changes.
  The importer requires the original duration so the kit's marks still
  have a known clock. For a longer performance extend the sketch and
  export again. These are adapter choices, no creative limits.
* **Verified technical difference.** Rigid waist and elbow pivots approximate the
  bent surfaces. The compiler derives the fist again with `Rig.fist`,
  using `Spine.move` for a waist track or `Stance.waist` without one. Judge contacts in
  the packed preview.
* **Assumption.** The installed Blender build supports sampled scene export
  and applies the constraints to the selected objects. Check the probes.
