# Slop Occupations

Some mobs do something for a living. A guard fights hand to hand and comes to help its friends, a marksman keeps its
distance and shoots from further away. For now pillagers, vindicators and piglins.

For Fabric on Minecraft 1.21.1. The server needs it; players who have it too see the bodies below, all others the
game's own mobs, whose armor doesn't show on illagers. You need Fabric API. The mod includes the required Slop Core 0.78.0. It works
alone and next to every other mod of ours:

- With [Mob Affixes](../mob-affixes/README.md) a mob has a tier or an occupation, never both. In the wild both are equally common.
- Our other mods can give a mob an occupation, such as a place its guards.

## The first two

| | Guard | Marksman |
|---|---|---|
| Who | Pillagers, vindicators, piglins | Pillagers, piglins |
| Carries | Sword, dagger, axe or hammer, armor, and on the back a door | Crossbow, and on the back a quiver of very long arrows |
| Fights | Hand to hand. Illagers go for whoever hurts another illager within 16 blocks | From 15 blocks instead of 8, and backs off below 7 |

- What a mob already holds stays if it fits, such as an axe enchanted for a raid.
- Everything else is as before: raids, patrol captains, bartering, piglins that turn in the Overworld, and gold that
  calms them.
- Babies, bosses and mobs with a name never get one by chance.

## Four rarer pillagers

Each has weight 4 alongside guard and marksman at 10 each. They share the usual chance for a trade.
A group can have at most one miner and one flier. A group means the same kind of mob spawning for the same
reason in the same tick within 32 blocks of the first. A patrol captain starts a new group.

- Miners need a block they could dig within three blocks horizontally, from one below their feet to head height.
  They stay out of protected spawn. Turning off digging, mob griefing or block drops rules them out too.
- Fliers need open sky. Fireworkers need seven clear blocks ahead at head height in at least one cardinal direction.
- All four draw armor like guards. If every armor roll misses, they draw leggings. Fliers keep their elytra.

To try one by command, stand where the pillager should start and use
`/slop_occupation spawn minecraft:pillager slop_occupations:miner`, replacing `miner` with any name below.
To set up the fight, place the mob in creative mode, then move away and switch to survival.

| Name | Warning | How to fight it |
|---|---|---|
| `miner` | A lamp, a pickaxe, the sound of blows, dust and growing cracks | Let it see you before you hide. Change direction or strike in the pause between blocks. Stone bricks stop it. |
| `flier` | A horn from a ledge and a turn toward you | Give it a clear approach from 2–12 blocks above you. Move aside after takeoff. It lands near where you stood and fights with a sword. Its elytra has a base drop chance of zero. |
| `brewer` | A bottle sound and a raised arm. Green sparks for healing, purple for harm | It lobs a splash potion at a wounded ally or at you. Move sideways and stay clear of the splash. It has two heals per fight. |
| `fireworker` | A marksman draws a crossbow, aims and fires a trailing rocket | Try it on a wall or tower. Move behind cover or sidestep before the star bursts. It hurts creatures and leaves blocks intact. |

**Server owners** can set `mining.enabled` to `false` and run `/slop reload` to stop all occupation digging.
Even player-placed dirt, stone, cobblestone and netherrack can break by default. The block tag
`slop_occupations:diggable` sets the list. A miner needs a player it is fighting within 16 blocks and within a
block of its height. It works at arm's reach, one obstruction at a time, and drops the loot.

Only full, dry blocks qualify. Block entities (including storage and spawners), beds, doors, obsidian and crying
obsidian, portals and frames, respawn anchors and bedrock stay safe even if tagged. Miners also leave blocks touching
a block entity, bed, door or portal alone. They respect the world border, the Overworld spawn radius even for operators,
`mobGriefing` and `doTileDrops`. Check other land protection mods separately before allowing miners.

## Castle piglins

These six roles require explicit placement. They never spawn at random or respawn after death.
In the Nether, try `/slop_occupation spawn minecraft:piglin slop_occupations:butcher` in creative,
then move away and switch to survival without gold. Substitute any name below. An existing adult
can receive the same role through `give` or the core's `Occupations.give`.

| Job | Before and during the fight | Counter |
|---|---|---|
| Kitchen `butcher` | Chops at a barrel, crimson stem or stripped crimson stem. Nearby piglins can join the axe rush when you hit one. | Draw them through a narrow doorway one at a time. |
| Throne `royal_guard` | Slowly looks from side to side under a standard. Advances with the other piglins in a full suit of armor. | Keep your distance and shoot past the front rank at lighter targets first. |
| Wall or tower `castle_marksman` | Scans below the wall, then fires rockets over the melee and backs away at close range. | Break sight behind stone while the crossbow loads. |
| Courtyard `castle_flier` | Looks steeply down from a ledge. A horn gives two seconds’ warning before it glides in to join the sword fight. | Step aside after takeoff. It gets one approach per fight. |
| Apothecary `castle_brewer` | Tends a cauldron, then throws healing at wounded piglins or witches and harm at you. | Separate it from the wounded and dodge the splash. It has two heals. |
| Cellar `castle_miner` | Taps nearby diggable rock. Once angry, it can open a way through netherrack for its companions. | Use stone bricks or attack in the pause between blocks. |

Place work blocks at foot height directly beside the piglin. Idle work changes no blocks.
Give fliers a clear way off the edge, 2–12 blocks above a solid landing. Place witches separately.
The mining protections above still apply. Piglins keep their usual response to gold and turn in the
Overworld. Room placement, reinforcements, remembering cleared rooms and hostility past the gate
belong to the future place system.

## Scouts

A piglin or pillager with a goat horn can stand watch. Scouts never spawn at random.
At the first sight of an enemy player within 40 blocks the scout cries out, kicks up dust
and runs to a lever. Listen for its footsteps. Sparks above its head give you 1½ seconds
to kill it before the horn sounds and the lever switches on. Hiding after the cry is too late.
Gold armor keeps a piglin scout calm. It leaves loose items and offered gold alone.

### Try a gate

In the Nether, make a pen with two adjacent fence gates and put hoglins inside.
Outside each gate place a repeater pointing into it. Join the two inputs with redstone dust
and put an **off** lever on the floor beside the dust. Leave a clear run to the lever.
For example, with the gates at (0, 64, 2) and (1, 64, 2), put repeaters at z=1 facing
the gates, dust at z=0 and the lever at (2, 64, 0). In creative mode use

```mcfunction
/execute positioned -10 64 0 run slop_occupation spawn minecraft:piglin slop_occupations:scout
/slop_occupation alarm @e[type=minecraft:piglin,sort=nearest,limit=1] 2 64 0
```

Switch to survival without gold in sight of the scout. Watch the gates or stop the runner.
The lever works once per assignment. To reset, switch it off and assign it again.
An unassigned scout stands idle. The castle has no generated scout post or pen yet.

## What they look like

Mobs with an occupation have a body of ours, on which any armor sits as on a player: the game's, Slop Armor's and that of
other mods. Whatever it wears, the nose or snout shows, and what it carries on its back tells its trade from afar.

- **Illagers** wear a long coat. A few have the face of somebody else sewn on (`sewn_face_percent`).
- **Piglins** have ears and a snout that come out through a closed helmet.
- With Slop Combat elbows and knees bend, and the armor with them. Without it limbs stay straight.
- Mobs without an occupation, and those with a tier of Mob Affixes, look as before.

## What they carry

Everything that loot can be, as far as it suits the occupation: vanilla's gear, and that of Slop Weapons, Armor and Metals if
they are there, with its rolls.

- New armor can come trimmed, and with [Slop Armor](../armor/README.md) it can have gems set already.
  At iron score or without a local score, each piece has a 10% chance of a trim and each free gem slot
  a separate 25% chance of a gem. Both chances scale with nearby score up to 100% each. At score 200
  they are 20% and 50%. A configured score limit also caps the score used for these chances.
- Patterns and materials come from the world's registries. Boss patterns stay out. Gems follow their
  loot weights and the workbench's slots. A piece never draws the same gem twice. Gear kept from before
  and signature items skip these extra rolls. A drop keeps its trim and gems.

- **With [Slop Fortune](../fortune/README.md)** it is as good as what the players nearby would find in a chest: worse, the same
  or better than their own, on average for a group. Where nobody is near, and without that mod, it is mostly wood to iron and
  seldom diamond (`usual_odds`).
- **Never** what is special: named weapons, what bosses give, weapons of boss bone, and boss trims. The item tag `slop_core:special` and the
  trim tag of the same name decide it for all mods.
- **What you see is what it has.** Everything is drawn as the mob gets its occupation, enchantments too, and that very piece
  may fall when a player kills it: 5%, worn, and more with Looting. With Mob Affixes, many kills at one spot stop
  yielding it, as with the rewards of tiers.
- Some places for armor stay empty. A lucky guard can carry a Legendary weapon. There is no extra
  score limit by default. On upgrade the old default of 150 goes away. Other limits stay in place.

How strong that makes a piglin guard, measured without what tiers can do besides. The player's gear is as good as the score
says, and unenchanted. The last columns are how many of the player's blows it takes, times the health one of its own costs, for the guard and for
piglins with and without a tier:

| Players' [gear score](../../core/README.md#the-gear-score) | Its set | Dies in | A blow costs | Guard | No tier | Iron | Diamond |
|---|---|---|---|---|---|---|---|
| 60, stone and gold | 59 | 3.7 blows | 5.2 hearts | 38 | 22 | 71 | 158 |
| 100, iron | 78 | 3.7 blows | 4.1 hearts | 30 | 12 | 39 | 94 |
| 133, netherite | 103 | 3.8 blows | 2.3 hearts | 18 | 4 | 13 | 30 |
| 165, the best rolls | 123 | 3.3 blows | 2.8 hearts | 18 | 3 | 10 | 24 |

Vindicators and pillagers on guard draw the same gear and have more health, so they are half as strong again. Next to others
of their own kind they stand no higher: a vindicator with a tier has an axe and hits much harder. Pillagers with a tier
shoot, and are given an iron sword here to be comparable.

| Players' score | Dies in | A blow costs | Guard | Vindicator, no tier | Iron | Diamond | Pillager, no tier | Iron | Diamond |
|---|---|---|---|---|---|---|---|---|---|
| 60, stone and gold | 5.5 blows | 5.2 hearts | 57 | 59 | 161 | 349 | 44 | 123 | 265 |
| 100, iron | 5.5 blows | 4.1 hearts | 45 | 34 | 114 | 255 | 24 | 77 | 173 |
| 133, netherite | 5.7 blows | 2.3 hearts | 26 | 12 | 38 | 84 | 8 | 26 | 59 |
| 165, the best rolls | 5.0 blows | 2.8 hearts | 27 | 10 | 30 | 69 | 7 | 21 | 47 |

## Where they are

With Mob Affixes, trades match tiers in the wild and in patrols, up to half each. This counts adult mobs that
can draw a trade, including any a pack adds. In the wild, in structures without assigned posts and
among patrol followers, a **tiered evoker** takes the place of a tiered pillager or vindicator.
Piglins keep their own tiers. Other kinds without trades keep their usual odds.

In structures without fixed posts, trades get at least the old share, up to half of all spawns.
For example, if 18 of 100 get a tier, 40% of the remaining 82 is about 33. That beats 18,
so about 33 get trades. Tiers keep their share.

Out of 100 eligible spawns with [Slop Fortune](../fortune/README.md) and ordinary biome odds, about

| Players’ score | Tiered anywhere | Wild plain | Wild trades | Structure plain | Structure trades |
|---|---:|---:|---:|---:|---:|
| 60 | 18 | 64 | 18 | 49 | 33 |
| 100 | 28 | 44 | 28 | 43 | 29 |
| 200 or 300 | 50 | 0 | 50 | 0 | 50 |

The evoker uses the same spot and counts as one mob. It gives the tier’s rewards but no totem.
If there is no room, the original gets a trade. Patrol captains keep their banners. Followers spread
their chances across the patrol. Guards and marksmen of equal weight still come in pairs
in random order within a group, even when other trades appear between them. Vindicators can only be guards.

A place can still choose its guards directly. Raids keep their waves and their own odds.
Eggs, commands, named mobs, conversions, spawners and summons skip this rule. Jobs survive a restart.

Without Mob Affixes or with `match_tiers` off, the old percentages below apply to suitable mobs
without a tier. With Occupations off, Mob Affixes rolls tiers as usual.

## Settings

`config/slop_occupations.json`, read again by `/slop reload`.

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true` | Off, nobody gets an occupation, and those who have one act like others until it is on again |
| `config_version` | `1` | Leave this for the mod to update older files |
| `match_tiers` | `true` | With Mob Affixes, match trades to tiers and use the replacements below. Off restores separate rolls |
| `alone_percent` | `2` | Chance in the wild with separate rolls |
| `place_percent` | `40` | Chance among untiered mobs in structures and places tagged `slop_occupations:manned`. With matching, this sets a floor up to half of all spawns |
| `patrol_percent` | `35` | With separate rolls, chance in a patrol |
| `raid_percent` | `25` | Chance among suitable raiders without a tier |
| `sewn_face_percent` | `4` | How many illagers with an occupation have the rarer body. Only a look |
| `spawns.miner` | `true` | Allow random miners |
| `spawns.flier` | `true` | Allow random fliers |
| `spawns.brewer` | `true` | Allow random brewers |
| `spawns.fireworker` | `true` | Allow random fireworkers |
| `mining.enabled` | `true` | Allow digging |
| `mining.blocks_per_fight` | `0` | No limit at 0. Set 1–256 to cap each miner per fight |
| `mining.break_ticks` | `36` | Ticks of work on each block, 20–1200 |
| `mining.pause_ticks` | `16` | Rest after each block, 5–1200 ticks |
| `gear.drop_percent` | `5` | How often a piece falls when a player kills one. Counts for mobs that get their gear from then on |
| `gear.bare_percent` | `35` | How many places for armor stay empty |
| `gear.trim_percent` | `10` | Chance per new piece of armor at score 100 |
| `gear.gem_percent` | `25` | Chance per free gem slot on new armor at score 100 |
| `gear.best_score` | `0` | No limit at 0. Set a positive score to limit gear rolls |
| `gear.usual_odds` | 60–90: 45, 90–108: 45, 108–120: 10 | How good a piece is where nobody makes loot follow the players: with this `chance` next to the others, a score between `from` and `to` |

## Data packs

For each original mob, `data/<namespace>/slop_rank/<mob>.json` names the mob for a tier.
For example, `data/minecraft/slop_rank/pillager.json` contains `{"tiered":"minecraft:evoker"}`.
A missing or unknown entry keeps the original mob. A replacement is chosen only once.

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
- **`require_armor`** defaults to false. Set it to true with a `legs` entry in the kit for the leggings fallback.
- **`full_armor`** defaults to false. If true, roll gear for every empty armor slot in the kit, ignoring `gear.bare_percent`.
- **`signature`**, if you like: one item of its own that some of them carry, the only way to anything special:
  `{ "slot": "mainhand", "loot": "my_pack:cleaver", "carry_percent": 5, "drop_percent": 20 }`. `loot` is a loot table of the type
  `minecraft:equipment` that makes it, and `slot` is `mainhand` if left out.
- **`skills`**: any of these.

| Skill | What it does |
|---|---|
| `slop_occupations:duty` | Keeps idle piglins in place and prevents distance despawn. See below. |
| `slop_occupations:alarm` | Watches for players within `range` (40 blocks, 1–64) and signals after `windup_ticks` (30, 10–100) on the lever. Takes priority over combat |
| `slop_occupations:melee` | Lets a mob that only shoots fight hand to hand |
| `slop_occupations:ranged` | Backs off below `from` blocks. Mobs with a crossbow shoot from `to` blocks |
| `slop_occupations:defend` | Goes for whoever hurt a friend within `radius` blocks. Piglins do by themselves |
| `slop_occupations:dig` | Digs under the server limits above |
| `slop_occupations:glide` | Needs a working elytra. Waits `horn_ticks` (20) before one flight per fight |
| `slop_occupations:brew` | `range` (10 blocks), `windup_ticks` (18), `cooldown_ticks` (50), `heals` (2) |
| `slop_occupations:fireworks` | Loads rockets in a crossbow. Pair with `ranged` for distance |

For `duty`, set `station` to a block tag ID without a #. Without a matching neighbor the piglin
looks from side to side at `pitch` degrees down (default 0, range −60 to 60). It turns or swings
every `period_ticks` (default 40, range 10–200). Taking the occupation removes this behavior.
For `brew`, the optional `patients` entity type tag adds healing targets when neither mob has a
team and neither targets the other. Castle brewers use `slop_occupations:apothecary`.

Any occupation can use these skills. The mob needs a player target for digging, gliding or brewing.
Fight limits reset after 200 ticks without a target. Changing targets or reloading the mob keeps the count.

**A kind of gear** such as `slop_occupations:sword` is an item tag in a folder `kind`:
`data/slop_occupations/tags/item/kind/sword.json`. Whatever is in it can be drawn, unless it is special, and a mob keeps what is
in it. There are `sword` (daggers too), `axe`, `hammer`, `pickaxe`, `crossbow`, `helmet`, `chestplate`, `leggings` and `boots`. A mod or pack adds its
weapons to these tags. A kind without items, such as `hammer` without Slop Weapons, is passed over.

Only mobs of the entity tag `slop_occupations:shows_armor` get armor.

## Resource packs

Everything is in `assets/slop_occupations`:

| File | What it has |
|---|---|
| `occupied/looks.json` | Which body a kind of mob has, `usual` and perhaps `rare`, and which item an occupation carries. An occupation of a data pack needs a line here to show an item |
| `occupied/body/*.json`, `occupied/item/*.json` | The models, written by [`art/export.mjs`](art/README.md) |
| `textures/entity/body/*.png`, `textures/entity/item/*.png` | Their pictures |
| `occupied/clip/*.json` | How they stand, walk, strike, load and shoot |

The butcher wears `apron` and the royal guard carries `standard`. Castle marksmen wear `quiver`.
The miner wears `lamp`, the brewer `yoke`. The flier uses the game's elytra. Packs can also use `wings`, `apron` and `standard`.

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
| `/slop_occupation alarm <mobs> <lever>` | Assigns an unpowered floor lever within 32 blocks to each mob with the alarm skill. Give its x y z coordinates |
| `/slop_occupation take <mobs>` | Makes them ordinary again. They keep their gear |
| `/slop_occupation show <mobs>` | Which one they have |

## For mods

Only depend on the core: `Occupations.give`, `Occupations.of` and `Occupations.CHANGED` (`api.mob`), see
[the core's README](../../core/README.md#occupations-of-mobs). How it all works is in [docs/occupations.md](../../docs/occupations.md).
