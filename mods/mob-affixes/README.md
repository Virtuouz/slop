# Slop Mob Affixes

Hostile mobs can spawn with prefixes and suffixes that change how they fight, such as "Swift Molten
Zombie of Blinking". The rarest are minibosses with their own titles, attacks and rewards.

For Fabric on Minecraft 1.21.1. Only the server needs it, so players can join without installing
anything. It also works in single player. Fabric API is required, and the Slop core is included.

Players who install this mod and [GeckoLib](https://modrinth.com/mod/geckolib) 4.9.6 or newer (4.x)
see custom miniboss models. Everyone else sees the normal mob, with the same warnings. So far the
Walking Cataclysm has one.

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

## Commands

| Command | Who | What it does |
| --- | --- | --- |
| `/affix spawn <entity> <keywords...>` | Operators | Spawns a mob. Add a tier name to set the tier, or give only a tier to roll keywords. |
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

- The Walking Cataclysm winds up before every attack: a headbutt up close, a leap at targets 5 to 12
  blocks away, and a blast it survives. Below 35% health, two smaller blasts follow the big one.
- Minibosses despawn like other monsters when no player is near.
- An Unstable creeper blows up before its flashing looks finished, because the player's game doesn't
  know about the shorter fuse.
