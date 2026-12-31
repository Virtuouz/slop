# Where the hammer acquired its limits

Read the [animation directive](creative-constitution.md) first. This is a snapshot
of Combat at #940 with the #903 drawings. Line numbers below are for this row.
Python paths start in `mods/combat/art`. Java names are under Combat's `impl`
except for client poses under `client/pose` and the offline `kit/Preview.java`.

## What turns the head

The drums are paired on **local Y**, with the haft along **local Z**
(`kit/hammer.py:329`, `Preview.java:395`). The head calibration runs between
opposite Y points at the same Z. Swapping ends preserves that strike segment.
Inspect the model before opting in. Asymmetric edges, ornament or sockets may
make a half-turn visible.

* **Drawing.** The trial contains 77 explicit `faces=` arguments.
  `hammer.py:519` maximizes the absolute projection onto the requested axis.
  This already accepts either drum. Changing the axis can still demand a
  quarter-turn. In `trial/hammer/finisher.py` the key at 11 asks for
  `(0, .4, 1)`, then 12.5 asks for `across` while the fighter passes over
  the head. In the packed path the face goes from about (0, −.24, −.97)
  to (±1, 0, 0). Both bakes travel about 104° over those 75 ms, including
  the overshoot. The correction is long over. Redraw that planted interval.
  A fast opener, low vault and return via carry are also choices in the trial.
* **Tool.** Previously `phrase` moved spare half-turns into a high interval
  to close a loop. `same` only tested endpoints. Interpolating heading,
  elevation and roll separately before baking made equivalent pole crossings
  take different routes. Even correct playback faithfully followed those
  extra samples. Now `kit/haft.py:11–41` chooses the nearer complete
  frame after variant edits, then interpolates the body-view and eye-view
  weapon rotations independently. Body turns and easing remain authored.
  At drop 3–7 the sum of successive packed main-track angles fell from
  36.2° to 7.6° for 6.6° net. The extra degree comes from `over`.
* **Runtime.** Matching scoop 9 to drop 3 leaves a 180° frame difference
  even in the new files. The old drop 12 to bounce 1.5 difference was
  179.94° (now 0.56°). Those are differences between **directed** frames,
  measured as twice acos of the absolute normalized quaternion dot product.
  No extra frame is needed to turn one drum into its twin. Ordinary quaternion
  interpolation identifies q with −q, but a local half-turn is a different
  rotation. Correction now compares against both at pickup, then fades the
  initial difference over the moving clip. The item attachment receives the
  blade and flat directions. No preferred drum was found there.

These are clip comparisons, not measurements of player response. Compare
the standing chain with matching catches at 3 and 1.5 in a disposable pack
and with the regular zero catches. A late tap can leave from a quite different
pose. A shorter correction cannot manufacture momentum.

## Capability audit

| Area | Evidence and current behavior | What still limits it |
|---|---|---|
| Rotations | `kit/__init__.py:335–371,488–518,526–556` samples the haft before solving and composes body turns. `move/Track.java:150` SLERPs between packed samples. `clip/Drawing.java:189–192,250–270` converts axes and applies local roll. `ItemGrip.java:93–105` fits blade and flat. | A single pair of rotations cannot encode the intended number of revolutions. Supply intermediate frames for purposeful turns. The 170° adjacent-key guard and 512 path keys in `Track.java:17,75–86` are format choices. Sword edge solving and body angle channels remain separate. |
| Root | `kit/__init__.py:374–396,514–518` has planar steps/orbits and a lift/forward replacement subtracted from the hips. `kit/export.py:44–48` copies XYZ to graph step. `move/Graph.java:44–45,125–136,733–746` allows 400 node ticks and positions within 32 blocks of origin, including Y. `move/travel/Travel.java:126–147` turns the difference by facing. | Ten forward and four up together fit. This is a position radius, not total distance. No automatic extraction from drawn hips. `Stride.java:124–157` applies spacing, ledge checks, collision and substitutes fall velocity at zero Y. `Walk.java:170–201` can skip stationary slices. A flat plateau does not guarantee suspension. `move/Profile.java:83–85,289`, `Stride.java:45–57` give confirmed hits at most four ticks of hang. A two-second visual hold fits, a reliable 40-tick physical hold needs explicit vertical control. These are implementation choices. Keep collision authoritative. |
| Timeline | `kit/__init__.py:205–222,314–326`, `kit/export.py:43–62` require a live interval and default the step and exit to it. `move/Graph.java:444–490` separates clip offset, blows, step and links. `move/Run.java:221–251` skips to entry on the existing clock. | Marks can be assigned after posing by hand. No mark-free draft pipeline or automatic danger/exit inference. Quarter ticks and 400 ticks constrain this exporter. `clip/Gltf.java:25` limits input to 4 MiB. These are incidental. |
| Links | `kit/__init__.py:194–196,261–263` checks loop closure unless open. `kit/table.py:100–105,145–158` targets catch. `clip/Playing.java:15–24,236–295` overlaps correction up to three ticks with the successor and fades interrupted work. `MovePoses.java:110–136,563–581`, `Stance.java:179–205`, `OwnMoves.java:168–175` use the last shown pose and optional symmetry. | No compulsory neutral frame between runs. A carry key at zero can still pull a link back. The held pose, first load and fade to base are separate from run-to-run correction. Correction preserves no angular velocity. |
| Pace and momentum | `kit/__init__.py:101–107,338–348` eases per interval. `move/Timing.java:17–61,85–88` redistributes speed scaling around danger, with a three-tick stretch rule that leaves a longer native strike intact. `hammer.py:292–304` removes the sword clock. `Run.java:151–156` rebuilds timing. `kit/export.py:55` defaults carry to zero. | No general authored rate curve or previous head-speed input. A different node or entry can encode a faster continuation. Movement carry is distinct from the weapon's velocity. Neither the strike rule nor item speed explains this trial's fast first blow. |
| Body | `clip/Clip.java:30–35` lists joints. `pose/Stance.java:384–394,478–504` derives waist bend and twist from pelvis and chest and moves elbows to help the wrist. `clip/Rig.java:56–74` reconstructs fists from curved arms. | Already bends at the waist. No independent spine chain or wrist. A spine needs new optional joints, clip/rig and pack compatibility, matching neck, shoulder, armor and skin deformation. A wrist needs a hand pivot, forearm mesh split, revised reach, socket and eye solvers. Both need mirrored bake and render tests. The cost is shared rig work, not a posture rule. |
| Two hands | `hammer.py:173–254,278–292` solves both reaches, slides the second grip and exports two sockets on one track. `clip/SupportBake.java:141–165` checks both. `Playing.java:46–52`, `MovePoses.java:581–653` lock to authoritative sockets by danger. | Arm length and a rigid haft constrain simultaneous contact on this rig. Independent fist blends can slip before lock. The clearance pass approximates a trunk, not full body collision. A planted weapon needs a world anchor and a coordinated two-hand solve. |
| Review | `kit/chain.py:9–46`, `kit/Preview.java:767–831` use packed nodes, root, timing, entries, yields and pickup on a flat floor. | Ideal buffered playback omits real input, prediction, obstructions, hit stop and client layers. Watch both before judging a link. |

## Suggested order

1. Use #935 for buffered and fractional links and per-link entry. It cannot
   match velocity or repair a wrong face key. Compare early and late catches.
2. Use #936 for shared lift, sprint handoff and released legs. Add explicit
   hold, world contact anchors and full XYZ extraction where still needed.
   #939's targeted pass, steering and exits solve a particular route.
   They do not give all clips a root curve or a deforming hurt volume.
3. Separate draft playback from combat validation. Place marks on reviewed
   motion, then derive steps, danger and exits and inspect the swept head.
4. Carry pose **and velocity** into authored bridges and vary phase speed by
   incoming motion. Test both views, a miss, a wall, late input and spectators.
5. Prototype wrist and segmented spine if the filmed poses require them.
   Compare skin, sleeves, armor and held items before extending the format.
