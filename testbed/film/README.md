# Filming the game

[Combat review films](../../mods/combat/art/films.md) use `ortho <height in blocks>`
for parallel projection in external views. Use `ortho 0` to restore perspective.
An optional final `clip` in `film <name> <ticks> clip` records the local move node
and clip tick on frames with an active run.

Use `ability 2` in a BossShots script to press the second ability slot through the
combat client with no direction held. The server checks the weapon and cooldown.

Three tools film moves in the real game, with their effects. The game starts by itself, runs slowly while it
is filmed (a few ticks a second), and the pictures are put together at full speed, 60 a second. So a slow
computer, or one without a graphics card, makes no difference.

| | |
|---|---|
| `film.py` | For working on an animation: one move from three sides, and beside an older version. `docs/animation.md` explains it, once #278 is in |
| `wiki.py` | For the wiki: every attack and ability once, with a target, in a place that suits it |
| `combat.py` | For players' combos: always the same takes, a picture sheet, and numbers against [the bar](../../docs/combat-bar.md) |
| `passing_cut.py` | Sword slot one, in three views. Checks the order of moves on both sides, server hit ticks and the largest steps between saved pictures |
| `castle.py` | For places of the POI engine made of parts: the plain test castle in the Nether, on a hill and in the End, from outside, above and cut open. Its head says how |

All need a screen (or Xvfb), and all but the last ffmpeg. If they aren't found by themselves, name them in `DISPLAY` and
`FFMPEG`. `SLOP_GRADLE` is another command for Gradle.

Use `zombie_strike` with one zombie in melee range and line of sight to time a blow
against the player. It works with AI off. The zombie swings and makes its melee
attack on the server.

## Ground effects

Run `testbed/film/ground.shots` in the disposable shots world. The four positions are disc and
crack above, furrow and shockwave below. Compare 01 and 02 for travel, 03 for the split stone,
04 for stairs, 05 for gaps, 06 for water (no marks), 07 for snow and 08 for night. 09 and 10
show the three strengths and the furrow close up. 11 to 13 show the marks fading and gone.
Look for `measured ground` in the game log for
short single-effect samples on stone. These include the effects engine's work drawing each picture.

## Trails and hits

For five blows against a husk, spider, cow and Barrow Zombie, use
`python3 testbed/film/reactions.py > build/reactions.shots` and give the result to BossShots.
The second sword cut rises. Aim it down to test the other horizontal direction.

For the same overhead strike in both views, give BossShots
`-Pshots="@$PWD/testbed/film/trails.shots"`. The takes go from Common to Legendary, then
Gravemaker, iron and amethyst at Rare, and a vanilla sword. Use the Rare bone take again
between iron and amethyst to compare materials. The hammers have matching test rolls.

Give BossShots `-Pshots="@$PWD/testbed/film/impacts.shots"` for six takes with effects off
(`plain`), the same six with them on (`after`), three mobs and six hammers. The last two minutes
measure thirty players in view with effects off and on fourteen times each. Run in the disposable shots
world. This writes the combat and mob affix settings there.

`duels 30` joins thirty players to the server with the local player's weapons. They attack
one husk each every sixteen ticks until the game ends. Low-health targets heal between attacks.
Look for `Duels` in the log for hits
that took health and the time inside the attacks and target resets. The separate `measured`
lines give frame times on the one watching client. With a weapon that has moves, they go through its
combo again and again instead.

`python3 testbed/film/move_trails.py` films the trails and hits of Slop Combat's test moves, from the
side and through the player's eyes, at full and at a quarter of the speed. A data pack gives the moves
to Slop Weapons' sword and dagger. Name takes to film only those, and see `--help` for the
measurement with thirty players.

## Morwenna, Eclipsed

From the repository root, write the BossShots commands to a file and give the game its absolute path.

```sh
mkdir -p testbed/build/film
python3 testbed/film/morwenna_beast.py > testbed/build/film/beast.shots
./gradlew :testbed:runBossShots -Pshots="@$PWD/testbed/build/film/beast.shots"
```

The pictures go into `testbed/run/shots/film/beast/<take>`, 60 per second. From the `beast` folder,
`ffmpeg -framerate 60 -i walk_side_15/%05d.png -pix_fmt yuv420p walk_side_15.mp4` makes one film.

The camera stays put. Each gait passes it side on and head on, at 10 and 15 blocks at the middle of
the pass. The floor marks every block. The script plays the clip at its own speed and moves her
2.35 or 7.2 blocks a second, with a lead-in for the client to catch up. The other takes play the clips
in place, including the dash. `rise` also serves as her arrival. `weak` includes the fall and recovery.
`hurt` uses a real hit. For just one clip in place, use `python3 testbed/film/film.py morwenna_beast:volley`.

## Bows

`python3 testbed/film/bows.py > testbed/build/film/bows.shots` writes the takes of every bow, or only those
whose names begin as given. Give the file to BossShots with its absolute path. Each bow stands and draws from the side,
the front, behind and in the own view, then shoots at a husk that walks. `horn_show` and the like put a found shape
before the targets it is for. `aim <arrow speed>` in a script
turns the player's look to where an arrow meets the mob that `walk` moves.

## The stand for combat moves

Use the [figure command](../../mods/combat/art/trial/figure/README.md)
for third-person joint studies without a gameplay move.

```sh
testbed/film/combat.py sword            # eight takes, films, picture sheet and table
testbed/film/combat.py sword --quick    # two takes: from the side and in the own view
testbed/film/combat.py sword --data     # only the table, from the files and without the game
testbed/film/combat.py sword --again    # the table once more from the last takes, after a change of the bar
```

In `testbed/build/film/combat` (or `--out`) it leaves for each move:

| File | What it is |
|---|---|
| `<move>.mp4`, `<move>_quarter.mp4` | Own view, over the shoulder, side and front against a target that stands. Then the own view and the side with both walking, and shoulder and front against three |
| `<move>_sheet.png` | A row for each blow: wound back, passing the target, two ticks later. From the side, the front and in the own view |
| `<move>.md`, `<move>.json` | The measures. What misses the bar is **bold**, and the worst of it is named below |
| `traces/<move>/` | Where joints, weapons and targets were in every frame, and when the server hurt somebody |

The single pictures are deleted, unless `--keep` is given. Several moves in one call share one start of the game. If pictures are
doubled, take a lower `--rate`. `--commit` films another commit as `film.py --old` does.

**A new move** is an entry in `combat.json`, or in a file of its own that `--moves` names:

| Key | Meaning |
|---|---|
| `class` | `light`, `middle` or `heavy`: which bar it has to reach |
| `main`, `off` | What the hands hold, as in `/item replace` |
| `speed`, `moveset` | The weapon's attack speed and the file of its attacks. They say when to press |
| `presses`, `hits`, `length` | Instead of these two: the ticks of each press and hit from the first press, and the ticks of the whole combo |
| `hands` | Which hand strikes each blow, `right`, `left` or `both`, if a pair doesn't take turns |
| `hold` | How many ticks each press lasts, 1 if left out |
| `profile` | Moveset ID for offline graph playback. Takes precedence over `animation` |
| `inputs`, `fixture`, `scale` | Optional offline commands, world and main edge multiplier, as below |
| `animation`, `length_out`, `length_own` | For `--data`: the file of its poses, and the weapon's length from outside (pixels) and in the own view (blocks) |
| `datapack`, `resourcepack` | Folders of packs to film it with |
| `setup` | Commands before it, such as `config <mod> <json>` |
| `target` | Whom it hits, `husk` if left out |
| `far` | How much further back the cameras are, for a long weapon |

**A move that no weapon has yet** is filmed by giving an item another moveset: `"setup": ["trial <item> <moveset>"]`.
`trial none` ends it. Keys, messages and hits are the engine's own. The sword's combo was filmed like this before swords got it.

**Where the numbers come from.** `Trace` in the testbed reads the model, the arms and the items as they are drawn, after everything that
poses them. Each new take keeps its recording details in `recording.json` and in the frame and tick traces. The combat
films keep a `.mp4.json` beside each cut. Capture rate is frames per simulation tick times the configured tick rate.
Playback is 60 fps or 15 for the quarter cut. Supply `-PfilmCommit=<revision>` when filming outside a Git checkout.
For a BossShots script sent to another machine, prefix the script with `0 revision <commit>;` before sending it.
The Python tools pass the checkout's revision automatically.

### Checking a graph without a game

`combat.py sword sword_heavy --data` uses the stock sword profile. Without explicit inputs, each press becomes a light
command six ticks after its listed offset. Hit hints never cause a graph contact. The older key sampler still measures
legacy jobs and labels them as such. Its hurt times are scheduled estimates.

For a replay on its own, save this as a job file and run
`./gradlew :testbed:moveSamples -Pjobs=<absolute path>`. Relative output paths start in the testbed.

```json
{"jobs":[{"profile":"slop_combat:sword","speed":1.6,"ticks":55,"out":"build/film/aside.jsonl",
          "inputs":[{"tick":6,"input":"light"},{"tick":13,"input":"light"},{"tick":15,"input":"roll"}],
          "fixture":{"distance":2,"step_aside":7}}]}
```

Inputs are settled commands in order at whole ticks. Use `light`, `heavy`, `roll` or `stop` (forced interruption).
The target starts two blocks ahead by default. At `step_aside` it moves two blocks left over one tick. A `wall`
at e.g. 1.2 blocks ahead stops forward travel and blocks the sweep's sight line. The floor is flat, aim is level
and the main edge scale defaults to 1. Graph frames start with the first node. They show the exported poses,
with the last pose held in idle gaps. The `edges` on running frames use the engine's world coordinates.
The fixture accepts each contact as a hit for branching. Only the game tests exercise real player equipment and
only a film measures the final drawn item. Check the event rows for input acceptance, nodes, strikes, contacts
and how each course ended.

#### Trial profiles

Use `datapack` and `resourcepack` to put folders containing `data/` and `assets/` ahead of the
classpath. Paths in a Java job start in the testbed. Paths in a Python move start in the
calling directory. Set `version` to 2 to require a companion even on the first graph.
The sampler stages the required graphs with their paths, profile rules, manifest, support
and calibrations. Missing or broken dependencies stop the job. The sampled clip must match
the manifest. Leave out `version` for automatic selection, including old graphs without companions.

This Java job uses Combat's exits fixture. For `combat.py --data`, use the same fields in a
move with `class`, `main` and `length` in place of `ticks` and `out`, adjusting both pack paths.

```json
{"jobs":[{"profile":"slop_combat_test:exits","version":2,"speed":1.6,"scale":2,"ticks":40,
 "datapack":"../mods/combat/src/gametest/resources","resourcepack":"../mods/combat/src/gametest/resources",
 "fixture":{"distance":0.9},"out":"build/film/three.jsonl",
 "inputs":[{"tick":6,"input":"light","context":"still"},
           {"tick":11,"input":"light","context":"rising"},
           {"tick":18,"input":"light","context":"forward"}]}]}
```

Each light or heavy command supplies its own context for entry or dispatch. Use space-separated
words. The default is `still`. Use `forward`, `back`, `left`, `right` or `side` (left) for keys.
Add `sprint`, `rising`, `falling`, `landed`, `shield` or `roll` as needed. Rising and falling imply
air. Other contexts assume support. `crouch` is recorded and flagged as unsupported on engines
without that condition. Fresh starts use the graph's ways. A `roll` **input** asks for a roll
window. A `roll` **context** supplies the fact for a branch. These are settled presses, so down and
settlement share one tick. The first eligible press keeps its context until dispatch.

* Follow `press` from INPUT to DECISION for the due time, facts, target, marker or refusal.
  Press zero is automatic. NODE gives the visit, revision and visible length in blocks.
  The main and optional off-hand factors (`scale`, `off_scale`, default 1) are bounded by each
  calibration. The static length in this fixture stays .9 even at scale 2.
* MOTION gives requested and accepted displacement for each moving interval. Steps use the
  engine's split clock. To replay measured player movement, `fixture.rise` maps the starting
  tick to vertical displacement in blocks, and `fixture.trim_scale` maps a one-based visit to
  the accepted step multiplier. For example, `{"rise":{"7":0.4,"8":-0.4},"trim_scale":{"1":2}}`
  doubles the first step in `slop_combat_test:motion`. A trim exceeding the node budget fails.
  Context alone never adds displacement. Live jump physics, trim offers and roll protection
  require the game.
* The JSON report keeps all `contacts`. For v2, `strikes` groups them by visit and blow, including
  active blows with no observed contact. A short trace can end mid-blow. Legacy pose measures
  use every hurt of the first target. Supply e.g. `"expected_contacts":{"data":[[1,9.2],[1,15],[1,23.7]]}`
  in a Python move to check the whole victim/time multiset. No timing tolerance merges hits.
  A fixture with a stationary blade or no own-view track cannot supply those pose measures.

`./gradlew :testbed:runGameTest` checks stock assignments with enough grip for two-handed pairs. It resolves
graph attacks and equipped abilities through server registries and loads each node's clip from the combined
classpath. A declared graph that falls back fails. Add `-PstockMoves=true` to require graph coverage even for
legacy weapons and pairs. The `stock-moves` log reports the gaps.


`python3 testbed/film/test_combat.py` checks the measures with movements whose numbers are known.

### Comparing combat observations

For legacy swings, the server rows of `ticks.jsonl` include `swingFreeAt`,
the recovery deadline in ticks from the start of the take. In an uninterrupted
light chain each new deadline marks the tick the server accepted a swing.
Compare those ticks, consecutive `at` positions and `serverTick` in the hurt
rows of `trace.jsonl` at the same tick rate.

One press can have several hits. For example, set `"presses": [0]`,
`"hits": [31, 43, 56.5]` and `"length": 89.5` for three passes in one clip.
Only the press starts an attack. For blows with authored contact marks,
`ticks.jsonl` adds `spans` on both sides. Each row includes the blow ID,
start, end and mark in game ticks from entry, whether it is live at the
sample, graph damage factor and any sound or effect IDs. Check actual
server contacts and health changes by visit and blow in `events.jsonl`.

A film take also subscribes to core observations through Combat's recorder. It writes
`events.jsonl` beside `trace.jsonl` and `ticks.jsonl`. The limit is 65,536 rows per take.
The first lost sample becomes a gap in the last slot. Combat supplies live server and client rows. An empty
file or an empty legacy hurt list cannot establish a miss.

For an integrated take with one player, run
`python3 testbed/film/timeline.py path/to/events.jsonl timeline.png --title "Sword"`.
The PNG uses elapsed seconds in the recording, including slow tick rates. A local skip has
no server receipt. A gap invalidates the picture. See
[How to read a trace](../../docs/combat-engine.md#how-to-read-a-trace).
In an exported tree put `0 revision <commit>;` before the other BossShots steps.

Use the same take UUID across processes. Save one file per capture. Keep source rows consecutive
per take, view and observer, and include a sample for each recorded frame. For a complete
three-view replay, forward the server's active and contact or miss IDs to the owner and each
remote. Record a blocked attempt as contact plus defense. Keep separate occurrences even in
the same frame. Record each active edge at the same node phase across views.

From the root, run
`python3 testbed/film/contact_rows.py server.jsonl owner.jsonl remote.jsonl --out build/edges`
with a fresh output folder and a JDK. For an integrated capture pass its single file.
The PNG compares the first and last edge points projected onto XZ and reports the 3D
distance between tips. Frame numbers stay local. Missing rows, gaps, unmatched IDs and
unequal phases make the comparison inconclusive. For fixture assertions pass the expected
list of full server contact and miss IDs to `contact_rows.join(rows, expected)`. The command
checks agreement between views. Only an expectation can detect an extra victim seen by all
three. Keep using `contact_rows(trace, expected)` for the old hurt stream.

Run `python3 testbed/film/test_combat_trace.py` for the R01 and R05 join controls.
To draw the deliberately mismatched R05 fixture from the root, run

```sh
mkdir -p build/edges
PYTHONPATH=testbed/film python3 -c 'import json, test_combat_trace as t; print(*map(json.dumps, t.replay("R05")), sep="\n")' > build/edges/r05.jsonl
python3 testbed/film/contact_rows.py build/edges/r05.jsonl --title 'R05 fixture' --out build/edges
```

## Filming for the wiki

```sh
testbed/film/wiki.py list                       # everything it knows, and what is done
testbed/film/wiki.py film 'zombie/nether_star'  # all of that boss
testbed/film/wiki.py still zombie/nether_star   # their pictures, into wiki/clips
testbed/film/wiki.py clip zombie/nether_star    # their clips and pictures
```

1. **Film.** In `testbed/build/film/wiki` this leaves a film of each ability (`.mkv`) and a sheet of 16
   moments (`.png`). If the tool says that pictures are doubled, take a lower `--rate`.
   A long list is split into starts of the game of about ten minutes each.
2. **Look at the sheet.** Is the creature clearly seen, and what the player has to avoid? If not, change the
   camera or the distance in `wiki.json` and film again.
3. **Choose** in `wiki.json` the second of the best moment, `still`, and the part for the clip, `clip`.
   Three to eight seconds are enough. The end of a clip is drawn over its beginning, so it repeats without
   a jump. It looks best if both show the creature standing.
4. **Cut**, and look at the pictures. `wiki/README.md` says how the clips are published.
   A clip that is all black for a moment is refused.

When an ability changes later, `node wiki/clips.mjs` says so. Then only step 1 and 4 are needed, unless its
timing has changed.

### `wiki.json`

`actors` are creatures with their `entries`: `nether_star/cleave` of the actor with `"wiki": "zombie"` is the
picture of `wiki/clips/zombie/nether_star/cleave.json`. An entry overrides its actor, and the actor the
`defaults`. The creature stands at 0, the player, its target, `away` blocks before it.

| Key | Meaning |
|---|---|
| `spawn`, `type` | The command that brings the creature, and its entity type. It gets the tag `actor` |
| `yaw`, `holds` | Where it looks at first. `holds` keeps it from walking |
| `height`, `away` | How tall it is, and how far away the player stands. The camera is placed by both |
| `trim`, `wear` | What follows the names of the iron armor the player wears, such as `[trim={…}]`, and commands that change this armor afterwards |
| `arena`, `time` | One of `arenas`, and the time of the day if it isn't that of the arena |
| `settle` | Ticks until it has arrived. Nobody is attacked meanwhile |
| `before` | Commands after that, one each tick |
| `wait`, `awake` | Ticks before the film in which it doesn't see the player yet, and then ones in which it does. Without `awake` it sees them with the first command of `start` |
| `early` | Commands before the film: `-60` is 60 ticks before it |
| `start` | Commands by tick of the film. `{actor}`, `{move}` and `{at x y z}` are filled in |
| `lead` | Ticks of calm at the beginning, in which it only stands there. The times in `start`, `ticks`, `still` and `clip` don't count them, so `clip` may begin at `-0.8` |
| `after` | Commands after the film |
| `ticks` | Length of the film |
| `move` | The move's name, if it isn't that of the entry |
| `camera` | `turn` (degrees from the player's side: 0 is behind the player, 90 beside), `lift` (degrees), `far`, and `at`, the place it looks at |
| `still`, `clip` | Seconds. `clip` is `[from, to]` or several of them, which are joined |
| `fps`, `bytes` | Pictures a second and the most bytes of the clip |
| `player` | `creative` for what would kill the player |
| `config` | Lines `<mod> <json>` that replace a mod's settings |
| `code`, `class`, `animation` | What it is filmed from, for the wiki to notice changes: the Java file, its class and the animation, if they aren't called like the move |
| `from` | The same as a list of files, instead or in addition |
| `secret` | Its video gets a name that says nothing |

An arena is a round floor of `radius` blocks, mixed from the first block of `floor` and the others (`mixed` is
their share), with a broken `wall`, pillars and lamps on the sides the camera sees, at a `time` of the day.

## Two clients on delayed links

Run from the repository root on a display or Xvfb. The dedicated server and two
full Minecraft clients run concurrently in separate temporary directories.
The server uses the same EULA convention as the stress test, offline profiles,
loopback only and a fresh flat world. Allow room for three game JVMs.
Keep the previous take elsewhere before starting. The helper may replace the film folder.

```sh
./gradlew :testbed:runBossShots "-Pshots=$(cat testbed/film/duel.shots)"
python3 testbed/film/duel_report.py testbed/run/shots/film/duel
python3 testbed/film/test_duel.py
```

The film helper takes the same `duel.shots` file directly. A single row can use
`duel 150 10 5 roll`. In order, give comma-separated round trips in milliseconds,
one jitter radius in milliseconds, comma-separated loss percentages and case names.
Each client has a separate TCP proxy. After login, each direction independently
schedules reads of up to 1460 bytes at half the round trip plus uniform jitter,
clamped at zero. A simulated loss delays that segment by one retry interval
(the larger of 200 ms and a round trip). Later bytes wait behind it. This models
a TCP stall, without corrupting the stream or simulating congestion control.
Seeds are fixed, but read boundaries and frame and tick times vary. Each numbered
JSON records the settings and [reads, retries] for Red up/down then Blue up/down.

Red attacks from 1.9 blocks away. The sword uses the baseline combo. Ultra uses
its opener. Against a sword opener Blue rolls with two daggers or raises a sword
guard five local ticks after the scheduled start. Both clients use BossShots
`press` commands through Keys. Extend `prepare` in `duel.py` with another loadout
and timed presses, then add its name to the last field. The numbered commands
and Red and Blue scripts are saved alongside the observations.

`duel.mp4` pairs the nearest captured frames on a shared wall clock at 5 fps
for the first two seconds per row. Slow renderers can repeat frames. Use
`table.tsv` and the three raw TSVs for timing. Times are milliseconds from the
scheduled start. Compare input times too, as a slow client can start late.
Local tick numbers only compare within one process. A dash means no event.

* Move times are first observations of nodes or swings. Raw move details include
  the entity, action, node and start tick. Ultra proposes targets (proposed),
  then the server records damage and the clients receive damage packets.
* Sword clients receive contacts, including prevented blows. The raw contact
  ends with whether it hurt. They have no speculative hit effect. The damage column on clients counts
  completed vanilla damage handlers. Combat may defer that handler for a sword,
  so use contact for sword confirmation. The harness alone runs `sweep_estimate` using
  Sweep against the opposing box on each client's path in this open yard.
  An estimate can follow confirmation. It measures geometry alone.
* Mend sums actual root correction steps in blocks. Snap sums vanilla position
  corrections separately. The table covers 0 to 3500 ms, excluding setup teleports. A teleport can
  appear at the tail of the preceding raw row.
* `server_span` records the same inclusive server ticks read by Rolls and
  received by both clients. The wall times of `protected` sample Rolls on
  the server. The harness column `pose_inference` applies the default
  protection duration to the observed pose in each client,
  ending on cancellation. Spans show first and last samples. Dodge measures
  the live grant on server and defender. The attacker receives no grant.
  Perfect records the server block signal or its visible client pose.

Raw Red rows include numbered command replies and correction targets
(local tick, comparison tick, whether travel was recomputed, server feet and
remaining correction). The four columns before `server_span` give details in
the same order as the timestamps.
Read a sword estimate as action/node/blow and a contact as
attacker/action/blow/victim/hurt. Match within the row. An action number
may be reused after a correction. See [the first run](duel.md).

Compare two reports with `python3 testbed/film/duel_compare.py before/table.tsv after/table.tsv`.
Wrong cuts are Red action/node pairs missing from the server. Repeats count
additional starts of a matching pair. Phantom contacts count extra confirmations
on either client, including duplicates. Extra sweeps count Red's unmatched
geometry estimates separately. Mend is Red's sum. Span disagreements count
clients whose received ticks differ, with `?` for missing measurements.
See [the delayed confirmation runs](duel-917.md).

### Quarter-speed clock comparison

Stage the trial hammer from the repository root with
`python3 -B mods/combat/art/sketch.py set mods/combat/art/trial/hammer/slice.py --stage`.
Run the duel script `duel 0,100,200 0 0 clock_sword,clock_hammer`. Archive
`testbed/run/shots/film/duel` after each run. Use the same staged packs
and script for both takes. The temporary server and clients load the
sketch packs only when the hammer case is present.

Red taps three times in third person. Blue watches from outside the swing.
Both save every rendered frame for 3.3 seconds. The client TSVs include
`phase` rows with action, node, render time, snapshot clip tick and displayed
clip tick. Ignore repeated samples at the same render time. Compare within
a node and account for the drawing's own speed curve.

Run `python3 testbed/film/duel_clock.py BEFORE AFTER DEST` on the two
archived folders. Set `FFMPEG` to the film stand's ffmpeg. Each 720p film
pairs wall times at quarter speed, with the older run above and Red on
the left. Slow clients repeat frames. The views can start on different
frames even at zero added delay.

## Jaw and projectile study

Give BossShots `testbed/film/barrage.shots` in a disposable flat world with the
floor at Y = -60. Crop the middle 960 × 720 from each 1280 × 720 take.
`gather` starts at frame 854 (six frames of lead-in). `lanes` and `barrage` start at 1118,
first without the impact pass, then with it.

Place `barrage <first frame> clean` or `barrage <first frame> dressed`
immediately before `film` on the same tick. The stand owns the camera until
that recording ends. It samples two pictures per 30 Hz scene frame. A late
capture can duplicate a picture. The figures and paving are drawing aids.

For scene playback pass the spring position in blocks relative to the
floor mark to `Barrage.jaw(frame, side, spring)` for each side (-1 or 1).
The pivot follows the position blend. Aim from there to the target, then
rotate the lower jaw about local X by the hinge angle in degrees. Sample
`Barrage.STREAM` by absolute frame, including shots already in flight at
the cut. The player steps toward negative X with the camera on positive Z.
Impacts stay at the recorded lane ends. Spill covers exposed full blocks
on the mark plane only. No projectile entities or block updates are needed.

## Cave duellist

Use `testbed/film/cave.shots` on a disposable BossShots world. The three reserved
film names select short fits on the weapons clock, two saved pictures per frame.
Keep the 9:16 window. These are separate probes, with no interpolation across cuts.

| Film | Frames at 30 fps | What to inspect |
|---|---|---|
| cave1451 | 1451–1468 | Unobstructed short steps and lifted guard |
| cave1500 | 1500–1523 | Gold across the face, left cuff clear of the lead's dotted sheath, then buckle |
| cave1605 | 1605–1634 | Lift at 1609, heels and head down at 1625, hold |

For another take call `CaveActor.draw(context, mark, yaw, pose)` in AFTER_ENTITIES.
The mark is on the floor. Yaw is a world Y rotation in radians from +Z. Use
`CavePose.sample(frame)` inside these windows or construct a pose from another
solved biped clip. The origin moves right and back in local blocks, pitch in
model radians about the hips and lift in blocks above the mark. The tunic follows
the waist bend. The blade follows the right palm at (−1,9,0) and the cuff the
left forearm at (1,6,0) in model pixels. Only the fitting preview draws the lead
as simple shapes. Replace it with the lead actor in the duel.

## Directed fighters

Run `testbed/film/fighters.shots` with BossShots in the disposable flat world.
Each `fighter <id> <skeleton|zombie> <dance> <x> <y> <z> <yaw> <seek> <dual|bare> [trails]`
adds or replaces one client double. Give the starting feet in blocks, Minecraft yaw in
degrees and the starting clip tick as an integer. The last pose holds until the next
cue for that id or `fighter <id> remove`. There is no AI, damage or collision.
Place the next cue at the previous end position. For yaw zero, walking and cutting end
one block along +Z, the turn 1.1 blocks forward and the hit 0.375 blocks back.

Use `bone_idle`, `bone_walk`, `bone_cut`, `bone_hit`, `bone_turn` for the skeleton
and `rot_idle`, `rot_walk`, `rot_cut`, `rot_hit`, `rot_club` for the zombie.
The club uses bare hands. The optional streak follows each fast sword tip.
The two rigs share Combat tracks. Only the thin arm grips on its centre line.

Draw in `testbed/src/main/resources/stand/*.dance`. Start at tick zero.
The first seven numbers are tick, forward blocks, continuous body yaw, hip height in
pixels, forward lean, chest twist and roll. Each arm (right then left) gives yaw
from the pelvis, lift, outward spread, elbow fold and wrist pitch. Angles are degrees.
Each foot (right then left) gives distance outward, forward from the pelvis and
height above ground in pixels. Flight runs from 0 to 1 for a 14-pixel arc.
The baker solves the knees and packs a Combat clip at quarter ticks. Playback uses
the same sampled joints for the bent vanilla parts, sword grips and streaks.

## Prop fittings

Use [fittings.shots](fittings.shots) with BossShots in a disposable shots world.
On an exported tree prepend a step like `1 revision <commit>;` to supply the hash used
by the film stand. Start empty handed in third person. The command
`fitprops shield marks` sets a check pose on the local player. Pink crosses
mark the right grip, lime the left. Drop `marks` for a clean view and use
`fitprops off` to return control to the player.

| Fitting | Right | Left | Worn |
| --- | --- | --- | --- |
| shield | cyan short blade | oblong shield | rust case on back |
| split | amber short blade | cyan short blade | same case |
| wheel | high arc | low arc | warm end at left hip |
| flank | dark blade | rim shield | |
| twins | dark blade | shorter dark blade | |
| reach | long black sword | | |
| archer | marker arrow | bow | |
| duellist | gold sword | | left forearm bracer |

For a posed player call `SocketFitting.wear` before requesting the body buffer
or after drawing the body. Keep both hands empty and disable other wardrobe
passes on that actor. For weapons frames 975 through 1384, `SocketKit.lead`
changes the entire assignment at 1115. This is an edit. For tracked hands
use `SocketModels.draw` once per part at the chosen parent transform. Its
origin is the grip, -Y points to the tip, -Z out of a shield. For a ground
marker place the white tail 3 pixels along +Y from the grip and the head 14 pixels
along -Y. The case origin is its centre and the warm rod starts at the hip.

## Contact and expiry effects

Run `testbed/film/contact.shots` in the disposable BossShots world. It records a
clean pair, the same pair on stand-ins, cool and warm clouds with turning drops
after the stand-ins leave, and one distant flare. The repeated left cue in the
script tests a hold. It should fire only once.

```
55 contact z sweep cut 3 .43 -58.45 5.6 -30 .88 41;
57 film contact_clean 18;
76 contact clear
```

After the script tick and `contact`, give victim ID, occurrence ID, preset,
start frame **relative to film start at 30 fps**, world X Y Z in blocks,
clockwise degrees on screen, positive scale and integer seed. Negative starts
bring tails into a new take. The first mark for each victim, occurrence and
preset wins until `contact clear`. Each film replays the list from frame zero.
Set the anchor just in front of the surface at impact. Depth still hides
occluded particles. No entity lookup or live attack is involved.

* `cut` draws a split gold cut, radial pins and falling chips. Use `pin` or
  `chip` alone for isolated details. `flare` gives two frames with no chips.
* `puff` and `warm` start at the feet. The cool cloud leaves one late mote.
* `loot` turns above the floor until the take ends. Its angle is starting yaw.
  The drop is geometry only and cannot be collected.

## Trial ribbons

Run `testbed/film/ribbons.shots` in the disposable shots world. Prefix the script
with `0 revision <commit>;` for remote recording. It turns the ordinary trail off
in the shots client and films three views of the iron sword. Only BossShots
installs the following commands.

* `ribbon fan 324aff 1.72 3.65 2.98` selects a material, RGB, width in blocks,
  life in ticks and reach multiplier for the local player's blows. Use 1 for
  the calibrated edge. The larger values extend the short prop along its own
  axis. Switch styles between blows. `ribbon off` clears ribbons and slashes.
* `slash 0.5 -57.4 2.2 0 0 -32 10 -0.4 0.33 7.4 fff1dc` strikes once at
  world XYZ with yaw, pitch and roll in degrees. The last five arguments give
  chord length, signed bow at the centre, thickness (all blocks), life in ticks
  and RGB. The local plane is XY. Multiple strokes can overlap.

Materials in `assets/slop_testbed/ribbons` list bands in paint order.
`SOLID` and `GRAIN` cover, `LIGHT` adds light. Color is hex or `cue`.
Outer and inner are widths inward from the tip. Alpha and innerAlpha give the
gradient. Duration is a share of life. Opacity follows remaining life raised
to fade. Hollow pulls the band toward the tip by that fraction at expiry.

For a free weapon or a held pose, give `TrialRibbon` a function returning
`TrailSweep.Edge` at fractional scene ticks, including the recent past.
Draw it and `TrialRibbon.Slash` with the same local tick in `FxDraw.time`.
The stand uses the current move's hit path and stops sampling on node changes.

## Blast studies

`testbed/film/blast.shots` records four isolated 4:3 takes at 960×720. On a film host without
Git, prepend `1 revision <commit>;` with the revision under test. These takes contain bright
full-screen flashes. Play the pictures at 60 fps. The trial uses an iron sword and the wheel
moveset already on the stand.

In the testbed, try `/slop effect play slop_testbed:sunburst at ~ ~2 ~` from the side.
The shaft runs along local X. Rotate the effect with the attachment's `turn`. Try
`sunwheel` for the broken brush strokes, `sunband` for two thin expanding rings (start
a little above a flat floor), or `sunstrike` for two slashes across the camera. All four
use Core's [effect format](../../docs/effects.md). Their files live under
`src/main/resources/assets/slop_testbed/slop_core/effect` in the testbed.

* `slop_testbed:beam` draws a strip facing the viewer with a soft gold fringe.
  Give it a fixed `length` in blocks, and animate `radius` and `alpha`. Film from across
  the shaft. End-on the strip disappears.
* `slop_testbed:spray` emits `count` sparks along the same `length` for `emit` ticks.
  Each layer has its own `seed` and allowance of up to 16384 pieces. Set nominal
  `lifetime` in ticks, `speed` in blocks per tick, exponential `drag` per tick, downward
  `gravity` in blocks per tick squared and a `size` multiplier. The cloud stays at its
  initial frame and fades with `alpha`. Particles pass through terrain.
* `slop_testbed:flash` draws a `wash` or `slash` (`shape`) close to the lens. Use curves
  for `color`, `alpha`, `angle` in degrees counterclockwise, centre `x` right and `y` up,
  and half extents `width` and `height`. One unit is half the image height at 60° vertical
  field of view. The cue still needs its world attachment within the effect's range.
* The rings use Core's textured `ring`. Set the plane with `at.turn`, the band edges
  with `inner` and `outer`, and the fade with `alpha`. Keep `ground` off for a tilt.

## Scythe arrival

Run `testbed/film/arrival.shots` in the disposable BossShots world. The final
`arrival` in `film arrival 65 arrival` opts into the opening performance. Keep
the 960 by 720 window and 60 degree perspective set by `view`. Read pictures
00000 through 00193 at 60 per second and cut before 00194. Even numbers
correspond to the 97 poses at 30 per second. The extra picture fills out
the last game tick.

`Arrival` uses the saved picture index for both the camera and the player
model. Slow rendering can extend the take in real time. The player in the
trace is the observer. The performing figure uses Combat arm reach and bent
player parts on the client. The testbed supplies temporary scenery, gear,
flight and particles. This rehearsal measures no server movement or hits.

On a film host without Git, prepend `1 revision <commit>;` to a local copy of
the script, using the revision of the tree sent to that host.

## Screen effects

See the [cue list](screen.md). Run [screen.shots](screen.shots) on the film stand for a trial sword take with
the scythe reference cues. The take includes rapid full-screen flashes.
Use `screen scythe 1500 0.5 -59 0.5` on the first tick of a shot. The arguments
select a [sheet](../src/client/resources/assets/slop_testbed/screen/scythe.json),
a zero-based 30 fps frame and a world-space origin for the shells. Repeat the
command to seek or change anchor. Use `screen off` to close the chain.
A game tick advances 1.5 frames, with fractional sampling between ticks.

The sheet uses Core effect layers and curves, driven by the input `frame`.
Use one `slop_testbed:lens` layer. PanX and PanY are shutter travel in screen
heights, Rush scales the distance from the pivot, Spin twists the lower field
in radians and Ring lights the sweep. PivotX and PivotY are fractions from
the top left. Top and Bottom are independent matte heights as fractions of
the frame. Grade, Glow and Shade control violet tint, highlight spill and
corner falloff. Wave bends the image, Split displaces wedges, Ice brings up
cold edges, Threads adds crossing lines, Ink switches between high contrast
polarities and Flash adds exposure. Each omitted strength defaults to zero.
Use `slop_testbed:fracture` layers for the world geometry. First frame and
duration are in sheet frames, offset and radius in blocks, cuts a count.
The seeded cuts have no playback history, so jumping into a burst works.

The pass order is lens, horizontal highlight spread, then vertical spread
and colour with access to the exposed scene. The game resolves effect
programs under the default shader namespace. The stand uses its own
`slop_` names there and loads the chain only on request.

## Flying player

Give BossShots `testbed/film/flight.shots` in a disposable world. It films 114 ticks at
1280×720 into `film/flight`. Watch the first dive, the heads crossing as the player turns,
the pause above the floor, and the low sweep through the husk after the camera pulls back.
Look for `Hook contact` and the damage result in the game log.

Use `friend Raven x y z` first. Then `flight Raven arrival x y z` starts the single
flight track at a world mark. Start `film` on the same tick. The stand controls a real
server player, suspends gravity and draws a posed player model in its place. Use a clear
route. The script sets position directly and the hook can cross walls. A throw deals
four damage before armor once per living target. The upright player box stays at
the scripted feet through banks and dives.

The file is `assets/slop_testbed/flight/arrival.json`. All tracks start each row with
a frame at the declared fps. Give each at least two rows in increasing order. Coordinates
are blocks relative to the mark, facing +Z at zero yaw. Use continuous degrees across turns.

| Track | Remaining columns |
| --- | --- |
| root | X, Y, Z, yaw, bob amplitude |
| pose | extra pitch and bank, right and left leg pitch, right arm pitch and spread, left guard pitch |
| spin | shaft angle in XY, depth rotation around Y, tilt around X, local roll |
| cast | independent grip X, Y, Z and blend from the right hand (0 at both ends, 1 in flight) |
| lens | distance, height, upward angle, orbit yaw, X offset. Use an empty array to keep the stand camera |

Each follower has a local offset, size, spring strength, retained velocity and nod phase
in radians. Spring steps are half a source frame. Keep the same fps when tuning a take.

## Loose costume parts

[Loose costume parts](cloth.md) follow the head and chest in a scripted spin and dash.

## Frozen poses

Run `testbed/film/echo.shots` in the disposable world. The camera cuts after two departures.
Check the feet against the floor joints as the player moves away. The third take leaves a short
blue wake. Compare the `bare` and `twenty` measurements in the log. The grid makes twenty separate
captures before measurement. The effects timer includes submission and any driver stalls.
It does not time GPU completion or count vertices in the retained buffers.

Use `echo slop_testbed:evade` or `echo slop_testbed:rush` before moving the player. For another
actor call `Echo.play(actor, partialTick, direction, effectId)` on the client render thread outside
the entity draw. The cue samples the renderer once, including textured entity layers, and plays
a Core effect at the interpolated feet. The direction is a world vector along travel. A zero
vector leaves the pose unstretched. The script uses the player's look direction.

In a `slop_testbed:echo` layer, `color` and `rim` take colour curves. `width` is the inner edge
in pixels at 720p, `opacity` multiplies the effect strength and `additive` selects light blending.
`copies` counts the departure too (1–16). `length` is the distance in blocks to the last copy.
`stretch` scales along travel about the waist. Width, opacity, length and stretch
can follow Core curves such as `age` in ticks. Use a finite life. A resource reload drops
active snapshots. Renderers using other vertex formats need separate support.

## Scene playback

The [stage command](../src/main/resources/stage/README.md) records a seeded cast of Combat players and mobs with a moving camera, cuts and slow motion.

## Empty combat sets

[Film sets](sets.md) describes the court, plain and cave, their measurements
and how to place them before a take. Run [sets.shots](sets.shots) in a fresh
disposable world for three views of each.

## Wearing and drawing swords

Run `testbed/film/carry.shots` with BossShots in a disposable world. For an exported tree
prepend `1 revision <source hash>;` to the script. Each take uses the empty-handed local
player and the film clock. Use `carry twins`, `carry great` or `carry long` on the same
tick as `film <name> 80`, then `carry off` to remove the props. Leave the player unarmoured.
Only the stand draws these boxes. Inventory, combat moves and damage are unchanged.

Edit `src/main/resources/assets/slop_testbed/carry.json` before launching. The first grip
belongs to the right hand, the second to the left. Offsets are pixels left, down and back
from the neck for `chest` or from the belt centre for `hip`. The blade runs along local +Y.
Angles are degrees, composed yaw, pitch, roll (YXZ). Length includes the three pixels
between grip and guard. The hip sheath begins just beyond that guard. The hands approach
for nine ticks, own the prop from `take` through `returnAt`, then release over nine ticks.
Allow at least 26 ticks between the two marks for the full stroke and return.

## Terrace trial

Run `terrace.shots` in a fresh disposable BossShots world. On an exported tree,
prepend `1 revision <source revision>;` to the script. The name `film terrace`
selects a directed camera and Combat stance trial. Keep frames 00000 through
01011 at 60 fps. The last two round the capture up to a whole tick. One drawing
frame in `Terrace` spans two exposures. The stage waits for every exposure, so
weather can advance faster than the actors on a slow machine.

Watch the high guard through the crossing and jump, the backward drops, and
the broad exit below the lip. The model boxes follow solved player limbs.
The other figures and impacts follow marks in the drawing. This trial checks
posing and staging only. The local player's trace does not describe the proxy.
Keep review films private.

## Victim reactions

Run `testbed/film/react.shots` through BossShots for a player double and a zombie
on level ground. They face +Z. The hits are scripted, with no damage or server changes.
Use `other` first, then `reaction pair <zombieX> <zombieZ>` to pair the last double
with a client zombie. Both receive `reaction <impact> <side> <back> <lift> [fatal]`.
Side and back form a direction in +X and −Z. Lift adds vertical speed in blocks per tick.
Use `reaction reset` between takes to return both to their marks.

In `src/main/resources/reactions.json`, each row gives tick, distance and hip drop
in blocks, chest pitch, roll and yaw, head nod, right then left arm (pitch, spread,
elbow), right then left leg (absolute thigh pitch, knee). Angles are degrees.
Negative side swaps limbs and reverses roll and yaw. An airborne hit adds to the
current velocity. Downed victims ignore ordinary hits until they rise. Fatal falls
stay down until reset.

| Take | Drawing reference at 30 fps |
| --- | --- |
| Flinch | Scythe 791–803 and weapons 608–614 |
| Stagger | Weapons 619–638, 655–669 and scythe 2616–2629 |
| Slide and gather | Scythe 803–829 |
| Fall and get-up | Weapons 1077–1092 for the fall. The rise is a trial extension. |
| Launch and juggle | Scythe 2569–2590 for the launch. The second hit tests redirection. |
| Terminal | Weapons 943–956, 1084–1092 and scythe 2577–2590 |

## Temporary paving in BossShots

Run `testbed/film/paving.shots` in a fresh shots world. It builds a sample floor,
then films a dressed impact, the stones alone and a high reverse view. Compare
pictures 14 and 108 in each take for the high ridge and the low broken rim.
Check the crest and rim stills if a slow recorder doubles either picture.
Compare before, seek and off for any damage left behind.

Use `paving <x> <y> <z> <seed> <age> clean|dressed` before `film`.
Give the block coordinates of the air above the main floor. Exposed bottom
slabs there also participate. Age is in ticks relative to impact, so -2 gives
six lead-in pictures at 60 fps. A still uses that age directly. Each film
starts again at the supplied age. Use `paving off` to clear the cue.
The meshes sample the client level and have no collision. For a different
clock call `stand.draw(context, elapsedTicks - contactTick)` on a
`PavingStand` instance from the world render pass.
