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
| Netherite | 900 HP | 30 | 16 / 8 | x2 starting multiplier |
| Nether Star | 900 HP | 50 | 24 / 14 | x3 starting multiplier |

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
| Silk Tyrant | Does x1.6 damage to those in webs or slowed by silk, and prefers them. Heals in a cocoon that can be torn open | Slash, Web and Pounce, Silk Spit, Silk Lash, Ambush |
| Void Herald | Punishes facing the wrong way | Swipe, Behind the Veil, Void Pull into a collapsing rift, Void Gaze, Rift Orbs (the only homing projectiles) |
| Hexmother | Up to 5 curses per player raise her damage and heal her; milk clears them | Potion Bolt, Triple Hex, Smoke Step, Lantern Ray, Crow Swarm |
| Archsummoner | A ward while its followers live | Fang Line, Dark Congregation, Iron Halo, Crimson Verdict (two turning beams), Grimoire Pages, Blood Sigil |

Every one also has an enrage roar.

- The Archsummoner's ward is Resistance II, not I. At 20% there was little reason to go for the followers.
- A test uses every damaging move of a Nether Star miniboss, calm and enraged, on a player in full Protection IV netherite. No single use may take all 20 health. Moves that only call others, and Grasping Dead, are left out of it.

### Whom each move picks

The main target is the one `Aggro` chooses. Each move's `<move>_picks` says whom it goes to:

| Choice | Meaning |
| --- | --- |
| `main` | The main target |
| `farthest` | The player farthest away that the move reaches |
| `other` | A random player in the fight who isn't the main target |
| `cluster` | Where the most players are caught |
| `marked` | Someone the boss has marked: cursed, in silk, looking at it |
| `all` | Every player the move reaches. A move that splits shares itself between them; another takes the main one |

Only players in the fight that the boss sees and the move reaches are picked. If none fits, it is the
main target. The one picked as `farthest` or `other` isn't the next one so picked while another
could be. The choice stays until the move is over. When it isn't the main target, the boss turns to
them first, at the same speed as during a warning, the warning starts only then, and they hear a
short chime. A weak state picks for itself.

| Miniboss | `main` | Others |
| --- | --- | --- |
| Creeper | Headbutt, Magma Breath | Cinder Lunge `farthest`. Ember Spit `all`: a gob at each of up to 3. Fissure `cluster`, and its forks go toward others |
| Zombie | Cleave | Chain Drag `farthest`. Raise Dead `all`: the raised ones are spread. Grasping Dead takes every open grave, as ever |
| Skeleton | Bone Prison | Aimed Arrow `other`. Soul Lance `farthest`. Arrow Rain `cluster`. Royal Guard `all`: each guard takes another |
| Spider | Slash | Everything but Silk Spit takes someone in silk first. Silk Spit `other`. Web and Pounce, Ambush `farthest`. Silk Lash `marked` |
| Enderman | Swipe | Behind the Veil `other`. Void Gaze, Void Pull `all` (they already catch everyone). Rift Orbs `all`: in turn, up to 3 |
| Witch | Potion Bolt | Triple Hex `all`: a circle each, up to 3. Lantern Ray `marked`, the most curses. Crow Swarm `other`. Smoke Step goes away from the nearest |
| Evoker | Fang Line | Grimoire Pages `all`: the fan is split. Blood Sigil `other`: drawn around them. Crimson Verdict `cluster`. Dark Congregation `all`: the followers are spread |

An Iron or Diamond ability with a range is aimed at another player one time in four
(`<ability>_other_chance`). Ash Step is a step away, so it stays with the mob's target.

### Group fights

Every mechanic works with one player and with five, and none needs a second. A player is in a boss's
fight once they have hurt it or it has hurt them, until it calms. They are *there* while alive, in
survival, in its dimension and within `calm_range` (64). The *extra players* are those there who have
hurt it, beyond the first, at most `max_extra_players` (4). Alone everything is as before, except
that a boss now calms down. The settings are in `minibosses.group`; `behavior/Fight` keeps the
record, saved with the boss.

- **Damage thresholds** grow by `threshold_percent_per_extra_player` (60) for each extra player:
  tearing the cocoon, cracking the crown and the health that knocks a curse off the reckoning witch.
  Counted as the state starts.
- **Burnt Out:** of the fires it can reach it takes the one with the fewest players within
  `burnout_guard_radius` (4), then the nearest.
- **Unburdened:** every `unburdened_turn_seconds` (4) he turns to whoever, other than his target,
  struck his back most since the last turn, until the next one. Anyone seals graves.
- **Unstrung:** a surrounded skull that finds nowhere to leap slips back to the heap, unless players
  wait there too. With several players within 12 blocks his guards split up between them.
- **Blood Price:** Dark Congregation calls `dark_congregation_per_extra_player` (1) more follower
  for each extra player, vindicators and vexes in turn, and its limit grows as much.
- **The Reckoning** counts everyone's curses together, up to `reckoning_max_multiplier`.
- **Sightless** already goes to the loudest.
- A boss's harmful effects end when their player dies, leaves or changes dimension.
- The boss bar is shown to everyone in the fight who is there, and to anyone within its range.
- **Calm:** `calm_seconds` (30) after the last one in the fight is gone, and with no target near, the
  boss ends its move and weak state, what it called vanishes, it heals
  `calm_heal_percent_per_second` (5) and its moves (or heat) are counted from the start. Time spent
  unloaded counts. The limits on cocoon and sacrifice healing for its whole life stay.
- **Hits:** each player has the pause after a hit for themselves (the core's `HitPauses`), so nobody's
  blow blocks another's. Ordinary mobs keep the game's one pause.
- **Health:** `health_percent_per_extra_player` (100), or with Slop Combat installed
  `combat_health_percent_per_extra_player` (100) instead, divides the damage it takes, after armor,
  by 1 + that share for each extra player. It only grows during a fight and keeps the share of
  health. Heals of a fixed number of health are divided the same.
- **Off until the owner agrees:** `reward_min_damage_percent` (0, suggested 10) gives each
  player who did that share of the damage a set of rewards of their own.

### Vulnerability states

After 5 special moves (4 when enraged, `vulnerable_after_moves`) a miniboss that has one enters its own weak state, at least 25 s after its last. It lasts 7 s, uses no special moves and takes x1.75 damage, without its own gravestone or ward. A bell, a pale gold ring around it and a white boss bar begin it, and a second bell comes half a second before it ends. Basic attacks, the roar and moves cut short don't count, and a roar that comes due waits. `/affix move <mob> vulnerable` starts it. The zombie boss needs only 3, and also 3 when enraged.

With Slop Combat, a full stagger bar (`stagger_bar` of the tier, 150 and 250) makes the state due as well. The running move finishes, the 25 s still count, the move count goes on, and whichever comes first starts the state, after which both start over. For the creeper the Cataclysm is its next move, though it is still resting. Nothing fills the bar during a weak state or while the boss can't be hurt. Every state fires the core's `WeakStates.STARTED` and `ENDED` once.

`behavior/Exposure` is the engine. Each miniboss gets its own state, which may change any of the numbers above.

#### Burnt Out (creeper)

The creeper doesn't count moves like the others. Each special move spends 1 of its `heat` (5), and its glow dims with it. The Cataclysm spends all of it, so the state follows every blast, after the pulses when enraged. The 25 s gap between states doesn't apply.

- For 7 s its core is dark and it takes x1.5 damage. It crawls, at `burnout_crawl_speed` (0.6), to the nearest fire it can walk to within `burnout_search_range` (16, and never past `burnout_search_max_range`, 24), looking every `burnout_search_seconds` (0.5; at Nether Star every `burnout_nether_star_search_seconds`, 1): fire, a lit campfire, lava, magma, its own ember pools, the ground Lunge and Fissure leave burning, or a burning mob or player. That ground shows flames for `smoulder_seconds` (8) and harms nobody. Without one it crawls at its target, or at the nearest player.
- **Snuffed:** as it goes cold, its own pools and burning ground within `burnt_out_snuff_radius` (5) of it, at most `burnt_out_snuff_max_radius` (8) however large it is, go out in grey smoke. Those farther off stay, and so does any other fire.
- **Grace:** for the first `burnt_out_grace_seconds` (3) nothing relights it, whatever the fire, so there is always an opening. It may crawl to fire in that time. After it every fire counts, burning players included. Its own pools and ground that land or burn that close to where it went cold during the grace go out too.
- **Size:** the snuff radius, search range and touching reach grow with the boss: the numbers here are for a creeper 1.15 times its normal size, so they are about 1.9 times as far at Netherite and 3 times at Nether Star, up to the limits above.
- **Relit:** after the grace, touching fire ends it at once. It then stands still for `burnout_relight_warning_seconds` (1.25), its core glowing up and a ring on the ground showing how far the flare will reach: `burnout_relight_radius` (3) beyond the edge of its body, at every size. The flare knocks back everyone inside for `burnout_relight_damage` (4).
- **Doused:** standing in water or rain, or a splash water bottle, adds `burnout_douse_seconds` (2), at most `burnout_douse_limit` (2) times. While it is wet, fire can't relight it.
- It can't light its fuse while cold. Fire never harms it, in or out of the state.

#### Blood Price (the Crimson Pontiff and the Sleeping God)

The chains of the grimoire pull him to his knees inside a ring of dark red light. It lasts at most 9 s (`vulnerable_seconds`), he is held in place, takes x1.5 damage (`vulnerable_damage_multiplier`) and has no ward, even while followers live.

- When the chains snap, their jerk throws every follower outward to 8 blocks from him (`price_throw_blocks`), so that each has a way to walk back and can be chosen. A wall or a drop deeper than 3 blocks stops the throw short.
- The followers he called within 24 blocks (`price_call_range`) then stop fighting and walk to him (`price_walk_speed` 0.8), vexes too. Red threads lead from each to him and turn bright close to the ring. They can be hurt, knocked back and killed.
- From 2.5 s on (`price_first_seconds`) the book takes those inside the ring (`price_ring_radius` 2.5), at most one a second (`price_gap_seconds`), so that a flock can't end the state at once. A sacrificed follower drops nothing.
- Each one heals him by 2% of his maximum health (`price_heal_percent`) and shortens the state by 1.5 s (`price_shorten_seconds`), though never to under half a second. All sacrifices together heal at most 12% (`price_heal_cap_percent`) for as long as he lives, also after a restart.
- While no follower is left in range, the book takes 0.5% of his maximum health a second (`price_own_blood_percent`). This stops at 1 health.
- When it ends, the followers that are left fight again.

**Cocoon (spider).** She hunts all fight, and that costs her. All numbers are `cocoon_*` settings, apart from `vulnerable_seconds` (6) and `vulnerable_damage_multiplier` (2).

- **Spinning, 1.5 s.** She backs away up to 4 blocks from the nearest player, never over a drop, and wraps herself in silk. Normal damage.
- **Cocoon, 6 s.** She stays put, takes x2 damage and heals 1.5% of her maximum health each second, with a pulse of light. A hit stops the healing for 1 s. While burning she doesn't heal, and hits count double toward tearing it.
- **Torn open** by damage adding up to 4% of her maximum health, from everyone together: she lies on her back for 3 s, takes x1.75 and can't heal.
- **Left alone** it bursts: webs on up to 6 free spots within 4 blocks, which last 5 s, and she attacks at once.
- Her cocoons give back at most 15% of her maximum health in all, which is saved with her.

Without the mod it is a still spider inside a shell of web particles: silk winds up around her, a heartbeat sounds, each heal flares the shell and raises the boss bar, scraps and a rising pitch mark each hit, and stars circle her while she is down.

#### Charnel Titan: Unburdened

The chains of the gravestone creak more with each special move, then snap. After a 1 s warning the stone crashes down, and those within 2 blocks of him take 4 damage and are thrown back. It lies just behind him, or where he stands if a wall or a drop is in the way. Over a pit with no ground within 12 blocks it stays on him and the state ends.

- At most 14 s. He fights on with Cleave only, 25% faster.
- Aimed hits from the rear arc of 140 degrees do x2 instead of x0.3. All other hits are normal.
- After 8 s he walks back to the stone and heaves it up for 1.5 s, his back to whoever he fights. Every blow to his back adds 0.5 s. That ends the state.
- If he gets no nearer for 3 s, the chains drag the stone back and the state ends.

The stone is made of block displays, so players without the mod see it too. They are removed when the state ends, when he dies or unloads, and when found again after a crash. With several players, the one he faces can't reach his back but the others can; alone, you get behind him while he cleaves, walks or lifts. All numbers are `unburdened_*`, `vulnerable_seconds` and `vulnerable_damage_multiplier`. With Slop Combat installed he walks back after 5 s and the state lasts at most 11 s (`combat_vulnerable_seconds`, `combat_unburdened_max_seconds`), because staggering starts it more often. None of the numbers grows with the number of players (see Group fights for the turn).

**Void Herald: Sightless** (9 s). Its eye tears and seals shut with a scream. It can't teleport in any way, projectiles hit it, and its normal AI chooses nothing. It walks (`sightless_speed` 1.2) to the last noise it heard and sweeps there with Swipe, which winds up for 1.1 s instead of 0.5 (`sightless_swipe_windup`) and follows through as much slower. In this state its reach is a circle, 2.63 blocks from its middle to the victim's at today's size, so a sneaking player gets straight away from 1.2 blocks or more:

- Heard within 16 blocks (`sightless_loud_range`): sprinting, jumping, landing, swinging, taking damage, shooting, eating and drinking, and a projectile landing.
- Heard within 5 blocks (`sightless_quiet_range`): walking.
- Silent: sneaking and standing still. Jumping and landing are heard even from a sneaking player.
- Its own claws give no one away: not the pain, what lingers from it, or the flight and landing they throw a player into.
- Every hit it takes is a noise at the attacker's place, at any distance.

In a group the loudest wins (a hit, then running and fighting, then walking), and of equally loud ones the nearest. A hit always turns it. Otherwise it stays with a noise's maker for 1 s before another that is no louder can take over, so a friend can lure it away by running. The noise it follows shows as violet ripples. Damage doesn't turn it (`Aggro`) while it is blind. A second before the end it stops, turns to whoever did it the most damage lately, or else the nearest player, and opens its eye on them.

#### The Reckoning (Blight Matron, Mother of Plagues)

Her curses feed her: each heals her by `curse_heal_per_mark` (0.1) a second, and her lantern's tether
drinks from her victim. Together they give back at most `curse_heal_cap_percent` (10) of her maximum
health for as long as she lives, also after a restart. When the lantern goes out, every one of them comes home.

- **Seen coming:** her lantern burns lower with each special move. It is also a green flame by her right shoulder, about a block tall while full and a little shorter and narrower with each move, so it can be read from 12 blocks without the mod. It flickers and smokes when one move or none is left.
- **The start:** it goes out. Every curse on players within `reckoning_range` (24) tears loose and flies back to her as a green wisp from above their head, and they are cleansed. Drinking milk just before wastes the opening.
- **The opening:** for 7 s she takes x1.25 damage, plus `reckoning_per_curse` (0.15) for each curse that returned, up to `reckoning_max_multiplier` (2.5). The curses of all players add up and circle her head as green orbs, one for each, so the opening can be counted. With none it still happens, at x1.25. Nothing heals her meanwhile.
- **She only flees,** screaming: she runs from whoever is nearest, and every `reckoning_step_seconds` (2), the first after 1 s, she Smoke Steps away, at most `reckoning_step_range` (6) blocks, only to where she could stand and see from where she was. A cornered one stays. A step leaves no cloud, but a trail of smoke with a green head pointing where she went. After each one she stands panting for `reckoning_breath_seconds` (0.8), which is the moment to strike.
- **Rushing in isn't free:** each `reckoning_health_step` (5%) of her maximum health lost knocks a curse off her and makes her drop a potion (`reckoning_cloud_radius` 2.5, `reckoning_cloud_seconds` 3, `reckoning_cloud_damage` 2 a second), which starts to hurt a second after it breaks.
- **The end:** for the last `reckoning_relight_seconds` (1.5) she stands still and relights the lantern.
- What she threw before the state still lands, but curses nobody while it lasts. The curses are gone for good, also if she dies.
- Of two witch bosses, the first to reckon takes every curse there is.

#### Unstrung (skeleton)

His bones clatter into a heap in 1 s, and the boss itself becomes his crowned skull: 0.29 of his height (`unstrung_height`) and as wide as it looks. For 8 s it has no attacks and flees from the nearest player (or whatever he was fighting) in runs of 1.6 s at 0.42 speed with rests of 0.8 s, chattering and laughing, and never more than 14 blocks from the heap. It takes x2 damage, arrows work even while guards live, and the guards put themselves between it and its pursuer. It can't be knocked back. If two or more players have it surrounded it leaps out through the widest gap, at most every 3 s; one player alone never causes that.

The bones then fly to the skull and he stands up there in 1.5 s, taking normal damage. Damage doesn't turn him while he is a skull; on his feet again he goes for whoever hurt him most, or else the nearest player. His guards walk after the skull: one that is stuck far behind is only brought back once he has rebuilt. If the state has cost him 5% of his maximum health (`unstrung_crack_percent`), the crown cracks: standing up takes 4 s and he keeps taking x2. He never stands up inside a block: where there is no room for him, he breaks out as when he spawns, or where nothing may be broken moves to a place that fits. The skull is 1.3 blocks high at Netherite and 2 at Nether Star, and the distances of the chase are the same for both. A skull that is stuck, in lava or far off its leash turns up at the heap again.
