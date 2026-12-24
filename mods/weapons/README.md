# Slop Weapons

Weapons with random effects whose total power is still known, shown as tier I to V. **It is in
development: there are three weapons, but no mob or chest drops them yet and they have no
effects.**

For Fabric on Minecraft 1.21.1. The server and every player need it. It works without Slop Combat
and gets better with it. Fabric API is required, and the Slop core is included.

## The score

The total power of a weapon is a score from 0 to 1, shown as tiers I to V in equal fifths. Tier II
is about diamond, III about netherite and V about 1.5 times netherite. Effects and some parts are
paid for out of the damage, at most 40% of it.

## The weapons

Sword, dagger and hammer are in the Combat tab. A weapon given without anything else is tier I:

```
/give @s slop_weapons:hammer
/give @s slop_weapons:hammer[slop_weapons:weapon={score:0.72,rarity:"slop_weapons:rare",material:"slop_weapons:bone",blade:"slop_weapons:maul_head",handle:"slop_weapons:long_handle"}]
```

`sword` uses `straight_blade` and `dagger` uses `shiv_blade`, both with `short_grip`. The materials
are `bone` and `iron`.

- The hammer is two-handed: while it is in the main hand, the off hand does nothing.
- With Slop Combat each has its own moveset, attached by data files in
  `data/slop_weapons/slop_combat/weapon/`.
- No enchantments.
- At 0 durability a weapon stays, but does 1 damage until it is repaired at an anvil with its
  material. A weapon without a material can't be repaired that way.
- The looks are placeholders.

## Rolled weapons

`/slopweapons give <tiers> [type]` (operators) gives you a new weapon. `<tiers>` is one tier such as
`4` or a range such as `4-5`, and `[type]` a weapon type such as `slop_weapons:hammer`.

The score is spread evenly over the asked tiers. Type, rarity, blade and handle are picked by the
`weight` in their data, and the material evenly among those with something to repair them.
Rarities come up as Common 45%, Uncommon 30%, Rare 15%, Epic 8% and Legendary 2%.

Loot tables use the function `slop_weapons:weapon`, which replaces the entry's item. `type` may be
left out or `"any"`:

```json
{ "type": "minecraft:item", "name": "slop_weapons:sword",
  "functions": [ { "function": "slop_weapons:weapon", "tiers": [4, 5], "type": "any" } ] }
```

Other Slop mods ask for weapons through the core's `LootRequests`.

## Settings and data

`config/slop_weapons.json`, applied by `/slop reload`: `power_scale` (default 1) scales the power of
every weapon, `max_share` (default 0.4) limits what effects and parts may cost. Weapons that already
exist are updated when they are next in a player's inventory.

Data packs change `data/<pack>/slop_weapons/` `weapon_type`, `part`, `material`, `rarity` and
`power_curve`, read when the world starts. A file with a mistake is skipped and the log names it.

The agreed design is in [combat-and-weapons.md](../../docs/combat-and-weapons.md).
