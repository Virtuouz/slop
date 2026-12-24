# Slop Mob Affixes

Hostile mobs can spawn with prefixes and suffixes that change how they fight, such as "Swift Molten
Zombie of Blinking". The rarest are minibosses with their own titles, attacks and rewards.

For Fabric on Minecraft 1.21.1. Only the server needs it, so players can join without installing
anything. It also works in single player. Fabric API is required, and the Slop core is included.

Players who install this mod and [GeckoLib](https://modrinth.com/mod/geckolib) 4.9.6 or newer (4.x)
see custom models and animations for the seven titled minibosses, and for every tier of those seven
mobs. Everyone else sees the normal mob, with the same attacks, particles and sounds. Tier models can
be turned off with `tier_looks` in `config/slop_mob_affixes_client.json`. How they are made is in
[art/TIERS.md](art/TIERS.md).

## Tiers

| Name color | Tier | Chance | Keywords |
| --- | --- | --- | --- |
| Green | Leather | 20% | 1 |
| Yellow | Gold | 8.5% | 2 |
| Gray | Iron | 1.4% | 3 |
| Aqua | Diamond | 0.1% | 4 |
| Dark red | Netherite (miniboss) | 0.045% | 2 miniboss and up to 2 normal |
| Light purple | Nether Star (miniboss) | 0.005% | 2 miniboss and 3 normal |

Diamond and Netherite unlock when a player first enters the Nether, and Nether Star when the Ender
Dragon has been killed. Until then a higher roll becomes the highest unlocked tier. A miniboss that
rolls too close to world spawn, or to where another one recently appeared, becomes Diamond.

Every keyword is listed in [SPEC.md](SPEC.md).

## Titled minibosses

Each one is a different fight. They use one move at a time, show it before it lands, and get more
dangerous below 35% health.

| Miniboss | What makes it different | How to beat it |
| --- | --- | --- |
| Walking Cataclysm (creeper) | A huge blast it survives, and burning ground that takes away your room | Get clear, then strike while it is burnt out: it takes 75% more damage for 3 seconds |
| Gravelord (zombie) | Raises zombies that leave open graves, and raises them again from there. The gravestone blocks most damage from behind | Stand on a grave for a second to seal it, and fight from the front |
| Bone Sovereign (skeleton) | A sniper. Projectiles can't harm it while its guards live | Use walls against the Soul Lance, a roof against the arrow rain, and kill the guards or get close |
| Silk Tyrant (spider) | Hunts whoever is caught in silk, for 60% more damage | Stay out of webs, drink milk against the slowness, and jump over the lash |
| Void Herald (enderman) | Attacks from behind, punishes looking at it, and pulls you into a collapsing rift | Turn around when it vanishes, look away from the gaze, and lead its slow orbs into a wall or block them with a shield |
| Hexmother (witch) | Her curses pile up. Each makes her hits stronger and heals her | Drink milk, and break her line of sight to end the lantern's tether |
| Archsummoner (evoker) | Patterns of fangs, pages and turning beams, behind a ward that lasts while its followers live | Stand in the gaps, walk with the beams, and kill the followers first |

## Commands

| Command | Who | What it does |
| --- | --- | --- |
| `/affix spawn <entity> <keywords...>` | Operators | Spawns a mob. Add a tier name to set the tier, or give only a tier to roll keywords. |
| `/affix move <mob> <move> [target]` | Operators | Makes a titled miniboss use one of its moves. Tab completes the names. |
| `/affix inspect` | Operators | Shows the tier and keywords of the mob you are looking at |
| `/affix reload` | Operators | Reads the config again |
| `/affix log` | Everyone | The last 10 minibosses that players killed |

For example: `/affix spawn zombie ancient gravelord swift`

## Config

`config/slop_mob_affixes.json` is created on the first start. [sample-config.json](sample-config.json)
shows every setting with its default. If the file has a mistake, the last good values stay in use and
the server log says what is wrong. Changed health, damage and armor apply to mobs that spawn
afterwards.

- `enabled`: set to `false` to stop new mobs from getting keywords.
- `excluded_entities`, `excluded_mods`: mobs that never get any.
- `unlocks`, `minibosses`: when and where the high tiers may appear.
- `tiers`, `rewards`, `keywords`: all balance numbers. Each keyword can be turned off or made rarer
  with `weight`. Effect levels are as shown in the game, so 1 is level I.
- `max_blast_damage`: the most a boosted blast can do before armor.
- `cosmetics`: tier particles and trophies.

## Good to know

- Every move has its own settings, named `<move>_<setting>`, such as `fissure_damage`. Netherite
  minibosses do twice the damage shown there, and Nether Star ones three times.
- The Hexmother's curses show up as the Bad Luck effect.
- Open graves are forgotten when the server restarts.
- Minibosses despawn like other monsters when no player is near.
- An Unstable creeper blows up before its flashing looks finished, because the player's game doesn't
  know about the shorter fuse.
