# Slop Events

World events and small encounters for Minecraft 1.21.1 with Fabric API. The server needs
Slop Events, which includes Slop Core 0.88.0. Players with the core see scene titles and hear
scene sounds. Everyone nearby gets the event name, phase and time remaining in chat.

The spider wave, siege, Blood Moon, Host and Second Campfire are **disabled**. Automatic starts are off too.
Three [small encounters](../../docs/encounters.md) are in the draw as soon as the director is on.
Players who install Slop Events themselves see their figures; others see husks in disguise.
An operator or a signal can start an event around a living player. Different events can run
at once. Each ID runs once at a time across the world.

## Try it

1. Start the server. In `config/slop_events.json`, remove `slop_events:example`
   from `disabled`. Leave the other entries in the list. Run `/slop reload`.
2. As an operator, stand on clear ground in the Overworld. A plain works too.
   Run `/slop_events why slop_events:example`, then `/slop_events start slop_events:example`.
3. After a warning, up to two spiders appear. Stay nearby for at least five seconds in total
   and be there during Quiet, or damage a spider. When Quiet ends, open your bag by hand.

All commands need permission level 2. For `start` and `why` the player running the command is
the center. From the console use `execute as <player> run slop_events start <id>`.

| Command after `/slop_events` | Result |
|---|---|
| `director` | Shows the schedule, holds and eligibility across the server |
| `list` | Lists events, disabled files, errors, failed placements and current phases |
| `why <id>` | Checks eligibility here and reports the last failed placement |
| `start <id>` | Starts if those checks pass |
| `skip <id>` | Goes to the next phase, or finishes the last one under the event’s success rule |
| `stop <id>` | Cancels without rewards |

## The Host

With Slop Weapons installed, remove `slop_events:host` from `disabled` and use
`/slop_events start slop_events:host` on natural ground away from homes. The director
can draw it as a small encounter with weight 1 and a four-hour pause. Its file
sets health (44) and touch damage (2). Watch the free hand. Sidestep its reach.
Weapons supplies the biters and the single Hungerseed it leaves on death.
Without Weapons the figure can still be staged but carries no reward.

## The Second Campfire

Install Slop Graves on the server. Remove only `slop_events:second_campfire` from
`disabled` and run `/slop reload`. For a quick trial in a disposable world, set
`minutes` in `slop_graves.json` to 0.1 before dying in survival with a few emeralds.
Stay nearby without picking them up. Let the grave pop and the items despawn, or
burn them. In singleplayer save the world after dying so the grave can pop.

At three quarters health or better, stand in open country away from builds and paths.
Run `/slop_events why slop_events:second_campfire`, then
`/slop_events start slop_events:second_campfire`. Follow the smoke. Use the chest and
click with room for the whole stack. The strongest gear comes first, then rarer items.
Install Events on the client to see the sleeper breathe, sit up and reach for the blade. The [encounter](../../docs/encounters.md)
uses Slop Vigils if present. Neither the director nor a client installation of Events is required.

## The Blood Moon

In a test world, keep the other examples off. Remove only `slop_events:blood_moon`
from `disabled` and run `/slop reload`. Upgrading an old file adds the night to that
list once. Leave `config_version` at 3. Breaches can change blocks.

1. Stand at a surface house in the Overworld. Use `/time set 11000` for a full moon.
   Run `/slop_events why slop_events:blood_moon`. With Mob Affixes, defeat a Netherite
   miniboss first. To simulate that in a test world, use
   `/slop facts set slop_events:netherite_defeated`. Without that mod the gate opens
   by itself. Replace the [fact](src/main/resources/data/slop_events/slop_fact/netherite_defeated.json)
   or [gate](src/main/resources/data/slop_events/slop_gate/blood_moon.json) to change the requirement.
2. Run `/slop_events start slop_events:blood_moon`. With automatic starts enabled, the
   director can draw it as a big event between ticks 10500 and 11999 on a full moon.
   That hour is short, so a due date waits up to 10,800 played seconds for it. Its anchor
   must stand within 12 blocks of the surface, and peaceful difficulty rules it out.
   Look east as the warning arrives. Everyone in the Overworld sees the sky,
   however far from the house. Beds there can set spawn but won't skip the night.
3. At 13000 the first swarm comes. Small creatures, then two waves of axe wielders.
   A leader heads the last. Clear the last attacker before sunrise to record a win.
   Otherwise the survivors withdraw at dawn. A win gives everyone who took part
   [a bag](src/main/resources/data/slop_events/slop_loot_bag/blood_moon.json).
   The creatures, counts and loot stand in for later balancing.

The night has two looks. `blood_moon_sky` in `config/slop_events.json` is `wound`, a red moon
that tears open and bleeds, or `ring`, a black moon in a burning rim. `/slop reload` applies it,
also to a night in progress. In an event file the sky `slop_events:blood_moon` follows this
setting, while `slop_events:wound` and `slop_events:ring` name one look. Install Slop Events on the client to
see them. Hide Lightning Flashes steadies the ring. With an Iris shader pack the
scene leaves the sky to the pack. Run `java mods/events/art/Moons.java` from the
repository root to regenerate the textures.

## Automatic starts

The director is **off** in a new installation. It can draw three encounters once enabled. In
`config/slop_events.json` set `director.enabled` to `true` to start scheduling or `false`
to pause it. Run `/slop reload` to apply either change in game. Running events continue.
Remove the example from `disabled` separately if you want it in the draw.

To try a short wait in a fresh world, use this config and stand in the Overworld in survival.
Run `/slop reload`, then `/slop_events director`. Watch the small countdown. Existing dates
survive a reload, so a change in pace affects the next gap drawn.

```json
{
  "config_version": 3,
  "disabled": ["slop_events:swarm", "slop_events:blood_moon", "slop_events:second_campfire", "slop_events:host"],
  "blood_moon_sky": "wound",
  "director": {
    "enabled": true,
    "protection_seconds": 5,
    "pace": { "small_seconds": 20, "spread_percent": 0 }
  }
}
```

### Give an event a place in the draw

Add a top-level field such as `"director": {"kind":"big","weight":3,"pause_seconds":2400}`
to an event. Use `big` or `small`. Omit this field to keep the event out of the schedule.
Use `conditions.facts` for required facts. All regular conditions still apply.
`weight` (1 to 1,000,000, default 1) gives the relative chance within its kind. With a
choice, 19 draws in 20 leave out the previous winner of that kind. `pause_seconds`
(0 to 1,200,000, default 0) keeps that ID out of later draws worldwide from the time it starts.
Commands and signals retain their own start checks. They count toward the director's limit.

The command shows time until each draw in played seconds, pressure, the previous winners,
running count and a reason or an eligible player for each file. It checks the whole server.
The actual choice waits until the date. If nobody qualifies or the final start fails,
the command shows the last reason, the next check and how long the date can still wait.

A blocked date gets another chance every five played seconds, including a final check
at the deadline. By default big events can wait ten minutes and small ones two.
Each kind has room for one date. The next gap starts when the event starts or the wait
expires. Switching off the director or leaving the server empty pauses both waits.
A reload keeps the deadline of a wait already in progress.

When both kinds need a check on the same tick, big goes first. Only a successful big
start makes small sit out that check. The small date can retry if it has time left.
A waiting big date leaves small encounters free to start under the usual rules.

### Clock, groups and pressure

One day is 24,000 normal server ticks with somebody online, or 1,200 played seconds.
Sleeping counts the ticks spent in bed. The night skipped at dawn counts zero.
Changing daylight with `/time set` can affect an event's conditions but never advances
the schedule. Empty servers and frozen ticks add nothing. Dates are checked once per 20
played ticks. The director looks at players and events only on a date, a retry or a command.

Each kind has one date for the whole server. Players linked by short distances in the
same dimension form a group. Each group gets one ticket, whatever its size. A small date
draws one group before checking conditions and keeps those players through retries.
If they split up, only a member of the original group can become the center. If all
of them leave, the date waits for one to return. A big date can try all groups.
A small encounter rests everyone in its group. The rest follows players when groups split
or merge. More groups share the same supply of dates. Only living survival and adventure
players can serve as centers. The core's `Held.is` excludes downed players and anyone
under a registered hold. A scene waiting on its own timeline does not freeze its viewers.
Events cannot overlap another run. The director avoids nearby dead or protected players
and living bosses recognized by the core, including stagger bars.
It checks for a boss even before the first blow.

| Setting under `director` | Default and meaning |
|---|---|
| `enabled` | `false`. Switch on to draw dates |
| `pace.big_seconds`, `pace.small_seconds` | 9600 and 1800, mean gaps of 8 and 1½ played days before pressure. Range 1 to 1,200,000 |
| `pace.big_wait_seconds`, `pace.small_wait_seconds` | 600 and 120. Multiples of 5 from 0 to 86,400. Set to 0 for immediate expiry |
| `pace.spread_percent` | 50, uniform spread either side of the mean, so initially 4–12 days for big events. Range 0 to 95 |
| `pace.group_rest_seconds` | 1200 after a small start. Range 0 to 1,200,000 |
| `group_radius`, `boss_radius` | 96 blocks between players, 128 to check for bosses in each direction. Both 1 to 512. Protection and boss checks cover at least the event radius |
| `protection_seconds` | 120 after joining, dying, respawning or switching the director on in game. Range 1 to 86,400 |
| `max_running` | 2 across all dimensions. Range 1 to 64 |
| `pressure_fact` | `slop_events:bosses_defeated`, a world count from the [core boss death signal](src/main/resources/data/slop_events/slop_fact/bosses_defeated.json) |
| `step_percent`, `ceiling_percent` | 10 per fact count (0 to 100) up to 50 total (0 to 200) |

At +50% pressure, divide new gaps by 1.5 and multiply wave requests by 1.5, rounding
to the nearest whole second or creature. The mob limit still applies. Strength stays
with the run. The bundled fact counts signals received since installation, even while
scheduling is off. Pick another world fact in the config or replace the fact file.

The Overworld event book saves played seconds, both dates, random state, last winners,
wait deadlines and reasons, retry times, the chosen group, group rests and player and event
pauses. The previous director format keeps its dates and starts without pending waits.
A missing, unsupported or invalid director record in an existing book gets one warning
and a fresh schedule. Saved runs load independently.

## Rewards

On success each participant’s bag keeps the event ID. A [unique](../../docs/uniques.md)
can name this event even when several events give the same kind of bag.
Canceling or failing the event gives no bag.

## Make your own event without code

Create a folder `world/datapacks/watch`. Put this in `pack.mcmeta` in that folder.

```json
{ "pack": { "pack_format": 48, "description": "The watch" } }
```

In the same folder create `data/watch/slop_event/path.json`.

```json
{
  "conditions": { "dimension": "minecraft:overworld", "players": 1 },
  "radius": 32,
  "grace_seconds": 10,
  "phases": [
    { "name": "Listen", "ticks": 80, "scene": "slop_events:warning" },
    {
      "name": "Hold the path",
      "ticks": 600,
      "until": "clear",
      "actions": [{ "id": "slop_events:wave", "mob": "minecraft:spider", "count": 2 }]
    },
    { "name": "Safe", "ticks": 60, "title": "The path is clear" }
  ],
  "reward": "slop_events:example"
}
```

Run `/reload`, then `/slop_events start watch:path`. The example's scene and bag are available
even with its event switched off. Change `count` or `ticks` and reload to try another balance.
To replace a file, use the same namespace and path in a pack with higher priority.

See the [complete example](src/main/resources/data/slop_events/slop_event/example.json),
its [gate](src/main/resources/data/slop_events/slop_gate/example.json),
[scene](src/main/resources/data/slop_events/slop_scene/warning.json),
[record](src/main/resources/data/slop_events/slop_fact/example.json),
[bag](src/main/resources/data/slop_events/slop_loot_bag/example.json) and
[loot table](src/main/resources/data/slop_events/loot_table/example.json).

### Start

- `trigger` is an optional [core signal](../../core/README.md#the-worlds-memory) ID.
  An incoming signal tries the first eligible online player it names, or any eligible player if
  it names none. A missed signal expires. Omit both `trigger` and `director` for command-only use. Signals and facts are
  open names. The example's `try_example` signal is for other mods to send.
- `radius` is in blocks, 8 to 1024, default 48. The center stays where the player started.
- `grace_seconds` (0 to 3600, default 10) is the time to return when nobody is nearby.
  The event clock pauses, its creatures stay and no new wave spawns. Crossing the boundary
  gives one chat warning. Coming back or respawning nearby resumes the phase. If time runs
  out, or everyone logs out while the server stays up, the event ends without a reward.
- `conditions` is optional. Every supplied condition must hold at the start.

| Condition | Meaning |
|---|---|
| `dimension`, `biome` | Exact IDs at the center |
| `min_y`, `max_y` | Inclusive height limits |
| `floor` | `placed`, `natural` (no core placement mark below the player), or `any` |
| `players` | Minimum living players in range, excluding spectators, default 1 |
| `lost_items` | Requires an offer from Graves for this player and at least 75% health. Held, sleeping, burning or submerged in lava rules them out |
| `home_blocks` | 0 to 64, default 0. Refuses within so many blocks of an online player's respawn point, a village or a place players built |
| `from`, `to` | Inclusive time of day in ticks, 0 to 23999. A later start wraps past dawn |
| `moon` | 0 for full through 7 for waxing gibbous |
| `weather` | `clear`, `rain`, `thunder` or `any` |
| `facts` | A [core condition](../../core/README.md#the-worlds-memory), e.g. `{"fact":"watch:ready"}`. Player facts refer to the starting player |
| `gate` | ID of a loaded core gate that must be open |

- `quiet` (default false) keeps the event out of chat. A big event that starts nearby ends quiet ones.

### Phases and end

The optional top-level `name` is what players read in chat. Without it they see the ID.

Give each phase a `name` and a positive `ticks` duration. Twenty ticks make a second at
normal speed. Everything else is optional.

- At the top level, `sky` names a look registered with the core. It follows the
  phase number, starting at zero. Only living non-spectators in range see it. With
  `sky_everywhere` (default false) everyone in the dimension does, and other mods are told
  that the event runs there at any place. Creatures, chat and rewards stay in range.
  The look then lasts until the phase ends, and its step names no useful length.
  A client missing the look keeps its usual sky.
- Top-level `prevent_sleep` (default false) wakes sleepers throughout that dimension
  before the bed check, including during the grace period. Respawn points stay.
- `until_time` advances a phase when the current time of day is at least this value
  (0 to 23999). The phase still ends at its tick limit if daylight is frozen.
- `end.sunrise` (default false) ends the run on a change of day or a clock set
  before its start, even while paused. Sunrise sends no success signal or reward.
- `scene` uses the sound, title and sky steps of a [core scene](../../core/README.md#scenes).
  Event radius and clock apply. World-changing steps are refused. `title` is a shortcut
  for a core title step at the start.
- `actions` is a list of objects with an `id` and the options that action accepts.
  `slop_events:wave` takes `mob` and `count` (1 to 128, default 1). The built-in safe types
  are `minecraft:spider`, `minecraft:cave_spider` and `minecraft:endermite`.
  Other mods can offer more through [the core](../../core/README.md#event-actions).
- `until` can advance early on a core fact condition or `"clear"` when the whole event has
  no creatures or pending spawns left. Death counts immediately. The body falls and vanishes
  as usual, unless cleanup ends the animation early. Living creatures carry into the next phase.
- Finishing the last phase or reaching `end.ticks` ends the event. Both phase and total
  limits are at most 10,000,000 ticks. The total defaults to that limit.
- `end.success` decides whether that ending earns a reward and sends the completion signal.
  Use `"clear"` to require every attacker dead and no pending spawns. This is the default
  for any event with a swarm. If time runs out with attackers left, chat announces their
  withdrawal. They disappear without a reward or penalty. Use `"survive"` for holding
  out until the end. Ordinary waves and other events keep that default. For example,
  `"end": {"ticks": 2400, "success": "clear"}` gives two minutes to win.
  Add `"until": "clear"` to the last combat phase to finish early on the last kill.
- On success `end.signal` defaults to `slop_events:event_ended`. It carries `event` (the ID),
  `outcome` (`survived`) and everyone who took part. A core fact file decides what to remember.
- `reward` names a [core loot bag](../../core/README.md#loot-bags). Each participant gets one,
  including those who died or logged out, on their return. No event edits a chest.

### Encounters for pack makers

`slop_events:lantern_line`, `slop_events:buried_bell`, `slop_events:borrowed_face` and `slop_events:second_campfire` are actions
that each tell a whole encounter. They end the event themselves, name who gets the `reward`, and
are over after a restart. Use one alone in a `quiet` event with a single long phase. To change one,
copy its [file](src/main/resources/data/slop_events/slop_event/lantern_line.json).

| Action | Options and defaults |
|---|---|
| `lantern_line` | `look` `lantern_bearer`, `bearers` 7 (3–15), `gap` 4 (how many walk before it), `distance` 600 (100–2000, how far away the hidden place may be) |
| `buried_bell` | `look` `buried_bell`, `health` 60, `damage` 9, `stroke_ticks` 90 (30–400), `steps` 4 (1–12, loud strokes until it comes up) |
| `second_campfire` | `wake_ticks` 50 (30–200), `health` 30 and `damage` 8 before gear scaling. Use with `lost_items` and no bag |
| `borrowed_face` | `look` `borrowed_face`, `health` 45, `damage` 8, `delay_ticks` 16 (1–100, how late it copies), `patience_ticks` 3600 |

The Lantern Line leads to structures of `slop_poi`, or else to those in the tag
`slop_events:lantern_line_leads_to`. `borrow_player_skins` in the settings and `/borrowed_face keep`
for each player keep skins out of the Borrowed Face. Its figures carry the command tags
`slop_events.` and their look.

### Swarms for pack makers

To try the [disabled siege](src/main/resources/data/slop_events/slop_event/swarm.json),
remove only `slop_events:swarm` from `disabled` and run `/slop reload`. Stand in a surface
house with a wooden door, set your spawn at the bed and run
`/slop_events start slop_events:swarm`. Use a test world. Breaches change real blocks.
The example starts only by command and uses a core title. A pack can add a director
entry or use the action in any phase.

```json
{
  "id": "slop_events:swarm",
  "mob": "minecraft:vindicator",
  "count": 6,
  "per_player": 2,
  "blocks": 2,
  "break_ticks": 160
}
```

- `mob` is required. Use `minecraft:vindicator` or `minecraft:endermite`. The swarm has
  its own movement and targets players only. Vindicators carry axes and stay out of raids.
- The other values above are defaults. Start with `count` (1–128) and add `per_player`
  (0–128) per additional living non-spectator in range when the action opens.
  Apply the run's pressure and round, then respect the event's remaining `max_mobs`.
- Optional `leader` requests a provider by ID for the first member. For example,
  `slop_mob_affixes:netherite` asks Mob Affixes for a Netherite miniboss. If absent
  or declined, that member gets double health and a diamond helmet. It takes one
  normal slot. A survivor keeps the request and remaining health across a restart.
- `blocks` (0–8) is the entire action's budget. Zero leaves blocks alone.
  Only one attacker per event can break at a time. Each block takes `break_ticks`
  (60–1200) with swings, sounds and cracks. Both halves of a door count as one.
  Broken blocks drop as items under the usual `doTileDrops` rule.
- Change the [block tag](src/main/resources/data/slop_events/tags/block/swarm_breakable.json)
  at `data/slop_events/tags/block/swarm_breakable.json`. For example, to permit only
  oak doors use `{"replace":true,"values":["minecraft:oak_door"]}`.
  By default wooden doors, trapdoors, fences, single slabs, wool, leaves, glass
  and glass panes qualify. The tag can narrow the list or add simple blocks.
  Blocks needing the right tool, unbreakable blocks and hardness above 3 are excluded.
- Turning off `mobGriefing` stops breaches. The swarm rechecks the block, both halves
  of a door and their neighbors during the break. It avoids inventory blocks, block
  entities, their supports, hanging items, fluids and falling blocks overhead.
  It abandons the break if the worker dies, moves away or the block changes.

The event circle stays fixed. At deployment the swarm checks each nearby player's
same-dimension respawn point within half the event radius, at most 24 blocks away.
It looks for at least 12 core placement marks in a 17 × 5 × 17 box, 64 positions
per tick over 23 ticks. Surveys use loaded chunks, are shared by respawn point
and expire after five minutes. A missing, distant or unmarked home sends attackers
toward that player's position.

Leave room around the house. Try a radius of 32 or more. Attackers seek hidden,
dry, ticking surface ground outside the surveyed walls. After 20 misses a site at
least 12 blocks behind all players also works. A route can lead up or down as
much as 12 blocks. Close to the home's elevation, attackers can also surround a
sealed house, circle and watch for an opening. If no approach works, chat explains
why the event ended without a reward.

Each wave searches back from all players in range. Attackers follow the cheapest
route to a reachable player, favoring open doors over breaking a door or a wall.
They can cross stairs, slabs, ladders and water, climb out and drop up to three blocks.
The server advances at most two searches per tick. A single search can visit
80 cells. Two searches can visit 56 each. The search is local. Long detours
and intricate interiors can still defeat it.

After a minute without reaching a player or working on a breach, an attacker
can return on another side. Both places must be out of sight. It keeps its health.
The saved roster keeps the remaining block budget and break duration. A restart
rebuilds surveys and routes, resets partial cracks and places survivors under the
usual event rules.

## Settings and cleanup

`/slop reload` reads `config/slop_events.json`. `disabled` lists IDs to leave off. `max_mobs`
(default 16, range 1 to 128) caps live and pending creatures together per event. Extra requests
are dropped. `participation_ticks` (default 100, range 1 to 72000) counts living non-spectator
time in range across visits. To qualify this way, be present during the finishing phase too.
Damaging an event creature qualifies by itself, even if you log out before the last phase.

An ordinary `slop_events:wave` checks up to four columns per tick on loaded, ticking ground inside the radius.
It first looks for cover. After 20 attempts it can also place a mob at least 24 blocks
from every player, or at least 12 away and outside everyone's forward hemisphere.
For a small circle, the last attempts sample the edge and prefer the site farthest from
the nearest player. A spawn always needs clear space and solid footing.

After 64 attempts a missing extra creature can be left out. If an entire wave fails,
the event ends without rewards. The log, `list` and `why` explain what happened. Try
another location. A creature that wanders out or unloads returns with its remaining
health. If it cannot return, the event cancels. No tickets keep chunks loaded.

World saves keep the run ID, definition, location, phase clocks, action data, grace time,
attendance, damage credit and surviving roster with health in the Overworld file
`data/slop_events.dat`. After a restart the clock waits for somebody nearby.
Creatures get fresh safe positions. They never save in
chunks, and the core never saves the event's scenes separately. A crash rolls back to the
last world save. A changed or missing event, disabled ID or lost action provider cancels
the affected run. Use `/reload` after fixing a file. Check the log for the path and reason.

Only active events advance their phases. Use `/slop perf start`, `/slop perf report` and `/slop perf stop`
to see their cost. Run `./gradlew :mods:events:runGameTest --rerun` and look for
`MEASURED events` in the server log to repeat the timing test.

On a shared machine, ten definitions with one running hold phase and 30 mock players took
**5.61 µs median, 12.50 µs p95** per event loop in the standalone run.
The test timed 1,000 calls after 200 warmups.
This includes checking viewers, counting participation and advancing the run. It excludes
spawn searches, other mods' actions, scene playback and the rest of the server tick.

The separate `director` timing test uses 40 small definitions and 30 mock players in
three groups. It forces a draw every second, starts one event and stops it outside the
measurement. On the shared machine, over 1,000 seconds after 200 warmups, the cost per
tick averaged over each 20-tick window was **5.80 µs median, 8.96 µs p95**. The draw tick
alone took **114.84 µs median, 178.24 µs p95**. This measures the director through start,
excluding phases, cleanup and the rest of the server. Normal gaps are much longer.

The waiting test gives 40 big definitions the same 30 mock players in three groups,
all blocked by a wither. It extends the deadline for timing. Over 1,000 retries after
200 warmups the 100-tick windows cost **9.62 µs median, 17.91 µs p95 per tick**.
The retry tick alone took **0.96 ms median, 1.78 ms p95**. Look for
`MEASURED waiting director` in the same log.

The `MEASURED swarm` and `MEASURED vanilla` lines compare **384 vindicators** in three
groups of 128 with ten stationary survival players in three stone houses. Each house
has a closed wooden door that takes longer to break than the sample lasts. Both trials
start at the same positions with the same player targets. The test disables cramming
damage for both groups to keep their counts equal. After 80 warmup ticks, the
standalone GameTest times 240 calls to tick all the mobs and, for the swarm, the event
book. It advances game time. Setup, placement and other server work are excluded.

The hill trial repeats the same setup on three slopes descending a block every
two horizontal blocks to a depth of ten.

| Milliseconds per tick | Flat median | Flat p95 | Hill median | Hill p95 |
|---|---:|---:|---:|---:|
| Swarm including mob ticks | 4.295 | 6.622 | 3.962 | 5.159 |
| Event book alone within that run | 0.397 | 0.657 | 0.480 | 0.671 |
| Vanilla hunters | 8.927 | 11.251 | 9.208 | 12.246 |

Performance depends on the machine and terrain. The test checks population and the
search budget, with no pass or fail threshold on wall time.

Add `-PswarmSurvey=true` to the GameTest command to generate 30 fixed sites across
three seeds using the normal Overworld generator. The test copies terrain through
the features stage into the ticking arena and builds a marked cabin with a bed.
In the standalone run, attackers reached melee range with sight of the defender
at 27 sites with an open door and 26 with a closed one. The `TRIAL` lines give
coordinates and outcomes for each attempt. Two entrances were buried and one
opened over a cliff. One more closed door held on a beach.
