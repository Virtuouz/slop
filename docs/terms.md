# Player language · #629

**Applied 2026-12-29. Updated 2026-12-30** for #550, #631, #553 and #366. The owner approved T1–T5 on 2026-12-29.

1. **Inactive** describes an effect or gem that grants no benefit. **Cooldown** is the wait before reuse. Keep *rest* for sitting at a Vigil and *asleep* for actual sleep.
2. **Staggered** describes a vulnerable boss. Its meter is the **stagger bar**. Keep Minecraft’s Weakness effect separate.
3. Use **affixes** for mob prefixes and suffixes, **effects** for gear rolls and **enchantments** for enchantments.
4. Use **gem socket** and **spell slot**. Inventory and workbench slots stay slots.
5. Preserve the [names below](#names-left-untouched), including alternate forms and epithets.

### Exceptions and adaptations

- Keep **fitted**. The shared workbench label also describes installed weapon handles (`BenchScreen.java`, `HandleTab.java`). Calling them socketed would imply a gem socket.
- Keep **Whoever hit you last** for Old Grudge. `OldGrudge.java` checks the last attacker, even if that attacker was friendly. “Last enemy” would narrow the rule.
- Keep the original argument order for the weapon effect and ember deaths and the retained enchantment warning. The table shows the wording used.
- The separate weapon skill key was superseded by numbered abilities in #527. Armor still has a separate gem skill key. In #542 the advancement titles, the ancient debris and steel anvil instructions, and the recipe hint labels already fit. Only the other eleven descriptions needed edits.
- Keep command words, data keys and wiki routes such as `keywords/`. Keep the spell slot, physical slots, real sleep, location names, title cards and story clues. Technical terms in code and diagnostic logs are outside this English text pass.

## Reading the counts

Counts record source mentions before the edits. The original inventory predates #527 and #542. Rows for those changes use the merged files. Play frequency varies. Each row counts the printed phrase, ignoring case, at word boundaries in the English values and wiki prose. Singular and plural count separately. Rows can overlap. The files column breaks down the total, with one occurrence unless marked ×. Scope in parentheses narrows a row to the indicated use.

- Bare labels identify production language files in the [source key](#source-key). **shared** is the second file in core, distinct from **weapons**.
- Paths ending in .md are relative to `wiki/texts/`. Counts omit inline code and link targets and ignore emphasis and link brackets. They include captions and pack guides. A reused translation counts once per key, even if a wiki page also renders it.
- Separate rows marked † count the cited Java, data or wiki template strings only. Don't add Java or JSON fallback copies of translations again. For example, review both the command and the language key together. Keep IDs, config keys, URLs and command spelling intact.

## Terms

| Before | Wording and use | Count | Files |
|---|---|---:|---|
| Asleep (core shared weapons) | Inactive. Follow with the cause. | 14 | `core`, `shared` ×8, `weapons` ×5 |
| gems at work | active gems | 4 | `core`, `gear/gems.md`, `settings/slop_core.md`, `settings/slop_weapons.md` |
| already works (shared) | already active | 1 | `shared` |
| gems work at once | gems can be active at once | 1 | `shared` |
| awake (gear/gems) | active | 1 | `gear/gems.md` |
| sleeps (gear/gems gear/spells gear/weapons mods/armor) | is inactive | 4 | `gear/gems.md`, `gear/spells.md`, `gear/weapons.md`, `mods/armor.md` |
| Rests (weapons armor) | Cooldown in tooltips, ready in for a countdown | 15 | `armor` ×12, `weapons` ×3 |
| rest for (vigils) | wait for the travel cooldown | 1 | `vigils` |
| weak state | staggered or stagger duration | 12 | `shared`, `bosses`, `commands/slop_bosses.md`, `gear/weapon_effects.md`, `makers/boss-attacks.md`, `mods/bosses.md`, `mods/combat.md`, `mods/titles.md`, `settings/slop_bosses.md` ×2, `settings/slop_combat.md`, `settings/slop_mob_affixes.md` |
| weak states | stagger windows | 1 | `pages/fighting.md` |
| When a boss is exposed | When a boss is staggered | 1 | `shared` |
| stagger bar | Keep for the meter | 14 | `gear/weapon_effects.md`, `makers/boss-attacks.md`, `makers/movesets.md`, `mods/combat.md` ×2, `pages/combat.md`, `settings/slop_bosses.md` ×2, `settings/slop_combat.md` ×2, `settings/slop_mob_affixes.md`, `weapons/dagger.md`, `weapons/hammer.md`, `weapons/sword.md` |
| keyword | affix | 3 | `settings/slop_mob_affixes.md` ×3 |
| keywords | affixes | 12 | `mob-affixes` ×3, `commands/affix.md` ×3, `keywords.md`, `mods/mob-affixes.md`, `settings/slop_mob_affixes.md` ×4 |
| prefixes | Keep for affixes before the name | 2 | `keywords.md`, `mods/mob-affixes.md` |
| suffixes | Keep for affixes after the name | 2 | `keywords.md`, `mods/mob-affixes.md` |
| gem slot | gem socket | 6 | `shared` ×4, `armor`, `settings/slop_occupations.md` |
| gem slots | gem sockets | 3 | `armor`, `gear/armor.md`, `gear/weapons.md` |
| Pick a gem slot | Choose a socket | 1 | `shared` |
| Set it in armor | Socket it in armor | 1 | `armor` |
| fitted (shared) | Keep for installed parts | 1 | `shared` |
| spell slot | Keep | 1 | `weapons` |
| Lesser spell | Keep for a weapon spell, distinct from a book spell | 3 | `weapons`, `gear/finding.md`, `gear/weapons.md` |
| Re-roll | Reroll | 1 | `weapons` |
| a rolled piece of armor | armor with a rarity | 1 | `armor` |
| a score of | a gear score of | 4 | `core`, `armor`, `weapons` ×2 |
| iron score | iron gear score | 3 | `mods/occupations.md`, `settings/slop_occupations.md` ×2 |
| rarity (shared weapons armor) | Keep for Common through Legendary | 8 | `shared` ×4, `armor` ×2, `weapons` ×2 |
| effects (shared weapons armor) | Keep for gear bonuses distinct from enchantments | 4 | `shared` ×2, `armor`, `weapons` |
| Everything you wear | Equipped armor | 5 | `armor` ×3, `gear/sets.md`, `mods/armor.md` |
| Choose a cut (armor) | Choose an armor style | 1 | `armor` |
| No such cut (armor) | Unknown armor style | 1 | `armor` |
| less through your blocks | less damage taken while blocking | 1 | `armor` |
| more through your blocks | more damage taken while blocking | 1 | `armor` |
| Block stamina | Block stamina cost | 1 | `weapons` |
| stamina starts to come back | stamina starts regenerating | 3 | `armor` ×2, `pages/combat.md` |
| less far (armor gear/armor_effects) | reduced detection range | 2 | `armor`, `gear/armor_effects.md` |
| one piece more | one extra piece | 4 | `armor` ×2, `gear/armor.md`, `makers/gear.md` |
| Negative effects | Harmful effects | 1 | `armor` |
| On heavy hit | On hit with a heavy attack | 1 | `shared` |
| When hurt | On taking damage | 1 | `shared` |
| on enemies with blood | against enemies that can bleed | 1 | `shared` |
| thrown back with force | knocked back with strength | 1 | `shared` |
| heals %s health | restores %s health | 1 | `shared` |
| heavy blow | heavy attack | 3 | `gear/spells.md`, `mobs/zombie.md`, `settings/slop_combat.md` |
| heavy blows | heavy attacks | 2 | `weapons`, `mods/bosses.md` |
| perfect block | Keep for a timed block | 6 | `shared`, `mods/combat.md`, `pages/combat.md` ×2, `settings/slop_combat.md` ×2 |
| perfect release | Keep for a timed bow shot | 3 | `weapons`, `gear/parts.md`, `mods/combat.md` |
| Looses (weapons) | Fires | 2 | `weapons` ×2 |
| Shot damage | Arrow damage | 1 | `weapons` |
| Lock or release enemy | Toggle target lock | 1 | `combat` |
| Next enemy (combat) | Next target | 1 | `combat` |
| Weapon ability 1–9 (#527) | Keep each numbered label in both files | 18 | `combat` ×9, `weapons` ×9 |
| Weapon skill | Weapon ability for the remaining trigger (#527) | 1 | `shared` |
| Gem Skill | Armor gem skill | 1 | `armor` |
| hit in a row | consecutive hit | 4 | `metals` ×4 |
| the row (metals mods/metals) | the hit streak | 5 | `metals` ×3, `mods/metals.md` ×2 |
| next row (metals) | next hit streak | 2 | `metals` ×2 |
| down and bleeding out | downed and bleeding out | 1 | `downed` |
| helps you up | is reviving you | 2 | `downed` ×2 |
| helping %s up | Reviving %s | 2 | `downed` ×2 |
| give up while down | Give up while downed | 1 | `downed` |
| menu of deaths | Graves menu | 2 | `graves`, `mods/graves.md` |
| Saved from popping | Held by the merchant | 1 | `graves` |
| pops (graves) | drops its contents | 2 | `graves` ×2 |
| For nothing (graves) | Free | 1 | `graves` |
| Taken away (vigils) | Removed | 2 | `vigils` ×2 |
| Strike from the list | Remove from list | 1 | `vigils` |
| To whom (vigils) | Travel to | 1 | `vigils` |
| Let in (vigils) | Accept | 1 | `vigils` |
| Others may ask you | Allow travel requests | 2 | `vigils` ×2 |
| Put on (packs) | Equip | 1 | `packs` |
| Take off (packs) | Unequip | 1 | `packs` |
| Your back (packs) | Back slot for the heading only. Keep the phrase in prose. | 2 | `packs` ×2 |
| Open worn pack | Open equipped backpack | 1 | `packs` |
| grip is too weak (combat) | need more Grip | 1 | `combat` |
| On perfect block | Keep as an effect trigger | 1 | `shared` |
| On roll (shared) | On dodge roll | 1 | `shared` |
| On kill (shared) | Keep as an effect trigger | 1 | `shared` |
| Every %s hits (shared) | Keep for a repeating trigger | 2 | `shared` ×2 |
| stacks (shared) | Keep for stacking effects | 1 | `shared` |
| Gates (core) | Progression requirements in settings, gates in technical docs | 3 | `core` ×3 |
| Effect packets for players without the mod | Particle packet limit for unmodded players | 1 | `core` |
| perfect shot | perfect release | 2 | `weapons/long_bow.md`, `weapons/short_bow.md` |
| Next choice | Next option | 1 | `core` |
| Previous choice | Previous option | 1 | `core` |
| Arrange choices | Reorder options | 2 | `core` ×2 |
| card (titles commands/slop_titles) | title card | 3 | `titles`, `commands/slop_titles.md` ×2 |
| Village (titles) | Keep the shared title for all variants | 5 | `titles` ×5 |
| Witch hut (armor) | Witch's Hut to match the title card | 1 | `armor` |
| Hold %s for details | Keep. Respect the bound key. | 1 | `tooltips` |
| Fizzled (magic) | Keep for a failed cast | 1 | `magic` |
| Flawless (magic) | Keep for the best cast grade | 1 | `magic` |
| trace a sigil | Keep for the drawing step | 1 | `magic` |
| release the spell | cast the spell | 1 | `magic` |
| Strayed from the sigil | Off the path | 1 | `magic` |
| Too fast to be a hand | Traced too fast | 1 | `magic` |
| Not hot enough | Requires more heat | 1 | `metals` |
| Nether Fuels | Keep as a fuel category | 1 | `metals` |
| Called Creature | Summoned creature | 1 | `bosses` |
| file of lives | boss lives file | 1 | `bosses` |
| no look called | no appearance named | 1 | `bosses` |
| boss is being fought | boss fight in progress | 2 | `vigils` ×2 |
| only experience | Experience only | 1 | `graves` |
| what is in it (graves) | View contents | 1 | `graves` |
| in thought | in a simulation | 2 | `commands/slopfortune.md` ×2 |
| clashes (settings/slop_factions) | faction fights | 1 | `settings/slop_factions.md` |
| drops smelted | drops as a smelted item | 2 | `armor`, `gear/trims.md` |
| no longer works (graves) | Keep for the old compass | 2 | `graves` ×2 |
| Rests † | Cooldown | 2 | `wiki/lib/gear.mjs` ×2 |
| Keyword † | Affix | 2 | `wiki/lib/site.mjs` L211, 241 |
| Keywords † | Affixes | 9 | `wiki/lib/site.mjs` L204, 211, 222, 247, 248, 309, 342, 440, 445 |
| Keywords only they have † | Exclusive affixes | 1 | `wiki/lib/site.mjs` |
| tiers of mobs † | mob tiers | 1 | `FortuneCommand.java` |
| mobs lost their occupation † | mobs had their role removed | 1 | `OccupationCommand.java` |
| biomes from files † | custom biomes | 1 | `BiomeCommands.java` |
| Slop POI's places † | Slop POI structures | 1 | `LocateCommand.java` |
| No reward. † | No rewards earned. | 2 | `EventBook.java` ×2 |
| Defend the house † | Keep as an objective | 1 | `mods/events/src/main/resources/data/slop_events/slop_event/swarm.json` |
| Weak state † | Stagger duration | 1 | `wiki/lib/site.mjs` |
| Gem slots † | Gem sockets | 2 | `wiki/lib/gear.mjs`, `wiki/lib/reference.mjs` |
| Number beside Shade (#527) | Weapon ability key shown beside Left-Behind Shade | 1 | `gear/gems.md` |
| Advancement titles (#542) | Keep all thirteen titles | 13 | `metals` ×13 |
| Recipe hints (#542) | Keep the cooking time, shaping blows and heat labels | 3 | `metals` ×3 |
| Advancement descriptions (#542) | Keep deep and shapes. See the eleven edits below. | 13 | `metals` ×13 |

## Additions from main · 2026-12-30

These counts cover the incoming texts only. The first five rows count named roles, the pack title and new language keys. The remaining rows count phrases in the cited sources. No advancements changed in this merge. The two new Magic model display sections set item transforms. Core and Weapons gained no English language keys.

| Before | Wording and use | Count | Files |
|---|---|---:|---|
| Castle piglins (#550) | Keep butcher, royal guard, castle marksman, castle flier, castle brewer and castle miner | 6 | `mods/occupations.md` |
| Scout (#631) | Keep scout. Assign the lever to a scout with the alarm skill | 1 | `mods/occupations.md` |
| Slop Factions camps and clashes (#553) | Keep the pack name and the command word `clash`. Use faction fight in prose | 2 | `Deployment.java`, `mods/factions/src/main/resources/resourcepacks/frontier/pack.mcmeta` |
| Casting gear (#366) | Keep Wand, Staff, Wand Grip, Gnarled Branch, Pronged Crystal, Taloned Orb, Brazier and Halo | 8 | `magic` ×8 |
| Workbench labels and input (#366) | Keep Ornament, Copy, Swap and “a wand or staff” | 4 | `magic` ×4 |
| gem slot | gem socket | 1 | `mods/magic.md` |
| one slot at Epic | one gem socket at Epic | 1 | `weapons/part_wand.md` |
| puts the other hand's stones to sleep | gems in your off hand are inactive | 1 | `gear/gems.md` |
| rests for the same time | shares a cooldown | 1 | `mods/magic.md` |
| number shown on its tooltip | Weapon ability key shown in its tooltip | 1 | `mods/magic.md` |
| squads, clashes | squads, faction fights | 1 | `settings/slop_factions.md` |
| Region strength | Squad members by faction in this region | 1 | `Deployment.java` |
| a trade of your own | a custom role | 1 | `makers/occupations.md` |

### New prompts and wiki text

The command examples use braces for values inserted by Java. The wiki excerpts omit link formatting.

| Before | After | Source |
|---|---|---|
| Quick, light bolt | Fires a fast, low-damage bolt in a straight line | magic · `part.slop_magic.pronged_crystal.basic` |
| Cone of spirits up to 5 blocks | Launches spirits in a cone up to 5 blocks ahead | magic · `part.slop_magic.taloned_orb.basic` |
| Slow fireball that bursts on impact | Fires a slow fireball that explodes on impact | magic · `part.slop_magic.brazier.basic` |
| Ring within 3 blocks | Hits targets in a ring up to 3 blocks around you | magic · `part.slop_magic.halo.basic` |
| Hold Use for %s s, release for %s | Hold Use for %s s, then release to cast %s | magic · `item.slop_magic.staff.charge` |
| %s: fire the ornament | %s: use the ornament’s attack | magic · `item.slop_magic.wand.basic` |
| Put an ornament below | Place an ornament in the bottom slot | magic · `bench.slop_magic.wand` |
| Put an ornament or book below | Place an ornament or spell book in the bottom slot | magic · `bench.slop_magic.staff` |
| Needs a plain ornament | Requires a plain ornament | magic · `bench.slop_magic.plain` |
| Too worn for this ornament | Repair the weapon before fitting this ornament | magic · `bench.slop_magic.worn` |
| Replaces the staff page | Replaces the spell on the staff | magic · `bench.slop_magic.replace` |
| Breaks the old ornament | Destroys the old ornament | magic · `bench.slop_magic.breaks` |
| Region strength | Squad members by faction in this region: | `Deployment.java` |
| Check Factions, difficulty, squad ID and room to stand. | Couldn’t spawn the patrol. Check that Slop Factions is enabled, the difficulty isn’t Peaceful, the squad ID is valid and there’s room to spawn. | `Deployment.java` |
| Check Factions, difficulty and open ground. | Couldn’t start a faction fight. Check that Slop Factions is enabled, the difficulty isn’t Peaceful and there’s enough open ground. | `Deployment.java` |
| Need a scout within 32 blocks of an unpowered floor lever | Select a scout within 32 blocks of an unpowered floor lever. | `OccupationCommand.java` |
| {count} scouts assigned to {position} | Scouts assigned: {count}. Lever at {position} | `OccupationCommand.java` |
| Set Left-Behind Shade | Socket Left-Behind Shade | `wiki/texts/mods/magic.md` |
| Hold the item with Shade in your main hand and press the number shown on its tooltip. Shade uses 2 alone or 3 after one keyed effect. A staff page still charges with Use. Setting it keeps your pages in order. | Hold the item in your main hand and press the Weapon ability key shown in its tooltip. Left-Behind Shade uses 2 on its own or 3 after an effect bound to 2. Socketing the gem keeps your spell pages in order. Hold Use to charge a staff spell. | `wiki/texts/mods/magic.md` |
| A wand hits less hard and leaves your other hand free for a book. | A wand deals less damage than a staff but leaves your other hand free for a spell book. | `wiki/texts/mods/magic.md` |
| Quick, light bolt in a straight line | Fast, low-damage bolt in a straight line | `wiki/texts/mods/magic.md` |
| Slow fireball that bursts on impact | Slow fireball that explodes on impact | `wiki/texts/mods/magic.md` |
| Put a plain ornament below the weapon and choose Ornament to replace the old head. The old one breaks. Your roll and stones stay. Epic gives one gem slot and Legendary two. | Place a plain ornament in the bottom slot below the weapon. Choose Ornament and press Swap. This destroys the old ornament but keeps your roll and gems. Epic gear has one gem socket and Legendary gear has two. | `wiki/texts/mods/magic.md` |
| A staff starts with Long Nail. To change its one page, put the staff above a book at the bench. Choose Ornament, pick the spell and press Copy. Keep the book. Hold Use for the time on the staff, aim and release. The spell has {slop_magic.staff_strength%} of a clean trace's strength before rolls. It rests for the same time whichever way you cast it. | A staff holds one spell and starts with Long Nail. At the workbench, place the staff above a spell book. Choose Ornament, select a spell and press Copy. This replaces the staff’s spell and leaves the book intact. Hold Use for the charge time shown in the tooltip, aim and release to cast. Before gear rolls, staff spells have {slop_magic.staff_strength%} of the strength of a clean trace. The staff and book share the spell’s cooldown. | `wiki/texts/mods/magic.md` |
| Spell books, wands and staffs take Left-Behind Shade. The two hands share the weapon limit. A staff puts the other hand's stones to sleep. Bolts and spells can't pay Blood Debt. | You can socket Left-Behind Shade in spell books, wands and staffs. Both hands share the active weapon gem limit. While you wield a staff, gems in your off hand are inactive. Bolts and spells can’t pay Blood Debt. | `wiki/texts/gear/gems.md` |
| Quick and straight. A lighter hit than the other ornaments. | Fires a fast bolt in a straight line. It deals less damage than the other ornaments. | `wiki/texts/gear/parts.md` |
| A slow fireball with a heavy hit. | Fires a slow, hard-hitting fireball. | `wiki/texts/gear/parts.md` |
| A quick ring all around you. You have to get within three blocks. | Hits targets in a ring up to three blocks around you. | `wiki/texts/gear/parts.md` |
| Only for ornaments. A staff takes both hands and has one page of its own. | Fits ornaments only. The resulting staff requires both hands and holds one spell. | `wiki/texts/gear/parts.md` |
| A melee blade or head is the heart of its weapon and stays on it. On melee weapons you can swap the handle, set gems and see the result first | The blade or head stays on a melee weapon. You can swap the handle, socket gems and preview the result | `wiki/texts/gear/weapons.md` |
| Attack to fire the ornament, with one hit for effects across the whole shot. | Press Attack to fire the ornament. Only the first damaging hit of each shot can trigger weapon effects and lesser spells. | `wiki/texts/gear/weapons.md` |
| On melee weapons and bows it also decides how a weapon looks. A common one is plain, and with each rarity head and handle become grander, up to a legendary one that nobody mistakes. That is only for the eye. For melee weapons, a new roll at the anvil can make it grander or plainer, and you don't see which before you take it. Named weapons have a look of their own, and the game's own weapons and those of other mods always keep theirs. The page of each kind shows all of them. | Rarity also changes how melee weapons and bows look. Common weapons are plain. Higher rarities have more elaborate designs, up to Legendary. These visual changes are cosmetic. Rerolling a melee weapon at an anvil can change its appearance. You see the result when you take it. Named weapons have unique designs. Vanilla weapons and weapons from other mods keep their original appearance. Each weapon page shows the available designs. | `wiki/texts/gear/weapons.md` |
| The wand hits less hard than a staff. | A wand deals less damage than a staff. | `wiki/texts/weapons/part_wand.md` |
| Put a plain ornament below the wand to swap it. The old head breaks. The roll, wear and gems stay with the wand. The prototype wand keeps its own bolt and one slot at Epic. | Place a plain ornament below the wand and choose Ornament, then Swap. This destroys the old ornament. The wand keeps its roll, wear and gems. The prototype wand has its own bolt and one gem socket at Epic. | `wiki/texts/weapons/part_wand.md` |
| The staff hits harder than a wand but takes both hands. | A staff deals more damage than a wand but requires both hands. | `wiki/texts/weapons/staff.md` |
| Hold Use for the time shown on the staff and release for Long Nail. To change the spell, put the staff above a book at the bench. Choose Ornament, a page, then Copy. The staff replaces its one page and the book stays whole. | Hold Use for the charge time shown in the tooltip, then release to cast Long Nail. To change the spell, place the staff above a spell book at the workbench. Choose Ornament, select a spell and press Copy. This replaces the staff’s spell and leaves the book intact. | `wiki/texts/weapons/staff.md` |
| What a spell from a staff is worth. | Staff spell strength as a fraction of a clean trace’s strength. | `wiki/texts/settings/slop_magic.md` |
| The damage of one blow for the prototype wand and book, which all spells count in. 6 is iron, 8 netherite. | Base damage per blow for the prototype wand and spell book. Spells use this unit of damage. Iron deals 6 per blow and netherite deals 8. | `wiki/texts/settings/slop_magic.md` |
| The time between two prototype bolts. | Cooldown between prototype wand shots in seconds. | `wiki/texts/settings/slop_magic.md` |
| Assigns a scout an unpowered floor lever within 32 blocks. Give the lever’s block coordinates. | Assigns an unpowered floor lever to selected scouts within 32 blocks of it. Enter the lever’s block coordinates. | `wiki/texts/commands/slop_occupation.md` |
| put the `slop_occupations:alarm` skill in a trade of your own | add the `slop_occupations:alarm` skill to a custom role | `wiki/texts/makers/occupations.md` |
| One assignment gives one signal. | Each assignment triggers the alarm once. | `wiki/texts/makers/occupations.md` |
| All have weight zero. | All six have a spawn weight of zero. | `wiki/texts/makers/occupations.md` |
| when both mobs are off teams and neither targets the other | when neither mob belongs to a team and neither targets the other | `wiki/texts/makers/occupations.md` |
| These six only appear when placed by a command or a mod. They stay on duty while idle. Once killed, they have no replacements. For now gold still calms them. | These six piglins spawn only through commands or mods. They stay on duty while idle and don’t respawn when killed. Gold armor still keeps them calm. | `wiki/texts/mods/occupations.md` |
| works an axe at a chopping block | swings an axe at a chopping block | `wiki/texts/mods/occupations.md` |
| Its whole suit of armor buys time for its companions. | Its full set of armor buys time for its companions. | `wiki/texts/mods/occupations.md` |
| Move after takeoff or face another sword beside you. | Step aside after takeoff to dodge its approach. | `wiki/texts/mods/occupations.md` |
| An angry miner can cut through netherrack for the whole pack. Stone bricks hold. | Once hostile, it can dig through netherrack to let the group through. Stone bricks stop it. | `wiki/texts/mods/occupations.md` |
| A piglin or pillager carrying a horn can stand watch in a place set up by an operator. | Operators can post a piglin or pillager scout with a horn to stand watch. | `wiki/texts/mods/occupations.md` |
| When sparks rise over its head you have a second and a half to kill it. | Once sparks appear above its head, you have 1.5 seconds to kill it before it sounds the alarm. | `wiki/texts/mods/occupations.md` |
| Start a squad here with a route to the east. | Spawn a squad here to patrol east. | `wiki/texts/commands/slop_factions.md` |
| Start a fight between two squads on open grass at night. | Start a faction fight between two squads. Try it on open grass at night. | `wiki/texts/commands/slop_factions.md` |
| Count squad members on each side in this region, including unloaded squads. | Count squad members by faction in this region, including squads in unloaded chunks. | `wiki/texts/commands/slop_factions.md` |
| Watch for a patrol captain with at least three followers. They catch up with the captain and help anyone in the squad who takes a hit. Kill the captain to break the squad. The survivors can still fight. | A patrol captain leads at least three followers. They catch up to the captain and defend squad members who take a hit. Killing the captain disbands the squad. Survivors can still fight. | `wiki/texts/mods/factions.md` |
| If the server uses the camps and clashes pack, Slop POI can put a guarded timber camp on the surface. With Slop Events running its director, a distant horn and a flare at night can lead you to two squads fighting. You can leave them to it. | With the Slop Factions camps and clashes pack enabled, Slop POI can generate guarded timber camps on the surface. If the Slop Events director is active, a distant horn and a flare at night can lead you to a faction fight between two squads. You can stay out of the fight. | `wiki/texts/mods/factions.md` |
| Base values before the ornament changes the speed. Faster ornaments hit less hard and slower ones hit harder. | Base stats before the ornament modifies attack speed. Faster ornaments deal less damage per hit. Slower ones deal more. | `wiki/lib/gear.mjs` |

## Sentences and prompts

These rows record the wording changes. The left side quotes source text, including fragments that the game joins. Keys with identical wording in a language file share a row. Keep format arguments, units, input bindings and markup when implementing. A countdown indicates time remaining, while a tooltip gives the full cooldown.

| Before | After or exception | File and key |
|---|---|---|
| Choose with mouse wheel (hold) | Hold to select with the mouse wheel | core · `key.slop_core.wheel` |
| Order locked during a fight | You can’t reorder options during combat | core · `slop_core.choices.locked` |
| Swap neighbors with the arrows | Use the arrows to swap adjacent options | core · `slop_core.choices.hint` |
| Gems at work on worn gear | Active gem limit for equipped armor | core · `config.slop_core.armor_gems` |
| %s: its file is broken, see the server log | %s couldn’t load. Check the server log. | core · `commands.slop_core.gates.broken` |
| Something else holds your body | You can’t control your body right now | core · `slop_core.may_move.held` |
| May come with a rarity and effects | May roll a random rarity and effects | shared · `tooltip.slop_weapons.may_roll` |
| Gems break if the new rarity has no slot for them: | Rerolling destroys any gems that no longer fit: | shared · `tooltip.slop_weapons.reroll.gems` |
| Held in one hand, it can fight beside a second weapon | You can wield this weapon in one hand and another in your off hand | shared · `tooltip.slop_weapons.one_handed` |
| asleep: at most %s gems work at once | Inactive. Limit of %s active gems reached | shared · `tooltip.slop_weapons.asleep.too_many` |
| asleep: your other weapon takes both hands | Inactive. Your other weapon requires both hands | shared · `tooltip.slop_weapons.asleep.two_handed` |
| asleep: this gem already works | Inactive. Another copy of this gem is already active | shared · `tooltip.slop_weapons.asleep.twice` |
| Break: the old %s is lost and %s takes its place. | Replacing %s with %s destroys the old gem. | shared · `workbench.slop_weapons.gem.breaks.about` |
| It has no such gem slot. | That socket doesn’t exist. | shared · `workbench.slop_weapons.gem.no_slot` |
| That gem isn't for this kind of weapon. | This gem doesn’t fit this weapon type. | shared · `workbench.slop_weapons.gem.wrong_slot.kind` |
| This doesn't work: a mod made a mistake. The log says more. | A mod error prevented this action. Check the log for details. | shared · `workbench.slop_weapons.failed` |
| %1$s was finished off by the weapon of %2$s | %1$s was killed by %2$s’s weapon effect | shared · `death.attack.slop_weapons.effect.player` |
| Changes nothing about rolls, stamina and blocks | No change to rolling, stamina or blocking | armor · `tooltip.slop_armor.weight.medium` |
| Everything you wear now, together: %s | Current armor weight: %s | armor · `tooltip.slop_armor.weight.worn` |
| weapon blocks let %s%% less through | Take %s%% less damage through weapon blocks | armor · `tooltip.slop_armor.weight.block_leak.less` |
| enemies notice you from %s%% less far until you move or strike | Enemy detection range drops by %s%% until you move or attack | armor · `action.slop_armor.hide` |
| you are pushed %s%% less until you move | You take %s%% less knockback until you move | armor · `action.slop_armor.root` |
| No armor could be made. See the types that are suggested. | Couldn’t create armor. Choose one of the suggested types. | armor · `commands.slop_armor.give.nothing` |
| Sneak and jump to step up to %1$s blocks further the way you move. Not through walls. Rests %2$s s | Sneak and jump to blink up to %1$s blocks in your direction of travel. Walls block the blink. Cooldown %2$s s | armor · `bonus.slop_armor.thin_place.about` |
| The place you step out of stays open for %1$s s, and shots that fly into it come back out at whoever fired them | A rift stays open behind you for %1$s s and reflects incoming projectiles back at the shooter | armor · `bonus.slop_armor.open_rift.about` |
| You can always eat. Up to %s hunger beyond full is kept, and fills you when you are hungry | You can eat even when full. Store up to %s extra hunger points to use when you get hungry | armor · `lining_does.slop_armor.store_food` |
| Hold sneak while you fall, and you hang in the air for up to %s s, once until you land | Hold Sneak while falling to hover for up to %s s. Resets when you land | armor · `lining_does.slop_armor.hang` |
| Choose a cut. What it is made of goes into the middle slot | Choose an armor style and place the material in the middle slot | armor · `refit.slop_armor.shell.prompt` |
| A piece of a named set keeps its shell | You can’t replace the shell of a named set piece | armor · `refit.slop_armor.shell.fixed` |
| Too worn: it wouldn't outlast the new shell. Repair it first | Too worn for this shell. Repair the armor first | armor · `refit.slop_armor.shell.too_worn` |
| The rib is back. Your next blow pins | Rib recovered. Your next hit pins the target | armor · `bonus.slop_armor.loose_rib.ready` |
| Until you stand again, every hit on you does %s%% more | You take %s%% more damage until you land | armor · `gem.slop_armor.dead_mans_leap.2` |
| It doesn't break a fall | You still take fall damage | armor · `gem.slop_armor.dead_mans_leap.3` |
| Any attack of yours breaks them all, even one that misses | Attacking breaks all plates, even if you miss | armor · `gem.slop_armor.patient_shell.3` |
| Whoever hit you last does %s%% less to you for %s s | Keep original. Friendly hits count too. | armor · `gem.slop_armor.old_grudge.1` |
| Meanwhile everyone else does %s%% more | All other attackers deal %s%% more damage during that time | armor · `gem.slop_armor.old_grudge.2` |
| Sneak twice: stand stiff for %s s, unable to move or strike | Sneak twice to freeze in place for %s s. You can’t move or attack | armor · `gem.slop_armor.coffin_sleep.1` |
| Your time comes back when you stand again | Landing resets your cling time | armor · `gem.slop_armor.spiders_patience.3` |
| Every %s s, a shot that hits you keeps back %s%% of its damage | Every %s s, absorb %s%% of the damage from an incoming projectile | armor · `gem.slop_armor.swallowed_arrow.1` |
| Your next hit within %s s gives that to whom you strike | Your next hit within %s s deals the stored damage to your target | armor · `gem.slop_armor.swallowed_arrow.2` |
| You take %s%% of the damage of friends within %s blocks for them | You absorb %s%% of the damage allies within %s blocks would take | armor · `gem.slop_armor.shared_vein.1` |
| Only while you have more than %s%% of your health, and never below | This can’t reduce your health below %s%% and only works above that threshold | armor · `gem.slop_armor.shared_vein.2` |
| +%s to how many blocks away you can build and mine | +%s blocks of building and mining reach | armor · `trim.minecraft.shaper` |
| You see in the dark with %s of Night Vision. Endermen don't mind your look | Gain %s of the Night Vision effect. Looking at Endermen won’t anger them | armor · `rule.slop_armor.night_eyes` |
| Piglins stay calm, also when you open chests or mine gold. Barters: %s | Opening chests and mining gold won’t anger piglins. Barter bonuses: %s | armor · `rule.slop_armor.piglin_friend` |
| Whatever moves within %s blocks shows through walls, for your eyes only. Not who sneaks | Only you can see moving targets through walls within %s blocks. Sneaking targets stay hidden | armor · `rule.slop_armor.sense_movement` |
| Your first blow after a roll carries you up to %s blocks to whom you look at | Your first attack after a roll lunges up to %s blocks toward the target you’re looking at | armor · `rule.slop_armor.step_in` |
| After %1$s s of sprinting you run %2$s faster, until you stop, strike or are hit | Sprint for %1$s s to gain %2$s movement speed until you stop, attack or take a hit | armor · `rule.slop_armor.long_run` |
| Needs Slop Combat: without it there are no rolls, and this does nothing | Requires Slop Combat for dodge rolls | armor · `trim.slop_armor.no_rolls` |
| There is no way out behind this wall within reach: %s | No exit on the other side within range (%s) | armor · `trim.slop_armor.pass_walls.thick` |
| Your wings rest for %s s | Wings ready in %s s | armor · `trim.slop_armor.beat_wings.rests` |
| %1$s was burnt by the ember of %2$s | %1$s was burned by %2$s’s ember | bosses · `death.attack.slop_bosses.nun_ember`, `death.attack.slop_bosses.nun_ember.player` |
| %1$s was held too long in the gaze of %2$s | %1$s met %2$s’s gaze for too long | bosses · `death.attack.slop_bosses.all_seeing_gaze`, `death.attack.slop_bosses.all_seeing_gaze.player` |
| %1$s was swallowed by Doom. An ender pearl breaks its grip, arrows to her raised hands end it | %1$s was swallowed by Doom. Throw an ender pearl to escape its pull. Shoot her raised hands with arrows to stop it. | bosses · `death.attack.slop_bosses.doom`, `death.attack.slop_bosses.doom.player` |
| %s has nobody near and so can't be possessed | No one is close enough to possess %s | bosses · `commands.slop_bosses.possess.alone` |
| There is no file of lives called %s | Unknown boss lives file (%s) | bosses · `commands.slop_bosses.unknown_lives` |
| The ground there isn't solid all round, so what reaches under its feet will show | Uneven ground would expose parts of the model below its feet | bosses · `commands.slop_bosses.footing` |
| No file says anything about %s | No data found for %s | bosses · `commands.slop_bosses.attacks.usual` |
| Slop Bosses: this file is not used until it is right. %s | Slop Bosses skipped an invalid file. %s | bosses · `commands.slop_bosses.fight_file` |
| It can't play there: another scene has the place, or a gate is closed | Another scene is running here or a progression requirement hasn’t been met | bosses · `commands.slop_bosses.scene.busy` |
| Counting what would go with %s. The ground is marked meanwhile | Previewing the blocks and entities affected by %s. The marked area shows the extent of the damage | bosses · `commands.slop_bosses.island.counting` |
| %s: %s chunks wait for blocks that nobody knows: %s | %s has %s chunks awaiting restoration. Missing blocks: %s | bosses · `commands.slop_bosses.island.waits` |
| The way out is shut until this fight is over | You can’t leave until the fight ends | bosses · `message.slop_bosses.celophane.exit` |
| What is built here stays, as this server has it. | This server preserves builds on the island. | bosses · `item.slop_bosses.sky_shard.warning.nothing_lost` |
| The fight holds you here | You can’t leave the fight | bosses · `slop_bosses.hold_ground` |
| Your grip is too weak to fight with a two-handed weapon in each hand | You need more Grip to wield two two-handed weapons at once | combat · `message.slop_combat.grip` |
| Glide past the enemy ahead with a cut and turn to their back. Your combo goes on from there. | Slash as you dash past the enemy, then turn to face their back. Continue your combo from there. | combat · `ability.slop_combat.passing_cut.does` |
| This server needs Slop Combat. Install Slop Combat and Fabric API, in the server's version, then join again. | Install the same versions of Slop Combat and Fabric API as the server, then reconnect. | combat · `disconnect.slop_combat.missing` |
| %s is down. Hold the use key on them to help them up. | %s is downed. Aim at them and hold Use to revive them. | downed · `message.slop_downed.other_down` |
| You are down and bleeding out. | You’re downed and bleeding out. | downed · `message.slop_downed.down` |
| Hold %s to help %s up | Hold %s to revive %s | downed · `hud.slop_downed.help` |
| Your inventory is full. The compass to your grave waits until there is room. | Your inventory is full. You’ll receive the grave compass when you free up a slot. | graves · `message.slop_graves.compass_waits` |
| Your grave at %s %s %s has given up what it held. | Your grave at %s %s %s dropped its contents. | graves · `message.slop_graves.popped` |
| Its time is up. It pops when somebody comes near. | Time’s up. The grave will drop its contents when someone approaches. | graves · `commands.slop_graves.due` |
| There is no grave of yours like that to point to. | You don’t have a matching grave for this compass. | graves · `commands.slop_graves.no_compass` |
| Gave %s all of the grave. | Returned everything in the grave to %s. | graves · `commands.slop_graves.gave_all` |
| %s has no grave like that which can be given back now. | No matching grave can be returned to %s right now. | graves · `commands.slop_graves.gave_not` |
| The merchant has these, until you buy them back. | The merchant keeps these items until you buy them back. | graves · `screen.slop_graves.saved_hint` |
| Listening for your dead... | Loading your graves… | graves · `screen.slop_graves.asking` |
| Arrows choose, Enter gives the compass | Use the arrow keys to select a grave and press Enter for a compass | graves · `screen.slop_graves.keys` |
| That grave has no compass to give any more. | You can no longer get a compass for that grave. | graves · `screen.slop_graves.note.refused` |
| No room for all. The rest is paid for. | Inventory full. You’ve already paid for the remaining items. | graves · `deal.slop_graves.part` |
| Hooves, and nobody riding. It has what your grave held. %s blocks to the %s. | A riderless horse carries your grave’s contents. Look %s blocks to the %s. | graves · `message.slop_graves.came` |
| Something wants to come to where you wake, but finds no open, level ground there. | Something is trying to reach your respawn point. It needs open, level ground. | graves · `message.slop_graves.no_room` |
| Up and down: graves. Left and right: what is in one. Enter: buy it back. | Use ↑/↓ to select a grave and ←/→ to browse its contents. Press Enter to buy them back. | graves · `screen.slop_graves.hint` |
| A nail as long as an arm throws an enemy back. A wall behind it holds it there and hurts it more. | A long nail knocks an enemy back. Pin them to a wall for extra damage. | magic · `spell.slop_magic.long_nail.description` |
| You slip out of your skin and slide away, the way you walk. Enemies go for the skin. | Shed your skin and slide in the direction you’re moving. Enemies attack the decoy. | magic · `spell.slop_magic.shed_skin.description` |
| Ribs grow out of the ground. Enemies can't pass and their shots stop there, yours and your friends' don't. | A wall of ribs blocks enemies and their shots. Your shots and your allies’ pass through. | magic · `spell.slop_magic.bone_fence.description` |
| Your basic shots split in three, each half as strong. | Each basic shot splits into three, each dealing half damage. | magic · `spell.slop_magic.forked_tongue.description` |
| Hands come out of the ground and hold whoever stands there. | Hands rise from the ground and grab anyone standing there. | magic · `spell.slop_magic.many_hands.description` |
| Bite once at close range. A kill brings the hunger back sooner. | Bite a nearby enemy. A kill shortens the cooldown. | magic · `spell.slop_magic.second_mouth.description` |
| Strike the candle to burst it. Wait for the flame to turn white for the hardest blow. | Hit the candle to detonate it. Wait for a white flame to deal maximum damage. | magic · `spell.slop_magic.corpse_candle.description` |
| There is no spell %s that could be read | Couldn’t load spell %s | magic · `commands.slop_magic.unknown` |
| This server needs Slop Magic. Install Slop Magic, Slop Weapons and Fabric API, in the server's versions, then join again. | Install the server’s versions of Slop Magic, Slop Weapons and Fabric API, then reconnect. | magic · `disconnect.slop_magic.missing` |
| Cold metal doesn't bend. Needs a lit furnace, a campfire, fire or lava near the anvil | Heat the anvil with a nearby lit furnace, campfire, fire or lava | metals · `message.slop_metals.cold` |
| Somebody works metal on this anvil | Someone else is using this anvil | metals · `message.slop_metals.busy` |
| Begins at 10% less, as does the next row after you are hit or 5 seconds pass | Start at 10% less damage. Taking a hit or going 5 seconds without a hit resets the streak | metals · `trait.slop_metals.bloodiron.price` |
| Each hit in a row makes the next harder, up to 40% more damage after 14 | Consecutive hits increase damage, up to +40% after 14 hits | metals · `trait.slop_metals.wrathsteel.gain` |
| You take up to 2% more damage as the row grows, and being hit ends it | You take up to 2% more damage as your streak grows. Taking a hit ends the streak | metals · `trait.slop_metals.wrathsteel.armor.price` |
| A second roll can follow the first at once. It protects half as long | Roll again immediately. The second roll grants half the usual invulnerability time | metals · `trait.slop_metals.wraithsteel.gain` |
| That entity can't have keywords | This entity can’t have affixes | mob-affixes · `commands.slop_mob_affixes.spawn.not_eligible` |
| That mob can't have keywords here | This mob can’t have affixes here | mob-affixes · `spawn_egg.slop_mob_affixes.not_eligible` |
| A spawner can't hold a miniboss | A spawner can’t spawn a miniboss | mob-affixes · `spawn_egg.slop_mob_affixes.spawner` |
| You wear no pack. Sneak and use one to put it on. | No backpack equipped. Sneak and use a backpack to equip it. | packs · `message.slop_packs.none` |
| What you wear on your back can't be read, as a mod is missing. It is kept. | A missing mod prevents us from loading your backpack. It’s still saved. | packs · `message.slop_packs.unreadable` |
| Something of a missing mod. It is kept until the mod is back. | Item from a missing mod. It’s saved until you reinstall the mod. | packs · `screen.slop_packs.unread` |
| Everybody sees your pack like this. | This is how your backpack looks to other players. | packs · `screen.slop_packs.everyone` |
| All files of titles are fine | All title files passed validation | titles · `commands.slop_titles.fine` |
| Every place in this world counts as new again | You’ll see full title cards again when you revisit locations in this world | titles · `commands.slop_titles.forgotten` |
| Breathe on it to learn the way to this fire. | Breathe on the ember to unlock this fire as a destination. | vigils · `slop_vigils.ember.how` |
| Whoever does so first becomes a guest and may use it while it is private. | The first player to do this becomes a guest and can travel here while the fire is private. | vigils · `slop_vigils.ember.guest` |
| %s knows you now, but it is private. %s has to open it. | You’ve discovered %s. Ask %s to make it public. | vigils · `slop_vigils.ember.learned_private` |
| You were driven from where you stood. | Travel canceled. You moved too far from your starting point. | vigils · `slop_vigils.why.driven_away` |
| You let go, and stay. | Travel canceled. You released the key. | vigils · `slop_vigils.why.let_go` |
| The land there doesn't answer. Try again. | The destination isn’t ready. Try again. | vigils · `slop_vigils.why.no_land` |
| Nobody leaves the fight of a boss. | You can’t travel during a boss fight. | vigils · `slop_vigils.why.boss_here` |
| A boss is being fought there. | There’s a boss fight at your destination. | vigils · `slop_vigils.why.boss_there` |
| Your embers made them guests: they may use this fire while it is private. Click to send them all away. Embers that nobody has used yet then invite nobody. | Guests can use your private fire. Click to revoke access for all guests and invalidate unused invitations. | vigils · `slop_vigils.screen.guests_away` |
| You know no other fire yet. Rest at one, or place one. | No other destinations yet. Rest at another fire or place one. | vigils · `slop_vigils.screen.none` |
| Two who press their coins together need not ask again. | Touch coins with another player to travel to each other without asking again. | vigils · `item.slop_vigils.obol.press` |
| %s is your companion already. The coin's window can end it. | %s is already your companion. Open the coin menu to end the partnership. | vigils · `slop_vigils.obol.already` |
| %s is where a boss is being fought. | %s is in a boss fight area. | vigils · `slop_vigils.why.boss_with` |
| Nobody may ask you. Companions never have to. | Travel requests disabled. Companions can still visit. | vigils · `commands.slop_vigils.obol.off` |
| A full draw goes through %s enemies | At full draw, arrows pierce %s enemies | weapons · `tooltip.slop_weapons.base.pierces` |
| Hold one of this mod's weapons in the main hand | Hold a weapon from Slop Weapons in your main hand | weapons · `commands.slop_weapons.size.no_weapon` |
| Stays, though not meant for a %2$s: %1$s. | Normally incompatible with a %2$s, but retained: %1$s | weapons · `workbench.slop_weapons.keeps_enchantment` |
| No kind of weapon has a %s and a %s. | No weapon combines a %s with a %s. | weapons · `workbench.slop_weapons.does_not_fit` |
| It already has this part. Another material makes it anew. | This part is already installed. Choose a different material to remake it. | weapons · `workbench.slop_weapons.already_fitted` |
| The numbers stay the same. | Stats unchanged. | weapons · `workbench.slop_weapons.unchanged` |
| Damage you take is held back for %s s | Delay incoming damage for %s s | weapons · `gem.slop_weapons.blood_debt.1` |
| Your hits pay it off with %s%% of their damage | Reduce the debt by %s%% of the damage you deal | weapons · `gem.slop_weapons.blood_debt.2` |
| What is left then hits at once | Take all remaining damage at once when time runs out | weapons · `gem.slop_weapons.blood_debt.3` |
| Again within %s s: back to it (%s blocks) | Press again within %s s to return to your shade (range %s blocks) | weapons · `gem.slop_weapons.left_behind_shade.2` |
| Something fills the place of your shade | Your shade’s location is blocked | weapons · `gem.slop_weapons.left_behind_shade.blocked` |
| After %s kills of mobs worth XP, Zergit replaces the material, rarity, effects and all gems. Wear and enchantments stay. | Kill %s mobs that grant XP to transform the dagger into Zergit. This replaces the material, rarity, effects and every gem. Wear and enchantments carry over. | weapons · `tooltip.slop_weapons.seed_cost` |
| Nobody knows what it was made for | Unknown weapon type | weapons · `item.slop_weapons.blade.unknown` |
| The world takes over changed files when it is started again. | Restart the world to apply the updated files. | `BiomeCommands.java` L229 |
| The reset was stopped. What is gone stays gone. | Reset stopped. Anything already deleted is permanently lost. | `ResetCommand.java` L187 |
| The attackers draw off. No reward. | The attackers retreat. No rewards earned. | `EventBook.java` L308 |
| Nobody can sleep now: | Sleep is disabled during this event: | `EventBook.java` L238 |
| Your face stays yours. | Encounters can no longer use your skin. | `EventCommands.java` L89 |
| No mod with tiers of mobs is here | No installed mod provides mob tiers. | `FortuneCommand.java` L221 |
| Nobody there counts, so the odds are the usual ones | No eligible players nearby. Using default odds. | `FortuneCommand.java` L120 |
| Sorrow isn't near | Sorrow is too far away | `SorrowCommand.java` L26 |
| Occupations are switched off in the settings | Occupations are disabled in settings | `OccupationCommand.java` L112 |
| The search failed, see the log. | Search failed. Check the server log. | `LocateCommand.java` L105 |
| Stopped. What was built so far stays. | Construction stopped. Existing blocks remain in place. | `PoiCommands.java` L393 |
| Opens many chests in thought and says how good their weapons and armor are. | Simulates opening chests and reports the quality of the weapons and armor inside. | `wiki/texts/commands/slopfortune.md` L5 |
| Rolls the tiers of many mobs in thought. | Simulates mob spawns and reports the resulting tiers. | `wiki/texts/commands/slopfortune.md` L6 |
| Gives mobs that are there an occupation, or says why it can't. | Assigns a role to existing mobs or explains why they’re ineligible. | `wiki/texts/commands/slop_occupation.md` L4 |
| The most gems at work on everything a player wears. | Maximum number of active gems across all equipped armor. | `wiki/texts/settings/slop_core.md` L8 |
| Sets how little health a mob needs to try to run. Zero stops it fleeing. | Mobs try to flee at this health percentage. Set to zero to disable fleeing. | `wiki/texts/settings/slop_factions.md` L9 |
| How long the chosen group sits out after a small start. | How long a group waits before it’s eligible for another encounter. | `wiki/texts/settings/slop_events.md` L18 |
| How long you rest between two journeys, while the server runs. | Travel cooldown in minutes. Time counts only while the server is running. | `wiki/texts/settings/slop_vigils.md` L10 |
| How long you sit at a fire until it knows you. | Seconds you must rest at a fire to unlock it as a destination. | `wiki/texts/settings/slop_vigils.md` L11 |
| The widest a line gets, as a part of the window's width. | Maximum line width as a fraction of the window width. | `wiki/texts/settings/slop_tooltips.md` L7 |
| Off, new mobs get no keywords. | Disable to prevent new mobs from spawning with affixes. | `wiki/texts/settings/slop_mob_affixes.md` L7 |
| Pick a shelf from bark and put it against the side of another log. | Collect a shelf from a tree trunk and place it on the side of another log. | `wiki/texts/mods/blocks.md` L8 |
| A full bar brings on its weak state. | When the bar fills, the boss is staggered. | `wiki/texts/mods/combat.md` L30 |
| A roll calls the sigil off, a hit doesn't. | Rolling cancels the sigil. Taking a hit doesn’t. | `wiki/texts/mods/magic.md` L10 |
| After you release a spell it has to rest, whatever you hold, and even if you die or leave. | Once cast, the spell stays on cooldown even if you switch items, die or log out. | `wiki/texts/mods/magic.md` L10 |
| A chest is drawn once. | Chest loot is rolled only once. | `wiki/texts/mods/fortune.md` L22 |
| Named weapons and what bosses give stay out. | These mobs can’t roll named weapons or boss loot. | `wiki/texts/mods/occupations.md` L26 |
| Details stay hidden until Shift is held. | Hold the details key (Shift by default) to see more. | `wiki/texts/mods/tooltips.md` L9 |
| work on other hostile mobs too, also on those of other mods. | also apply to other hostile mobs, including those added by other mods. | `wiki/texts/mods/mob-affixes.md` L7 |
| Your next hit within {seconds} s gives the rest to whom you strike. | Your next hit within {seconds} s deals the stored damage to your target. | `wiki/texts/gear/gems.md` L39 |
| It sleeps while the weapon is broken or has no arcane parts. | The spell is inactive while the weapon is broken or lacks an arcane part. | `wiki/texts/gear/weapons.md` L33 |
| Sneak without moving, and enemies notice you from {low%} to {high%} less far. | Sneak in place to reduce enemy detection range by {low%} to {high%}. | `wiki/texts/gear/armor_effects.md` L7 |
| It takes a lot of the power. | It uses a large share of the weapon’s power. | `wiki/texts/gear/weapon_effects.md` L22 |
| Without Slop Combat this spell sleeps and you won’t find it. | Without Slop Combat, this spell is inactive and won’t appear on new loot. | `wiki/texts/gear/spells.md` L8 |
| From Leather up, every mob rolls keywords, which show in its name: | Starting at Leather tier, mobs roll random affixes that appear in their names. For example, | `wiki/texts/keywords.md` L1 |
| None of its own yet. | No unique abilities yet. | `wiki/lib/site.mjs` L211 |
| Nothing hurts her meanwhile, and she hurts nobody, but the wind of it pushes you back. | During the transformation, Aveline can’t deal or take damage. The wind can still push you back. | `wiki/texts/bosses/aveline.md` L12 |
| The plate on its back lets only {damage_multiplier%} of the damage from behind through. It breaks off after {hits} hits there. | Attacks from behind deal only {damage_multiplier%} damage until you break the back plate with {hits} hits. | `wiki/texts/mobs/zombie.md` L29 |
| A second past full draw your arm starts to shake and the arrow can stray. | Hold for a second past full draw and your aim starts to shake. | `wiki/texts/weapons/short_bow.md` L3 |
| Shows players a card made up on the spot: a style, a name in quotes, and if you like a line below it. | Displays a custom title card. Specify a style and a quoted name, then add an optional subtitle. | `wiki/texts/commands/slop_titles.md` L4 |
| Damage is before armor, on Normal. Other damage is that of arrows, magic and blasts. | Damage values assume Normal difficulty and no armor. Other damage includes arrows, magic and explosions. | `wiki/texts/pages/tiers.md` L9 |
| Six backpacks along the metals, worn in a place of their own beside armor and elytra. | Six backpack tiers with a dedicated slot, compatible with both armor and elytra. | `mods/packs/src/main/resources/fabric.mod.json` L6 |
| Better gear draws stronger mobs and better finds. | Better gear means tougher mobs and better loot. | `mods/fortune/src/main/resources/fabric.mod.json` L6 |
| Generated places that differ every time and still make sense. In development. | Structures with a different layout each time. In development. | `mods/poi/src/main/resources/fabric.mod.json` L6 |
| Weapons swing in movesets, with light and heavy attacks, rolls, stamina, blocks and perfect blocks. | Weapon movesets with light and heavy attacks, dodge rolls, stamina, blocks and perfect blocks. | `mods/combat/src/main/resources/fabric.mod.json` L6 |
| It swings slower and each hit does more, so it is better when you have time for only one. | It swings more slowly but hits harder. Choose it when you only have time for one swing. | `wiki/texts/gear/parts.md` L7 |
| Medium pieces and empty places count for neither. | Medium armor and empty slots don’t affect your weight class. | `wiki/texts/gear/armor.md` L42 |
| Epic armor holds one gem and legendary armor two, and two work at once on everything you wear. | Epic armor has one gem socket per piece and Legendary armor has two. By default, only two armor gems can be active at once. | `wiki/texts/mods/armor.md` L11 |
| A pale trail shows what your last hits took, notches show where a phase begins, and the bar looks different while the boss is weak. | A pale trail shows recent damage. Notches mark phase changes, and the bar changes appearance when the boss is staggered. | `wiki/texts/mods/titles.md` L9 |
| How long after a roll the next one can start. | Cooldown between dodge rolls. | `wiki/texts/settings/slop_combat.md` L16 |
| A full stagger bar brings no new weak state sooner than this. | Minimum time between staggers, even if the bar fills sooner. | `wiki/texts/settings/slop_bosses.md` L24 |
| Chance per free gem slot at iron score. | Chance to fill each empty gem socket at an iron gear score. | `wiki/texts/settings/slop_occupations.md` L21 |
| Shows the tier, keywords, target and damage list of the mob you look at. | Shows the targeted mob’s tier, affixes, current target and damage breakdown. | `wiki/texts/commands/affix.md` L5 |
| Mine three stone blocks for a stone pickaxe. It can dig copper and tin. | Mine three blocks of stone to craft a stone pickaxe. Use it to mine copper and tin. | metals · `advancement.slop_metals.root.description` |
| Look for copper near Y 48. Smelt three raw copper for a pickaxe that can mine iron. | Look for copper near Y 48. Smelt three pieces of raw copper and craft a copper pickaxe to mine iron. | metals · `advancement.slop_metals.stone.description` |
| Mine iron near Y 16. Surround a furnace with five iron ingots and put three smooth stone below it to melt steel. | Mine iron near Y 16. Craft a blast furnace with five iron ingots around a furnace and three smooth stone blocks below it to smelt steel. | metals · `advancement.slop_metals.copper.description` |
| Mix one iron ingot with two coal or charcoal. Blast three blends for a steel pickaxe. | Combine one iron ingot with two pieces of coal or charcoal. Smelt three steel blends in a blast furnace to make a steel pickaxe. | metals · `advancement.slop_metals.blast.description` |
| Mine diamond deep underground, cobalt on frozen peaks or bloodiron by lava. Save one steel for your next pickaxe. | Mine diamonds deep underground, cobalt on frozen peaks or bloodiron near lava. Save one steel ingot for your next pickaxe. | metals · `advancement.slop_metals.steel.description` |
| Fit five steel ingots and three Nether brick blocks around a blast furnace. Fire four debris for the scrap in one upgrade. | Craft a Nether-Fired Furnace with a blast furnace, five steel ingots and three nether brick blocks. Smelt four blocks of ancient debris for enough scrap for one upgrade. | metals · `advancement.slop_metals.fire.description` |
| At a smithing table use a netherite upgrade template. Match netherite to diamond, wraithsteel to cobalt or wrathsteel to bloodiron. | Use a netherite upgrade template at a smithing table. Upgrade diamond with netherite, cobalt with wraithsteel or bloodiron with wrathsteel. | metals · `advancement.slop_metals.upgrade.description` |
| Mine tin near Y 56. Mix one tin ingot with three copper and blast the blends. Bronze makes 24 rails instead of 16. | Mine tin near Y 56. Combine one tin ingot with three copper ingots and smelt the blends in a blast furnace. Bronze yields 24 rails instead of 16. | metals · `advancement.slop_metals.bronze.description` |
| Take an iron pickaxe below cold mountains near Y -8. Blast raw silver to spare gold in clocks and powered rails. | Mine silver beneath cold mountains near Y -8 with an iron pickaxe. Smelt raw silver in a blast furnace to replace gold in clocks and powered rails. | metals · `advancement.slop_metals.silver.description` |
| For shaping recipes, light a campfire beside the anvil. Lay in the metal and strike when the glow reaches the middle. | Light a campfire beside the anvil to shape metal. Place the metal on the anvil and strike when the glow reaches the center. | metals · `advancement.slop_metals.anvil.description` |
| Add three netherite and three steel ingots to a steel anvil to shape even the hardest metals. | Upgrade a steel anvil with three netherite ingots and three steel ingots to shape even the hardest metals. | metals · `advancement.slop_metals.netherite.description` |

## Names left untouched

This list protects names even where authorship is uncertain. Keep the spelling, articles and epithets in the source, including alternate forms and names composed at runtime. Keep named attacks and boss forms throughout the wiki, including the names in the boss and mob page headings.

| Group | Preserve | Source |
|---|---|---|
| Mods | Slop Core, Slop Armor, Slop Biomes, Slop Blocks, Slop Bosses, Slop Combat, Slop Downed, Slop Events, Slop Factions, Slop Fortune, Slop Graves, Slop Magic, Slop Metals, Slop Mob Affixes, Slop Occupations, Slop Packs, Slop POI, Slop Titles, Slop Tooltips, Slop Vigils, Slop Weapons | Each module’s `src/main/resources/fabric.mod.json` |
| Bosses | Aveline, Champion of the Ashen Throne · Morwenna, Bride of the Black Sun · Morwenna, Eclipsed · Celophane, She Who Outlived the Stars · Ondine, Our Lady of Delirium · Bula · Frater 474 | bosses and `wiki/texts/bosses/` |
| Miniboss titles | the Undying, the Warlord, the Devourer, the Shieldbreaker, the Stormcaller, the Charnel Titan, the Grave of Nations, the Marrow King, the Ossuary Leviathan, the Bloodfire Behemoth, the World-Ender, the Crimson Matriarch, the Thousandfold Maw, the Rift Colossus, the Star-Eater, the Blight Matron, the Mother of Plagues, the Crimson Pontiff, the Sleeping God | mob-affixes |
| Mob forms | Charred Creeper, Hollow Creeper, Cinder Husk, Furnace Abomination, Barrow Zombie, Gravebound Zombie, Rustbound Corpse, Corpse Goliath, Skeleton Apprentice, Fevered Scholar, Runebound Adept, Fleshless Magus, Pallid Spider, Masked Spider, Silk Stalker, Brood Horror, Shrouded Enderman, Watching Enderman, Riftwalker, Faceless Omen, Horned Witch, Withered Witch, Charm Hag, Rotwood Horror, Chained Evoker, Bloodmarked Evoker, Silent Zealot, Flesh Hierophant | mob-affixes and `wiki/texts/mobs/` |
| Individual affixes | Armored, Swift, Brutal, Stalwart, Venomous, Molten, Frostbound, Phantom, Regenerating, Corrosive, the Leech, Blinking, the Storm, Detonation, the Pack, Enfeebling, Levitation, Withering, Vengeance, Fortune, Ruin, Rotting, the Horde, Hexed, Frost, Unstable, Miasma, Broodmother, Webs, Warped, Dread, Plagued, the Coven, Acidic, Ooze, Whiteflame, Smoke, Gilded, the Warband, Umbral, Talons, Hexbound, the Legion, Ancient, Infernal, Abyssal, Titanic, Ascended | mob-affixes and `wiki/texts/keywords.md` |
| Mob abilities | Cinder Spit, Cinder Dash, Lesser Fissure, Second Fuse, Grave Slam, Rust Plate, Short Chain, Shallow Grave, Rune Arrow, Unsteady Magic, Rune Circle, Flesh Price, Silk Strand, Snare Leap, Ceiling Drop, Brood Wrap, Rift Step, Stray Orb, Glance, Undertow, Curse Touch, Lesser Hex, Lantern Thread, Ash Step, Fang Cross, Rusted Halo, Blood Ward, Single Verdict | `wiki/facts/mob-affixes.json` and `wiki/texts/mobs/` |
| Trophy patterns | Slain by %s, Crown of %s, Skull of %s, Face of %s, Web of %s, Shard of %s, Cauldron of %s, Grimoire of %s | mob-affixes and `wiki/texts/items.md` |
| Biomes and examples | Red Steppe, Lamplight Grove, Blackwater Fen, Straight Orchard, Greybeard Wood, Barrel Plain, Rustwood, The Wingwood, Sleepers' Heath, Thawline, Grey Moor (example), Grey Wood (example), Example: Grey Moor, Example: Grey Wood | biomes |
| Plants | Lidwort, Stillwing, Coiltongue, Hushpod, Mothshelf, Broodreed | blocks |
| Travel, graves and summons | Vigil, Cold Ember, Ember, Ferryman's Obol, Sorrow, Pale Horse, Shard of the Sky, boss trim names and Spoils of each boss | vigils, graves, armor, bosses |
| Packs | The Satchel, The Bedroll, The Bundle, The Shrine, The Shell, The Coffin | packs |
| Weapons and bows | Zergit, Gravemaker, Lockjaw, Black Horn, Sickle, Wishbone, Ribcage, Harp, Spine, Gallows, Short Bow, Longbow, Ultra Greatsword and their named parts | weapons and `wiki/texts/gear/parts.md` |
| Weapon effects, skills and spells | Feeder, Overrun, Shallow Grave, Passing Cut, Reaping Wound, Long Drop, Bleeding, Featherweight, Grave Chill, Opportunist, Vitality, Swiftness, Last Breath, Echo, Gathering Light, Late Fire | weapons, combat |
| Gems | Giant's Grip, Blood Debt, Left-Behind Shade, Hungerseed, Dead Man's Leap, Patient Shell, Old Grudge, Coffin Sleep, Spider's Patience, Swallowed Arrow, Gallows Thread, Shared Vein | weapons, armor and `wiki/texts/gear/gems.md` |
| Sets, bonuses and linings | Dead King's Embrace, The Absent, Loose Rib, The Embrace, Thin Place, Open Rift, Quiver Hide, Marrow Fat, Winter Pelt, Burial Cloth, Pearl Silk, Sleepless Cloth, Hanging Thread, Anchor Cloth | armor |
| Armor effects | Nape Eyes, Held Breath, Rib Burst, Rooted, Long Shanks, Fresh Blood, Gravefall, Cold Trail | armor |
| Magic | Wand, Spell Book, Long Nail, Shed Skin, Bone Fence, Forked Tongue, Many Hands, Second Mouth, Corpse Candle, Rain of Teeth, The Long Look | magic |
| Materials and stations | Tin, Silver, Bronze, Steel, Cobalt, Bloodiron, Wraithsteel, Wrathsteel, Smith's Hammer, Nether-Fired Furnace, Armor Workbench, Weapon Workbench, Wither Bone, Boss Bone | metals, armor, weapons |
| Roles | Guard, Marksman, Miner, Flier, Brewer, Fireworker | `wiki/texts/mods/occupations.md` |
| Events and encounters | Blood Moon, The Borrowed Face, The Bell Under the Ground, The Host, The Lantern Line, The Second Campfire | events · `data/slop_events/slop_event/*.json` |
| Places and dimensions | The Overworld, The Nether, The End, Village, Woodland Mansion, Ocean Monument, Nether Fortress, Witch's Hut, Jungle Temple, Desert Temple, The Drowned Chapel | titles and `assets/slop_titles/titles/card/example.json` |

## Source key

Production English only. The 17 files below contain 1,474 keys. Core and all 20 feature mods are in scope. Biomes and Blocks mostly contribute names. Events, Factions, Fortune, Occupations and POI have no production language file. Their visible wording includes mod descriptions, command output where present, event data and wiki guidance.

| Label | Keys | File |
|---|---:|---|
| core | 43 | [core/src/main/resources/assets/slop_core/lang/en_us.json](../core/src/main/resources/assets/slop_core/lang/en_us.json) |
| shared | 73 | [core/src/main/resources/assets/slop_weapons/lang/en_us.json](../core/src/main/resources/assets/slop_weapons/lang/en_us.json) |
| armor | 299 | [mods/armor/src/main/resources/assets/slop_armor/lang/en_us.json](../mods/armor/src/main/resources/assets/slop_armor/lang/en_us.json) |
| biomes | 14 | [mods/biomes/src/main/resources/assets/slop_biomes/lang/en_us.json](../mods/biomes/src/main/resources/assets/slop_biomes/lang/en_us.json) |
| blocks | 6 | [mods/blocks/src/main/resources/assets/slop_blocks/lang/en_us.json](../mods/blocks/src/main/resources/assets/slop_blocks/lang/en_us.json) |
| bosses | 197 | [mods/bosses/src/main/resources/assets/slop_bosses/lang/en_us.json](../mods/bosses/src/main/resources/assets/slop_bosses/lang/en_us.json) |
| combat | 20 | [mods/combat/src/main/resources/assets/slop_combat/lang/en_us.json](../mods/combat/src/main/resources/assets/slop_combat/lang/en_us.json) |
| downed | 18 | [mods/downed/src/main/resources/assets/slop_downed/lang/en_us.json](../mods/downed/src/main/resources/assets/slop_downed/lang/en_us.json) |
| graves | 93 | [mods/graves/src/main/resources/assets/slop_graves/lang/en_us.json](../mods/graves/src/main/resources/assets/slop_graves/lang/en_us.json) |
| magic | 64 | [mods/magic/src/main/resources/assets/slop_magic/lang/en_us.json](../mods/magic/src/main/resources/assets/slop_magic/lang/en_us.json) |
| metals | 150 | [mods/metals/src/main/resources/assets/slop_metals/lang/en_us.json](../mods/metals/src/main/resources/assets/slop_metals/lang/en_us.json) |
| mob-affixes | 125 | [mods/mob-affixes/src/main/resources/assets/slop_mob_affixes/lang/en_us.json](../mods/mob-affixes/src/main/resources/assets/slop_mob_affixes/lang/en_us.json) |
| packs | 28 | [mods/packs/src/main/resources/assets/slop_packs/lang/en_us.json](../mods/packs/src/main/resources/assets/slop_packs/lang/en_us.json) |
| titles | 17 | [mods/titles/src/main/resources/assets/slop_titles/lang/en_us.json](../mods/titles/src/main/resources/assets/slop_titles/lang/en_us.json) |
| tooltips | 4 | [mods/tooltips/src/main/resources/assets/slop_tooltips/lang/en_us.json](../mods/tooltips/src/main/resources/assets/slop_tooltips/lang/en_us.json) |
| vigils | 116 | [mods/vigils/src/main/resources/assets/slop_vigils/lang/en_us.json](../mods/vigils/src/main/resources/assets/slop_vigils/lang/en_us.json) |
| weapons | 207 | [mods/weapons/src/main/resources/assets/slop_weapons/lang/en_us.json](../mods/weapons/src/main/resources/assets/slop_weapons/lang/en_us.json) |

### Other text sources

- **Advancements.** The 178 original recipe files have no display text. The 13 new files in `mods/metals/src/main/resources/data/slop_metals/advancement/path/` use translated titles and descriptions from Metals. The advancement JSON and its criteria stay unchanged.
- **Title cards.** Under each module’s `src/main/resources/`, the Titles example in `assets/slop_titles/titles/card/example.json` reads “The bells still ring below the water.” Keep it. Boss bar triggers use the boss names. Both `data/slop_bosses/slop_scene/celophane_entrance.json` and `celophane_return.json` reuse the name and epithet. Keep the clues in `data/slop_bosses/slop_gate/` in character.
- **Events.** Under `data/slop_events/`, keep “Something stirs” in `slop_scene/warning.json`, “Blood Moon” in `slop_event/blood_moon.json` and “All quiet” in `slop_event/example.json`. The hint “A Netherite miniboss must fall first.” in `slop_gate/blood_moon.json` can stay as a clue.
- **Wiki.** The original count covers all 147 Markdown files in `wiki/texts/`. Check generated labels in `wiki/lib/site.mjs` and `wiki/lib/gear.mjs` alongside the prose. Facts and imported game labels can appear on multiple pages. Keep the underlying keys in `wiki/facts/` and the `keywords/` route stable.
- **Scope.** This is a source review. It excludes test fixtures, third-party text, user-defined names, identifiers and log-only diagnostics. Runtime line wrapping, composed names and placeholder values still need checking in a client.

### Java files cited above

- [Deployment.java](../mods/factions/src/main/java/io/github/virtuouz/slop/factions/Deployment.java)
- [mods/biomes/src/main/java/io/github/virtuouz/slop/biomes/review/BiomeCommands.java](../mods/biomes/src/main/java/io/github/virtuouz/slop/biomes/review/BiomeCommands.java)
- [mods/bosses/src/main/java/io/github/virtuouz/slop/bosses/reset/ResetCommand.java](../mods/bosses/src/main/java/io/github/virtuouz/slop/bosses/reset/ResetCommand.java)
- [mods/events/src/main/java/io/github/virtuouz/slop/events/EventBook.java](../mods/events/src/main/java/io/github/virtuouz/slop/events/EventBook.java)
- [mods/events/src/main/java/io/github/virtuouz/slop/events/EventCommands.java](../mods/events/src/main/java/io/github/virtuouz/slop/events/EventCommands.java)
- [mods/fortune/src/main/java/io/github/virtuouz/slop/fortune/impl/FortuneCommand.java](../mods/fortune/src/main/java/io/github/virtuouz/slop/fortune/impl/FortuneCommand.java)
- [mods/graves/src/main/java/io/github/virtuouz/slop/graves/impl/SorrowCommand.java](../mods/graves/src/main/java/io/github/virtuouz/slop/graves/impl/SorrowCommand.java)
- [mods/occupations/src/main/java/io/github/virtuouz/slop/occupations/impl/OccupationCommand.java](../mods/occupations/src/main/java/io/github/virtuouz/slop/occupations/impl/OccupationCommand.java)
- [mods/poi/src/main/java/io/github/virtuouz/slop/poi/locate/LocateCommand.java](../mods/poi/src/main/java/io/github/virtuouz/slop/poi/locate/LocateCommand.java)
- [mods/poi/src/main/java/io/github/virtuouz/slop/poi/review/PoiCommands.java](../mods/poi/src/main/java/io/github/virtuouz/slop/poi/review/PoiCommands.java)
