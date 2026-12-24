# Unreleased

- The mod exists, with no gameplay yet.
- The calculation of the power score, from a score to a weapon's stats and back.
- Sword, dagger and hammer, with their types, parts, materials and rarities as data. Nothing drops them yet.
- With Slop Combat, the three weapons use its sword, dagger and hammer movesets.
- Rolled weapons: tiers, type, rarity, parts and material from data, through loot requests, the loot
  function `slop_weapons:weapon` and `/slopweapons give <tiers> [type]`.
- `config/slop_weapons.json` with `power_scale` and `max_share`.
- Weapon effects: Bleeding, Grave Chill, Opportunist, Vitality, Swiftness and Last Breath, paid for
  out of the damage and named in the tooltip.
- Effects are data (trigger, conditions, actions), with an API for other mods, and a weapon skill
  key.
- Re-roll at the anvil: a new rarity and new effects for 8 amethyst shards and 10 levels, unknown
  until taken. Weapons no longer gather a repair cost.
- The weapon workbench: swap a weapon's blade or handle for its material.
- A second blade and handle for each weapon: Cleaver Blade, Hook Blade, Grave Slab, Long Grip and
  Short Haft.
- Gems: Blood Debt and Left-Behind Shade, set and replaced on the weapon workbench's new Gems tab,
  at most two per weapon and two at work per player. Some end game chests hold one. Gems are data
  with behaviors other mods can add.
