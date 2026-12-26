title: Slop Bosses
for: server

`/slop reload` reads it again. Health, armor and size apply to bosses that are summoned afterwards. The boss called Placeholder and its followers are only for trying things out.

What a boss does, and how hard, can be in a file of its own instead. [This page](/makers/boss-attacks/) says how to change it.

- `config_version`: Leave it as it is. The mod uses it to bring an older file up to date.
- `weapon_drop_percent`: How often a boss drops its weapon, in percent, with Slop Weapons. What is in the players' bags is in data files instead.
- `group.health_percent_per_extra_player`: How much more health a boss has for each further player, in percent.
- `group.combat_health_percent_per_extra_player`: The same with Slop Combat, instead of the line above. With it a group's hits don't get lost, so it kills faster.
- `group.max_extra_players`: No more than these are counted.
- `group.calm_seconds`: How long nobody has to be left until the boss gives up and goes back.
- `group.calm_heal_percent_per_second`: How much of its health it then gets back each second.
- `bosses.*.health`: Its health against one player.
- `bosses.*.armor`: Its armor points.
- `bosses.*.scale`: Its size: the model and everything that can be hit.
- `bosses.*.arrival_seconds`: How long it takes to arrive. It can't be hurt until then.
- `bosses.*.phase_health`: The shares of its health at which a new phase begins.
- `bosses.*.weak_seconds`: How long its weak state lasts.
- `bosses.*.weak_damage_multiplier`: What a hit is worth meanwhile.
- `bosses.*.weak_min_gap_seconds`: A full stagger bar brings no new weak state sooner than this.
- `bosses.*.stagger_bar`: The size of its stagger bar, with Slop Combat. 0 is none.
- `bosses.*.death_seconds`: How long its death is shown.
- `bosses.*.xp`: The experience it leaves.
- `bosses.*.weapon_min_tier`: The lowest tier of the weapon it drops, with Slop Weapons. 0 is none.
- `bosses.*.weapon_max_tier`: The highest tier of that weapon.
- `bosses.*.bar_range`: How near you see its bar without being in the fight, in blocks.
- `bosses.*.aggro_range`: How near it notices you.
- `bosses.*.calm_range`: How far away you still count as in the fight.
- `followers.*.attackers`: How many of a boss's followers may attack at once.
- `followers.*.attack_pause_seconds`: How long after one attack no other begins.
- `followers.*.revive_seconds`: How long raising a fallen follower takes.
- `followers.*.revive_break_share`: The share of the boss's health that has to be taken meanwhile to stop it.
- `followers.*.revive_pause_seconds`: How long after that no other is raised.
- `followers.*.stay_behind_seconds`: How long they are slow to follow after the boss was suddenly elsewhere.
- `followers.*.stuck_seconds`: One that gets no nearer for this long is put beside the boss.
- `followers.*.count`: How many of this kind a boss has.
- `followers.*.health`: The health of one, against one player.
- `followers.*.health_per_player`: How much more it has for each further player, in percent.
- `followers.*.revive_health`: The share of its health that a raised one comes back with.
- `followers.*.return_seconds`: How long until one that is gone for a while comes back.
- `morwenna.dance.**`: Morwenna's dance: its length, its beat and its pillars. [Her page](/bosses/morwenna/#dance) says what it does.
- `morwenna.teleport.**`: How Morwenna [sinks into her pool](/bosses/morwenna/#teleport), and what the pool does.
- `morwenna.nuns.**`: What Morwenna's nuns cast.
- `doom.hits_per_hand`: How many hits from afar bring down one of [Celophane's](/bosses/celophane/) hands.
- `doom.one_hand_strength`: What is left of the pull with one hand down.
- `doom.warning_seconds`: How long the warning lasts.
- `doom.pause_seconds`: How long until she does it again.
- `doom.height`: How high above the ground the hole opens.
- `doom.distance`: How far from the middle of the arena.
- `doom.beam_seconds`: How often she fires her beam meanwhile. 0 is never.
- `lightning.warning_seconds`: How long the ring shows before [Celophane's](/bosses/celophane/) lightning strikes there.
- `lightning.width`: How wide the ring is, and what it hurts, in blocks.
- `lightning.damage`: What one strike takes, before armor.
- `lightning.pause_seconds`: How long after a single strike the next one comes. 0 is no lightning at all.
- `lightning.volley`: How many she conducts in a row later in the fight.
- `lightning.volley_phase`: From which of her phases on. 0 is the first.
- `lightning.volley_pause_seconds`: How long after such a row the next one comes.
- `lightning.gap_seconds`: At least this long lies between two strikes of a row.
- `lightning.lead`: How far ahead of a running player a row aims. 1 is where they will be when it strikes, 0 is where they are.
- `bula.hours_between` (surprise): How rarely Bula comes by himself: for each hour somebody plays in the Overworld, the chance is one in this many. 0 is never.
- `bula.nearest` (surprise): How far from a player he appears, in blocks.
- `bula.days_he_stays` (surprise): How many days of the game before he wanders off, if nobody fights him.
