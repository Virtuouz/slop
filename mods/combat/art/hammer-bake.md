# Bake a Blender hammer Action

Use a trusted scene and a fresh output directory. This offline rehearsal uses
the existing sketch compiler and Java preview. It leaves the stock game alone.
Prepare `:mods:combat:prepareSketch` first and set `BLENDER` to Blender 4.3.2.
Use the project Java on PATH and set `FFMPEG` to an absolute path for movies.
Run from the repository root.

```sh
a=mods/combat/art
d=build/review/hammer
for take in control roll slow step
do
    "$BLENDER" --background --factory-startup --python-exit-code 1 \
        --python "$a/hammer_bake.py" -- "$d/$take" --demo "$take" --preview || exit 1
done
```

The stand-in is the forward version of `trial/hammer/drop.py`, drawn with
carry A and grip 0 on the great hammer study mace. Its glTF has animated
empties, with local hinges and a separate travel parent. Blender imports
those keys into Actions. The trial visits `cut` once from zero, with a
measuring target 1.8 blocks ahead. There are no player inputs. Omit
`--preview` to run the compiler, comparison and preview validation without
encoding `preview.mp4`.

* `control` returns the imported Actions untouched at 80 fps.
* `roll` adds a Copy Rotation constraint and a full turn on the local haft
  between frames 16 and 36. The check accumulates the signed packed turn
  relative to the original glTF. A stationary return fails even if both
  endpoints match. This is a diagnostic edit.
* `slow` maps frames 0–78 onto 39 ticks instead of 19.5. The contact at
  frame 42.5 moves from tick 10.625 to 21.25. Interpolated sole and grip
  markers can separate from the curved limbs between the original keys.
* `step` increases only the forward travel from 1 to 1.25 blocks.

## Bake an existing scene

Keep hand edits in a separate file. Open the saved scene with its intended
Actions active. The script evaluates the dependency graph and writes only
to the new folder. For example, reopen the edited test after the first run.

```sh
"$BLENDER" --background --factory-startup "$d/roll/roll.blend" \
    --python-exit-code 1 --python "$a/hammer_bake.py" -- "$d/reopened" --preview
```

One Blender unit is one block. Blender X, Z and negative Y become file left,
up and forward. Use unit scale on evaluated objects. A rig may constrain
empties to its bones, with rest axes aligned to the file. The optional
scene string `slop_names` maps these roles to object names as JSON.

| Object role | Evaluated value |
| --- | --- |
| `travel` | World displacement from zero, translation only. The graph takes XYZ from support, including a separate lift for Y. |
| `hips` | World position and turn. The converter subtracts travel once and divides the position by 16 rendered player pixels. |
| `chest`, `head`, optional `waist` | World turns. |
| `arm_r`, `elbow_r`, optional `wrist_r`, `leg_r`, `knee_r` and left equivalents ending in `_l` | World turns. Elbows and knees become local X bends. Wrists become local to the forearm. |
| `hammer` | Painted grip origin and directed world turn. Local Blender −Y runs up the haft and Z joins the faces. The flat glTF uses `track_main` in path axes. |
| `main`, `off` | World fist centres. Both become moving offsets in the same hammer frame. Move the free point with the hand during release. |
| `left_toe`, `left_heel`, `right_toe`, `right_heel` | World points used to check the curved legs. |

Give the scene a revision string `slop_rig` and a JSON string `slop_frames`.
Copy the structure from the demo's `bake.json` under `events`. Times are
source frames, including fractional events. Define these fields together.

* `supports` lists point, first frame, last frame and mode (plant, pivot,
  slide or release). Gaps release the foot.
* `markers` maps names to frames. Keep `main_half_turn` at the first frame.
  Use `launch`, `landing` and named grip changes for intent.
* `patches` maps each label to a point name, first frame and last frame.
  Use `rim`, `face_a`, `face_b`, `crown` or `butt`. The converter emits
  `pin_` and `free_` markers. The point stays in the bake manifest.
* `entries` includes `catch`. `danger` gives start, stop and intended contact
  for one trial blow. `yield` is the outgoing branch frame. Review gameplay
  marks with the designer after every change.

By default the duration is 20 times the scene's elapsed seconds. Use
`--ticks` on an existing scene to remap all marks and poses linearly.
The mapped tick is (frame − start) × duration / (end − start). The support
clock requires a quarter-tick duration. The graph accepts up to 400 ticks.
Entry and yield must land on sampled poses. Increase `--rate` in multiples
of four samples per tick to resolve fast turns. A complete turn between
samples can disappear. The converter rejects adjacent turns of 170° or
more. Root and socket support keys stay on the quarter-tick clock.

## Read the result

`bake.json` identifies the source and settings. `world.json` records the
evaluated targets. `source/sketch/cut.gltf` feeds the compiler. `packed.json`
samples the decoded clip, path and support before client correction.
`deviation.json` gives the largest errors in blocks and degrees by probe,
source frame and tick. Check both socket and fist errors, loaded toes and
heels, and the rim and faces. The demo checks for numerical regressions
against its original keys. These measurements cannot judge a performance.

`branches.json` keeps world poses, loaded points, pelvis forward and linear
velocities in blocks per tick at entries, yield and end. Entry differences
look forward one sample and exit differences look back. The preview graph
uses a single trial self-link. Branch choice, velocity matching and collision
remain outside this converter. A named patch carries no runtime lock. Launch
and landing markers apply no impulse. Independent joint translations beyond
hips, point orientations, helper objects and curve handles stay out of the
clip. The kit derives the eye view. Never stage this as a stock replacement.

The [hammer-2 builder](hammer_rig.md#direct-rehearsal) supplies two cached
Actions for direct rehearsal. Use `--lift direct` for either. The rig's
hammer uses local +Z along the shaft. Both sockets come from the evaluated
wrists. The main slide also goes to the path so the preview places the fist
at the same offset. Keep the right hand on axis.

## Reproduce the hammer-1 shoulder and boot mismatch

Use the cached `hammer.blend` generated by the optional hammer rig study
(#1148, revision 62200b6d9). Keep the original 112-frame **Lift • Strike • Plant**
Action. Set `LIFT` to that file. These commands read the cache without
installing the live rig handlers. The first should fail at tick zero.

```sh
"$BLENDER" -b --factory-startup "$LIFT" --python-exit-code 1 \
    -P "$a/hammer_bake.py" -- "$d/direct" --lift direct
"$BLENDER" -b --factory-startup "$LIFT" --python-exit-code 1 \
    -P "$a/hammer_bake.py" -- "$d/fit" --lift fit --preview
```

The adapter maps the cached joint names, reads the prop's local +Z shaft,
and checks the evaluated butt, both faces and B.tip. The demo has no gameplay
marks. For this test only, use frames 74–83 for danger, 82 for contact and
90 for yield. Track the right toe pivot from 37 and B.tip from 82.
The toe represents a loaded sole. Keep the heel as an independent probe.

The direct sample loses shoulder translations on conversion to the clip's
joint spaces. At frame 1 the right shoulder is 0.095 blocks forward of its
clip pivot. The fist misses the socket even before key reduction. The
production support check rejects this. The clip also has no ankle turn
independent of the shin.

The optional fit shifts the pelvis by the mean shoulder offset, solves the
arms again to the same grips, then fits the legs to the toes. It preserves
the sampled hammer and leaves the input file alone. The original branch
states remain in `branches.json`. Compare the resulting pose in `packed.json`.
The packed right heel misses by 0.372 blocks at frame 89. This is a lossy
diagnostic. Before using that stance in a playable chain, try the same
lift with the clip's fixed shoulders and shin-driven boots in the creative
rig. If the pose depends on moving those pivots, the smallest missing
channels are optional shoulder offsets and local ankle turns. Old clips
would need zero offsets and identity turns by default.
