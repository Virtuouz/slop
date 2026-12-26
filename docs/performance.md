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
checks, and fight, roll and block with Slop Combat's messages, holding rolled tier 4 and 5 weapons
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
