# Mob Affixes: Fabric Mod Build Spec

Instructions for AI coding agents

## 1. Brief

Build a Minecraft Fabric mod in which hostile mobs can spawn with layered prefixes and suffixes, including two miniboss tiers. It must work alongside mob mods.

**Target Minecraft version:** 1.21.1

Rules for agents:

- Use Java, Fabric Loader and Fabric API. Check mappings, attribute names and APIs against the target version instead of relying on memory.
- Build in the phases in section 11. Do not start a phase until the previous one builds and passes its checks.
- Use attributes, status effects, entity events, existing entities and vanilla durability damage. Use mixins only where Fabric API has no hook. Add no new damage systems, custom mobs or custom models.
- All numbers in this document are starting values and must be configurable.
- Report anything that cannot be done as written; do not silently substitute.

## 2. Eligibility and rolling

- Roll once, server side, when a hostile mob first spawns. Save the result on the entity so reloads never reroll it.
- Exclude bosses (Ender Dragon, Wither, Warden, Elder Guardian and anything tagged as a boss), passive mobs and tamed mobs. Config can blacklist entity IDs or whole mods.
- Modded mobs and unlisted vanilla mobs use universal keywords only. Match mob-specific keywords by exact vanilla entity ID.
- No duplicates on one mob. Skip a keyword the mob cannot use, and roll another.
- When a mob has a normal keyword slot and a mob-specific list, use the specific list 30% of the time.
- On mob conversion (for example zombie to drowned), keep the tier and universal keywords and drop specific ones.

## 3. Tiers

Tier names are for config and code only. They are never shown in the mob’s name.

| Tier | Chance | Keywords | Ability slots | Color | Health | Damage | Other damage | Bonus XP |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| None | the rest, about 72% | 0 | 0 | none | x1 | x1 | x1 | x1 |
| Leather | 16% | 1 | 0 | Green | x1.15 | x1.1 | x1 | x1.5 |
| Gold | 8% | 2 | 0 | Yellow | x1.35 | x1.2 | x1 | x2 |
| Iron | 3% | 2 | 1 | Gray | x1.75 | x1.35 | x1.15 | x4 |
| Diamond | 0.9% | 2 | 2 | Aqua | x3 | x1.6 | x1.4 | x8 |
| Netherite | 0.09% | 2 miniboss + up to 2 normal | 0 | Dark red | 900 HP | 30 | x2 | x30 |
| Nether Star | 0.01% | 2 miniboss + 3 normal | 0 | Light purple | 900 HP | 50 | x3 | x60 |

None is the true vanilla mob: no keyword, bonus, name, particles or look. Leather is the first tier worth something, and each step up to Diamond adds one upgrade. Damage is for melee hits, and other damage for arrows, magic and blasts. An ability slot that no ability fills gets another keyword instead. See “Lesser abilities” in section 6.

Netherite gets 0, 1 or 2 normal keywords with weights 25/50/25.

For miniboss tiers, health and melee damage are fixed values, not multipliers. Netherite has 16 armor and 8 toughness; Nether Star has 24 armor and 14 toughness. Keyword stat bonuses do not raise a miniboss above its fixed health, damage, armor or toughness.

Balance target (Normal difficulty, full Protection IV netherite): a Netherite melee hit takes about 2.5 hearts, a Nether Star hit about 5.5. For ranged and magic miniboss attacks, start at x2 damage (Netherite) and x3 (Nether Star), then tune to the same target. Creeper blasts must not one-shot that player from full health.

## 4. Names

Format: prefixes, mob name, suffixes, then the miniboss title last after a comma. Color only the keywords with the tier color; the mob name stays white. Join several suffixes naturally, for example “Swift Molten Zombie of Blinking and Fortune”. Show names when looked at; minibosses also get a boss bar within 32 blocks. Keep a player’s name tag as the base name.

From Leather to Diamond, a mob with a boss variant is called by its form, which takes the place of the mob name, in white: “Swift Runebound Adept of Blinking”. Mobs without a tier and other mobs keep their name, and a name tag wins over the form. `cosmetics.form_names` turns forms off.

Boss titles depend on the tier, such as “Ancient Zombie, the Charnel Titan” at Netherite and “Ancient Zombie, the Grave of Nations” at Nether Star. The IDs of the titles stay, in commands, the config and saves.

| Mob | Leather | Gold | Iron | Diamond | Netherite boss | Nether Star boss | Title ID |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Creeper | Charred Creeper | Hollow Creeper | Cinder Husk | Furnace Abomination | the Bloodfire Behemoth | the World-Ender | `walking_cataclysm` |
| Zombie | Barrow Zombie | Gravebound Zombie | Rustbound Corpse | Corpse Goliath | the Charnel Titan | the Grave of Nations | `gravelord` |
| Skeleton | Skeleton Apprentice | Fevered Scholar | Runebound Adept | Fleshless Magus | the Marrow King | the Ossuary Leviathan | `bone_sovereign` |
| Spider | Pallid Spider | Masked Spider | Silk Stalker | Brood Horror | the Crimson Matriarch | the Thousandfold Maw | `silk_tyrant` |
| Enderman | Shrouded Enderman | Watching Enderman | Riftwalker | Faceless Omen | the Rift Colossus | the Star-Eater | `void_herald` |
| Witch | Horned Witch | Withered Witch | Charm Hag | Rotwood Horror | the Blight Matron | the Mother of Plagues | `hexmother` |
| Evoker | Chained Evoker | Bloodmarked Evoker | Silent Zealot | Flesh Hierophant | the Crimson Pontiff | the Sleeping God | `archsummoner` |

## 5. Universal keywords

| Prefix | Effect |
| --- | --- |
| Armored | +8 armor, +4 toughness |
| Swift | +25% movement speed |
| Brutal | +30% attack damage |
| Stalwart | +50% health, +0.5 knockback resistance |
| Venomous | Hits give Poison I, 5 s |
| Molten | Fire Resistance; hits ignite for 4 s |
| Frostbound | Hits give Slowness II, 4 s |
| Phantom | Invisible 3 s every 15 s |
| Regenerating | Heals 1 HP every 2 s |
| Corrosive | Hits deal 4 extra durability damage to one worn armor piece |

| Suffix | Effect |
| --- | --- |
| of the Leech | Hits give Hunger II, 6 s; mob gets Regeneration I, 4 s |
| of Blinking | 30% chance to teleport up to 8 blocks when hurt; 5 s cooldown |
| of the Storm | Lightning on target every 12 s, after a 1.5 s warning |
| of Detonation | 1.5 s after death, blast of power 2; no block damage |
| of the Pack | Allies within 10 blocks get Speed I and Strength I |
| of Enfeebling | Hits give Weakness I, 6 s |
| of Levitation | Hits give Levitation I, 2 s; 8 s cooldown |
| of Withering | Hits give Wither I, 5 s |
| of Vengeance | Strength II below 35% health |
| of Fortune | One extra loot roll and double bonus XP |
| of Ruin | Hits deal 6 extra durability damage to the held weapon or shield |

## 6. Mob-specific keywords

| Mob | Prefix | Suffix |
| --- | --- | --- |
| Zombie | Rotting: Hunger and Nausea, 6 s | of the Horde: calls 2 zombies when hurt; 20 s cooldown |
| Skeleton | Hexed: arrows give Weakness, 6 s | of Frost: arrows give Slowness II, 4 s |
| Creeper | Unstable: fuse 40% shorter | of Miasma: blast leaves a Poison cloud, 8 s |
| Spider | Broodmother: calls 2 cave spiders; 20 s cooldown | of Webs: hits place a cobweb for 5 s; 10 s cooldown |
| Enderman | Warped: hits teleport the player up to 6 blocks to a safe spot | of Dread: hits give Darkness, 5 s |
| Witch | Plagued: Poison aura, 4 blocks | of the Coven: heals allies 4 HP every 8 s |
| Slime, Magma Cube | Acidic: contact gives Weakness, 5 s | of Ooze: contact gives Slowness II, 4 s |
| Blaze | Whiteflame: fireballs give Weakness, 6 s | of Smoke: hits give Blindness, 3 s |
| Piglin | Gilded: +8 armor, drops gold | of the Warband: piglins within 10 blocks get Strength I |
| Phantom | Umbral: hits give Darkness, 4 s | of Talons: hits give Levitation II, 1 s |
| Evoker | Hexbound: Weakness aura, 6 blocks | of the Legion: summons 2 vindicators; 30 s cooldown, max 4 |

### Lesser abilities

Abilities are weaker versions of a boss’s moves. Each belongs to one mob and one tier: Iron rolls 1 of its mob’s 2 Iron abilities, Diamond has both Diamond abilities. They are keywords of their own kind, so they are saved, configured, weighted and spawned like the others, and `/affix inspect` lists them, but they don’t show in the name. A turned off or missing ability leaves its slot to a normal keyword. Titled bosses and called or split mobs never have them.

- Active abilities wind up and strike like a boss’s moves: one at a time, at least 3 s apart, against a target the mob may attack and can see. `/affix move` starts one. In between, the mob fights with its own AI, and there is no size change or enrage.
- Passive abilities are always on.
- Values are before armor and the tier’s other damage multiplier. On Normal, an Iron ability takes at most 25% of the health of a player in full unenchanted iron, and a Diamond ability at most 30% in full Protection II diamond.

#### Creeper

Smaller and quieter forms of the Bloodfire Behemoth’s moves, answered the same way.

| Ability | Tier | Wind-up, cooldown | What it does |
| --- | --- | --- | --- |
| `cinder_spit` | Iron | 1 s, 10 s | One slow ember glob at a target 5 to 14 blocks away: 4 damage and 1 s on fire. It leaves a pool of radius 1 for 3 s that does 0.35 every half second, without setting anyone alight |
| `cinder_dash` | Iron | 1.5 s, 12 s | A leap at a marked spot 5 to 9 blocks away: 4 damage and 1 s on fire. Its normal fuse lights where it lands, and goes out as usual if the player gets away. Never with Unstable |
| `lesser_fissure` | Diamond | 1.5 s, 14 s | One straight crack, 8 blocks long from the edge of its body, that erupts for 6 damage. It never forks |
| `second_fuse` | Diamond | passive, once | It survives its first blast with 30% of its health, then stands burnt out for 4 s, taking x1.5 damage and deaf to flint and steel. The next blast kills it |

The blast that `second_fuse` survives is the usual one: a charged creeper’s is twice as large, and Miasma leaves its cloud.

#### Zombie

Smaller and quieter forms of the Charnel Titan’s moves, answered the same way. Only zombies have them, not husks, drowned or zombie villagers. Reach is measured across the ground from the edge of the zombie’s body to the edge of the target’s.

| Ability | Tier | Wind-up, cooldown | What it does |
| --- | --- | --- | --- |
| `grave_slam` | Iron | 1 s, 8 s | A two-handed blow over a 120 degree arc, reach 2.5, for x1.25 of its melee damage, so a held weapon counts. It stops turning just before it lands |
| `rust_plate` | Iron | passive | A plate on its back takes blows and shots from a 140 degree arc behind its body at x0.6. It breaks off after 3 of them |
| `short_chain` | Diamond | 1.5 s, 14 s | A chain along a marked line at a target 5 to 10 blocks away: 4 damage, and it drags the first one it catches to it. A shield, a sidestep or anything that hides the target stops it. It lets go of one who dies, leaves or changes dimension |
| `shallow_grave` | Diamond | passive, once | The first time it would die it lies in a grave for 8 s, where only `/kill`, the void and creative players can reach it, then rises with 35% health. A player who stands on the grave for 1 s seals it, and that is their kill. Loot and XP come once, at the real death |

While it lies in its grave it has no AI, so it neither moves nor turns into a drowned. None of its other keywords or abilities act, and it forgets nobody who hurt it: the time there doesn’t count. It lies with the middle of its body on the grave, and rises going for whoever did it the most damage, or else the nearest player. Over a drop of more than 6 blocks there is nothing to dig, so it dies at once.

#### Skeleton

A student of magic who is losing his flesh to it. At Iron he enchants his arrows and can’t quite control it; at Diamond he casts without a bow and pays for each spell with what is left of him. Only skeletons have these, not strays, wither skeletons or bogged. They are his own, not forms of the Marrow King’s moves. Ranges are measured across the ground from the edge of the skeleton’s body to the edge of the target’s.

**The Diamond skeleton has no bow** (#87). He snaps a splinter off himself and throws it: his arm comes up for 1 s, then the shard leaves. It does what his arrow would (the same base damage, speed and spread, so about the same damage on each difficulty, before armor and the tier’s other damage multiplier), at the bow’s pace (every 3 s, every 2 s on Hard) and from the bow goal’s 15 blocks. A sidestep, a shield or a wall stops it. It counts as a hit, so Hexed, of Frost and the universal hit keywords work with it. He holds nothing and takes nothing into his hands; a bow he is given, or one from an older save, is taken from him (a player’s own drops at his feet), and bones drop where arrows would. Strays, bogged and wither skeletons keep their weapons, and one that freezes into a stray gets a bow. The numbers are under `tiers.bone_shard`.

| Ability | Tier | Wind-up, cooldown | What it does |
| --- | --- | --- | --- |
| `rune_arrow` | Iron | 1.6 s, 10 s | He shoots an arrow up, where it hangs over his head and gathers runes, with a ring on the target 4 to 20 blocks away. The ring locks 0.5 s before the arrow flies at it for 5 damage. A sidestep, a shield or any block stops it |
| `unsteady_magic` | Iron | passive | Runes gather on every arrow he draws, and his arrows deal x1.2. A hit while they gather backfires: the shot is lost, that hit deals x1.5 and he staggers for 1.5 s. Then 6 s without runes, in which it can’t happen |
| `rune_circle` | Diamond | 1.5 s, 12 s | Bone shards ring a marked place within 16 blocks, at radius 3.5, with one 80 degree side open. They close on its middle over 2 s and hit each player once for 5. Leave before they move or through the gap; a wall between you and the middle shelters |
| `flesh_price` | Diamond | passive | Each spell costs him 8% of his full health, never his life, and gives him +10% speed and +6% damage, up to 4 times. Never with Regenerating |

#### Spider

Smaller and quieter forms of the Crimson Matriarch’s moves, answered the same way. Cave spiders don’t have them. Reach is measured across the ground from the edge of the spider’s body to the edge of the target’s.

| Ability | Tier | Wind-up, cooldown | What it does |
| --- | --- | --- | --- |
| `silk_strand` | Iron | 1 s, 10 s | One thin strand at a target 3 to 12 blocks away: 2 damage and Slowness II for 3 s. It stops turning just before it lets go. A step aside, a shield or cover stops it. Its bites do x1.25 to anyone still slowed by it or standing in a cobweb, and pale threads cling to them |
| `snare_leap` | Iron | 1.5 s, 12 s | A marked spot 2 to 8 blocks away, which follows the target and holds still 0.5 s before the leap. One web lands there for 3 s and it leaps onto it: x1 its melee damage within 1.5. Off the mark is safe, and a shield blocks it |
| `ceiling_drop` | Diamond | 1.5 s, 16 s | It runs up a thread, up to 6 blocks as far as there is room, is gone for 1 s, then a mark follows its target for 0.8 s and holds still for 0.7 s before it drops on it: x1.5 its melee damage within 1.5. Off the mark is safe, and a shield blocks it. If its target dies or leaves first, it comes down where it went up |
| `brood_wrap` | Diamond | passive, once | Below 40% health it wraps itself for 3 s and heals 5% a second. A single hit of 4 or more damage, before armor, tears it open. Never with Blinking |

A lower ceiling leaves less to run up, but it still vanishes and drops. The eyes of an unseen spider still show, as with vanilla invisibility.

#### Enderman

Smaller and quieter forms of the Rift Colossus’s moves, answered the same way. They are only used on a target, so an enderman that nobody has provoked uses none. Range is measured from the edge of its body.

| Ability | Tier | Wind-up, cooldown | What it does |
| --- | --- | --- | --- |
| `rift_step` | Iron | 1.5 s, 12 s | From Behind the Veil: a ring of radius 1.5 follows the target and then holds, and it steps out behind them and strikes everyone still in the ring for x0.85 of its melee damage. No Blindness. It needs room behind the target |
| `stray_orb` | Iron | 1 s, 12 s | From Rift Orbs: one slow homing orb at a target 3 to 20 blocks away, 4 damage, no Levitation. Walls and shields stop it, and it lasts 8 s. Never with of Levitation |
| `glance` | Diamond | 1.5 s, 14 s | From Void Gaze: its head opens for 1 s. Anyone within 16 blocks who has it within 30 degrees of where they look takes 3 damage twice. Looking away or cover avoids it, a shield doesn’t. No Darkness |
| `undertow` | Diamond | 1.5 s, 16 s | From Void Pull: a small rift 3 blocks to one side of a target up to 12 away drags players within 5 blocks of it for 1.5 s. It doesn’t collapse and does no damage |

A plain melee hit of an Iron enderman already takes more than a quarter of the health of a player in full iron, so `rift_step` hits for a little less.

#### Witch

Smaller and quieter forms of the Blight Matron’s moves, answered the same way. These witches still drink and throw potions as usual, and still help raiders. Range is measured from the edge of the witch’s body.

| Ability | Tier | Wind-up, cooldown | What it does |
| --- | --- | --- | --- |
| `curse_touch` | Iron | passive | Her splash potions trail green and also lay one curse, up to 2 on a player |
| `lesser_hex` | Iron | 1.5 s, 12 s | A marked circle of radius 2.5 at a target within 12 blocks: 3 damage and Weakness I for 4 s. It follows for the first half second, then holds. A step out of it or a shield toward her stops it |
| `lantern_thread` | Diamond | 1.5 s, 16 s | A tether to a target within 8 blocks for 2 s: 1.5 damage every half second, laying up to 3 curses. More than 8 blocks or a wall breaks it |
| `ash_step` | Diamond | 0.5 s, 10 s | When her target comes within 3 blocks she vanishes in smoke and reappears 5 blocks away. No cloud. Not while she drinks. Never with of Blinking |

A curse is the Blight Matron’s: a mark of Bad Luck that lasts 8 s for each one, with runes circling the cursed. Each one makes the witch’s curse hits 15% worse, but doesn’t heal her. Milk washes them off.

#### Evoker

Smaller and quieter forms of the Crimson Pontiff’s attacks, answered the same way. The evoker keeps its own fangs and vexes, and starts no ability while casting. Reach is measured across the ground from the edge of its body to the edge of the target’s.

| Ability | Tier | Wind-up, cooldown | What it does |
| --- | --- | --- | --- |
| `fang_cross` | Iron | 1.2 s, 10 s | Real fangs in four straight lines, 90 degrees apart, 6 blocks out from its body, one line at the target. Each does 4 damage in place of the usual 6, past armor. The lines stop turning 0.4 s before the strike and end at walls. Stand between them |
| `rusted_halo` | Iron | 1 s, 10 s | Everyone within 3 blocks takes 2 damage and is thrown back. A shield stops both, and so does anything that hides the target |
| `blood_ward` | Diamond | passive | It takes x0.8 damage while any vex it called is alive within 32 blocks, shown by a red thread to each. Kill the vexes. The game forgets whose a vex is on a restart. Never with Phantom |
| `single_verdict` | Diamond | 1.5 s, 18 s | One beam from its front for 3 s, turning 1 degree a tick from 30 degrees beside the target, 10 blocks long: 4 damage a touch, at most once a second. Walk with it, get behind it or something solid, or raise a shield. Never with Blinking |

## 7. Minibosses

Every miniboss has one miniboss prefix and one miniboss ending. If the mob has a title below, the title is the ending; otherwise roll a universal miniboss suffix.

| Miniboss prefix | Effect |
| --- | --- |
| Ancient | +0.8 knockback resistance, Resistance I |
| Infernal | Fire Resistance; 4 block aura that ignites |
| Abyssal | Blindness 3 s to players within 6 blocks, every 15 s |
| Titanic | Full knockback resistance; hits launch players |
| Ascended | +30% speed, Jump Boost II, leaps at distant targets |

| Miniboss suffix | Effect |
| --- | --- |
| the Undying | Revives once at 50% health |
| the Warlord | Summons 3 Leather mobs every 30 s, max 6 |
| the Devourer | Hits remove one buff and heal the boss 10% |
| the Shieldbreaker | Hits disable shields for 5 s; target gets Weakness |
| the Stormcaller | 3 marked lightning strikes every 15 s |

| Mob | Title | Signature attack |
| --- | --- | --- |
| Zombie | the Gravelord | Raises 4 iron-armored zombies; max 8 |
| Skeleton | the Bone Sovereign | Summons 3 skeleton guards; max 6 |
| Creeper | the Walking Cataclysm | Blast power 6 after a 2 s warning |
| Spider | the Silk Tyrant | Places temporary webs, then pounces |
| Enderman | the Void Herald | Teleports behind target; Blindness 3 s; 12 s cooldown |
| Witch | the Hexmother | Weakness, Slowness and Poison in a marked area |
| Evoker | the Archsummoner | Waves of 2 vindicators and 2 vexes with 1 keyword each; Resistance I while they live; max 8 |

## Aggro (every tier from Leather up)

Mobs without a tier stay vanilla.

- A mob remembers the health each player really took from it in the last 10 s, after armor, wards and weak states, absorption included. Arrows, thrown potions, thorns, burning, poison and wither count for the player who caused them, as far as the game knows, and a pet's damage counts for its owner.
- Another player takes over with at least 1.3 times the present target's damage and at least 3% of the mob's health (bosses) or 10% (below that). It then stays with them for 6 s (bosses) or 4 s.
- It never changes during a move, a lit creeper fuse, a drawn bow or a spell.
- A target that dies, leaves, changes dimension, turns invisible, goes to creative or gets out of range is followed by the next on the list, or without a list by the nearest player it can see. A neutral mob only takes those on the list.
- A target it can't reach or see for 8 s loses its place to one that it can, and can't win it back until it can be got at again. Bosses have to reach their target even with ranged moves.
- First notice stays vanilla, so neutral mobs stay neutral. Other mobs' damage keeps its vanilla effect. Nothing is saved.
- The spider boss hunts whoever is caught in silk first. A weak state can switch aggro off.
- Called mobs take over their caller's target, unless a player has hit them.
- A boss that turns to someone new turns its body, makes a short sound and draws a line of particles to them, and they hear a low tone. Lower tiers turn and make their vanilla sound.
- Config: `aggro`. `/affix inspect` shows the target and the list.

## 8. Fairness and safety

- Every large attack has at least 1.5 s of visible and audible warning.
- Warn players within 48 blocks with a sound and chat message when a miniboss spawns.
- At most one miniboss within 128 blocks, and a 10 minute cooldown per area. None within 200 blocks of world spawn.
- Summoned and split mobs never become minibosses, get no summoning or death-spawn keywords, and drop no bonus loot or XP.
- Temporary webs replace only air and are removed even after a reload. Explosions respect the mob griefing game rule.
- Repeated debuffs refresh duration and do not stack levels. Durability effects have a 2 s cooldown per player.
- Do not combine: of Detonation with creepers, Regenerating with the Undying, of Blinking with endermen.

## 9. Progression and rewards

At world start, Leather, Gold and Iron can spawn. The first Nether entry unlocks Diamond and Netherite. Killing the Ender Dragon unlocks Nether Star. Progress is shared by the server. A locked roll becomes the highest unlocked tier.

Rewards require a player kill, on top of normal drops:

| Tier | Reward |
| --- | --- |
| Leather, Gold | Bonus XP only |
| Iron | 1 iron ingot |
| Diamond | 1 diamond (25%) and an enchanted book (25%) |
| Netherite | 1 netherite scrap and a high-level enchanted book (50%) |
| Nether Star | 1 netherite ingot (50%), 1 netherite upgrade template (50%) and 1 enchanted golden apple (80%) |

The two boss tiers drop this once, for whoever takes it. Everyone who hurt the boss or was hurt by it also gets a loot bag, whose content is luck. See the README for what is in it.

## 10. Config and commands

- JSON config covers every chance, multiplier, keyword value, cooldown, reward, blacklist and unlock rule, with safe defaults if the file is missing or invalid.
- `/affix spawn <entity> <keywords...>`, operator only, spawns any valid combination and infers the tier. An optional tier argument overrides it.
- `/affix inspect` shows the targeted mob’s tier and keywords.
- `/affix reload` reloads the config.

## 11. Build phases and checks

| Phase | Build | Done when |
| --- | --- | --- |
| 1 | Project setup, rolling, saving, names, config, commands | Jar builds; tiers and names survive a restart |
| 2 | Universal keywords | Each works on three vanilla mobs and layers with others |
| 3 | Mob-specific keywords | Each works by command; none appear on the wrong mob |
| 4 | Minibosses, warnings, boss bars, progression, rewards | Limits, unlocks and balance targets verified |
| 5 | Particles, trophies (one named item per title), kill log command | Cosmetics and log work on a dedicated server |

Later extras: higher odds of upper tiers at night and in the Nether and End.

Final checks: test single player and dedicated server, at least one popular mob mod, a simulation of 100,000 rolls with all tiers unlocked to confirm chances, and performance with 100 keyworded mobs loaded. Deliver source, the built jar, a sample config and a short README.

## 12. Decisions for this repository

Made on 2026-12-23. These win over anything above or in `project-setup.md`.

- Mod ID `slop_mob_affixes`, Minecraft 1.21.1, server side only (`"slop:side": "server"`).
- All balance numbers live in `config/slop_mob_affixes.json`, not in data packs, so `/affix reload` can change them. `/slop reload` reloads them too.
- No settings screen for now.
- All affix code stays in this mod until a second mod needs it.
- Trophies are renamed vanilla items. No new registry entries that sync to players.
- Walking Cataclysm keeps blast power 6, but its damage is capped so it can't one-shot a player in full Protection IV netherite.
- Unstable may take a normal creeper below the 1.5 s warning. Miniboss attacks always keep the full warning.

Made for the tier ladder. These win over the numbers and names elsewhere in this document and in `MINIBOSS_SPEC.md`, which call the titles by their IDs.

- Higher tiers are more common than in 0.1.0, so that players meet them, and each kill gives less. 10,000 mobs give at most twice the iron, diamonds and scrap that they did.
- A reward has a `chance` from 0 to 1, 1 if left out.
- The config has a `config_version`. An older file is copied to `slop_mob_affixes.json.old`, its `tiers` and `rewards` are reset to the new defaults, everything else is kept, and the log says so. A file from before version 4 that still has the Ossuary Leviathan's old hitbox gets the one of its model. Later files keep their own values, and settings that still have an old default move to the new one.
- Mobs saved by an older version keep their tier, keywords, stats and name. Only titled minibosses are renamed, to their new title. Old kill log entries keep their text.
