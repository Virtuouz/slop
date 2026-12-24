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
| `/slop_bosses followers` | Lists its followers; `defeat` and `revive` with a number |
| `/slop_bosses move <name>` | Starts one of its moves: `dance`, `teleport` or `revive` for Morwenna |

The boss `placeholder` is a plain figure for trying these out.

`/slop_bosses scene` plays [scenes](SCENES.md), timelines for entrances and other big moments.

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

## Morwenna

She is slow and solemn and never walks after anyone.

**The dance of the flame pillars.** With her target within 24 blocks she lifts her arms, then waves
one hand after the other, one wave every 0.8 seconds for about 10 seconds, turning a little so that
her target is on the side of the waving hand. Each wave marks a circle on the ground, and one beat
later a pillar of black flame stands there. The waves go around among the players, in turn at their
place and where they are heading. A last wave of both hands makes a ring around her, and she stands
spent for a moment. Below a third of her health the beat quickens toward the end and each wave calls
two. The pillars hurt and set on fire but leave the blocks alone; fire resistance takes most of the
harm and not all. A weak state or her death breaks the dance off.

Its numbers are in the config under `morwenna.dance`: `beat_seconds`, `fast_beat_seconds`,
`seconds`, `first_seconds`, `pause_seconds`, `recovery_seconds`, `range`, `sway_degrees`,
`ring_radius`, `ring_pillars` and `pillar` with its `width`, `height`, `rise_seconds`,
`burn_seconds`, `fade_seconds`, `damage`, `hit_seconds`, `fire_seconds` and
`fire_resistant_share`.

**Into the pool.** When players stay within 7 blocks of her for 4 seconds, or take much of her
health from there, she sinks into her pool and rises from a second one 10 to 16 blocks from the
nearest player, in sight and in her arena. She can be hit while she sinks and while she rises, not in
between. The pool she left holds and drowns whoever stands in it for 4 seconds, and shrinks. Below a
third of her health, further pools open with the true one: she is the one that comes up with her sun.
She looks for flat, dry ground 9 blocks wide; failing that, 7 wide with one block of difference, then
5 wide with two, where her pool is drawn smaller. Never over lava or a drop. With nowhere to go she
stays, and pillars close around her instead.

Its numbers are under `morwenna.teleport`: `down_seconds`, `gone_seconds`, `up_seconds`,
`pause_seconds`, `close_range`, `close_seconds`, `close_damage_share`, `min_distance`,
`max_distance`, `arena_radius`, `pool_seconds`, `pool_radius`, `pool_damage`, `decoys`,
`answer_radius` and `answer_pause_seconds`.

**The three nuns.** They kneel at the foot of her gown and are creatures of their own: a few good
hits fell one, her light goes out and her cloak stays. No drops and no experience. Only one casts at
a time, and none while Morwenna dances.

| Nun | Spell | Against it |
| --- | --- | --- |
| of the Ember | a slow ball of fire at one player | step aside, or a shield |
| of the Chain | a circle on the ground, out of which drowned hands reach and slow whoever is in it | leave the circle |
| of the Veil | a thread of light to Morwenna that halves what she suffers | step into the thread, or fell the nun |

A nun who has lain for 10 seconds is raised: Morwenna draws her cloak up for 3 seconds, and enough
damage breaks it off. The nun comes back with half her health. No more often than every 25 seconds;
below a third of her health all the fallen at once. When she leaves through her pool they follow on
their knees. They die with her.

Their spells are under `morwenna.nuns` in the config: `spell_range`, `ember_damage`, `ember_speed`,
`ember_fire_seconds`, `chain_radius`, `chain_warn_seconds`, `chain_slow_seconds`,
`chain_rest_seconds`, `veil_share`, `veil_seconds`, `veil_rest_seconds` and
`revive_delay_seconds`. Their health and turns are under `followers`: `morwenna`, `nun_ember`,
`nun_chain` and `nun_veil`.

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

Under `followers` each boss with followers has `attackers` (how many attack at once),
`attack_pause_seconds`, `revive_seconds`, `revive_break_share` (the share of its health that
breaks reviving off), `revive_pause_seconds`, `stay_behind_seconds` and `stuck_seconds`, and each
follower kind has `count`, `health`, `health_per_player` (percent), `revive_health` (a share) and
`return_seconds`.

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
A kind's `WeakPose` moves and resizes hitboxes while it is weak, such as to a face that comes
down, says how long `weak_start` and `weak_end` take, and can keep the head from turning. With
`withHeight` the boss's own box is lower while it kneels; it gets up only into free room.

### Pillars

A ground attack for any boss: `Pillars.call(boss, place, spec)` marks a circle on the ground under
the place and raises a pillar after the spec's warning. A `PillarSpec` has its size, times, damage
and fire, and a `look`: the textures `textures/effect/<look>_ring.png`, `_fill`, `_core`, `_flame`
and `_tip`, and the damage type `slop_bosses:<look>`, which needs its death message.

### Followers

Followers are creatures of a boss: with their own health, hitbox and attacks, no boss bar, no
drops and no experience. They arrive with it, share its fight and targets, and nothing of one side
hurts the other. A defeated one is either *down*, its remains lying until the boss revives it, or
*away*, coming back by itself. When the boss dies they fall with it; when it gives up all are back
and whole. They never despawn, can't be leashed or carried off, and one that falls out of the world,
into lava or stays blocked too long is put beside the boss. The boss saves them, so a restart
brings back exactly those it had.

The placeholder boss has two for trying this out: a guard that stays down and a shade that comes
back. `/slop_bosses followers` lists those of the nearest boss, and `followers defeat <number>` and
`followers revive <number>` do that at once.

To add a follower kind:

1. **Its line in `follower/FollowerKinds`:** name, boss, size, `DEAD` or `AWAY`, how long it takes
   to fall and to rise, how near it stays, its `Look`s and its places beside the boss.
2. **Its numbers** in `follower/FollowerConfig`: a `FollowerSettings` field, and a `TroopSettings`
   field if it is the boss's first. In the file they are under `followers`.
3. **What it does:** a subclass of `FollowerBehavior`. Ask `takeTurn` before an attack, so that
   only so many attack at once.
4. Its name in the language file, and its model files. The animations are a boss's; `death` plays
   when it goes down, `revive` when it is revived (from the last pose of `death`; without one,
   `spawn`) and `spawn` when it comes back from being away.

The boss's `BossBehavior` drives them with `boss.followers()`: `revive` or `reviveAll` (with
`reviveEnded` telling how it went) and `hold` for a great attack.

A kind with `farewellTicks` plays `farewell` when its health runs out, before `death`. It is
defeated from the start of it: the drops are out and nothing hurts it.

A hurt animation must not switch lights off and on, as fast weapons would make them flicker. The
mod keeps the glow from turning red with each hit. Animations blend in over 4 ticks and `hurt`
at once; `Look.blendTicks` has the value for each. A bone called `look` or `head_look`
that no animation moves turns toward the target. Sound keyframes make a footstep.

A new boss also needs a field in `BossConfig.Numbers`, its name in the language file and in the tag
`c:bosses`, and a loot table.
