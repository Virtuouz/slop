# Slop Events

World events and small encounters for Minecraft 1.21.1 with Fabric API. The server needs
Slop Events, which includes Slop Core 0.46.0. Players with the core see scene titles and hear
scene sounds. Everyone nearby gets the event name, phase and ticks remaining in chat.

The only bundled event is a small **disabled** example. Automatic starts are off too.
An operator or a signal can start an event around a living player. Different events can run
at once. Each ID runs once at a time across the world.

## Try it

1. Start the server. In `config/slop_events.json`, change `"disabled": ["slop_events:example"]`
   to `"disabled": []`. Run `/slop reload`.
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
| `skip <id>` | Goes to the next phase, or finishes the last one with rewards |
| `stop <id>` | Cancels without rewards |

## Automatic starts

The director and the example are both **off** in a new installation. In
`config/slop_events.json` set `director.enabled` to `true` to start scheduling or `false`
to pause it. Run `/slop reload` to apply either change in game. Running events continue.
Remove the example from `disabled` separately if you want it in the draw.

To try a short wait in a fresh world, use this config and stand in the Overworld in survival.
Run `/slop reload`, then `/slop_events director`. Watch the small countdown. Existing dates
survive a reload, so a change in pace affects the next gap drawn.

```json
{
  "disabled": [],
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
  out, or everyone logs out, the event ends without a reward.
- `conditions` is optional. Every supplied condition must hold at the start.

| Condition | Meaning |
|---|---|
| `dimension`, `biome` | Exact IDs at the center |
| `min_y`, `max_y` | Inclusive height limits |
| `floor` | `placed`, `natural` (no core placement mark below the player), or `any` |
| `players` | Minimum living players in range, excluding spectators, default 1 |
| `from`, `to` | Inclusive time of day in ticks, 0 to 23999. A later start wraps past dawn |
| `moon` | 0 for full through 7 for waxing gibbous |
| `weather` | `clear`, `rain`, `thunder` or `any` |
| `facts` | A [core condition](../../core/README.md#the-worlds-memory), e.g. `{"fact":"watch:ready"}`. Player facts refer to the starting player |
| `gate` | ID of a loaded core gate that must be open |

### Phases and end

Give each phase a `name` and a positive `ticks` duration. Twenty ticks make a second at
normal speed. Everything else is optional.

- `scene` uses the sound and title steps of a [core scene](../../core/README.md#scenes).
  Event radius and clock apply. World-changing steps are refused. `title` is a shortcut
  for a core title step at the start.
- `actions` is a list of objects with an `id` and the options that action accepts.
  `slop_events:wave` takes `mob` and `count` (1 to 128, default 1). The built-in safe types
  are `minecraft:spider`, `minecraft:cave_spider` and `minecraft:endermite`.
  Other mods can offer more through [the core](../../core/README.md#event-actions).
- `until` can advance early on a core fact condition or `"clear"` when the whole event has
  no creatures or pending spawns left. Death counts immediately. The body falls and vanishes
  as usual, unless cleanup ends the animation early. Living creatures carry into the next phase.
- Finishing the last phase or reaching `end.ticks` completes the event. Both phase and total
  limits are at most 10,000,000 ticks. The total defaults to that limit.
  `end.signal` defaults to `slop_events:event_ended`. It carries `event` (the ID),
  `outcome` (`survived`) and everyone who took part. A core fact file decides what to remember.
- `reward` names a [core loot bag](../../core/README.md#loot-bags). Each participant gets one,
  including those who died or logged out, on their return. No event edits a chest.

## Settings and cleanup

`/slop reload` reads `config/slop_events.json`. `disabled` lists IDs to leave off. `max_mobs`
(default 16, range 1 to 128) caps live and pending creatures together per event. Extra requests
are dropped. `participation_ticks` (default 100, range 1 to 72000) counts living non-spectator
time in range across visits. To qualify this way, be present during the finishing phase too.
Damaging an event creature qualifies by itself, even if you log out before the last phase.

A wave checks up to four columns per tick on loaded, ticking ground inside the radius.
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
