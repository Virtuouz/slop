# Combat before the rebuild

Main at `fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099`, 30 December 2026. Start with the
ultra from the side with effects off. Watch how the point trails the turn, then watch
the same five presses from behind. Use the own view separately to judge visibility.

These links work in the generated copy at `build/review/baseline/index.md`.
Each row has two sets of independent takes. Each link opens a full-speed silent film.

| Loadout | Effects off | Default effects |
| --- | --- | --- |
| Ultra greatsword | [behind](ultra/off/behind/film.mp4) · [side](ultra/off/side/film.mp4) · [free dash](ultra/off/free/film.mp4) · [own](ultra/off/own/film.mp4) | [behind](ultra/on/behind/film.mp4) · [side](ultra/on/side/film.mp4) · [own](ultra/on/own/film.mp4) |
| Sword | [behind](sword/off/behind/film.mp4) · [side](sword/off/side/film.mp4) · [own](sword/off/own/film.mp4) | [behind](sword/on/behind/film.mp4) · [side](sword/on/side/film.mp4) · [own](sword/on/own/film.mp4) |
| Sword with shield | [behind](shield/off/behind/film.mp4) · [side](shield/off/side/film.mp4) | [behind](shield/on/behind/film.mp4) · [side](shield/on/side/film.mp4) |
| Roll into sword attack | [behind](roll/off/behind/film.mp4) · [side](roll/off/side/film.mp4) | [behind](roll/on/behind/film.mp4) · [side](roll/on/side/film.mp4) |
| Hammer | [behind](hammer/off/behind/film.mp4) · [side](hammer/off/side/film.mp4) | [behind](hammer/on/behind/film.mp4) · [side](hammer/on/side/film.mp4) |
| Two swords | [behind](pair/off/behind/film.mp4) · [side](pair/off/side/film.mp4) | [behind](pair/on/behind/film.mp4) · [side](pair/on/side/film.mp4) |
| Two daggers | [behind](daggers/off/behind/film.mp4) · [side](daggers/off/side/film.mp4) | [behind](daggers/on/behind/film.mp4) · [side](daggers/on/side/film.mp4) |
| Sword against Aveline | [behind](aveline/off/behind/film.mp4) · [side](aveline/off/side/film.mp4) | [behind](aveline/on/behind/film.mp4) · [side](aveline/on/side/film.mp4) |

## Read a take

Open `record.json` beside the MP4. It records the game commit, exact stacks, camera, capture
rate, key commands, observed nodes, mob damage events and measurements from that take.
Each key entry gives the tick from film start, binding without `key.` and BossShots hold
argument. A tap of 1 stays down through the next tick. A press, a node start and a hit
can be several ticks apart. The integrated server and client have separate clocks.
Playback is 20 ticks/s, three pictures per tick. The cameras follow the player.

- `ticks.jsonl` records positions, facing and active graph nodes on both clocks.
  `observed_nodes` lists the first tick seen in each run on each clock.
- `trace.jsonl` records poses after rendering and server damage to mobs. The damage time
  `t` uses the render clock. `serverTick` uses the server clock. This observer does
  not report damage taken by the player. `sounds.jsonl` lists sounds where available.
- `hits` groups damage to the nearest mob at film start within three ticks as in combat_measure.py.
  `blows` follows that order. A missed swing gets no invented contact. Third person
  measures the body, first person the wrist, elbow and visibility. Use the side view
  for comparisons with docs/combat-bar.md. Each `outside_bar` entry gives relative
  deviation, measure, blow number (null for the whole take) and value. The raw
  per-blow results are in `details`. The measured entity ID is `target`. This
  excludes an earlier Aveline still in the trace forty blocks behind the stand.
- The usual stand is a stationary husk two blocks ahead, with knockback resistance.
  The ultra's free dash uses the same keys without a husk, so the final step
  has room to travel. It has joint traces but no contact measurements.
  The roll starts five blocks out. Aveline spawns two blocks away with live AI.
  Resistance keeps the player alive. Treat measurements during movement and the duel
  as observations only. For two weapons the stand assumes right, left, right,
  left, then both when assigning hands to successive hits. The stand approximates a humanoid torso.
- Effects off sets trail, stop, sparks, shake and reactions to zero in slop_combat_client.
  Vanilla damage tint, particles and boss effects can still appear. The shield is
  equipped throughout its combo. There is no block press.

## Routes and limits

BossShots presses the bound keys on equipped items. No trial, replacement pack,
injected move, forced damage or offline sampler is used. The offline sampler reads
legacy poses and schedules and would not establish which graph ran. The game trace
exposes graph node names but omits the registry ID and the reason for a fallback.
The profile ID in each record is an inference from the equipped weapon and the
stand's stock profiles. An empty node list alone cannot identify a legacy swing.

### What ran at fa0d14a

| Equipped items | Evidence from the live takes |
| --- | --- |
| Rare iron ultra greatsword | Five damage events, no graph nodes. In the side view with effects off, server ticks 18, 48, 80, 116 and 153. Player travel along Z from first to last picture was 1.28 blocks against the husk and 4.66 in the free take. |
| Rare iron sword, with or without a shield | Both clocks show `wrath → middle → high`, the stock sword light sequence. Three contacts in each film. |
| Forward roll with that sword | Roll command at 6, attack at 16, server `wrath` at 20, damage at 23. The trace does not name a separate roll attack. |
| Rare iron hammer | Two contacts at server ticks 16 and 43, no graph nodes. |
| Two rare iron swords or two rare iron daggers | Five contact times with two damage events at the last one. Neither pair reports graph nodes. The sword pair does not show the solo sword sequence. |
| Rare iron sword against Aveline | Two sword sequences per take. Her AI acts independently. With effects off from behind she passes the player and obscures the camera after the exchange. Use the side view to see both fighters. |

The ultra, hammer and pairs are consistent with legacy swings. The recorder cannot
verify the fallback decision. The dagger take uses two equipped shivs. It does
not use the test thrust pack. The rear camera is the stand's over-the-shoulder view.
The ultra's own view gets very close to the husk during the last three hits.

BossShots repeated one picture each in the ultra's own view and the daggers' side
view with effects off. The Aveline takes repeated six and two with effects off,
four and two with effects on (behind and side respectively). All other saved
takes reported zero repeats.

## Reproduce

Use these scripts and combat.json with the game revision above in a clean worktree.
Run from the repository root with a display, ffmpeg on PATH (or set FFMPEG), and
a disposable BossShots world. The stand writes settings in that world. Give each
batch its own name. Finish archiving before starting another game.

```sh
python3 testbed/film/baseline.py plan build/film/first.shots ultra/off/behind ultra/off/own ultra/on/own sword/off shield/off/side shield/on roll/off roll/on/behind
./gradlew :testbed:runBossShots -Pshots="@$PWD/build/film/first.shots"
python3 testbed/film/baseline.py archive build/film/first.shots

python3 testbed/film/baseline.py plan build/film/second.shots ultra/off/side ultra/off/free ultra/on/behind ultra/on/side sword/on shield/off/behind roll/on/side hammer pair daggers aveline --rate 3
./gradlew :testbed:runBossShots -Pshots="@$PWD/build/film/second.shots"
python3 testbed/film/baseline.py archive build/film/second.shots
```

The commands group the retained takes by capture rate. The plan writes the
commit and schedule to an adjacent JSON file. Keep it with the shots file.
The game writes under `testbed/run/shots/film/baseline`. Start with an empty
frame directory and remove each take's numbered PNGs after reviewing the MP4.
For one replacement take, give the plan a fresh filename and append options
such as `ultra/on/behind --rate 2`. Archive replaces the
selected takes. Read the rate in each record before comparing repeats.
