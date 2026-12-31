# Travel, height and time in Combat

For #956 the owner says “There is nothing forcing players to low heights for their attacks.”
That rules out a creative ceiling. The figures below distinguish earlier preferences and
assumptions from verified technical limits. They describe the code, not performance targets.

## A ballistic vault

Use `ballistic` on the node when gravity should carry the body. This example
matches the optional hammer trial. The airborne part needs no step keys.

```json
{
  "ballistic": {
    "launch": [4, 0, 0.625, 0.375],
    "gravity": 0.0390625,
    "apex": 20, "fall": 25, "landing": 39
  }
}
```

Launch gives the rise cue in clip ticks and the velocity left, up and forward
in blocks per game tick. An optional level approach step ends by launch.
Leave out lift, speed inheritance, pass and targeted flight. A replacement
step still takes over the whole path. Use `Motion(relative=True, ballistic=...)`
in the kit and draw from the moving feet. Judge travel in the game film.
The offline drawing alone has no terrain.

For an extra push add e.g. `"impulses": [[7.5, 0, 0.15, -0.08]]` inside
`ballistic`. The first value counts game ticks from takeoff. Give the pushes
in time order. Each adds velocity from that instant without moving the
body at the instant. For elapsed time t, height is vy t − g t² / 2 plus
each earlier vertical push times its age. The horizontal axes work the
same way without gravity. To choose a height h and level distance d
without pushes, use vy = √(2gh) and forward speed d g / (2 vy).

The example reaches five blocks at game tick 16 after launch and travels
twelve by tick 32. A floor seven blocks lower gives about 40.79 ticks
and 15.30 blocks. The clock maps the clip's apex to the highest point,
then uses the fraction (fall − apex) / (landing − apex) of the level
descent to leave the apex pose. A lower floor stretches the fall alone.
A higher floor shortens both parts of the descent proportionally. The
landing mark takes the blow and the start of recovery with it.

The server and predicting player project the landing column at node entry,
check support below the crest and solve again if the extra time changes
the column. Server snapshots carry the resulting clock. This assumes a
clear arc and a stable floor. A wall, ceiling, moving surface or a hole
without support can invalidate the estimate. The collision box still
decides actual movement. The clock does not continuously replan terrain.

When interrupted during ballistic travel, the attack ends immediately.
The server sends the feet, velocity and gravity with the end message.
Future pushes are lost. The player continues along the free arc, skids
prone, then rises through kneeling. Fall damage counts again from release.
The default gravity of 0.08, the gentler trial gravity, retaining 78% of
slide speed each tick until 0.025 blocks per tick, the tuck and the ten
ticks to get up are design preferences. The world and clock formats
below are technical limits. There is no creative height or distance limit.

## Authoring a keyed vault

Give a node a horizontal step and key height above takeoff independently. For example,

```json
{
  "ticks": 47, "clip": "example:vault",
  "step": [[0,0,0,0], [39,0,0,12]],
  "lift": [[4,0], [14,5], [29,5], [39,0]],
  "ease_lift": true, "cross_edges": true
}
```

The heights hold exactly from 14 through 29 while the player goes forward. Each eased
interval uses 3u² − 2u³, with u the elapsed fraction. Equal heights make a level span.
Leave out the clock to use game ticks. The default is linear interpolation and the usual
edge stop. Both options require lift. Crossing edges applies only during lift. Walls,
other bodies and ceilings still matter. Lost height under a roof stays lost for this
visit. A raised floor catches the descent. Below the starting level ordinary falling
takes over after the curve. The body collision box can fit where a lifted weapon cannot.

In the kit, use the same options on Motion. With relative=True draw the pose relative
to the travelling feet. Otherwise the kit subtracts the root displacement from a pose
drawn in world space. Use lift for height alone or travel for combined height and forward
keys. The latter eases only the height. A hit-confirmed motion.hang is a separate effect.

## Landing a blow

The owner requires a safe attack leap, a maximum of four times normal damage
and a knock-out after two hearts of airborne damage. The following curve is a
balance preference. Put these fields on the graph node beside the step.

```json
{
  "fall_bonus": {"from": 3, "full": 24, "cap": 4},
  "knockout": 4
}
```

An empty bonus object uses those defaults. Without the object the blow keeps
its usual damage. The multiplier climbs linearly from one at `from` to `cap`
at `full`, then stays there. Require 0 ≤ from < full, 1 ≤ cap ≤ 4 and a
positive knock-out threshold in health points. The separate profile condition
`plunge_height` still selects a move. It does not measure the blow.

The server starts with the fall already recorded on entry, follows the highest
feet reached and keeps the descent through touchdown. A hit partway through
a carried step counts only the descent up to contact. A roof or a
raised floor can shorten it. Each new arc starts afresh. Mark the landing
node too if a flight splits at touchdown. The bonus scales the blow after
allocating its share. Wear, stamina and proc shares stay the same. A marked
blow replaces the usual falling critical or mace smash. Ground cues get the
rounded product of impact and multiplier. Zero stays silent. The existing
signed byte carries up to 12 for a base impact of 3.

A lift or flight protects its descent. Air entries, version 2 attacks begun
aloft and marked plunges can also land through ordinary player movement.
A landing report clears the fall counter. Only server support ends protection.
A subsequent ordinary fall is unprotected. Our choice for an interruption
or a move ending above the floor is to start counting again at release.

Only health lost after mitigation and absorption counts toward knock-out.
Airborne hits add up within an action. At the threshold the server ends
the move with `FELL`, drops waiting contacts and reports the airborne
posture until landing. On interruption a carried keyed leap uses the
last accepted slice for its velocity, then gravity of 0.08 and the same
recovery as a ballistic launch. A lighter hit keeps the step.
A pure velocity correction can still displace the player without ending
the attack. This uses the existing recovery state and pose fade.

To rehearse, run `:mods:combat:prepareSketch`, then
`python3 -B mods/combat/art/sketch.py set mods/combat/art/trial/leaps/plunge.py --stage`.
Use both sketch packs in a disposable world. Stand on a seven-block ledge
with a clear landing about fifteen blocks ahead. Tap a mace once.
Repeat with five points of damage at the apex. Generate the four BossShots
takes with `python3 -B mods/combat/art/trial/leaps/film.py > build/film/ballistic.shots`.
The alternating floor strips and upright ruler mark blocks. Play each
sequence at 60 frames per second for real time and 15 for quarter speed.
The older [paired rehearsal](../mods/combat/art/trial/leaps/leaps.shots)
also includes a target.

## Where the numbers came from

| Class and origin | Former constraint and current behavior |
|---|---|
| Assumption, initial graph contract c793dd3e0 | Graph, Codecs, Plan and Profile used 400 ticks per node, entry, lock and marker. Track used 1200 per clip and 512 reduced keys. Support allowed 4801 dense samples. The kit rejected nodes past 400. These now follow the float clock and actual list or file representation. |
| Assumption, c793dd3e0 and version 2 steering 944de8464 | 64 nodes without a companion, 256 with one, 16 blows, 9 edge points and 64 each for openers, exits, roll windows, required graphs, milestones and cues. Removed those list maxima. Kept nonempty graphs, at least two path keys and edge points, ordering and reachability. |
| Assumption, c793dd3e0 and #936 | Steps, edges and shoulder height used 32 blocks. Lift reused 32 and 1601 keys (400 × 4 + 1). Removed the key ceiling and widened distances to world scale. The former 1.34375 peak and 5 forward were particular hammer keys. The .4 sprint cap is gone. Inheritance can borrow up to the entire remaining forward distance, with no debt past the endpoint. |
| Preferences, graph passing and 944de8464 | Spacing and pass reach/width stopped at 8 blocks, behind at 4, carry, trim and section radius at 32, plunge at 400. Now world scale. Air limit 8 and hit hang 4 now accept a nonnegative integer and clock duration respectively. Zero still disables the budget or hold. |
| Preferences, c793dd3e0 and #906 | Aim turn 90°, facing 45°, tilt 60°, air turn 180° and separate roll turns ±1440°, 64 keys, minimum separation .0001. Now finite angles and increasing roll fractions. Turning toward a look still takes the shortest yaw. Adjacent quaternion keys can exceed 170° but an exact half turn has two shortest arcs. Add a directional key. The compiler's 90° reduction check keeps intermediate keys, it does not refuse the turn. |
| Preferences, legacy attack steps c2589cea3 | Distance 6, jump 1, launch search up to 1 block/tick, minimum 3 ticks and average .5 block/tick. Now follow the authored interval rounded to at least one game tick and solve launch speed with a height-dependent bracket. The table's .5–1.5 carry range is now any positive finite distance. Legacy motion is client driven and subject to the game's ordinary movement checks. |
| Preferences, timing, links and #906 | Swing clock 100, least 10, legacy duration 10, hit override 200, keep, late and buffer 40, dodge duration/protection 40 and recovery/cooldown 200 now follow clock range. Removed the kit's 40-tick late truncation and roll span/key counts. Timing's three-tick slow-weapon rule limits added stretch only. It never shortens a longer authored strike at normal speed. Omit swing scaling for a fixed clock. |
| Assumption, offline importer | Gltf rejected files beyond 4 MiB or 65536 accessor elements. It now checks byte ranges against the actual embedded buffer. Clip packing checks the actual reduced count before writing. |
| Assumption, RunMessage 9f9595a73 and passing | The decoder discarded entries beyond 400 ticks and routes over 8 corners or 16 blocks per axis. It now checks clock range and finite route coordinates. Graph ways went from 16 to the signed-byte range. |

## Technical boundaries and costs

* Track.Key, RunMessage ages and clip ticks use floats. At 2²² ticks the next float
  is half a tick away, so a dense quarter-tick clock ends there. glTF seconds and
  fractional start offsets can lose precision sooner. Clip version 1 writes an unsigned
  short key count (65535 per joint), byte track counts and signed short local coordinates
  in 1/1024 blocks (−32 through 31.9990234375). These local coordinates do not store
  root travel. Path and support lists use the registry instead. Long dense tracks cost
  memory and time to bake, search, sweep and sync. No maximum-size performance claim.
* Level.MAX_LEVEL_SIZE is 30,000,000 on either side. The distance check uses the diagonal
  of that square. Actual movement needs loaded terrain, a clear path and room within the
  border. ServerGamePacketListenerImpl checks excess squared displacement against 100
  (300 gliding) times the packet allowance. Server-driven steps reset the accepted position.
  Steps.REACH of 16 per axis is a defensive work bound from 3ce70901c on reported
  positions, not on authored travel. Checking an edge can take three probes per .05 block.
* RunMessage uses a signed byte for way (−1 or 0–127) and pass count plus one
  (126 corners). Node and blow names use 32 characters. MoveHeader revision uses 256,
  command reasons 48, snapshot reasons, anchors and entries 64. Snapshot timing sends
  two lists of doubles. RollReply sends a comparison of up to 256 characters
  with integer durations as VarInts. Steering and slot use one byte apiece.
  DualSettingsMessage separately caps pair configuration at 262144 characters. Height keys travel with registry data, never per tick.
  The game's custom payload fallback codecs name 32767 bytes serverbound and 1048576
  clientbound. These are not tested limits for registered Fabric codecs. The frame
  length uses three VarInt bytes (2097151 maximum), CompressionDecoder checks 8388608
  uncompressed bytes. Real capacity depends on framing, other registry data and compression.
* Walk's six ticks of lead, ten of ping, 64 waiting messages and 20 recent positions,
  Prediction's 64 replies, input flood controls and hit budgets are network or combat
  policies. They do not truncate a move. The 40 per second input guard and the
  four ticks of lag compensation apply to messages and hit history respectively. The 16 victims, damage, cost, stagger and
  impact bounds regulate consequences. A three-tick stretch rule, .35 block/tick
  avoidance bend on targeted leaps, 16 shorter landing candidates and 48 nearby
  alternatives are gameplay preferences. Targeted flight checks the route at
  half-tick intervals. The two-block teleport detector accounts for outside
  motion between steps. It does not restrict the step itself.

## Reproduction

Run the Combat prepareSketch task first. From the repository root run

```sh
mkdir -p build/film
python3 -B mods/combat/art/sketch.py set mods/combat/art/trial/flight/stress.py --stage
python3 -B mods/combat/art/trial/flight/film.py > build/film/flight.shots
```

Use BossShots on that script in a disposable world. The four takes use a mace and a
fixed side camera. In ticks.jsonl compare the first and last Z and count the 16 apex
samples including both endpoints. TravelGameTest.vaultAcrossTerrainOnDelayedLines
uses the same whole-tick root samples with a motion-only graph. Line runs prediction,
server movement and delayed packets at round trips of 0, 2 and 4 ticks.
