# Edit a sword cut as a glTF scene

Use a trusted sketch and one of its contexts. Run from the repository root.
The first command makes an animated, self-contained glTF with twelve rigid
objects. Rotate a shoulder and the elbow and sword follow. Red is the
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

## Blender workflow to try

Start empty. Set 80 fps **before** importing `fighter.gltf`. Frame 0 is
the first sample. Frame 56 is the last for this 14-tick dash. Keep the
original object names, parents and pivots. Edit rotations in local space,
bend elbows and knees on local X, translate only hips. Bake constraints
and curves to one scene animation, every frame, with linear samples,
frame range starting at zero, Y up. Export the fighter alone as glTF
Separate (`.gltf` and adjacent `.bin`). Pass that file to `--take`.

A headless agent can script the same session with
`blender --background --factory-startup --python edit.py`. In the script,
clear the scene, set `scene.render.fps = 80`, call
`bpy.ops.import_scene.gltf`, step with `scene.frame_set(frame)` and key
object quaternions. For example, rotate `chest` and counter-rotate
`head` to keep the gaze steady. Inspect world matrices at the blade tip
or render motion trails before baking the scene with
`bpy.ops.export_scene.gltf`. Check the frame range and animation count
in the output. This route still needs a Blender trial.

## What crosses the boundary

* **Owner requirement.** “Stock weapons and stock traces stay unchanged”.
  Outputs stay in the chosen rehearsal directory. The preview uses the
  existing compiler, support checks and renderer.
* **Technical limits.** The current kit samples support every quarter
  tick (`bake.py`). `ClipCompiler.blade` needs matching joint clocks.
  The importer samples linear translations and shortest-arc quaternion
  turns on that clock. Key fast turns along the arc. Between-sample detail,
  curve handles, constraints, meshes and materials do not enter the clip.
  The flat clip keeps elbows and knees local. Other rotations become
  body-space turns. The scene adds the player's travel to the scaled
  hips and the importer subtracts it again. Moving hips changes the pose,
  never the player's step.
* **Spike choices.** One straight sword, rigid segments, one animation,
  dense float accessors, one embedded or adjacent buffer, no scale changes.
  The importer requires the original duration so the kit's marks still
  have a known clock. For a longer performance extend the sketch and
  export again. These are adapter choices, no creative limits.
* **Assumption to check.** Rigid waist and elbow pivots approximate the
  bent surfaces. The game's waist solve in `Stance.waist` uses bend and
  twist and the clip compiler derives the fist again. Judge contacts in
  the packed preview. An editor's visible grip can differ.
