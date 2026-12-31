# Draw with the large hammer in Blender 4.3.2

This offline study uses the Combat kit's great hammer C boxes, mace calibration
with grip 0 and the playable wide player pivots. Carry A is selected. The lift
begins with the hammer already out in front. There are no game inputs, selected
move nodes or packs. Nothing here installs a move.

## Build, watch and reopen

Run from the checkout root. Use a fresh directory for each result.

```sh
a=mods/combat/art
d=build/review/lift
blender -b --factory-startup --python-exit-code 1 -P "$a/hammer_rig.py" -- "$d"
blender -b "$d/hammer.blend" -o "$PWD/$d/frames/####" -s 1 -e 112 -j 2 -a
ffmpeg -framerate 40 -pattern_type glob -i "$d/frames/*.png" -c:v libx264 -crf 18 -pix_fmt yuv420p "$d/rear.mp4"
blender -b "$d/hammer.blend" --python-exit-code 1 -P "$a/test/hammer_blender.py" -- "$d/check"
```

The test checks both demos, the playback cache, grips, supports, switches,
an unreachable grip, a pivot about either end of the drum and the saved keys
after changing one chest key. Remove film frames after viewing. Without arguments
the builder writes numbered `build/review/rig-001`, `rig-002`, … directories,
reusing the last numbered hammer.blend as the next source.

One animator owns each file. Opening the generated scene alone plays cached
world transforms. For live editing launch Blender with the script each session.
Save As a separate file before editing. In Pose Mode edit the **Controls**
armature's **Lift • Strike • Plant** Action. Duplicate the Action for another
route and give the old one a fake user. Key all changes. Rebuild from the saved
edit to refresh playback, measurements, paths and trails.

```sh
blender "$d/hammer.blend" -P "$a/hammer_rig.py" -- --live
blender -b --factory-startup --python-exit-code 1 -P "$a/hammer_rig.py" -- "$d/v2" --from-scene "$d/edit.blend"
```

The builder reads a single scene with one armature, its active Action, other
saved pose Actions, frame range, fps and timeline markers. It regenerates the
cameras, props, display geometry and cache. Keep the original scene for other
edits. Use one Action at a time without NLA mixing or constraints on Controls.
Live attachment removes only the generated playback curves from the objects in
memory. A saved live edit needs the script again or a rebuild to play.

## Controls

One block per unit. X left, −Y forward, Z up. Frame 1 is tick zero at 80 fps,
four frames per tick. Angles are XYZ Euler rotations. Keep intermediate keys for
long turns. The sticks are independent handles. Rotation handles stay on their
rest axes while the solved figure moves. Use the bone names in the Outliner
or the Python console for overlapping controls.

| Control | Operation |
|---|---|
| Travel, Pelvis | Translate Travel for physical displacement. Pelvis location adds the local shift in blocks. Turn Pelvis independently. The Rear camera follows Travel. |
| Waist, Chest, Look | Absolute turns. The neck follows the curved spine. The chest carries both arm pivots. |
| Hammer | Move and turn the weapon origin. Local +Z goes to the head, ±Y to A and B. Both faces work. Centre, butt, shaft end and the near and tip rims on both faces are named empties. |
| Hand.r, Hand.l | Set each slide property in blocks along local Z from the calibrated grip. In weapon mode the sockets drive both hands. Translate and rotate a leading Hand to drive the weapon through that socket. Only Hand.l can leave the shaft. |
| Wrist.r, Wrist.l | Turn locally at the solved fist. |
| PoleArm.r/l, PoleLeg.r/l | Move world elbow and knee guides. Keep them away from the shoulder-to-hand or hip-to-ankle line. |
| Arm.r/l, Leg.r/l | In FK turn the upper limb in world axes. Set fold in radians about local X. In main arm FK the fist drives the hammer position. Turn Hammer for direction. Return to IK before a pin or handoff. |
| sole.r/l, heel.r/l, toe.r/l | Translate the active world support. Leave it still and move PoleLeg to turn around that point. The boot turns with the shin. Switch to FK for a free arc. |
| Pin | Fixed world point on the prop. Rotate Pin to topple about the selected patch. Pinning preserves current height. Put the patch on the floor first or set Pin Z to zero. |

Run these calls at the desired frames in Blender's console after launching live.
The matching calls insert keys. Use them instead of interpolating mode numbers.

```python
import hammer_rig as h
c = h.controls()
h.transfer("Hand.r")       # also Hand.l
h.transfer("Hammer")       # match back to prop control
h.grip("l", True)          # release at the socket
c["Hand.l"]["slide"] = -.4
h.key(c["Hand.l"], "slide")
h.grip("l", False)         # key return to the new socket
h.pivot("r", "toe")        # heel or sole also work
h.switch("Leg.r", True)    # FK releases support
h.switch("Leg.r", False)   # IK matches the sole
h.switch("Arm.l", True)
h.switch("Arm.l", False)   # free IK hand, then regrip when ready
h.pin("B.tip")             # A, B, A.tip, A.near, B.tip or B.near
h.transfer()               # leave the pin
h.bake("build/review/beat", 64, 90)
```

Match switches at reachable poses. A regrip keys the destination on that frame.
Draw the approach first. Key a hold at the end of a plant before reusing that
handle elsewhere. Switches preserve the current transform, without promising
the same velocity on either side. The lift keeps both toes down,
swings the right knee guide from frame 37,
catches overhead at 64 and holds B.tip from 82 through 112. The toe solve
uses the bent branch near extension, as in kit/anchors.py. Match a toe
pivot with the knee already bent past 0.4084 radians. Use the sole or FK
to draw a straighter leg.

Choose Rear, Side, Front, Ground or Free as active camera. Toggle the monitor
and render icons for **Paths** (hips, head centre and soles), **Trails** (two
rims) or **Contacts** (gold goals and patch, green landmarks) separately in
the Outliner. These paths show the last build. Inspect the solved empties for
exact measurements.

## Transfer boundary

Each bake writes manifest.json and world.json. Rows contain frame, control
properties and world tracks as [x,y,z,qw,qx,qy,qz]. Subtract root translation
once for pose. The prop quaternion uses Blender local axes as described above.
The other turns use Blender world axes with identity at rest. Convert position
to exchange axes with (x,z,−y). Refresh the manifest's take description if
changing the demonstration setup. This is diagnostic data for the exporter.

## What changed in hammer-2

* The old Shoulder translations, Look translation, local Ankle rotations
  and sole, heel and toe rotations cannot be played independently. Their
  old curves can stay on the Action. The solver ignores them. Shoulder
  and Ankle handles are hidden. Use Pelvis and torso turns to change reach.
* Rig one already bent the centre lines but drew rigid sections. The new
  shell follows five cuts across each four-pixel elbow and knee and five
  more through the wrist cuff. Head and shoulder positions use Spine and
  Rig.fist geometry. Torso plates and armour remain approximate.
* The leg now solves through pixel 12 and includes the turned two-pixel
  offset to the selected edge. Previously it aimed at pixel 9 and added
  an independent boot with film offsets of 2.1 and −2.3. Only the selected
  point is held. Check the opposite edge for floor penetration.
* The main hand used to have a free target and independent FK. Drawing.onPath
  can move that fist along the shaft only. Main FK now moves the prop.
  The exporter writes both the socket and the existing main_grip path.
  A free left hand uses a moving offset from the same path.
* Poles, support selectors, handoffs, guides and Pin are authoring helpers.
  The clip receives sampled turns and positions. It cannot restore the
  constraints, world locks, interpolation handles or switch logic.

Check peak_miss_block_frame in the bake manifest. A reach miss leaves an
observable gap. The direct export rejects missed hand goals. An unreachable
boot still produces a valid leg pose, so inspect load against the active
edge. There is no automatic collision or clearance adjustment.

## Rebind a take and measure the change

Set V5 to the directory with the five original scene directories. This
reads each master and its original world bake. Keep that pair together.
The new directory contains a fresh scene and rebind.json with the peak
world displacement in blocks and its frame for each old point.

```sh
for k in control return stop miss plant
do
    blender -b --factory-startup --python-exit-code 1 -P "$a/hammer_rig.py" -- \
        "build/review/v5/$k" --from-scene "$V5/$k/master.blend" \
        --compare "$V5/$k/samples" || exit 1
done
```

Use the old scene for camera or target edits. Rebinding preserves pose
curves and timing and regenerates the stage. A successful rebind does
not guarantee the new body can reach the old goals.

## Direct rehearsal

Prepare `:mods:combat:prepareSketch` as in [hammer-bake.md](hammer-bake.md).
Use the lift built above and a fresh second directory.

```sh
blender -b --factory-startup --python-exit-code 1 -P "$a/hammer_rig.py" -- build/review/sweep --sweep
for take in "$d" build/review/sweep
do
    blender -b --factory-startup "$take/hammer.blend" --python-exit-code 1 \
        -P "$a/hammer_bake.py" -- "$take/packed" --lift direct --preview || exit 1
done
```

The sweep opens the left grip at 14, draws it off the shaft and catches
again at 36, then turns around both toe points. Both examples use 112
frames at 80 Hz and provisional single-visit timing. Read packed/deviation.json
for decoded pose differences. The movie and chain.tsv include the later
Java pose solve. For a new Action supply your own slop_frames scene string
before rebuilding. Review all marks when changing timing. Use the same
direct command on the fresh cache. The old fit experiment belongs to
hammer-1 only.
