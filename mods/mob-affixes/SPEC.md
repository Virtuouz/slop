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

| Tier | Chance | Keywords | Color | Health | Damage | Bonus XP |
| --- | --- | --- | --- | --- | --- | --- |
| None | 69.95% | 0 | none | x1 | x1 | x1 |
| Leather | 20% | 1 | Green | x1.15 | x1.1 | x1.5 |
| Gold | 8.5% | 2 | Yellow | x1.35 | x1.2 | x2 |
| Iron | 1.4% | 3 | Gray | x1.75 | x1.35 | x4 |
| Diamond | 0.1% | 4 | Aqua | x2.5 | x1.6 | x10 |
| Netherite | 0.045% | 2 miniboss + up to 2 normal | Dark red | 300 HP | 30 | x30 |
| Nether Star | 0.005% | 2 miniboss + 3 normal | Light purple | 600 HP | 50 | x60 |

Netherite gets 0, 1 or 2 normal keywords with weights 25/50/25.

For miniboss tiers, health and melee damage are fixed values, not multipliers. Netherite has 16 armor and 8 toughness; Nether Star has 24 armor and 14 toughness. Keyword stat bonuses do not raise a miniboss above its fixed health, damage, armor or toughness.

Balance target (Normal difficulty, full Protection IV netherite): a Netherite melee hit takes about 2.5 hearts, a Nether Star hit about 5.5. For ranged and magic miniboss attacks, start at x2 damage (Netherite) and x3 (Nether Star), then tune to the same target. Creeper blasts must not one-shot that player from full health.

## 4. Names

Format: prefixes, mob name, suffixes, then the miniboss title last after a comma. Color only the keywords with the tier color; the mob name stays white. Join several suffixes naturally, for example “Swift Molten Zombie of Blinking and Fortune”. Show names when looked at; minibosses also get a boss bar within 32 blocks. Keep a player’s name tag as the base name.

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
| Iron | 1 to 3 iron ingots |
| Diamond | 1 to 2 diamonds and an enchanted book |
| Netherite | 2 netherite scrap and a high-level enchanted book |
| Nether Star | 1 netherite ingot, 1 netherite upgrade template and 1 enchanted golden apple |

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
