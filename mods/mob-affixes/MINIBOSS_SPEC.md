# Mob Affixes: Miniboss Models and Move Sets

Instructions for AI coding agents

## Brief

Add original models, animations and move sets to the seven titled minibosses in our existing Fabric mod, Mob Affixes. The core mod (affixes, tiers, miniboss spawning and rewards) is already implemented. Read the codebase first and extend it without rewriting it.

- Use the mod’s current Minecraft version, and verify APIs against it.
- Each miniboss keeps its vanilla entity type and gets a custom renderer and attack AI only when titled. Do not touch modded mobs.
- Add no new damage systems or mob types.

## Balance and limits

| Tier | Health | Melee damage | Armor / toughness | Ranged and magic damage |
| --- | --- | --- | --- | --- |
| Netherite | 300 HP | 30 | 16 / 8 | x2 starting multiplier |
| Nether Star | 600 HP | 50 | 24 / 14 | x3 starting multiplier |

- Target on Normal against full Protection IV netherite: a melee hit takes about 2.5 hearts (Netherite) or 5.5 (Nether Star).
- No blast may one-shot that player from full health.
- Every large attack has at least 1.5 s of visible and audible warning.
- Summons drop no bonus loot or XP, never become minibosses and get no summoning or death-spawn keywords.
- Temporary webs replace only air and are always removed. Explosions follow the mob griefing rule.

## Art and animation rules

- Style: dark fantasy horror. Weathered bone, rot, rusted iron and one glow color each, with no copied characters or assets.
- Make original geometry, textures and animations in an editable Blockbench format. GeckoLib is the suggested animation library; confirm it supports the mod’s version.
- Each model needs idle, walk, hurt, death and one animation per move. Keep hitboxes close to the visible body.
- Glow and particles use the miniboss’s signature color; name colors stay as the mod already sets them.
- Show the owner a preview of each model for approval before wiring its moves.

## Designs

| Miniboss (mob) | Model | Glow |
| --- | --- | --- |
| Walking Cataclysm (creeper) | Hunched, cracked charcoal husk; exposed ribcage around a pulsing core; root-like legs; split jaw | Ember orange |
| Gravelord (zombie) | Broad corpse in rusted plate, gravestone on its back, chains, crown of nails | Grave green |
| Bone Sovereign (skeleton) | Tall skeleton, antler crown, tattered royal mantle, bow of spine | Cold blue |
| Silk Tyrant (spider) | Pale, bloated spider with a mask-like face, bladed forelegs, cocoons on its back | Sickly white |
| Void Herald (enderman) | Very thin, long arms, split faceless head, torn floating shroud | Violet |
| Hexmother (witch) | Bent figure, veil, crooked horned hood, hanging charms, lantern staff | Toxic green |
| Archsummoner (evoker) | Gaunt priest, iron halo, ragged vestments, chained grimoire | Blood red |

## Move sets

Each miniboss has a basic attack, a signature, a mobility or control move, and an enrage below 35% health. Wind-up and cooldown are in brackets.

| Miniboss | Basic | Signature | Mobility or control | Enrage |
| --- | --- | --- | --- | --- |
| Walking Cataclysm | Claw-like headbutt | Cataclysm: power 6 blast it survives (2 s, 25 s) | Cinder Lunge at targets 5 to 12 blocks away | Two smaller pulses follow each blast |
| Gravelord | Gravestone cleave | Raise Dead: 4 iron-armored zombies, max 8 (2 s, 30 s) | Chain Drag pulls one player | Faster cleaves |
| Bone Sovereign | Aimed arrow | Royal Guard: 3 skeletons, max 6 (2 s, 30 s) | Arrow Rain on a marked circle | Fires three arrows |
| Silk Tyrant | Foreleg slash | Web and Pounce (1.5 s, 14 s) | Silk Spit slows one player | Shorter pounce cooldown |
| Void Herald | Long-arm swipe | Behind the Veil: blink strike with 3 s Blindness (1.5 s, 12 s) | Void Pull draws players 4 blocks | Blinks twice; only the second strikes |
| Hexmother | Potion bolt | Triple Hex: Weakness, Slowness and Poison in a marked circle (2 s, 18 s) | Smoke Step retreats from melee | Two circles at once |
| Archsummoner | Fang line | Dark Congregation: 2 vindicators and 2 vexes, max 8; Resistance I while they live (2.5 s, 35 s) | Iron Halo knocks nearby players back | Fang rings alternate with lines |

## Behavior

- One move at a time, with at least 1 s between moves. No damage lands before its animation shows the strike.
- Damage, range, cooldowns and wind-ups are configurable.
- Interrupted or unloaded moves cancel cleanly. Animations and damage stay server-synced in multiplayer.
- The Walking Cataclysm never damages itself with its blasts.

## Build order and done checks

1. Build the Walking Cataclysm model and get owner approval.
2. Add its animations and moves. Use the result as the template.
3. Build the other six one at a time, with the same approval step.

Each is done when it can be spawned by command, plays every animation, performs every move on a dedicated server, meets the balance targets and leaves ordinary mobs of that type unchanged. Also check a restart mid-fight.

## Decisions for this repository

Made on 2026-12-23. These win over anything above.

- The mod stays optional for players. The server never needs GeckoLib. Players with this mod and GeckoLib 4.9.6 see the custom models; everyone else can still join and sees the vanilla mob, with the same particles and sounds as warnings.
- Blockbench files in `art/` are the editable originals.
- The six other models were made in parallel instead of one at a time. The owner approved all seven models and their animations.
- The owner asked for more abilities, beams and projectiles, and for fights that each need a different answer. The moves below replace the table under "Move sets".
- Moves are named in the config by `<move>_windup_seconds`, `<move>_cooldown_seconds` and so on.
- The pulses of an enraged Cataclysm each get the full 1.5 s warning.
- Each tier has its own size (`sizes` in the config). Netherite and Nether Star bosses also have a
  hitbox of their own, after the body of the model the game has today. A warning is long enough to
  walk out of its area.
- A Netherite or Nether Star boss that doesn't fit where it spawns breaks open the space it needs,
  as a show of its strength. It keeps its tier until its first tick in a ticking chunk and does it
  then. The floor stays, nothing drops, and block entities, unbreakable blocks, blast-proof blocks
  and the `boss_spawn_proof` tag are never broken: it moves a few blocks aside instead. With
  `mobGriefing` or `sizes.break_blocks_to_spawn` off it searches for room nearby. Each family breaks
  out in its own way (the table in `behavior/Breakthrough`). Full entrances come with the new models.

The hitboxes planned for the bodies still to come, width x height in blocks. The change that brings
a boss's new model sets its line in the defaults. The Nether Star numbers may still change.

| Boss | Netherite | Nether Star |
| --- | --- | --- |
| Creeper | 4.6 x 3.7 | 5.8 x 6.0 |
| Zombie | 3.4 x 4.5 | 6.0 x 6.8 |
| Skeleton | 2.8 x 4.8 | 5.0 x 6.0 |
| Spider | 3.5 x 2.8 | 6.0 x 4.2 |
| Enderman | 1.6 x 5.0 | 3.0 x 7.0 |
| Witch | 2.6 x 4.2 | 3.0 x 5.8 |
| Evoker | 2.0 x 4.3 | 3.7 x 6.0 |

### Final fights

| Miniboss | Its own rule | Moves |
| --- | --- | --- |
| Walking Cataclysm | Runs on its own fire, and is Burnt Out when it is spent (see below) | Headbutt, Cataclysm with pulses, Cinder Lunge, Ember Spit (burning pools), Fissure, Magma Breath |
| Gravelord | Fallen zombies leave graves that players can seal; hits from behind do x0.3 | Cleave, Raise Dead, Chain Drag, Grasping Dead (raises the zombies of open graves again) |
| Bone Sovereign | Projectiles do nothing while its guards live | Aimed Arrow, Arrow Rain, Royal Guard, Soul Lance, Bone Prison |
| Silk Tyrant | Does x1.6 damage to those in webs or slowed by silk, and prefers them | Slash, Web and Pounce, Silk Spit, Silk Lash, Ambush |
| Void Herald | Punishes facing the wrong way | Swipe, Behind the Veil, Void Pull into a collapsing rift, Void Gaze, Rift Orbs (the only homing projectiles) |
| Hexmother | Up to 5 curses per player raise her damage and heal her; milk clears them | Potion Bolt, Triple Hex, Smoke Step, Lantern Ray, Crow Swarm |
| Archsummoner | A ward while its followers live | Fang Line, Dark Congregation, Iron Halo, Crimson Verdict (two turning beams), Grimoire Pages, Blood Sigil |

Every one also has an enrage roar.

- The Archsummoner's ward is Resistance II, not I. At 20% there was little reason to go for the followers.
- A test uses every damaging move of a Nether Star miniboss, calm and enraged, on a player in full Protection IV netherite. No single use may take all 20 health. Moves that only call others, and Grasping Dead, are left out of it.

### Vulnerability states

After 5 special moves (4 when enraged, `vulnerable_after_moves`) a miniboss that has one enters its own weak state, at least 25 s after its last. It lasts 7 s, uses no special moves and takes x1.75 damage, without its own gravestone or ward. A bell, a pale gold ring around it and a white boss bar begin it, and a second bell comes half a second before it ends. Basic attacks, the roar and moves cut short don't count, and a roar that comes due waits. `/affix move <mob> vulnerable` starts it.

`behavior/Exposure` is the engine. Each miniboss gets its own state, which may change any of the numbers above.

#### Burnt Out (creeper)

The creeper doesn't count moves like the others. Each special move spends 1 of its `heat` (5), and its glow dims with it. The Cataclysm spends all of it, so the state follows every blast, after the pulses when enraged. The 25 s gap between states doesn't apply.

- For 8 s its core is dark and it takes x1.75 damage. It crawls, at `burnout_crawl_speed` (0.6), to the nearest fire it can walk to within `burnout_search_range` (16, and never past `burnout_search_max_range`, 24), looking every `burnout_search_seconds` (0.5; at Nether Star every `burnout_nether_star_search_seconds`, 1): fire, a lit campfire, lava, magma, its own ember pools, the ground Lunge and Fissure leave burning, or a burning mob or player. That ground shows flames for `smoulder_seconds` (8) and harms nobody. Without one it crawls at its target, or at the nearest player.
- **Snuffed:** as it goes cold, its own pools and burning ground within `burnt_out_snuff_radius` (5) of it, at most `burnt_out_snuff_max_radius` (8) however large it is, go out in grey smoke. Those farther off stay, and so does any other fire.
- **Grace:** for the first `burnt_out_grace_seconds` (3) nothing relights it, whatever the fire, so there is always an opening. It may crawl to fire in that time. After it every fire counts, burning players included. Its own pools and ground that land or burn that close to where it went cold during the grace go out too.
- **Size:** the snuff radius, search range and touching reach grow with the boss: the numbers here are for a creeper 1.15 times its normal size, so they are about 1.9 times as far at Netherite and 3 times at Nether Star, up to the limits above.
- **Relit:** after the grace, touching fire ends it at once. It then stands still for `burnout_relight_warning_seconds` (0.75), its core glowing up and a ring on the ground showing how far the flare will reach: `burnout_relight_radius` (3) beyond the edge of its body, at every size. The flare knocks back everyone inside for `burnout_relight_damage` (4).
- **Doused:** standing in water or rain, or a splash water bottle, adds `burnout_douse_seconds` (2), at most `burnout_douse_limit` (2) times. While it is wet, fire can't relight it.
- It can't light its fuse while cold. Fire never harms it, in or out of the state.
