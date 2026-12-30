# Drawing moves

A drawing is a glTF. The compiler turns it into the two files the game reads: the clip for the picture and the blade path that server, picture and trail share. [combat-engine.md](../../../docs/combat-engine.md) says how they are used.

| Folder | Compiled by | To |
|---|---|---|
| `clips/<pack>/<id>.gltf` | `./gradlew :mods:combat:compileClips` | `src/main/resources` |
| `test/<pack>/<id>.gltf` | `./gradlew :mods:combat:compileTestClips` | `src/gametest/resources` |

Commit the results too. A test fails if they don't fit the drawing.

## By script

`bake.py` has curves, turns, arms, legs that stand on the ground, and the writer. It needs only Python 3. `test/cross.py` is a small example, `clips/sword.py` the sword's whole phrase with feet that stand and an own view: `python3 mods/combat/art/test/cross.py` writes its glTF. Kinds that share a blow share its curves in the script; each kind still gets a clip of its own, as length and beat differ.

## With any other program

Bake it down to this:

- glTF 2.0, one buffer inside the file, linear keys, at most 4 MiB. Time begins at 0, 20 ticks are a second.
- Nodes without children, scale or a rest turn. +X is the player's left, +Y up, +Z forward.
- One animation for the body. Each of these nodes turns: `hips`, `chest`, `head`, and with `_r` and `_l`: `arm`, `elbow`, `leg`, `knee`, `blade`. Leave `blade_l` out for a single weapon. Turns are in the body's space, but elbows and knees bend about X from the part above them. Limbs hang down at rest.
- `hips` also moves, in units of 16 of the model's pixels above the ground.
- A blade points along -Z, with its flat side to X, and has its keys when hips, chest and arm have theirs. Where its fist is follows from the arm.
- Optional: a second animation called `own` for the own view, with `hand_r`, `hand_l`, `elbow_r`, `elbow_l`. Hands are the closed fists in blocks from the eye, and turn with the blade along +Z. An elbow's place says where the arm comes from. It is a wish: the closed fist holds a weapon within 28° of square to the forearm, and the game turns the forearm if a drawing asks for more. Keep the wish close to that, or the arm swings about by itself.
- Outside, the game puts fists and weapons on the blade path. If one is out of the arm's reach, the shoulders and then the hips go after it. A drawing that needs this by more than 6 pixels fails a test, with its node and tick.
- A node called `track_<name>` with a place and a turn becomes a path of its own: a thrown weapon, a claw, a tail. Along +Z, in blocks from the feet. A file may have only these, for a creature.

What isn't right is refused with the reason.

## Support for version 2

[The test drawing](test/support.py) holds one implement in two hands. Run
`python3 mods/combat/art/test/support.py` to rebuild its unit test fixture.
For a new drawing pass `support=support(...)` to `bake`. Without that argument the
compiler emits only the existing path and SLCP v1 clip. With it, the glTF carries
`extras.slop_support` and the compiler also writes
`data/<pack>/slop_combat/support/<id>.json`. Use that ID in the node's
`motion.support`. No weapon opts in by shipping this file.

Use clip ticks throughout, including across nodes. The input becomes the sidecar's
`art` object. Use version 2 and supply all the following fields, even empty maps.

* `root(t)` returns cumulative position and turn from the start of the room drawing.
  Start at the origin. Use the same function to subtract travel when drawing the legs.
  For a node's travel take differences from its start. Do not add travel to the blade path.
* `spans` lists `point`, `mode`, `from`, `to` for each foot in time order. Cover each
  foot from zero to the end without gaps. The point is `left_heel`, `left_toe`,
  `right_heel` or `right_toe`. Use `plant` for load, `pivot` for turning about the point,
  `slide` for deliberate travel and `release` for a free foot. Switch at the named tick.
* `sockets` maps each held hand (`main` right, `off` left) to a path track name and
  a function of time returning a position and turn in that track's grip space.
  In JSON each value has `track` and `offset`. Use zero offset and identity rotation
  at the primary fist. For a second hand on the shaft use the same track and draw
  its offset, including any slide. For twins use separate tracks.
* `strike` and `solid` map section names to capsules with `track`, local xyz
  `start` and `end`, and `radius`. +Z follows the implement. Include harmless
  shaft in the solid check. Match the profile's surface and solid names.
* `entries` maps gameplay names to clip ticks. `cosmetic` is a separate map for cues.
  Checking whether an entry skips danger, needs a bridge or matches another node
  requires the graph and belongs to bundle validation.

The compiler derives `pelvis` and `feet` (the four named points) from the packed
clip, relative to the root. Heel and toe are the centres of the sole's back and
front edges. All transforms use quarter-tick rows
`[tick,x,y,z,qx,qy,qz,qw]`, blocks and unit quaternions. +X left, +Y up, +Z forward.
One source hip unit is 16 pixels, so multiply by .9375 to get blocks. The sidecar
has already done this. Mirror once on playback.

Read with `Support.CODEC`. Run `SupportBake.validate(support, clip, path)` with the
unpacked SLCP and matching path. It checks eighth ticks and marker and span boundaries,
including both ends of a plant. Allow one model pixel of grip or body position error,
two degrees of body rotation error, one pixel of height change for a loaded point and
three pixels of drift per plant or pivot. These are drawing checks. A wall, moving
floor or jump still needs playback checks against the accepted movement.

## First-person companions for version 2

The test profile in [eye_profile.py](test/eye_profile.py) uses the stock sword graph.
Only the local hands change. The client looks up two optional SLCP v1 clips by
the node's clip ID and node name. For clip `slop_combat:sword`, node `middle`,
the files under `assets/slop_combat/slop_combat/clip/` are

* `eye_v2/sword/middle.clip` for the ordinary cut
* `eye_v2/sword/middle/shield.clip` for both hands with a vanilla shield in the off hand

Only the second takes over the shield. Without it the plain cut still works and an
untracked occupied hand stays with the game. Without either the existing embedded
`own` animation or path estimate plays, including its turn with the body. Item use
and scoping still take priority. A brace is a drawing and grants no block or cancel.

A3 should bake the four `own` tracks described above. Draw right-handed once.
Use clip ticks from zero through at least `from + ticks` (8–21 for the middle).
Keep the same clock through recovery. The last key holds beyond the drawing.
Match the preceding catch, the next pickup and the rest span. The renderer uses
the existing blend and grip limits, mirrors once and skips the body yaw offset.
For the shield, +Z runs up the handle and −Y faces out through the plate.
The compiler still requires a body. Install only the companion clip from that bake,
never its path. No companion body, support or damage data is read by this lookup.

To reproduce the trial, run `python3 -B mods/combat/art/test/eye_profile.py`
with the study's dependencies and run Combat's `OwnHoldTest`. For a local client
pack put the middle and shield files from `mods/combat/build/eye/` at the paths above.
For the test catch also install `wrath.clip` as
`eye_v2/sword/wrath.clip` and `eye_v2/sword/wrath/shield.clip`. This bridges
the last three ticks of wrath into V6 and holds it through the gap between
taps. Without it the stock recovery can carry the sword across aim on entry.
Leave all four out of the release. Compare two taps with a diamond sword, first
alone and then with a shield, in both main arm settings. The test ending
folds at middle tick 4 whenever the shield is equipped. It exercises no guard input.
