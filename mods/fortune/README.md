# Slop Fortune

Better gear draws stronger mobs and better finds. How strong natural mobs are, and how good weapons and
armor in chests are, follows how well the players nearby are equipped. Nothing is ever certain: only the
odds shift.

For Fabric on Minecraft 1.21.1. Only the server needs it. Fabric API is required, and the Slop core is
included. It works alone and with every other mod of ours:

- Alone it lets vanilla's weapons and armor in chests come in a better or worse material.
- With [Slop Weapons](../weapons/README.md) and [Slop Armor](../armor/README.md) the rolls follow too, and
  with them how good a find is within its material.
- With [Mob Affixes](../mob-affixes/README.md) mobs follow. Without it all mobs are ordinary anyway.
- Without Slop Fortune all odds are as they always were.

## A player's score

It stands on the scale of the core's [gear score](../../core/README.md#the-gear-score): crafted iron is 100,
crafted netherite 133. **Players never see it.** Operators have [commands](#commands).

- 40% is the best weapon in the hotbar or the off hand, 60% the four pieces of armor. A slot without gear
  counts 40.
- **Enchantments don't count.** Enchanting makes you stronger, it doesn't change what the world gives you. A
  server can still give them [points](#settings).
- Vanilla's and other mods' gear counts by its damage and armor. A bow or crossbow counts as iron. Tools don't
  count, axes do.
- The score **rises at once and falls slowly**. After 20 minutes of played time, one day in the world, a
  twentieth of the difference is left. So taking armor off for easier mobs, or changing it in front of a chest,
  gains nothing.
- It is saved with the player and stays through leaving, a restart and the way back from the End.
- **A death starts it anew** from what the player still has. Whoever lost everything meets the mobs of somebody
  with nothing. Nothing can be gained by it: the old score is back the moment they put their gear on again.

## Who counts together

The average of everybody who is together:

- In a **place of [Slop POI](../poi/README.md)** everybody inside it, however large it is, its yards included, and
  nobody outside.
- Elsewhere everybody within 64 blocks of the player it is about: whoever opens the chest, or whoever is nearest
  to a mob that appears or to a chest that nobody opened, such as one emptied by a hopper or broken.
- Nobody within 512 blocks: the usual odds.
- Spectators, players in creative mode and the dead don't count.

## Finds

It is about weapons and armor in chests and their like: barrels, chest minecarts, vaults and what a brush digs
up. They are drawn when the chest is first opened and stay as they are. How many there are doesn't change, so
a chest never promises any.

In an ordinary room, out of 100 finds about 48 are clearly worse than the score (more than 10 below), 39
about as good and 13 clearly better, 4 of these by more than 25.

- A find comes in the material that fits what was drawn. Its enchantments, trim and wear come along. An item with
  a name, a lore or numbers of its own stays as it is. So do items that aren't on a [ladder](#data-packs),
  such as axes, bows and other mods' items.
- With Slop Weapons or Slop Armor, a find that no material is good enough for gets a roll.
- These odds hold from about iron to netherite. Below, some kinds of armor have no material in between, and above, the
  limit of chests cuts the best ones off.
- A chest never gives more than a good one can without this mod: a score of 165. Where a loot table asks for a `score` itself, the
  finds stay within it. That is how a file gives a vault more: `"score": [130, 190], "source": "strong_mob"`.
- Everything else is as before: fishing, trades, mobs' drops and trial spawners. What bosses drop and their bags keep
  their own ranges.

## Mobs

Out of 100 mobs that spawn naturally, with Mob Affixes' own settings and everything unlocked:

| Score | Ordinary | Leather | Gold | Iron | Diamond | Netherite | Nether Star |
|---|---|---|---|---|---|---|---|
| 60 and below | 82 | 12 | 4.5 | 1.3 | 0.2 | 0 | 0 |
| 100, as without the mod | 72 | 16 | 8 | 3 | 0.9 | 0.09 | 0.01 |
| 133 | 52 | 20 | 14 | 10 | 3.6 | 0.35 | 0.05 |
| 165 | 30 | 18 | 20 | 23 | 8 | 0.85 | 0.15 |
| 210 and above | 10 | 12 | 22 | 38 | 16 | 1.6 | 0.4 |

- In between, the steps are even. The table counts next to its row for 100, so a server that made Gold mobs twice as
  common has twice as many of them at every score.
- What the Nether and the dragon unlock, the distance between minibosses and the factors of biomes stay.
- It is about mobs that spawn by themselves, with a new chunk, in a structure or as a patrol. Spawners, raids,
  sieges, reinforcements, called mobs, eggs and commands keep the usual odds.
- A mob's tier is drawn as it appears and stays.

## Settings

`config/slop_fortune.json`, read again by `/slop reload`. A file from before enchantments stopped counting is copied to
`slop_fortune.json.old`, and points that were never changed go to 0.

| Setting | Default | What it does |
|---|---|---|
| `loot` | `true` | Whether finds follow the players |
| `mobs` | `true` | Whether mobs do |
| `weapon_percent` | `40` | How much of the score the weapon is. The rest is armor |
| `empty_slot` | `40` | What a slot without gear counts, and the least any piece does |
| `strong_enchantment` | `0` | Points for an enchantment of the tag `slop_fortune:strong` (Sharpness, Protection, Power and their like) at its highest level, less below |
| `other_enchantment` | `0` | The same for any other. Curses count nothing |
| `most_enchantment` | `30` | The most points of enchantments on one piece |
| `fall_minutes` | `20` | Played time until a score has all but fallen to what the player wears |
| `nearby_blocks` | `64` | How close players are together outside of large places |
| `far_blocks` | `512` | How far the nearest player may be for a mob or a chest that nobody opened |

## Data packs

The odds are files in `data/<namespace>/slop_fortune`, read again by `/reload`.

- **`data/slop_fortune/slop_fortune/finds.json`**: steps with `from`, `to` and `chance`. With that chance next to the
  others', a find is that much better than the score, or worse if below 0. An empty list leaves loot alone.
- **`data/slop_fortune/slop_fortune/mobs.json`**: the table above. `spawns` lists which mobs follow, by the game's
  names for how they came: `natural`, `chunk_generation`, `structure`, `patrol` and `jockey`, or `event` for raids.
- **`rooms/<name>.json`**, in any namespace: how much better or worse the finds of a loot table are, such as
  `{ "minecraft:chests/end_city_treasure": 15 }`. Slop POI's pantries come with -10 and its hoards with 20.
- **`ladders/<name>.json`**, in any namespace: `{ "items": [...] }`, the items that can be found in place of each
  other. The order doesn't matter: their own damage or armor decides.
- **The structure tag `slop_core:shared_place`**: places whose visitors count together. Slop POI has its own in it.

## Commands

For operators.

| Command | What it does |
|---|---|
| `/slopfortune score [player]` | What a player is taken at, and what they have on right now |
| `/slopfortune group [player]` | Who counts together with them, and the average |
| `/slopfortune chests <score> <count> [table]` | Opens that many chests in thought and says how good their weapons and armor are |
| `/slopfortune spawns <score> <count>` | Rolls the tiers of that many mobs, with everything unlocked |

## For mods

The core asks through `Fortune` (`api.fortune`), which this mod provides. See
[the core's README](../../core/README.md#finds-and-mobs-that-follow-the-players).
