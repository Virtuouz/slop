# Slop Armor

Tiers, rarity, effects and gems for armor, vanilla's and other mods', and a workbench that sets the
gems. **It is in development.**

For Fabric on Minecraft 1.21.1. The server and every player need it. It works without the other Slop
mods. Fabric API is required, and the Slop core is included.

It adds the [gems](#gems) and the [armor workbench](#armor-workbench), but no armor. Armor that never
rolled stays exactly as it was, and rolled armor keeps its look, durability, enchantments, trim and
abilities; the roll only adds. It is kept in the item's vanilla custom data, so without this mod the
armor is still there.

With Slop Combat, armor also has a [weight](#weight), rolled or not.

## Tiers

| Tier | Which armor | Armor points |
|---|---|---|
| I, II | Leather to iron, and diamond | its own |
| III | Netherite, and other mods' armor that protects as well | its own |
| IV | Found only | 0.5 more on each piece |
| V | Found only | 1 more on each piece |

Toughness stays the item's own. Vanilla's armor bar is full with netherite and can't show more, so
the tooltip says what a piece is worth. These points help against hard hits. Damage a full set lets
through:

| Hit | III | IV | V | III with Protection IV | IV with it | V with it |
|---|---|---|---|---|---|---|
| 10 | 2.8 | 2.0 | 2.0 | 1.01 | 0.72 | 0.72 |
| 20 | 7.2 | 5.6 | 4.0 | 2.59 | 2.02 | 1.44 |
| 40 | 20.8 | 17.6 | 14.4 | 7.49 | 6.34 | 5.18 |
| 60 | 40.8 | 36.0 | 31.2 | 14.69 | 12.96 | 11.23 |

Armor of another mod counts by its armor points and toughness together, compared with vanilla's
piece for the same slot. A smithing upgrade keeps the roll and raises the tier.

## When armor rolls

Anything rolls that is worn as armor and gives armor points. Elytra, heads, shields and animals'
armor don't. Once in an item's life:

| It comes from | Chance to roll |
|---|---|
| Chests, vaults, archaeology | 25% |
| Fishing | 25% |
| A trade, as you take it | 25% |
| Crafting or a crafter, as it is made or taken; Rare at most | 25% |
| A mob that came with it | 10% |
| A boss | 100% |

Armor you already have, armor from `/give` or the creative menu, and armor a mob picked up never
draws. Rarities come up as Common 45%, Uncommon 30%, Rare 15%, Epic 8% and Legendary 2%, with 0, 1,
2, 2 and 3 effects. Epic armor has one gem slot, Legendary two.

**Tiers IV and V** have two sources, both much rarer than weapons of these tiers:

- A boss that gives weapons of tier V gives a piece as well, 10% of the time. This is any boss that
  asks the core for such a reward, such as the Nether Star bosses of Mob Affixes.
- The chests of ancient cities, bastion treasure rooms and end cities hold one 1% of the time.

`/sloparmor give <tiers> [type]` (operators) gives one: tiers such as `5` or `4-5`, and as type
`slop_armor:head`, `chest`, `legs` or `feet`.

## Re-roll at an anvil

Armor on the left, 8 amethyst shards on the right: for 10 levels it gets a new rarity and new
effects, of every rarity, the first time too. Tier, enchantments, trim, name and wear stay. The
result shows `???` until you take it. Damaged armor with its own repair material is repaired
instead. Gems without a slot in the new rarity break, and the tooltip warns first.

Grid repair and the grindstone refuse combinations that would lose a roll.

## Armor workbench

Crafted from two iron ingots, a piece of leather and five cobblestone, blackstone or cobbled
deepslate (ingot, leather, ingot in the top row, three stones under them, two as legs). A pickaxe
mines it quickest.

A leather-topped table on a stone foot, with an armor stand, a plate stake and a jeweler's lamp.

It sets gems: put rolled armor in the upper slot and a gem in the lowest one, pick a gem slot and
press Set. The piece as it will be lies next to the text; point at it for its tooltip. A gem that is
already in that slot breaks, and the screen says so first. A piece can't hold the same gem twice,
and a gem goes only into the kinds of gear it is for. A gem costs nothing but itself, and everything
else about the piece stays, as written in the [core's README](../../core/README.md#benches).

With [Slop Weapons](../weapons/README.md) it takes weapons too, and the weapon workbench takes armor.

## Effects

Effects change how you move and fight; none of them prevents death. Each costs a little protection,
0.1 to 0.2 armor points, at most 0.6 on a piece. The tooltip shows it. The same effect on a second
piece counts half.

| Effect | Slots | What it does |
|---|---|---|
| Nape Eyes | Head, chest | A hit from behind makes every enemy within 16 blocks glow for 4 to 8 s. Rests 8 s |
| Held Breath | Head, chest, feet | While you sneak without moving, enemies notice you from 36% to 71% less far, until you move or strike |
| Rib Burst | Head, chest | A hit that takes 20% of your health throws every enemy within 3.5 blocks back. Rests 8 s |
| Rooted | Chest, legs | While you stand still you are pushed 50% to 100% less, until you move |
| Long Shanks | Legs, feet | You step 0.4 to 0.6 blocks higher, so onto a full block |
| Fresh Blood | Head, legs | After a kill you are 15% to 31% faster for 4 s |
| Gravefall | Legs, feet | Landing from 4 blocks or more slows every enemy within 3.5 blocks by 30% to 60% for 3 s. The fall hurts as always |
| Cold Trail | Feet | Sprinting leaves a trail for 3 s that slows enemies on it by 20% to 40% |

- Enemies are hostile mobs, whatever is after you, and whoever just hit you. Never villagers or your
  pets, and other players only where PvP is allowed.
- Standing still counts after 1 s.
- While something else holds your body, such as a possession in Slop Bosses, none of this goes off.
- A trail lasts its time, also when you die or change worlds, and goes when you leave the game.
- Mobs and armor stands can wear rolled armor. They get its armor points, less what the effects
  cost, but not the effects.

## Gems

Epic armor has a slot for one gem, Legendary for two. Any gem goes into any piece. A gem changes how
you fight and never prevents death. At most two work at once on everything you wear
(`armor_gems` in `config/slop_core.json`), and the same gem works once.

| Gem | What it does |
|---|---|
| Dead Man's Leap | You can jump once more in the air. Until you stand again, every hit on you does 25% more. It doesn't break a fall: the way down before the leap still counts |
| Patient Shell | For every 3 s without attacking a plate grows around you, up to three. Each takes a third off one hit. Your own attack breaks them all, also a miss or a shot |
| Old Grudge | Whoever hit you last does 30% less to you for 6 s, and meanwhile everyone else 15% more |
| Coffin Sleep | Sneak twice quickly: you stand stiff for 2 s, can't move, strike or use anything, and hits do 60% less. Then it rests 12 s. Whatever grabs or possesses you wakes you |
| Spider's Patience | Sneak against a wall in the air to cling to it, and jump to leap off. You have 3 s until you stand again, and each hold costs at least one |
| Swallowed Arrow | Every 8 s, a shot that hits you does half its damage. Your next hit within 10 s gives the other half to whom you strike |
| Gallows Thread | Sneak and press the skill key (V): a thread pulls you to the block you look at, up to 12 blocks away, in at most 1 s. A hit on the way cuts it. Then it rests 10 s |
| Shared Vein | You take a third of what friends within 8 blocks lose, only while you have more than half your health and never below it |

- "Hit" means damage by someone. Falling, fire, hunger and poison are none.
- Friends are in your team, or, if neither of you has one, all who haven't hurt each other for a
  minute. What you take for a friend counts as their attacker's.
- Sneaking and the skill key reach only Gallows Thread while it works, and nothing on your weapon.
  Slop Weapons brings the key; without it Slop Armor has one of its own.
- Rests belong to you, not to the piece. Changing armor or leaving the game doesn't end them.
- Everyone sees the gems on your armor. One that sleeps is dark. Each has its own color and cut,
  in a setting of plain dark metal.

**Where they are found:** most places have only some of the gems.

| Chests | Chance | Gems |
|---|---|---|
| Ancient city, bastion treasure room, end city, stronghold library | 10% | All |
| Mineshaft | 5% | Spider's Patience |
| Desert pyramid | 8% | Coffin Sleep, Dead Man's Leap |
| Dungeon, nether fortress | 6% | Patient Shell, Dead Man's Leap |
| Pillager outpost, jungle temple | 8% | Swallowed Arrow, Old Grudge |
| Woodland mansion, a shipwreck's treasure | 10% | Gallows Thread, Old Grudge |
| Other bastion chests | 5% | Shared Vein, Patient Shell |

`/sloparmor gem <gem> [place]` (operators) sets one in the armor you hold.

## Weight

Only with [Slop Combat](../combat/README.md). Without it, weight does nothing and isn't shown.

| | Light | Medium | Heavy |
|---|---|---|---|
| Armor | Leather, chainmail | Netherite and everything not listed | Iron |
| A roll costs | 20% less stamina | | 30% more |
| Stamina starts to come back | 30% sooner | | |
| A weapon's block lets through | | | 25% less, so 30% of a hit instead of 40% |
| A block costs | | | 20% less, also with a shield |
| Knockback resistance | | | 30% more |
| Armor points | 10% less | | |

- **The worn pieces count together:** three more light than heavy pieces are light armor, and the
  other way round. Medium pieces and empty slots count for neither.
- **Medium changes nothing.** A roll goes as far and as fast in every armor.
- **Changing armor** neither gives nor takes stamina. How soon it comes back goes by what you wore
  when you last used some.

What the weights are worth, if all three had netherite's armor and toughness before the 10%:

| | Light | Medium | Heavy |
|---|---|---|---|
| Rolls in a row | 5 | 4 | 3 |
| Damage in a minute, rolling away from everything | 41.8 | **34.3** | 61.8 |
| blocking everything | 105.9 | 83.8 | **69.0** |
| rolling from hard hits, blocking the others | 67.3 | 53.5 | **48.1** |
| rolling, with heavy attacks | **58.5** | 96.2 | 103.0 |
| blocking, with heavy attacks | 120.1 | 107.7 | **90.5** |
| both, with heavy attacks | **89.1** | 104.4 | 101.2 |

Measured by the test `WeightFightGameTest` with a made-up boss: a hit of 14 or 28 every 1.8 seconds,
one in six can't be blocked, the player misses every sixth, blocks are never perfect, and there are no
enchantments. "With heavy attacks" is one after every other hit. Each number is the average of six
fights that start at different hits. Leather and iron themselves protect less than netherite, so
players in them take more than this.

## Tooltips

The roll's lines come under the name. With [Slop Tooltips](../tooltips/README.md) the tooltip is
short and shows its details while Shift is held, and rolled armor gets the same frames as weapons: a
style `slop_armor:tier/5` for tier V, else `<namespace>:rarity/<name>`.

## Settings

`config/slop_armor.json`, applied by `/slop reload`. Armor that is worn follows once it is put on
again.

| Setting | Default | |
|---|---|---|
| `enabled` | `true` | Off, nothing new rolls. Rolled armor keeps its roll |
| `tiers` | | `tier_4_armor` (0.5), `tier_5_armor` (1), `weights` (how often I to V come up where a range is asked for), `boss_chance` (0.1), `deep_chests` (loot tables, applied by `/reload`), `deep_chest_chance` (0.01) |
| `effects` | | `armor` (5; an effect's share times this is what it costs), `max_share` (0.12, the most a piece pays), `still_seconds` (1), `fall_blocks` (4), `heavy_hit` (0.2) |
| `chest_chance`, `fishing_chance`, `trade_chance`, `mob_chance`, `boss_chance`, `crafted_chance` | see above | |
| `crafted_max_rarity` | `rare` | |
| `weight` | | `enabled` (`true`), `pieces` (3), and for `light` and `heavy`: `roll_cost`, `stamina_delay`, `block_leak`, `block_cost` and `armor`, where 1 changes nothing, and `knockback_resistance`, which is added (0) |
| `excluded` | `[]` | Item IDs or mod IDs that never roll |
| `gems_per_piece` | 2 | |
| `gem_chests` | see [gems](#gems) | Loot tables, and the table with gems that each also rolls. Applied by `/reload` |
| `reroll_materials`, `reroll_levels` | 8, 10 | |

## For data packs

**Item tags:** `slop_armor:no_roll` never rolls. `slop_armor:reroll_material` is what the anvil takes.
`slop_armor:found/1`, `found/2` and `found/3` are what loot picks from; tiers IV and V are pieces of
`found/3`, raised.

`slop_armor:weight/light` and `weight/heavy` say how heavy a piece is; in neither or both it is medium.

**Loot tables** use the function `slop_armor:armor`, which replaces the entry's item. `type` may be
left out:

```json
{ "type": "minecraft:item", "name": "minecraft:netherite_helmet",
  "functions": [ { "function": "slop_armor:armor", "tiers": [4, 5], "type": "slop_armor:head" } ] }
```

What a deep chest holds is the loot table `slop_armor:deep`. Those with gems are in
`slop_armor:gems/`. Their function `slop_armor:gem` picks one of `gems`, or of all if that is left out,
by the gems' `weight`.

**Rarities** are `data/<pack>/slop_armor/rarity/<name>.json`, **effects**
`data/<pack>/slop_armor/effect/<name>.json`, read when the world starts. A file with a mistake is
skipped and the log names it. Effects are written like [those of weapons](../weapons/README.md#own-effects),
with the slots they may roll on:

```json
{ "trigger": "slop_armor:land",
  "actions": [ { "type": "slop_armor:around", "radius": 3.5,
    "actions": [ { "type": "slop_weapons:slow", "amount": "$strength", "seconds": 3 } ] } ],
  "price": { "type": "slop_weapons:per_unit", "points": 0.33 }, "maximum": 0.6,
  "share": [0.02, 0.04], "slots": ["legs", "feet"], "weight": 10 }
```

The strength is `share` × 5 / `points`: here 0.3 to 0.6. All of the weapons' triggers, conditions and
actions work. Armor adds:

| Part | Choices (`slop_armor:`) |
|---|---|
| `trigger` | `hurt_from_behind`, `heavily_hurt`, `stand_still` and `sneak_still` (again every half second), `land`, `sprint` (every half second) |
| `actions` on a target | `reveal` (`amount` in seconds), `shove` (`amount`) |
| `actions` on the wearer | `root` (`amount`), `hide` (`amount`), `quicken` (`amount`, `seconds`) |
| `actions` that hold others | `around` (`radius`, `actions`), `trail` (`seconds`, `actions`) |

**Gems** are `data/<pack>/slop_armor/gem/<name>.json`:

```json
{ "behavior": { "type": "slop_armor:patient_shell", "seconds": 3, "plates": 3, "part": 0.3333 },
  "color": "#E6D48A", "weight": 10, "model": 2, "slots": ["head", "chest", "legs", "feet"] }
```

| `behavior` (`slop_armor:`) | Numbers |
|---|---|
| `dead_mans_leap` | `speed` (blocks a tick), `more_damage` |
| `patient_shell` | `seconds`, `plates`, `part` |
| `old_grudge` | `seconds`, `less`, `more` |
| `coffin_sleep` | `seconds`, `less`, `rest` |
| `spiders_patience` | `seconds`, `up`, `away` (blocks a tick) |
| `swallowed_arrow` | `rest`, `part`, `seconds` |
| `gallows_thread` | `range`, `seconds`, `rest` |
| `shared_vein` | `range`, `part`, `kept` (the part of the health that is never touched) |

`color` is the gem's on armor and of its name. `model` (1 to 8, 0 for a plain stone) is its item,
its cut and what shows inside it; a resource pack gives other numbers an item in
`slop_armor:item/gem`. The item is `slop_armor:gem[slop_armor:gem="<pack>:<name>"]`.

A trail in a trail's own actions does nothing, as it would never end.

A roll is stored as `slop_armor:roll` in the item's custom data:

```
/give @s netherite_boots[custom_data={"slop_armor:roll":{tier:5,rarity:"slop_armor:rare",effects:[{id:"slop_armor:gravefall",share:0.03d}]}}]
```
