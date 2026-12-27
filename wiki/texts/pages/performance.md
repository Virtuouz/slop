title: Performance
state: work
label: area:performance

What the mods cost, as far as it was measured. A server has 50 ms for each tick. If it needs longer, the game slows down.

### How far to trust this
- **The machine:** one development computer that can do 16 things at once, and that built other things meanwhile. Times are rough: the same work took 30 to 50% more or less from run to run.
- **The players:** simulated ones. They move, fight, roll and block, but they don't draw anything and have no real network.
- **Not measured:** the mods on a quiet server, on a slow one, or how smoothly a player's game runs on a real graphics card.

### A server with 30 players in a fight
100 special mobs, two Netherite bosses, a test boss with followers, a force field and an arena that is cleared again and again. The middle of five runs, on 25 December 2026:

| | Usual tick | One in 20 is longer than | One in 100 |
|---|---|---|---|
| The whole server | 25 ms | 44 ms | 59 ms |

These are without the test's own work. About 9 of the 25 ms were the Slop mods, and the rest was the game itself. With 10 players in the fight the usual tick was 14 ms, and with 10 players alone 7 ms.

Clearing arenas and the warnings of attacks have been made cheaper since, see below. The whole table hasn't been measured again. [The full report](https://github.com/Virtuouz/slop/issues/216)

### Fewer messages to players
The warnings of attacks used to be sent dot by dot. Now each player gets one message a tick, and their own game draws the dots. This much was sent to each player every second, after compression:

{{bars KB | 10 players fighting: 187 68 | 30 players fighting: 327 84 | 30 players, most traveling: 198 61}}

One run before and one after. Amounts hardly depend on how busy the machine is. [How it was measured](https://github.com/Virtuouz/slop/pull/270)

### Clearing an arena
The mobs around are now told once a tick what has changed, and not once for each block. In the same time 60 to 82 resets were finished instead of 41 to 42, in two runs each. [How it was measured](https://github.com/Virtuouz/slop/pull/267)

### Remembering blocks players placed
[Slop Core](/mods/core/) keeps a mark until the block is gone. It checks changes as they happen. A chunk with no marks has no record.

In one test on a busy computer, setting, reading and clearing 64 marks each tick took 0.009 ms at the median over 100 ticks. The 95th percentile was 0.028 ms. This measures the record alone, leaving out the work the game does to change a block.

A single floor used 512 bytes for the marks and added 57 bytes to the compressed chunk. With 16 sections marked, the marks used 8,192 bytes in memory. They added 160 bytes to the compressed chunk when every block was marked and 8,502 bytes when a random half was marked. These sizes leave out the map that holds the marks and the padding in region files.

### Searching for a place
The game's `/locate` stops the whole server until it has an answer. `/slop_poi locate` searches beside it. This is how long the server stood still for one search, the median of five spots in the first of two runs:

{{bars ms, /locate, /slop_poi locate | On the surface: 222 0.7 | Underground: 166 0.7}}

In the second run it was 297 and 212 ms against 1.0 and 0.8. The answer itself takes about as long either way. [How it was measured](https://github.com/Virtuouz/slop/pull/265)

A place that only stands in a rare biome used to take minutes to find, because the land was looked at before the biome. One search for a tower that stands only in deserts took 75 seconds, and now takes 5. If `/locate` needs more than 5 seconds for one of our places, it now stops and names `/slop_poi locate`. [How it was measured](https://github.com/Virtuouz/slop/issues/297)

### Drawing the mobs
60 mobs at once, drawn **without a graphics card**, so only the differences say something:

| | The usual mobs | With our models |
|---|---|---|
| 60 spiders, all close | 10.9 ms a picture | 30.9 ms |
| 60 spiders, near and far | 10.2 ms | 19.1 ms |
| A natural mix, all close | 10.3 ms | 14.7 ms |

If your computer is slow, lower `look_distance` and `detail_distance` in [your own settings](/settings/mob-affixes-client/). [How it was measured](https://github.com/Virtuouz/slop/pull/94)

### Measure your own server
`/slop perf start`, play for a while, then `/slop perf report`. It shows the ticks and what each mod costs. [Commands](/commands/#slop)
