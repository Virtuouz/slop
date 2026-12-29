# Slop Metals

Each pickaxe opens the next material, with copper and steel as new steps on the way to diamond. New ores of tin and
silver, and the alloys bronze and steel.

For Fabric on Minecraft 1.21.1. The server and every player need it, with Fabric API. The Slop core is included. It needs
none of our other mods.

How it is built, and what comes next, is in [docs/metals.md](../../docs/metals.md).

## Finding the way

Make a wooden pickaxe and open **Advancements** (L by default). On the Slop Metals tab, hover over the next step
for where to dig, what to build and why. The hints describe the default settings. Finding a later tool earns
its own step without requiring the earlier ones. The iron pickaxe is optional on the way to steel.

- Hover over a recipe in a furnace book for its furnace and cooking time. A blast furnace recipe also works in the Nether-fired furnace.
- At an anvil, put in the ingredients and hover over a shape to see the minimum anvil, number of blows and heat hint. Slop Weapons supplies shapes.
- The [cost table](../../docs/metals.md#from-a-new-world-to-a-diamond-pickaxe) gives ore and fuel budgets and rough time estimates.

## The chain

| Pickaxe | Opens |
|---|---|
| Wood, gold | Stone, coal, Nether quartz, Nether gold |
| Stone | Copper, tin, lapis |
| **Copper** | Iron, also the blocks of raw iron in large veins |
| Iron | Gold, redstone, emerald, silver |
| **Steel** | Diamond, cobalt, bloodiron |
| Diamond, cobalt, bloodiron | Ancient debris, obsidian |

Copper before iron and steel before diamond are new; the rest is as in the game. Only the pickaxe counts, and only for
mining: what is found, traded or dropped by a mob can be used at once. An iron pickaxe from a chest mines iron without a copper one.

**Too weak a pickaxe loses nothing.** The ore doesn't break. Sparks and a dull sound show it at the first blow, and a line above the hotbar
names the pickaxe it takes, at most every 10 seconds for the same one. This is so for every ore that needs a stone pickaxe or better,
also where the game would have let it break for nothing.

### What changes for a player

- Iron ore, deepslate iron ore and blocks of raw iron no longer give anything to a stone pickaxe.
- Diamond ore and deepslate diamond ore no longer give anything to an iron pickaxe.
- Copper, iron, gold, redstone, lapis, emerald, diamond, tin, silver, cobalt and bloodiron ore, ancient debris and the blocks of raw copper and raw iron can't be
  broken with a tool that is too weak, or with a bare hand. To clear one away, take the right pickaxe, a piston or TNT.
- **Nothing else.** Iron blocks, hoppers, lanterns, obsidian, diamond blocks and all others break and drop as they always did.
- Creative players break everything. Explosions and pistons treat ores as they always did, so TNT still gets iron without a copper
  pickaxe.

## The metals

| Metal | From | For |
|---|---|---|
| Copper | The game's | Pickaxe, axe, shovel and hoe |
| Tin | Ore, everywhere in the Overworld from y 0 to 112, most around 56 | Bronze |
| Bronze | 3 copper and 1 tin ingot make 4 blends, then a blast furnace | Workshops: [in place of iron](#in-old-recipes) |
| Silver | Ore, only below cold mountains, and at most a chunk beside them, from y -56 to 40, most around -8 | [Clocks and powered rails](#in-old-recipes), magic with a later update |
| Steel | 1 iron ingot and 2 coal or charcoal make a blend, then a blast furnace | Pickaxe, axe, shovel and hoe |
| **Cobalt** | Ore, high in frozen mountains, from y 96 up | As good as diamond, for the [quick](#cobalt-and-bloodiron) |
| **Bloodiron** | Ore, deep on the shores of lava, around y -56 | As good as diamond, for the [reckless](#cobalt-and-bloodiron) |
| **Wraithsteel** | 4 netherite scrap, 3 cobalt ingots and a ghast tear make one ingot | [Upgrades](#wraithsteel-and-wrathsteel) of cobalt, as good as netherite |
| **Wrathsteel** | 4 netherite scrap, 3 bloodiron ingots and a blaze rod make one ingot | [Upgrades](#wraithsteel-and-wrathsteel) of bloodiron, as good as netherite |

All of them have ingots, nuggets and blocks, and those with an ore also raw metal and its blocks. Frozen mountains are groves, snowy slopes, frozen and jagged peaks. Cold mountains are groves, snowy slopes, frozen and
jagged peaks, and the windswept hills, gravelly hills and forests.

| Tools | Durability | Speed | Enchantability | Blow |
|---|---|---|---|---|
| Stone | 131 | 4 | 5 | |
| **Copper** | 190 | 5 | 13 | as stone |
| Iron | 250 | 6 | 14 | |
| **Steel** | 700 | 7 | 12 | as iron |
| Diamond | 1561 | 8 | 10 | |
| **Cobalt** | 1250 | 9 | 10 | as diamond, with its trait |
| **Bloodiron** | 1400 | 7.5 | 16 | as diamond, with its trait |
| Netherite | 2031 | 9 | 15 | |
| **Wraithsteel** | 1800 | 10 | 11 | as netherite, with its trait |
| **Wrathsteel** | 2000 | 8.5 | 17 | as netherite, with its trait |

Cobalt digs quicker and wears out sooner, bloodiron digs slower and takes better enchantments. Over its whole life neither digs
as much as diamond.

## Cobalt and bloodiron

Both stand beside diamond: a steel pickaxe, a blast furnace, a steel anvil for blades, and a steel ingot in each tool and piece of armor.

| | Weapons and tools | Each piece of armor |
|---|---|---|
| **Cobalt** | The first hit within 2 seconds of a roll deals 40% more damage, all others 10% less | Rolls cost 5% less stamina, and you take 1.25% more damage |
| **Bloodiron** | The first hit deals 10% less damage, and each in a row a little more, up to 25% more from the ninth on. Being hit or 5 seconds without a hit ends the row | The same up to 2% more damage, and you take 0.75% more |

- Of a weapon the blade counts two thirds and the handle one. A sweep through a crowd is one hit.
- **Either length of bow follows the same rules.** What an arrow does is settled as you let go. A volley of several arrows is one hit, the arrow has
  to come from the bow in your main hand, and it counts only while you still hold that bow.
- Without Slop Combat there are no rolls: a cobalt weapon then deals 30% more after 3 seconds without a hit, and its armor does nothing special.
- With [Slop Weapons](../weapons/README.md) there are four blades and both lengths of bow of each, with [Slop Armor](../armor/README.md) plate, mail and
  wrap: mail takes iron chains beside the metal, wrap takes leather.
- **Trims** of both can be made on any armor. In Slop Armor cobalt helps for 10 seconds after a roll, bloodiron at half health or less.
- Chests, mobs and bosses give such weapons and armor where they give those of diamond.
- An ore on a shore may drop into the lava when you mine it. Cover the lava first.

## Wraithsteel and wrathsteel

Gear upgrades need Slop Core 0.73.0.

Both stand beside netherite. Like netherite gear theirs is never made fresh: a smithing table with the game's **netherite upgrade template** and one ingot turns
cobalt into wraithsteel, bloodiron into wrathsteel, and diamond into netherite. **No metal changes into another line.**

| | Weapons and tools | Each piece of armor |
|---|---|---|
| **Wraithsteel** | A second roll can follow the first at once. All hits deal 8% less damage | All four pieces together give the second roll. You take 2.5% more damage |
| **Wrathsteel** | The first hit deals 10% less damage, and each in a row more, up to 40% more after 14. You take up to 20% more damage as the row grows. Being hit or 6 seconds without a hit ends it | The same up to 3% more damage, and up to 2% more taken |

- **An upgrade changes nothing but the metal.** The blade, how good the find was, rarity, effects, gems, enchantments, name and wear stay. A handle of the same metal
  changes with it, any other stays.
- The second roll costs stamina like the first and protects half as long, and afterwards you can't roll for twice as long. Whoever rolls much too early is still hit.
- Without Slop Combat a wraithsteel weapon deals 30% more after 3 seconds without a hit and 10% less otherwise, and its armor does nothing special.
- They don't burn in lava. Trims of them help like those of cobalt and bloodiron.

## Furnaces

| Furnace | Melts |
|---|---|
| Furnace | Copper, tin, iron, gold |
| **Blast furnace** | The same twice as fast, and as the first one **bronze, silver, steel, cobalt and bloodiron** |
| **Nether-fired furnace** | All a blast furnace does, and as the only one **ancient debris** |

- **Steel** melts for 40 seconds an ingot, which takes a whole coal. Everything else is as fast as in the game.
- **The Nether-fired furnace** is a blast furnace with five steel ingots around it and three Nether bricks (the blocks) below. Debris
  takes 10 seconds. It burns any fuel, and a **blaze rod** lasts four minutes in it, for 24 pieces of debris.
- **A furnace that isn't hot enough says so** in its screen, and which one is. What lies in it stays there and no fuel is lost.
- Hoppers, comparators and the recipe book work as with every furnace.
- What was smelted before, found or traded stays as it is. Debris that lies in a furnace when the mod is added just waits.

## In old recipes

The game's recipes stay. Next to them:

| Metal | In place of | Makes |
|---|---|---|
| Bronze or steel, also mixed | Iron | Buckets, cauldrons, hoppers, pistons, crafters, stonecutters, smithing tables, rails, activator and detector rails, minecarts, iron bars, doors and trapdoors, tripwire hooks, heavy pressure plates, chains, lanterns, shears, compasses, shields, crossbows, the weapon and armor workbenches |
| Steel | Iron | Flint and steel |
| Silver | Gold | Clocks, powered rails, light pressure plates |

Bronze and steel cost more, so where a recipe makes several things they make half again as many: 24 rails for 16.

Nothing made this way turns into a metal again. Tools, armor, blocks of iron and gold, anvils, the blast furnace, gold food and netherite
have no such recipe, and piglins barter for gold alone. [Why](../../docs/metals.md#the-new-metals-in-old-recipes).

## Anvils

| Anvil | Shapes | Made of |
|---|---|---|
| Anvil | Copper, iron, bronze, silver, steel | As in the game |
| **Steel anvil** | Diamond, cobalt and bloodiron as well | An anvil and 6 steel ingots |
| **Netherite anvil** | Every metal | A steel anvil, 3 netherite ingots and 3 steel ingots |

Lay metal in the anvil's slots, in any order. Beside its screen stands what it can become; what this anvil can't shape says which one can.
Choose a shape, and the hot metal lies on the anvil.

- **Strike with the attack or the use key when the glow has run to the middle.** Three to five blows finish it, two to four seconds in all.
- **A miss costs a beat and nothing else.** The metal, and what comes out, are always the same. After three misses in a row the next blow
  counts anyway, and `hammer_by_itself` in your own settings lets the blows fall by themselves.
- **It takes a fire nearby:** a lit furnace of any kind, a campfire, fire or lava, up to three blocks beside the anvil and two above or below.
- Others see the metal, the hammer and the sparks. One anvil has room for one piece, and nobody else can strike it or take it.
- If you walk away, leave the game, die or lose the anvil, you get back what you paid, or it lies there. With a full inventory the
  piece lies on the anvil, and only you can pick it up.
- Steel and netherite anvils never wear. Repairing, renaming and all else the game's anvil does works on all three.

[Slop Weapons](../weapons/README.md#blades) has the blades and heads to shape. This mod alone has none.

**Diamond gear takes a steel ingot:** the game's diamond sword and tools have one in the place of a stick, and each piece of diamond armor
one beside its diamonds. Netherite gear, [wraithsteel and wrathsteel](#wraithsteel-and-wrathsteel) are upgrades at the smithing table, with ingots whose debris only
the Nether-fired furnace melts. What you find or trade for skips all of it.

## New land only

Our ores appear in land that is made after the mod was added. **An old world has them only where nobody has been yet.** Copper, iron and
coal are everywhere, so nobody needs new land to reach diamonds. The game's own ores stay as they are.

Measured on seed 532, ores in a chunk on average over squares of 256 chunks:

| Land | Tin | Silver | Copper | Iron | Gold |
|---|---|---|---|---|---|
| Plains and forest | 28.9 | 0 | 101.7 | 79.6 | 27.0 |
| Cold ocean | 17.8 | 0 | 67.5 | 82.8 | 25.9 |
| Cold mountains (197 of 256 chunks) | 43.4 | 30.7 | 120.4 | 115.2 | 25.4 |

On the same seed without the mod, each of the game's ores has as many blocks, give or take 0.3%, and most of them in exactly the same places:
where veins of two chunks meet, one of ours may already be there. A chunk took 60, 58 and 76 ms with the mod, and 60 to 65, 57 to 58 and
76 to 77 ms in two runs without, so the difference is smaller than what can be measured this way.

## Settings

`config/slop_metals.json`, read again by `/slop reload`.

| Setting | Default | What it does |
|---|---|---|
| `pickaxe_gates` | `true` | Whether each pickaxe opens the next material. Off, every tool mines what it does in the game, and too weak a pickaxe breaks an ore for nothing again |
| `heat_gates` | `true` | Whether bronze, silver, steel and debris need their furnace. Off, all of it melts in a furnace and a blast furnace as in the game. Needs `/reload` or a restart as well |
| `steel_melting_seconds` | `40` | How long an ingot of steel melts, from 1 to 1638. 5 is as fast as iron. Needs `/reload` or a restart as well. Without `heat_gates` it doesn't count |
| `nether_fuel_seconds` | `240` | How long a blaze rod burns in a Nether-fired furnace, from 1 to 1638 |
| `anvil_gates` | `true` | Require a strong enough anvil and steel in the game's diamond gear. Recipe changes need `/reload` or a restart as well |
| `anvil_needs_heat` | `true` | Require fire near the anvil for shaping |
| `metal_recipes` | `true` | Whether there are recipes of bronze, steel and silver for the game's things. Needs `/reload` or a restart as well |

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
stone 1, copper and tin 2, iron 3, steel and silver 4, diamond, cobalt and bloodiron 5, and netherite, wraithsteel and wrathsteel 6. A file with a mistake is left out, and the log names it.

**Tags** are read again by `/reload`:

| Tag | What it does |
|---|---|
| Blocks `<pack>:needs/<metal>` | Moves single blocks: `slop_metals:needs/copper` with gold ore in it lets a copper pickaxe mine gold |
| Items `<pack>:pickaxes/<metal>` | Counts a tool of another mod as one of this metal |
| Blocks `slop_metals:ores/copper`, `ores/iron` | What these are mined from, raw blocks included |
| Blocks and items `c:ores/tin`, `c:ores/silver` | The same for tin and silver, for all mods |
| Biomes `slop_metals:has_ore/tin`, `has_ore/silver` | Where new land has them |

Items in `slop_metals:nether_fuels` are the long-lasting fuel of the Nether-fired furnace, at first the blaze rod.

**Which furnace melts what** is decided by recipes alone. One of the type `slop_metals:nether_firing` is for the Nether-fired furnace and has the
fields of the game's `minecraft:blasting`. A recipe that should only count with or without the gates has the load condition
`slop_metals:heat_gates`. Furnaces of other mods that use the game's recipes obey the gates too. What happens with others is
[in the docs](../../docs/metals.md#furnaces-of-other-mods).

**A shape** is a recipe of the type `slop_metals:shaping`:

```json
{
  "type": "slop_metals:shaping",
  "metal": "slop_metals:diamond",
  "ingredients": [
    { "ingredient": { "tag": "c:ingots/steel" }, "count": 2 },
    { "ingredient": { "tag": "c:gems/diamond" }, "count": 2 }
  ],
  "blows": 4,
  "result": { "id": "slop_weapons:blade" }
}
```

`metal` is the one whose level says which anvil it takes, up to 4 for the game's, 6 for steel and all for netherite. There are one or two
`ingredients`, and 1 to 5 `blows` (4 if left out). Blocks in `slop_metals:anvils/steel` and `anvils/netherite` count as these anvils, all
others in `minecraft:anvil` as the game's. `slop_metals:anvil_heat` lists what heats, if it is lit. A recipe with the load
condition `slop_metals:anvil_gates` only counts with the setting of that name.

**Other mods fit in by themselves.** Their pickaxes have the level that the game's tags give them, and one that can do what a diamond pickaxe can counts
as diamond. Their ores in `c:ores` keep the level of the game's `needs_…_tool` tags and don't break under too weak a tool either. Other tools and
ores are left alone. Recipes take the common tags, such as `c:ingots/tin`.

## Pictures

All of them are drawn by `node mods/metals/art/draw.mjs`, with `armor` behind it also the armor. Each thing is changed in one place:

| What | Where, in `mods/metals/art` |
|---|---|
| The colors of a metal, and which line it belongs to | `metals.mjs` |
| Blocks, and the metal inside of an ore | `relief.mjs` |
| Where an ore lies in its rock, and in which rock | `ores.mjs` |
| Raw metal, ingots, nuggets, blends | `items.mjs` |
| Tools and swords | `tools.mjs`, `swords.mjs` |
| Trims | their eight shades follow each metal’s colors in `metals.mjs`, using the red veins for wrathsteel |
| Furnace, anvils, the furnace's screen | `workshops.mjs`, `screen.mjs` |
| Smithing hammer, sparks (placeholders) | `smithy.mjs` |
| Armor: surfaces, the three cuts, Legendary plate | `matter.mjs`, `cuts.mjs`, `armor.mjs` |

**An ore is only what lies in the rock.** The rock below it is the game's own block, or a resource pack's. The model's second cube shows the ore with
the tint index 1, and the mod lets its half-transparent pixels shine through. Each ore has three variants.

**Not in the game yet, but drawn:** Skyiron, eclipse ore and Riftsteel, with ores, items, blocks and tools, the rock
of craters, and armor of these metals. Its shells are Common in all three cuts, and Legendary plate of the last three metals. The
models wait under the names that the items will have.

## Measuring the ores

```sh
./gradlew :mods:metals:runOreCounts              # a new world with our ores
./gradlew :mods:metals:runOreCounts -Pwithout    # the same land without the mod
```

The table is in `mods/metals/build/run/counts`. `-Pkeep` goes on in the world of the run before.
