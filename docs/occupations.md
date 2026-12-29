# Occupations

How Slop Occupations works and what other mods can count on. [Overview: #544](https://github.com/Virtuouz/slop/issues/544).
How to write a file for players' packs is in [the mod's README](../mods/occupations/README.md).

An occupation is what a mob does for a living: a guard, a marksman, a miner or a flier. It is one file. The mob
stays what it is, a pillager or a piglin with its raids, trades and conversions, and gets gear and skills on top.

## The file

`data/<namespace>/slop_occupation/<name>.json`

```json
{
  "mobs": ["minecraft:pillager", "minecraft:piglin"],
  "weight": 10,
  "kit": { "mainhand": ["slop_occupations:crossbow"] },
  "skills": [{ "type": "slop_occupations:ranged", "from": 7, "to": 15 }]
}
```

- **`mobs`**: kinds of mobs, or tags of them with `#`. Only these can ever have it, however it is given.
- **`weight`**: how often it is chosen next to the others that suit the mob, when chance decides. With 0 it is only ever
  given, by a place, a squad or a command.
- **`kit`**: for each slot the *kinds* of gear it may carry, never single items. One of them is drawn.
- **`skills`**: how it fights and what else it can do, each a part with settings of its own. Distance is a setting of
  `ranged`. Any occupation can also use `dig`, `glide`, `brew` and `fireworks`.

- **`signature`**: one item of its own, made by a loot table, with the chance to carry it and to drop it. The only way to a special item.

**A kind of gear** is an item tag `kind/<name>`: whatever belongs to it is in the pool.

## The draw

`Pool` draws one piece, `Kits` puts it on.

1. **A score.** From Slop Fortune the same draw as for a chest at that spot (`Fortune.Finds.score`), without it from
   `usual_odds` in the settings. A positive `best_score` limits the draw. Zero leaves it open.
2. **Candidates.** Every item of the kind that isn't `Gear.isSpecial`. Items without numbers of their own, such as our weapons
   and shells, are made to order: `LootRequests` with the item's ID as the type.
3. **The closest.** One of those within 10 of the score, by `GearWorth`, on the right side of the players' own score. If no material
   is as good, vanilla's gear is rolled until it is. Axes are measured against an iron axe, as a mob strikes as fast with
   everything.

The rolls are drawn then and there, and the core doesn't draw again as the piece falls. The farm limit is asked for through
`Mobs.earnsLoot`.

## How a mob gets one

1. **By chance**, once on entering the world. See the [spawn table](../mods/occupations/README.md#where-they-are).
2. **By another mod**, through the core (below): a place, a squad.
3. **By command.**

Never: babies, bosses, creatures of a boss's fight, and mobs with a tier.

What the mob already holds stays if it is of a kind in the kit, so an axe enchanted for a raid isn't lost. Armor and a captain's
banner always stay; only empty slots are filled. What it once picked up from a player and holds is dropped, not deleted. Only mobs of the
tag `slop_occupations:shows_armor` get armor, because a player must see what makes a mob tough.

Only the final armor draw gets a chance at a trim and a separate chance per free gem slot. The chances
scale with Fortune’s nearby score relative to iron. The core’s workbench tabs supply slot counts and write
the gems. Kept items and signatures skip this step. Drops use the same stacks and chances as before.

## How it keeps and loses it

- The ID and spent fight allowances are saved with the mob. Gear is drawn once and saved by the game. Skills start whenever the mob enters
  the world, so a changed file applies to old mobs too, after `/reload` at once.
- A file that is gone leaves an ordinary mob with its gear. If the file comes back, so do the skills.
- A mob that turns into another keeps it if the file lists the new kind, else it is lost. The gear goes the game's way.
- Switched off in the settings, nobody gets one, and those who have one behave as in vanilla until it is on again.

## Skills and the mob's own mind

A skill is added beside what the mob does by itself, and is removed without a trace. Only the crossbow goal of illagers is swapped
for one that reaches further, as two of them would keep making the mob forget its target.

| Skill | Mobs with goals (illagers) | Mobs with a brain (piglins) |
|---|---|---|
| `melee` | Gets the attack for close combat if it has none | Has it already |
| `ranged` | Crossbow from `to` blocks, backs off below `from` | The same, inside the brain's own fight |
| `defend` | Goes for whoever hurt a friend within `radius` | Piglins call each other already |

Digging, gliding and brewing use action goals and share the rules in `Fight`. The server saves each allowance
and the next allowed time. After 200 ticks without an enemy the allowance can refill. `MiningSite` checks the block
and server permissions on each tick. A zero mining limit leaves the pause and target checks in force. Fireworks change crossbow ammunition and aim for the shooter. A marker on
the rocket keeps a direct hit from breaking fragile blocks even if the shooter has gone.

The `alarm` skill reserves movement and looking for the scout. On piglins it suspends the
brain tick, including fighting and barter, while leaving conversion alone. Gold armor still
works outside. The server saves the dimension and position of one explicitly assigned floor
lever and whether the scout has seen an enemy. Reloading restarts the warning at the lever.
Changing occupation clears the assignment. After the horn the scout stays put.

The lever is the interface to the place. Wire it to gates, lamps or another redstone circuit.
The skill neither searches for switches nor spawns mobs. The [gate example](../mods/occupations/README.md#try-a-gate)
uses hoglins already in a pen. The POI engine has gate markers but does not yet assign
occupations or alarms (#487). The Nether castle and its actual wiring await #488.

Other trades leave raids, bartering, fear of zombified piglins and the calm that gold brings untouched. That a castle attacks in spite of gold
is up to the place (#487).

## Two mods that don't know each other

Mob Affixes asks `Occupations.lineup` before adding a new entity to its section. A chosen guard skips the roll.
For eligible mobs with `match_tiers`, the first part of the roll gives a tier and an equally large part gives a trade.
For structures and natural spawns in manned places, raise trades to `place_percent` of the
untiered share if larger, up to half of all spawns.
Above half, each rolled tier has the same chance of giving way to a trade so the tier proportions stay intact.
The temporary `decided` attachment prevents a second occupation draw.

`Ranks` reads `slop_rank` by original entity ID. It supplies one replacement with the original UUID and
position. Only one entity enters the section. Mob Affixes checks room for both bodies and rolls keywords for
the final kind. Its saved `substitute` flag filters the evoker’s own loot table even after a restart.
With no match the original two rolls apply. A trade and a tier still exclude each other.

## The shared part in the core

Two small classes in `api.mob`. Without the mods behind them they answer "none".

```java
Occupations.give(mob, id);      // whether it has it now; never without Slop Occupations
Occupations.of(mob);            // Optional<ResourceLocation>
Occupations.CHANGED.register((mob, before, now) -> ...);

Mobs.hasTier(mob);              // asked by Slop Occupations, answered by Mob Affixes
Mobs.spawnReason(mob);          // how a mob is coming into the world, until it is there
```

- `give` works before and after a mob enters the world. Before, call it after `finalizeSpawn`, which hands out vanilla's gear.
- `of` keeps answering when the file is gone or the mod is switched off, so that a place or a tier roll doesn't
  mistake the mob for an ordinary one.
- `CHANGED` tells of every change, also of a loss by turning into another mob. It doesn't fire when a saved mob is loaded.

## What players see

Only the ID of an occupation is told to players' games, through Fabric's attachment sync. Everything else follows from it
and from what the game says anyway: gear, a swing, a drawn crossbow.

- **Who is drawn anew.** `Workers` is asked for each mob. It has an answer for those with an occupation whose kind has a
  body in `looks.json`. All others, tiers too, keep their renderer.
- **The body** is the bones of a player without the game's boxes, so the game's own armor layer works, and with it every
  mod that draws armor through Fabric. Its boxes come from files. Each knows with which pieces of armor it is there, and
  how it moves with the depth of a helmet or chestplate.
- **How deep armor is** nobody has to say: `Depths` draws a piece once into a list of faces and measures those. Once for
  each kind of piece, until the resources are loaded anew.
- **The rare body** follows from the mob's UUID and the server's setting, so all players see the same one and nothing is
  saved.
- **Movements** are clips, one on top of the other: standing or walking, getting ready, a strike or a shot. They are only
  looks. The game hurts at the start of a swing, so the pose before it is already drawn back, and the blade is down two
  ticks later. A wind-up that a player can read needs the moves of #547.
- **Elbows and knees** bend through the core's `Limbs`, if Slop Combat is there. Without it an arm points to where the hand
  would be.

One source for each look: `art/people.mjs` and `art/trades.mjs` draw, `art/export.mjs` writes the files.

## Left for later

| Issue | Where it fits in |
|---|---|
| #547 fighting like players | A skill type with a level. Heavy weapons strike as fast as light ones until then, so a hammer hits hard |
