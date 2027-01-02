# Rope dart · engine study

Keep the dart on the move clock. Draw the path the server tests.
Stances, attacks, hook and Closing line are in the testbed only.
References are Combat Java files unless marked otherwise.

## Play the testbed trial

Run `./gradlew :testbed:runClient -PdartTrial=true` in a test world with cheats.
Use `/give @s slop_testbed:rope_dart`, equip it and empty the offhand. Both ends need
the switch in multiplayer. Ability 1 attacks while changing stance. Tap attack once per
blow. Short contacts fall on ticks 13, 18, 25, 29 and 37 of the drawing. Long cycles through four shots
nine ticks apart, reaching eight blocks in three ticks and returning in five.
The server sends the take, time and flight endpoints. The client draws the #1183 joints and line.
Run `python3 mods/combat/art/trial/ropedart/export_game.py build/review/polish` after baking
the Blender takes to rebuild `testbed/src/main/resources/dart.bin`.

In `DartGameTest.java`, 20 long shots at each of 3, 5 and 7 blocks hit stationary zombies
20 times at each distance with either aim. With scripted sideways travel (alternating
directions, 0.11–0.245 blocks per tick from release), they hit 13, 12 and 4 times
without lead and 20 each aiming ahead by distance × 3/8 ticks. Any damage during
the shot counts. The dart never steers.

## What fits and what could break

**Stances.** `Profile.java:654` binds poses. `Carry.java:118` picks one by current conditions.
Let ability 1 toggle a server flag for both attacks and poses. Reset to short on swap or death.
Send it even at rest or observers can see the wrong reach.

**Out and back.** `Graph.java:452` sets release and catch. `Course.java:440` can freeze the
launch point. Use one track, blending from the actual stop back to the moving fist.
A fixed return misses a walking hand. Keep a miss open to punishment until the catch.

**Hits and walls.** `Sweep.java:224,252` checks the path but tests thrown grips against blocks.
Sweep the tip and short sections of the drawn curve between samples. Stop at the first solid
face and reel in. Recheck on return as a door can close across the rope. Count each victim once per shot,
tip first, to avoid double damage.

**Hook and lag.** `Walk.java:337` moves the body. `Prediction.java:1032` corrects predicted steps.
The trial sends a press and keys. The server picks terrain or an enemy within 12 blocks,
checks the line and swept body each tick, and sends positions. This adds input delay.
Jump releases a terrain hook at up to 0.85 blocks per tick. Pull steps preserve existing
fall distance. Obstruction or a lost target breaks the line.

**Closing line.** `PlayerMoves.java:835` resolves hits. `Pass.java:44` finds a safe way around.
Remember a confirmed shot victim for 15 ticks. Right click spends that chance on one free
ride. Recheck range and sight to prevent stale pulls. On arrival attack stabs through,
left/right circles behind, jump vaults, idle lands in front. Stop before any blocked step.
Neither hook nor Closing line ever switches stance. Only the player switches during combat.
Back plus right click after a hit pulls the enemy two to three blocks closer.
Bosses and anything bigger than a player pull the player instead. Respect PvP rules.

**Right click.** `MinecraftMixin.java:43` reaches guard only after normal use passes.
The trial uses Fabric’s item use callback and checks block reach again on the server.
Doors, chests, food and offhand use win. Holding use must never repeat the shot.

**No block.** Omit block on the two-handed moveset. `ClientBlocks.java:114` and
`Blocks.java:260` check it. Guard can still raise an offhand shield (`ClientBlocks.java:65`).

**Three built-in abilities.** Core `Abilities.java:23–35` keeps nine slots.
`AbilityData.java:126` picks base then extras. Limit only the weapon’s built-ins to three
when defining them. The dart uses 1 for switching. Gem and arcane abilities
(Weapons `ItemSkills.java:45,68,81`) stay available outside that budget. Hiding extras
would break existing gear.

**Observers.** `RunMessage.java:25` covers late arrivals. `MovePoses.java:1059,1089` draws
loose weapons. Include anchor and turnaround time. Join each player’s fists to their dart.
Discard stale runs on respawn to avoid ghost ropes.

**First person.** `FirstPerson.java:369` draws arms. `OwnArm.java:17` exposes the fist.
Project both grips into the world view or different fields of view split hand and rope.
Bring the dart back low on the right.

## Playable order

1. **S** Run `testbed/film/rope.shots`. With HUD hidden, `trial rope` enables the drawing, `rope shoot` sends it eight blocks and back, `trial none` clears it.
2. **M** Switch ranges, try Guard, food and doors. Equip a gemmed arcane weapon and check all its skills remain available.
3. **L** Shoot past a dummy, walk on return and shut a door mid-shot. Compare hits from a second client joining late.
4. **L** Hook terrain and a moving enemy over a delayed connection. Try early release under a low ceiling.
5. **L** Try every arrival, expiry and a second free press. Test Back against a small mob, boss and protected player.

## Original drawing trial cost

The last three shots at 960×540 used 1, 10 and 40 visible players, including client
stand-ins. Median time per frame was **11, 54 and 142 µs** respectively (95th percentile
28, 86 and 239 µs over 237, 236 and 237 frames). This times reading fists and submitting
geometry on the render thread, excluding GPU completion and networking. These measurements predate server hits and wall checks.

## Working defaults

Switching attacks too. The tip deals six damage before armor, the rope and returning dart two.
Attack and hook need an empty offhand. Hook recharges in four seconds. Closing line ignores that timer.
