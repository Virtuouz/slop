# Slop Armor

Rarity, effects and gems for armor, vanilla's and other mods', and a workbench that sets the
gems. **It is in development.**

For Fabric on Minecraft 1.21.1. The server and every player need it. It works without the other Slop
mods. It requires Fabric API and includes Slop Core 0.79.0.

It adds [two named sets](#named-sets), [gems](#gems) and one block, the [armor workbench](#armor-workbench).
Armor that never rolled stays as it was, except that [trims](#trims) do something. A roll on vanilla
armor keeps its look, enchantments, trim and abilities. The roll lives in the item's custom data,
so without this mod vanilla armor still works.

With Slop Combat, armor also has a [weight](#weight), rolled or not.

## How strong armor is

**Crafted armor is the baseline.** A find rolls one percentage of its material's level for
protection, toughness and durability. A new material keeps that percentage. For example, a 103%
diamond piece becomes a 103% netherite piece at the smithing table. An anvil never changes it.

| Source | Base |
|---|---|
| Crafting | 100% |
| Chests, fishing, trades and ordinary mobs | 98–104% |
| Strong mobs, including wither skeletons and piglin brutes | 102–106% |
| Bosses | 105–110% |

Iron, diamond and netherite have levels 1, 2 and 3. The percentage multiplies toughness and
durability directly. For armor points, take the change in level times 10/3 and add it to the
crafted piece. This gives the same gain in each slot. At 105% a netherite piece gains half a point,
at 110% one point. Effects still cost a little armor. The tooltip gives one total for each attribute.

Older armor keeps its values, including the old bonuses. For armor of another mod the starting
level comes from the item's own armor and toughness together, compared with vanilla in that slot.
The [gear score](../../core/README.md#the-gear-score) for loot also counts the material's trade,
effects and gems. Players judge the piece by its numbers.

### Damage taken in full netherite

Health points lost to one melee hit on Normal. All four pieces have the same base, without armor
effects, gems, trims, blocking or weight changes. Protection IV means all four pieces. The last
row adds Resistance III from a Potion of the Turtle Master. Bosses are balanced for enchanted
netherite and potions at the crafted baseline.

| Attacker | Hit | Crafted (100%) | Lowest find (98%) | Highest find (110%) |
|---|---:|---:|---:|---:|
| Zombie | 3 | 0.67 | 0.79 | 0.60 |
| Enderman | 7 | 1.79 | 2.08 | 1.40 |
| Ravager | 12 | 3.55 | 4.05 | 2.40 |
| Netherite boss | 30 | 13.20 | 14.49 | 7.99 |
| Same, with Protection IV | 30 | 4.75 | 5.22 | 2.88 |
| Same, with Protection IV and Turtle Master | 30 | 1.90 | 2.09 | 1.15 |

Calculated with Minecraft's damage rules. The game rounds the suit's armor down before a hit.
The three suits have 20, 19 and 24 whole armor points and 12, 11.76 and 13.2 toughness.
The boss hit is the default `melee_damage` of a Netherite boss in Slop Mob Affixes.
`ArmorValueGameTest.damageAtTheEndsOfTheFoundRange` equips the suits, applies each raw hit
and prints the damage taken.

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

**Extra armor** that always rolls can turn up in two places.

- A boss that may give weapons with a score of 212 or more gives a piece as well, 10% of the time. This is any boss that
  asks the core for such a reward, such as the Nether Star bosses of Mob Affixes.
- Ancient cities, bastion treasure rooms and end cities have a 1% chance of an extra piece near the top of the chest range.

`/sloparmor give <from> [type] [rarity]` (operators) gives a piece: from a source such as `boss`, or with a score such as `212` or `150-200`, a rarity such as `slop_armor:epic`, and as type
`slop_armor:head`, `chest`, `legs` or `feet`. `/sloparmor score` says the score of the piece you hold.

## Re-roll at an anvil

Armor on the left, 8 amethyst shards on the right: for 10 levels it gets a new rarity and new
effects, of every rarity, the first time too. Strength, enchantments, trim, name and wear stay. The
result shows `???` until you take it. Damaged armor with its own repair material is repaired
instead. Gems without a slot in the new rarity break, and the tooltip warns first.

Grid repair and the grindstone refuse combinations that would lose a roll.

## Armor workbench

Crafted from two iron ingots, a piece of leather and five cobblestone, blackstone or cobbled
deepslate (ingot, leather, ingot in the top row, three stones under them, two as legs). A pickaxe
mines it quickest.

A leather-topped table on a stone foot, with an armor stand, a plate stake and a jeweler's lamp.

It lines pieces of [named sets](#named-sets), and sets gems: put rolled armor in the upper slot and
a gem in the lowest one, pick a gem slot and
press Set. The piece as it will be lies next to the text; point at it for its tooltip. A gem that is
already in that slot breaks, and the screen says so first. A piece can't hold the same gem twice,
and a gem goes only into the kinds of gear it is for. A gem costs nothing but itself, and everything
else about the piece stays, as written in the [core's README](../../core/README.md#benches).

With [Slop Weapons](../weapons/README.md) it takes weapons too, and the weapon workbench takes armor.

## Effects

Effects change how you move and fight; none of them prevents death. Each costs a little protection,
0.1 to 0.2 armor points, at most 0.6 on a piece. The tooltip has already taken this off. The same effect on a second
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

## Named sets

**Dead King's Embrace** and **The Absent**: wear two or four pieces of one for its bonus. A piece is an item like
any armor and rolls, takes gems, trims and enchantments in the same way. It has two parts, and a rarity:

- **The shell** is the outside: the look, the weight, and the set. It
  stays as it is.
- **The rarity** decides how grand each piece looks, from 1 (Common) to 5 (Legendary), each by its own.
  Without one it is the plainest, and the anvil's preview shows that too. No number changes with it.
- **The lining** is the inside and does one small thing. Any lining fits any shell,
  and a [workbench](#armor-workbench) swaps it.

| | Dead King's Embrace | The Absent |
|---|---|---|
| Weight | Heavy | Light |
| 2 pieces | **Loose Rib:** a hit that takes 15% of your health knocks a rib off you, about 3 blocks away. Step on it within 5 s, and your next blow pins what it hits for 1 s | **Thin Place:** sneak and jump, and you come out up to 4 blocks further the way you move. Not through walls; rests 10 s. If a [Flow trim](#trims) is ready, it has the jump, and Thin Place doesn't rest for it |
| 4 pieces | **The Embrace:** after three ribs, the arms on your back seize the next enemy that hits you up close, and hold it for 1.5 s | **Open Rift:** the place you stepped out of stays open for 4 s, and shots that fly into it come back out at whoever fired them |
| Repaired with | Bones | Ender pearls |

With two pieces of each, Thin Place takes you to a rib that lies within reach. Bosses are never held,
only slowed.

| Lining | What it does | Costs |
|---|---|---|
| Quiver Hide | Half of the arrows you shoot, and of those that hit you, end up in your inventory | 6 leather |
| Marrow Fat | You can always eat, and up to 10 hunger beyond full is kept for later | 16 bone meal |
| Winter Pelt | Soul sand, honey, cobwebs, powder snow and thorns slow you 60% less | 8 rabbit hide |
| Burial Cloth | When you die, this piece stays on you. The lining burns up | 1 ghast tear |
| Pearl Silk | Ender pearls don't hurt you, and 40% come back to your hand | 12 string |
| Sleepless Cloth | No phantoms, and at night you mine 25% faster | 4 phantom membranes |
| Hanging Thread | Hold sneak while you fall to hang in the air for 1.5 s, once until you land | 8 chorus fruit |
| Anchor Cloth | Hold sneak while gliding to stop in the air and come down gently. Flying into a wall doesn't hurt | 1 shulker shell |

The same lining on a second piece adds half as much, on a third a quarter.

Each set has one recipe per slot. Crafted pieces protect and last like
iron. Dead King's Embrace takes bone blocks and leather. The Absent takes obsidian and ender pearls,
with black wool for all but the boots. Loot can give either set at iron, diamond or netherite
strength, with a lining and a [found base](#how-strong-armor-is).

**Swapping the lining:** the workbench's tab Lining takes the lining's material. The old lining is lost,
and everything else about the piece stays: shell, strength, roll, gems, trim, enchantments, name and wear.

For operators, `/sloparmor wear <shell> <rarity> [lining]` puts a full set on, as strong as netherite, and `/sloparmor refit lining
<lining>` lines the piece in the main hand without a bench, paid from the other hand.

## Free pieces

Smithing upgrades for cobalt and bloodiron shells need Slop Core 0.73.0.

Wrap, mail and plate each look different in metal, bone and arcane. Turn the setting
`free_pieces` off to keep such pieces out of loot and to hide the bench's tab Shell.

A piece that belongs to no set is put together from a cut, a material and a lining. Every combination
works.

| Cut | Weight | A new shell takes |
|---|---|---|
| Wrap | Light | 4 of the material |
| Mail | Medium | 6 |
| Plate | Heavy | 8 |

| Material | One piece | Four pieces | Made of, and repaired with |
|---|---|---|---|
| Metal | Changes nothing | | Iron ingots |
| Bone | 5% more knockback resistance, blocks let through and cost 3% less, 2% less melee damage | 20%, 12%, 8% | Bones |
| Cobalt, with Slop Metals | [As good as diamond](../metals/README.md#cobalt-and-bloodiron). Rolls cost 5% less stamina, 1.25% more damage taken | 20%, 5% | Cobalt ingots |
| Bloodiron, with Slop Metals | As good as diamond. Up to 2% more damage with each hit in a row, 0.75% more damage taken | 8%, 3% | Bloodiron ingots |
| Wraithsteel, with Slop Metals | [As good as netherite](../metals/README.md#wraithsteel-and-wrathsteel). Four pieces give a second roll, 2.5% more damage taken | 10% | An upgrade of cobalt. Wraithsteel ingots |
| Wrathsteel, with Slop Metals | As good as netherite. Up to 3% more damage with each hit in a row, up to 2% more taken | 12%, 8% | An upgrade of bloodiron. Wrathsteel ingots |
| Arcane | Changes nothing yet. Once armor has spells: often one of them, for 0.25 armor points and 20% durability | 1 point less | Lapis lazuli |

- The numbers of worn pieces are added up. Blocks need Slop Combat.
- No material adds armor points. Matching materials give no bonus; only sets have bonuses.
- Pieces of a set have a cut and a material as well, but gain and pay nothing for it.
- The tab Shell makes a new shell of what lies in the middle slot. The old one is lost. The base percentage, roll, gems,
  trim, enchantments, name, wear and lining stay. A piece so worn that the new shell would break is refused.
- Loot seldom mixes odd pairs, such as an arcane plate.

The tooltip of a piece you wear sums up everything you wear: weight, materials and bonuses.

For operators, `/sloparmor assemble <cut> <material> <rarity> [lining]` puts four pieces on, as strong as netherite, and
`/sloparmor refit shell <cut>` changes the one in the main hand, paid from the other hand. Both work
without the setting.

Limbs that Slop Combat bends bend the armor with them. A cape hides what is on the back. Beyond 20
blocks, and for all but the 8 nearest wearers in a crowd, only the larger parts are drawn.

## Trims

Every armor trim does something, on any armor, rolled or not. The more pieces share a pattern, the
stronger it is. Patterns can be mixed: each counts its own pieces. None adds damage, armor or health.

On a mob with an [occupation](../occupations/README.md), Ward shortens harmful effects,
Tide helps it swim and breathe, and Rib cooks meat from its kills. Matching pieces count together.
Materials can help for piece count, health, open sky, depth, dimension and recent hits. The mob
checks these when it uses the trim, without a player's lingering bonus. Other patterns and gems
show on the armor and keep their usual uses for a player who gets it.

| Pattern | 1 | 2 | 3 | 4 | 4 with material | What it does |
|---|---|---|---|---|---|---|
| Shaper | 1 | 1.75 | 2.5 | 3 | 3.5 | You build and mine from this many blocks farther away. Not for hits |
| Coast | 5 | 7 | 9 | 12 | 14 | Items within this many blocks come to you, unless you sneak. Not what a player threw, what you have no room for, and what is behind a wall |
| Sentry | 50% | 60% | 70% | 80% | 90% | You walk at this part of your speed while eating, drinking or drawing a bow or crossbow, instead of 20%. You can't sprint, and shields slow you as always |
| Ward | 35% | 45% | 55% | 70% | 75% | Negative effects end this much sooner; those of bosses half as much. Not omens, instant effects and those without an end |
| Host | 40% | 60% | 80% | 100% | 120% | Good effects of potions you drink last this much longer. Players within 8 blocks get half of that time, except those of another team |
| Eye | 40% | 55% | 70% | 85% | 100% | You see in the dark, this much of Night Vision, but not in Darkness or Blindness. Endermen don't mind your look |
| Snout | every 4th | every 3rd | every 2nd | all | all, every 4th triple | Piglins stay calm, also when you open chests or mine gold, and these barters pay double. With four pieces brutes leave you alone until you strike |
| Flow | 4 | 5 | 6.5 | 8 | 9 | Sneak for a second, then jump: wind throws you this many blocks up. The fall counts from where you started. Rests 8, 6, 5, 4 or 3 s |
| Vex | 1 | 2 | 3 | 4 | 5 | Sneak and walk against a wall for a second to slip through, if it is at most this many blocks thick. Rests 30, 22, 15, 10 or 8 s |
| Spire | 12 s | 9 s | 7 s | 5 s | 4 s | Jump while gliding: your elytra beat and push you like a rocket, then rest this long. Three pieces and elytra count as four |
| Dune | 15% | 20% | 30% | 40% | 45% | After 4 s of sprinting you run this much faster, until you stop, strike or are hit |
| Tide | 50% | 65% | 80% | 100% | 120% | You swim this much faster and see clearly under water. Your air lasts 2, 3 or 4 times as long, and with four pieces without end |
| Wild | 16 | 32 | 64 | 128 | 160 | Chop one log, and up to this many more of the tree fall. Not while you sneak |
| Rib | every 10th | every 8th | every 6th | every 4th | every 3rd | Ore drops smelted, and what you kill drops its meat cooked. These ores give one more. Silk Touch works as always |
| Bolt | 6 | 8 | 10 | 12 | 14 | Mine an ore, and you alone see more of its kind within this many blocks through stone, for 5 s |
| Raiser | 3×3 | 5×5 | 7×7 | 9×9 | 11×11 | Right-click a ripe crop to harvest and replant this field. Not while you sneak |
| Silence | 16 | 24 | 32 | 40 | 48 | Whatever moves within this many blocks shows through walls, for you alone. Not who sneaks. With four pieces sculk and the Warden take you for their own, until 60 s after you hurt a Warden |
| Wayfinder | 1,000 | 1,750 | 2,500 | 4,000 | 5,000 | Your compass points to the nearest structure within this many blocks that you haven't been to. With four pieces it says what it is. Sneak to see the way to spawn |

The bosses of Slop Bosses have six patterns more. Slop Armor knows them by name only, and neither mod
needs the other: without Slop Armor they are a look, without Slop Bosses there is nothing to wear.

| Pattern | 1 | 2 | 3 | 4 | 4 with material | What it does |
|---|---|---|---|---|---|---|
| Morwenna | 2 s | 3 s | 4.5 s | 6 s | 8 s | A roll leaves a line of black fire that burns this long. Ordinary mobs don't cross it, and it hurts nobody. With four pieces it closes into a ring around you, every 12 s at most. Needs Slop Combat |
| Celophane | 4 | 5 | 6.5 | 8 | 9 | Where your ender pearl lands, enemies within this many blocks are drawn together, for 1, 1.5, 2, 2.5 or 3 s |
| Aveline | 3 | 4 | 5 | 6 | 7 | Your first blow within a second after a roll carries you up to this many blocks to whom you look at. Needs Slop Combat |
| Ondine | 3 s | 5 s | 7.5 s | 10 s | 12 s | Splash potions you throw also leave a cloud for this long |
| Frater 474 | stacks | off hand | tools | shulker boxes | bundles | When the last of a stack in your hand is used up, the next one from your inventory takes its place. Each piece adds something: your off hand, tools that broke, and reaching into boxes and bundles you carry |
| Bula | 60 s | 120 s | 180 s | stays | stays | Sneak and hold use for half a second with an empty hand: a pale horse comes, for this long or until you get off. It rests 300, 210, 120, 30 or 20 s, and gallops over water with four pieces |

**Black fire** stops mobs however they move, also when they leap or are pushed, and up to 3 blocks high.
It doesn't stop bosses, pets, what a player rides, players and projectiles. A mob that stands in it gets out.

**The pull** leaves alone bosses, players, villagers and your pets, and is weaker for whoever resists
being pushed back. A new pearl ends the last pull.

**The step** is a run, not a teleport. Walls stop it, nothing protects you on the way, and it ends a block in
front of the target. It goes to whoever you may harm, so to other players only with PvP. A roll goes about
as far and may be used against bosses, so this may too: it doesn't ask `MayMove`. Whatever else lengthens
such a blow shares the core's `RollStrikes`, and the longest of them counts, once.

**The cloud** is the game's own, as a lingering potion leaves one, and does to other players what that would.
Water leaves none.

**The refill** goes by what the game counts as used up or broken, so what you drop or put away stays away.
A stack is replaced by exactly the same item, a tool by any of its kind. What is in the tag
`slop_armor:never_refilled` isn't replaced: totems, which would save a life.

**The horse** is yours alone, carries nothing and leaves nothing. It asks `MayMove`, so it doesn't come to a
boss's fight and leaves when one begins.

**Wild** fells logs of one kind that hang together, from the chopped one upwards, and only if at least five
leaves hang on them that grew there. So houses stay, and so do huge fungi, whose blocks don't tell whether
they grew. Eight logs fall in a tick. Each is broken by you, with your tool's wear, and mods that protect
land are asked about each; the first refusal ends it. It also ends before your tool breaks, and if you
change the tool. Creative players chop one log at a time.

**Rib** changes only what drops anyway. An ore that drops itself, as some mods have, gives no extra one,
or it could be placed and mined for ever. No experience is given for the smelting.

**Bolt** goes by the tags `c:ores` and `c:ores/...`, so deepslate ore counts as the same kind.

**Raiser** harvests whatever `CropBlock` is ripe, also of other mods, and nether wart. Each plant is asked
about as if you broke it.

**Silence** shows only what the server sends to your game anyway.

**Wayfinder** needs an ordinary compass in your inventory, not one bound to a lodestone. The search runs
beside the server and never stops it. A place counts as visited once you are inside it or at its door, with
the trim or without it; if there is nothing after all, once you arrive. The last 4,096 places are kept with
you. Structures in the tag `slop_armor:wayfinder_skips` are left out: mineshafts, ruined portals, buried
treasure and nether fossils. Each structure can have a name, as the translation
`structure.<namespace>.<path>`.

**Flow, Vex and Spire** ask the core's `MayMove` first, so in a boss's fight they do nothing. Nor do they
while something else holds your body, such as a possession. A refusal costs no rest.

**Vex** never ends in a block. It needs room for a standing body behind the wall and a floor at most 3 blocks
below, and never leads into water, lava or fire. Nobody gets through blocks that can't be broken, nor
through those in the tag `slop_armor:not_passed`: obsidian, reinforced deepslate, vaults and spawners. Mods
that protect land are asked as if the player broke each block of the wall and the floor on both sides, through
Fabric's `PlayerBlockBreakEvents.BEFORE`. Nothing is broken, but a mod that writes down refused attempts may
write one down. To switch Vex off on a server, put `minecraft:vex` into `trims.disabled`.

**The material** counts as one piece more while its condition holds, and up to 3 s longer. A few sparks
in its color show when that begins. Several materials on one pattern help only once.

| Material | Helps |
|---|---|
| Iron | While it is the only piece with its pattern |
| Netherite | While all four pieces have its pattern |
| Copper | Under open sky |
| Diamond | Below height 0 |
| Quartz | In the Nether and the End |
| Amethyst | At full health |
| Lapis | With 30 levels or more |
| Gold | For 10 minutes after eating something golden |
| Redstone | For 10 s after hitting an enemy |
| Emerald | With another player or a pet of yours within 16 blocks |
| Cobalt, with Slop Metals | For 10 s after a roll, which needs Slop Combat |
| Bloodiron, with Slop Metals | At half health or less |
| Wraithsteel, with Slop Metals | For 10 s after a roll, which needs Slop Combat |
| Wrathsteel, with Slop Metals | At half health or less |

The tooltip of a trimmed piece names the numbers and says whether the material helps just now, and that of a
smithing template says what its pattern would do. What rests or is counted, such as Snout's barters,
belongs to you and not to the armor: changing armor resets nothing.

## Weight

Only with [Slop Combat](../combat/README.md). Without it, weight does nothing and isn't shown.

| | Light | Medium | Heavy |
|---|---|---|---|
| Armor | Leather, chainmail, The Absent | Netherite and everything not listed | Iron, Dead King's Embrace |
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

The rarity, effects and gems come under the name. Each attribute shows its total, including what the material and effects change. With
[Slop Tooltips](../tooltips/README.md) each kind of line has a symbol. A tunic marks
set bonuses and a knot marks the trim. Hold Shift to see their numbers. Rolled armor gets the same frames as weapons, by its rarity: the style
`<namespace>:rarity/<name>`.

## Settings

`config/slop_armor.json`, applied by `/slop reload`. Armor that is worn follows once it is put on
again.

| Setting | Default | |
|---|---|---|
| `enabled` | `true` | Off, nothing new rolls. Rolled armor keeps its roll |
| `found` | | `raised_armor` (0.5) and `best_armor` (1) for older finds only, `weights` (iron, diamond and the sum of the last three for netherite), `boss_chance` (0.1), `deep_chests` (loot tables, applied by `/reload`), `deep_chest_chance` (0.01) |
| `effects` | | `armor` (5; an effect's share times this is what it costs), `max_share` (0.12, the most a piece pays), `still_seconds` (1), `fall_blocks` (4), `heavy_hit` (0.2) |
| `chest_chance`, `fishing_chance`, `trade_chance`, `mob_chance`, `boss_chance`, `crafted_chance` | see above | |
| `crafted_max_rarity` | `rare` | |
| `weight` | | `enabled` (`true`), `pieces` (3), and for `light` and `heavy`: `roll_cost`, `stamina_delay`, `block_leak`, `block_cost` and `armor`, where 1 changes nothing, and `knockback_resistance`, which is added (0) |
| `trims` | | `enabled` (`true`; off, trims only look good), `disabled` (`[]`; patterns that do nothing, such as `minecraft:ward`), `most_logs` (`160`; of one tree), `most_ores_shown` (`32`, at most 256), `search_blocks` (`4096`; what Bolt reads in a tick for one player). Applies to worn armor within a second |
| `free_pieces` | `true` | Whether loot and benches give [pieces that belong to no set](#free-pieces) |
| `excluded` | `[]` | Item IDs or mod IDs that never roll |
| `gems_per_piece` | 2 | |
| `gem_chests` | see [gems](#gems) | Loot tables, and the table with gems that each also rolls. Applied by `/reload` |
| `reroll_materials`, `reroll_levels` | 8, 10 | |

## For data packs

**Item tags:** `slop_armor:no_roll` never rolls. `slop_armor:reroll_material` is what the anvil takes.
`slop_armor:found/1`, `found/2` and `found/3` are what loot picks from. For our shells they give
the crafted numbers of iron, diamond and netherite respectively.

**Found bases** live in `data/slop_armor/slop_armor/found_base/<source>.json`, for example
`{"level": [0.98, 1.04]}`. The files are `chest`, `fishing`, `trade`, `mob`, `strong_mob` and
`boss`. A missing file gives 100%. Crafting always gives 100%.

`slop_armor:weight/light` and `weight/heavy` say how heavy a piece is; in neither or both it is medium.

**Loot tables** use the function `slop_armor:armor`, which replaces the entry's item. Both `type`
and `source` are optional. The source limits the base even if the requested score is out of reach.
In that case the closest piece wins.

```json
{ "type": "minecraft:item", "name": "minecraft:netherite_helmet",
  "functions": [ { "function": "slop_armor:armor", "score": [160, 165], "type": "slop_armor:head" } ] }
```

The table `slop_armor:deep` asks for 160 to 165. Those with gems are in
`slop_armor:gems/`. Their function `slop_armor:gem` picks one of `gems`, or of all if that is left out,
by the gems' `weight`.

**Rarities** are `data/<pack>/slop_armor/rarity/<name>.json`, written like
[those of weapons](../weapons/README.md#own-rarities) with a `form` for the look of our own sets, **effects**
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
| `conditions` | `open_sky`, `full_health`, `below` (`height`), `in_dimension` (`dimensions`), `levels` (`least`), `ate_golden` (`seconds`), `struck` (`seconds`), `rolled` (`seconds`), `half_health`, `companion` (`blocks`), and for trims `pieces_alike` (`pieces`) |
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

**Shells** are `data/<pack>/slop_armor/shell/<name>.json`:

```json
{ "look": "slop_armor:rift_set", "weight": "light", "repair": { "item": "minecraft:ender_pearl" }, "found": 10,
  "two_pieces": { "type": "slop_armor:thin_place", "blocks": 4, "rests": 10 },
  "four_pieces": { "type": "slop_armor:open_rift", "open": 4, "radius": 1.25 } }
```

`weight` is `light`, `medium` or `heavy`, and `found` says how often loot picks it. `cut` and `material` may
say what it is made of; it gains and pays nothing for that. The bonuses are
`loose_rib` (`hit`, `lies`, `pins`), `embrace` (`ribs`, `holds`), `thin_place` and `open_rift`, and may be
left out. Shots of types in the tag `slop_armor:not_returned` fly through a rift. The name is the text
`shell.<pack>.<name>`, and `shell.<pack>.<name>.of` in the names of its pieces, as in "Helmet of the Absent".

**Cuts** are `data/<pack>/slop_armor/cut/<name>.json`, **materials**
`data/<pack>/slop_armor/material_family/<name>.json`. A pair needs no file of its own:

```json
{ "weight": "heavy", "look": "slop_armor:bone_set", "looks": { "slop_core:arcane": "my_pack:glass_plate" },
  "cost": 8, "found": 10, "materials": { "slop_core:metal": 10, "slop_core:bone": 5 } }
```

```json
{ "repair": { "tag": "c:bones" }, "found": 10, "knockback_resistance": 0.05,
  "block_leak": 0.97, "block_cost": 0.97, "damage": 0.98 }
```

A free piece's material may set a `level` from 1 to 3. Values between two materials interpolate
their crafted stats. Loot gives such a material only where the piece itself is about at that level. A material without a level keeps the level of the piece, as metal, bone
and arcane do. Refitting keeps the found percentage in either case.

`looks` is for single materials, all others get `look`. `materials`, which linings have too, says how often
loot makes it of which; one that isn't named has 1. A material can also have `armor` (-2 to 0), `durability`,
`spell_chance`, and `only_with_spells`: then it is like metal and isn't found until armor has spells. `color` tints
the picture of the cut, for a material without a look of its own. With `only_upgraded` the workbench makes no shell of it. `trait` names
[how the metal plays](../../docs/metals.md#traits-a-metal-that-changes-how-one-plays), a quarter of it for each piece. All numbers
are for one piece. Names are the texts `cut.<pack>.<name>` and `armor_material.<pack>.<name>`. Metal, bone and
arcane are `slop_core:metal`, `slop_core:bone` and `slop_core:arcane`, as on weapons.

**Linings** are `data/<pack>/slop_armor/lining/<name>.json`:

```json
{ "does": "night_work", "amount": 0.25, "material": { "item": "minecraft:phantom_membrane" }, "cost": 4 }
```

`does` is `spare_arrows`, `store_food`, `free_feet`, `stay_in_death`, `spare_pearls`, `night_work`, `hang`
or `brake`.

**Looks** are for resource packs: for each form, `assets/<pack>/shell_models/<look>_<form>.json` with
`textures/entity/shell/<look>_<form>.png` and `..._glow.png`. The number is the form that the piece's rarity names, 1 to 5. The files are the same. `mods/armor/art/export.mjs` writes ours.
Every look keeps to the same seams at neck, waist, wrist and ankle (`SEAMS` in `art/suit.mjs`), so that
pieces of different shells can be worn together. A box with a 23rd number is an ember and breathes: the number
is how much later than others, as a part of a breath. In `art/looks.mjs` a material is one with `ember = true`.

A model file may name `gems`: for helmet, chest, leggings and boots two places each, in pixels from the
joint (to the wearer's left, down, back). Without it a gem sits where the two sets have theirs. With
`"pulses": true` its light swells and fades slowly, by `LookClock` like everything else that moves by itself.

A piece's parts are its component `slop_armor:fit`: a `shell`, or a `cut` and a `material`, and a `lining`.
`spell` is kept for later:

```
/give @s slop_armor:shell_helmet[slop_armor:fit={shell:"slop_armor:rift_set",lining:"slop_armor:pearl_silk"}]
/give @s slop_armor:shell_boots[slop_armor:fit={cut:"slop_armor:mail",material:"slop_core:bone"}]
```


**Trims** are `data/<pack>/slop_armor/trim_pattern/<name>.json` and `trim_material/<name>.json`, also for
patterns and materials of other mods. A pattern has five numbers wherever it says "steps": for one to four
pieces, and for four with the help of the material. It names either a rule:

```json
{ "pattern": "minecraft:ward",
  "rule": { "type": "slop_armor:shorten_harmful", "part": [0.35, 0.45, 0.55, 0.7, 0.75], "bosses": 0.5 } }
```

| Rule (`slop_armor:`) | Fields |
|---|---|
| `pull_items` | `blocks` (steps) |
| `walk_while_using` | `speed` (steps; part of the usual speed) |
| `shorten_harmful` | `part` (steps), `bosses` (how much of it counts against bosses) |
| `share_potions` | `more` (steps), `share` (part that others get), `blocks` |
| `night_eyes` | `sight` (steps) |
| `leap` | `height`, `rest` (steps), `gather` (seconds of sneaking) |
| `pass_walls` | `blocks`, `rest` (steps), `press` (seconds) |
| `beat_wings` | `rest` (steps), `push` (seconds) |
| `long_run` | `faster` (steps), `after` (seconds of sprinting) |
| `water_born` | `faster`, `air` (steps; how many times as long, 0 for without end) |
| `fell_trees` | `logs` (steps) |
| `smelted_drops` | `one_more_every` (steps) |
| `show_ores` | `blocks` (steps) |
| `harvest_field` | `width` (steps) |
| `sense_movement` | `blocks` (steps), `kin_from` (step), `strike` (seconds) |
| `find_places` | `blocks` (steps), `named_from` (step) |
| `piglin_friend` | `double_every`, `triple_every` (steps; 0 for never), `brutes_from` (step) |

or an effect like those above, without `price` and `share`, with its strength in steps:

```json
{ "pattern": "minecraft:shaper", "strength": [1, 1.75, 2.5, 3, 3.5],
  "effect": { "attribute": "minecraft:player.block_interaction_range", "operation": "add_value" } }
```

Its tooltip is the translation `trim.<namespace>.<pattern>` with the strength, or the usual text of effects
without one. A material has a condition, which may be any that effects have:

```json
{ "material": "minecraft:copper", "when": { "type": "slop_armor:open_sky" }, "lingers": 3 }
```

`lingers` is how many seconds it goes on helping. If two files are about the same pattern or material, the
first by name counts. The tag `slop_armor:golden_food` is what Gold means by golden, and mob effects in
`slop_armor:not_shortened` are left alone by Ward.

**In code** (`api.trim`): `TrimRules.register` adds a kind of rule, and `Trims.rule(player, MyRule.class)`
says whether it acts and at which step, on the server and in the player's own game.

A roll is stored as `slop_armor:roll` in the item's custom data. Its `base` keeps the percentage
as a factor and the material level times that factor as `score`, before effects and gems.
An older roll without a base keeps the original stats and any old `tier` bonus.

```
/give @s netherite_boots[custom_data={"slop_armor:roll":{base:{score:3.15d,factor:1.05d},rarity:"slop_armor:rare",effects:[{id:"slop_armor:gravefall",share:0.03d}]}}]
```
