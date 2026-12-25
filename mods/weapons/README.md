# Slop Weapons

Weapons with random effects whose total power is still known, shown as tier I to V. **It is in
development: there are three weapons with seven effects, three gems and one named weapon. Only bosses of
Mob Affixes drop these three yet; vanilla's and other mods' weapons roll too.**

For Fabric on Minecraft 1.21.1. The server and every player need it. It works without Slop Combat
and gets better with it. Fabric API is required, and the Slop core is included.

## The score

The total power of a weapon is a score from 0 to 1, shown as tiers I to V in equal fifths. Tier II
is about diamond, III about netherite and V about 1.5 times netherite. Effects and some parts are
paid for out of the damage, at most 40% of it. Score and tier describe the weapon without
enchantments.

## The weapons

Sword, dagger and hammer are in the Combat tab. A weapon given without anything else is tier I:

```
/give @s slop_weapons:hammer
/give @s slop_weapons:hammer[slop_weapons:weapon={score:0.72,rarity:"slop_weapons:rare",material:"slop_weapons:bone",blade:"slop_weapons:maul_head",handle:"slop_weapons:long_handle"}]
```

The parts, each rolled as often as the other. The materials are `bone` and `iron`.

| Weapon | Blades | Handles |
|---|---|---|
| Sword | `straight_blade`, `cleaver_blade` (slower, harder) | `short_grip`, `long_grip` (+0.25 reach, costs 4% power) |
| Dagger | `shiv_blade`, `hook_blade` (slower, harder) | `short_grip`, `long_grip` |
| Hammer | `maul_head`, `grave_slab` (slower, harder) | `long_handle` (+0.5 reach, costs 6% power), `short_haft` |

- The hammer is two-handed: while it is in the main hand, the off hand does nothing.
- With Slop Combat each has its own moveset, attached by data files in
  `data/slop_weapons/slop_combat/weapon/`.
- They take enchantments, see below.
- At 0 durability a weapon stays, but does 1 damage until it is repaired at an anvil with its
  material. A weapon without a material can't be repaired that way.

## Enchantments

The enchanting table, books at the anvil (a librarian's too), two weapons of one kind at the anvil
and `/enchant` work. Fitting are Sharpness, Smite, Bane of Arthropods, Fire Aspect, Knockback,
Looting, Unbreaking, Mending, Curse of Vanishing, and what other mods add for swords. Sweeping Edge
does nothing with these weapons and doesn't fit; nor do the mace's enchantments. A data pack takes
more out with the enchantment tag `slop_weapons:unfit/sword`, `unfit/dagger` or `unfit/hammer`.

A damage enchantment is worth the same on every weapon: what it adds on a vanilla sword, times
1.6, times the type's damage factor, divided by the attack speed. Sharpness V adds 3 to a sword,
2.16 to a dagger and 6.6 to a hammer per hit. This holds for other mods' enchantments that add to a
hit, with and without Slop Combat. A broken weapon gains nothing. The details of the tooltip show
the damage with them, right under the enchantments. A language names an enchantment's targets with
`tooltip.slop_weapons.enchanted_damage.some.<namespace>.<enchantment>`. An
enchanted weapon's name keeps the color of its rarity instead of vanilla's color for enchanted
items; a name from the anvil is shown as vanilla shows it.

Enchantments stay when repairing, at the workbench and in a re-roll. The grindstone removes them
and leaves the rest of the weapon; it won't combine two weapons. Combining two at the anvil keeps
the left one's roll and gems, and the right one is used up with its own.

Found weapons are plain. `found_enchant_levels` in the config (0, up to 50) enchants those from
loot tables and boss rewards as an enchanting table of that level would.

## Looks

The weapons were never made, they grew: a spine, a jaw, a fang, a talon, a ram skull, a rib cage.
Each blade and handle has its own shape, the material gives the color, and they grow with the tier:
thorns at II, an eye that opens at III, veins at IV, a second eye and feelers at V.

A data pack's new blade or handle shows as a plain blank until a resource pack draws it, and a new
material takes the `color` in its data. How to change or add looks is in [art](art/README.md).

### Size in the hand

A weapon is held raised, so that it shows from the front and side. How large it looks there is its
size; reach, damage and hit areas don't change, nor does the first person view or the inventory.

| Size | Sword and hammer | Dagger | Who has it |
|---|---|---|---|
| `slop_weapons:normal` | 1 | 1 | tiers I to III, and every dagger |
| `slop_weapons:large` | 1.35, tier V 1.45 | 1.25, tier V 1.34 | swords and hammers of tiers IV and V |
| `slop_weapons:huge` | 1.7 | 1.5 | nothing by itself; it waits for named weapons |

At normal size tiers IV and V are still 10% and 15% larger. A size takes the place of that extra in
the third person, and says itself what a tier has on top: large gives tier V a little more than
tier IV. The first person view keeps the 10% and 15%.

A weapon's size is the one on the item, else its weapon type's for its tier (`sizes` in
`weapon_type`, such as `{ "4": "slop_weapons:large" }`), else normal. On the item it is the
component `slop_weapons:size`, such as `/give @p slop_weapons:sword[slop_weapons:size="huge"]`.
`/slopweapons size <size>` sets it on the weapon in your main hand (`default` removes it), and a
named weapon's file and the loot function take `size`.

A size is a file, `data/<pack>/slop_weapons/size/<name>.json`, with a `factor` and, if some weapons
differ, `items`. `tiers` multiplies the factor for a tier's weapons:
`{ "factor": 1.35, "items": { "slop_weapons:dagger": 1.25 }, "tiers": { "5": 1.075 } }`. A size that
isn't there counts as normal, and the log says so once.

## Rolled weapons

`/slopweapons give <tiers> [type]` (operators) gives you a new weapon. `<tiers>` is one tier such as
`4` or a range such as `4-5`, and `[type]` a weapon type such as `slop_weapons:hammer`.

The score is spread evenly over the asked tiers. Type, rarity, blade and handle are picked by the
`weight` in their data, and the material evenly among those with something to repair them.
Rarities come up as Common 45%, Uncommon 30%, Rare 15%, Epic 8% and Legendary 2%.

Loot tables use the function `slop_weapons:weapon`, which replaces the entry's item. `type` may be
left out or `"any"`:

```json
{ "type": "minecraft:item", "name": "slop_weapons:sword",
  "functions": [ { "function": "slop_weapons:weapon", "tiers": [4, 5], "type": "any" } ] }
```

The function and the request also take `named`, the ID of a named weapon; the tiers then don't count.
Other Slop mods ask for weapons through the core's `LootRequests`.

## Named weapons

A named weapon is a fixed recipe. It can't be re-rolled at the anvil, and the workbench doesn't swap
its blade or handle. Its gem slots are yours to fill.

**Gravemaker** is a hammer (Legendary, tier V, Grave Slab, Long Handle, bone). Its effect, Shallow
Grave, goes off on every fifth hit on the same enemy: a mob is pinned where it stands for 2 s; a boss
takes 30% more damage from that hit and 20 stagger (stagger needs Slop Combat).

- A hit counts when it does damage: not when it is blocked, dodged or swallowed by armor, and without
  Slop Combat only with a fully ready swing. Effect damage is no hit.
- Another enemy starts the count over. Others caught in the same swing as the counted one don't.
- The count shows on the action bar, such as `Shallow Grave ●●●○○`.

With Mob Affixes, a Gravelord's weapon is Gravemaker 10% of the time at Netherite and 25% at Nether
Star (its `rewards` setting). `/slopweapons named slop_weapons:gravemaker` (operators) gives one.

Data packs add their own as `data/<pack>/slop_weapons/named/<name>.json`:

```json
{ "type": "slop_weapons:hammer", "score": [0.9, 0.97], "rarity": "slop_weapons:legendary",
  "blade": "slop_weapons:grave_slab", "handle": "slop_weapons:long_handle", "material": "slop_weapons:bone",
  "effects": [ { "id": "slop_weapons:gravemaker", "share": 0.15 } ],
  "name": { "translate": "named.slop_weapons.gravemaker" },
  "lore": { "translate": "named.slop_weapons.gravemaker.lore" } }
```

`score` is the range it is rolled from, `lore` may be left out, and parts and effect shares together
may not exceed `max_share`. A recipe that names something missing is reported in the log and gives
nothing. An effect only for named weapons has `"weight": 0`.

## Weapon workbench

Crafted from two iron ingots, a piece of leather and five planks (two ingots and the leather in the top row, three
planks under them, two planks as legs). An axe mines it quickest.

Put a weapon in the upper slot and its material in the lower one, choose Blade or Handle, pick a
part and press Swap. The old part breaks, and the swap takes 4 of the weapon's material. Score,
rarity, effects and gems stay; damage, speed, reach and the effects' numbers are worked out again.
The line under the slots says why something can't be done. A weapon without a material, such as one
from a plain `/give`, can't be reworked. Next to it lies the weapon as it will be; point at it for
its tooltip.

With [Slop Armor](../armor/README.md) the workbench takes rolled armor too, and the armor workbench
takes weapons. What an item keeps is written in the [core's README](../../core/README.md#benches).

## Vanilla's and other mods' weapons

Their melee weapons roll a rarity, effects and gem slots too. They keep their look, damage, speed,
durability, enchantments and abilities; the roll only adds.

**Which:** anything that doesn't stack and hits harder than a bare hand, such as swords, axes and the
mace. Pickaxes, shovels and hoes don't roll, and bows, crossbows and tridents don't yet.

**When,** once in an item's life:

| It comes from | Chance to roll |
|---|---|
| Chests, vaults, archaeology | 25% |
| Fishing | 25% |
| A trade, as you take it | 25% |
| Crafting or a crafter, as it is made or taken; Rare at most | 25% |
| A mob that came with it | 10% |
| A boss | 100% |

A weapon that comes up empty stays exactly as vanilla makes it. Weapons you already have, ones from
`/give` or the creative menu, and ones a mob picked up never draw. The result slot of a crafting
grid or a trade says that the weapon may roll. The anvil rolls any of them, the first time too, for
the price of a re-roll and with every rarity.

- **Tier** follows the weapon's damage and speed: about II for diamond and III for netherite. A
  smithing upgrade keeps the roll and raises the tier.
- **Effects** work at half the strength of ours, because the damage isn't reduced for them.
  Featherweight is either on or off, so it can't work at half: it works fully and rolls half as
  often instead (its `weight` times `effect_power`). The gem works fully.
- **Kind,** for which effects fit: the item tag `slop_weapons:kind/sword`, `kind/dagger` or
  `kind/hammer`, else how Slop Combat swings it, else its tags, damage and speed.
- Gems are set at the workbench. Parts can't be swapped.
- Enchanting and repairing work as always. Grid repair and the grindstone refuse combinations that
  would lose a roll.
- The roll is kept in the item's vanilla custom data, so without this mod the weapon is still there.

In `config/slop_weapons.json`, under `other_weapons`: `enabled`, `chest_chance`, `fishing_chance`,
`trade_chance`, `mob_chance`, `boss_chance`, `crafted_chance`, `crafted_max_rarity` (`uncommon` or
`rare`), `effect_power` (0.5), `excluded` (item IDs or mod IDs) and `kinds` (item or mod ID to weapon
type). Items in the tag `slop_weapons:no_roll` never roll. Turning it off stops new rolls; rolled
weapons keep theirs. An effect's own `other_weapons` number scales it further.

## Tooltips

With [Slop Tooltips](../tooltips/README.md) installed, a weapon's tooltip shows its name, tier and
rarity, damage and speed, and the names of its effects and gems. Holding Shift adds what they do
with their numbers, its parts, material and lore. Without it everything shows at once, as vanilla
draws it, with long lines wrapped to fit the screen.

Rolled weapons, vanilla's and other mods' too, get a frame for their rarity, and tier V and the
named weapons one that moves (`animate` in Slop Tooltips' settings stops it). The frames are
ordinary tooltip styles in `assets/slop_weapons/tooltip_styles`, so a resource pack can change
them. A weapon wears the first of these that exists:

| Style | For |
|---|---|
| `<namespace>:named/<name>` | The named weapon with this ID |
| `slop_weapons:tier/5` | Tier V |
| `<namespace>:rarity/<name>` | The rarity with this ID |

`node mods/weapons/art/tooltips.mjs` draws them.

## Effects

A rolled weapon gets as many effects as its rarity says. Their cost comes out of its damage, so
stronger effects mean a little less damage and the tier stays the same. They work while the weapon
is in the main hand, and the tooltip names each one with its numbers.

| Effect | What it does | Numbers on a tier III weapon |
|---|---|---|
| Bleeding | Each hit does damage over 3 s, up to 6 stacks. Not on skeletons, golems and others without blood | about 1 damage per sword hit |
| Grave Chill | 20% chance on a hit to slow for 3 s, half as long on bosses | 26% to 43% slower |
| Opportunist | More damage to enemies in a weak state or below 30% health | about +2 to +3 per sword hit |
| Vitality | More health | +2 to +4 health |
| Swiftness | More movement speed, at most 10% | +5% to +9% |
| Last Breath | A kill with the weapon heals | 1.5 to 2.5 health |
| Featherweight | A two-handed weapon is held in one hand, so it can be one of a [pair](../combat/README.md). Only two-handed weapons roll it, and only with Slop Combat | on or off; takes 15% to 20% of the budget |

- Without Slop Combat only a fully ready swing counts as a hit, so fast clicking sets off nothing.
- Damage from an effect ignores armor and never sets off an effect, so a kill by bleeding doesn't
  heal.
- Effects never harm villagers or your own pets, and other players only where PvP is allowed.
- Health that goes with a weapon comes back if you take it in hand again within 3 s.
- An effect that needs a mod that isn't there, or any effect of a broken weapon, is asleep: the
  tooltip says why, and it costs no damage.
- The "weapon skill" key (V) is for effects from data packs or other mods; none of the seven uses it.

### Own effects

`data/<pack>/slop_weapons/effect/<name>.json` combines a trigger, conditions and actions:

```json
{ "trigger": "slop_weapons:hit", "chance": 0.2,
  "conditions": [ { "type": "slop_weapons:target_has_blood" } ],
  "actions": [ { "type": "slop_weapons:slow", "amount": "$strength", "seconds": 3 } ],
  "price": { "type": "per_unit", "points": 3 }, "maximum": 0.6,
  "share": [0.06, 0.1], "types": "#slop_weapons:any", "weight": 10 }
```

| Part | Choices (`slop_weapons:`) |
|---|---|
| `trigger` | `hit`, `kill`, `hurt`, `use`, `target_exposed`, `while_held` (`seconds`), `every_n_hits` (`n`, `same_enemy`); with Slop Combat also `heavy_hit`, `block`, `perfect_block`, `roll` |
| `conditions` | `target_has_blood`, `target_exposed`, `target_health_below` (`fraction`), `any_of` (`conditions`) |
| `actions` | `damage_over_time` (`amount`, `seconds`, `max_stacks`), `slow` (`amount`, `seconds`), `bonus_damage` (`amount`), `heal` (`amount`), `extra_hit_damage` (`fraction`), `pin` (`seconds`; bosses are only slowed), `stagger` (`points`), `if_boss` (`then`, `otherwise`: actions) |
| `price` | `damage_per_second` (`uptime`, default 1), `per_unit` (`points`) |

`"$strength"` is what the weapon's share pays for. A stat boost has `attribute` and `operation`
instead of trigger, conditions and actions, and `"one_handed": true` in their place makes a
two-handed weapon one-handed (only such weapons roll it). `cooldown` (seconds), `maximum` and `requires` (a mod
ID) may be added. A weapon type of your own gets effects once it is in the weapon type tag that
`types` names. The entity tags `slop_weapons:bloodless` and `slop_weapons:bosses` can be extended.
Effect and gem files may name `slots`, where they can be; without it they are for weapons. The
[core's README](../../core/README.md#gear) says how gear of other mods uses them.

Other mods add triggers, conditions, actions and prices through
`io.github.virtuouz.slop.core.api.gear.effect`.

## Re-roll at an anvil

Put a weapon on the left and 8 amethyst shards on the right. For 10 levels you get the same weapon
with a new rarity and new effects. Tier, exact score, type, parts, material, name and wear stay.

- The result slot shows `???`: nothing is rolled until you take the weapon, so there is no looking
  first. Each roll is as likely as for a new weapon, so you may get the same or a worse one.
- The price is the same every time. Weapons never gather vanilla's repair cost, so repairing them
  doesn't get dearer either. Renaming in the same step costs 1 level more.
- A damaged weapon with its repair material is repaired, not re-rolled.
- Named weapons and weapons with damaged data are refused.
- Gems without a slot in the new rarity break. The tooltip of the result warns first.

The price is the item tag `slop_weapons:reroll_material` and two settings below.

## Gems

Gems change how you fight. They don't count toward the tier. Epic weapons have one gem slot and
Legendary weapons two.

| Gem | What it does |
|---|---|
| Blood Debt | Damage you take is held back for 4 s. Your hits pay it off with half of what they deal. What is left then hits at once and can kill |
| Left-Behind Shade | The weapon skill key (V) leaves your shade where you stand. Press it again within 6 s to go back to it, at most 16 blocks away. Then it rests 12 s |
| Giant's Grip | Its weapon is held in one hand, so a two-handed one can be one of a pair. It works from either hand, doesn't count toward the two at work, and each weapon needs its own. Only found with Slop Combat |

- **Setting:** at the weapon workbench, choose the Gems tab, put the gem in the lowest of the three
  slots, pick a gem slot and press Set. A gem that is already there breaks; the screen says so
  first. A weapon can't hold the same gem twice.
- **How many work:** at most 2 per weapon and 2 per player. The main hand counts first, then the off
  hand. The others sleep, and the tooltip says why: the same gem works only once, a broken weapon's
  gems sleep, and so do the off hand's while a two-handed weapon is in the main hand.
- **Finding them:** the chests of ancient cities, bastion treasure rooms, strongholds' libraries and
  end cities hold one 15% of the time. `/give @s slop_weapons:gem[slop_weapons:gem="slop_weapons:blood_debt"]`
  gives one.
- **Blood Debt:** armor, resistance and absorption count before damage is held. The void and `/kill`
  aren't held. The debt stays when you swap weapons, change worlds or log out, and only your death
  ends it. Payment needs the gem at work; without Slop Combat only fully ready swings pay.
- **Shade:** you must stand on the ground to leave it. Going back is refused, and the shade stays,
  if its place is filled, its floor is gone, it is too far or in another world. You can't go back
  while riding or sleeping.

A gem is a file, `data/<pack>/slop_weapons/gem/<name>.json`:

```json
{ "behavior": { "type": "slop_weapons:blood_debt", "seconds": 4, "repaid": 0.5 },
  "color": "#C4343A", "weight": 10, "model": 1 }
```

`blood_debt` takes `seconds` and `repaid` (the part of a hit's damage that pays), and
`left_behind_shade` takes `seconds`, `range` and `rest`, and
`one_handed` takes nothing. `weight` is how often chests pick it, and
`model` the item's look (0 a plain stone). Its name is the lang key `gem.<pack>.<name>`. Other mods
add behaviors through `io.github.virtuouz.slop.core.api.gear.gem`. The chance in chests is the loot
table `slop_weapons:gems`, and its function `slop_weapons:gem` picks a gem (or the one in `gem`).

## Settings and data

`config/slop_weapons.json`, applied by `/slop reload`: `power_scale` (default 1) scales the power of
every weapon, `max_share` (default 0.4) limits what effects and parts may cost, `reroll_materials`
(default 8, 1 to 64) and `reroll_levels` (default 10, 0 to 38) are the price of a re-roll. Weapons
that already exist are updated when they are next in a player's inventory.
`gems_per_weapon` (default 2, 0 to 4) and `active_gems` (default 2, 0 to 16) cap the gems, and
`gem_chests` lists the loot tables that may hold one (applied by `/reload`).

A material's `swap_cost` (0 to 64, default 4) is what a swap takes at the workbench.

Data packs change `data/<pack>/slop_weapons/` `weapon_type`, `part`, `material`, `rarity`,
`effect`, `gem`, `named`, `size` and `power_curve`, read when the world starts. A file with a mistake is skipped and the log names it.

The agreed design is in [combat-and-weapons.md](../../docs/combat-and-weapons.md).
