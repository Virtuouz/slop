# Film a joint study

From the repository root, run the following in a Git checkout.

```sh
mkdir -p build/film
python3 -B mods/combat/art/trial/figure/stills.py > build/film/rig.shots
./gradlew :testbed:runBossShots -Pshots="@$PWD/build/film/rig.shots"
```

Look under the BossShots run folder for screenshots/rig0 through rig5 and
film/figure. The last take rolls into a guard over 32 ticks. The camera
and props are stand-ins. Both airborne studies use a wide player mesh.
Plain colours expose the bends and the independent boots. No player
entity, combat move, trace or hit volume is assigned to this drawing.

## Draw another

Use `Figure.player(tick, pose, ...)` from [figure.py](figure.py) with the
kit's Pose. [stills.py](stills.py) shows an outfit, an attached case, a
two-hand reach and a moving mantle. Supply body fields explicitly. This
exporter takes one pose at a time and skips move timing, eye channels,
planting, edge correction and gameplay. It uses Pose height, shift, face,
twist, lean, bank, waist, head, arm, free, wrists, feet, blade, twin, turn
and slide. Set the pelvis separately. The arm tuples take heading, dip,
plane and fold. A target overrides an arm with a solve from its shifted
shoulder. Give (fist position from hips, elbow pole) in turned model axes.
Use a pair of targets, right then left, with None for a free arm. Direct
legs take yaw, pitch, roll and knee fold per side. For a tilted pelvis or
turned feet use direct legs and check sole height by eye. The fallback
leg solver assumes level hips and square boots.

## Stand format

`figure <json>` replaces the current drawing and starts its clock.
`figure off` clears it. The object has these fields.

- `origin` gives the world position of the floor in blocks.
- `tracks` maps each joint to increasing keys
  `[tick,x,y,z,qx,qy,qz,qw]`. Times can be fractional. Use model pixels
  left, down and back and unit quaternions. The stand lerps positions,
  slerps rotations and holds the first and last samples outside their
  range. Add keys through deliberate long turns. Absent channels have
  zero translation and identity rotation.
- `colors` maps visible body parts to RGB integers. Use head, chest,
  arm_r, arm_l, leg_r, leg_l, foot_r and foot_l.
- `parents` maps new attachment names to existing pivots in parent-first
  order. Translation and rotation are local. Attach to the chest for
  back gear, hips for a belt, or hand_r and hand_l for loose hand props.
- `boxes` lists rigid details with joint, center, size and color. Centre
  and size are three local pixel values each. Use a chain of attachments
  to key cloth, with each child offset to the previous panel's end.

Hips use floor-relative position. Hips, waist, chest, head, arms, thighs
and blades take absolute rotations. Head position and shoulder_r/l
positions offset their chest-space pivots. Elbows and knees take local X
rotations, wrists and ankles local full turns. The fist follows the arm.
Blade translation is in blade axes from that fist, with +Z toward the tip.
The optional support position drives the left fist from blade_r, with the
drawn left arm supplying the pole. Set it within reach at every sample.
Moving off axis releases the second grip. The solver clamps excessive
reach. Verify both hands through turns, especially between sparse keys.
