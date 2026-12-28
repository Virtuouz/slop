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
| Carries | Sword or axe. Piglins also armor | Crossbow |
| Fights | Hand to hand. Illagers go for whoever hurts another illager within 16 blocks | From 15 blocks instead of 8, and backs off below 7 |

- Gear is vanilla's, of stone, gold, chainmail and iron. It drops as rarely as other mobs' gear. What a mob already holds
  stays if it fits, such as an axe enchanted for a raid.
- Illagers wear no armor yet, as nobody could see it on their bodies.
- Everything else is as before: raids, patrols and captains, bartering, piglins that turn in the Overworld, and gold that
  calms them.
- Babies, bosses and mobs with a name never get one by chance.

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
- **`skills`**: any of these.

| Skill | What it does |
|---|---|
| `slop_occupations:melee` | Lets a mob that only shoots fight hand to hand |
| `slop_occupations:ranged` | Backs off below `from` blocks. Mobs with a crossbow shoot from `to` blocks |
| `slop_occupations:defend` | Goes for whoever hurt a friend within `radius` blocks. Piglins do by themselves |

**A kind of gear** such as `slop_occupations:sword` is an item tag and a loot table of the same name, both in a folder `kind`:
`data/slop_occupations/tags/item/kind/sword.json` says what belongs to it, `data/slop_occupations/loot_table/kind/sword.json`
(type `minecraft:equipment`) what a mob draws. There are `sword`, `axe`, `crossbow`, `helmet`, `chestplate`, `leggings` and `boots`.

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
