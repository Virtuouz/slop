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

Run `:mods:combat:prepareSketch` first. Use the project JDK, Blender 4.3.2
with glTF and Cycles and ffmpeg with libass and x264. Put the programs on
PATH or set `BLENDER` and `FFMPEG` to absolute paths. From the repository
root choose a fresh directory.

```sh
python3 -B mods/combat/art/rehearse_cut.py build/review/arch --side
```

Watch `pair.mp4` at normal speed. The left panel shows the evaluated scene
and the right panel shows the edited take in the offline kit. Omit `--side`
for the rear view. Both use samples 0, 2, …, 272 at 40 fps, including the
closing pose at 3.4 seconds. The kit's own `quarter.mp4` stores all 273
samples at 20 fps. Use the side to see the low point behind the body.

The script prints the commands for each stage and leaves the inputs and
outputs in place. Check `blender.log` on failure. The generated `arch.blend`
keeps the two follow Actions separate from the imported tracks. Keep a
copy before hand editing. See `manifest.json` and `actions.json` for the
take, versions, settings and Action names.

[blender_cut.py](blender_cut.py) starts empty at 80 fps. Frame zero is
the opening sample and frame 272 ends this study. Change the two lists
in `follow` calls to edit local X turns in (tick, degrees). Each empty
has a Bézier F-curve with clamped handles. Copy Rotation reads the unparented
control in world space and adds it after the imported local joint turn.
On Blender 4.3.2 setting both spaces to local left the joint unchanged
even with a moving control. The script checks every keyed offset before
export. The waist leads at tick 45 and the wrist follows through at 49.
Inspect the arch at 35, the fold at 46 and
the tip through 54. Watch the whole take before changing the marks.

Keep the fighter names, parents and pivots. Only hips can translate.
Elbows and knees bend on local X. Each wrist turns about the fist centre.
The sword inherits the right wrist and keeps its own local blade turn.
Export only the fighter as one sampled scene animation, linear keys every
frame, Y up, separate glTF with its adjacent binary. The preview renders
every other frame at 720p. Check `returned/sheet.png`. Remove the PNG
sequence after checking the film.

### Reading the errors

[deviation.py](deviation.py) writes `deviation.csv` in each preview
directory. Peaks use the 80 fps frame number, four times the CSV tick.
Distances are blocks. Roll is the absolute angle in degrees between the
crossguard directions projected across the first blade. The three prop
points are the grip, the tip and one end of the crossguard at 20% of
length and 21.5% across. A spin can leave grip and tip fixed.

* Compare `control` (original rigid scene and Blender import) with
  `returned` (edited glTF and evaluated Blender pose). Blender probes use
  (x, z, −y) in glTF coordinates. The sword runs along local −Z in the
  scene and +Z on the packed path.
* `scene_to_flat` rebuilds the rigid hierarchy from the adapter output.
  `flat_to_pack` compares that with the sampled Java path, decoded fists,
  pelvis and support points. Rigid knees and elbows hinge at a pivot
  where the player bends through four pixels. Check both feet even
  when only a hand appears to have moved.
* The runner sets `SKETCH_SWORD_PROBES=1` for Preview. `pack_to_preview`
  compares against the solved limbs and the sword used for projection.
  `socket_to_right` measures the fixed main grip against the packed fist
  before that solve. The left fist is free in this study.
* The graph and profile must agree between takes. The support bake must
  preserve the source entries, contacts, sockets, root and weapon sections.
  Both toes are released and the root stays still throughout this cut.
  These checks cannot establish planted contact or moving-root fidelity.

### What the rehearsal found

On Blender 4.3.2 the corrected edit moved the tip by up to 0.31881 blocks
at frame 195 versus the import. The kit showed a corresponding 0.31792
change. The exported tip differed from the evaluated one by at most
0.00000160 blocks (frame 167). The rigid reconstruction from the flat
drawing differed from that export by 0.00000034 (163).

The bigger difference appeared when the compiler reconstructed the bent
body. From flat rigid pose to packed path the grip, point and guard differed
by up to 0.03995, 0.04075 and 0.03992 blocks (48). Roll differed by 0.09482°
(32). The right and left fists differed by 0.04003 (48) and 0.04088 (72).
The preview solve moved the packed right fist by up to 0.00221 (234).
The largest difference was the right toe at 0.10918 (183), also present
on the untouched return. Check the bend through the knee before relying
on a rigid foot for contact. These measurements describe this study only.

For a two-handed hammer, use the actual implement's dimensions, fragments
and calibration from [hammer.py](kit/hammer.py). The scene needs one
independent prop with two moving sockets, slide, release and regrip,
plus a travel root separate from the hips. Bake both arms against the
curved rig. Compare the butt, shaft, head centre, both faces and a rim
point against the packed path. Keep intermediate turns and distinguish
directed roll from the half-turn that swaps equivalent faces. Check
support, entry and danger again after changes to motion or timing.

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
