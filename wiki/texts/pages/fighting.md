title: Whom a mob fights
state: done

A mob with a tier turns to whoever did it the most damage in the last {aggro.memory_seconds} seconds. Arrows, potions, fire and pets count for their player.

Another player takes over with {aggro.switch_ratio} times the damage of its present target. It never changes in the middle of a move. It also moves on when its target dies, leaves, turns invisible or can't be reached for {aggro.unreachable_seconds} seconds.

### In a group
Every fight can be won alone, and none needs a second player. With more of you, a boss aims some moves at the player farthest away, at another one, or where most stand together. A short chime tells you when it is you.

- Nobody's blow blocks another's on a boss, so strike when you can. Your own weapons, shots and pets get in each other's way as on any other mob.
- A boss's health counts for {minibosses.group.health_percent_per_extra_player} percent more for each further player, up to {minibosses.group.max_extra_players} of them.
- Some weak states take more damage to use well when more of you fight.
- A witch's curses on everyone count together, but milk clears only your own.
- Everyone who took part gets [a loot bag](/loot/) when a boss falls, however much they did.
- When everyone has died or left for {minibosses.group.calm_seconds} seconds, the boss calms down and heals.
