# Slop Weapons

Weapons with random effects whose total power is still known, shown as tier I to V. **It is in
preparation and adds nothing to the game yet.**

For Fabric on Minecraft 1.21.1. The server and every player need it. It works without Slop Combat
and gets better with it. Fabric API is required, and the Slop core is included.

## The score

The total power of a weapon is a score from 0 to 1, shown as tiers I to V in equal fifths. Tier II
is about diamond, III about netherite and V about 1.5 times netherite. Effects and some parts are
paid for out of the damage, at most 40% of it. So far this is only the calculation, in
`weapons.api.score`; no items or settings file use it yet.

The agreed design is in [combat-and-weapons.md](../../docs/combat-and-weapons.md).
