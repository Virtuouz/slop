# Slop Factions

Illagers and witches fight the monsters of the night. **Off by default** until playtested.
Set `enabled` to `true` in `config/slop_factions.json` and run `/slop reload`.

For Fabric on Minecraft 1.21.1. Only the server needs it. Requires Fabric API and includes Slop Core 0.76.0.
Works alone. With [Mob Affixes](../mob-affixes/README.md) use the version with Core 0.76.0
so that ordinary tiers join their side and a mob farm pays no bonus.

## A clash

Try summoning a vindicator and a zombie a few blocks apart at night in creative mode outside a village.
Keep watching or switch to survival and step into view. An idle mob looks for the nearest visible
enemy. It uses its usual attacks, gives up when it loses sight or range and tries to flee when badly hurt.
A visible player it can attack takes priority. Seeing a player in creative keeps the fight active.

Nobody joins because of a side during a raid or a piglin trade, or while a creeper's fuse burns.
Bosses, minibosses, endermen, named mobs and pets stay out. Ordinary tier titles still count as unnamed.
Around a village both sides keep their usual behavior.

## Squads

A patrol with a captain and three to eight others becomes a squad. The captain keeps the
usual destination. Idle followers more than three blocks away try to catch up. When choosing
an enemy a squad member first looks for whoever hurt a nearby companion in the last five
seconds. The same sight, range and player priority rules apply. Kill the leader to break the
squad. Survivors can still fight for their side and follow the game's patrol rules.

With [Slop Occupations](../occupations/README.md), untiered pillagers and vindicators
without a role gain one in these patrols and in new raid waves. Vindicators guard.
Pillagers can guard or shoot. Raids keep control of targets, movement and wave sizes.
Without Occupations, squad members rely on their ordinary gear and attacks.

### Camps and nighttime faction fights

Enable the built-in data pack **Slop Factions camps and clashes** when creating the world.
It supplies data to two other mods. Leave the pack off to keep the usual world
generation and event schedule. Turn on Factions too.

- With [Slop POI](../poi/README.md), new Overworld terrain can contain a timber camp
  with a gate and guard room. Its first visitors bring out one persistent squad.
  The POI engine reserves the floor through its boss slot system. No boss joins the squad.
  Try `/slop_poi place slop_factions:camp 1` on open ground in a test world.
- With [Slop Events](../events/README.md), enable its director for rare faction fights.
  On natural ground at night, away from homes, listen for a horn and watch for a flare.
  The director gives this small event weight 1 and a four-hour pause between draws.
  To try it, stand in a grassy plain at midnight and use
  `/slop_events start slop_factions:clash`. Leave mob spawning on.
  The start checks four spots 32 blocks away. If none fits, no squads appear.
  The event only starts the meeting. Both squads are ordinary mobs that can survive
  the event, despawn or die under the usual loot rule. There is no event reward.

### Operator commands

Permission level 2. Use a flat field outside a village in creative mode.

| Command | Result |
|---|---|
| `/slop_factions patrol slop_factions:illagers` | Send a squad back and forth between here and a point 18 blocks east |
| `/slop_factions clash` | On grass, call two squads six blocks east and west. Try at night |
| `/slop_factions strength` | Count living squad members by faction in this 512 by 512 block region |

Regions start at multiples of 512 in each dimension. Every member counts at the leader's
last recorded position. Death and despawn remove members. Unloading their chunks keeps
the count. The server saves squads in `data/slop_factions_squads.dat` per dimension.
No chunk is kept open and no battle is simulated for an empty region.

## Settings

| Setting | Default | Meaning |
|---|---|---|
| `enabled` | false | Turns on squads, fights and the loot rule |
| `search_ticks` | 20 | Ticks between searches, staggered by mob ID (5–100) |
| `range` | 16 | Sight range in blocks for a rival (2–32) |
| `player_range` | 48 | Both mobs need a living player within this many blocks (8–96) |
| `flee_percent` | 25 | Run at or below this percent of health (0–100) |
| `allow_in_villages` | false | Allow clashes within two sections of a claimed village point |
| `damage_seconds` | 10 | Count damage this far back (1–60) |
| `player_damage_percent` | 25 | Share all players together must deal (1–100) |

The loot rule applies only if the victim took a hit from an enemy faction in that window.
The sides at the time of the hit count, even if a mob gets a name or a pack changes later.
All health lost counts toward the total, including falls and ordinary mob attacks. Armor and
overkill don't count. Add up all players' damage, including pets and projectiles. If the group
meets the threshold, the player who contributed most gets loot credit. Otherwise there is no
loot, XP or sculk growth from the kill. Picked-up belongings still fall.

A skeleton shooting a creeper can still earn a disc. A charged creeper can still knock off a
zombie head. Neither pair are rivals. Golem kills follow the usual rules too.

Switching off releases a tracked rival on the mob's next server AI step. A new player target,
a raid or a burning fuse takes priority. The game can still make a mob retaliate on its own.

## Data packs

Add `data/<namespace>/slop_faction/<name>.json` and run `/reload`. For example, in `watch:road` put

```json
{
  "mobs": ["minecraft:stray", "#watch:road"],
  "occupations": ["watch:scout"],
  "friends": ["slop_factions:illagers"],
  "enemies": ["slop_factions:night"],
  "neutral": ["watch:river"]
}
```

An occupation wins over an exact type, which wins over a tag. Ties go to the first faction ID in
Minecraft's order. A tier skips occupations. Unknown types and missing mods are harmless.
Relations are directional. A side initiates against listed enemies only, never itself, a friend or
an explicitly neutral side. Unlisted sides are neutral. Normal self-defense still applies.
Mobs need their own attack goals. Piglins keep their brain-driven behavior.

To add mobs to an existing side, extend the entity type tag `slop_factions:illagers` or
`slop_factions:night`. Witches also belong to the illagers by exact type.

Standing is saved separately, a signed integer per faction on each player, zero when absent.
Nothing changes or uses it in play yet. Removing the jar leaves no custom blocks, items or mobs.

### Squad files

Put a file under `data/<namespace>/slop_squad/<name>.json`. See the
[illager patrol](src/main/resources/data/slop_factions/slop_squad/illagers.json)
and [night squad](src/main/resources/data/slop_factions/slop_squad/night.json).
Each has a `side`, a `leader` and 3–8 `followers`. Each slot needs a `mob` ID and
can request an `occupation`. Choose adult, single-block-wide mobs that belong
to the side both with and without the trade. A missing trade leaves the usual spawn
rules in place. A missing mob or wrong side prevents formation. Reload with
`/reload`. Existing squads keep their roster until a member dies, despawns or
changes side. Patrols from the game itself keep the mobs the game chose.

## Measuring ten squads

Run `./gradlew :mods:factions:runGameTest --rerun` and look for `MEASURED ten squads`.
Two standalone runs on the shared queue, each with one creative player, ten
four-member illager patrols, 60 ticks to warm up and 200 measured ticks.
Machine load was unknown. Times in milliseconds.

| Run | Server median / p95 | CPU median / p95 | Squad checks | Paths | Target searches | Squads per tick | Targets per tick |
|---|---|---|---|---|---|---|---|
| 1 | 2.964 / 9.304 | 2.709 / 4.784 | 402 | 178 | 402 | 0.293 | 0.895 |
| 2 | 3.716 / 8.520 | 3.510 / 5.186 | 402 | 179 | 402 | 0.396 | 0.146 |

The last two columns are mean times from Core Perf. Ordinary mob ticks and
movement outside these decisions are in the server times. The test checks
work counts and that all 40 stay together in squads, with no wall time limit.

## Server comparison

Run `./gradlew :mods:factions:runGameTest --rerun` and repeat with `-PwithoutFactions=true`.
Look for `MEASURED` in the log. The second run uses Fabric Loader to skip the mod entirely.

One pair of runs on a shared build queue, 50 zombies and 50 vindicators near one creative player,
60 ticks to warm up and 200 measured ticks. Both sides have extra health and weak blows to keep
all 100 alive. Only the second row includes chasing and fighting.

| Factions | Tick ms median / p95 | Server CPU ms median / p95 | Faction searches | All searches |
|---|---|---|---|---|
| Absent | 2.35 / 5.29 | 2.33 / 5.28 | 0 | 45,307 |
| Enabled | 4.65 / 9.38 | 4.61 / 8.90 | 100 | 44,346 |

The core measured 0.240 ms per tick in target decisions and 0.013 ms recording hits on average.
The searches returned 10,000 candidates in total. Vanilla attack goals and movement run outside
those counters. Machine load was unknown. The test checks work counts, not elapsed time.
The same enabled test during the full build measured 6.63 ms median and 18.56 ms p95 with 11 faction searches.
How many need to search also depends on how soon nearby mobs join in through normal retaliation.

In a separate night village with a claimed bed and a villager behind a wall, a vindicator and a
zombie could see each other. Neither targeted the other in 200 ticks. All three stayed at full
health with and without Factions.
