title: Slop Combat
for: server

`/slop reload` reads it again, and players get the server's values. What each kind of weapon does is not here but in [data files](/makers/movesets/).

- `config_version`: Leave it as it is. The mod uses it to bring an older file up to date.
- `stamina_max`: The most stamina a player has.
- `stamina_per_second`: How much comes back each second.
- `stamina_delay_seconds`: How long after using some nothing comes back.
- `heavy_cost`: What a heavy attack costs.
- `heavy_hold_seconds`: How long the attack key is held for a heavy attack.
- `roll_cost`: What a roll costs.
- `roll_protection_seconds`: How long nothing hits you in a roll.
- `roll_seconds`: How long a roll takes.
- `roll_distance`: How far it goes, in blocks.
- `roll_rest_seconds`: How long after a roll the next one can start.
- `lock_abilities_on_swap`: Turn this on to make other kinds of weapon wait after an ability ends. Off by default.
- `ability_swap_lock`: How many seconds that wait lasts when enabled, from 0 to 60.
- `block.cost_base`: What every block costs.
- `block.cost_per_damage`: What it costs more for each point of damage it stops.
- `block.cost_max`: The most a block costs.
- `block.max_reduction`: The most a weapon's block stops, however good armor and weapon are together. 1 is all of a hit.
- `block.min_cost_factor`: The least that armor and weapon together leave of what a block costs.
- `block.shield_cost_factor`: The part of that a shield costs.
- `block.shield_angle`: How far around a shield blocks, in degrees.
- `block.perfect_seconds`: How shortly before the hit a weapon has to be raised for a perfect block.
- `block.shield_perfect_seconds`: The same for a shield.
- `block.rearm_seconds`: How soon after lowering a new block can't be a perfect one.
- `block.guard_break_seconds`: How long you can't block after running out of stamina in a block.
- `block.move_speed`: How fast you walk while blocking, as a part of the usual speed.
- `block.perfect_stagger`: How much a perfect block adds to the attacker's stagger bar.
- `stagger.vanilla_bar`: The size of a stagger bar for the game's own bosses, against one player.
- `stagger.per_extra_player`: How much of that each further player adds.
- `stagger.max_extra_players`: No more than these are counted.
- `stagger.player_memory_seconds`: How long after their last hit a player is counted.
- `stagger.fall_per_second`: How fast the bar falls when nobody adds to it.
- `stagger.fall_delay_seconds`: How long after the last gain it begins to fall.
- `stagger.stun_seconds`: How long a full bar stops one of the game's own bosses.
- `stagger.stun_damage`: How much more damage it takes meanwhile, as a factor.
- `stagger.full_hold_seconds`: How long the full bar of another mod's boss waits for its weak state.
- `stagger.interrupt_seconds`: How long a heavy blow that interrupts keeps an ordinary creature from acting, never a boss. No weapon has such a blow yet.
- `dual.damage_bonus`: The damage over time of two weapons, where one weapon's is 1.
- `dual.block_reduction`: The part of a hit that a block with two weapons stops.
- `dual.items`: Changes single items: their moveset, whether they need both hands, and whether they can be one of a pair.
- `dual.pairs`: Gives certain pairs of weapons a combo of their own.
