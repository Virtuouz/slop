# Unreleased

- The ultra greatsword adds 20 knockdown points per main hit and 40 on a smash.

- New weapons and anvil re-rolls no longer get Featherweight, and chests no longer roll Giant's Grip. With Slop Combat, both still let you hold a two-handed weapon in one hand. You can still set gems you already own.
- Resource packs can give melee weapons textured box models with glowing details. Slots keep their pictures. Both parts need a model. The Coulter on a Long Handle now uses these models in all five forms.
- Try the large hammer with `/give @s slop_weapons:great_hammer`. The metal head grows pointed leaves in forms II–V and a floating gold ring in V. It borrows the regular hammer swings and has no recipe or loot rolls.

- Packs can draw weapons up to 15 pixels thick with `"deep": true` in the grip file and set `held_size` up to 5. The shipped hammer stays the same.

- With a version 2 Combat profile, draw the weapon at its effective length
  and show that length in the details. The saved reach roll stays intact.
  No shipped weapon selects this yet.
- Make and upgrade bundles of broadheads or hooks. Fletch eight arrows with a stick or bamboo and a feather. Craft a Common quiver or find arrows and quivers in dungeons. Tooltips preview the parts. Flight effects and quiver storage are still to come.

- Swords, daggers, hammers and ultra greatswords no longer break blocks, even in Creative. Switch to a tool to mine.

- Clarify weapon stats, inactive effects, gem cooldowns and workbench prompts.

- Support casting weapons at the bench and anvil, including magic sockets and grip stones.
- Use the numbered keys in the tooltip for main-hand spells, use effects and gem skills. Existing items and packs keep their data. The weapon skill key V is retired.

- Add Zergit, a dagger grown from the Host’s Hungerseed after 250 kills. A second dagger helps its biters spread.
  Overrun spends the brood in combat ability slot 2.
  Hungerseed follows the shared gem limits and only feeds while awake. Requires Slop Core 0.88.0.

- With Slop Tooltips, damage and speed include enchantments at the top. Named weapons keep their flavor text visible at the bottom. Bows show shot damage including Power and the draw time. Requires Slop Core 0.84.0.
- Shape a Coulter for twice the ingredients of a Straight Blade. Join it to either long handle
  at the weapon workbench. The preview now fits the full name of the ultra greatsword.
  Find a Ploughshare for slower, harder blows or a Tine for quicker, lighter ones.
- Bows take Blood Debt and Left-Behind Shade. Giant’s Grip is for melee weapons. Gems on rolled limbs stay through stringing and upgrades. Requires Slop Core 0.77.0.

- Let named files choose sources, abilities, looks and frames. Gravemaker keeps its old chances and saved form. Requires Slop Core 0.75.0.
- Shape short or long metal limbs for the price of a Straight Blade. Without Slop Metals, craft the pair at a table. String it at the weapon workbench with three string and one leather. Bone and arcane bows are still crafted whole.
- **Netherite blades and bows come only from an upgrade** of a diamond one at the smithing table. The blade, base, rarity, effects, gems, enchantments,
  name and wear stay. The recipes for the anvil and the crafting table are gone. Needs Slop Core 0.73.0.
- Short bows of a metal with a trait follow it like other weapons.
- A material file can name a `trait` that changes how one plays, as cobalt and bloodiron of Slop Metals do. Needs Slop Core 0.72.0.
- Craft a longbow or upgrade one at the smithing table. It draws slowly, shoots flat, and its arrows do more damage
  the further they fly. Let go early it is weak.
- Find the Lockjaw, a short bow whose jaw closes on whatever it hits twice in a row and slows it.
- Packs can add shapes of bows with files alone: `bow` and `effect` in a part. Needs Slop Core 0.70.0.
- Find seven more bows. The Black Horn draws faster after a roll. The Sickle cuts a wound on a perfect
  release. The Wishbone's arrow splits before it hits. The Ribcage looses three at once and the Harp
  four after another, the Spine goes through three enemies, and the Gallows throws even large ones back.

- You can make weapons of ours: shape a Straight Blade, Shiv Blade, Maul Head or Coulter of copper, iron, diamond,
  cobalt or bloodiron at an anvil of Slop Metals (without it at the crafting table), and join it with a handle at the weapon
  workbench. The handle is free if it is of the same metal.
- Such a weapon has exactly the numbers of its materials. As you take it, it may roll a rarity once, with the chance and up to the
  rarity of everything crafted (`crafted_chance`, `crafted_max_rarity`).
- **Gone:** the weapon workbench no longer swaps the blade or head of a weapon, only its handle. The blade is what a weapon
  is made around, and all but the four plain ones are found. Weapons you have stay as they are, also those whose blade
  was swapped before.
- With Slop Combat, draw the string with the main hand and brace the bow
  with the other hand. The bow stays in its slot.

- Give the nocked arrow a thicker point so it shows past the grip.
- Make a plain short bow. Found ones can have effects, gems and
  lesser spells. Time the release for extra damage. Keeping the string drawn too
  long spoils your aim. The limbs keep their shape, material and rolls.

- Mobs with an occupation of Slop Occupations can carry our swords, daggers and hammers, never a named weapon or one
  of boss bone. Weapons that a loot table makes for ordinary mobs aren't of boss bone either.
- Arcane weapons can turn up in loot with Echo, Gathering Light or Late Fire. Late Fire needs
  Slop Combat. The weapon workbench keeps the spell, and losing the last arcane part puts it to
  sleep. A new roll at the anvil can change, add or remove a spell.
- Echo swings a ghost of the weapon you hit with. Gathering Light shatters four crystals in
  the blow. Late Fire splits its rune into shards that show the reach of the burst.
- Arcane parts now cost 12% damage and 33% durability. This includes existing weapons, which
  start with an empty spell slot. Packs can add lesser spells in `slop_weapons/spell`.
- With Slop Fortune, weapons in chests follow how well the players nearby are equipped. Needs Slop Core 0.49.0.
- The held model gives Slop Combat the edge of the finished weapon and its material family.
  The roll supplies the rarity for trails, even on other weapons. Gravemaker has its own
  painted sweep. Needs Slop Core 0.48.0.
- A crafted weapon's roll says that it was crafted (`crafted` in its `base`), so a found one with the
  same numbers isn't taken for one. Weapons crafted before this count as found.

- The ultra greatsword and its first blade, the Coulter. Find one as loot or put the blade on a
  hammer's handle at the workbench. It drags behind you. With Slop Combat it can block, sweep,
  spin, smash and dash. Landing every blow of the combo adds damage for the next one.
- In first person the Coulter now sweeps low across the picture during the whirlwind and only
  slips out of sight briefly as it passes behind you.
- Held weapons can use pictures 64 pixels across. Needs Slop Core 0.39.0.

- Embers glow up and fade in the cracks of a wither skeleton's bone. Needs Slop Core 0.35.0.
- Weapons have no tier anymore. How good one is as a whole is a hidden number for loot; compare the numbers in
  the tooltip. Every weapon you have is as strong as before.
- The moving frame belongs to Legendary and to named weapons now.
- How large a weapon is held goes by its kind: hammers are large, swords and daggers normal, whatever they are
  worth. Gravemaker looks as before. Reach and damage never went by it.
- `/slopweapons give` takes a source such as `boss` or a score such as `150-200`, and `/slopweapons score`
  says what a weapon has. The loot function takes `score`; `tiers` is still read. Data packs give a weapon
  type a `size`; `sizes` and a size's `tiers` do nothing now.
- What a weapon is made of sets how strong it is: copper, iron, diamond and netherite as vanilla's swords,
  bone, wither bone and boss bone, lapis, amethyst and echo shards in the same steps. The head counts
  for two thirds, the handle for one.
- Found weapons roll their damage, speed, reach, durability and block once: 0.95 to 1.15 of a crafted
  one from chests and ordinary mobs, 1.05 to 1.25 from strong mobs, 1.2 to 1.5 from bosses. Vanilla's
  and other mods' weapons too. Nothing raises it later, and another material keeps it. The tooltip
  shows the numbers that come out. Weapons you have, and named ones, stay as strong as they are.
- Tooltips have a weapon's reach, block and durability as numbers, and the workbench lists each number
  that a part would change, with what it was.
- New items: Wither Bone from wither skeletons, and Boss Bone from the Wither and other bosses.
- Data packs set a material's `level` and the ranges in `found_base`. The loot function takes a
  `source`. Needs Slop Core 0.30.0.
- The rarity decides how a weapon looks, no longer the tier: Common is plain, Legendary grand, and
  metal and arcane weapons have five forms now as well. A new roll at the anvil changes the look too.
  Only the look of your weapons changes.
- Rarities have a `form` from 1 to 5. In resource packs the columns of `growth` are forms, and a part's
  picture may hold all five side by side; a single one works as before.
- `/slopweapons give` takes a rarity.
- Gems are cut stones in dark metal now, told apart by cut, color and what shows inside.
- Sneaking and the skill key reach only Gallows Thread, a gem of Slop Armor, while it is at work.
- What a weapon is made of has an advantage and a price. Bone does 10% less damage, blocks better and
  gives a little armor; without Slop Combat it gives more armor and knockback resistance. Metal is as
  before. The head counts for two thirds, the handle for one. Weapons you have change with it. All
  numbers are data (`material_family`, and `trade` in a material).
- A weapon whose material becomes weaker through changed data is worn by it at most, never broken.
- Head and handle decide the kind of weapon: classes of heads and lengths of handles are data, and a
  pack adds a kind, its parts and its item with files only. At the workbench
  a sword and a dagger now become each other through their blades. `/slopweapons kinds` lists what makes what.
- Blade and handle have their own materials, colors and share of the durability. A new part is made
  of what lies in the workbench. One found weapon in ten is mixed (`mixed_materials`).
- Pictures of parts may differ by the material's family and be shared by all kinds, handles may grow
  with the tier too, and a kind may be held larger (`held_size`).
- Metal and arcane weapons have looks of their own: forged steel, and an old weapon in
  pieces held by purple light that glows in the dark. Bone weapons stay as they were. Drawn for ten
  kinds, also those still to come. A material's `light` gives another color.
- The workbench says first that the old part breaks, in words that always fit.
- The Short Haft is called Stout Haft now. Its ID and all saved weapons stay as they are.
- Numbers of weapons are worked out once instead of every tick. `/slop perf` lists them as
  `weapon numbers`.
- The weapon workbench and its screen have a new look: a table of dark wood and iron with a vise, a
  grip jig, a whetstone and files. It is made with leather instead of a bone.
- The workbench shows the item as it will be before you press the button; point at it for its
  tooltip. With Slop Armor it also takes rolled armor. Costs and results are as before.
- Weapons are held raised in the third person. The size is data: `normal`, `large` and `huge`, set by
  weapon type, a named weapon, loot, or `/slopweapons size <size>`. Looks only.
- What armor shares with weapons moved to the core: drawing rolls, stored rolls, some tooltip lines
  and the pictures of the frames. Weapons are as before.
- Rarity, effects, gems, rolling and re-rolling are the core's now. Weapons, data packs, configs and
  commands are as before. Effect and gem files may name `slots`; without it they are for weapons.
  For code: the packages `api.effect` and `api.gem` are now the core's `api.gear.effect` and
  `api.gear.gem`.
- Swords, daggers and hammers take enchantments: enchanting table, anvil and `/enchant`. A damage
  enchantment is worth the same on each, and repair, workbench and re-roll keep them. Found weapons
  are plain unless `found_enchant_levels` says otherwise.
- With Slop Tooltips, weapon tooltips are short and show their details while Shift is held, and
  rolled weapons get a frame for their rarity. Named weapons have moving frames.
- Featherweight, an effect only two-handed weapons roll, and Giant's Grip, a gem: each lets one
  hand hold the weapon, so it can be one of a pair. Both need Slop Combat.
- Vanilla's and other mods' melee weapons roll a rarity, effects and gem slots: found, traded,
  crafted, dropped by mobs, or at the anvil. Nothing else about them changes.
- The mod exists, with no gameplay yet.
- The calculation of the power score, from a score to a weapon's stats and back.
- Sword, dagger and hammer, with their types, parts, materials and rarities as data. Nothing drops them yet.
- With Slop Combat, the three weapons use its sword, dagger and hammer movesets.
- Rolled weapons: type, rarity, parts and material from data, through loot requests, the loot
  function `slop_weapons:weapon` and `/slopweapons give`.
- `config/slop_weapons.json` with `power_scale` and `max_share`.
- Weapon effects: Bleeding, Grave Chill, Opportunist, Vitality, Swiftness and Last Breath, paid for
  out of the damage and named in the tooltip.
- Effects are data (trigger, conditions, actions), with an API for other mods, and a weapon skill
  key.
- Re-roll at the anvil: a new rarity and new effects for 8 amethyst shards and 10 levels, unknown
  until taken. Weapons no longer gather a repair cost.
- The weapon workbench: swap a weapon's blade or handle for its material.
- A second blade and handle for each weapon: Cleaver Blade, Hook Blade, Grave Slab, Long Grip and
  Short Haft.
- Gems: Blood Debt and Left-Behind Shade, set and replaced on the weapon workbench's new Gems tab,
  at most two per weapon and two at work per player. Some end game chests hold one. Gems are data
  with behaviors other mods can add.
- Named weapons: fixed recipes as data, asked for by ID through loot requests, the loot function or
  `/slopweapons named <id>`. They are never re-rolled and keep their blade and handle.
- Gravemaker, the first: a hammer whose every fifth hit on the same enemy pins it, or hits a boss
  harder and staggers it. Gravelord bosses of Mob Affixes drop it.
- New for effects: counting hits on the same enemy, shown on the action bar, and the actions
  `extra_hit_damage`, `pin`, `stagger` and `if_boss`.
- Without Slop Combat, a swing that does no damage no longer counts as a hit.
- The weapons have their own looks, "Still Alive": every blade and handle has its own shape, the
  material gives the color. Gravemaker carries a grave light.
- With Slop Combat and a weapon in each hand, a hit sets off only the gems in the weapon that lands it,
  and a two-handed weapon no longer keeps the other weapon's gems asleep.
