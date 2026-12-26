title: Slop Armor
for: server

`/slop reload` reads it again. Armor that is worn follows once it is put on again.

- `config_version`: Leave it as it is. The mod uses it to bring an older file up to date.
- `enabled`: Off, nothing new rolls. Armor that has a roll keeps it.
- `excluded`: Items or whole mods, by ID, that never roll.
- `free_pieces`: Whether loot and the workbench give our own pieces that belong to no set. Off until they have looks of their own, as they borrow those of the named sets.
- `chest_chance`: How often armor from chests rolls. 1 is always.
- `fishing_chance`: The same for armor that is fished.
- `trade_chance`: The same for armor from a trade.
- `mob_chance`: The same for armor a mob came with.
- `boss_chance`: The same for armor from a boss.
- `crafted_chance`: The same for armor that is made.
- `crafted_max_rarity`: The best rarity that crafted armor rolls.
- `gems_per_piece`: The most gems one piece has at work.
- `gem_chests.*`: Which gems a chest may also hold: the loot table of the chest, and one of the tables with gems. Read by the game's `/reload`.
- `reroll_materials`: How many amethyst shards a new roll at the anvil takes.
- `reroll_levels`: How many levels it takes.
- `found.raised_armor`: Armor points that the second best armor has more than its item. It is only found.
- `found.best_armor`: The same for the best.
- `found.weights`: How often armor like iron, like diamond, like netherite, the second best and the best come up where several are possible.
- `found.boss_chance`: How often one of the strongest bosses gives a piece of such armor with its weapon.
- `found.deep_chests`: Loot tables that may hold a piece of the best two. Read by the game's `/reload`.
- `found.deep_chest_chance`: How often such a chest does.
- `effects.armor`: How many armor points a full share is worth. Effects are paid for with it.
- `effects.max_share`: The most that the effects of one piece may cost, as a share.
- `effects.still_seconds`: How long you stand before it counts as standing still.
- `effects.fall_blocks`: How far a fall has to be to count as a hard landing.
- `effects.heavy_hit`: The share of your health that a hit has to take to count as a heavy one.
- `weight.enabled`: Whether armor has a weight. It needs Slop Combat.
- `weight.pieces`: How many more light than heavy pieces make light armor, and the other way round.
- `weight.*.roll_cost`: What a roll costs, where 1 changes nothing.
- `weight.*.stamina_delay`: How long stamina takes to start coming back, where 1 changes nothing.
- `weight.*.block_leak`: How much of a hit gets through a weapon's block, where 1 changes nothing.
- `weight.*.block_cost`: What a block costs, where 1 changes nothing.
- `weight.*.knockback_resistance`: Added knockback resistance.
- `weight.*.armor`: What its armor points are worth, where 1 changes nothing.
- `trims.enabled`: Whether armor trims do anything. Off, they only look good. Armor that is worn follows within a second.
- `trims.disabled`: Patterns that do nothing, by ID, such as `minecraft:ward`.
- `trims.most_logs`: The most logs of one tree that Wild fells, whatever the trim's file says. 0 fells none.
- `trims.most_ores_shown`: The most ores that Bolt shows at once.
- `trims.search_blocks`: How many blocks a tick Bolt looks at for one player.
