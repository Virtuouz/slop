# Slop Weapons

Weapons with random effects whose total power is still known, which only loot goes by. There are six
kinds of weapons. Bosses of Mob Affixes drop them. Vanilla's and other mods' weapons roll too.

For Fabric on Minecraft 1.21.1. The server and every player need it. It works without Slop Combat
and gets better with it. Fabric API is required, and Slop Core 0.88.0 is included.

With [Slop Magic](../magic/README.md), combine an ornament with a Wand Grip or a Gnarled Branch.
The weapon workbench can change either part. Wands and staffs use the same rolls, wear,
anvil and gem limits as other weapons. Their gem sockets accept magic gems.

Our melee weapons never break blocks, even in Creative. A missed swing leaves grass and flowers
standing. With Slop Combat, holding attack over a block still gives you a heavy attack.
Switch to a tool to mine.

## Bows

A short bow or longbow of copper, iron, diamond, cobalt or bloodiron is made of loose limbs, which are shaped like [blades](#blades): at an anvil of
[Slop Metals](../metals/README.md#anvils), or without it at the crafting table. Put them into the upper slot of the
[weapon workbench](#weapon-workbench), 3 string under them and a leather at the bottom, pick the grip and press Join.
The bow is exactly its metal's, and like a joined sword it has its one chance to roll as you take it.

| Loose limbs | Copper or iron | Diamond, cobalt or bloodiron | Blows |
|---|---|---|---|
| At the anvil | 3 | 2 steel, 2 diamonds or ingots | 4 |
| At the table without Slop Metals | 3 | 2 iron and 2 diamonds, diamond only | |

Bows of bone, wither bone, boss bone, lapis, amethyst and echo are crafted whole. For a short bow use three strings down the right, two pieces of
the material at top and bottom center, and leather at middle left.

Use the game's arrows or [fletched arrows](#arrows-and-quivers) and the usual bow enchantments. A plain
`/give @s slop_weapons:short_bow` gives the iron one.

Hold use for at least four ticks. An iron bow draws in 16 ticks, bone in 14.
Release within two ticks either way for 20% extra damage before rounding.
The server counts use ticks. A second past full draw the arm shakes and the
arrow can stray. Slop Combat adds the body movement, stamina cost for holding,
roll cancel and 10 stagger on a perfect shot. Keep the bow in the main
slot. Slop Combat shows the main hand drawing the string and the other
hand holding the bow. Without Slop Combat the usual bow pose works.

A bone or arcane longbow takes three pieces of the material, at the top, the left and the bottom, with leather in
the middle and three strings down the right. `/give @s slop_weapons:long_bow` gives the iron one. It
draws in 25 ticks (bone 23). Its arrows leave at 3.8 blocks a tick instead of 3 and do more damage from
10 blocks on, up to 20 % at 30, measured from where the arrow was let go. The drawn part counts squared,
so an early shot is weak.

The limbs decide how a bow plays, and each shape has a name. The plain ones can be made or found. Found bows
have five equally likely shapes of each length, including the plain one. Short bows can be the **Lockjaw** (every second hit on the same
enemy slows it by 60 % for two seconds, half as long for bosses), the **Black Horn** (a quicker draw after a roll),
the **Sickle** (a perfect release cuts a wound) and the **Wishbone** (the arrow splits before it hits).
Longbows can be the **Ribcage** (three arrows in a fan), the **Harp** (four, one after another), the **Spine**
(a full draw goes through three enemies) and the **Gallows** (one heavy shot that throws even large enemies back).
Each pays for it with damage or speed. [docs/bows.md](../../docs/bows.md)
has the table of all shapes, what they may do, and how to add one.

A found bow can roll effects, a rarity and an arcane spell. Set Blood Debt or Left-Behind Shade at
the weapon workbench. Rolled metal limbs can take gems before stringing, too. The gems start
working on the finished bow and stay through a smithing upgrade. Freshly made limbs have no roll.
The first damaging hit of the whole shot can trigger them once, even with piercing
and multishot. Switching weapons in flight changes nothing. After the shooter
leaves or dies or the arrow reloads, it keeps its physical damage and enchantments
but no longer triggers the shooter's gear.

A weapon type with `ranged: true` takes `limbs` by class and a `grip` by length.
The weapon component stores their IDs in the existing `blade` and `handle` fields.
The limbs own the material and rolls. The grip adds no second material. Neither
part can be swapped and the bow cannot be rolled again at the anvil. Repair it
with the limbs' material. Only a smithing upgrade can change the metal.

A ranged type whose limbs can be loose says what strings them, the middle slot's `cord` and the bottom slot's `wrap`:
`"stringing": { "cord": { "ingredient": { "item": "minecraft:string" }, "count": 3 }, "wrap": { "ingredient": { "item":
"minecraft:leather" }, "count": 1 } }`. The loose limbs are a `slop_weapons:blade` item whose `blade` is a limbs part.
Their picture is `weapon_looks/<item>/loose/<part>.png` in a resource pack, with its `_depth`, `_icon` and a `.json`
with the `grip`; without them they show the bow's own limbs.

## Arrows and quivers

Shape a bundle of eight broadheads from one copper or iron ingot at an ordinary anvil of
[Slop Metals](../metals/README.md#anvils). A diamond or an ingot of cobalt or bloodiron needs
a steel anvil or better. Add one flint for hooks. Either shape takes three blows.

Without Metals make two bundles at once at a crafting table. Put two copper ingots, two iron
ingots or two diamonds in one row with a space between them. For hooks put one flint below each.
This leaves the recipes for nuggets and flint and steel alone.

Upgrade a bundle before fletching it. Use a netherite upgrade template and one ingot at a smithing
table to take diamond to netherite, cobalt to wraithsteel or bloodiron to wrathsteel.
Put a bundle above a stick or bamboo and a feather below it for eight arrows.

The tooltip previews the parts at full draw. **These arrows still fly and hit like ordinary arrows.
Quivers do not store arrows yet.**

| Head material | Broadhead physical damage | Hook slow at 20% | Against a boss |
|---|---|---|---|
| Copper | +2% | 0.5 s | 0.25 s |
| Iron | +4% | 1 s | 0.5 s |
| Diamond, cobalt, bloodiron | +6% | 1.5 s | 0.75 s |
| Netherite, wraithsteel, wrathsteel | +8% | 2 s | 1 s |

Wood gives ordinary flight. Bamboo lists 20% less drop and 5% less damage at the same launch speed.
Craft a Common quiver with three leather and two string. Dungeon chests have independent chances of
eight copper or iron arrows (25%) and an Uncommon or Rare quiver (10%).

Packs set the chances in the `slop_weapons:archery` loot table. Under `data/<pack>/slop_weapons/`,
`arrow_head/<shape>.json` lists tiers by minimum blade material level, using the lowest tier below
the first level. Damage and slow are percentages and duration is in ticks. A `shaft/<name>.json`
names its item and the percentages `less_drop` and `less_damage`. The `slop_weapons:arrow_parts`
component keeps the IDs even without their pack. An unknown bundle cannot be upgraded or fletched.
The quiver saves its rarity in `slop_weapons:quiver_rarity`.

```
/give @s slop_weapons:arrow[slop_weapons:arrow_parts={head:"slop_weapons:hook",material:"slop_weapons:netherite",shaft:"slop_weapons:bamboo"}] 8
/give @s slop_weapons:quiver[slop_weapons:quiver_rarity="slop_weapons:rare"]
```

## How strong a weapon is

**What it is made of sets its level.** A plain crafted sword of iron does 6 damage, of diamond 7 and of
netherite 8, as vanilla's do. The head's level counts for two thirds and the handle's for one, so a
cheap part never has the level of a dear one: a netherite blade on a copper handle does 7.17.

**A found weapon rolls its base,** once, for damage, speed, reach, durability and block, each on its
own. A crafted one is exactly its material, which is 1 here:

| Found | Damage, durability, block | Speed | Reach |
|---|---|---|---|
| In chests, by fishing, traded, on ordinary mobs | 0.95 to 1.15 | 0.98 to 1.03 | 0.98 to 1.03 |
| On strong mobs | 1.05 to 1.25 | 1 to 1.05 | 1 to 1.04 |
| On bosses | 1.2 to 1.5 | 1.02 to 1.08 | 1.02 to 1.06 |

- Speed and reach stay close to 1, because they change how a weapon feels. A faster weapon keeps the
  damage of a hit. Where a weapon is as fast as one can be (2 attacks a second, a dagger), the rest
  goes into its damage.
- Strong mobs are those in the core's entity tag `slop_core:strong_mobs`, such as wither skeletons and
  piglin brutes, and those of Mob Affixes from Diamond on. Its minibosses are bosses.
- Nothing raises a base: not the workbench, not the anvil, not combining two. Another material
  keeps it, so what was 1.15 times iron becomes 1.15 times netherite.
- The tooltip shows what comes out, not what was rolled.
- The numbers are data: `level` in a material, and `found_base/<source>.json`.

Effects and some parts are paid for out of the damage, at most 40% of it. Weapons from before
materials had levels, and named ones, have a place on the power curve stored, as `score` from 0 to 1
(0.1 is iron, 0.3 diamond, 0.5 netherite, 0.9 half as strong again), and are as strong as it says,
whatever they are made of.

How good a weapon is as a whole is one number for loot, the [gear score](../../core/README.md#the-gear-score).
Players see it nowhere. They compare the numbers in the tooltip.

## The weapons

Sword, dagger, hammer and ultra greatsword are in the Combat tab, and every weapon whose entry file says `combat_tab`. A weapon given without anything else is a plain one, one with a
`base` is as strong as its materials, and one with a `score` as strong as that:

```
/give @s slop_weapons:hammer
/give @s slop_weapons:ultra_greatsword[slop_weapons:weapon={base:{damage:1.0d},rarity:"slop_weapons:rare",material:"slop_weapons:iron",blade:"slop_weapons:coulter",handle:"slop_weapons:long_handle"}]
/give @s slop_weapons:sword[slop_weapons:weapon={base:{damage:1.1,reach:1.02},material:"slop_weapons:diamond",blade:"slop_weapons:straight_blade",handle:"slop_weapons:short_grip"}]
/give @s slop_weapons:hammer[slop_weapons:weapon={score:0.72,rarity:"slop_weapons:rare",material:"slop_weapons:bone",blade:"slop_weapons:maul_head",handle:"slop_weapons:long_handle"}]
```

**Head and handle decide the kind.** A blade or head has a class, a handle a length, and each pair of
them makes one kind of weapon, or none yet:

| | Short handle | Long handle |
|---|---|---|
| Straight blade | Sword | none |
| Short blade | Dagger | none |
| Hammer head | none | Hammer |
| Great blade | none | Ultra greatsword |

The parts, each rolled as often as the other:

| Weapon | Blades | Handles |
|---|---|---|
| Sword | `straight_blade`, `cleaver_blade` (slower, harder) | `short_grip`, `long_grip` (+0.25 reach, costs 4% power) |
| Dagger | `shiv_blade`, `hook_blade` (slower, harder) | `short_grip`, `long_grip` |
| Hammer | `maul_head`, `grave_slab` (slower, harder) | `long_handle` (+0.5 reach, costs 6% power), `short_haft` (Stout Haft) |
| Ultra greatsword | `coulter` (balanced), `ploughshare` (slower, harder), `tine` (faster, lighter) | `long_handle`, `short_haft` |

**Each part has its own material,** from which it gets its color. Durability is two thirds of the
head's and one third of the handle's.

The family decides the look: metal is forged, bone has grown, and an arcane weapon is in pieces that
glowing light holds together.

| Material | Family | Level | Durability | A part takes | Found |
|---|---|---|---|---|---|
| Copper | metal | 5.5 | 900 | 4 | yes |
| Iron | metal | 6 | 1200 | 4 | yes |
| Diamond | metal | 7 | 1561 | 2 | yes |
| Netherite | metal | 8 | 2031 | 1 | yes |
| Bone | bone | 6 | 900 | 4 | yes |
| Wither Bone | bone | 7 | 1200 | 2 | yes |
| Boss Bone | bone | 8 | 1550 | 1 | yes |
| Lapis Lazuli | arcane | 6 | 804 | 4 | yes |
| Amethyst | arcane | 7 | 1046 | 4 | yes |
| Echo Shard | arcane | 8 | 1361 | 1 | yes |

Durability above includes the family's cost. The level is the damage of a plain sword before
that cost. Wither skeletons that a player kills drop a Wither Bone one time in three. The Wither
and the bosses of other Slop mods drop one or two Boss Bones.

**What it is made of has an advantage and a price,** by family:

| Family | Better | Worse |
|---|---|---|
| Metal | Full damage, the most durability | nothing |
| Bone | Blocks let 20% less through and cost 25% less stamina, +2 armor while held | 10% less damage |
| Arcane | Can carry an active [lesser spell](#lesser-spells) | 12% less damage and 33% less durability even with an empty slot |

- The head counts for two thirds and the handle for one. An iron blade on a bone handle does 3% less
  damage, and its blocks let 7% less through.
- Without Slop Combat there are no such blocks. Bone then gives 4 armor and 10% knockback resistance.
- It comes on top of the level and the base, and neither changes it. Of two weapons of one level,
  the one of bone does less damage and protects better. Effects and enchantments are as strong on
  both.
- Armor counts in the main hand only. A pair blocks with the average of both weapons, so two of bone
  are like one. Slop Combat limits what everything together can do for a block (`max_reduction` and
  `min_cost_factor` in its settings).
- The tooltip has the numbers that come out. The workbench lists each number that a part or another
  material changes, with what it was, such as `Damage 7.73, was 7.2`.
- Vanilla's and other mods' weapons count as metal.

A weapon's parts are of one material, except for one found weapon in ten (`mixed_materials` in the
config) and what you make at the workbench. On the item, `material` is the head's and
`handle_material` the handle's, if it is another.

- Loading a weapon never changes its kind, whatever its parts are. Only the workbench does.
- A hammer or ultra greatsword in the main hand takes both hands.
- With Slop Combat each has its own moveset, attached by data files in
  `data/slop_weapons/slop_combat/weapon/`.
- They take enchantments, see below.
- At 0 durability a weapon stays, but does 1 damage until it is repaired at an anvil with its
  head's material. A weapon without a material can't be repaired that way.

### The Coulter

An ultra greatsword adds 20 knockdown points per main attack and 40 on a smash.
Two ordinary hits send a fresh zombie two blocks. Boss stagger uses its own values.

It is a `great_blade` on a `long` handle. Join a [loose Coulter](#blades) with either handle of a hammer
at the workbench. It also rolls in the melee loot pool. A new great blade only needs a part of that class, its name and pictures. Give it
weight 10 for the same chance as the Coulter. Change its `speed_factor`, `share` or `reach` there.

Found ultra greatswords have an equal chance of each of three blades. The broad
Ploughshare swings 10% slower and hits harder. The narrow Tine swings 10% faster
and hits less hard. Both are only found, in every weapon material including cobalt and bloodiron.

The balanced blade has a base speed of 0.8 and a damage factor of 1. Its `held_size` of 2.685
makes the steel picture about 2.6 blocks from pommel to point on a standing player. With Slop
Combat's drawn animations the back of the blade rests on the ground behind the hand. The contact
comes from the [picture](art/README.md) of that blade in its material and form.

The [moveset](src/main/resources/data/slop_weapons/slop_combat/moveset/ultra_greatsword.json)
and [poses](src/main/resources/assets/slop_weapons/slop_combat/animation/ultra_greatsword.json)
belong to the kind. The first four blows carry you forward. Hold a direction on the fifth click.

| Blow | Hit by tick | Movement |
|---|---:|---|
| Sweep out | 7 | Half a block |
| Sweep back | 7 | Half a block |
| Whirlwind | 9 | Half a block |
| Overhead smash | 10 | 0.6 blocks |
| Dash and cut | 9 | Two blocks in five ticks, forward by default. Back gives a small hop |

Only the smash needs ten ticks from the start of the swing. Seven lift the blade to full
stretch with about four blocks of headroom and the last three strike into a deep crouch.
The combo takes 165 ticks (8.25 seconds) at base speed. Hurt an enemy with every blow for
4% more damage, up to five times. The last complete combo starts the 12 seconds of
`full_combo.seconds` anew. Missing earns nothing and leaves the old stacks on their clock.
Hold attack for a straight thrust. The weapon's own block covers 120 degrees and takes
60% off incoming damage before material and other changes.

#### Checking the movement

`CoulterTest` plays the files through both views and checks all four endings, including the
return to the first sweep. It also checks the steel picture against the tread under it.
In first person it samples the blade beyond the fist every tenth of a tick, using the game's
70° hand view at 16:9. The blade can leave the frame for at most four ticks in a row, even
across the change from one light attack to the next.
On a stationary wide player the steel point rises to about 3.57
blocks. The front knee bends about 113 degrees at the hit. In samples 0.05 ticks apart the
point moved at most 0.22 model pixels across a change of blows. The dash leans about 46
degrees forward, 32 back or 42 to the side with walking turned off. `BladeGroundTest` checks
the support under the blade on a flat floor, a flight of steps and an earlier tread.

From the repository root, [these BossShots lines](../../testbed/film/coulter.shots) film the
idle, the whole combo from the side and through the player's eyes, each dash separately and
a walk up and down half steps. They leave the pictures in `testbed/run/shots/film/coulter_*`.

```sh
./gradlew :testbed:runBossShots -Pshots="@$PWD/testbed/film/coulter.shots"
```

## Enchantments

The enchanting table, books at the anvil (a librarian's too), two weapons of one kind at the anvil
and `/enchant` work. Fitting are Sharpness, Smite, Bane of Arthropods, Fire Aspect, Knockback,
Looting, Unbreaking, Mending, Curse of Vanishing, and what other mods add for swords. Sweeping Edge
does nothing with these weapons and doesn't fit; nor do the mace's enchantments. A data pack takes
more out with the enchantment tag `slop_weapons:unfit/any`, or for one kind with `unfit/<item>`, such as
`unfit/sword`. An enchantment that is on a weapon already keeps working when the workbench makes
another kind of it.

A damage enchantment is worth the same on every weapon: what it adds on a vanilla sword, times
1.6, times the type's damage factor, divided by the attack speed. Sharpness V adds 3 to a sword,
2.16 to a dagger and 6.6 to a hammer per hit. This holds for other mods' enchantments that add to a
hit, with and without Slop Combat. A broken weapon gains nothing. Slop Tooltips includes unconditional damage in the total at the top.
Hold Shift for damage against specific targets. Without Slop Tooltips the enchanted damage
comes under the enchantments. A language names an enchantment's targets with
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
Each blade and handle has its own shape, and the material gives the color.

**The rarity gives the form**, one of five from plain (Common) to grand (Legendary), and head and
handle share it. Bone grows: thorns, an eye that opens, veins, a second eye and feelers. Metal gets
broader guards, hooks and dark fittings, and a little gold at Legendary. Arcane weapons break
into more pieces and show more light. It is only for the eye and changes no number.

- A new roll at the anvil changes the form with the rarity. Its preview shows the plainest one.
- A weapon without a rarity has the plainest form. Named weapons keep a look of their own on top, and
  the weapons of vanilla and other mods always look as they did.
- The number is `form` in the [rarity's file](#own-rarities), 1 to 5. Left out, it is one more than the rarity's effects
  and gem slots together, at most 5.

A data pack's new blade or handle shows as a plain blank until a resource pack draws it, and a new
material takes the `color` in its data. How to change or add looks is in [art](art/README.md).

### Optional box models

A resource pack can supply a model for each part of a melee weapon. Keep the pictures in
`weapon_looks` for slots. If either model is absent or invalid, the whole weapon uses its pictures.
Loose parts, bows, casting weapons and named overlays keep their existing looks. The Coulter on a Long Handle uses boxes in every form and material family.
Ploughshare, Tine, a Short Haft or a named overlay keeps the whole weapon flat.

The **Great Hammer (Trial)** uses head C and the Great Haft. On the metal
head, pointed leaves flank the drum from form II and a gold ring floats
around the spire in V. Give it with
`/give @s slop_weapons:great_hammer`. To see the last arcane form, use

```
/give @s slop_weapons:great_hammer[slop_weapons:weapon={base:{damage:1.0d},rarity:"slop_weapons:legendary",material:"slop_weapons:lapis",blade:"slop_weapons:great_hammer_c",handle:"slop_weapons:great_haft"}]
```

It has its own fittings, no recipe, no loot weight and no Combat tab entry. The hammer
moveset is a stand-in. Its own carry and swings are still to come. The regular hammer stays.
The model has five forms of drawn slot icons. Its large flat fallback uses the plain drawing.

Use the part's namespace under `assets/<pack>/weapon_models/`. The game looks in
`<item>/<family>/`, `<item>/`, `part/<family>/`, then `part/`. The first `<part>.geo.json` selects
the folder. Put these files together there.

- `<part>.geo.json` has unrotated boxes with whole texel sizes and box UVs. A bone named
  `f35_teeth` appears in forms 3 through 5. Ordinary bone names show in all forms.
- `<part>.png` takes the usual material colors. Opaque pixels of the optional
  `<part>_glowmask.png` light the matching texels at full brightness. A texture or mask can contain five forms side
  by side. Give the dimensions of one form in the geometry file.
- `<part>.json` gives the units and sockets. For example, a handle can use
  `{"texels_per_block":32,"sockets":{"grip":[0,-12,0],"second":[0,-4,0]}}` and a head
  `{"texels_per_block":32,"sockets":{"tip":[0,30,0]}}`. Both start at the joint. Y runs to
  the tip, X toward the back, Z through the blade. The kit converts X to Bedrock coordinates
  only in the geometry file.

Use the same density and `picture_width` on both parts. Width is the number of blocks across
the equivalent item picture. Its default of 0.85 matches the usual third-person transform.
The [drafts](art/model3d/build.mjs) already include their full held scale, so they specify that
width to avoid applying the scale twice. For the Coulter this is 0.85 × 2.685,
or 2.28225. On a converted head, `"picture_outline": true` matches the longest box to
the projected length of the 64-pixel drawing and keeps its ground contact and trail
for each form. The Great Hammer uses 4 blocks across (0.85 × 4.70588235). Combat reads the grip-to-tip distance and the back of
the visible boxes. The second socket is available to tools. Combat still positions the other
hand with its existing pose. A resource pack never changes hit detection.

### Size in the hand

Most weapons are held raised so they show from the front and side. How large it looks there is its
size; reach, damage and hit areas don't change, nor does the inventory.

| Size | Factor | Dagger | Who has it |
|---|---|---|---|
| `slop_weapons:normal` | 1 | 1 | swords, daggers and whatever says nothing else |
| `slop_weapons:large` | 1.35 | 1.25 | hammers |
| `slop_weapons:great` | 1.45, and 1.15 in the first person | the same | Gravemaker |
| `slop_weapons:huge` | 1.7 | 1.5 | nothing by itself; it waits for named weapons |

How good a weapon is has no part in it. Its size is the one on the item, else its named weapon's, else
its weapon type's (`"size": "slop_weapons:large"` in `weapon_type`), else normal. On the item it is the
component `slop_weapons:size`, such as `/give @p slop_weapons:sword[slop_weapons:size="huge"]`.
`/slopweapons size <size>` sets it on the weapon in your main hand (`default` removes it), and a
named weapon's file and the loot function take `size`.

A kind that is longer or shorter than others has a `held_size` in its `weapon_type`, such as 1.5 (0.1
to 5, default 1). It multiplies the third-person size. For example, on a 64-pixel field with
the usual 0.85 hand scale and normal size, 4.706 gives about 16 pixels per block.
A Combat profile that sets the visible length takes precedence.

For a thick weapon, put `"deep": true` in the [grip file](art/README.md#the-files-the-game-reads).
This allows up to 15 pixels of depth. The first-person view keeps its own scale even when
Combat would enlarge the model. Neither depth nor `held_size` extends the hit area.

A size is a file, `data/<pack>/slop_weapons/size/<name>.json`, with a `factor`, `items` if some weapons
differ, and `first_person` (default 1) for the first person view, where there is little room:
`{ "factor": 1.35, "items": { "slop_weapons:dagger": 1.25 } }`. A size that isn't there counts as
normal, and the log says so once. `sizes` in a weapon type and `tiers` in a size, from older packs,
are allowed and do nothing.

Slop Combat's version 2 trial overrides cosmetic size in the hands. No stock
weapon uses it yet. A straight sword starts at 0.90 blocks from the painted
grip to the tip. Add the stack's reach bonus in blocks, including the handle,
and stop at 0.84 or 1.08. For example, a short grip at ×0.98 gives 0.84.
A long grip at ×1.06 adds 0.445 and shows 1.08. The rest stays on the item
for use under the old rules. Nothing rewrites a roll. Details show **Blade
length** in blocks and the workbench compares effective lengths. See
[calibration](../combat/README.md#visible-length-in-a-version-2-trial).

## Rolled weapons

`/slopweapons give <from> [type] [rarity]` (operators) gives you a new weapon. `<from>` is a source
such as `boss` or `chest`, or a [score](../../core/README.md#the-gear-score) such as `150` or
`150-200`, `[type]` a weapon type such as `slop_weapons:hammer`, and `[rarity]` one such as
`slop_weapons:epic`, which also decides the look. `/slopweapons score` (operators) says the score of
what you hold.

First the type is picked, then rarity, a blade and a handle that fit it, all by the `weight` in their
data. Then comes what the base rolls for speed, reach, durability and block, a material that can
reach the asked score with the damage that the source rolls, by its `weight` too, and last the damage. If none can, the closest is taken, so a mob never carries what only
a boss has. A material needs something to repair it with. Now and then the handle gets another one.
Rarities come up as Common 45%, Uncommon 30%, Rare 15%, Epic 8% and Legendary 2%.

Loot tables use the function `slop_weapons:weapon`, which replaces the entry's item. `type` may be
left out or `"any"`. `source` is `chest`, `fishing`, `trade`, `mob`, `strong_mob` or `boss`; without it
the killed mob says so, and everything else is a chest:

```json
{ "type": "minecraft:item", "name": "slop_weapons:sword",
  "functions": [ { "function": "slop_weapons:weapon", "score": [120, 165], "type": "any" } ] }
```

Without a `score` it is what is usual at that source. `tiers` from 1 to 5, as older tables have them,
are still read as the scores of what they gave.

The function and the request also take `named`, the ID of a named weapon; the score then doesn't count.
Other Slop mods ask for weapons through the core's `LootRequests`.

## Named weapons

A named weapon is a fixed recipe. It can't be re-rolled at the anvil, and the workbench doesn't swap
its handle. Its gem slots are yours to fill.

**Zergit** has an iron needle and a glass belly. Each hit plants a biter. With a second
dagger both hands plant them, and with two Zergits the first hit on each enemy plants two.
Your brood on each enemy has its own count.

| | One dagger | Two daggers |
| --- | --- | --- |
| Full brood | 5 | 10 |
| First biter lost after the last hit | 4 seconds | 6 seconds |
| When full | Overwhelm | Overwhelm and send half to the nearest foe within 6 blocks, up to its limit |

After the first, one drops off each second. A full brood turns red for 3 seconds.
The host deals 25% less attack damage and moves 30% slower. Bosses take 20 stagger
instead of slowing. With Slop Combat, hold Zergit in the main hand to use **Overrun**
in slot 2. Spend all your biters on loaded enemies in this world for 1.5 damage each.
It takes 8 seconds to be ready again. A living host keeps its brood through unloading.
Time away still counts.

Slop Events supplies the Host, a rare wandering husk. Enable its encounter first.
It plants one biter per damaging touch. Each player carries their own brood, with
the solo limit and delay above. Death clears it. Time logged out counts toward decay.
Kill the Host to get one **Hungerseed**. The siege no longer awards Zergit.

Set the seed in an ordinary Epic or Legendary dagger with a blade at least as strong
as diamond. A kill with that dagger feeds an awake seed if the mob is worth experience.
Three stages show on the blade. The exact count stays on it through breakage,
storage, dropping and changes of owner. Replacing the gem destroys it and the count.
At [250 kills](src/main/resources/data/slop_weapons/slop_weapons/gem/hungerseed.json)
it becomes Zergit. Enchantments and the fraction worn stay. Its own material, rarity
and effects replace the old ones and all gems are lost. Its blade and grip are fixed. Operators can try
`/slopweapons named slop_weapons:zergit`. Tune the brood in the
[recipe](src/main/resources/data/slop_weapons/slop_weapons/named/zergit.json).
Delays, interval and duration are ticks. The [ability](src/main/resources/data/slop_weapons/slop_combat/ability/overrun.json)
sets its cooldown in seconds.

**Gravemaker** is a hammer (Legendary, Grave Slab, Long Handle, bone). Its effect, Shallow
Grave, goes off on every fifth hit on the same enemy: a mob is pinned where it stands for 2 s; a boss
takes 30% more damage from that hit and 20 stagger (stagger needs Slop Combat).

- A hit counts when it does damage: not when it is blocked, dodged or swallowed by armor, and without
  Slop Combat only with a fully ready swing. Effect damage is no hit.
- Another enemy starts the count over. Others caught in the same swing as the counted one don't.
- The count shows on the action bar, such as `Shallow Grave ●●●○○`.

With Mob Affixes, Gravemaker drops on 10% of Netherite Gravelord kills and 25% at Nether
Star. Its [recipe](src/main/resources/data/slop_weapons/slop_weapons/named/gravemaker.json)
sets the chance within the boss’s weapon drops. `/slopweapons named slop_weapons:gravemaker` (operators) gives one.

Data packs add their own as `data/<pack>/slop_weapons/named/<name>.json`:

```json
{ "type": "slop_weapons:hammer", "score": [0.9, 0.97], "rarity": "slop_weapons:legendary",
  "blade": "slop_weapons:grave_slab", "handle": "slop_weapons:long_handle", "material": "slop_weapons:bone",
  "size": "slop_weapons:great", "frame": "slop_weapons:named/gravemaker",
  "sources": [
    { "kind": "boss", "id": "slop_mob_affixes:netherite/gravelord", "chance": 0.25 },
    { "kind": "boss", "id": "slop_mob_affixes:nether_star/gravelord", "chance": 0.625 }
  ],
  "effects": [ { "id": "slop_weapons:gravemaker", "share": 0.15 } ],
  "name": { "translate": "named.slop_weapons.gravemaker" },
  "lore": { "translate": "named.slop_weapons.gravemaker.lore" } }
```

`handle_material` may be added. `score` is the range it is rolled from, `lore` may be left out, and parts and effect shares together
may not exceed `max_share`. Missing parts prevent creation. Missing effects sleep.
See [unique items](../../docs/uniques.md) for `ability`, `frame`, `looks` and `sources`. An effect only for named weapons has `"weight": 0`.

## Weapon workbench

Crafted from two iron ingots, a piece of leather and five planks (two ingots and the leather in the top row, three
planks under them, two planks as legs). An axe mines it quickest.

### Blades

The blade or head is what a weapon is made around. You can make four plain ones: the Straight Blade, the Shiv Blade, the
Maul Head and the Coulter, of copper, iron or diamond, and with Slop Metals also of cobalt or bloodiron. **All others are found**, as part of a weapon. A melee blade that is on a weapon
stays there; no bench gives it another shape, and only an upgrade at the smithing table a better metal.

With [Slop Metals](../metals/README.md#anvils) they are shaped at an anvil:

| | Copper or iron | Diamond, cobalt or bloodiron | Blows |
|---|---|---|---|
| Shiv Blade | 2 | 1 steel, 1 of it | 3 |
| Straight Blade | 3 | 2 steel, 2 of it | 4 |
| Maul Head | 5 | 3 steel, 3 of it | 5 |
| Coulter | 6 | 4 steel, 4 of it | 5 |

A Coulter costs twice each ingredient of a Straight Blade. Copper and iron need an ordinary
anvil. Diamond, cobalt and bloodiron need a steel anvil or better.

Without Slop Metals, use the crafting table. A Coulter takes six copper or iron ingots,
or four diamonds and two iron ingots. The recipe book shows the patterns.

Upgrades need Slop Core 0.73.0. Blades, limbs and whole weapons of **netherite come only from an upgrade** of a diamond one at the smithing table, with the game's template and one ingot, and those of
wraithsteel and wrathsteel [in the same way](../metals/README.md#wraithsteel-and-wrathsteel) of cobalt and bloodiron. Everything else on the weapon stays.

Put the loose blade into the upper slot, pick a handle and press Join. Of the blade's own metal the handle is free. Put
another material into the lower slot for a handle of that, which takes 4. The weapon has exactly the numbers of its materials.
Like all that is crafted it has a chance of 25% to roll a rarity, Rare at most, **once, as you take it from the bench**. How well you
struck the blade doesn't matter, and another handle never gives a second roll.

### Handles

Put a weapon in the upper slot and a material in the lower one, pick a
handle and press Swap. The new handle is made of that material and takes 4 of it; the old one breaks. The
same handle of another material is a swap too. Rarity, effects, gems, spell, enchantments, name, wear and what the
weapon rolled as its base (or its stored score) stay; damage, speed, reach, durability and the effects' numbers are worked out again.

If blade and handle now belong to another kind, the weapon becomes one; the screen says so before.
What isn't meant for the new kind stays on it: effects fall asleep and cost no damage until
another swap wakes them, and enchantments go on working. A pair that makes no kind isn't offered.

The line under the slots says why something can't be done, such as a weapon too worn for a weaker
part. A weapon without a material, such as one
from a plain `/give`, can't be reworked. Next to it lies the weapon as it will be; point at it for
its tooltip.

With [Slop Armor](../armor/README.md) the workbench takes rolled armor too, and the armor workbench
takes weapons. What an item keeps is written in the [core's README](../../core/README.md#benches).

## Vanilla's and other mods' weapons

Their melee weapons roll a rarity, effects, gem slots and a base too, by the same table as ours. They
keep their look, enchantments and abilities. A crafted one, and one that is first rolled at the
anvil, keeps its exact damage, speed, reach and durability.

**Which:** anything that doesn't stack and hits harder than a bare hand, such as swords, axes and the
mace. Pickaxes, shovels and hoes don't roll, and vanilla bows, crossbows and tridents don't yet.

**When,** once in an item's life:

| It comes from | Chance to roll |
|---|---|
| Chests, vaults, archaeology | 25% |
| Fishing | 25% |
| A trade, as you take it | 25% |
| Crafting or a crafter, as it is made or taken; Rare at most. Also our own from the workbench | 25% |
| A mob that came with it, strong or not | 10% |
| A boss | 100% |

A weapon that comes up empty stays exactly as vanilla makes it. Weapons you already have, ones from
`/give` or the creative menu, and ones a mob picked up never draw. The result slot of a crafting
grid or a trade says that the weapon may roll. The anvil rolls any of them, the first time too, for
the price of a re-roll and with every rarity.

- A smithing upgrade keeps the roll and the base.
- **Effects** work at half the strength of ours, because the damage isn't reduced for them.
  Featherweight still works fully on weapons that already have it. Giant's Grip works fully too.
- **Kind,** for which effects fit: the item tag `slop_weapons:kind/sword`, `kind/dagger` or
  `kind/hammer`, else how Slop Combat swings it, else its tags, damage and speed.
- Gems are set at the workbench. They have no handle to swap.
- Enchanting and repairing work as always. Grid repair and the grindstone refuse combinations that
  would lose a roll.
- The roll is kept in the item's vanilla custom data, so without this mod the weapon is still there.

In `config/slop_weapons.json`, under `other_weapons`: `enabled`, `chest_chance`, `fishing_chance`,
`trade_chance`, `mob_chance`, `boss_chance`, `crafted_chance`, `crafted_max_rarity` (`uncommon` or
`rare`), `effect_power` (0.5), `excluded` (item IDs or mod IDs) and `kinds` (item or mod ID to weapon
type). Items in the tag `slop_weapons:no_roll` never roll. Turning it off stops new rolls; rolled
weapons keep theirs. An effect's own `other_weapons` number scales it further.

## Tooltips

With [Slop Tooltips](../tooltips/README.md) installed, a weapon's tooltip shows its name,
rarity, damage and speed with enchantments, then groups of effects, gems and enchantments.
A bow shows shot damage and draw time. Power counts once for the whole volley, before flight and perfect timing.
A symbol marks each kind. Holding Shift adds what they do with their numbers, the parts
and the material. A named weapon's lore stays at the bottom. Without it everything shows at once, as vanilla
draws it, with long lines wrapped to fit the screen.

The details have the weapon's reach in blocks, how much its block stops of 10 damage and what stamina
that costs (with Slop Combat), and its durability, as bare numbers. Other mods' weapons have them only
if they rolled a base.

Rolled weapons, vanilla's and other mods' too, get a frame for their rarity. Those of
Legendary and the named weapons move (`animate` in Slop Tooltips' settings stops it). The frames are
ordinary tooltip styles in `assets/slop_weapons/tooltip_styles`, so a resource pack can change
them. A weapon wears the first of these that exists:

| Style | For |
|---|---|
| `<namespace>:named/<name>` | The named weapon with this ID |
| `slop_weapons:rarity/legendary` | Named weapons without a frame of their own |
| `<namespace>:rarity/<name>` | The rarity with this ID |

`node mods/weapons/art/tooltips.mjs` draws them.

## Trails with Slop Combat

The finished weapon gives the edge and the material gives the color and grain. Rarity sets the
width, light and duration through [trail styles](../combat/README.md#trails-and-hits). This works
on other rolled weapons too. No rarity gives Common. The trail of a crafted weapon reaches at most
Rare, even after an anvil roll: `crafted` in its stored `base` says that it is one. Weapons crafted
before that was stored count as found.

In `assets/slop_weapons/slop_combat/trail`, `rarity/rare.json` chooses `slop_combat:rare`.
The override in `named/gravemaker.json` chooses `slop_weapons:shallow_grave`. Its picture,
`assets/slop_weapons/textures/trail/gravemaker.png`, leaves pale grave markers in turned earth.

## Effects

A rolled weapon gets as many effects as its rarity says. Their cost comes out of its damage, so
stronger effects mean a little less damage. They work while the weapon
is in the main hand, and the tooltip names each one with its numbers.

| Effect | What it does | Numbers on crafted netherite |
|---|---|---|
| Bleeding | Each hit does damage over 3 s, up to 6 stacks. Not on skeletons, golems and others without blood | about 1 damage per sword hit |
| Grave Chill | 20% chance on a hit to slow for 3 s, half as long on bosses | 26% to 43% slower |
| Opportunist | More damage to enemies in a weak state or below 30% health | about +2 to +3 per sword hit |
| Vitality | More health | +2 to +4 health |
| Swiftness | More movement speed, at most 10% | +5% to +9% |
| Last Breath | A kill with the weapon heals | 1.5 to 2.5 health |
| Featherweight | A two-handed weapon is held in one hand, so it can be one of a [pair](../combat/README.md). Requires Slop Combat. No longer rolls on new weapons or at the anvil | on or off; takes 15% to 20% of the budget |

- Without Slop Combat only a fully ready swing counts as a hit, so fast clicking sets off nothing.
- Damage from an effect ignores armor and never sets off an effect, so a kill by bleeding doesn't
  heal.
- Effects never harm villagers or your own pets, and other players only where PvP is allowed.
- Health that goes with a weapon comes back if you take it in hand again within 3 s.
- An effect that needs a mod that isn't there or that isn't for this kind of weapon, or any effect of a
  broken weapon, is asleep: the
  tooltip says why, and it costs no damage.

### Numbered abilities

Hold the weapon in your main hand. The tooltip lists its numbers and any keys you rebound.
**1** is reserved for the weapon kind, such as Passing Cut on swords with Slop Combat.
From **2** through **9**, the named weapon's own ability comes first, then a keyed spell,
other keyed effects and finally gem skills in socket order. Passive spells and gems take no key.
A sword with a keyed spell and Left-Behind Shade uses **2** for the spell and **3** for Shade.

Old items need no changes. A pack's `slop_weapons:use` trigger and a mod's `GemBehavior.skill`
get numbers automatically. Each press reaches just that ability. V is no longer a weapon key.
The old half-second repeat limit applies separately to each use effect. Shade keeps its own rest.
Rebind under Controls → Slop Combat, or Slop Weapons without Combat. Without Combat, the
weapon kind and named moves are unavailable, but keyed effects and gems still work.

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

## Lesser spells

Each weapon of ours has one spell slot beside its effects and gems. A fully arcane weapon has a
50% chance to fill it when found or re-rolled. With only an arcane head the chance is one in three,
with only an arcane handle one in six. The other materials give no chance by default. The eligible
spells are equally likely, whatever the rarity.

| Spell | What it does |
|---|---|
| Echo | Every fourth hit on the same enemy, a ghost of the striking weapon repeats the swing half a second later for half the damage of that hit. Another enemy starts the count over. |
| Gathering Light | After 4 seconds without hitting anyone, four crystals fly into your next hit and shatter, throwing the target about 5 blocks on level ground. A boss stays put and takes 15 stagger instead. |
| Late Fire | A heavy hit marks an enemy for 4 seconds. The rune bursts for 30% of the damage your subsequent hits dealt to that enemy, up to 1.5 times the planting blow. Other enemies within 2.5 blocks take half the burst. It rests 10 seconds from planting. |

The ghost keeps the blade, handle, materials and size it had on the hit. Late Fire’s shards
reach the edge of the burst and grow as you feed it. Each release takes one message. The
client draws the motion, dims it with Hide Lightning Flashes and uses fewer shards with
lower particle settings.

- A spell sleeps when the weapon breaks or loses its last arcane part. The workbench keeps the
  slot as it was. A re-roll replaces it and can leave it empty, even if it held a spell.
- In a pair, the striking weapon sets off its spell. Both hands share counts and rests, even
  across swaps. Either hand can feed an existing rune. Damage from effects and spells never counts.
- Without Slop Combat, fully ready swings count, bosses have no stagger bar and Late Fire
  sleeps and doesn't roll.
- Existing weapons start with the slot empty. Arcane parts already on them pay the same price.
  Wear is clipped if necessary so the change alone cannot break a weapon.

The optional `spell` in `slop_weapons:weapon` holds only the ID. A missing spell file leaves the ID
on the weapon. For example, give yourself Echo with

```
/give @s slop_weapons:sword[slop_weapons:weapon={base:{damage:1.0d},material:"slop_weapons:amethyst",blade:"slop_weapons:straight_blade",handle:"slop_weapons:short_grip",spell:"slop_weapons:echo"}]
```

Pack files in `data/<pack>/slop_weapons/spell/<name>.json` use the [effect](#own-effects) format
with a trigger and actions. Leave out price and share. Use a distinct ID from other effects and
name it with `effect.<pack>.<name>`. See the [three files](src/main/resources/data/slop_weapons/slop_weapons/spell)
for the `after_pause` condition and the `echo`, `flash`, `throw`, `in_full` and `late_fire` actions.
`in_full` holds another `action` and counts even a small blow as a whole swing.
Times, including `cooldown`, are in seconds. For Late Fire, `cap` counts heavy blows and
`splash` is the fraction of the burst that nearby enemies take.

## Re-roll at an anvil

Put a weapon on the left and 8 amethyst shards on the right. For 10 levels you get the same weapon
with a new rarity, new effects and another roll for the spell slot. Base or stored score, type,
parts, material, name and wear stay.

- The result slot shows `???`: nothing is rolled until you take the weapon, so there is no looking
  first. Each roll is as likely as for a new weapon, so you may get the same or a worse one.
- The price is the same every time. Weapons never gather vanilla's repair cost, so repairing them
  doesn't get dearer either. Renaming in the same step costs 1 level more.
- Bows keep their rolls.
- A damaged weapon with its repair material is repaired, not re-rolled.
- Named weapons and weapons with damaged data are refused.
- Gems without a slot in the new rarity break. The tooltip of the result warns first.

The price is the item tag `slop_weapons:reroll_material` and two settings below.

## Gems

Gems change how you fight. They cost the weapon nothing. Epic weapons have one gem slot and
Legendary weapons two. Giant's Grip fits melee weapons only. One already set on a bow stays
there asleep until replaced. The two bands on the bow grip show the stones.

| Gem | What it does |
|---|---|
| Blood Debt | Damage you take is held back for 4 s. Your hits pay it off with half of what they deal. What is left then hits at once and can kill |
| Left-Behind Shade | Its numbered key leaves your shade where you stand. Press it again within 6 s to go back to it, at most 16 blocks away. Then it rests 12 s |
| Giant's Grip | Its weapon is held in one hand, so a two-handed one can be one of a pair. It works from either hand, doesn't count toward the two at work, and each weapon needs its own. Requires Slop Combat. No longer found in new loot. You can still set loose gems you already own |

- **Setting:** at the weapon workbench, choose the Gems tab, put the gem in the lowest of the three
  slots, pick a gem slot and press Set. A gem that is already there breaks; the screen says so
  first. A weapon can't hold the same gem twice.
- **How many work:** at most 2 per weapon and 2 per player. The main hand counts first, then the off
  hand. The others sleep, and the tooltip says why: the same gem works only once, a broken weapon's
  gems sleep, and so do the off hand's while a two-handed weapon is in the main hand.
- **Finding them:** chests in ancient cities, bastion treasure rooms, stronghold libraries and
  end cities hold Blood Debt or Left-Behind Shade 15% of the time, with equal chances.
  `/give @s slop_weapons:gem[slop_weapons:gem="slop_weapons:blood_debt"]` gives one.
- **Blood Debt:** armor, resistance and absorption count before damage is held. The void and `/kill`
  aren't held. The debt stays when you swap weapons, change worlds or log out, and only your death
  ends it. Payment needs the gem at work; without Slop Combat only fully ready swings pay.
- **Shade:** you must stand on the ground to leave it. Going back is refused, and the shade stays,
  if its place is filled, its floor is gone, it is too far or in another world. You can't go back
  while riding or sleeping.

A gem is a file, `data/<pack>/slop_weapons/gem/<name>.json`:

```json
{ "slots": ["weapon", "ranged"],
  "behavior": { "type": "slop_weapons:blood_debt", "seconds": 4, "repaid": 0.5 },
  "color": "#C4343A", "weight": 10, "model": 1 }
```

A gem's `slots` can include `weapon` (melee, the default), `ranged` (bows) and `magic` (casting
items). A gem outside its kinds sleeps and the bench refuses to set it there.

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

`mixed_materials` (default 0.1) is how often a found weapon's handle is of another material than its
head.

Data packs change `data/<pack>/slop_weapons/` `weapon_type`, `head_class`, `handle_length`, `part`,
`material`, `material_family`, `found_base`, `rarity`, `effect`, `spell`, `gem`, `named`, `size` and `power_curve`, read when the world starts. A file
with a mistake is skipped and the log names it.

### Own rarities

`data/<pack>/slop_weapons/rarity/<name>.json`: `{ "effects": 2, "gems": 1, "weight": 8,
"color": "#9B59D0", "form": 4 }`. `weight` is how often it comes up, and `form` how grand its weapons
[look](#looks), from 1 to 5; it may be left out.

### A new kind of weapon

It takes no code. A glaive with a head of its own on our long handles:

| File in `data/<pack>/slop_weapons/` | What it holds |
|---|---|
| `head_class/glaive.json` | `{}` |
| `part/glaive_blade.json` | `{ "slot": "blade", "class": "<pack>:glaive", "weight": 10 }` |
| `weapon_type/glaive.json` | `{ "item": "<pack>:glaive", "head": "<pack>:glaive", "handle": "slop_weapons:long", "attack_speed": 1.0, "damage_factor": 1.0, "weight": 10 }` |

- **Classes and lengths:** our heads are `straight`, `short`, `hammer` and `great_blade`. Handles are `short` or `long`. A new
  length is `handle_length/<name>.json` with `{ "two_handed": true }`; kinds with such a handle take both
  hands unless they say `two_handed` themselves.
- **Parts:** a blade has a `class`, a handle a `length`. `speed_factor` (1), `reach` (0), `share` (0) and
  `weight` (10) may be added. Set `found_only` to true to exclude a part from crafted rolls
  and leave out its loose blade recipes to keep it exclusive to finds.
- **Materials:** `{ "items": "#c:ingots/copper", "family": "slop_core:metal", "level": 5.5,
  "durability": 600, "color": "#D07A4E", "swap_cost": 4, "weight": 10 }`. The families `slop_core:metal` (the default),
  `slop_core:bone` and `slop_core:arcane` mean the same on armor; a pack may name its own. `level` is the damage of a plain
  sword of it (default 6, as iron). `swap_cost` is
  what a part takes at the workbench, and with weight 0 the material is never found. `light`
  (`"#40D080"`) is the color of the magic in an arcane weapon, purple without it. `trait` names a trait of
  [how the metal plays](../../docs/metals.md#traits-a-metal-that-changes-how-one-plays).
- **What finds roll** is `found_base/<source>.json`, such as `{ "damage": [0.95, 1.15],
  "speed": [0.98, 1.03], "reach": [0.98, 1.03], "durability": [0.95, 1.15], "block": [0.95, 1.15] }`.
  What is left out is always 1.
- **What a material gives and takes** is its family's file,
  `data/<namespace of the family>/slop_weapons/material_family/<name>.json`, such as
  `data/slop_core/slop_weapons/material_family/bone.json`:
  `{ "damage": 0.9, "block_leak": 0.8, "block_cost": 0.75, "armor": 2,
  "without_combat": { "armor": 4, "knockback_resistance": 0.1 } }`. `damage`, `durability`,
  `block_leak` (what a block lets through) and `block_cost` are factors, armor is at most 8, and
  what is left out changes nothing. `without_combat` takes the place of `armor` and the blocks
  without Slop Combat. A material with a `trade` of the same fields replaces single numbers of its
  family. `spell_chance` is the chance from 0 to 1 of filling the spell slot. Head and handle
  contribute in the same proportions as for damage. The trades marked `only_with_spells` now apply.
- **The item** has to be there before data is read, so the pack must be a mod: a jar whose
  `fabric.mod.json` names it, still without code. The kind's item is then `<mod ID>:glaive`.

  ```json
  "custom": { "slop_weapons:items": ["glaive"] }
  ```

  Add it to the item tag `slop_weapons:weapons`, so that it takes enchantments, to the weapon type tag
  `slop_weapons:any`, so that it rolls effects, and give it a model with the parent
  `slop_weapons:item/sword` or `slop_weapons:item/hammer` and a name in the language file. A mod with code
  can call `WeaponKindItems.register` instead. Players without the jar are turned away as they join,
  with a message that names it.
- **How it is swung** says Slop Combat's `slop_combat/weapon`, see [there](../combat/README.md).
- **Pictures** for new parts, or shared ones for all kinds: [art](art/README.md).

`/slopweapons kinds` (operators) lists which heads and handles make which kind, and which make none.
The log names the latter as the world starts, and any class, length or item that isn't there, a part
no kind has, and two kinds for one pair.

Packs from before classes and lengths still work: a kind may list its parts in the tags `blades` and
`handles`.

The agreed design is in [combat-and-weapons.md](../../docs/combat-and-weapons.md).
