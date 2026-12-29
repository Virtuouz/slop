# Slop Metals: the base

The plan is in issue #531. This says how the mod is built, so that the next steps know where they belong.
What it does for players is in [its README](../mods/metals/README.md).

## Three things, kept apart

| | Where | Changed by |
|---|---|---|
| Items and blocks | Code, as the game needs them before it reads any data | A mod |
| What a metal is, and the chain | `data/<pack>/slop_metals/metal/<name>.json` | A data pack |
| Which blocks and tools belong to it | Tags | A data pack |

Nothing outside of this mod needs its classes. Other mods meet it through data and the common tags
(`c:ores/tin`, `c:ingots/steel` and so on). It needs no change to the core.

## A metal

```json
{
  "level": 3,
  "ores": "#slop_metals:ores/iron",
  "pickaxe": "minecraft:iron_pickaxe",
  "tools": ["#minecraft:incorrect_for_iron_tool"]
}
```

| Field | Needed | Meaning |
|---|---|---|
| `level` | yes | Its step in the chain. Its tools have this level, and its ores need a pickaxe of the level **below** |
| `ores` | no | A block tag: what it is mined from. An alloy has none |
| `pickaxe` | no | The pickaxe the message names if this level is needed. If several metals share a level, one of them has it |
| `tools` | no | How its tools are recognized: the block tags that say what they can't mine |

One number is enough for the rule "each pickaxe opens the next material":

| Level | Pickaxe | Its ores need |
|---|---|---|
| 0 | Wood, gold | |
| 1 | Stone | wood |
| 2 | Copper; tin has the same level but no pickaxe | stone |
| 3 | Iron | copper |
| 4 | Steel; silver has the same level but no pickaxe | iron |
| 5 | Diamond, cobalt, bloodiron | steel |
| 6 | Netherite, wraithsteel, wrathsteel | diamond level |
| 7 | Later riftsteel, skyiron and eclipse ore | netherite |

Wood and stone have files too, as the chain begins with them. Bronze has none yet: it has neither ore nor
pickaxe, so there would be nothing to say. Where a metal melts isn't in here either, see [Heat](#heat). A file with a mistake is left out, and the log names it. Files are
read when the world starts, tags also by `/reload`.

## How the chain meets the game's rules

**The game's tags stay as they are.** Moving iron ore into another `needs_…_tool`, or adding to
`incorrect_for_…_tool`, would be the obvious way, but

- it couldn't be switched off in a running world,
- iron blocks, hoppers and obsidian share those tags,
- a mod that brings its own `incorrect_for_…` tag would go around it.

So the chain is a second question after the game's own. A tool is right for a block if the game says so **and** its
level is high enough. It is asked in `ItemStack.isCorrectToolForDrops`, so machines and displays of other mods get the
same answer.

**What a block needs,** the first that applies:

1. The tag `<pack>:needs/<metal>`, for example `slop_metals:needs/copper`: a pickaxe of that metal is enough, and needed. It is
   empty and there for packs that move single blocks, up or down. In several, the lowest counts.
2. It is in the `ores` of a metal: the level below.
3. It is in `c:ores`, and the game says `needs_stone_tool` (1), `needs_iron_tool` (3) or `needs_diamond_tool` (5).
4. Otherwise the chain has nothing to do with it.

**What level a tool has,** the first that applies:

1. The item tag `<pack>:pickaxes/<metal>`, for tools of other mods that the game's tags can't tell apart.
2. The tag in its `tool` component that says what it can't mine, if a metal lists it under `tools`.
3. What it could mine in the plain game: obsidian is level 5, a gold block 3, a lapis block 1, else 0.

So a foreign tool gets the level the game gives it. A foreign "steel" on the game's iron level counts as iron until a
pack puts it into `pickaxes/steel`.

**A tool that is too weak** gets no progress on the block (`BlockState.getDestroyProgress` is 0) as long as the block is one of
those above. It is the same on both sides, as metals, tags and the setting are sent to the player's game, so no cracks appear.
The server alone decides whether a block breaks.

## The other pickaxe steps

| Ore | Needs | Why |
|---|---|---|
| Gold, redstone, emerald | iron, as before | None of them lets a player skip a step |
| Lapis | stone, as before | The same. Enchanting waits for diamonds anyway |
| Coal, quartz, Nether gold | any, as before | Coal is needed for steel, so it may never be gated |

**One pickaxe can be left out.** Steel has no ore, so whoever has iron ingots can make its pickaxe without one of iron. That follows from the plan,
as an alloy has nothing to mine.

**Nobody can get stuck.** Each pickaxe of the chain is made from what the ones before it mine, and a test walks that way with the
real recipes. In a world without ores the chain has nothing to say, as only mining is gated: iron comes from golems there, copper from
drowned, coal as charcoal, and steel from both.

## Heat

**The furnace a metal needs is the kind of recipe it has,** and nothing else. A recipe for the blast furnace alone means that
an ordinary one isn't hot enough. No rule asks at run time, so hoppers, recipe books, recipe displays and automation are
right by themselves, and there is no field in the metal's file that could say something else.

| Furnace | Kind of recipe | Melts |
|---|---|---|
| Furnace | `minecraft:smelting` | Copper, tin, iron, gold, and all that isn't metal |
| Blast furnace | `minecraft:blasting` | Those metals in half the time. **Only here and hotter:** bronze, silver, steel |
| Nether-fired furnace | `slop_metals:nether_firing` | All a blast furnace does, as fast. **Only here:** ancient debris, which netherite, wraithsteel and wrathsteel are made of |

**The switch** `heat_gates` chooses which recipe files count, by the load condition `slop_metals:heat_gates`:

- The `smelting` recipes of silver and the two blends are only there without the gates.
- The game's two recipes for ancient debris are written anew under their own names, and only there without the gates. A pack
  can't switch off a file of the game in any other way.
- So it takes effect when recipes are read: at the start and by `/reload`, not by `/slop reload` alone.

**Steel takes its time.** Its recipe is a `slop_metals:steel_blasting`, an ordinary one for blast furnaces whose time comes from the
setting `steel_melting_seconds`. Without the gates the time in its file counts. A longer melt also takes more
fuel, so one number is the whole price. See [the measured way to steel](#from-iron-to-steel).

**The screen says it.** If what lies in a furnace has no recipe there but one for a hotter furnace, the screen names that. The player's
game finds it out from the recipes that the server sent, so nothing is sent for it. A smoker counts as as hot as a furnace. The text is
drawn by the game's `AbstractFurnaceScreen`.

**The Nether-fired furnace** is the game's own furnace with another block, so saving, hoppers, comparators and experience are the game's
code. It only asks for two kinds of recipes instead of one, its own first. Fuel burns as long as in a blast furnace, and what is in
`slop_metals:nether_fuels` for `nether_fuel_seconds`, even if it burns nowhere else. The game knows a fixed number of recipe book kinds, so
the book shares its open and filter buttons with the blast furnace's. Its own recipes show only in it.

### Furnaces of other mods

| Such a furnace | What happens |
|---|---|
| Uses `smelting` or `blasting` | It obeys the gates, as the recipes aren't there. Its screen says what is missing if it is built on the game's `AbstractFurnaceScreen` and its menu on `AbstractFurnaceMenu`, else it just does nothing |
| Uses `blasting`, but is meant to be hotter | It doesn't melt debris, until a pack gives it a recipe |
| Has a kind of recipe of its own | It melts what its own recipes say, debris too if they do. Nothing of ours touches it, and its screen says nothing |
| Its mod or a pack has another recipe for debris in the game's furnaces | That counts, and is a way around the gate. A pack can take the recipe away |

Whatever smelts by the game's recipes without a furnace, such as the armor trim that smelts what is mined, obeys them as well: it leaves
silver and debris raw.

### From iron to steel

The owner's wish: whoever skips the iron pickaxe may do so, but the furnace should slow them down. Measured by the test `steelTakesItsTime`, which
lets real furnaces work, one at a time:

| Step | Material | In the furnace |
|---|---|---|
| Iron pickaxe, to compare | 3 iron | 30 s |
| Blast furnace | 5 iron, a furnace, 3 smooth stone | 50 s for the iron, 60 s for the stone |
| Steel pickaxe, ingots | 3 iron | 15 s |
| Steel pickaxe, blends | 6 coal for the blends, 3 as fuel | 120 s, **15 s if steel melted like iron** |

With steel like any other ingot the whole way would be 140 s, most of it for the blast furnace, and after that steel would be faster to
get than iron in a furnace. At 40 s an ingot it is 245 s, and each further ingot costs a coal of fuel and 40 s, so a second
blast furnace is worth it. It never takes more than waiting, and mining goes on meanwhile. How long a player digs for the 8 iron and 9 coal wasn't measured.

### From a new world to a diamond pickaxe

**Estimates only.** No play session was timed. These are extra costs per row at default settings, starting empty in an ordinary Overworld. Assume one player who knows the recipes, walks to exposed stone and a cave, brings food, mines without Fortune, finds no gear and makes no spare tools. Use one furnace, then turn it into the blast furnace. Allow the full cooking time without doing other work during it. The minutes include a guess for travel, searching and crafting.

| Step | What to mine or gather | What it pays for | Cooking | Estimated minutes |
|---|---|---|---|---|
| Wood | 4 logs | Table, wooden pickaxe, 12 sticks in three batches, 3 planks left | — | 3–5 |
| Stone | 14 cobblestone, 2 coal | Stone pickaxe, furnace, 3 cobblestone for smooth stone and fuel for the next two rows | — | 4–8 |
| Copper | 1–2 copper ore (2–5 raw each) | 3 copper ingots for a pickaxe | 30 s | 5–10 |
| Blast furnace | 5 iron ore | 5 iron ingots, furnace and 3 stone smelted a second time | 110 s | 8–15 |
| Steel pickaxe | 3 iron ore, 10 coal | 3 iron ingots, 6 coal in blends, 1 fuel for iron and 3 for steel | 135 s | 8–15 |
| First diamond | 1 diamond ore | A loose gem needs no further steel | — | 15–40 |
| Diamond pickaxe | 2 more diamond ore, 1 iron ore, 4 coal | 3 gems, 1 steel (2 coal in the blend, 2 for fuel) and 1 stick | 45 s | 5–20 |

Budget 8 cooks per coal for the ordinary furnace, with the 14 cooks in two batches (copper, 3 stone and 2 smooth stone first, then the last smooth stone and 5 iron). In the blast furnace allow a fresh coal for each new batch, losing unused burn time. Four pickaxes before diamond take two sticks each. Torches, shelter, combat, deaths and detours are outside the budget.

- **Steel pickaxe** in an estimated 28–53 minutes with 1–2 copper ore, 8 iron ore and 12 coal.
- **First diamond** in 43–93 minutes. **Diamond pickaxe** in 48–113 minutes with 9 iron ore, 16 coal and 3 diamond ore in total, plus the same copper.
- An optional iron pickaxe adds 3 iron and two sticks. Neither an anvil (31 iron) nor its steel upgrade (6 more steel) is needed to mine diamonds. Those costs matter for shaped weapons.

A long search for a deep cave or a second vein could dominate the trip. These estimates cannot establish a two-evening pace. Record the first steel pickaxe, diamond and diamond pickaxe separately in fresh survival runs before deciding whether to change costs or ore counts.

## Anvils

**The level of a metal says which anvil it takes.** So its file has no field for that:

| Anvil | Up to level | Recognized by |
|---|---|---|
| The game's | 4 | `minecraft:anvil` |
| Steel | 6 | `slop_metals:anvils/steel` |
| Netherite | any | `slop_metals:anvils/netherite` |

**A shape is a recipe** of the type `slop_metals:shaping`, in whichever mod its result belongs to. Slop Weapons has those of its blades and of the
limbs of its bows, with the load condition that this mod is there, and recipes for the crafting table with the opposite one.

**The limbs of metal bows are shaped like blades,** a pair at a time and for what a straight blade costs, so the anvil's gate holds for them too.
The weapon workbench strings either length with three string and one leather. Limbs of bone and of the arcane materials aren't of the anvil: those bows are crafted whole.

**The gate is asked when somebody shapes,** not when recipes are read, unlike with [heat](#heat): the screen shows what a better anvil could do.
The server asks again before it takes anything. Only the game's diamond gear changes with the recipes, by the load condition
`slop_metals:anvil_gates`. The files of the game's recipes are replaced, and its own versions are there under our names without the gates.

**The menu is the game's own,** so repairing, renaming and what other mods do with anvils stay. A mixin adds one number to it: the anvil's level,
whether it is cold, and whether somebody works on it. The shapes stand beside the screen as ordinary buttons.

**The hot metal is an entity,** `slop_metals:workpiece`, not a block entity: the game's anvil has none, and it may fall. It holds what was
paid until the last blow has landed, and from then on the result, so there is always exactly one of the two.

| What happens | Where it goes |
|---|---|
| Finished, or a minute without a blow | To its smith; on the anvil if there is no room, for them alone |
| The smith walks away, dies, changes worlds, or the anvil is gone | The same, on the entity's next tick |
| The smith leaves the game, or the server stops | Into their inventory before it is saved |
| The chunk unloads | Nothing at that moment: it is saved with what it holds, and gives it back on its first tick after loading |

**The rhythm** is in `Rhythm`: a beat 12 ticks after the last blow has landed and every 12 from there, 3 ticks to either side count. The player's
game swings at once on a click, and the server says whether it was a blow or a miss before the hammer lands. A slow connection is taken off. The
result is the recipe's in every case; nothing about the blows is stored.

**The arms** are body movements of Slop Combat, `hammer_raise`, `hammer_strike` and `hammer_bounce` in `assets/slop_metals/slop_combat/body`. Without that mod
the game's own swing does it. The hammer in the hand is only drawn; the player still holds what they held.

## New land

Tin and silver are ordinary ore features in `data/slop_metals/worldgen`, added to the biomes in the tags
`slop_metals:has_ore/tin` and `has_ore/silver`. They only replace plain stone and deepslate, after
the chunk's own ores are placed. Silver has no `biome` filter: under high mountains lies the deep dark, a biome of its own, and with the
filter there was next to none (0.6 a chunk instead of 30.7).

**Cobalt** (`has_ore/cobalt`) starts at y 96 and does have the filter, so it stays inside its mountains. **Bloodiron** (`has_ore/bloodiron`)
looks for a shore: from a random spot it searches down for deepslate with air above and lava at most two blocks beside it. That is all in the
placed feature, without code. Few columns have such a place, hence 250 tries a chunk. Measured on seed 532 over squares of 256 chunks:

| Land | Cobalt a chunk | Bloodiron a chunk | Bloodiron within 3 blocks of lava |
|---|---|---|---|
| Plains and forest | 0 | 3.4 | 58% |
| Cold ocean | 0 | 2.1 | 51% |
| Cold mountains (197 of 256 chunks) | 9.6 | 3.5 | 64% |

It comes in clusters: where there is no cave with lava there is none, and a lake has several veins. The share counts straight along the
axes only, so it is a little too low. A chunk took 34 to 45 ms with all four ores in that run.

A biome of Slop Biomes gets them if a pack puts it into those tags or into `#minecraft:is_overworld`.

## Traits: a metal that changes how one plays

Slop Core plays them, so weapons, armor and tools of any mod can have one. A metal needs no code: its trait is
`data/<pack>/slop_core/trait/<metal>.json`, and what is made of it names the trait.

```json
{
  "color": "#A3161C",
  "items": ["#my_pack:bloodiron_tools"],
  "weapon": {
    "rule": {
      "charge": { "most": 8, "seconds": 5, "on": ["hit"], "lost": ["hurt"] },
      "dealt": { "always": -0.1, "charged": 0.35 }
    }
  }
}
```

Cobalt and bloodiron are in `mods/metals`. The seven of the plan, as the tests of the core and of combat use them, are in
`core/src/gametest/traits`; those are the tests' own and don't have to follow later changes of the numbers.

**Who has it.** The material files of Slop Weapons and Slop Armor take `"trait": "<pack>:<metal>"`. A blade counts two
thirds, a handle one third, an armor piece a quarter. Tools and other whole items are listed in `items`.
Other mods answer `GearMod.metals`. A named armor set and a broken weapon have none.

| In `weapon` and `armor` | |
|---|---|
| `rule` | What it does with Slop Combat |
| `alone` | What it does without, where there are no rolls and combos. Left out: the same |

| In a rule | |
|---|---|
| `charge` | Builds up by one with each event in `on`, up to `most`, and is forgotten `seconds` after it last grew. `spent` takes one, `lost` all |
| `dealt`, `taken` | A change of the damage: `always`, `charged` (at a full charge, less below it) and `health_lost` (with no health left) |
| `healing`, `roll_cost` | A change of all healing, and of a roll's stamina |
| `more_rolls` | 1 lets a second roll follow at once. Shares add up, and only a whole one counts |
| `store` | Keeps `part` of each light blow back. The event in `on` returns it times `returns`, those in `lost` take it. It holds at most `most` times the hardest blow |
| `shadow` | At the event in `on`, a shadow stays and repeats the last blow after `seconds` with `damage` of it. With a `charge` only when that is full |

Events are `roll`, `hit`, `hurt` (by somebody, not by a fall), `full_combo`, `broken_combo` and `rest` (three seconds without
a hit).

The gain and the price are one line each in the tooltip: `trait.<pack>.<metal>.gain` and `.price` in the language file. Armor may have its
own, `trait.<pack>.<metal>.armor.gain`, with the numbers of one piece, and either may have one for a game without Slop Combat, `.alone.gain`
or `.armor.alone.gain`. An empty text leaves the line out.

Rules that hold for all of them, in code:

- Changes are added, never multiplied, and all together stay within 0.5 to 1.6 for damage dealt, 0.8 to 1.5 for damage taken,
  0.25 to 1.25 for healing and 0.5 to 2 for a roll's stamina.
- One blow through a crowd is one hit, and small blows count by their `HitShare`.
- Another weapon or other armor loses what was built up. Its gains begin after three seconds, and the price of
  what was put away lasts as long. So jumping between weapons gains nothing.
- In a pair each hand strikes with its own metals. Everything else goes by the mean of both.
- What is released and what a shadow strikes are blows like any other for armor, bosses and other players, but set off
  no effect and no trait. A shadow only strikes enemies and whom the player fights anyway.
- Nothing is saved. Death, leaving and lying on the ground end it.
- Players nearby see the state on the weapon or armor. It is sent only when it changes, at most four times a
  second for each player.

**Shots** follow the same rules if they come from a `Volley` (`api.gear`), as those of our bows do. The change is settled as the string is let go and
stays with the arrow. The bow has to be in the main hand. A volley counts as one hit, and only while the same bow is still held; armor counts
every volley. Nothing is stored of a shot and no shadow repeats one, as shots are in no combo. The game's own bows and
crossbows and thrown tridents have no trait and count for none.

### How strong cobalt and bloodiron are

**Computed, not measured:** the mean damage of a hit against a diamond weapon of the same kind, wholly of the metal. #541 measures it in fights.

| Cobalt: a roll before every | Mean | | Bloodiron: hit after every | Mean |
|---|---|---|---|---|
| 3rd hit | 107% | | 15 hits | 114% |
| 4th hit | 102% | | 10 hits | 109% |
| 5th hit | 100% | | 8 hits | 105% |
| 8th hit | 96% | | 5 hits | 99% |
| 12th hit | 94% | | 3 hits | 94% |
| never | 90% | | 1 hit | 90% |

Good hands are about the first three rows, careless ones the last three. What the table leaves out:

- Rolling only for the damage doesn't pay: a sword hits about every 13 ticks and a roll takes 8, so a roll before every third hit makes
  less damage in the same time than diamond.
- Every pause of 5 seconds ends bloodiron's row, as when a boss flies.
- Four pieces of cobalt make rolls 20% cheaper for 5% more damage taken. Four of bloodiron add up to 8% damage for 3% more taken.
- The numbers are the same for a bow, which gets fewer hits into 5 seconds.

### How strong wraithsteel and wrathsteel are

**Computed, not measured,** against a netherite weapon of the same kind, wholly of the metal. Wraithsteel deals 92% whatever happens; what it
gives for that is the second roll. Wrathsteel, by how long its rows are:

| Hit after every | Mean damage dealt | Mean damage taken |
|---|---|---|
| 1 hit | 90% | 100% |
| 5 hits | 97% | 103% |
| 8 hits | 103% | 105% |
| 15 hits | 115% | 110% |
| 20 hits | 121% | 113% |
| 30 hits | 128% | 115% |

- A full row takes 14 hits, about 9 seconds with a sword, and any 6 seconds without a hit end it. The hit that ends a row is the one that counts most: 20% more.
- Four pieces of wrathsteel armor add up to 12% damage and 8% more taken. With the weapon that is 52% over its start and 28% more taken.
- Four pieces of wraithsteel armor give the second roll to any weapon, for 10% more damage taken.

**The second roll and bosses.** It can only follow the first, never a third. It protects for 3 ticks, not 6, and afterwards the rest is twice as long. Of the 16 ticks
of both rolls 9 are safe, with a gap in between. `SecondRollGameTest` holds that against the moves of Aveline's first two stages, all but `anchor`, which goes past somebody who stands still: who rolls 5 ticks before the
blow is safe, who rolls 12, 14 or 16 ticks before it and again at once is hit.

## Upgrades: three lines

| Diamond level | Netherite level | The ingot, beside 4 netherite scrap |
|---|---|---|
| Diamond | Netherite | 4 gold ingots, as in the game |
| Cobalt | Wraithsteel | 3 cobalt ingots, a ghast tear |
| Bloodiron | Wrathsteel | 3 bloodiron ingots, a blaze rod |

**Everything of netherite level is an upgrade,** at the smithing table with the game's netherite upgrade template and one ingot. No anvil, crafting table or workbench makes such a
blade, bow or piece of armor. Handles are the exception: the weapon workbench makes them of any metal.

**A line is nothing but its recipes.** Each names the one material it takes, so there is no field for a line in a metal's file, and nothing crosses over as long as no recipe does.

- Tools and swords of the game's kind are items of their own. Their recipes are the game's `minecraft:smithing_transform`.
- Weapons and shells keep their metal in their data. Theirs are `slop_weapons:material_upgrade` and `slop_armor:material_upgrade`:

```json
{
  "type": "slop_weapons:material_upgrade",
  "template": { "item": "minecraft:netherite_upgrade_smithing_template" },
  "addition": { "tag": "c:ingots/wraithsteel" },
  "from": "slop_metals:cobalt",
  "to": "slop_metals:wraithsteel"
}
```

Each mod makes the change itself (`GearMod.material` and `withMaterial`, with a type of its own from `Gear.registerUpgrades`), so blade, base, rarity, effects, gems, enchantments, name and wear stay. A handle of the
old metal changes with the blade, another one stays. A named weapon is its recipe and can't be upgraded.

**Armor** of these metals has `"only_upgraded": true` in its material file. Otherwise the armor workbench would make a wraithsteel piece of any iron one.

## The new metals in old recipes

Extra recipes next to the game's, with the same shape, in `data/slop_metals/recipe` as `<item>_from_workshop_metal` `<item>_from_silver` and `flint_and_steel_from_steel`. The setting `metal_recipes` switches them off, by the load condition `slop_metals:metal_recipes`.

**Workshop metals** take bronze or steel where the game takes iron, also mixed, by the item tags `slop_metals:workshop_ingots` and
`workshop_nuggets`. Both cost more than iron (copper and tin, or iron and coal, and a blast furnace), so a recipe that makes several
things makes half again as many. One that makes a single thing makes one.

| Group | Item (iron: theirs) | Why |
|---|---|---|
| Vessels and machines | Bucket, cauldron, hopper, piston, crafter, stonecutter, smithing table | Workshop goods, and bronze is the metal of workshops |
| Rails and carts | Rail (16: 24), activator rail and detector rail (6: 9), minecart | Where iron goes in bulk |
| Fittings | Iron bars (16: 24), iron door (3: 4), tripwire hook (2: 3), iron trapdoor, heavy pressure plate, chain, lantern, soul lantern | Building parts, which look as the game's do |
| Hand goods | Shears, compass, shield, crossbow | Simple goods that open no step |
| Fire | Flint and steel, of **steel only** | Bronze strikes no sparks |
| Our benches | Armor workbench, weapon workbench, if their mod is there | Workshops again |

**Silver** stands in for gold in the clock, the powered rail and the light pressure plate. It costs a player about what gold does, so
these give as many as the game's.

**Left out, with the reason:**

| Recipes | Why not |
|---|---|
| Iron tools and armor, golden tools and armor | The furnace smelts them into iron or gold nuggets: a loop. Iron tools are also a step of the chain |
| Iron and gold ingots, nuggets and blocks | They would be the loop itself. So no beacon base can be built of another metal either |
| Anvil, blast furnace | Steps of the progression |
| Golden apple, golden carrot, glistering melon slice | Gold food and brewing stays gold |
| Netherite ingot | A step of the progression, which stays as the game has it |
| Piglin bartering | It takes gold ingots, and none is made of silver |
| Iron pack | The packs have a way of their own along the metals |

**No loops** is held by the testbed's `MetalRecipesGameTest`, which reads every loaded recipe, the anvils' too: nothing made of bronze, steel, silver, cobalt, bloodiron, wraithsteel or wrathsteel
leads to a metal again, over any number of recipes, and no recipe between metals gives more than went in or turns a metal back into
one of those it was made of.

**Silver for magic** is not used yet. Wands and staffs (#368, #366) take `c:ingots/silver` as a part's material, and gem settings and
rings (#212) as their setting. Each does that in its own mod's data, by the common tag, without needing this mod.

## What comes next, and where

| Issue | Adds |
|---|---|
| #539 | What is above netherite level melts by a recipe of the kind `slop_metals:nether_firing`, without one for other furnaces |
| The artist | The smithing hammer and the sparks at the anvil, still the placeholders of `mods/metals/art/smithy.mjs` |
| #591 | Looks of their own for the armor of the new metals, put off for now. Until then all have the plain metal look, tinted by the `color` in their files in `data/slop_metals/slop_armor/material_family`, which goes when a look comes |
| #539 | New metals: a file, ore features, tags and an `incorrect_for_…` tag for their tools. Their pictures, models and blockstates are there, see [Pictures](../mods/metals/README.md#pictures). For armor of their own look, Slop Armor has to choose a look by the metal, as it now does by its family |

A field is added with the code that reads it, never before.
