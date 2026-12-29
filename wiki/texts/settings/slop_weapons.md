title: Slop Weapons
for: server

`/slop reload` reads it again. Weapons that exist are updated when they are next in a player's inventory.

- `power_scale`: Makes every weapon stronger or weaker. 1 changes nothing.
- `max_share`: The most of its damage that a weapon may pay for effects and parts.
- `gems_per_weapon`: The most gems one weapon has at work.
- `active_gems`: The most gems at work for one player, both hands together.
- `gem_chests`: Loot tables that may hold a gem. Read by the game's `/reload`.
- `reroll_materials`: How many amethyst shards a new roll at the anvil takes.
- `reroll_levels`: How many levels it takes.
- `found_enchant_levels`: Found weapons are enchanted as for this many levels at an enchanting table, up to 50. 0 leaves them plain.
- `mixed_materials`: How often the handle of a found weapon is of another material than its blade. 1 is always.
- `other_weapons.enabled`: Whether the game's own weapons and those of other mods roll. Off, what has a roll keeps it.
- `other_weapons.chest_chance`: How often such a weapon from a chest rolls. 1 is always.
- `other_weapons.fishing_chance`: The same for one that is fished.
- `other_weapons.trade_chance`: The same for one from a trade.
- `other_weapons.mob_chance`: The same for one a mob came with.
- `other_weapons.boss_chance`: The same for one from a boss.
- `other_weapons.crafted_chance`: The same for one that is made, also for ours when you take them from the workbench for the first time.
- `other_weapons.crafted_max_rarity`: The best rarity that a crafted one rolls.
- `other_weapons.effect_power`: How much of their strength effects have on these weapons.
- `other_weapons.excluded`: Items or whole mods, by ID, that never roll.
- `other_weapons.kinds`: Which kind of weapon an item is, where the guess is wrong.
