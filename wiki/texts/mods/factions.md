title: Slop Factions
state: work
label: mod:factions

Off by default. Turn on `enabled` in `slop_factions.json` and run `/slop reload` to try it.

Witches fight alongside illagers when the monsters of the night come close. If you stay back you may see a fight. Step into sight and both sides can turn on you.

{{clip factions/meeting Illagers meet the night}}

### When to step in

A wounded mob tries to run at {slop_factions.flee_percent}% health. If an enemy faction hurt the mob in the last {slop_factions.damage_seconds} seconds, players together must deal at least {slop_factions.player_damage_percent}% of all damage in that time for loot and experience. Pets and shots count too. Whoever dealt the most gets credit.

Ordinary kills still work. A skeleton shooting a creeper can still drop a music disc.

{{clip factions/clash A fight between two squads}}

### Who stays out

Bosses, endermen, pets and mobs with a name stay out. A [tier](/tiers/) below miniboss still fights by the kind of mob it is. A raid takes priority. Villages are protected from new fights unless you allow them in settings.

### Squads

A patrol captain leads at least three followers. They catch up to the captain and defend squad members who take a hit. Killing the captain disbands the squad. Survivors can still fight.

With Slop Occupations, look for guards and marksmen in patrols and raids. With the Slop Factions camps and clashes pack enabled, Slop POI can generate guarded timber camps on the surface. If the Slop Events director is active, a distant horn and a flare at night can lead you to a faction fight between two squads. You can stay out of the fight.
