> This is the agreed plan for Slop Combat and Slop Weapons. Changes to it go through a pull request.

# Plan: combat engine and weapon system

Two new mods and a small addition to the core. Architecture only: models, textures and animations come later.

**How to read this:** 🟦 marks something the user decided. **[own]** marks something I decided, which can still be changed. Numbers in tables are defaults for a config or data file, and all of them are [own] unless marked 🟦.

## 1. Goals

- 🟦 Combat with movesets, one- and two-handed weapons, rolls, blocks, stamina and stagger. It must be easy to extend.
- 🟦 Weapons with random effects whose total power is still known: one number, the gear score, which only loot goes by (#330, before that a tier from I to V).
- 🟦 Each mod works alone and gets better when all Slop mods are installed.
- 🟦 Everything is data with IDs, plus an API.
- 🟦 The code is our own. Nothing is taken from Epic Fight or Better Combat, neither code nor assets. Agents work from this description and don't open those projects.

## 2. Modules

| Module | ID | Installed by | Contents |
|---|---|---|---|
| Core (exists) | `slop_core` | server | + `api.combat`, `api.loot` |
| Combat engine | `slop_combat` [own] | server and players | movesets, hits, roll, block, stamina, stagger |
| Weapon system | `slop_weapons` [own] | server and players | items, score, parts, effects, gems, re-roll |
| Mob Affixes (exists) | `slop_mob_affixes` | server only, stays so | uses the two core interfaces |

The repo's rule stays: feature mods depend on the core, never on each other. So the weapon mod's code never mentions the engine. They meet in two ways:

1. **Core interfaces** (section 3), for things that happen while the game runs.
2. **Data files.** The weapon mod ships `data/slop_weapons/slop_combat/weapon/hammer.json`. Without the engine, nobody reads that file.

Both new mods set `"slop:side": "both"`. The testbed test for vanilla players checks only mods marked `server`, so it needs no change and keeps protecting Mob Affixes and the core.

**What each combination gives:**

| Installed | Result |
|---|---|
| Engine | Vanilla weapons get movesets, rolls, blocks. Wither, Warden etc. can be staggered |
| Weapons | Items with vanilla swings. Effects that need the engine aren't rolled |
| Engine + weapons | Own movesets per weapon type, all effects |
| + Mob Affixes | Boss drops by the mob's tier, stagger leads to the weak state, effects that react to weak states |

## 3. The shared interface in the core

It is small on purpose, contains no gameplay, and adds nothing to synced registries (the core runs on servers with vanilla players). Attributes and items therefore never go in the core. Its loot bag is a vanilla item with data on it.

**`api.combat.CombatSignals`**: Fabric events. The engine fires them, the weapon mod listens.

| Event | Data |
|---|---|
| `HIT` | attacker, target, damage dealt, heavy or light, swing number |
| `BLOCK`, `PERFECT_BLOCK` | defender, source, damage prevented |
| `ROLL` | player, start position, direction |

`CombatSignals.isActive()` is true when an engine is installed. Without one, the weapon mod makes its own `HIT` from Fabric's damage event. [own]

**`api.combat.Stagger`**: who has a stagger bar.

```java
public interface StaggerTarget {
    /** Points needed to fill the bar, or 0 while it can't be filled. */
    double capacity(Mob mob);
    /** The bar is full. */
    void onFull(Mob mob);
}
Stagger.register(id, mob -> /* StaggerTarget or null */);
Stagger.add(mob, player, points);   // does nothing without an engine
```

**`api.combat.WeakStates`**: `STARTED` and `ENDED` events and `isExposed(entity)`. Mob Affixes fills it, weapon effects read it.

**`api.loot.LootRequests`**: 🟦 a drop is a request, not an item.

```java
record LootRequest(Optional<ScoreRange> score, Optional<ResourceLocation> type,
                   Optional<ResourceLocation> pool, Optional<ResourceLocation> named,
                   Optional<GearSource> source) {}
LootRequests.register(id, provider);
List<ItemStack> stacks = LootRequests.create(request, level, player, random);
```

With no provider the list is empty and the caller drops its old reward.

These interfaces enter the core with their first real user, so the core rule "only when a second mod needs it" holds.

## 4. Data formats

Entries are data pack registries, registered with `DynamicRegistries.registerSynced`, so players get the server's values. The project already has this rule for balance data, and changes need a world restart. Switches and caps are in `config/slop_combat.json` and `config/slop_weapons.json` and follow `/slop reload`. The server sends the settings players need when they join.

**IDs on items, not references.** [own] Item components store plain IDs. If a data pack removes an effect, the item stays, and the effect shows as "unknown" and does nothing. A direct registry reference would fail to load and delete the item.

### Engine

`data/<pack>/slop_combat/moveset/hammer.json`

```json
{
  "two_handed": true,
  "move_speed": 0.6,
  "light": [
    { "shape": { "type": "arc", "reach": 3.2, "angle": 140 }, "hit_at": 0.55, "duration": 1.0, "damage": 0.95 },
    { "shape": { "type": "arc", "reach": 3.2, "angle": 60 },  "hit_at": 0.60, "duration": 1.0, "damage": 1.05 }
  ],
  "heavy": { "shape": { "type": "arc", "reach": 3.5, "angle": 90 }, "hit_at": 0.65, "duration": 1.6, "damage": 1.8, "stagger": 22.5 },
  "block": { "angle": 120, "reduction": 0.6 }
}
```

- `duration` 1 is one swing at the weapon's attack speed: `20 / attack speed` ticks. `hit_at` is a fraction of it.
- The light combo must do as much damage per time as single swings: `sum(damage) / sum(duration)` between 0.98 and 1.02. Our own files fail a unit test otherwise, other packs only get a warning. So a moveset never changes a weapon's score.
- Shapes: `arc`, `line` (spears), `circle`. Code can add more.

`data/<pack>/slop_combat/weapon/hammer.json` says which items use it:

```json
{ "items": "#slop_weapons:hammers", "moveset": "slop_combat:hammer", "priority": 10 }
```

🟦 Vanilla and other mods' weapons get a moveset by type. Order: entry with the highest priority, then item tags (`#minecraft:swords`, `#minecraft:axes`), then a guess from the attack attributes (slow and strong: axe, fast: dagger, else sword). An entry with `"moveset": "slop_combat:none"` keeps vanilla behavior.

### Weapons

`weapon_type/hammer.json`

```json
{ "item": "slop_weapons:hammer", "head": "slop_weapons:hammer", "handle": "slop_weapons:long",
  "attack_speed": 0.8, "damage_factor": 1.1, "weight": 10 }
```

🟦 A kind is one class of heads and one length of handles (`head_class/hammer.json`, `handle_length/long.json`). The length says whether both hands hold it. The item says what a weapon is, and loading never changes it; only the workbench makes another kind, when a swapped part asks for it. Pairs without a kind are named in the log and by `/slopweapons kinds`.

`part/long_handle.json` (a blade has a `class` instead of the `length`)

```json
{ "slot": "handle", "length": "slop_weapons:long", "speed_factor": 1.0, "reach": 0.5, "share": 0.06, "weight": 10 }
```

`material/bone.json`: 🟦 accepts items by tag

```json
{ "items": "#c:bones", "family": "slop_core:bone", "level": 6, "durability": 900, "color": "#D8CDB0" }
```

🟦 (issue #329) The `level` is the damage of a plain crafted sword of the material. A crafted weapon is exactly its material. A found one also rolls a base for damage, speed, reach, durability and block, between the numbers in `found_base/<source>.json`: 0.95 to 1.15 from chests and ordinary mobs, 1.05 to 1.25 from strong mobs, 1.2 to 1.5 from bosses, and much less for speed and reach. Nothing raises it later. [own] A new material keeps it (`Base.refitted`).

🟦 Head and handle each have their own material. The families metal, bone and arcane are the core's and mean the same on armor.

🟦 (decided by the owner later, issues #302 and #305; it replaces "materials never change power") What a weapon is made of has an advantage and a price. Metal is balanced, bone protects and does less damage, arcane is to find lesser spells and pay for them. First numbers, in `data/slop_core/slop_weapons/material_family/`, or single ones in a material's `trade`:

| | Damage | Blocks let through | Blocks cost | Armor while held | Durability |
|---|---|---|---|---|---|
| Metal | 1 | 1 | 1 | 0 | the material's |
| Bone | 0.9 | 0.8 | 0.75 | +2 | the material's |
| Arcane, once there are spells (#306) | 0.88 | 1 | 1 | 0 | x 0.67 |

- The head counts for two thirds, the handle for one.
- Until there are spells, arcane neither gains nor pays (`only_with_spells`). `LesserSpells` in the code is the one place that says whether there are any and how likely one is.
- Without Slop Combat bone gives 4 armor and 0.1 knockback resistance instead of all that.
- [own] Armor counts in the main hand only, and a pair blocks with the average of both weapons. The engine's `block.max_reduction` (0.8) and `block.min_cost_factor` (0.5) limit what armor, material and anything later do together.

`effect/bleeding.json`

```json
{ "trigger": "slop_weapons:hit", "chance": 1.0,
  "conditions": [ { "type": "slop_weapons:target_has_blood" } ],
  "actions": [ { "type": "slop_weapons:damage_over_time", "amount": "$strength", "seconds": 3, "max_stacks": 6 } ],
  "price": { "type": "damage_per_second" },
  "share": [0.08, 0.14], "types": "#slop_weapons:any", "weight": 10 }
```

Every hit adds its own stack, so the price counts each hit's full damage. Six stacks are enough for the fastest weapon (2 hits per second for 3 s).

A plain stat boost 🟦 has no trigger:

```json
{ "attribute": "minecraft:generic.max_health", "operation": "add_value",
  "price": { "type": "per_unit", "points": 0.35 }, "share": [0.05, 0.10], "weight": 10 }
```

`gem/blood_debt.json`: like an effect, but without `price` and `share`, because 🟦 gems cost the weapon nothing.

`rarity/rare.json`: `{ "effects": 2, "gems": 0, "weight": 15, "color": "#4F7BD9", "form": 3 }`

`named/gravemaker.json`: 🟦 a fixed recipe

```json
{ "type": "slop_weapons:hammer", "score": [0.90, 0.97], "rarity": "slop_weapons:legendary",
  "blade": "slop_weapons:grave_slab", "handle": "slop_weapons:long_handle", "material": "slop_weapons:bone",
  "effects": [ { "id": "slop_weapons:gravemaker", "share": 0.15 } ],
  "name": { "translate": "named.slop_weapons.gravemaker" } }
```

`power_curve/default.json`: the score curve below.

## 5. The score

🟦 (#330) There are two numbers. The **gear score** says how good a whole piece is, for loot only, and is explained in [the core's README](../core/README.md#the-gear-score). This chapter is about the older one, a **place on the power curve** from 0 to 1. It is stored on named weapons and on those from before #329, and the strength of effects goes by it. Players see neither, and no tier.

🟦 (changed by #329) The budget is `level x 1.6 x rolled damage`. The curve below only turns it into a score, and gives the budget of weapons that have a stored score: named ones and those from before. The gear score of a request chooses a material and a part of what the source rolls. 🟦 Base: `damage per hit = budget / attack speed`, times a factor per type.

**Budget** is measured in power points. One point is one damage per second of a plain sword. The curve [own] runs through vanilla's swords and 🟦 a target of 1.5 times netherite, in straight lines between these points:

| Score | 0 | 0.1 | 0.3 | 0.5 | 0.7 | 0.9 | 1 |
|---|---|---|---|---|---|---|---|
| Budget | 8 | 9.6 | 11.2 | 12.8 | 16 | 19.2 | 20.8 |
| Meaning | stone | iron | diamond | netherite | 1.25x netherite | 1.5x netherite | 1.6x netherite |

**Steps**

```
B       = curve(score) x power_scale
points  = share x B, for each effect and each priced part
raw     = B - sum(points)
damage  = raw x damage_factor / (attack_speed x speed_factor)
effect  = points / price
```

A material's damage factor (`trade`, not its level) comes last and changes neither score nor budget: the score counts the whole weapon, and what the factor takes pays for what the material gives. So of two weapons with one score, the one of bone is as good, but hits less hard. Effects and enchantments keep their strength. [own]

So the score is the item's *total* power: an item with strong effects hits a little less hard than a plain one of the same score. Rarity gives more ways to fight, not more power. [own]

### Worked example

Score 0.72, hammer (speed 0.8, factor 1.1), rare (two effects), long handle.

| Step | Calculation | Result |
|---|---|---|
| Budget | 16 + (0.72 - 0.7) / 0.2 x 3.2 | 16.32 |
| Bleeding, share 0.12 | 16.32 x 0.12 = 1.958 points, / 0.8 hits per second | 2.45 damage per hit |
| Vitality, share 0.08 | 1.306 points / 0.35 | +3.7 health |
| Long handle, share 0.06 | 0.979 points | +0.5 reach |
| Left for damage | 16.32 x 0.74 | 12.08 |
| Damage per hit | 12.08 x 1.1 / 0.8 | **16.6** |

Check: 12.077 + 1.958 + 1.306 + 0.979 = 16.32.

Plain weapons without effects, damage per hit:

| Score | Sword (1.6, x1.0) | Dagger (2.0, x0.9) | Hammer (0.8, x1.1) |
|---|---|---|---|
| 0.3 | 7.0 (diamond: 7) | 5.0 | 15.4 |
| 0.5 | 8.0 (netherite: 8) | 5.8 | 17.6 |
| 0.9 | 12.0 (1.5x netherite) | 8.6 | 26.4 |

Factors [own]: the hammer's 1.1 pays for the missing off hand, the dagger's 0.9 for its speed and for the off hand it leaves free.

### Edges

- All shares together are at most 0.4 (config). If a roll goes over, every rolled effect's share shrinks by the same factor. Named items may not exceed it, checked on loading.
- An effect with a maximum (such as reach or movement speed) gives unused points back to damage.
- `power_scale` (config, default 1) is the agreed start for "with scaling": it scales the budget of every weapon. The score doesn't change.
- Attack speed is limited to 0.5 to 2.0. Vanilla ignores most of a hit that lands within 10 ticks of the last one, so a faster weapon would lose damage without the engine.
- The opposite direction (item to score) exists as `Scores.evaluate`, for tests, vanilla weapons and other mods.
- Damage is rounded only in the tooltip.
- 🟦 Score and budget describe a weapon **without enchantments**.

### Enchantments on top

🟦 (decided by the owner later, issue #204; it replaces "no vanilla enchantments") A damage enchantment is worth the same power points on every one of our weapons, as many as on a vanilla sword:

```
added damage per hit = what it adds on a sword x 1.6 x damage_factor / attack_speed
```

| Sharpness V (+3 on a sword, 4.8 points) | Sword | Dagger | Hammer |
|---|---|---|---|
| Added per hit | 3.0 | 2.16 | 6.6 |

So fast weapons don't win by it, and an enchanted weapon at 0.9 is about 1.36 times an enchanted netherite sword instead of 1.5 times. What an enchantment adds as a part of the damage stays that part. The rule is in one place (`EnchantmentPower`), for own enchantments or a rework of enchanting later. Vanilla's and other mods' weapons keep vanilla's numbers, rolled or not.
- Numbers that aren't finite or are below 0 are rejected on loading. A broken item becomes a plain weapon of its type, and the log says why.

## 6. Item components

🟦 One item per weapon type. Only one component of our own is needed, `slop_weapons:weapon`:

```json
{ "score": 0.72, "rarity": "slop_weapons:rare", "material": "slop_weapons:bone",
  "blade": "slop_weapons:maul_head", "handle": "slop_weapons:long_handle",
  "effects": [ { "id": "slop_weapons:bleeding", "share": 0.12 }, { "id": "slop_weapons:vitality", "share": 0.08 } ],
  "gems": [], "named": null, "version": 1 }
```

- In place of `score`, `base` holds what the weapon rolled: `{ "damage": 1.12, "speed": 1.01, "reach": 1.0, "durability": 0.98, "block": 1.07 }`. All 1 is a crafted one.
- `material` is the head's. `handle_material` is there only if the handle's is another, so weapons from before are saved as they were.

- It holds what was rolled, never the results. Damage, speed, health and durability are written to vanilla's attribute and durability components, so other mods and vanilla see a normal weapon.
- If balance data or `power_scale` changes, the server rebuilds those vanilla components when it next sees the item in an inventory. Old weapons are never left behind or too strong.
- `version` allows later changes to the format.
- 🟦 Weapons take enchantments (enchantability 15, as netherite): enchanting table, books at the anvil, two weapons of one kind at the anvil, `/enchant`. They are vanilla's own component, apart from ours, so repair, workbench, re-roll and rebuilding the numbers keep them. The grindstone removes them and nothing else; it won't grind two weapons into one, as one roll would be lost. Curses stay, as in vanilla.
- What fits is vanilla's item tags (`enchantable/sword`, `sharp_weapon`, `durability`), less the enchantment tags `slop_weapons:unfit/any` and `unfit/<item>`: Sweeping Edge, as nothing sweeps. The mace's don't fit.
- [own] Found weapons are plain. `found_enchant_levels` (config, 0) enchants those from loot tables and rewards as an enchanting table of that level would.
- [own] A weapon at 0 durability is broken but not lost: it does 1 damage and has no effects until repaired. Repair with its head's material in an anvil.

## 7. Effects and gems

**Trigger, conditions, actions.** Each is an ID with a codec, so a data pack combines existing ones and code adds new ones.

| Trigger | Needs the engine |
|---|---|
| `hit`, `kill`, `hurt`, `use`, `while_held`, `every_n_hits` | no |
| `heavy_hit`, `block`, `perfect_block`, `roll` | yes |
| `target_exposed` (a boss enters its weak state) | no, needs Mob Affixes |

An entry with `"requires": "slop_combat"` is not rolled without that mod. If the mod is removed later, the effect sleeps.

**Rules** [own]
- Damage from an effect never triggers effects. This stops endless loops.
- `every_n_hits` and cooldowns are kept per player and effect, not on the item, so swapping copies doesn't reset them.
- Slows and pins do half as long on bosses and never stop them completely. Boss rules stay in Mob Affixes.
- `use` gets a numbered weapon ability. Right-click stays free for blocking.

**First effects** [own]

| Effect | Kind | What it does |
|---|---|---|
| Bleeding | ability | Damage over 3 s |
| Grave Chill | ability | 20% chance to slow |
| Opportunist | ability | More damage to enemies in a weak state, or below 30% health |
| Vitality | stat | More health |
| Swiftness | stat | More movement speed, at most 10% |
| Last Breath | ability | A kill heals a little |

**Rarities** [own]

| Rarity | Effects | Gem slots | Chance |
|---|---|---|---|
| Common | 0 | 0 | 45% |
| Uncommon | 1 | 0 | 30% |
| Rare | 2 | 0 | 15% |
| Epic | 2 | 1 | 8% |
| Legendary | 3 | 2 | 2% |

**Gems:** 🟦 at most 2 per weapon and a cap on active gems per player (default 2 [own]), both in the config. The main hand counts first, then the off hand. Extra gems sleep, and the tooltip says so. 🟦 Setting a new gem in a used slot breaks the old one, and the screen warns first.

The two first gems [own] work without the engine:

- **Blood Debt:** Damage you take is held back for 4 s. Your own hits pay it off, half of what they deal. The rest then hits you at once and can kill. You win by attacking when you would normally back away. Damage from the void and `/kill` isn't held.
- **Left-Behind Shade:** Its numbered key leaves your shade where you stand. Press it again within 6 s to swap back to that spot, at most 16 blocks away. Then 12 s rest. You can stay in a boss's attack until the last moment. The server checks that the spot is free and in the same world.

**Named item** [own]: *Gravemaker*, a hammer from the zombie bosses. Every fifth hit on the same enemy buries it to the knees: normal mobs are pinned for 2 s, bosses take 30% more from that hit and 20 stagger. 🟦 It can't be re-rolled.

**Workbench:** joins a loose blade with a handle and swaps handles. The blade is the core of a weapon and stays (the owner's decision, #535). The base (or stored score), rarity and effects stay, and the numbers are recalculated. The old part breaks. The slots, screen and checks are the core's, so each gear mod has its own bench and either takes the gear of both (#298). [own]

**Anvil re-roll:** 🟦 keeps strength, type and parts, re-rolls rarity and effects, at a flat cost. [own] The base or exact score stays too. Cost: 8 amethyst shards and 10 levels. The result slot shows question marks, and the server rolls only when the item is taken, so nobody can look first. If the new rarity has fewer gem slots, the extra gems break, with a warning.

## 8. Fighting: rules and numbers

🟦 No combat mode: holding a weapon is enough.

**Attacks**
- Tap for a light attack, 🟦 free. Hold for a heavy one (0.3 s).
- 🟦 You move slower while swinging (60%).
- 🟦 A roll can cancel a swing until just before the hit (2 ticks).
- If you aim at a block in reach and no enemy is in the swing's area, the click mines as usual.
- Damage goes through vanilla's own player attack, so enchantments (scaled on our weapons, see chapter 5), armor and other mods still work. The vanilla sweep is off, because the shape already hits several enemies.
- [own] Each player has their own hit protection timer on a target. In vanilla, two players hitting one boss lose damage to each other.

**Stamina** 🟦 for rolls, heavy attacks and blocks

| | Default |
|---|---|
| Maximum | 100 |
| Return | 20 per second, 1 s after last use |
| Roll | 25 |
| Heavy attack | 20 |
| Block | 5 + 1 per point of damage prevented, at most 40; less with bone or heavy armor |

Too little stamina means no roll or heavy attack. Creative mode uses none.

**Roll**
- 🟦 **No damage for the first 0.3 seconds. After that hitboxes count as normal.**
- No boss attack ignores a roll by a special rule. The only damage that passes is what passes everything: the void and `/kill`.
- [own] The roll takes 0.4 s and covers 3.5 blocks in the direction you move, or backward when standing still. 0.4 s rest after it.
- [own] An attack that did no damage because of the roll also doesn't push, pull or apply its effect. A burning area hurts again as soon as the 0.3 s are over, if you are still in it.
- The 0.3 s are 6 server ticks from when the server accepts the roll.

**Block and perfect block**
- 🟦 Every melee weapon can block, and you still take damage. 🟦 A perfect block takes none. 🟦 Shields are better.

| | Weapon | Shield |
|---|---|---|
| Damage prevented | 60% | 100%, as in vanilla |
| Angle in front | 120° | 180° |
| Perfect if raised at most | 0.25 s before the hit | 0.35 s before the hit |
| Stamina cost | full | half |

- Hold right-click to block. If the off hand holds something usable, such as a shield or food, that comes first.
- After lowering, a raise within 0.5 s blocks but can't be perfect, so rapid clicking doesn't work.
- Without enough stamina the guard breaks: the hit does full damage and you can't block for 1 s.
- What ignores shields in vanilla ignores blocks too. Weapons also don't stop explosions.
- A perfect block costs no stamina.

**Stagger** 🟦 perfect blocks and heavy hits fill a bar that brings the weak state sooner

| | Default |
|---|---|
| Heavy hit | 15, times type: hammer 1.5, sword 1, dagger 0.6 |
| Perfect block | 15 |
| Light hit | 0 |
| Bar of a Netherite boss | 150 |
| Bar of a Nether Star boss | 250 |
| Vanilla bosses (tag `slop_combat:staggerable`) | 100 |
| More players | +50% per extra player who dealt damage, up to 4 extra |
| Falls | 3 per second, after 8 s without a gain |

Vanilla bosses with a full bar can't act for 3 s and take 1.25x damage.

A weapon in each hand (decided later, issue #131): any two weapons with a moveset, two-handed ones only with grip, or made one-handed by the featherweight effect or a gem (issue #132). The hands alternate, the heavy attack uses both, a pair does about 15% more damage over time and blocks about 40%. Details in the combat mod's README.

## 9. Link to the boss weak states

Mob Affixes already has `Exposure` and `MoveSet`: a boss enters its weak state after 5 special moves (4 enraged), at least 25 s after the last one.

- A full bar makes the weak state **due**. The boss first finishes its current move. The 25 s gap still counts, and a full bar waits for it.
- The count of moves goes on as before. Whichever comes first starts the state, then both start at 0.
- The bar can't be filled during a weak state.
- The new method `MoveSet.staggered(mob)` does this. The creeper boss is an exception, because its state follows its big blast (`exposesByCount()` is false): there a full bar makes that blast due next.
- The weak states themselves don't change.
- Players see the stagger as a thin second bar under the boss bar, drawn by the engine.
- Without the engine nothing changes for Mob Affixes, and vanilla players can still join.
- `WeakStates.STARTED` and `ENDED` let weapon effects react.

**Drops:** a reward entry in Mob Affixes may hold a request instead of an item:

```json
{ "weapon": { "score": [170, 265], "type": "any" }, "chance": 1.0 }
```

| Mob tier | Default [own] |
|---|---|
| Nether Star | 🟦 one weapon with a gear score of 170 to 265: 40% from the boss, 60% in each player's loot bag |
| Netherite | one of 145 to 210, the same way |
| Diamond | 15%, 115 to 165 |
| Iron | 4%, 85 to 130 |

A zombie boss drops Gravemaker in 10% (Netherite) or 25% (Nether Star) of cases; it is never in a bag. Without the weapon mod these entries are skipped, and today's rewards stay. Chests and other mods can use the loot function `slop_weapons:weapon` with the same fields.

## 10. Server and player

| Player's game | Server |
|---|---|
| Reads keys, plays the swing and the roll at once | Decides whether they are allowed |
| Suggests which enemies were hit | Checks each one and does the damage |
| Shows stamina and stagger | Owns both |

**Messages to the server:** `attack(number, kind, direction)`, `hits(number, enemy IDs)`, `roll(direction)`, `block(on/off)`, numbered ability presses. To players: accepted or refused, stamina, stagger, swings of others.

[own] The player's game suggests hits because it sees enemies where the player does. The server alone would miss often with a slow connection.

**Checks**
- The weapon comes from the server's inventory, never from the message.
- Swings follow the server's clock: not before the last one ended, 1 tick of tolerance. The combo step is counted by the server.
- `hits` counts once per swing, within 3 ticks of the hit moment plus the player's ping, at most 5 ticks.
- Each enemy must be in the shape made 0.75 blocks larger, plus how far it moved in the ping time (at most 250 ms), and must be visible. At most 16 enemies.
- Rolls and blocks need stamina and their rest time on the server. A perfect block is timed by when the server received it.
- Damage, effects, gems, drops and re-rolls are calculated only on the server.
- Refused messages are dropped. Many in a row are logged, and nobody is kicked.
- When joining, the engine asks for its version. A player without it gets a clear message about what to install.

## 11. Multiplayer

- Several players can block and roll the same attack, each for themselves.
- Stagger is shared, and everyone's hits count.
- Hits between players follow the server's PvP setting. Players have no stagger bar.
- Others see swings, rolls and blocks through a small message to nearby players.
- Effects belong to the player who caused them, so kills, drops and the bosses' damage list count for the right one.
- A boss drops one set of loot, and everyone who took part gets a loot bag of their own (`api.loot.LootBags`), whatever damage they did.

## 12. Extension

**With data only:** movesets, which weapon uses which, kinds of weapons with their items (in a jar without code), heads, handles, parts, materials, effects from existing triggers and actions, rarities, named items, loot pools, the curve.

**With code:** `api` packages are stable, `impl` packages aren't, as in the core.

| Engine | Weapons |
|---|---|
| `HitShapes.register` | `Triggers`, `Conditions`, `Actions`, `Prices` `.register` |
| `Movesets.of(stack)` | `Weapons.create(request)`, `Weapons.read(stack)` |
| `Stamina.get / spend` | `Scores.evaluate(stack)` |
| Events before a swing, roll and block, which can be cancelled | Event before an effect, which can be cancelled |

Our own types use the same API, so it is always tested.

**Conflicts:** Better Combat and Epic Fight change the same clicks. The engine declares that it can't run with them. [own]

## 13. Testing

- **Unit tests:** the curve, the example above to two digits, 10,000 random items whose `evaluate` gives back their score to 0.01, share limit, codecs, every shipped data file.
- **In-game tests:** each shape's edges, roll at tick 5, 6 and 7, block angle and timing, guard break, stamina, two players on one boss, full bar with and without the 25 s gap, every effect and gem, re-roll, an unknown effect ID, a broken item.
- **Cheating tests:** hits from too far, too early, twice, through a wall and with a wrong enemy ID do no damage.
- **Combinations:** the testbed runs everything. Each mod's own tests run it alone, which proves it stands alone.
- **By hand:** how it feels, first person, slow connections. The user playtests.

## 14. Later

Staffs, wand and spell book with traced sigils, trinkets/rings/gloves, more weapon types (axe, battle axe, spear, katana, chakram, scythe, crossbows), more gems and named items, third person and lock-on, final models, textures, sounds and animations. The first version uses simple poses made from the hit shape. [own]

Leave room now: `slop_weapons:weapon` works on any item (staffs, rings), gem counting takes a list of places (trinkets later), and shapes don't assume a melee swing.

## 15. Decided by the owner on 2026-12-24

1. **Names:** "Slop Combat" (`slop_combat`) and "Slop Weapons" (`slop_weapons`).
2. **Effects cost damage:** yes, to start with. A legendary weapon with three effects hits up to 40% less hard than a common one of the same score. To be judged again after playing.
3. **"With scaling" for the best weapons:** start with the one setting `power_scale` for all weapons, and boss health set separately. The owner no longer remembers what else was meant, so nothing more is built for it.
