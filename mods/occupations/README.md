# Slop Occupations

Some mobs do something for a living. A guard fights hand to hand and comes to help its friends, a marksman keeps its
distance and shoots from further away. For now pillagers, vindicators and piglins.

For Fabric on Minecraft 1.21.1. Only the server needs it. Fabric API is required, and the Slop core is included. It works
alone and next to every other mod of ours:

- With [Mob Affixes](../mob-affixes/README.md) a mob has a tier or an occupation, never both. Tiers are rolled first and stay
  as common as they are.
- Our other mods can give a mob an occupation, such as a place its guards.

## The first two

| | Guard | Marksman |
|---|---|---|
| Who | Pillagers, vindicators, piglins | Pillagers, piglins |
| Carries | Sword, dagger, axe or hammer. Piglins also armor | Crossbow |
| Fights | Hand to hand. Illagers go for whoever hurts another illager within 16 blocks | From 15 blocks instead of 8, and backs off below 7 |

- What a mob already holds stays if it fits, such as an axe enchanted for a raid.
- Illagers wear no armor yet, as nobody could see it on their bodies.
- Everything else is as before: raids, patrols and captains, bartering, piglins that turn in the Overworld, and gold that
  calms them.
- Babies, bosses and mobs with a name never get one by chance.

## What they carry

Everything that loot can be, as far as it suits the occupation: vanilla's gear, and that of Slop Weapons, Armor and Metals if
they are there, with its rolls.

- **With [Slop Fortune](../fortune/README.md)** it is as good as what the players nearby would find in a chest: worse, the same
  or better than their own, on average for a group. Where nobody is near, and without that mod, it is mostly wood to iron and
  seldom diamond (`usual_odds`).
- **Never** what is special: named weapons, what bosses give, weapons of boss bone, and boss trims. The item tag `slop_core:special` and the
  trim tag of the same name decide it for all mods.
- **What you see is what it has.** Everything is drawn as the mob gets its occupation, enchantments too, and that very piece
  may fall when a player kills it: 5%, worn, and more with Looting. With Mob Affixes, many kills at one spot stop
  yielding it, as with the rewards of tiers.
- Some places for armor stay empty, and nothing is better than `best_score`, so that a guard isn't stronger than a mob
  with a tier.

How strong that makes a piglin guard, measured without what tiers can do besides. The player's gear is as good as the score
says, and unenchanted. The last columns are how many of the player's blows it takes, times the health one of its own costs, for the guard and for
piglins with and without a tier:

| Players' [gear score](../../core/README.md#the-gear-score) | Its set | Dies in | A blow costs | Guard | No tier | Iron | Diamond |
|---|---|---|---|---|---|---|---|
| 60, stone and gold | 59 | 3.7 blows | 5.2 hearts | 38 | 22 | 71 | 158 |
| 100, iron | 77 | 3.7 blows | 4.1 hearts | 30 | 12 | 39 | 94 |
| 133, netherite | 103 | 3.8 blows | 2.3 hearts | 18 | 4 | 13 | 30 |
| 165, the best rolls | 119 | 3.3 blows | 2.7 hearts | 18 | 3 | 10 | 24 |

A vindicator guard wears no armor yet and is about as strong as any vindicator.

## Where they are

Of the mobs that suit an occupation and have no tier, so many get one as they appear:

| Where | Share |
|---|---|
| Outposts, mansions, bastions and other places of the structure tag `slop_occupations:manned` | 40% |
| Patrols | 35% |
| Raids | 25% |
| Anywhere else | 2% |

None from spawners, eggs and `/summon`. An occupation stays with its mob, also over a restart.

## Settings

`config/slop_occupations.json`, read again by `/slop reload`.

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true` | Off, nobody gets an occupation, and those who have one act like others until it is on again |
| `alone_percent` | `2` | How many get one anywhere |
| `place_percent` | `40` | The same in a place |
| `patrol_percent` | `35` | The same in a patrol |
| `raid_percent` | `25` | The same in a raid |
| `gear.drop_percent` | `5` | How often a piece falls when a player kills one. Counts for mobs that get their gear from then on |
| `gear.bare_percent` | `35` | How many places for armor stay empty |
| `gear.best_score` | `150` | No piece is better than this. A crafted one of iron counts 100, diamond 117, netherite 133 |
| `gear.usual_odds` | 60–90: 45, 90–108: 45, 108–120: 10 | How good a piece is where nobody makes loot follow the players: with this `chance` next to the others, a score between `from` and `to` |

## Data packs

An occupation is a file `data/<namespace>/slop_occupation/<name>.json`, read again by `/reload`, also for mobs that already
have it:

```json
{
  "mobs": ["minecraft:pillager", "minecraft:piglin"],
  "weight": 10,
  "kit": {
    "mainhand": ["slop_occupations:crossbow"]
  },
  "skills": [
    { "type": "slop_occupations:ranged", "from": 7, "to": 15 }
  ]
}
```

- **`mobs`**: who can have it. `#` names a tag. Mobs of mods that aren't there do no harm.
- **`weight`**: how often chance chooses it next to others for the same mob, 10 if left out. With 0 it is only ever given.
- **`kit`**: for a slot (`mainhand`, `offhand`, `head`, `chest`, `legs`, `feet`) the kinds of gear, one of which is drawn.
- **`signature`**, if you like: one item of its own that some of them carry, the only way to anything special:
  `{ "slot": "mainhand", "loot": "my_pack:cleaver", "carry_percent": 5, "drop_percent": 20 }`. `loot` is a loot table of the type
  `minecraft:equipment` that makes it, and `slot` is `mainhand` if left out.
- **`skills`**: any of these.

| Skill | What it does |
|---|---|
| `slop_occupations:melee` | Lets a mob that only shoots fight hand to hand |
| `slop_occupations:ranged` | Backs off below `from` blocks. Mobs with a crossbow shoot from `to` blocks |
| `slop_occupations:defend` | Goes for whoever hurt a friend within `radius` blocks. Piglins do by themselves |

**A kind of gear** such as `slop_occupations:sword` is an item tag in a folder `kind`:
`data/slop_occupations/tags/item/kind/sword.json`. Whatever is in it can be drawn, unless it is special, and a mob keeps what is
in it. There are `sword` (daggers too), `axe`, `hammer`, `crossbow`, `helmet`, `chestplate`, `leggings` and `boots`. A mod or pack adds its
weapons to these tags. A kind without items, such as `hammer` without Slop Weapons, is passed over.

Only mobs of the entity tag `slop_occupations:shows_armor` get armor.

## Commands

For operators.

| Command | What it does |
|---|---|
| `/slop_occupation spawn <mob> <occupation>` | A new mob with this occupation, never with a tier |
| `/slop_occupation give <mobs> <occupation>` | Gives it to mobs that are there, or says why not |
| `/slop_occupation take <mobs>` | Makes them ordinary again. They keep their gear |
| `/slop_occupation show <mobs>` | Which one they have |

## For mods

Only depend on the core: `Occupations.give`, `Occupations.of` and `Occupations.CHANGED` (`api.mob`), see
[the core's README](../../core/README.md#occupations-of-mobs). How it all works is in [docs/occupations.md](../../docs/occupations.md).
