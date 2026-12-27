# Slop Events

World events and small encounters for Minecraft 1.21.1 with Fabric API. The server needs
Slop Events, which includes Slop Core 0.46.0. Players with the core see scene titles and hear
scene sounds. Everyone nearby gets the event name, phase and ticks remaining in chat.

The only bundled event is a small **disabled** example. There is no automatic schedule.
An operator or a signal starts an event around a living player. Different events can run
at once. Each ID runs once at a time across the world.

## Try it

1. Start the server. In `config/slop_events.json`, change `"disabled": ["slop_events:example"]`
   to `"disabled": []`. Run `/slop reload`.
2. As an operator in the Overworld, stand near a hill or wall with flat ground behind it.
   Run `/slop_events why slop_events:example`, then `/slop_events start slop_events:example`.
3. After a warning, up to two spiders appear behind cover. Stand nearby for at least five
   seconds or hit one. When the last phase ends, open your bag by hand. On open ground there
   may be no safe place for either spider.

All commands need permission level 2. For `start` and `why` the player running the command is
the center. From the console use `execute as <player> run slop_events start <id>`.

| Command after `/slop_events` | Result |
|---|---|
| `list` | Lists events, disabled files, errors and current phases |
| `why <id>` | Checks the settings, running events and start conditions here |
| `start <id>` | Starts if those checks pass |
| `skip <id>` | Goes to the next phase, or finishes the last one with rewards |
| `stop <id>` | Cancels without rewards |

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
  it names none. A missed signal expires. Omit it for command-only use. Signals and facts are
  open names. The example's `try_example` signal is for other mods to send.
- `radius` is in blocks, 8 to 1024, default 48. The center stays where the player started.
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
  no creatures or pending spawns left. Creatures can follow you into the next phase.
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
time in range across visits. Damaging an event creature also qualifies.

A wave tries one column per tick in loaded, ticking ground. It gives up after 60 attempts per
creature. The body needs empty space and opaque cover from every nearby player. No chunk
tickets are added. Closing the event removes its creatures and releases all effects.
Leaving the area or changing dimension removes your effects. When everyone leaves, it cancels.

World saves keep the run ID, definition, location, phase clocks, action data, participation
and surviving roster with health in `data/slop_events.dat` in the Overworld. After a restart
the clock waits for somebody nearby. Creatures get fresh safe positions. They never save in
chunks, and the core never saves the event's scenes separately. A crash rolls back to the
last world save. A changed or missing event, disabled ID or lost action provider cancels
the affected run. Use `/reload` after fixing a file. Check the log for the path and reason.

Only active events tick. Use `/slop perf start`, `/slop perf report` and `/slop perf stop`
to see their cost. Run `./gradlew :mods:events:runGameTest --rerun` and look for
`MEASURED events` in the server log to repeat the timing test.

On a shared machine, ten definitions with one running hold phase and 30 mock players took
**4.99 µs median, 8.82 µs p95** per event loop in the standalone run. During a full build the
same test took **8.47 µs median, 20.24 µs p95**. Each run timed 1,000 calls after 200 warmups.
This includes checking viewers, counting participation and advancing the run. It excludes
spawn searches, other mods' actions, scene playback and the rest of the server tick.
