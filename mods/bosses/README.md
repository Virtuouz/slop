# Slop Bosses

Five bosses of their own: Aveline, Morwenna, Celophane, Ondine and Frater 474. **In preparation:**
this is what they share. Their fights and most of their models are still to come, and nothing
summons them in a world yet but the command.

For Fabric on Minecraft 1.21.1. The server and every player need it, with Fabric API, and every
player needs [GeckoLib](https://modrinth.com/mod/geckolib) too. The server doesn't. A player
without the mod or GeckoLib is told what to install when joining. No other Slop mod is needed, and
the Slop core is included.

## Commands

For operators.

| Command | What it does |
| --- | --- |
| `/slop_bosses spawn <boss> [position]` | Summons one, facing you |
| `/slop_bosses weak` | Starts the weak state of the nearest boss |
| `/slop_bosses play <animation> [loop]` | Has its model play an animation; with `true`, over and over |
| `/slop_bosses look <name>` | Another of its looks, or `usual` |
| `/slop_bosses stage <number>` | Its model's stage |
| `/slop_bosses hide <bone>`, `show <bone>` | Stops or starts drawing a bone |
| `/slop_bosses prop <look>` | Puts a further model in its arena for half a minute |

The boss `placeholder` is a plain figure for trying these out.

## Black hole

A drawing of one, for fights to come: a black sphere, a thin ring round it and a turning disk whose
far side shows bent over the sphere. It pulls and hurts nobody, is not saved, and needs no shader.

| Command | What it does |
| --- | --- |
| `/slop_bosses hole open <position> [settings]` | Opens one, its disk turned towards you |
| `/slop_bosses hole close` | Lets all of them collapse |

Settings are written like `{radius:6.0f,speed:2.0f,hot:11591935,seconds:15}`: `radius` of the
sphere in blocks, `disk` (its reach in radii), `tilt` and `heading` of the disk in degrees, `speed`,
the colors `hot`, `mid` and `cool`, `dust` (how many streaks), `reach` (how far out they start),
`open_ticks`, `close_ticks`, and `seconds` until it collapses by itself. The glow at the end is
weaker with the game's "Hide Lightning Flashes".

For developers, in `hole`: `BlackHoles.open(level, at, HoleLook, ticks)` gives a `BlackHole` to
move or `collapse()`, and `HoleLook.aimedAt(viewer, lean, roll)` turns the disk for whoever should
see it from its side. A disk seen from straight below or above looks like a plain ring.

## A fight

- It arrives for 2.5 seconds, in which it can't be hurt.
- A player who comes within 32 blocks in its sight, or hurts it, is in the fight. It turns to
  whoever did the most damage lately.
- At 66% and 33% of its health a new phase starts.
- In a weak state it stands still, its bar turns white and it takes half as much damage again.
- Each further player who has hurt it adds 50% health (75% with Slop Combat), up to four.
- Everyone who did 10% of the damage gets their own drops, and so does whoever lands the last hit.
- It never despawns. When nobody is left for 30 seconds it heals and goes back to its place.
- A restart or an unloaded chunk changes nothing: the fight goes on where it was.

Arrivals and deaths reach under a boss's feet and count on the ground to hide that. The command
summons it wherever it is told and says so if the ground isn't solid all round; at a ledge the
hidden parts show, and over lava they show in it, while the boss itself falls or wades as any mob
does (none burns up that the game treats as fire proof: Morwenna and Celophane).

Celophane stays in her place. She can't be moved, turns slowly, and has further hitboxes on her
body, head and hands.

## Configuration

`config/slop_bosses.json` is written on the first start, and `/slop reload` reads it again. Under
`group` are the rules for several players and for giving up. Under `bosses` each boss has its own:

| Setting | Meaning |
| --- | --- |
| `health` | For one player. Above the game's limit of 1024 each point counts for more |
| `armor`, `scale` | As named. The scale is of the model and every hitbox |
| `arrival_seconds` | How long it arrives |
| `phase_health` | The shares of health at which a new phase starts |
| `weak_seconds`, `weak_damage_multiplier` | How long the weak state lasts, and what hits are worth in it |
| `weak_min_gap_seconds` | No weak state from stagger sooner than this after the last one |
| `stagger_bar` | Points to fill it, with Slop Combat; 0 for none |
| `death_seconds` | How long its death is shown. It is defeated from the start of it |
| `xp` | Experience it leaves |
| `weapon_min_tier`, `weapon_max_tier` | A weapon from Slop Weapons with the drops, if installed; 0 for none |
| `bar_range`, `aggro_range`, `calm_range` | How near to see its bar, to be noticed, and to stay in the fight |

Changes to health, armor and scale apply to bosses summoned afterwards. The drops are the loot
tables `slop_bosses:entities/<boss>`, which a data pack can replace.

`config/slop_bosses_client.json` is each player's: `camera_shake`.

How far away a boss is seen is limited by the server's view and entity distance.

## For developers

A boss is plugged in like this:

1. **Model files** in `assets/slop_bosses`: `geo/entity/<name>.geo.json`,
   `animations/entity/<name>.animation.json`, `textures/entity/<name>.png` and, for glowing pixels,
   `<name>_glowmask.png`. While one is missing the placeholder is drawn.
2. **Its line in `entity/Bosses`:** size, hitboxes (`PartSpec`), bar color, how much room the model
   takes, and its `Look`s. A look names the files and says how the model is meant: drawn larger or
   smaller, bones that only some stages show, the speeds its walk and run were made for, or the
   viewer's own skin with an overlay (see `Look`).
3. **Its fight:** a subclass of `BossBehavior` named in that line. It is told of the arrival,
   phases, stagger, the weak state, giving up, saving and loading. It drives the boss with
   `play`, `loop`, `setGait` (such as hover and fly), `vanish` and `comeBack` (gone for a moment:
   not drawn and not to be hit), `jumpTo` (elsewhere at once, without gliding there, as to sink
   here and rise there), `expose`, `setStage`, `hideBone`,
   `setBarName`, `movePart`, `shake`, `addProp` and `fight().picks(...)`. A boss that is weak or
   dies on the ground has to land first: override `staggered` for that. `Footing.firm` says
   whether a place will do for an arrival.

**Props** are further models in the arena, made with `addProp` from one of the kind's looks: a hand,
a pool, a copy of the boss. They are only seen, have no hitbox and are not saved. Each plays what it
is told, at once or after a delay, and stays a second and a half after its boss has died.

Models are drawn as cut-outs, apart from a viewer's skin. Animations are picked by name: `idle`, `walk`, `run`, `spawn` (or `arrival`), `hurt`, `weak`,
`phase` and `death`, each as `<name>_<stage>` where the model has that. `weak_start` plays once
before the weak loop and `weak_end` after it, for a second, if the model has them. While weak it
flinches with `weak_hurt`, or with `hurt` if that moves no bone the weak pose holds. A change of
stage is an animation `change_<n>_<m>` the fight plays: the bones of both stages show meanwhile.
A kind's `weakParts` move hitboxes while it is weak, such as to a face that comes down.

A hurt animation must not switch lights off and on, as fast weapons would make them flicker. The
mod keeps the glow from turning red with each hit. Animations blend in over 4 ticks and `hurt`
at once; `Look.blendTicks` has the value for each. A bone called `look` or `head_look`
that no animation moves turns toward the target. Sound keyframes make a footstep.

A new boss also needs a field in `BossConfig.Numbers`, its name in the language file and in the tag
`c:bosses`, and a loot table.
