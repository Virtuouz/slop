# Film props in the testbed

Put a marker on a command stack. Use the carrier already chosen for the
move. For instance, in a fresh development world with cheats on, run

```
/item replace entity @s weapon.mainhand with iron_sword[custom_data={film_prop:"gold",costume:"hunter",stowed:1b}]
/item replace entity @s weapon.offhand with iron_sword[custom_data={film_prop:"sea",stowed:1b}]
```

Switch to third person. Repeat without `stowed:1b` to draw each sword.
Use `minecraft:custom_data` alongside the carrier's other components.
This swaps the held drawing on a particular actor. The carrier still
decides moves, contacts, traces and the inventory picture. A shot must
time its own draw and animate the reach. Replace both stacks with air
to clear. Nothing is registered, crafted or dropped as a new item.

The main hand selects the costume. Use `knight` with `scythe` for the
horned armour and floating jaws, `hunter` with `great`, `gold` + `sea`
or `reed` for the quiver, or `runner` with two `arc` blades for the cape
and trailing light. The hunter carries a decorative pair with great or
reed. Use `film_prop:"empty"` for a costume without a visible main weapon.
Omit costume to keep the existing skin. Enable cape visibility for runner.

## Crowded release

Run `mkdir -p build/film` and
`python3 -B testbed/film/s25.py > build/film/s25.shots` from the root.
Play through BossShots in a disposable world. This builds the arena
at −256, 80, 0. Encode `film/crowd/%05d.png` at 30 fps. Add
`--guides` to the Python command for a second take in `film/split`.
Look for the near sword pitching up before the far guard stops marching.
Both should recoil in opposite directions as the knight releases the pole.

The [drawing](film/s25.py) uses the short plunge's two player costumes.
The guards are narrow box stand-ins on the same skeleton.
The [camera](src/main/resources/stage/s25.json) and four figures share
tick zero at frame 2325. Keep 2326–2371. The keys at 2325 and 2372
are local handles for weaving in and slipping back. Sample at two thirds
of a tick per frame. Use hips for the root and facing, the hand pivots
for the swords and the scythe mount for the free pole.

| Frame | Effects pickup |
| --- | --- |
| 2329, 2338 | Pulse blue at the runner's waist. Sweep left then right. The first guard checks at 2329. |
| 2332, 2340 | Pale hoops and rising hearts over the near guard. |
| 2349 | Light both ribs as the second guard checks. |
| 2351, 2356 | Release left on the first stroke. Cross gold down then peach up through both targets. Use the eight and six tooth guides in `contacts`. |
| 2362–2371 | Clear the rings, clear red at 2369 and carry the shaft across upper left. |

The guides mark positions only. Keep the pole lights, hip light and
arena atmosphere across both joins.
## Long guard

Run the [S14 drawing](film/s14.py) from the project root. It uses the S03
costumes and figure queue. Use a disposable world for the arena.

```sh
mkdir -p build/film
python3 -B testbed/film/s14.py > build/film/s14.shots
./gradlew :testbed:runBossShots -Pshots="@$PWD/build/film/s14.shots"
python3 -B -m unittest discover -s testbed/film -p test_s14.py
```

Read `testbed/run/shots/film/s14guard` at 30 fps. Picture 00000 is the incoming
Slip and Plant recovery at 1264. Pictures 00001–00074 cover S035 and S036.
00075 starts Rush at 1339. Both sweeps should miss across open paving.
The [rear camera](src/main/resources/stage/s14.json) waits until 1311,
then settles at 1317. Both actors face along Z, runner positive, knight
negative. Sample all tracks at (frame − 1264) × 2/3 ticks. The hips track
includes travel. The runner's cyan and second mounts stay on right and left
respectively, warm on hips. The knight's hook stays on the right fist.

| Frames | Effect handoff for the clean performance |
| --- | --- |
| 1264–1270 | Continue S13's fixed echo from 1244 and let the old dust clear. |
| 1267–1269, 1291–1294 | Brush from cyan, blue on chest for three frames each. No rings or hit. |
| 1309–1317 | No new echo. Leave the arrows behind on the retreat. |
| 1329–1335 | Flare at the second grip, curl left. |
| 1330 onward | Pool under knight hips, needles from 1334 through 1343. Pass both to S15. |
| Throughout | Continue ambient arrows and warm tip glow on the shared clock. |

## Drawing sockets

All distances are player pixels (16 per model block before player scale).
The main fist is the origin. PropMesh Y points to the tip, Z through the
flat. Combat kit paths put the same forward distance on local Z. Use
zero slide and the support distance below as spread for a two-hand bake.
The second hand comes from the clip. A single iron sword still idles in
one hand. Leave the off hand free for support.

| Marker | Butt to tip along Y | Width | Second fist Y |
| --- | --- | --- | --- |
| scythe | −25 to 25 | 25 across head, 1.65 shaft | +9 or −9 on the pole |
| great | −5.7 to 33.5 | 5.3 | −3.5 |
| gold, sea | −5.7 to 19.5 | 3.1 | one per hand |
| reed | −5.3 to 29 | 1.1 | −3.5 |
| arc | −5.7 to 24.5 | 3 plus curve | one per hand |

The stowed grip is relative to the body's pivot, +X toward the
wearer's left, +Y down, +Z back. Rotations in degrees about Z then X.
Use these for the fist at pickup. The scabbard stays at the same transform.

| Marker | X, Y, Z | Roll, pitch |
| --- | --- | --- |
| gold, sea or arc in main | −6, −1, 4 | −40, 0 |
| gold, sea or arc in off | 6, −1, 5.5 | 40, 0 |
| great | −8, −5, 11 | −36, 0 |
| scythe | 0, 7, 6 | −55, 0 |
| reed | 4, 11, −5 | 0, 78 |

For a separate left-hand scabbard while reed is drawn, use

```
/item replace entity @s weapon.mainhand with iron_sword[custom_data={film_prop:"reed",costume:"hunter"}]
/item replace entity @s weapon.offhand with iron_sword[custom_data={film_prop:"case"}]
```

The fist holds the case eight pixels from its mouth. Clear the off-hand
stack for the automatic hip mount before stowing reed. Keep the main
and off stacks in sync at the cut. A loose weapon rendered outside
the hand layer needs its own attachment in the shot.

## Renewed melee

With the S11 stage figures available, run the following from the root.

```sh
mkdir -p build/film
python3 -B testbed/film/s27.py > build/film/s27.shots
```

Play the generated script in BossShots in a disposable world. It builds
the arena at −256, 80, 0. The four figures and the S27 camera share a
30 fps clock. Watch the pole return above the two sword carriers. Their
skulls separate on picture 45 counting from zero. The last command saves
53 pictures in the melee take. Omit its two time arguments to include
the lead and exit pictures. The scene file alone plays only the camera.
## Summons rehearsal

From the repository root, make `build/film` and run
`python3 -B testbed/film/s24.py > build/film/s24.shots`.
Play the generated BossShots script in a disposable flat world. The script
builds over terrain around −256, 80, 0. It uses the short plunge's costumed
player drawings and drives two thin sword carriers separately. Watch for
the fixed double between the two entrances and the end of the dodge.
Use `python3 -B testbed/film/s24.py --camera` after changing the camera keys
to refresh the stage resource.

The 30 fps take covers frames 2238 through 2325 of the scythe reference.
Drop the last two arguments to the stage command for one extra sample at
each end. The dark and pale figures mark a single ghost. Hidden figures
move below the set between samples, so keep this timing for visibility.
For the effects pass use the hips at 2247, the two jaw mounts, the wand
and the blade tracks. The first sword reaches as the second leaves the
raised centre. No contact plays in this fragment.
## Airborne beam escape

[S22](src/main/resources/stage/s22.md) places two player figures in the
film arena. Use the linked BossShots script in a disposable world to
record the air dodge with and without the white flash and pose copies.
## Sky and barrage rehearsal

Run [s12.shots](film/s12.shots) with BossShots in a disposable world. It
builds over the arena at 0 80 0. The [stage](src/main/resources/stage/README.md)
runs the same two wide player models twice. A take name ending in `-clean`
omits the extra light, projectiles and rings. Both takes keep the prop meshes.
The scene draws directly from the stage frame without spawning fighters.

Count frame zero as 1073 at 30 fps. Keep 1 through 109 for S12. The first
picture stands in for S11. The last four carry impacts across the S13 cut.
The insert uses a separate sky mark 30 blocks up to clear the column tops.
Return to Y 80 on the wide cut. Coordinates below are relative to each floor.
Velocity is the difference to the next sample in blocks per frame.

| Frame | Knight hips, velocity | Runner feet, velocity |
| --- | --- | --- |
| 1074 | (0,4.27,0), (0,.010,0) | off camera |
| 1118 | (0,4.221,0), (0,.010,0) | (−.8,0,7.08), (−.006,0,0) |
| 1177 | (−.104,4.297,0), (−.047,−.003,0) | (−4.729,0,5.407), (−.039,0,−.038) |
| 1182 | (−.338,4.208,.068), (−.033,−.175,.185) | (−4.907,0,5.224), (.005,0,.003) |
| 1183 | (−.370,4.034,.253), (−.022,−.257,.277) | hidden |

For pickups use `s12.json` at (frame − 1073) × 2/3 ticks. In `SkyBarrage`,
`knight` starts facing 22° toward screen right, right hand low, then leads
the curl with the right knee. The fist carries the hook through the twist
into the dive. `runner` starts facing north with a 10° offset. Each blade
follows its own bent arm and uses a −14° yaw. Keep those transforms and
the stride phase on the original frame clock when extending the shot.

`SkyLanes.mouth` and `target` take −1 for screen left and +1 for right.
`SHOTS` freezes both marks per flight. The wide starts with both lanes
live. The right starts at 1116, left at 1118, then every fifth frame per
lane. First floor contact is 1130. Rims break at 1172 and disappear by
1177. The final impact stays through 1186. No hit reaction or gameplay.
## High dive

With the S03 figure queue and costumes available, run from the project root.

```sh
mkdir -p build/film
python3 -B testbed/film/s20.py > build/film/s20.shots
python3 -B testbed/film/test_s20.py
```

Play the script with BossShots in a disposable flat world. It builds the
arena around (0, 80, 0) and records the two player drawings under
`film/dive`. The 30 fps take includes one picture at each end for joining.
Use indices 1 through 203 for S20. The jaws enter at index 76, the belt
passes low at 144 and the hook returns at 161. There is no hit.

Camera keys in `src/main/resources/stage/s20.json` use ticks. The drawing
uses absolute frames starting at 1690. Clear prop histories at the cut.
Ignore jaw sockets before 1766 and the hook before 1851, when they are
parked under the floor. Start the blue wheel on the right grip at 1854
and end it at 1865. The effects pass supplies the wheel and star streaks.
## Second beam

Run the [S23 script](src/main/resources/stage/s23.shots) in a disposable
flat world for the held cast, return and floating guard. The second take
omits the light guides. See the [joins](src/main/resources/stage/s23.md).

## Two dodges

[Stage the two evasions](film/s21.md) to check the scoop, return and
frozen departure poses on the arena.

## Broken paving rehearsal

Run [s13.shots](src/main/resources/stage/s13.shots) through BossShots in a
disposable flat world. It builds the arena, then captures two 960×720 takes
at 30 fps. A take name ending in `-clean` omits the effect stand-ins. The
players are posed wide meshes with Combat limb solves, independent of the
server and the move graphs. No player input is needed.

Stage index zero is frame 1177. Use indices 6 through 87 inclusive for
S032–S034. Keep 0–5 and 88–93 for the joins. For a pickup use scene ticks
`(frame - 1177) * 2 / 3`. The [camera](src/main/resources/stage/s13.json)
and both players share this clock. The actor list is empty because the
stand draws the two meshes directly.

For S12 and S14, sample `BrokenPaving.sample(knight, frame)` on both sides
of each join. Adjacent position differences times 30 give blocks per second.
Heights are relative to Y 80. Runner yaw is east from north, knight yaw
east from south. At 1183 the runner checks at (−3.5, 0, 9.8) facing 18°
and the knight dives at (−.85, 1.48, 1.5) facing −19°. At 1265 the runner
loads at (−.27, 0, 7.15) facing 16° and the knight begins turning at
(0, .08, 4) facing −8°. In BrokenPavingTake the two arc mounts use the solved
fists and the edge rotations from trail and side. The knight's right fist
carries the shaft with a slide on plant. The other hand is free.

For X07 use the SLIPS departure poses at 1183, 1214 and 1243. Their fixed
echoes span 1184–1213, 1216–1242 and 1244–1270. The brush crosses the plane
Z 8.3 at 1193–1202. Stone rises around (0, 80, 5) from 1218. The last chips
clear by 1258. For X24 carry the prior mint and disc tails through 1186
and follow the jaw mounts on the knight. The local effects are placeholders.

One-sided root velocities in world blocks per second, XYZ order. The
first outgoing runner segment is hidden during the rightward escape.

| Frame | Player | In | Out |
| --- | --- | --- | --- |
| 1183 | runner | 2.5, 0, 0 | 19.875, 0, −.75 |
| 1183 | knight | .75, −1.6, 2.5 | 1.86, −4.92, 8.4 |
| 1265 | runner | .75, 0, −2.7 | .3, 0, −.3 |
| 1265 | knight | 0, .343, 0 | 0, 2.04, 0 |
## Remote cuts

Run the S19 rehearsal from the root with S03's figure stand available.
Use a disposable development world. The script builds the arena at (4,80,3).

```sh
mkdir -p build/film
python3 -B testbed/film/s19.py > build/film/remote.shots
./gradlew :testbed:runBossShots -Pshots="@$PWD/build/film/remote.shots"
python3 -B testbed/film/test_s19.py
```

The [camera](src/main/resources/stage/s19.json) and both player figures
share 116 pictures at 30 Hz under `testbed/run/shots/film/remote`. Drop
the first and last for assembly. Add 1576 to the picture index. The
runner clears the shot at 1577, inverts at 1618 and plants facing the
lens by 1624. The knight folds on release at 1667. Neither actor takes
damage.

For the effects pass use `CAGES` in [s19.py](film/s19.py) as independent
world marks with Y above 80. Leave the arrows at departure until 1617,
then follow the runner's hips. Retain the floor cross to 1630. Smear the
floor at 1621–24. Centre the radial burst at 47% across and 45% down
from 1667–77, with fragments from 1670. Follow the cyan tip at 1677,
fade hip wisps by 1684 and clear the knight's head smoke on the cut.
## Interrupted climb

Use the S03 figure queue for two players in the arena. Generate the shot
from the project root and run it in a disposable world. The set replaces
blocks around (10,80,0).

```sh
mkdir -p build/film
python3 -B testbed/film/test_s17.py
python3 -B testbed/film/s17.py > build/film/climb.shots
./gradlew :testbed:runBossShots -Pshots="@$PWD/build/film/climb.shots"
ffmpeg -framerate 30 -i testbed/run/shots/film/climb/%05d.png \
  -vf "$(python3 -B testbed/film/s17.py --matte)" -pix_fmt yuv420p build/film/climb.mp4
```

The [drawing](film/s17.py) and [camera](src/main/resources/stage/s17.json)
cover 60 frames at 30 fps. Frames 0 and 59 are join poses. Check the low
wrap and split knees on the ascent, the blade turning through frames
29–30 as the bars enter, and the snap down at 43. Omit the entire
`-vf` argument for clean playback or when adding screen effects.
This is a pose rehearsal without hit logic, echoes, trails or particles.
## Counter orbit

Play [s15.shots](film/s15.shots) with BossShots on a disposable flat world.
It builds the arena at 0 80 0 and records 59 frames at 30 fps in
`film/orbit`. Regenerate [the scene](src/main/resources/stage/s15.json)
from the repository root with `python3 -B testbed/film/s15.py`.

The scene uses optional `figures` beside ordinary stage actors. Each is a
named FigureClip with a map from joint to prop, sampled on the camera
clock starting at `from` (default zero, absolute time). The stand flips Y
and Z, scales by 0.9375/16 and adds the clip origin. Blade sockets turn
prop Y onto blade Z. Use `stage s15 handles` to include 1338 and 1398.
For any picture f use tick (f − 1338) × 2/3. The next picture after the
last saved one starts Pair and Rock. The scene carries their entry only.

| Picture | Pose and anchors for effects |
| --- | --- |
| 1338–1339 | Fold into Rush. Keep the incoming cloud and needles on S chest until 1344. Copy P at launch. |
| 1342, 1344, 1347 | Blue pulses between P blade_r and S chest. Check S shoulders at 1342 and 1345. Let threads die by 1352. |
| 1354–1364 | Rise sweeps down. Follow P edge_r, fading to rim after 1358. S tilts back at 1357. |
| 1365–1380 | Float loads Mill. S hook, near and far jaw pivots continue independently. |
| 1381–1398 | Slip leaves a pale stand-in at P hips. Keep it through the join, breaking up during Pair. Answer carries the ivory bow on S hook from 1384 through 1395. |

Keep the ambient clock running throughout. P light is a separate hip
attachment. Leave arrows at the echo and continue the spirals. Replace
the opaque echo for effects playback. The two live figures are posed
player models, with no entities, collision, attacks or item changes.
## Second flurry rehearsal

Run [s08.shots](src/main/resources/stage/s08.shots) through BossShots in a
disposable flat world. It replaces terrain near the origin. The 110 pictures
in `film/s08` play at 30 fps. Both players use the figure stand and the
stage camera. See [the join marks](src/main/resources/stage/s08.md) for the
recoil, disc finish and effect attachments.
## Distant hits

Run [s09.shots](src/main/resources/stage/s09.shots) in a disposable
BossShots world with the court available. Watch the backward check,
sideways flight and gather before the jaws meet. See the
[frame and socket notes](src/main/resources/stage/s09.md) for a bare
floor, handles and effect anchors.
## Crossing reply

Run [s16.shots](src/main/resources/stage/s16.shots) in a disposable world
to film the airborne curl, crossing and retreat with and without guide
strokes. See [the drawing and join marks](src/main/resources/stage/s16.md)
for the 30 fps clock, grip targets and camera.
## Vanishing leap

In a disposable world, generate the S18 rehearsal for BossShots from the
project root. It builds an arena around (5,80,0).

```sh
mkdir -p build/film
python3 -B testbed/film/test_s18.py
python3 -B testbed/film/s18.py > build/film/leap.shots
./gradlew :testbed:runBossShots -Pshots="@$PWD/build/film/leap.shots"
```

Watch the red check, low return, backstep and aerial turn in
`testbed/run/shots/film/leap`. The 50 pictures at 30 fps include a handle
at each end. The last should show the hovering knight alone. Use
[the drawing](film/s18.py) for the uninterrupted paths and
[the camera](src/main/resources/stage/s18.json) for the eye and lens.
The figure colours change by switching sections between pictures.
The attack effects and the pale image left behind are separate passes.
## First beam rehearsal

In a disposable shots world, use the film helper with the script from

```sh
mkdir -p build/film
python3 -B testbed/film/flank.py > build/film/flank.shots
```

**Flashing light** in the second take. Both record 114 pictures at 30 fps, 960×720,
under `film/flank-clean` and `film/flank`. Picture zero is the S09 handle
at frame 899 in the clean take. The marked take hides the lead until
the frozen departure appears at 901. Use pictures 1–110 inclusive for S10. The last three are a
provisional pickup into S11. No cut or speed change under the white.
Look for the low plant on the blue band, the right point coming down,
the hook going under and the lead stepping off the band. The actors
are drawings on the wide player rig. They have no hitboxes or attacks.

`figure stage <json>` replaces the stand with a list of drawings for
subsequent stage takes. Each entry supplies a `clip` in the
[figure format](../mods/combat/art/trial/figure/README.md), a `props`
map from joint to arc, scythe, mask, mail, jaws or spark, and `from` inclusive
and `until` exclusive in **scene ticks**. All tracks use the same zero,
including for a partial take. Props use their local +Y for length.
For emissive guides use a negative opaque ARGB box colour. End with
`figure off`. The camera lives in [flank.json](src/main/resources/stage/flank.json).

### S025 and S026 handoff

Use `tick(frame)` from [flank.py](film/flank.py). The returned `lead()`
and `knight()` clips include all joint channels through both handles.
The hips track gives root XYZ relative to (8.5,80,0.5) in model pixels.
Divide by (17.066667,−17.066667,−17.066667) and add the origin.
For velocity subtract adjacent key positions and divide by their
elapsed ticks. Facing is column four of SLIP and BEAM, in degrees.
The item frames are blade_r and blade_l at the solved fists, with
prop_r and prop_l rotating the mesh 90 degrees around X. The knight's
left hand is free. The warm fitting follows pin on the lead's hips.
At 899–900 keep the running lean and gathered jaws. At 1009–1010
carry the loaded right hand into the rush and keep S folded.

Replace `departure()` and `markers()` for X05. Freeze a runner at 901, wash 903–908,
then hold the shaft down −Z from (8.5,81.76,−1.02). Break the core up
at 933. Pass cyan foreground wisps at 950 and 969. Withdraw the core
980–985. The gold volume stays in world space over the lane through
1012 and thins in S11. Keep jaw, mantle and hip tracks alive for X24.
The arrows and spirals continue across both joins.
## Vault film

Run [s07.shots](src/main/resources/stage/s07.shots) through BossShots
in a disposable flat world. The [drawing notes](src/main/resources/stage/s07.md)
give the two player poses, camera clock, loose scythe and jaw tracks,
and the entry and exit marks for adjoining takes.
## S01 arrival and release

Run [s01.shots](film/s01.shots) with BossShots in a disposable world.
It uses the [arrival stand](film/README.md#scythe-arrival). The second
pass adds `clean` after `arrival` to turn off sparks, slash, dust and
halos. Both passes include the jaws and broken pad. In each take, keep
pictures 0–193 at 60 fps for the edit. Picture 194 is the first frame of
S02, a layout guide for the reverse angle. Use even pictures at 30 fps.

### Joining the shots

`Arrival` samples picture numbers at 30 Hz. The root is the eye mark.
Coordinates below are relative to (0,100,0) in blocks. Velocities are
one-picture differences in blocks per game tick, forward at entry and
backward elsewhere. Restart motion on the cut. Lens numbers give eye,
orbit about +Y from the south and elevation above horizontal. FOV is 60°.

| Picture | Action | Root | Velocity | Chest yaw | Lens |
| --- | --- | --- | --- | --- | --- |
| 0 | Dive | −5.26,2.84,−1.65 | .94,−.05,.26 | 55 | −9.83,.52,2.20 / −49,24 |
| 30 | Plant | −.24,2.78,.54 | 0,−.40,−.18 | 383 | −.09,.40,5.40 / −1,28 |
| 80 | Mill | .05,1.84,.11 | .02,0,0 | 385 | 0,.95,3.71 / 0,15 |
| 96 | Release | −.04,2.24,.32 | .005,.029,.026 | 748 | 0,.72,3.78 / 0,22 |
| 97 | Orbit handle | −.63,2.80,−.25 | held | 694 | 0,2.72,8.70 / 0,−13 |

Yaw is the unwrapped BODY channel before camera orbit. HAFT gives the
right fist target from the eyes in the orbit frame. Use the solved fist
for the mount. Rotate Z by the hook angle, Y by negative tilt and X by
roll plus 142° phased in from 12 to 20. During the plant the hook socket stays
at (−.74,.11,.13) from 33 through 77. The grip slides with the shoulder.
Slide .66 blocks along X from 87 to 91.
FREE drives the empty left hand in model pixels.
At 97 detach to (−2.68,−.10,2.1) from the eyes, rotate by
(174,−11,252) in ZYX order inside the scale (1.78,1.22,1.22). The
runner waits with neck (−.58,1.54,3.82), facing north with a 9° turn.
Both blade mounts follow the corresponding fist with 61° local X rotation.
The warm end follows the hip separately until the loadout pass.

X01 can follow the two JAWS triples from the eyes with their independent
bob. Start the blue loops and mint chips live, pass the near jaw at 9,
draw the high slash from 12 through 20 and burst at the pad on 30.
Keep loose dust through 78. X24 can use the lens turn and the drop at
31–33 for exposure. Clear tails at 97.
## Rehearse the short plunge

Generate the two figure tracks from the repository root with
`python3 -B testbed/film/s11.py > build/film/s11.shots` after creating
`build/film`. Play the generated script through BossShots in an empty
development world. It builds over the arena site at −256, 80, 0.
Encode `film/plunge/%05d.png` at 30 fps. The camera file alone gives
an empty take. Each `stagefigure <costume> <figure JSON>` queues one
wide figure for the next stage take, on its presentation clock. The
cast clears at the end. This path uses the Combat rig without entities,
gameplay or move triggers. It textures the upper body and keeps the
split legs and boots painted.

The [drawing](film/s11.py) uses absolute frames. Stage tick zero is
1009. Sample at (frame − 1009) × 2/3. Keep 1010 through 1073. The
outside keys continue this drawing for fitting. For both handles use
the hips track for position, pelvis and velocity, the hand pivots for
the grips and the [camera](src/main/resources/stage/s11.json) for
the eye and lens. The prop mounts rotate local Y onto blade Z.

| Frame | Phase and effect anchor |
| --- | --- |
| 1009–1010 | Load into short rush. Carry the cloud to camera right. Copy the runner and start the loop at arc_r. |
| 1016–1017 | Spring from arc_r. The knight compresses around the pole. Put gold across the lower chest. |
| 1024–1025 | Pass the veil in front of the lens. |
| 1030–1040 | Open wheel. Follow arc_r over the head. Let the gold die away. |
| 1041–1058 | Fold and suspend. No lattice or new light. Keep the wand separate from both edges. |
| 1059–1064 | Direct drop. Start the left wheel at 1060 and the floor star below the runner at 1061. Clear by 1065. |
| 1065–1073 | Low settle. Only residual embers and continuous ambience survive until the cut. |

These are cues for the effects pass. The clean take carries the props'
own lights throughout.
## Double suspension

Run [s06.shots](src/main/resources/stage/s06.shots) in a disposable flat
world through BossShots. It replaces the surface under the court and changes
game rules. Two film player figures share a 99-frame camera track. See the
[pose and effects pickups](src/main/resources/stage/s06.md) for the joins.

## Vertical wheel rehearsal

Run [s05.shots](src/main/resources/stage/s05.shots) with BossShots in a
disposable flat world. It builds a temporary court and records a 4:3 take
at 30 fps. The stage includes f419 and f495–496 as handles. Use pictures
00001 through 00075 for S013 and S014. The first camera tick is f419.
Use `Scene.load("s05").view((f - 419) * 2.0 / 3)` for the eye and target.

For joins and effects sample `new VerticalWheel(f).sample()` at fractional
picture numbers. Positions are in model pixels from (0, −60, 0). Multiply
by (1, −1, −1) and 0.9375/16 before adding that origin. Apply the same
basis after each joint rotation. The chest pivot is the neck. The middle
of the two thigh pivots gives the root. Difference the roots at f ± 0.75
for travel per tick. Use the head's local −Z for gaze. The cyan, twin,
warm and hook mounts take PropModels directly, with +Y toward the tip.
Keep both arc blades distinct from the light on the hip rod.

* f420 starts in Wait opposite a hovering low guard. Both roots are
  stationary. The two jaws and weapon lights continue across the join.
* Take the standing echo from f443 for f444–474. Keep it at departure.
  The loose pole leaves at f442 and returns at f475. Follow its +Y end
  through the wheel. Anchor the ivory rim separately through f465.
* At f495 the runner has started to coil for the next rush. The knight
  is floating again. Carry the final small crown wake and ambient lights
  through the join. The wake, echo, scratches and atmosphere are cues for
  separate effects passes. This take draws the players and props only.

The wheel turns about local Z. Use the same enlargement as WheelStand
for a trail point. Multiply its offset from the hub by
`1 + 0.27 * clamp(min(f - 441, 476 - f) / 3, 0, 1)`. Do this before
rotating the offset. Do not scale the hub position. Sample the blade
between pictures for the fast turns. The jaws follow the two independent
phases in WheelStand and stay behind the cast.
## First flurry

[Film S04](film/s04.md) for two player drawings on the stage clock.
The script records the same camera and wrist tracks with and without
sweep guides. The second take shows the three overlapping cuts at 364.
## First orbit

Run [s02.shots](src/main/resources/stage/s02.shots) through BossShots in a
disposable world with the arena set. The [drawing notes](src/main/resources/stage/s02.md)
give the two player tracks, released hook, frozen poses and join frames.

## Pass behind

Generate the S03 rehearsal from the project root and feed the result to
BossShots in a disposable world. The script builds the arena around (0,80,0).

```sh
mkdir -p build/film
python3 -B testbed/film/s03.py > build/film/pass.shots
./gradlew :testbed:runBossShots -Pshots="@$PWD/build/film/pass.shots"
python3 -B testbed/film/test_s03.py
```

The [camera](src/main/resources/stage/s03.json) moves around both figures
while the runner crosses the seal. Watch the change of sides before the
second attack. The wheel should turn above, left, below and right before
the bodies hold. Look for 92 frames at 30 fps under `run/shots/film/pass`
in the testbed. The first and last are joining poses. This take has no
damage, particles or drawn trails.

Use `figure stage <json>` once per player before a stage command. The next
take consumes all queued drawings and samples them at the camera's tick.
Use `figure off` to clear the queue and regular drawing. The optional
`props` object maps joint names to arc, wand, scythe, mask, mail or jaws.
Blade meshes point along local Y, so the [drawing](film/s03.py) mounts
them a quarter turn around X from the figure's blade tracks.

## World fracture

Run [fracture.shots](film/fracture.shots) with BossShots in a disposable
world. It builds a pillar grid and records a clean view, the scythe
reference colour cues, then a clean view again. The shot includes rapid
high-contrast flashes. For a clean take omit both trailing arguments.

```
61 film f6 78 fracture 2748
```

The last number is the first absolute frame at 30 fps. Each pair of
60 fps captures shares one exposure. Keep even captures for 30 fps and
check the film log for missed pictures. The world bends at 2749, splits
at 2756 and goes flat blue only at 2758. A second burst at 2841 separates
the channels from 2843 through 2847. The last wedge clears by 2863.

A scene clock can call `FracturePass.draw(frame)` on the render thread
with the main framebuffer bound after world effects and before overlays.
Call `FracturePass.close()` at the end of the take. Every pane samples
the current draw. No earlier exposure contributes at a cut or resize.
Keep overlays off for the solid exposure. This pass supplies no actors,
slash lines or floor effects.

## Light the court

Run [court.shots](src/main/resources/stage/court.shots) through BossShots in a
disposable flat world. It replaces the paving and builds a short wall. The
first two takes show the [cages](src/main/resources/stage/cage.json) and
[field](src/main/resources/stage/field.json) with a costumed player. The
last two repeat the same marks without the player from other angles.

Add an optional `lights` array to a [stage scene](src/main/resources/stage/README.md).
Each entry has a `kind`, a world point `at` in blocks, start `t` and positive
`duration` in ticks. A negative start picks up a cue in progress.

* `cage` centres the smoke at `at`. Set `radius` and vary `seed` to change
  the cuts. Lower the centre below the paving to expose just the crown.
* `chord` joins `at` to a second world point `to`. Set `width` at the middle.
* `field` puts a disc on a flat floor at `at`. Set `radius` to the distance
  to the desired rim. Optional `spokes` counts rays, `yaw` turns the first
  from +X toward +Z in degrees and `seed` varies their bright marks.
  A positive `period` pulses the reflected light once per that many ticks.
  The reflection is a painted wash. Raised blocks hide it.

Only the stand draws these cues. They follow the stage clock and do not
place blocks, cast light on entities or affect combat.

## Check a stage pickup

Run the following from the repository root on a fresh stand. Use an empty
film output directory or move previous probe folders aside. The checker
rejects stale numbered images.

```sh
python3 "$HELPER" film testbed/src/main/resources/stage/seek.shots
python3 testbed/film/seek.py
python3 -B -m unittest discover -s testbed/film -p test_seek.py
```

The three short probes enable trial mirroring while a pair of players
changes moves in the air, four actors share a lateral camera move and
a dual wielder crosses two skeletons. Their costumes and prop sockets
are real. The moves, cloth mounts, sets and mob reactions are stand-ins.
Each pair runs 24 frames at 30 fps. The second take starts saving at
tick 8 (frame 12) after replaying the same scene from zero.

Append `audit` to a full stage command such as
`stage seek_s1809 s1809-late 8 16 audit`. This replaces `audit.jsonl`
in the take folder. Each actor has one row per render. A saved index
of −1 means warm-up. The mirror flag records whether the trial loop
skipped that actor. The requested and shown entries identify the latest
dispatched action and the current Combat run. The ownership flag checks
object identity too. A tick dispatches through its ending mark, even
when the frame interpolates an earlier time. Starts count move and hold
visits. Ages are elapsed scene ticks for each reached action in script
order. They do not count individual particles or sound playback.

Projected positions use fractions of image width and height from the
top left. Left and right sample drawn props on the corresponding hands.
The hook uses its long tooth and the butt uses the opposite pole end.
Panel mount tracks the lower back on the posed torso. It cannot detect
cloth lag. Head is the top of the upright bounding box. The checker
divides screen distances by that actor's projected bounding height.
Mark to feet compares the requested fractional route with interpolated
feet, which can differ around a corner even with identical playback.

The checker prints one JSON object per probe. It compares actor state
through warm-up and all saved PNG bytes on the overlap. A missing
image, actor, required socket, exclusion or visit, a changed run or
a different pickup fails the check. Duplicate images within each
take are reported separately since a hold can be intentional.

## Editing stage takes

Use [Edit](film/Edit.java) offline after the camera, combat and world effects
have rendered. Work in a private directory under `build/`. Each line of the
edit list has seven tab-separated fields. Image paths are relative to the
list. Use `-` for absent layers and start comment lines with `#`.

| Field | Meaning |
| --- | --- |
| frame | First output index, then consecutive integers |
| A | Opaque take PNG, with its source index in the filename |
| B | Optional second take, including motion through the overlap |
| b1000 | Incoming share from 0 to 1000, zero without B |
| matte | RGBA cover, e.g. black with a transparent aperture |
| glow | Selected foreground RGBA pass allowed across the matte |
| type | Screen graphics RGBA pass, above all other layers |

Keep every input the same size. The editor blends display RGB, then paints
the last three layers in order using straight alpha. Reuse one type path to
keep it level through rolls and cuts. To hold rain and particles too, repeat
the same row with only the output index changed. Jump to the intended source
on release. Use the already rendered glow with transparency outside the
selected effect. An opaque black background will cover the action.

From the repository root with a JDK and Python 3, generate the example lists
once. Supply the named local takes and original plates before exporting.
The two moving handles start together at frame 859. The rain take starts at
640. The court and its isolated rim start at 2546. Each directory starts at
`00000.png`. The lists use only the samples needed.

```sh
mkdir -p build/edit
python3 testbed/film/edit_cues.py build/edit
java testbed/film/Edit.java build/edit/blend.tsv build/dissolve
"$FFMPEG" -framerate 30 -start_number 859 -i build/dissolve/%05d.png \
  -c:v libx264 -pix_fmt yuv420p -crf 14 build/dissolve.mp4
```

Export to a fresh directory each time. Compare two exports with `diff -qr`.
The index repeats the edit decisions. Each source repeat column shows
`reuse` for the first path used again or names the first matching path for
a possible capture stall. The last column names the first matching output
frame. Matches use RGB CRC32 as a diagnostic. Check exact holds on PNGs
before lossy encoding.

```sh
javac -d build testbed/film/Edit.java testbed/film/EditTest.java
java -ea -cp build EditTest
```

## Plant a staged figure's feet

Use a fixed figure origin and put travel and facing in the joint tracks.
Add a top-level `plants` array to the figure JSON. Times are scene ticks.
For example, this pins the right boot at a floor mark through tick 7.5.
The left boot takes its own sole centre from the raw pose at tick 8.

```json
{
  "plants": [
    {"foot":"r", "from":2, "to":7.5, "at":[4,80,-7], "roll":1},
    {"foot":"l", "from":8, "to":12, "roll":0.75}
  ]
}
```

Order each side separately. Both ends count. Leave room on each side
of the span for `roll` ticks (default zero) to turn over the heel on
arrival and toe on departure. Rolls on the same side must stay apart.
The stand levels the boot with its initial heading and uses the drawn
thigh to aim the knee. It samples the start pose even on a late pickup.
The foot joint and its children follow the solved leg. There is no
collision query. Check the world floor and keep intentional skids free.

To find candidates on a flat set, run the following from the repository
root with the W08 drawing available. Use the zero-based figure index, last
tick and floor Y. The first output array proposes runs of three or more
samples at most 0.08 blocks from the floor and moving at most 0.13 blocks
per tick. Review them before pasting. A sunk or floating foot needs an
explicit `at`. For existing spans the report compares maximum 3D sole
displacement from first contact every sixth of a tick, including both
ends. Shorten the span, move the mark or adjust the seat if the ankle
cannot reach. Check landing error too. A stationary miss has zero slide.

```sh
mkdir -p build/film
python3 -B testbed/film/w08.py | python3 testbed/film/plants.py w08 > build/film/w08-fit.shots
./gradlew :testbed:plantReport --args="build/film/w08-fit.shots 2 49 80"
```

Use the same filter with `s14.py`, `s14` and arguments
`build/film/s14-fit.shots 0 50 80`. Run each script through BossShots
in a disposable world. For the original drawing omit the filter.

The terrace uses its own rotating boxes. On a tree with the W01
drawing, run `git apply testbed/film/w01-plants.patch` once if
`TerracePlants.java` is absent. The adapter converts the two legs
to the fixed frame at 16 pixels per block and splits the last three
pixels into a boot. To compare, keep the first stage command in
`w01.shots` and change the second take name from `w01_clean` to
`w01_fit`. Both takes then include the contact flashes. The adapter
also raises the seat through the low check to leave room for both
shins. Run `TerracePlants.main` on the testbed classpath for its
seven span measurements.
## Shared weapons cast

[Cast](src/main/resources/stand/cast.json) selects private mob doubles by
stage scene name. Use a disposable stand. Run [cast.shots](film/cast.shots)
to see the moves from a fixed view. Three columns change every 36 frames.
Read across the screen from the left.

| First frame | Left | Centre | Right |
| --- | --- | --- | --- |
| 0 | K approach | Z reach | P background march |
| 36 | K alternating high cuts | D low cross and reversal | U overhead club |
| 72 | K turning leap | K recoil | U side fall |
| 108 | A jab | A seated fall | L shield advance |
| 144 | R thrust | B draw and release | Q chop |
| 180 | Q2 recoil | Q fall | N watch |

Run [w01](film/w01.shots), [w06](film/w06.shots) or [w09](film/w09.shots)
in separate flat worlds to see them with the hunter. Add 0, 497 and 741
respectively to the take index at 30 fps. The incoming bank starts at
859. The clean takes suppress the passage effects and keep the same cast.

Each role selects a body and optional SocketKit. Each take gives the edit
frame of the first exposure and one track per appearance. Path rows give
absolute frame, world X Y Z at the floor and unwrapped Minecraft yaw.
The last mark is exclusive. Cue frame and span use the same clock.
A loop repeats every span until the next cue. A single move holds its
last pose. Start the cue before the first path mark to pick up mid-stride.
Use an out mark for Gone. Render the puff separately. The stand makes
no AI decisions and spawns no mobs or projectiles in the level.

### Weapons edit marks

Ranges below include both endpoints. These are directions for reusing
the drawings, including shots that still have their own actors.

| Role | Frames and drawing |
| --- | --- |
| K terrace skeleton | close 0–49, twin 50–73 (anticipate at 41), close 74–142, flinch 143–183, close 184–215, cross 216–229, fast close 230–281, close 282–321, load then leap 322–361, pursuit 362–418, wait 419–442, fall 443–471 |
| Z first walkers | shamble 0–142, flinch 143–169, fall 170–196, gone 197–215. Field fall 506–529, gone 530–555 |
| D armed walker | close 506–555, cross 556–599, twin 600–618, cross 619–638, twin 639–654, exit 655–705, close 706–791, cross 792–864, spread 865–888, flinch 889–899 |
| U leader | shamble 506–555, club load 556–599, strike 600–669, rise 670–705, shamble 706–755, fall 756–783, gone 784–791 |
| U and U2 bank | shamble 865–890, flinch 891–899, shamble 900–939, split fall 940–964, gone 965–974 |
| U2 and U3 | shamble 771–791, offset clubs 792–864 |
| A iron walker | jab 975–1009, flinch and slide 1010–1048, march 1049–1079, seated 1080–1104, gone 1105–1114 |
| L shield skeleton | march 1115–1139, flinch 1140–1169, march across 1170–1198 |
| R long blade | flinch 1115–1122, march 1123–1139, flinch 1140–1169, jab 1170–1198 |
| B bow | aim 1199–1272, release 1273–1300, aim 1301–1359, release 1360–1384 |
| Q and Q2 cave | march 1385–1394, chop 1395–1427, flinch 1428–1450, jab 1451–1472, chop 1473–1492, double flinch 1493–1534, chop 1535–1540, double flinch 1541–1582, chop 1583–1594, flinch 1595–1608, fall 1609–1635, gone 1636–1653 |
| N distant | stand 1654–1686 |
| Final Q | march 1687–1691, flinch 1692–1699, jab 1700–1712, chop 1713–1718, flinch 1719–1746 with edit hold from 1730 |
| Background | P march 0–505, fog shamble 506–864, cave march at 1575 and 1677. Chickens, weather and distant crowd density belong to set dressing. |
