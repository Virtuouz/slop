title: Slop Factions
state: work
label: mod:factions

Off by default. Turn on `enabled` in `slop_factions.json` and run `/slop reload` to try it.

Witches fight alongside illagers when the monsters of the night come close. If you stay back you may see a fight. Step into sight and both sides can turn on you.

{{clip factions/meeting Illagers meet the night}}

### When to step in

A wounded mob tries to run at {slop_factions.flee_percent}% health. For loot and experience, one player must have dealt at least {slop_factions.player_damage_percent}% of the damage in the last {slop_factions.damage_seconds} seconds when mobs fight. Your pets and shots count with you.

{{clip factions/clash A fight outside the gate}}

### Who stays out

Bosses, endermen, pets and mobs with a name stay out. A [tier](/tiers/) below miniboss still fights by the kind of mob it is. A raid takes priority. Villages are protected from new fights unless you allow them in settings.
