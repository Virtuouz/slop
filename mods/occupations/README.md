# Slop Occupations

Some mobs do something for a living. A guard fights hand to hand and comes to help its friends, a marksman keeps its
distance and shoots from further away. For now pillagers, vindicators and piglins.

For Fabric on Minecraft 1.21.1. The server needs it; players who have it too see the bodies below, all others the
game's own mobs, whose armor doesn't show on illagers. Fabric API is required, and the Slop core is included. It works
alone and next to every other mod of ours:

- With [Mob Affixes](../mob-affixes/README.md) a mob has a tier or an occupation, never both. Tiers are rolled first and stay
  as common as they are.
- Our other mods can give a mob an occupation, such as a place its guards.

## The first two

| | Guard | Marksman |
|---|---|---|
| Who | Pillagers, vindicators, piglins | Pillagers, piglins |
| Carries | Sword or axe, armor, and on the back a door | Crossbow, and on the back a quiver of very long arrows |
| Fights | Hand to hand. Illagers go for whoever hurts another illager within 16 blocks | From 15 blocks instead of 8, and backs off below 7 |

- Gear is vanilla's, of stone, gold, chainmail and iron. It drops as rarely as other mobs' gear. What a mob already holds
  stays if it fits, such as an axe enchanted for a raid.
- Everything else is as before: raids, patrols and captains, bartering, piglins that turn in the Overworld, and gold that
  calms them.
- Babies, bosses and mobs with a name never get one by chance.

## What they look like

Mobs with an occupation have a body of ours, on which any armor sits as on a player: the game's, Slop Armor's and that of
other mods. Whatever it wears, the nose or snout shows, and what it carries on its back tells its trade from afar.

- **Illagers** wear a long coat. A few have the face of somebody else sewn on (`sewn_face_percent`).
- **Piglins** have ears and a snout that come out through a closed helmet.
- With Slop Combat elbows and knees bend, and the armor with them. Without it limbs stay straight.
- Mobs without an occupation, and those with a tier of Mob Affixes, look as before.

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
| `sewn_face_percent` | `4` | How many illagers with an occupation have the rarer body. Only a look |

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

## Resource packs

Everything is in `assets/slop_occupations`:

| File | What it has |
|---|---|
| `occupied/looks.json` | Which body a kind of mob has, `usual` and perhaps `rare`, and which item an occupation carries. An occupation of a data pack needs a line here to show an item |
| `occupied/body/*.json`, `occupied/item/*.json` | The models, written by [`art/export.mjs`](art/README.md) |
| `textures/entity/body/*.png`, `textures/entity/item/*.png` | Their pictures |
| `occupied/clip/*.json` | How they stand, walk, strike, load and shoot |

There are ready items for occupations that don't exist yet: `lamp` (miner), `wings` (flier), `yoke` (brewer), `apron`
(butcher) and `standard` (royal guard).

A clip has a `length` in ticks, `loop` if it goes round, and `keys` with a time `at` and angles in degrees: `head`, `body`,
`arm_r`, `arm_l`, `leg_r`, `leg_l` (three each), `elbow_r`, `elbow_l`, `knee_r`, `knee_l` (one). Arms and legs swing forward
with a positive first number, elbows bend with a positive one and knees with a negative one. `walk`, `sit` and
`marksman_load` have the length 1: steps, or the drawn string, move them. A strike has to be through two ticks after its
start, as the game hurts at once.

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
