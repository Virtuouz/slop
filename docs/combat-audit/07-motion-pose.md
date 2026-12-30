# 07 · Authored motion and the final pose

Inspected commit `fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099` · Part of #772

**Derived · review §§4.1, 4.6 confirmed.** A player can swing with the whole body. In the opening sword
cut the right knee spans 75°. In Aveline's first cut the right shin bends through 86°. The first question
is **what survives a change of plan**. The player export keeps the knee bend but loses the interval when
the foot bears weight. An axe or dagger has no authored knee track at all. Those are different problems.

**Hypothesis · proposed.** Keep the blade path. First measure the final soles and steel on `wrath →
middle` at full, half and denied travel. Preserve the ultra on film before changing it. If the feet stay
put and observers still see only arms, compare the timing of the hips, chest and braking foot with the
ultra. An animator can change that order without a new skeleton.

### Evidence key

Labels apply through the paragraph, list or table they introduce. Review numbers refer to
the supplied Slop review. Proposed work and unseen symptoms are hypotheses. Paths below
expand from these roots. Java class names imply `.java`. Numbers are source lines.
Binary evidence uses the decoder lines and the named track and tick range instead.

- C = `mods/combat`, W = `mods/weapons`, B = `mods/bosses`, F = `B/art/scripts/aveline_fight`.
- M = `C/src/main/java/io/github/virtuouz/slop/combat/impl`, API = `M/../api`.
- J = `C/src/client/java/io/github/virtuouz/slop/combat/client`, P = `J/pose`.
- T = `C/src/test/java/io/github/virtuouz/slop/combat/impl/clip`.
- D = `C/src/main/resources/data/slop_combat/slop_combat`, A = `C/src/main/resources/assets/slop_combat/slop_combat`.
- WD and WA use W and replace the first `slop_combat` after data or assets with `slop_weapons`.
- BD = `B/src/main/resources/data/slop_bosses`, BA = `B/src/main/resources/assets/slop_bosses`.

## What actually moves

**Verified · review §4.1 confirmed.** WD/weapon/{sword,hammer,dagger,ultra_greatsword}.json 1–5 and
D/weapon/{axes,swords}.json 1–5 assign the kinds. D/moveset/sword.json 51–60 selects graphs for single
sword light and heavy, plus a separate ability. D/moveset/hammer.json 1–44, axe.json 1–44, dagger.json
1–66 and WD/moveset/ultra_greatsword.json 1–63 have no `moves`. M/move/engine/Weapon.of/whole 22–45
selects a pair first and requires every named plan. The stock
`mods/*/src/main/resources/{data,assets}/*/slop_combat` inventory has five movesets, no ordinary
greatsword moveset, no `dual/*.json`, three combat player graphs, two player clips and three animation
sets. Pair sections inside animation sets do exist.

**Derived · compiled player keys.** A/clip/{sword,passing_cut}.clip, SLCP version 1. Read the body before
the separate own view per M/clip/Clip.BODY/readTracks 29–39, 105–147. For each joint take every pair of
stored keys inside the inclusive clip interval. Normalize each quaternion and take the largest `2
acos(min(1, abs(dot)))` in degrees, rounded. This measures separation. Hip Y is max minus min of signed Y
shorts divided by 64 in source pixels (1024 per file unit, 16 pixels per unit). No interpolation, aim,
travel, blending or inverse kinematics in this table. R/L are before mirroring. Intervals come from
D/graph/sword.json 6–35, sword_heavy.json 6–14 and passing_cut.json 6–15.

| Clip interval | hips | chest | head | arm R/L | elbow R/L | leg R/L | knee R/L | hip Y |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| sword wrath 0–8 |72|110|14|136/173|60/14|73/68|75/39|2.06|
| sword middle 8–21 |78|103|17|135/123|66/20|89/82|33/88|2.00|
| sword high 21–40 |46|77|19|101/126|70/24|104/118|95/76|6.44|
| sword shoulder 60–78.75 |90|136|19|133/180|62/16|102/126|108/104|3.08|
| passing_cut pass 0–22 |68|111|60|123/73|52/18|94/64|62/101|2.77|
| sword whole file, key counts |151|170|76|255/205|153/109|193/186|182/162| |
| passing_cut whole file, key counts |49|51|46|58/61|37/34|70/67|59/62| |

**Verified.** These eleven tracks are mandatory. Upper limbs, pelvis, chest and head turn in body space.
Knees and elbows hinge relative to the upper segment. Only hips need position. Feet, wrists, waist and
weapon are absent as independent body tracks. See M/clip/Clip 14–59, Drawing.body/limb 46–72,133–147 and
C/art/bake.py body 239–251.

**Derived · legacy targets.** For each listed attack take max minus min among explicit JSON keys per
channel. `turn` gives hip/chest yaw in degrees. Other columns are pixels. Hands show forward range, feet
show forward range across from weapon / weapon side. These are targets before grip adjustment. A zero can
mean one explicit value. M/pose/Channel 13–49 and Track.Key 13–20 define the channels and sparse keys. No
independent knee, elbow or head keys here. See A/animation/sword.json light 35–320, heavy 321–465, pair
466–1162, hammer.json light 46–301, heavy 302–457, pair 458–1163, WA/animation/ultra_greatsword.json light
37–1130 and heavy 1131–1205.

| Attack | keys | turn | hip Y | hand / other Z | feet Z |
|---|---:|---:|---:|---:|---:|
| sword fallback lights 1, 2, 3 |7,7,9|51/102, 34/78, 36/70|1,1.7,3.7|13.5/9, 13.8/5, 14/9.2|1.8/3, 0.4/2, 5.2/2.2|
| sword fallback heavy |10|64/136|2.2|19/12.5|5.6/2|
| hammer lights 1, 2 |11,11|67/130, 56/120|1.8,1.8|12.8/10, 11.4/7|3/2.2, 3/5.8|
| hammer heavy |13|30/48|4.9|21.7/5|6.8/1.2|
| ultra lights 1, 2 |11,11|73/138, 72/146|1.4,1.2|24.5/15, 19.4/18.6|4/3.6, 6/4|
| ultra lights 3, 4 |11,11|28/52, 30/46|1.4,5.6|10.3/3, 22/4.8|6/4, 4.6/1.4|
| ultra 5 forward, back |10,10|58/116, 58/116|3,2.8|21.8/17.6, 20/21.6|6/2.6, 2.2/5|
| ultra 5 left, right |10,11|58/116, 62/116|3,3|20.4/17.1, 18.8/19.2|3.6/3.6, 3.6/3.6|
| ultra heavy |6|40/86|2.4|20.2/0|5.6/1|
| sword or hammer pair, main 1, off 1 |8,7|52/102, 30/85|1,0.8|13.5/5, 1.4/13.5|1.8/2.8, 0/1|
| same pair, main 2, off 2 |7,7|19/52, 14/42|0.6,1.5|14.2/0.6, 2.8/14|0.2/0, 0.4/1|
| same pair, both, heavy |7,10|27/43, 8/14|3.3,2|14/12.4, 17.6/17.6|4.2/2.4, 5.8/1.8|

**Verified · review §§4.1, 6 confirmed.** Ultra light 3 also keys `spin` to 360° (WA animation above
312–428). Ready has drag 1 and grasp 0 (3–19). Heavy asks for both hands at 0.14 and −0.03 blade lengths
with grasp 1 (1131–1152). Its moveset steps 0.5/0.5/0.5/0.6 then dashes 2 blocks in a chosen direction.
Heavy steps 1.5 and tests a 4.6 by 1 line. M/Swings.strike 668–684 uses M/Targets.reaching 30–34
independently of pose.

**Verified.** Axe and dagger each have zero authored attack bone keys, solo or as main hand of a pair.
Ultra also lacks `pair`. P/Animations.of/apply 51–68,77–95 selects by main moveset and can return null on
settings, missing set or missing pair. P/PlayerPoses.swing 462–487 and 705–731 choose calculated frames
when no body replaces them. M/pose/SwingPose.of/style 58–115 uses shape, speed and side.
P/ThirdPerson.arms/stance 311–353,367–403 turns shoulders, aims arms and spreads legs from lean. Its step
weight vanishes at walk speed ≥0.25. Crouching or riding skips that stance.

**Derived.** First light axe and dagger arcs of 90° and 70° yield sweep half angles 65° and 55° with tilts
4° and 36° respectively (D/moveset/{axe,dagger}.json 4–15). At full stance weight the same generic legs
target −0.5 and +0.4 radians. These are procedural parameters. No measured joint excursions are available
for those two.

### Aveline as a control

**Derived · review §3 confirmed for the bake.** BA/animations/entity/aveline.animation.json line 1,
`animations.fight_{first,row}.bones.*.rotation.*.vector`, whole clips including tails. Of 40 fight clips,
first has 69 rotation tracks with 63 varying, row 106 with 102 varying. Count distinct stored vectors per
bone. Below are max minus min Euler components in degrees. Y for turns, X for flexion. Euler wraps and
parent rotations preclude comparing these directly with player quaternion spans except for simple hinges.
Even a keyed hand can be constant. The left hand of row has two identical rotation keys.

| Clip | root Y | hips/waist/chest Y | head Y | arm X R/L | forearm X R/L | thigh X R/L | shin X R/L | scythe Y |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| first |48.97|37.99/26.96/34.96|99.31|50.14/235.43|107.83/151.88|80.91/34.68|86.15/51.21|75.71|
| row |744.97|30.98/26.99/20.85|63.89|100.97/744.10|114.35/79.17|62.61/45.55|39.61/45.51|69.24|

**Verified.** B/art/scripts/aveline.mjs build 34–39,75 gives root → hips → waist → chest, then articulated
arms, hands and grips. F/first.mjs first 37–41 draws root, body, scythe and both steps together.
F/actor.mjs steps/actor 39–82,85–121 maps stage targets to the model, fits the weapon and handles support
reach. F/bake.mjs baked 81–136 samples quarter ticks, extracts scythe and limb transforms, removes
horizontal root from the clip, exports step, inverse step (`stand`), contacts and grip rows. `stand`
locates the origin. It isn't a record of which foot supports the actor.

**Derived.** F/first_moves.mjs made/first 17–25 adds 1.5 ticks after the windup. F/first_plan.mjs first
9–10 trims 1.5 off the front. Thus cut [12.2,15] survives unchanged inside a 20.5 − 1.5 = 19 tick stroke.
BD/slop_combat/graph/aveline/first.json 57–60,255–266 confirms main, blade, radius 0.35 and damage 1.

## One sword drawing to the screen

**Verified · source and bake.**

1. C/art/clips/sword.py STEPS, FEET, carried, feet, deep and pose 13–25,111–117,170–224
   describe the phrase. The chest samples its curve at t+0.5. The right arm sets the
   weapon. The left gets a free gesture and `blade_l` is deleted. The hips sink to
   accommodate the soles. The separate eye view uses own 227–244.
2. C/art/bake.py leg/body/bake 214–300 solves legs, flips axes, divides hips by 16 and
   writes linear samples every 0.25 tick in seconds at 20 ticks/s. C/art/clips/slop_combat/sword.gltf
   line 1 contains the nodes and embedded buffer. M/clip/Gltf.read/animation/keys 37–78,
   94–146 checks one embedded buffer, 4 MiB, flat nodes, linear rotation/translation,
   shared time accessor for a node's place and turn, and unit turns.
3. M/clip/ClipCompiler.compile/blade 44–133 requires matching blade, hip, chest, upper arm
   and elbow times. M/clip/Rig.fist 17–51 reconstructs neck, shoulder and closed fist,
   converts model pixels at 0.9375/16 blocks per pixel. Rotate the drawn −Z blade by
   180° about Y to get +Z. Right becomes main, left off. `track_*` passes separately.
4. ClipCompiler.track/straight/files 27–32,135–183,240–270 reduces tracks independently
   with 1/1024 position and 0.1° turn tolerances before rounding. M/clip/Clip.write
   65–99 packs body and optional own view. A/clip/sword.clip has no blade.
   D/path/sword.json tracks.main 1–309 has grip and quaternion in blocks from feet,
   +X left, +Y up, +Z forward. M/move/Track.at 142–151 lerps place and slerps turn.
5. M/move/MoveData.register/plan 34–69 syncs graph and path registries and caches plans.
   M/move/Plan.of 20–80 checks path by node clip ID, end including rest and required tracks.
   P/Clips.prepare/apply/get 42–81 separately reloads client files and warns once per
   missing ID. No client skeleton is required for M/move/engine/Course.sweep 273–288
   and M/move/hit/Sweep.find 34–60,194–195 to test the live interval.

**Verified · clocks and orientation.** M/move/engine/PlayerMoves.begin 291–325 tries a link before
starting a fresh action. M/move/engine/Wish.of 41–74 records speed, hand lengths and left dominance.
M/move/Run.stepped/pose/world/edge 252–306,329–367 samples `from + tick(time)`, scales edge Z by hand
length, reflects X for a lefty and uses M/move/Stand.world 23–31 to pitch around shoulder height, yaw and
add feet. A directed step keeps its chosen side. D/graph/sword.json 2–35 gives blade Z 0.2/0.55/0.9,
radius 0.05. Tilt defaults to 45° and high overrides to 40° (M/move/Graph.Node 439–441).

**Derived · review §4.2 confirmed for the pose clock.** At speed 1.6 the 12.5 swing factor is 1
(M/move/Timing.of/strike 24–62,84–86). Wrath strikes 3.2–5. M/move/engine/Rules.open/link 14–51 opens at
6.5. An eligible light there starts middle at 8, at clip time 8. Its live clip times are 11.2–13. High
enters at 21 and strikes 28.2–30. Heavy shoulder instead starts at 60 and strikes 63.2–65. These are clip
coordinates, independent of wall time at other speeds.

**Verified · client order, owner and observer.**

1. J/move/MoveReceiver.run 30–56 routes self to OwnMove, creatures to watch and remote
   players through RunClock and plan reconstruction. J/move/OwnMove 290–300 and
   ClientRuns.go/set 69–95,156–174 feed predicted or observed stands into M/move/Seen.
   Seen.stand/at 130–142,206–216 interpolates and calls Run.world.
2. P/MovePoses.register/tick/time/contact 134–227,281–317 updates after ClientRuns.
   It renders at now − 1 + partial minus visual halt. Contact can delay the picture
   and trail together. The server sweep never asks Playing for this time.
3. J/mixin/PlayerRendererMixin 20–47 and P/Bodies.turn 300–305 route ordinary facing
   to P/MovePoses.turn/faced 57–68,337–394. Runs face the stand, holds face view yaw, rests
   face body yaw. A change of kind or action eases yaw error over three ticks.
   Riding and menu poses keep body yaw.
4. J/mixin/PlayerModelMixin 49–73 calls P/ThirdPerson.pose/weapon/layers 70–113,133–174
   after model setup. Clear old bends, pose legacy weapon and roll, overlay MovePoses
   unless Bodies.moves, then try Bodies.pose and recopy skin layers.
5. P/MovePoses.pose/drawing/there 419–490,502–602 takes the current limbs as base.
   M/clip/Drawing.body/held 24–95,133–147 reflects the right-led drawing, reconstructs
   fists, soles and bend directions and replaces tracked fists and weapon axes.
   M/pose/Stance.looking 307–334 limits hip rise and leans the chest. Crouch sinks it.
   Head adds authored rotation to look. Riders keep base hips and pelvis and twist above.
   In a running world pose within 0.01 of scale 1, transform Seen's grip, +Z and +Y
   back into model space. Missing samples retain the local target.
6. P/MovePoses.Mending.at/intoPass 103–130,493–499 then offsets the drawing.
   M/pose/Stance.mended/mix 128–195 includes fists, weapons, hips and feet.
   It interpolates positions, slerps turns and lifts feet between stances. Pass can
   add a lead foot lift. The effective masks are upper weight, leg weight (zero riding),
   walk mix on feet, tracked hands and special cases. There is no authored joint mask
   in M/clip/Clip.BODY or M/move/Graph.Node 368–385.
7. M/pose/Stance.solve/arm/leg 373–439,447–479,517–543 pulls toward the worse of
   **both** fist errors. First rotate chest, then shift hips, then solve arms and legs.
   Slim arms use 0.5 pixel lateral offset versus 1. Armed elbows can change bend direction.
   M/pose/Limb.reach 20–53 points toward unreachable goals. P/MovePoses.pose 471–485
   applies solved upper parts at min(1,4 × weight), legs at weight with a rider exception.
8. J/mixin/ModelPartMixin 17–51 copies bends through copyFrom for skin and compatible
   armor. P/Bending.draw 116–154 draws bent parts. PlayerModelMixin 70–73 follows
   the bend into the hand. J/mixin/ItemInHandLayerMixin 28–72 and P/ThirdPerson.holdItem
   532–558 compute the ordinary item transform first. P/MovePoses.holdItem 619–645
   aligns blade and flat in hand space and blends grip to fist. P/ItemGrip.edge/of/turn
   40–97 uses display transform, outline or default diagonal grip, and separate edge
   metadata or sprite estimate. A loose throw uses world rendering (MovePoses 648–746).

### What a join keeps

**Verified · review §4.6 confirmed.** M/clip/Playing.tick/find/holding/joined/into 14–24,68–105,139–266
retains successive runs, replaces same action/node corrections and reuses the last sample at equal or
earlier times. A fresh hold raises the first pose over five ticks. Entry eases in over the time to the
first blow minus 0.5 tick, clamped to 1–3 ticks. On run or kind change, same clip within 0.75 + 2 ×
elapsed × pace continues. Otherwise the change counter starts a new offset decay from the first sampled
change. Mending remembers the last corrected drawing before base mix and solve. It has no outgoing
velocity sample.

**Derived.** At reference speed wrath reaches full weight at 2.7. A prompt middle continues without a
reset. Stop after wrath and the picture jumps from time 8 toward rest 40–46, using offsets. Rest lasts six
ticks here, up to twice that when slow, fading over the last 60%. A break at tick 4 freezes that sample
and fades over four ticks. Two ticks later a fully weighted pose still contributes 50%. Busy guard, roll
or use marks a break only with no current run. Otherwise early disappearance must precede end by more than
1.5 ticks (P/MovePoses.tick 175–187, P/PlayerPoses.busy 617–620). Fading does not schedule contact.

**Verified · heavy control.** P/PlayerPoses.tick/body 313–369,798–821 combines stance, gait, grasp and
local sway. M/pose/BodyMotion.hold/swing/change 208–243,324–347,581–593 and Flow 77–106,186–205 time the
neighboring strikes and eye view. A matching next strike can correct phase and pace. A roll calls stop and
returns toward standing over four ticks (PlayerPoses.roll 623–630, BodyMotion.stop 452–456).
Leftover.Fading 40–59 estimates velocity and acceleration from three samples.
P/ThirdPerson.whole/drawnItem 205–256,622–657 uses model length, optional drag and the solved grip.
M/pose/Skeleton.of/foot 79–113, 139–183,393–432 mixes gait and jump, places shoulders and solves bent
limbs. With grasp, six passes pull the main fist toward a reachable shaft grip then tilt the blade.
M/pose/Gait.turn/foot 165–187,234–253 already compensates standing turns and cycles steps.

### Where the camera separates

**Verified.** J/mixin/ItemInHandRendererMixin 32–56 → P/FirstPerson.render/weapons 54–104 →
P/OwnMoves.render/usual 58–146,220–230. Same Playing time, separate per-hand mending. M/clip/Drawing.own
103–131 takes eye-relative fists and elbow wishes. M/pose/OwnHold.of/usual/gripped 26–48,89–102 constrains
forearms and compresses the path fallback. Use, scoping or an occupied untracked off hand declines this
overlay. OwnMoves scales items and draws its own trail. Legacy `view_*` keys also have separate timing
(M/pose/Channel 48–65, Flow 77–79). ClipCompiler.compile 75–88 requires equal ends.

**Hypothesis · proposed, review §5.5.** The owner allows fully distinct views. That supersedes any
requirement to match silhouettes. Presentation can crop, shorten the onscreen blade, change hand arcs,
hide a windup behind the shoulder and retime recoil independently. Author a close shield catch even if
third person needs a wide counterbalance. Preserve the action ID, live beat, cancel and outcome. Never
feed the camera blade to Sweep. Try different curves on today's shared duration first. Independent
duration needs a new time mapping.

## Failure probes

**Hypotheses · review §§4.4–4.6, 5.5 and 6.** Symptoms are unproven in game. Each row gives the first
loss, a control, the smallest distinguishing test and a proposed owner. Verified mechanisms and derived
quantities use the trace above and the notes below.

| Symptom | First loss and counterexample | Experiment and owner |
|---|---|---|
| Feet skate into a wall | sword.py feet bakes planned compensation into local legs. Full travel cancels it. | Replay middle at 100/50/0% with fixed yaw. Track final world sole and pelvis each frame. Shared runtime should anchor during support and release on lost ground. Authored performance supplies plant and replant times. |
| Knees straighten or hips float even on flat ground | Drawing.body reads hips with the world conversion. Rig.fist uses the source scale. The path grip uses blocks correctly. | Compare the same raw hip through both conversions before solve, then sole height and hand error after solve. Shared runtime should resolve units before adjusting keys. |
| Jump seems to kill a swing | RollInputMixin can suppress takeoff. Once airborne MovePoses.tick can replace feet while the upper clip survives. Authored flight is exempt from that override. | Press during the step then after it. Log jumping, takeoff, node, walk and weight. Combat policy owns takeoff permission. Authored performance owns tuck and landing. |
| Arms lead a nearly static base | Axe and dagger lack a set. Calculated stance suppresses the step while walking. Hammer has keyed feet. | Compare stationary and walking dagger with hammer at equal walk speed. Log selected set and step weight. Authored performance owns missing footwork. |
| A legal pair loses its character | DualStyle.guess omits graph moves. Animations.of has no ultra pair. Sword has pair poses. | Equip two eligible ultras then two swords. Log eligibility, plan and animation separately. Combat policy owns pair selection. Authored performance owns two paths. |
| Shield crosses the cut | sword.py removes blade_l. The free gesture survives while holdItem keeps the usual support transform. A real off track replaces it. | Compare bare, torch and shield at identical times, mirrored too. Track rim against forearm and main edge. Authored performance owns a shield carry with unchanged primary path. |
| Support hand slides during a heavy conversion | Graph hands are independent. Legacy Skeleton couples the shaft only with grasp. Ultra light 1 keys zero grasp. | At heavy grasp 1 compare solved fist to shaft socket on both skins at pitch limits. Shared runtime should solve from one weapon. Authored performance specifies slide and release. |
| Guard still looks like attack or corrected steel lags | Playing freezes a break and Mending offsets even weapon targets after `MovePoses.there`. A contiguous middle avoids the jump. | Force a break at 4 and separately inject a discontinuous correction just before contact. Record guard acceptance, residual weight and final tip versus Run.edge on two clients. Shared runtime owns bounded decay and live grip lock. Combat policy owns cancellation. |
| Invisible extra reach | Wish.length stretches the edge. ItemGrip reads model geometry. Plain range gives factor 1. | Same model at +0 and +0.18, thin target near tip. Compare transformed metal to edge before radius. Shared runtime owns calibration. |
| Hands follow a path on an ordinary body | Plan checks data only. Missing clip triggers Stance.carrying. Missing path instead loses the plan. | Omit clip then path separately in a fixture. Log route and file warning. Shared runtime owns pack validation. |

**Derived · review §4.6 confirmed before solve.** Right support spans 2.9–24.9. Middle expects 0.6 blocks
by local 3. Half and zero leave 5.12 and 10.24 pixels of unmatched compensation (16/0.9375).
P/MovePoses.tick 195–227 subtracts planned step from actual motion, suppresses walking on glide or near
stop, forces ordinary airborne walk toward 1 and limits change to 0.34/tick. P/MovePoses.drawing 525–535
mixes feet with base. J/mixin/RollInputMixin 20–31 clears jump during roll or carried steps.

**Derived · review §4.5 confirmed for edge scaling.** Sword hip Y at 0 is 702/1024. Rig uses 10.969 pixels
above floor, Drawing.place uses 11.700. Difference 0.731 before solving. M/clip/Drawing 20–27,46–50 and
Rig 42–51. Separately, +0.18 on 0.9 gives 1.2× edge Z (M/move/engine/Wish.length 84–93). Neither
difference establishes visible drift or a hit. M/pose/Stance.carrying 231–250 turns the fallback chest.
M/Shows 40–51 leaves shield perfect display to vanilla.

## Adding a weapon today · question 3

**Verified workflow with hypothetical IDs.** Existing fields only. Start with a registered
`forge:falchion` item and matching model. A module can ship these resources under its own namespace. Paths
below use `data/forge/slop_combat` and `assets/forge/slop_combat`.

1. **Weapon.** In `weapon/falchion.json` use the following assignment to reuse sword.
   API/Movesets.of 26–36 checks overrides first. M/data/Assignments.choose 10–60 ranks
   named matches above guesses, then priority, specificity and ID. Missing sets are skipped.

   ```json
   {"items":"forge:falchion","moveset":"slop_combat:sword","priority":10}
   ```

2. **Stance.** For its own stance change that ID to `forge:falchion`. Supply
   `moveset/falchion.json` with 1–16 legacy lights even with moves. Keep sword graph IDs
   initially. Set heavy, guard, grip and speed as needed (API/Moveset.CODEC 46–89).
   Add `animation/falchion.json`. Key ready, fight, sprint, block and perfect. Missing
   channels inherit ready → fight → block → perfect. Sprint inherits ready. Include
   nonempty light attacks with increasing at values from −1 to 2, hit at 1.
   M/pose/AnimationSet.read/tracks/track 78–94,189–242,258–290. A stance has no separate ID.
3. **Move.** Draw a return with C/art/bake.py or flat glTF in C/art/clips/forge/return.gltf.
   Run the source script if used, then `:mods:combat:compileClips` (C/build.gradle 31–42).
   It writes into Combat even for another namespace. Package both outputs together.
   Write `graph/return.json` with ways, clock, edges and nodes like D/graph/sword.json
   2–25. Point clip to `forge:return`. Enter the step again, set ticks, from, rest,
   turn, unique blow ID, interval, main track, edge, radius, damage and local links.
   Set moves.light to `forge:return`. Supply moves.heavy explicitly for a graph heavy
   (API/Moves 16–30). A link names a node in this graph.
4. **Pair.** Add `dual/twins.json` with main and off each matching items or moveset.
   Add top-level light entries with hand and attack, and moves.light for a distinct
   twin graph. Bake blade_l too. Use separate main/off blows. Add pair under the main
   animation with light, other_light, both_light and heavy. Missing hand lists reuse
   light. M/data/DualEntry 14–72, API/DualStyle 37–90,117–139, M/pose/AnimationSet
   147–154,196–204. M/dual/Dual.of/style 99–183,192–240 excludes usable off items,
   checks both grips by default, then picks override, best match or woven attacks
   main/off/main/off/both. Match by summed item/tag/moveset scores (2/1/0), then higher priority and lower file ID.
5. **Validate.** M/move/Graph.problem 568–632 rejects bad links, duplicate blows and
   unreachable nodes. MoveData.problem 95–124 reports skipped plans by file and warns
   on imbalance. T/ClipCompilerTest.theGamesFilesAreWhatTheDrawingsCompileTo 40–57
   compares bytes. T/DrawingTest.all/through/fistsAndWeaponsAreWhereTheRunHasThem
   58–97,144–205 samples both sides, five pitches, two arm widths every eighth tick.
   It takes only the first node's clip and skips absent files. Tip uses a nominal
   16 pixels. **Hypothesis · proposed.** Shared runtime should validate every selected
   node and model after reload. Compare final rendered edge on a second client.

**Verified · review §6 confirmed for eligibility only.**
`W/src/main/java/io/github/virtuouz/slop/weapons/SlopWeapons.java` 19–21 registers its sibling
`impl/Weapons.java` oneHanded 286–316. API/Movesets.held 39–47 checks each stack.
testbed/src/gametest/java/io/github/virtuouz/slop/testbed/TwoHandedPairGameTest.java 83–110 covers hammer
effect and gem cases. **Hypothesis · unproven.** Two eligible Featherweight ultras should pair.

**Verified · boss extension.** For another first-stage cut add a tell in F/first.mjs, time it in
first_moves.mjs and register begins/out and damage in first_plan.mjs as above.
B/art/scripts/aveline_sheet.mjs 5 calls aveline.mjs write 195–204 for model, animation, graph, path and
scene. F/bake.mjs fight 181–188 walks three plans. Wire the move into BD/boss_fight/aveline.json like
first at 88. Run the checker below. This workflow regenerates more than a single attack.

**Ran · review §3 confirmed.** `node mods/bosses/art/scripts/aveline_fight/check.mjs` exited 0.
**Verified.** F/check.mjs 25–56 samples at 0.125 ticks. It asserts scythe error below 0.1 block, selected
limb errors below 0.4 and metal excess below 0.15. Hand error is logged only, relative to a 2.2 unit wrist
offset, skipping release and checking both hands only in stage one. **Ran.** The largest printed scythe
gap is 0.046 blocks (row and cross). The largest printed hand error is 3.56 units (quarrel). No Gradle,
Java tests, film suite, game or image review.

<details>
<summary>Ran · checker output grouped by move. Each vertical bar starts another output line.</summary>

```text
first the picture is off by 0.014 blocks at 18.125 a hand by 0.79 units at 27.00 |   cut 12.2 to 15 metal beyond the edge 0.04
answer the picture is off by 0.021 blocks at 2.000 a hand by 0.78 units at 0.50 |   cut 12.4 to 16 metal beyond the edge 0.04
shaft the picture is off by 0.022 blocks at 2.750 a hand by 0.34 units at 18.38 |   butt 11.6 to 14.6 metal beyond the edge -0.01
reap the picture is off by 0.021 blocks at 8.000 a hand by 0.12 units at 9.38 |   pull 14.5 to 21.1 metal beyond the edge 0.04
moon the picture is off by 0.035 blocks at 15.875 a hand by 1.01 units at 21.88 |   circle 12.9 to 23.5 metal beyond the edge 0.04
verdict the picture is off by 0.020 blocks at 45.625 a hand by 0.36 units at 16.63 |   verdict 13.9 to 17.3 metal beyond the edge 0.04
measure the picture is off by 0.034 blocks at 16.000 a hand by 0.79 units at 55.75 |   left 12.5 to 18.3 metal beyond the edge 0.04 |   right 23.7 to 29.9 metal beyond the edge 0.04 |   held 37.9 to 44.1 metal beyond the edge 0.04
waltz the picture is off by 0.032 blocks at 32.125 a hand by 1.05 units at 34.13 |   low 12.4 to 21.2 metal beyond the edge 0.04 |   wide 26.8 to 36.8 metal beyond the edge 0.04
parting the picture is off by 0.027 blocks at 21.250 a hand by 0.28 units at 32.50 |   pass 14.7 to 28.7 metal beyond the edge 0.01
fullmoon the picture is off by 0.027 blocks at 17.125 a hand by 2.68 units at 13.13 |   circle 12.9 to 23.1 metal beyond the edge 0.04
leap the picture is off by 0.020 blocks at 47.375 a hand by 0.35 units at 18.38 |   verdict 15.085 to 19.078 metal beyond the edge 0.04
long_leap the picture is off by 0.021 blocks at 49.375 a hand by 1.93 units at 19.75 |   verdict 16.344 to 20.967 metal beyond the edge 0.04
leash the picture is off by 0.019 blocks at 61.625 a hand by 0.48 units at 27.13 |   drag head is off its edge by 0.22 at 24.75 |   bend 17.8 to 31 metal beyond the edge 0.01
split the picture is off by 0.017 blocks at 16.250 a hand by 1.07 units at 12.63 |   split 23.5 to 27.2 metal beyond the edge 0.04 |   tear 62.5 to 71 metal beyond the edge 0.04
anchor the picture is off by 0.018 blocks at 53.375 a hand by 0.17 units at 12.25 |   right_leg tip_right is off its edge by 0.02 at 22.125 |   left_leg tip_left is off its edge by 0.02 at 22.125
phrase the picture is off by 0.019 blocks at 54.125 a hand by 0.81 units at 47.63 |   claw s23_claw_2b is off its edge by 0.13 at 29 |   wrong_hand s23_claw_2b is off its edge by 0.17 at 70.375 |   hook 10.4 to 24 metal beyond the edge 0.04 |   cut 44.8 to 50.5 metal beyond the edge 0.04
wrong the picture is off by 0.017 blocks at 14.750 a hand by 3.47 units at 9.88 |   wrong_hand s23_claw_2b is off its edge by 0.19 at 36.125 |   cut 10.2 to 15.9 metal beyond the edge 0.04
dragged the picture is off by 0.020 blocks at 31.000 a hand by 0.12 units at 30.88 |   low 11.6 to 21 metal beyond the edge 0.04 |   wide 27.8 to 35.6 metal beyond the edge 0.04
quarrel the picture is off by 0.023 blocks at 35.000 a hand by 3.56 units at 29.63 |   claw_behind s23_claw_2b is off its edge by 0.02 at 15.125 |   claw_before s23_claw_2b is off its edge by 0.08 at 33.125 |   blade_before 11.6 to 16.4 metal beyond the edge 0.04 |   blade_behind 30 to 35 metal beyond the edge 0.04
raked the picture is off by 0.015 blocks at 2.250 a hand by 0.06 units at 25.75 |   claw s23_claw_3b is off its edge by 0.11 at 13.875 |   rake s23_claw_4b is off its edge by 0.19 at 14.5
minds_cut the picture is off by 0.014 blocks at 11.500 a hand by 3.21 units at 10.38 |   cut 11.2 to 17 metal beyond the edge 0.04
minds_claw the picture is off by 0.023 blocks at 9.250 a hand by 0.66 units at 8.13 |   claw s23_claw_2b is off its edge by 0.18 at 10.625
harvest the picture is off by 0.017 blocks at 80.250 a hand by 0.33 units at 74.38 |   hook 14 to 23.6 metal beyond the edge 0.04 |   blow 38.5 to 42.2 metal beyond the edge 0.04
own_first the picture is off by 0.014 blocks at 18.125 a hand by 0.42 units at 18.88 |   cut 12.2 to 15 metal beyond the edge 0.04
own_answer the picture is off by 0.021 blocks at 2.000 a hand by 0.16 units at 17.00 |   cut 12.4 to 16 metal beyond the edge 0.04
own_measure the picture is off by 0.034 blocks at 16.000 a hand by 0.21 units at 42.38 |   left 12.5 to 18.3 metal beyond the edge 0.04 |   right 23.7 to 29.9 metal beyond the edge 0.04 |   held 37.9 to 44.1 metal beyond the edge 0.04
row the picture is off by 0.046 blocks at 24.625 a hand by 0.12 units at 20.75 |   row 11.8 to 18.4 metal beyond the edge 0.04 |   again 22 to 28.4 metal beyond the edge 0.04
throw the picture is off by 0.015 blocks at 19.250 a hand by 0.37 units at 37.13 |   out 15.6 to 28.4 metal beyond the edge 0.04 |   back 28.8 to 35.4 metal beyond the edge 0.04
ring the picture is off by 0.018 blocks at 32.125 a hand by 0.11 units at 44.00 |   first 19.7 to 29.1 metal beyond the edge 0.04 |   second 29.2 to 38.6 metal beyond the edge 0.04
shears the picture is off by 0.016 blocks at 35.500 a hand by 0.37 units at 44.13 |   shears 21.1 to 25.6 metal beyond the edge 0.04 |   across 31.1 to 35.6 metal beyond the edge 0.04
fall the picture is off by 0.020 blocks at 31.250 a hand by 0.37 units at 44.13 |   fall 23.9 to 26.6 metal beyond the edge 0.01
hang the picture is off by 0.021 blocks at 53.375 a hand by 0.34 units at 10.38 |   fall 23.9 to 26.6 metal beyond the edge 0.01 |   torn 49.1 to 52.7 metal beyond the edge 0.04
hook the picture is off by 0.020 blocks at 26.000 a hand by 0.39 units at 38.13 |   lands 17.6 to 20 metal beyond the edge 0.04 |   hook 28.8 to 33.6 metal beyond the edge 0.04
plunge the picture is off by 0.015 blocks at 34.750 a hand by 0.19 units at 13.00 |   plunge 12.8 to 15.6 metal beyond the edge 0.04
pass the picture is off by 0.025 blocks at 20.750 a hand by 0.89 units at 24.63 |   body head is off its edge by 0.21 at 17.625 |   pass 8.7 to 17.726 metal beyond the edge 0.04
cross the picture is off by 0.046 blocks at 11.875 a hand by 0.89 units at 6.63 |   body head is off its edge by 0.16 at 14.625 |   cross 7.526 to 14.711 metal beyond the edge 0.04
pendulum the picture is off by 0.015 blocks at 14.750 a hand by 0.12 units at 7.63 |   far_bow 10.8 to 25 metal beyond the edge 0.01 |   near_bow 31 to 44 metal beyond the edge 0.01
bows the picture is off by 0.015 blocks at 14.750 a hand by 0.12 units at 7.63 |   far_bow 10.8 to 25 metal beyond the edge 0.01 |   near_bow 31 to 44 metal beyond the edge 0.01
halo the picture is off by 0.014 blocks at 27.000 a hand by 0.14 units at 1.88 |   claw s23_claw_4b is off its edge by 0.09 at 20.125 |   ring 11 to 23 metal beyond the edge 0.04
halo_again the picture is off by 0.014 blocks at 24.500 a hand by 0.19 units at 20.50 |   claw_again s23_claw_4b is off its edge by 0.09 at 11.125 |   ring 0 to 16 metal beyond the edge 0.04
```

</details>
