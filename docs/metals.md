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
| 5 | Diamond, later cobalt and bloodiron | steel |
| 6 | Netherite, later wraithsteel and wrathsteel | diamond level |
| 7 | Later enderite, starmetal and eclipse ore | netherite |

Wood and stone have files too, as the chain begins with them. Bronze has none yet: it has neither ore nor
pickaxe, so there would be nothing to say. A file with a mistake is left out, and the log names it. Files are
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

## New land

Tin and silver are ordinary ore features in `data/slop_metals/worldgen`, added to the biomes in the tags
`slop_metals:has_ore/tin` and `has_ore/silver`. They only replace plain stone and deepslate, after
the chunk's own ores are placed. Silver has no `biome` filter: under high mountains lies the deep dark, a biome of its own, and with the
filter there was next to none (0.6 a chunk instead of 30.7).

A biome of Slop Biomes gets them if a pack puts it into those tags or into `#minecraft:is_overworld`.

## What comes next, and where

| Issue | Adds |
|---|---|
| #533 | The real pictures, in the place of what `mods/metals/art/draw.mjs` draws |
| #534 heat | A field in the metal's file for the furnace it needs, and then a file for bronze. Takes the `smelting` recipes of the two blends away, `blasting` stays |
| #535 anvil | A field for the anvil, unless `level` turns out to say it already |
| #536 traits | Its own files, by the metal's id. Weapons and armor read them through the core, since they can't depend on this mod |
| #537–#539 | A `line`, once upgrades read it. New metals: a file, ore features, tags and an `incorrect_for_…` tag for their tools |

A field is added with the code that reads it, never before.
