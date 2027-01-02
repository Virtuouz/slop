# Performance

Three tools: `/slop perf` on any server, a stress test that makes the load itself, and a guide for
measuring the frame time of a player's game. All times are milliseconds. A server has 50 ms for a
tick.

## Measuring a server: `/slop perf`

For operators, on any server or in singleplayer with the Slop core installed.

| Command | What it does |
|---|---|
| `/slop perf start` | Starts measuring, from nothing |
| `/slop perf report` | Shows the tick times and the ten largest parts, and writes everything to `slop-perf/<time>.tsv` in the game folder |
| `/slop perf report <file>` | The same, beside an earlier file of that folder, with the change |
| `/slop perf stop` | Stops measuring |

While it is off, each measured place only reads one flag.

## The stress test

```sh
./gradlew :testbed:stressServer
```

It takes about five minutes, more on a slow or busy machine. It builds the jars, starts a
dedicated server with them in a new world (always the same seed), runs its phases, writes a table
and stops. Running it accepts Minecraft's EULA for that throwaway server, as the game tests do. It
is not part of `build`.

| Phase | What happens |
|---|---|
| players alone | 10 players, no mobs: what the world itself costs |
| fight, 10 players | 100 special mobs, a Netherite zombie and skeleton boss with what they call, a Slop Bosses boss with followers, a force field, and an arena that is filled and reset over and over |
| fight, 30 players | The same with 30 players |
| travel, 30 players | 10 stay and fight, 20 fly apart into new land while places are searched for |
| search | The nearest structure with the core's `StructureSearch`, as Wayfinder uses it. Then the searches from "travel" with `/slop_poi locate`, then as `/locate` makes them, each one blocking the server |

The table is `testbed/run/stress/results/stress-<time>.tsv`, and `stress-last.tsv` is a copy of
the newest. Tabs separate the columns, so it opens in a spreadsheet.

| Option | What it is for |
|---|---|
| `-Pperf_against=<file>` | Adds the values of an earlier table and the change. Copy that file elsewhere first if it is `stress-last.tsv` |
| `-Pperf_mods=<folder>` | Also loads the jars in this folder, such as Lithium and C2ME from their Modrinth pages |
| `-Pperf_scale=0.3` | Shorter phases, to try the test itself. Don't compare such runs with full ones |
| `-Pperf_jvm="-XX:StartFlightRecording=filename=run.jfr,settings=profile"` | A Java flight recording, to find the cause of a cost |

### Simulated players

Each joins through the server's own player list and is ticked through the server's list of
connections. Every packet to them is encoded and compressed, their chunks are sent in batches they
acknowledge, and they answer keep-alives and teleports. They move with movement packets the server
checks, and fight, roll and block with Slop Combat's messages, holding weapons rolled as a boss's
in netherite armor.

They don't cover: anything a real game does (drawing, its own prediction), decoding of packets,
real network traffic and its threads, lag and packet loss, joining through login and the
configuration phase, opening chests or inventories, building, and eating.

### Reading the table

Columns are `section` (the phase), `row`, `column` and `value`.

| Row | What it is |
|---|---|
| `server tick` | The whole tick, by the clock |
| `server tick, cpu only` | The time the server thread really ran. Other programs change it much less, so compare this first on a busy machine |
| `server tick without the test's own work` | Leaves out driving the simulated players and encoding their packets, which a real server does on other threads. This is the number that says how the server does |
| `mod <id>` | The sum of that mod's parts. `minecraft` is only the entity ticks, the chunk source and the handling of player packets, `harness` is the test |
| `part <id> / <name>` | One part. Its time is its own: a part inside it is not counted again |
| `packets per player and second` | The six kinds of packet sent most often |
| `memory` | Memory allocated by all threads, which the garbage collector has to clear |
| `network` | Packets and bytes per player and second of game time, before and after compression |
| `check` | What shows that the phase did what it says: mobs alive, swings, hits, resets, chunks |
| `search` | Time of one search; `/locate` rows are how long the server stands still |

`median_ms` is the usual tick, `p95_ms` and `p99_ms` what one tick in 20 and in 100 exceed, and
`longest_ms` the worst. `*_per_tick` rows count work (entity searches, entities found, paths),
which does not depend on the machine.

What the parts don't hold: the game's own work that our mobs cause (their movement, pathfinding
and vanilla goals are in `minecraft / entities`), and hooks too small to be worth a part, such as
damage multipliers read inside a vanilla attack.

Times depend on the machine and on what else runs on it. Compare only runs made one after the
other on the same machine, several of each, and use their median.

## Searching for a place

What it costs to find a site for a place of Slop POI (#297):

```sh
./gradlew :mods:poi:runGameTest -PpoiSites=200
```

It looks at 200 spots for each of the example places, on the land of ordinary worlds, and then
searches as `/slop_poi locate` does. The lines are in the log, after `slop_poi_survey`. Nearly all of
the time goes into asking the chunk generator for columns of blocks: 2 to 4 ms for each in the
Overworld, 1.2 ms in the End and 0.08 ms in the Nether. A biome takes 0.01 ms. The number of columns
is the same on every machine, so compare that first.

One spot, before and after #297, averages of 200 with the wrong ground and the sea among them:

| Place | Sites at | Columns | ms |
|---|---|---|---|
| Watchtower, 7 to 15 wide | 92, same | 11, same | 39, same |
| Keep, 13 to 21 wide | 63, same | 15, same | 36, same |
| Palace, 27 to 39 wide | 17, same | 16, same | 39, same |
| Watchtower only in deserts, none near | 0, same | 21 → 0 | 52 → 4 |
| Small crypt | 193, same | 26, same | 93, same |
| Large crypt with a way up | 71, same | 198 → 62 | 521 → 189 |
| Island in the End | 76, same | 15, same | 24, same |
| Keep in the Nether | 38 → 77 | 20 → 55 | 1.7 → 5.7 |
| Hall in the Nether, 34 to 38 wide | 9 → 14 | 15 → 51 | 1.6 → 5.0 |

On the surface, deep water turns down about 60% of the positions tried and steep land 20 to 40%,
after 4 columns on average. Below a ceiling, 60 to 70% have no solid ground at about the same height
all over, and 27% none in the middle.

While the world is made, only one chunk in 576 (`distance` × `distance`) is such a spot. There every
kind of place in the structure set is tried in turn and the found one planned, on the threads that
make chunks:

| Land | Places at, of 200 spots | Columns | ms a spot | ms a chunk, on average |
|---|---|---|---|---|
| Overworld, the test places | 195, same | 31, same | 92 | 0.16 |
| Overworld, the larger examples | 61, same | 208 → 49 | 651 → 189 | 1.13 → 0.33 |
| Nether, the test places | 10 → 23 | 17 → 51 | 1.8 → 7.0 | 0.003 → 0.012 |
| Nether, the larger examples | 36 → 81 | 24 → 64 | 2.8 → 9.8 | 0.005 → 0.017 |

Whole searches, from places far apart:

| Search | Found after | Columns, longest | Before | After |
|---|---|---|---|---|
| On the surface, the test places | 1 to 5 spots | 65, same | up to 0.2 s | same |
| On the surface, the larger examples | 1 to 5 spots | 581 → 357 | up to 1.3 s | same |
| Large crypts | 1 to 10 spots | 1978 → 862 | up to 4.4 s | up to 2.6 s |
| In the Nether, the large hall | 1 to 144 → 1 to 28 spots | 1929 → 1368 | up to 0.2 s | same |
| A watchtower only in deserts | 16, 82 and 1146 spots | 29,174 → 57 | 1.4, 6 and **75 s** | 0.2, 0.5 and 5.4 s |
| A watchtower only in cherry groves | 214 to 415 spots | 11,218 → 37 | 13 to 29 s | 1.2 to 2.1 s |
| A watchtower only on mushroom islands | 609 and 1017 spots, one not in 1200 | 30,569 → 30 | 41 to 81 s | 2.8 to 5.4 s |

So on ordinary ground a search never took minutes here. It did for a place that only stands in a
rare biome, as every spot's land was judged before its biome was asked for.

The game's own `/locate`, on a real server with the example places, for the 17 searches where the
issue was seen: 22 s together before, two crypts taking 5.2 and 12.5 s of it and every other one 1.1 s
at most. After, one crypt took 3.3 s, and the other stopped after 5.2 s and named `/slop_poi locate`.
A keep only in deserts took 22.7 and 36.7 s before, 1.6 and 3.3 s after.

These are one run each on a busy machine, and the runs after were 10 to 40% slower for the same
work.

## Planning a large dungeon

How long the planner of Slop POI takes for one place below the ground, by size. Plain rooms, one to six halls of two floors'
height, 200 seeds each, on a busy machine:

| Wide and long | Rooms | Floors down | Seeds with a plan | On average | Slowest |
|---|---|---|---|---|---|
| 31 | 12 | 1 | 200 of 200 | 30 ms | 0.4 s |
| 47 | 24 | 2 | 200 of 200 | 43 ms | 0.7 s |
| 79 | 40 | 3 | 200 of 200 | 87 ms | 0.8 s |
| 79 | 60 | 3 | 200 of 200 | 139 ms | 1.9 s |
| 127 | 80 | 4 | 200 of 200 | 325 ms | 1.4 s |
| 127 | 100 | 4 | 200 of 200 | 572 ms | 3.2 s |
| 127 | 127 | 5 | 200 of 200 | 781 ms | 4.1 s |

The limits are 127 blocks, which is as far as the game builds a structure from its first chunk, and 128 rooms, which is ours:
a file that asks for more is an error when the pack is read. With that limit taken out for a test (40 seeds):

| Wide and long | Rooms | Floors down | Seeds with a plan | On average | Slowest |
|---|---|---|---|---|---|
| 127 | 160 | 6 | 40 of 40 | 3.7 s | 11.8 s |
| 127 | 200 | 7 | 40 of 40 | 6.3 s | 22 s |

So more rooms still fit, but the thread that makes the chunk waits too long. What breaks first is the room for them: 128 rooms on
5 floors down have a plan for 20 of 20 seeds if the place is 79 wide, and for 3 of 20 if it is 63 wide. Leave about 250
square blocks of every floor for each room that is on it.

### The same dungeons in the world

Three natural spots of each on a busy machine, chunks made one after the other. Searching and planning happen on the
threads that make the world, not in a tick.

| | `weavers_prospect` | `poisoned_cistern` | `choir_below` |
|---|---|---|---|
| Wide, rooms | 47 to 55, 13 to 17 | 61 to 63, 18 to 22 | 111 to 127, 72 to 88 |
| Plan, 1,000 seeds | all, 69 ms on average, 0.7 s at most | all, 77 ms, 1.3 s | all, 0.75 s, 5 s (1.1 s, 16 s on a busier machine) |
| Chunks with a part of it | 56 to 72 | 72 to 90 | 132 to 143 |
| Building in a chunk | 1 ms in the middle, 29 ms at most | 2 ms, 205 ms | 8 ms, 218 ms |
| In the save | 130 to 150 KB | 190 to 200 KB | 540 to 650 KB |

A finished plan keeps 66 KB, 104 KB and 527 KB of memory. Planning `choir_below` makes about 550 MB of short-lived objects
(24 MB for `weavers_prospect`), because it takes about 18 tries until a plan fits.

Four players over the corners of `choir_below` while it is made, and then in its four corners, 45 seconds each at 20 ticks a
second, with a view of 10 chunks:

| | Chunks there | Mobs | A tick in the middle | 95 of 100 | Worst |
|---|---|---|---|---|---|
| Land without a place | | 0 | 2.1 ms | 8.7 ms | 127 ms |
| The dungeon, being made | 132 of 132 | 136 | 2.1 ms | 10.4 ms | 309 ms |
| In its corners | 132 of 132 | 138 | 6.3 ms | 11.1 ms | 29 ms |

The worst ticks of the first two rows are those in which the players arrive. Before the repair one tick took 4.8 to 6.6
seconds: a vault at the edge of a chunk tells the blocks next to it that it changed, and the game then waits until the next
chunk is made. Vaults and trial spawners now wait for their neighbors instead (`Neighbors` in Slop POI).

## Frame time of a player's game

This needs a real graphics card, so it is done by hand. On Windows, with the jars built in WSL:

1. In WSL, run `./gradlew build`.
2. Install Fabric Loader for Minecraft 1.21.1 in the Windows launcher.
3. Put these into `%APPDATA%\.minecraft\mods` (from WSL that is
   `/mnt/c/Users/<you>/AppData/Roaming/.minecraft/mods`):
   - from `mods/<name>/build/libs/`, the jar of each mod, not the `-sources` one;
   - Fabric API and GeckoLib for 1.21.1, from their Modrinth pages.

   ```sh
   cp mods/*/build/libs/slop-*+1.21.1.jar /mnt/c/Users/<you>/AppData/Roaming/.minecraft/mods/
   ```
4. Install [CapFrameX](https://www.capframex.com/), which records how long each frame took. Choose
   a capture key that Minecraft doesn't use (not F11), and a capture time of 30 seconds.
5. In the game: video settings as you usually play, but VSync off and Max Framerate unlimited.
   Keep them, and the window size, the same for every scene. Make a creative superflat world with
   cheats, then run:

   ```
   /gamerule doMobSpawning false
   /gamerule mobGriefing false
   /time set midnight
   ```

6. For each scene, set it up, stand about 15 blocks away looking at it, wait a few seconds and
   capture. Between scenes, `/kill @e[type=!player]`.

| Scene | Setup |
|---|---|
| empty | Nothing. What everything else is compared with |
| each Slop boss | `/slop_bosses spawn aveline`, then `morwenna`, `celophane`, `ondine`, `frater` |
| each Netherite boss | `/affix spawn zombie netherite`, then `skeleton`, `creeper`, `spider`, `enderman`, `witch`, `evoker` |
| 20 armored | 20 times: `/summon zombie ~ ~ ~5 {NoAI:1b,PersistenceRequired:1b,ArmorItems:[{id:"netherite_boots",count:1},{id:"netherite_leggings",count:1},{id:"netherite_chestplate",count:1},{id:"netherite_helmet",count:1}]}` |
| great effects | `/slop_bosses field place slop_bosses:doom ~ ~4 ~12 30`, then a second time beside it |
| all at once | Two bosses, the 20 armored and the effect |

7. Send the report: in CapFrameX, the captures' average, 1% low and 0.2% low frame rates (a
   screenshot of its comparison view is enough), with your processor, graphics card, resolution,
   and render distance. If a scene stands out, also press F3+L in it, wait for the message that
   profiling stopped, and send the zip from `.minecraft\debug\profiling`.

The 20 zombies stand in for 20 players: they wear the same armor on the same body, but not their
skins or held weapons.
