title: Slop Bosses
for: server

`/slop reload` reads it again. Health, armor and size apply to bosses that are summoned afterwards. The boss called Placeholder and its followers are only for trying things out.

What a boss does, and how hard, can be in a file of its own instead. [This page](/makers/boss-attacks/) says how to change it.

The attacks of [Bula](/bosses/bula/), [Morwenna](/bosses/morwenna/) and [Celophane](/bosses/celophane/) have files of their own. What you changed here before, under `morwenna`, `doom` and `lightning`, still counts, until the same number is in `config/slop_bosses/fights/morwenna.json` or `celophane.json`.

- `config_version`: Leave it as it is. The mod uses it to bring an older file up to date.
- `break_out`: Let a trapped boss smash an opening after a second of warning. Requires `mobGriefing`. Only full blocks placed during the fight by players still online count. Containers stay safe. Each boss remembers up to 512 positions within its calm range of home. The record is lost when the fight resets, the boss dies or unloads, or the server restarts.
- `weapon_drop_percent`: How often a boss drops its weapon, in percent, with Slop Weapons. What is in the players' bags is in data files instead.
- `group.health_percent_per_extra_player`: How much more health a boss has for each further player, in percent.
- `group.combat_health_percent_per_extra_player`: The same with Slop Combat, instead of the line above.
- `group.max_extra_players`: No more than these are counted.
- `group.calm_seconds`: How long nobody has to be left until the boss gives up and goes back.
- `group.calm_heal_percent_per_second`: How much of its health it then gets back each second.
- `bosses.*.health`: Its health against one player.
- `bosses.*.armor`: Its armor points.
- `bosses.*.scale`: Its size: the model and everything that can be hit.
- `bosses.*.arrival_seconds`: How long it takes to arrive. It can't be hurt until then.
- `bosses.*.phase_health`: The shares of its health at which a new phase begins.
- `bosses.*.weak_seconds`: How long the boss stays staggered.
- `bosses.*.weak_damage_multiplier`: What a hit is worth meanwhile.
- `bosses.*.weak_min_gap_seconds`: Minimum time between staggers, even if the bar fills sooner.
- `bosses.*.stagger_bar`: The size of its stagger bar, with Slop Combat. 0 is none.
- `bosses.*.death_seconds`: How long its death is shown.
- `bosses.*.xp`: The experience it leaves.
- `bosses.*.weapon_score`: How good the weapon is that it drops, with Slop Weapons, from the least to the most. 100 is crafted iron and 133 crafted netherite; `[0, 0]` is none.
- `bosses.*.bar_range`: How near you see its bar without being in the fight, in blocks.
- `bosses.*.aggro_range`: How near it notices you.
- `bosses.*.calm_range`: How far away you still count as in the fight.
- `followers.*.attackers`: How many of a boss's followers may attack at once.
- `followers.*.attack_pause_seconds`: How long after one attack no other begins.
- `followers.*.revive_seconds`: How long raising a fallen follower takes.
- `followers.*.revive_break_share`: The share of the boss's health that has to be taken meanwhile to stop it.
- `followers.*.revive_pause_seconds`: How long after that no other is raised.
- `followers.*.stay_behind_seconds`: How long they are slow to follow after the boss was suddenly elsewhere. Morwenna's nuns are always beside her, so this and `stuck_seconds` do nothing for them.
- `followers.*.stuck_seconds`: One that gets no nearer for this long is put beside the boss.
- `followers.*.count`: How many of this kind a boss has.
- `followers.*.health`: The health of one, against one player.
- `followers.*.health_per_player`: How much more it has for each further player, in percent.
- `followers.*.revive_health`: The share of its health that a raised one comes back with.
- `followers.*.return_seconds`: How long until one that is gone for a while comes back.
- `bula.hours_between`: On average, Bula tries to appear once in this many hours of play in the Overworld. Set it to 0 to stop his visits.
- `bula.nearest`: How close Bula can appear to the chosen player, in blocks.
- `bula.days_he_stays`: How many days in the game Bula stays before he can wander off. He stays longer while anyone is nearby or fighting him.
