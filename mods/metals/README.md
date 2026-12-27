# Slop Metals

Each pickaxe opens the next material, with copper and steel as new steps on the way to diamond. New ores of tin and
silver, and the alloys bronze and steel.

For Fabric on Minecraft 1.21.1. The server and every player need it, with Fabric API. The Slop core is included. It needs
none of our other mods. The pictures are placeholders until those of issue #533 are chosen.

How it is built, and what comes next, is in [docs/metals.md](../../docs/metals.md).

## The chain

| Pickaxe | Opens |
|---|---|
| Wood, gold | Stone, coal, Nether quartz, Nether gold |
| Stone | Copper, tin, lapis |
| **Copper** | Iron, also the blocks of raw iron in large veins |
| Iron | Gold, redstone, emerald, silver |
| **Steel** | Diamond |
| Diamond | Ancient debris, obsidian |

Copper before iron and steel before diamond are new; the rest is as in the game. Only the pickaxe counts, and only for
mining: what is found, traded or dropped by a mob can be used at once. An iron pickaxe from a chest mines iron without a copper one.

**Too weak a pickaxe loses nothing.** The ore doesn't break. Sparks and a dull sound show it at the first blow, and a line above the hotbar
names the pickaxe it takes, at most every 10 seconds for the same one. This is so for every ore that needs a stone pickaxe or better,
also where the game would have let it break for nothing.

### What changes for a player

- Iron ore, deepslate iron ore and blocks of raw iron no longer give anything to a stone pickaxe.
- Diamond ore and deepslate diamond ore no longer give anything to an iron pickaxe.
- Copper, iron, gold, redstone, lapis, emerald, diamond, tin and silver ore, ancient debris and the blocks of raw copper and raw iron can't be
  broken with a tool that is too weak, or with a bare hand. To clear one away, take the right pickaxe, a piston or TNT.
- **Nothing else.** Iron blocks, hoppers, lanterns, obsidian, diamond blocks and all others break and drop as they always did.
- Creative players break everything. Explosions and pistons treat ores as they always did, so TNT still gets iron without a copper
  pickaxe.

## The metals

| Metal | From | For |
|---|---|---|
| Copper | The game's | Pickaxe, axe, shovel and hoe |
| Tin | Ore, everywhere in the Overworld from y 0 to 112, most around 56 | Bronze |
| Bronze | 3 copper and 1 tin ingot make 4 blends, then a furnace | Workshops, with a later update |
| Silver | Ore, only below cold mountains, from y -56 to 40, most around -8 | Magic, with a later update |
| Steel | 1 iron ingot and 2 coal or charcoal make a blend, then a furnace | Pickaxe, axe, shovel and hoe |

All of them have ingots, nuggets and blocks, tin and silver also raw metal and its blocks. Cold mountains are groves, snowy slopes, frozen and
jagged peaks and the windswept hills, gravelly hills and forests.

| Tools | Durability | Speed | Enchantability | Blow |
|---|---|---|---|---|
| Stone | 131 | 4 | 5 | |
| **Copper** | 190 | 5 | 13 | as stone |
| Iron | 250 | 6 | 14 | |
| **Steel** | 700 | 7 | 12 | as iron |
| Diamond | 1561 | 8 | 10 | |

## New land only

Tin and silver appear in land that is made after the mod was added. **An old world has them only where nobody has been yet.** Copper, iron and
coal are everywhere, so nobody needs new land to reach diamonds. The game's own ores stay as they are.

@@MEASURED@@

## Settings

`config/slop_metals.json`, read again by `/slop reload`.

| Setting | Default | What it does |
|---|---|---|
| `pickaxe_gates` | `true` | Whether each pickaxe opens the next material. Off, every tool mines what it does in the game, and too weak a pickaxe breaks an ore for nothing again |

## Data packs

**A metal** is a file `data/<pack>/slop_metals/metal/<name>.json`, read when the world starts:

```json
{
  "level": 3,
  "ores": "#slop_metals:ores/iron",
  "pickaxe": "minecraft:iron_pickaxe",
  "tools": ["#minecraft:incorrect_for_iron_tool"]
}
```

`level` is its step, and its ores need a pickaxe of the level below. The others may be left out: `ores` is a block tag, `pickaxe` the one that
players are told to get, and `tools` the tags that say what its tools can't mine, by which they are recognized. The game's and our metals have the levels wood 0,
stone 1, copper and tin 2, iron 3, steel and silver 4, diamond 5 and netherite 6. A file with a mistake is left out, and the log names it.

**Tags** are read again by `/reload`:

| Tag | What it does |
|---|---|
| Blocks `<pack>:needs/<metal>` | Moves single blocks: `slop_metals:needs/copper` with gold ore in it lets a copper pickaxe mine gold |
| Items `<pack>:pickaxes/<metal>` | Counts a tool of another mod as one of this metal |
| Blocks `slop_metals:ores/copper`, `ores/iron` | What these are mined from, raw blocks included |
| Blocks and items `c:ores/tin`, `c:ores/silver` | The same for tin and silver, for all mods |
| Biomes `slop_metals:has_ore/tin`, `has_ore/silver` | Where new land has them |

**Other mods fit in by themselves.** Their pickaxes have the level that the game's tags give them, and one that can do what a diamond pickaxe can counts
as diamond. Their ores in `c:ores` keep the level of the game's `needs_…_tool` tags and don't break under too weak a tool either. Other tools and
ores are left alone. Recipes take the common tags, such as `c:ingots/tin`.

## Measuring the ores

```sh
./gradlew :mods:metals:runOreCounts              # a new world with our ores
./gradlew :mods:metals:runOreCounts -Pwithout    # the same land without the mod
```

The table is in `mods/metals/build/run/counts`. `-Pkeep` goes on in the world of the run before.
