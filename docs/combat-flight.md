# Travel, height and time in Combat

For #956 the owner says “There is nothing forcing players to low heights for their attacks.”
That rules out a creative ceiling. The figures below distinguish earlier preferences and
assumptions from verified technical limits. They describe the code, not performance targets.

## Authoring a vault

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

The server still calls ServerPlayer.doCheckFallDamage for an attack step. A descent
from five blocks can hurt the attacker and dropping below takeoff can hurt more.
A lift grants no invulnerability, fall reset or knockback resistance. Walk.go stops
carrying this visit on hurtMarked or hurtTime of at least 9. Prediction.pushed releases
the owner to ordinary movement on a velocity correction. Losing travel alone does not
cancel the attack clock. Interruption rules can still stop the move.

TravelGameTest.airborneDamageAndKnockbackReleaseTheVault applies generic
damage to one player and a marked velocity to another early in the hold. It checks
that both leave the apex before the scheduled descent and keep the attack clock.
The two tests use an ordinary graph without weapon-specific interruption logic.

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
