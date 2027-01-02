# Slop Mob Affixes

With Slop Combat, [warned attacks](../combat/bosses.md) can knock a player down.
After one follow-up, the boss changes targets or waits for them to stand.

Hostile mobs can spawn with prefixes and suffixes that change how they fight, such as "Swift Molten
Zombie of Blinking". The rarest are minibosses with their own titles, attacks and rewards.

For Fabric on Minecraft 1.21.1. Only the server needs it, so players can join without installing
anything. It also works in single player. You need Fabric API. The mod includes the required Slop Core 0.76.0.

With Slop Core 0.51.0 a [swarm](../events/README.md#swarms-for-pack-makers) can
request a `slop_mob_affixes:netherite` leader. Eligible creatures get Netherite rank
and the Titanic and Shieldbreaker keywords where enabled and applicable. These
count as summons, including when an event rebuilds them after a restart.
Event creatures skip the normal random roll so returning to the field cannot
give them new powers or create another miniboss.

Players who install this mod and [GeckoLib](https://modrinth.com/mod/geckolib) 4.9.6 or newer (4.x)
see custom models and animations for the seven titled minibosses, and for creepers, zombies,
skeletons, spiders, endermen, witches and evokers from Leather to Diamond. Everyone else sees the
normal mob, with the same attacks and sounds; particle shapes have fewer dots for them.

With those models, Netherite and Nether Star bosses flash red about half as strongly when hit.
Other mobs keep the usual flash.

If you want the vanilla models from Leather to Diamond, set `tier_looks` to `false` in
`config/slop_mob_affixes_client.json` and restart the game. A file from an older version still says
`false`: set it to `true` to see them. How they are made is in [art/TIERS.md](art/TIERS.md). In the
same file,
`glow_distance` (default 32) and `detail_distance` (default 16) set how many blocks away their glow
and small details are still drawn. Beyond `look_distance` (default 48) mobs from Leather to Diamond
look like vanilla ones, except during an ability. Bigger mobs keep all three up to further away.
`camera_shake` (default on) shakes your view with the steps of a large boss within 12 blocks.

## Tiers

With [Combat](../combat/README.md#knockdown), Leather through Diamond build
more stagger with each rank and take more points to knock down. A mob held
by an ability or another creature stays in that hold. Minibosses never fall.

| Name color | Tier | Chance | Keywords |
| --- | --- | --- | --- |
| Green | Leather | 16% | 1 |
| Yellow | Gold | 8% | 2 |
| Gray | Iron | 3% | 3 |
| Aqua | Diamond | 0.9% | 4 |
| Dark red | Netherite (miniboss) | 0.09% | 2 miniboss and up to 2 normal |
| Light purple | Nether Star (miniboss) | 0.01% | 2 miniboss and 3 normal |

The other 72% or so are ordinary vanilla mobs. These are the base chances.

With [Slop Biomes](../biomes/README.md#life), a biome can multiply the chance of any tier for
all eligible mobs and again for a family, by exact entity id. The factors multiply together.
The total stops at 100% with the same proportions between tiers. A factor of zero leaves the mob
ordinary. This applies on the first roll where the mob appears. Moving, loading a save, explicitly
giving a tier, and rolling for summoned or split mobs ignore the land.

Diamond and Netherite unlock when a player first enters the Nether, and Nether Star when the Ender
Dragon has been killed. Until then a higher roll becomes the highest unlocked tier. A miniboss that
rolls too close to world spawn, or to where another one recently appeared, becomes Diamond.

With [Slop Fortune](../fortune/README.md), natural mobs are stronger where players are better equipped. It
multiplies these chances, so your own settings keep their proportions.
With [Slop Occupations](../occupations/README.md#where-they-are), mobs that can draw a trade get
equal chances of a trade and a tier in the wild, up to half each. Structures can keep more trades, up to half. In the wild, in structures and among patrol
followers, evokers take the tiered spots of pillagers and vindicators. These evokers keep the tier
rewards and drop no Totem of Undying. Other evokers drop theirs as usual. Piglins keep their own tiers.

Every keyword is listed in [SPEC.md](SPEC.md).

From Leather to Diamond, the seven mobs with a titled miniboss are called by their form, such as
"Swift Rustbound Corpse of Blinking" for an Iron zombie. A name tag still wins. The forms are listed
in [SPEC.md](SPEC.md).

Watch a zombie raise its arm. Its ordinary blow lands after 0.4 s at Leather, 0.5 s at Gold,
0.6 s at Iron and 0.55 s at Diamond or higher. Get out of reach or behind cover before then
to avoid the hit and its keywords. The two titled zombie bosses use their own cleave instead.

## Whom they fight

A mob with a tier turns to whoever did it the most damage in the last 10 seconds. Arrows, potions,
thorns, fire and pets count for their player. Another player takes over with 1.3 times the damage of
its present target, and at least 10% of the mob's health (3% for a boss). It then stays for 4 s
(a boss 6 s), and never changes in the middle of a move, a creeper's fuse or a drawn bow.

It also moves on when its target dies, leaves, turns invisible, gets out of range, or can't be
reached or seen for 8 s. A boss that turns to someone new makes a sound and draws a line of
particles to them, and they hear a low tone. Mobs without a tier stay vanilla.

A boss doesn't aim everything at that one player. In a group, some of its moves go to the one
farthest away, to another one, or to where the most stand together, or are split between up to
three. It turns to them before the warning starts, and someone picked that way hears a short chime.
Iron and Diamond mobs aim a ranged ability at another player one time in four. Alone, nothing of
this happens. Each boss move's `<move>_picks` in the config sets it: `main`, `farthest`, `other`,
`cluster`, `marked` or `all`.

## Fighting a boss together

Every fight can be won alone, and none needs a second player. In a group:

- The boss bar is shown to everyone in the fight, however far away, and to anyone near.
- A cocoon takes more damage to tear, the skeleton's crown more to crack and the witch loses a
  curse less often: 50% more for each further player, counted as the weak state starts.
- The Crimson Pontiff and Sleeping God call one more follower for each further player.
- The burnt-out creeper crawls to the fire with the fewest players by it.
- While its gravestone is down, the zombie boss whirls every 4 s on whoever has been hitting its
  back.
- The skeleton's skull leaps out when players surround it, or slips back to its bones where there is
  no room to leap, and his guards split up between those closing in.
- The witch's curses of everyone count into one opening, up to a limit. Milk clears only your own.
- A boss's curses, darkness and other harmful effects end when you die, leave the server or change
  dimension. They never pass to someone else.
- When everyone in the fight has died or left for 30 s, the boss calms down: what it called goes,
  it heals 5% of its health a second and counts its moves from the start.

On a boss nobody's blow blocks another's. Each player has the half second after a hit for
themselves, and a player's weapons, shots and pets share it. Ordinary mobs have one pause for all, as
in the game.

A boss's health counts for more for each further player, up to four of them:
`health_percent_per_extra_player` (50) percent, or `combat_health_percent_per_extra_player` (50) with Slop Combat installed. It never shrinks during a
fight, and 0 switches it off.

A boss drops one set of rewards and its trophy, for whoever takes them. Everyone who hurt it or was hurt
by it also gets a loot bag of their own, to open with a right-click. What is in it is luck and doesn't
depend on the damage. The dead get theirs after respawning, and whoever left when they come back. The
bags are the loot tables `slop_mob_affixes:bags/netherite` and `bags/nether_star`, with their weapon in
`data/slop_mob_affixes/slop_loot_bag/`; a data pack can replace both. What one player alone gets on average:

| | Before | The boss drops | In the bag | Now |
| --- | --- | --- | --- | --- |
| Netherite: scrap | 2 | 1 | 1.1 | 2.1 |
| Netherite: enchanted book | 1 | 0.5 | 0.5 | 1 |
| Netherite: weapon | 1 | 0.4 | 0.6 | 1 |
| Netherite: golden apple | 0 | 0 | 0.1 | 0.1 |
| Nether Star: netherite, in ingots | 1 | 0.5 | 0.55 | 1.05 |
| Nether Star: upgrade template | 1 | 0.5 | 0.5 | 1 |
| Nether Star: enchanted golden apple | 1 | 0.8 | 0.2 | 1 |
| Nether Star: weapon | 1 | 0.4 | 0.6 | 1 |

## Titled minibosses

Each one is a different fight. They use one move at a time, show it before it lands, and get more
dangerous below 35% health. The first name is the Netherite one and the second the Nether Star one.
Commands and the config call them `walking_cataclysm`, `gravelord`, `bone_sovereign`,
`silk_tyrant`, `void_herald`, `hexmother` and `archsummoner`.

| Miniboss | What makes it different | How to beat it |
| --- | --- | --- |
| Bloodfire Behemoth, World-Ender (creeper) | A huge blast it survives, and burning ground that takes away your room. Its moves burn up its fire, and then it goes cold, its fire close by going out, and crawls to any flame to relight, though for the first 3 s none will take | Get clear of the blast, then keep it from the fire that is left for 8 seconds: put fires out, lead it away, douse it with water, and hit it for 75% more damage |
| Charnel Titan, Grave of Nations (zombie) | Raises zombies that leave open graves, and raises them again from there. The gravestone blocks most damage from behind. Now and then it tears off: he only cleaves, and then walks back to lift it again | Stand on a grave for a second to seal it, and fight from the front. While the stone is down, hit his bare back for triple damage, also while he lifts it |
| Crimson Matriarch, Thousandfold Maw (spider) | Hunts whoever is caught in silk, for 60% more damage. Wraps herself in a cocoon to heal | Stay out of webs, drink milk against the slowness, and jump over the lash. Tear the cocoon open before she heals: fire stops the healing |
| Rift Colossus, Star-Eater (enderman) | Attacks from behind, punishes looking at it, and pulls you into a collapsing rift | Turn around when it vanishes, look away from the gaze, and lead its slow orbs into a wall or block them with a shield. When its eye seals shut it hunts by sound: hit it, then sneak aside |
| Crimson Pontiff, Sleeping God (evoker) | Patterns of fangs, pages and turning beams, behind a ward that lasts while its followers live. Then the grimoire chains him to his knees and throws his followers back, and they walk to him to be sacrificed (Blood Price) | Stand in the gaps, walk with the beams, and kill the followers first. While he kneels, split between hitting him and stopping the walkers |
| Blight Matron, Mother of Plagues (witch) | Her curses pile up. Each makes her hits stronger and heals her, up to a tenth of her health in all. When her lantern goes out they all fly back to her, and each one makes her easier to hurt while she flees | Drink milk, and break her line of sight to end the lantern's tether. Carry curses into the Reckoning for a bigger opening, then chase her |
| Marrow King, Ossuary Leviathan (skeleton) | A sniper. Projectiles can't harm it while its guards live. After a few attacks he falls apart and only his skull is left, which flees | Use walls against the Soul Lance, a roof against the arrow rain, and kill the guards or get close. Chase the skull down: hurt it enough and he is slow to get up |

Watch the Marrow King's bow. He sights along it for a single shot and tips it up for arrow
rain. The Ossuary Leviathan braces one hand for a single shot and dives before arrow rain
or a call to its guards. When either boss falls apart, look for the moving skull. A cracked
crown takes two tries to lift the bones before they come together. On the final blow the
jaw comes away and the bones stay on the ground for over a second.

Watch the creeper's shoulders at close range. The Behemoth sinks low and draws its head
back between its shoulders. World-Ender rears up on its hind legs. Step sideways
before the Behemoth lunges or World-Ender brings both forefeet down.
The warning lasts at least 0.9 s for the Behemoth and 1.1 s for World-Ender.
A longer `headbutt_windup_seconds` in `keywords.walking_cataclysm.values` still applies.

Only the headbutt hits harder. At the defaults on Normal, one hit costs a player
in full Protection IV netherite about 7.07 health from the Behemoth and 18.28
from World-Ender. Plain iron won't save a player at 20 health from either hit.
The longer gaps between blows keep the old damage per second against that netherite
set. To adjust it, `headbutt_damage` still multiplies both bosses' melee damage
for this move. The same settings group has `headbutt_netherite_multiplier` and
`headbutt_nether_star_multiplier` for the two individual bosses.

After the roar, wait out **two more pulses** after each blast. When the back goes dark,
attack while it crawls. If the chest starts glowing again, get outside the ring.

With Slop Combat installed, each of them also has a stagger bar under its boss bar. Heavy attacks
and perfect blocks fill it, and a full bar brings its weak state sooner: after the move it is making,
and no sooner than 25 seconds after its last weak state. The creeper uses its great blast next, and
goes cold after it. Attacks count as before, and whichever comes first starts the state. The bar
is 150 points in Netherite and 250 in Nether Star (`stagger_bar` in `tiers`) for one player, and
Slop Combat makes it larger for a group. Without Slop Combat fights are unchanged, and players still
need no mod.

The Charnel Titan plants one hand and swings the other. The Grave of Nations rears up from
the tail and dives. Watch the wind-up, then step aside when the boss stops turning. Both take
1.1 s to cleave, or 0.8 s when enraged. Without the stone they take 0.9 s or 0.65 s. When the
chains snap, leave the ring before the stone lands at 1.25 s, then circle round to the bare back.
These are the defaults under `keywords.gravelord.values`. Each cleave hits harder to keep
the same damage per second through full Protection IV Netherite on Normal if every swing
lands. A single ordinary cleave from the Titan then takes about 3.10 hearts, and one from the
Grave about 7.05. Either can kill a player in plain iron at full health.

`cleave_damage` multiplies all four kinds of cleave. On top of it each kind has a multiplier
per tier, such as `cleave_netherite_multiplier` or `unburdened_enraged_cleave_nether_star_multiplier`.

Bosses are meant to take a while: about 2 to 3 minutes in Netherite and 4 to 6 in Nether Star for a
lone player in full Netherite gear. Slop Combat makes a player's swings stronger, so while it is
installed each health point of a boss counts for more against them: `tiers.netherite.combat_health_percent`
(55) and `tiers.nether_star.combat_health_percent` (55) percent more. It takes less damage for it, as
health can't pass 1024. What no swing dealt does its full damage: all projectiles, and whatever a mod
or data pack adds to the damage type tag `slop_core:without_swing`, such as a spell.
The Charnel Titan's weak state is shorter then too
(`combat_vulnerable_seconds` and `combat_unburdened_max_seconds` of `gravelord`), because staggering
starts it more often.

To make bosses easier, lower `tiers.netherite.health` and `tiers.nether_star.health` (900 each, 300
and 600 before), the two `combat_health_percent` values, and
`keywords.hexmother.values.curse_heal_cap_percent` (10), which is what the witch can heal back.

## Commands

| Command | Who | What it does |
| --- | --- | --- |
| `/affix spawn <entity> <keywords...>` | Operators | Spawns a mob. Add a tier name to set the tier, or give only a tier to roll keywords. |
| `/affix move <mob> <move> [target]` | Operators | Makes a titled miniboss use one of its moves. Tab completes the names. |
| `/affix inspect` | Operators | Shows the tier, keywords, target and damage list of the mob you are looking at |
| `/affix reload` | Operators | Reads the config again |
| `/affix log` | Everyone | The last 10 minibosses that players killed |

For example: `/affix spawn zombie ancient gravelord swift`

## Spawn eggs

The creative tab "Mob Affixes" has an egg for each of the seven mobs with their own looks, at every
tier from Leather to Nether Star. An egg gives what `/affix spawn <mob> <tier>` gives: that tier,
with keywords rolled as usual.

- The tab, the eggs' colors and their tier marks need the mod in your game. The eggs are vanilla
  spawn eggs with extra data, so that players without the mod can still join: they see an ordinary
  egg with its name and tooltip.
- The middle button on a tiered mob picks its egg (with the mod in your game).
- No room, no mob, and you keep the egg. A Netherite or Nether Star egg makes its room by breaking
  blocks, as those minibosses do when they appear.
- A mob spawner and a dispenser don't take Netherite or Nether Star eggs. A spawner given a lower
  one spawns that mob with rolled tiers, as usual.
- There is no way to get one in survival.

The height in the tooltip is that of the hitbox in your own config.

## Config

`config/slop_mob_affixes.json` is created on the first start. [sample-config.json](sample-config.json)
shows every setting with its default. If the file has a mistake, the last good values stay in use and
the server log says what is wrong. Changed health, damage and armor apply to mobs that spawn
afterwards.

- `enabled`: set to `false` to stop new mobs from getting keywords.
- `excluded_entities`, `excluded_mods`: mobs that never get any.
- `unlocks`, `minibosses`: when and where the high tiers may appear. `minibosses.group` sets
  [group fights](#fighting-a-boss-together): `health_percent_per_extra_player`,
  `combat_health_percent_per_extra_player`, `max_extra_players`, `threshold_percent_per_extra_player`,
  `calm_seconds` (0 never calms), `calm_range` and `calm_heal_percent_per_second`.
- `farm_limit`: [what stops farms](#farms).
- `tiers`, `rewards`, `keywords`: all balance numbers. A reward's `chance` from 0 to 1 says how often
  it drops. Each keyword can be turned off or made rarer
  with `weight`. Effect levels are as shown in the game, so 1 is level I. A reward is an item, or a
  [weapon](#weapon-rewards).
- `max_blast_damage`: the most a boosted blast can do before armor.
- `aggro`: whom mobs fight. `enabled`, `memory_seconds`, `switch_ratio`, `min_damage_percent`,
  `boss_min_damage_percent`, `hold_seconds`, `boss_hold_seconds`, `unreachable_seconds` and
  `fight_seconds`, how long a player who hurt a mob or was hurt by it counts as in the fight.
- `cosmetics`: tier particles, trophies and `form_names`.

A config from an older version is copied to `slop_mob_affixes.json.old` when it is first read
(`.old.2` if that name is taken). A file from before the tier ladder then gets the new `tiers` and
`rewards`, and keeps everything else. A later one keeps its `rewards` too, and only gets the weapon
entries added to them. A tier with an empty or missing reward list stays without.
In a file from before version 13, boss rewards that were never changed move to the smaller ones that go
with the bags, and `reward_min_damage_percent` goes. In one from before version 14, the health for further
players gets the new number if it was still off, and the damage for weak states if it was still 60.

## Farms

With [Slop Factions](../factions/README.md) enabled, fights between enemy sides also need enough damage from players together for loot, tier rewards and experience. Ordinary tiers join by type. Minibosses and mobs named by players stay out.

The rewards of ordinary mobs run dry at a mob farm. What counts is how many hostile mobs one player has killed
lately at one spot, with or without a tier:

- Within 32 blocks and 10 minutes, the first 40 kills earn a tier's rewards as usual.
- Over the next 40 the chance falls a little with each kill, and from the 81st on there is nothing.
- It comes back by itself: as kills get older than 10 minutes, or 32 blocks further on. Nothing is saved, so a
  restart forgets it too. Nobody is told.

Only the rewards in the table below and `rewards` in the config are limited: items, books and weapons of Leather to
Diamond. Experience, what the game itself drops and weapons carried by the mob stay. Bosses always drop theirs,
and so do mobs of [Slop Events](../events/README.md) swarms and those that came with a structure, such as the
inhabitants of a [Slop POI](../poi/README.md) place. Mobs from spawners, raids and the dark are all limited.

`farm_limit` in the config changes it: `enabled`, `radius`, `minutes`, `free_kills`, `fading_kills`, and
`exempt_spawns`, the ways of spawning that are never limited, by the game's names (`triggered` is how swarms
count).

## Weapon rewards

With Slop Weapons installed, high tiers also drop a weapon, on top of their other rewards. Without
it these entries do nothing.

| Tier | Weapon | Its [gear score](../../core/README.md#the-gear-score) |
| --- | --- | --- |
| Iron | 4% | 85 to 130 |
| Diamond | 15% | 115 to 165 |
| Netherite | 40%, and 60% in each player's bag | 145 to 210 |
| Nether Star | 40%, and 60% in each player's bag | 170 to 265 |

A weapon drops under the same rules as the other rewards: a player must have had a hand in the kill,
called and split mobs give none, and `doMobLoot` must be on. In the config such a reward looks like
this:

```json
{ "weapon": { "score": [170, 265], "type": "any" }, "chance": 0.4 }
```

`score` is how good it is from the least to the most, where 100 is crafted iron and 133 crafted
netherite, and `type` is a weapon type such as
`slop_weapons:hammer`, or `any`. A [unique recipe](../../docs/uniques.md) can take the weapon’s place by
naming `slop_mob_affixes:<tier>/<keyword>`. Gravemaker takes 25% of a Netherite
Gravelord’s weapons and 62.5% at Nether Star, or 10% and 25% of kills.
It never appears in a bag. Version 18 removes the old default `named` entries.
A customized entry still takes precedence. Without a matching recipe or a mod
to make it, the boss still asks for the ordinary weapon.

## Good to know

- Every move has its own settings, named `<move>_<setting>`, such as `fissure_damage`. Netherite
  minibosses do twice the damage shown there, and Nether Star ones three times.
- The witch boss's curses show up as the Bad Luck effect.
- Players' games only know a mob's height and vanilla width grown with it. Where a boss is wider,
  invisible interaction entities around it take the hits and clicks. F3+B shows both boxes, and the
  boss's name doesn't show when the crosshair is on the wider part.
- A Netherite or Nether Star miniboss without room where it spawns breaks open what it needs, in
  caves and mansions too. It drops nothing, keeps the floor, and never breaks blocks with contents
  or a block entity, unbreakable blocks, anything as blast-resistant as obsidian, or blocks in the
  `slop_mob_affixes:boss_spawn_proof` tag. To stop it, turn `mobGriefing` off or set
  `sizes.break_blocks_to_spawn` to false. It then looks for room up to 24 blocks away, and is a
  Diamond mob if there is none. With breaking off, only about two in three to four in five
  Nether Star spiders, creepers and skeletons on the surface find room. `sizes.blast_resistance_limit` sets how much it may break through, and
  `sizes.loose_blocks_per_spawn` how many torches, vines and the like may go with it.
- Open graves are forgotten when the server restarts.
- Minibosses despawn like other monsters when no player is near.
- An Unstable creeper blows up before its flashing looks finished, because the player's game doesn't
  know about the shorter fuse.

## Hit reactions

With Slop Combat a hit bends a mob's model. In our own models it moves the bones that the core's
`MobRecoil` knows by name: `head`, `top`, `torso`, `chest`, `abdomen`, `hips` and the arms.
Minibosses keep their stagger.
