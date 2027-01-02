# Unreleased

With Slop Combat, [warned attacks](../combat/bosses.md) can knock a player down.
After one follow-up, the boss changes targets or waits for them to stand.

- Report ordinary ranks, minibosses and held creatures to Combat for knockdown.

- Use “affixes” for mob name modifiers in commands and spawn egg messages.

- Zombies with a tier now deal ordinary melee damage and apply hit effects when the swing lands.
  Moving out of reach or behind cover during the wind-up makes the blow miss. Gravelord cleaves
  keep their own timing.

- With Slop Factions, ordinary tiers join by type and kills in faction fights need enough combined player damage for tier rewards. Needs Slop Core 0.76.0.
- Offer a boss weapon slot by tier and keyword. Version 18 moves unchanged named rewards to item recipes and keeps custom settings. Requires Slop Core 0.75.0.
- With Slop Occupations, share spawns between tiers and trades. Structures keep their old share of trades when higher, up to half. Evokers that take a tiered illager’s place drop no totem. Needs Slop Core 0.74.0.

- Other mods can ask whether somebody is in the fight of a miniboss. Needs Slop Core 0.60.0.
- A mob that was given an occupation, such as a guard of a place, never rolls a tier. Needs Slop Core 0.55.0.
- The farm limit also counts for the gear of mobs with an occupation. Needs Slop Core 0.67.0.
- World-Ender and the Bloodfire Behemoth no longer walk with their hind feet in the ground, and a planted
  hand stays where it is. This also goes for their Fissure, their lunge and their arrival. The Charnel Titan
  takes longer, heavier steps at the same speed. Iron skeletons swing their dead leg round instead of
  dragging it. Attack timings, damage and speeds stay the same.
- The rewards of ordinary mobs run dry at farms: after 40 hostile mobs killed by one player within 32 blocks and 10
  minutes the chance falls, and after 80 there are none until they move on or wait. Bosses, event swarms and places
  keep theirs. Set in `farm_limit`. Needs Slop Core 0.55.0.
- Offer a summoned Netherite leader to events through Slop Core 0.51.0.
  Skip random rolls on event creatures so recalls cannot change their powers.

- One Netherite or Nether Star boss in twenty held its weapon in the left hand while its moves struck with the right
  one. New ones are always right-handed.
- New movements for the Crimson Matriarch and the Thousandfold Maw, for everything they do. No warning
  got shorter. Their slash is slower (0.9 s to the blow, the Maw 1.1 s, before 0.5 s) and as much harder,
  so that they do as much damage over time as before. After their other attacks they rest longer, too.
  Before the ambush they wait 0.4 s longer. The cocoon shows for 1.2 s that it is about to burst, and
  whoever tore it open sees them get up more slowly. In slash and pounce the two front claws swing in a
  wide arc, strike the ground at the blow and rake on through it. New settings for the Maw's slash:
  `slash_maw_windup_seconds`, `slash_maw_damage` and `slash_maw_prey_damage_multiplier`. Config version
  17: values you never changed move to the new ones, your own stay. They die for 4.5 and 4.9 s instead of
  1 s, and a hit makes them stagger to the end. What they leave still falls with the killing blow.
  Their walks fit the speed at which they hunt, so planted feet stay where they are.
- For makers of packs: `data/<namespace>/slop_death_ticks/<mob>.json` sets how long a dead mob of each
  tier stays, and three new fields of a look's settings file change its reaction to a hit, how long a
  dying body is red and the speed after a strike. See [art/TIERS.md](art/TIERS.md). The spider and enderman bosses use them.
- With Slop Fortune, the chances of tiers follow how well the players nearby are equipped. Without it they stay as
  before. Needs Slop Core 0.49.0.
- The Rift Colossus and the Star-Eater move anew from head to foot. The Colossus takes hold of the air and
  tears it with its back and hips, the Star-Eater moves in long, slow curves. Their claws are announced for
  longer, 0.85 s and 1.15 s instead of 0.5 s, and hit harder for it: through Protection IV on Netherite they
  take as much each second as before. The Star-Eater gives longer warnings for its other attacks too.
  Both take their time to die: 3.8 s and 4.7 s instead of 1 s.
  New settings: `swipe_netherite_multiplier` and `swipe_nether_star_multiplier`.
- With Slop Combat, a hit bends the head, chest and arms of mobs with a model of their own.
  Minibosses keep their stagger. Needs Slop Core 0.48.0.
- The Marrow King gives his orders with a sweep of the arm. A wave runs down the Ossuary
  Leviathan before it strikes. Both stagger under a blow, fall apart bone by bone and take
  longer to die. Attack timings and damage stay the same.

- The Charnel Titan hauls itself into each blow. The Grave of Nations strikes in a wave from
  tail to hands and draws its whole length in to cast the chain. Both stagger when hit and
  take 3.4 s to collapse. Loot still drops at once.
- By default their cleave lands after 1.1 s (was 0.6 s), or 0.8 s when enraged (was 0.4 s).
  The stone falls after 1.25 s (was 1 s). Each cleave hits harder to keep up the same damage
  per second through Protection IV Netherite. Against plain iron it is a little less than before.
  A config file from an earlier version now takes over the new times, unless you had changed them.
  Other moves and existing settings keep their damage.
- The Bloodfire Behemoth crouches and lunges. World-Ender rears up and slams both
  fists down. Step aside during the warning, now at least 0.9 and 1.1 seconds
  respectively, up from half a second. Both headbutts hit harder to keep the same
  damage per second against full Protection IV netherite. Their reach is unchanged.
- Ember Spit, the roar and rekindling leave longer openings. Both creeper bosses
  draw fire up from the chest, spring into the great blast and spread their arms
  with each pulse. Hits make them stagger. The Behemoth falls on its side and
  World-Ender lands on its jaw. Their deaths last 3.4 and 4 seconds.
- The Netherite and Nether Star creepers, zombies and skeletons also show their reaction to a hit
  while they walk. Their legs go on walking. For makers of packs: every look with `hurt.to_end` does so, and
  `hurt.steady` and `hurt.planted` name the bones that stay with the walk.
- The custom models of Netherite and Nether Star bosses flash red about half as strongly on a hit.
- Slop Biomes can raise or lower the share of elites at a spawn site, also for individual
  families. Without it the chances stay as before. Needs Slop Core 0.37.0.
- Coals glow in the eyes of the skull on the Netherite loot bag. Needs Slop Core 0.35.0.
- With Slop Titles the bars of elites are small iron ones, with a look of their own for Nether Star.
- Rewards ask for a weapon by `score` in place of `tiers`. Your file is moved over (version 15), and what
  bosses give is about as good as before. Needs Slop Core 0.34.0.
- With Slop Combat, arrows and other projectiles do their full damage to Netherite and Nether Star bosses, as
  Slop Combat makes only swings stronger. Against swings a Nether Star boss holds out longer:
  `tiers.nether_star.combat_health_percent` is 55, before 25. Your own number stays.
- The followers of Slop Bosses' bosses, and what these bosses call into a fight, never become elites.
  Needs Slop Core 0.29.0.
- Everyone who took part in the fight of a Netherite or Nether Star boss gets a loot bag of their own,
  and the boss drops one set for whoever takes it. What is in a bag is luck. The boss itself drops less
  than before, so that a lone player gets about the same. This replaces `reward_min_damage_percent`.
  Config version 13: boss rewards you never changed move to the new ones, your own stay. Needs Slop Core
  0.28.0.
- With Slop Downed, mobs turn to those who still stand first, but spare nobody. Whoever is down closes no
  grave. Needs Slop Core 0.27.0.
- What mobs drop knows whom it is from: minibosses count as bosses and Diamond mobs as strong mobs,
  so with Slop Weapons their weapons are better for what they are made of. Needs Slop Core 0.30.0.
- On Netherite and Nether Star bosses the blows of several players all count. Before, one player's hit
  blocked everybody's for half a second. A boss's health now counts for more in a group: 50% for each further player.
  The damage that tears a cocoon or cracks a crown grows by 50% too, instead of 60%. Config version 14:
  files that still have the old numbers get the new ones. Ordinary mobs are as they were.
- A creative tab with spawn eggs for the seven mobs at every tier from Leather to Nether Star.
  Players without the mod can still join. The middle button on a tiered mob picks its egg.
- Attacks and keywords send far fewer particle packets. What warns of an attack is now seen from up
  to 64 blocks away. Needs Slop Core 0.8.0. Players without the mod see thinned shapes.
- The world remembers which minibosses were slain, by mob and rank, and each player which fights
  they were in. Titled ones are also remembered by title.
- With Slop Combat installed, Netherite and Nether Star bosses take less damage, so that their
  fights last about as long as without it (`combat_health_percent` in `tiers`: 55 and 25), and the
  Charnel Titan's weak state is shorter.
- Bosses are much tougher: 900 HP in Netherite (was 300) and in Nether Star (was 600), so that a
  lone player in full Netherite gear needs a few minutes. Healing and damage limits that are shares
  of a boss's health were lowered to match, the zombie boss's weak state comes sooner and lasts
  longer, and the witch's curses and lantern now give back at most `curse_heal_cap_percent` of her
  health. A config keeps the values you changed, and the old defaults move to the new ones. README
  says how to make bosses easier again.
- The Marrow King and the Ossuary Leviathan have new models with their own idle, movement and
  three shots. The Leviathan has its body, which swims in the ground and takes 2.5 s to heave itself
  out; its hitbox is now 3 by 4 blocks, and older configs that kept the old numbers get the new ones.
- The Blight Matron and the Mother of Plagues have their own models: a tall stilt-walking matron, and
  a woman rising out of a chimera. Their hitboxes fit them; older configs get the new sizes where the
  old ones were left as they were. Every move
  has its own animation and green fire that builds up on her body, and their effects start where her
  body shows them. The Mother takes 3 s to arrive.
- The evoker's Netherite and Nether Star bosses, the Crimson Pontiff and the Sleeping God, have their
  own models. The Sleeping God now floats, and the Pontiff's hitbox is larger to match him (older
  configs that still have the old size get the new one). Both take 2.5 s to arrive, during which they
  can't be hurt. Blood Sigil throws up less when it strikes, and draws its lines thicker.
- The enderman's Netherite and Nether Star bosses, the Rift Colossus and the Star-Eater, have their
  own models. The Star-Eater is taller and thinner, and its hitbox with it (older configs that still
  have the old size get the new one). Both take 2 s to arrive, during which they can't be hurt.
- The Charnel Titan and the Grave of Nations have their own models and animations: a mound of dead
  flesh, and a long corpse centipede that draws itself together when it appears. Their hitboxes
  follow the new shapes, also in older config files that kept the old default sizes.
- A boss with a finished model is heard and felt walking: each footfall raises dust and, within 12
  blocks, shakes the view (`camera_shake` in the client settings turns that off).
- Netherite and Nether Star creepers are 3.5 and 5.8 blocks wide, as wide as their new bodies.
  Older configs that still have the old widths get these.
- The World-Ender takes 2.5 s to haul itself up when it appears, and can't be hurt meanwhile.
- Fixed wrong-colored and half see-through spots on the Iron and Diamond skeleton looks.
- With Slop Combat installed, Netherite and Nether Star bosses have a stagger bar. A full one brings
  their weak state sooner, and makes the creeper boss use its great blast next. Its size is
  `stagger_bar` in `tiers`.
- Boss fights hold up in a group: cocoons and crowns take more damage, the evoker calls more
  followers, the zombie turns on whoever is at its back and the burnt-out creeper picks the fire
  players guard least. A boss that everyone has left calms down after 30 s, and its curses and
  darkness don't follow a player who leaves. Extra health and rewards for everyone are settings in
  `minibosses.group`, off by default.
- With Slop Weapons installed, bosses always drop a weapon (better ones in Nether Star
  than in Netherite), and Diamond and Iron mobs sometimes do. Older configs get the new reward entries and
  keep their own rewards.
- In a group, bosses aim some of their moves at other players than the one they are fighting, and
  split others between several. They turn to them first, and they hear a short chime. `<move>_picks`
  in the config sets whom each move picks. Iron and Diamond mobs now and then aim a ranged ability
  at another player (`<ability>_other_chance`). Alone, fights are as before.
- The groundwork for a model for every tier of creepers, zombies, skeletons, spiders, endermen,
  witches and evokers. With GeckoLib installed they are on from Leather to Diamond, and
  `tier_looks` in `config/slop_mob_affixes_client.json` turns them off. A file that already says
  `false` stays that way. Their walks follow the mob's real
  speed, and small details are left out from far away (`detail_distance`). Further away still, mobs
  from Leather to Diamond look like vanilla ones (`look_distance`).
- Creepers from Leather to Diamond have their own looks, with their own walks, warnings, fuse and
  death.
- Zombies from Leather to Diamond have their own looks: four different dead, a rusted plate that
  falls off, and one that lies in its grave and gets up again. It is heard
  getting up a little earlier than before.
- Spiders from Leather to Diamond have their own looks: many-legged things that wear a person's face,
  with their own walks, climbing, warnings and death. Cave spiders stay as
  they are.
- The titled spiders have new models: the Crimson Matriarch, whose face splits open before she
  strikes, and the Thousandfold Maw, whose body hangs on a thread between eight stilts and drops
  to attack. The Maw takes 2.5 s to arrive and can't be hurt meanwhile. The Matriarch's cocoon is a
  model of its own, which splits open as players tear at it.
- Attacks are seen on the tick they hit, on every boss and look. They were shown about 3 ticks late.
- Witches from Leather to Diamond have their own looks: a shaman who grows with her tier, winds up
  each throw and drinks her potions.
- The Bloodfire Behemoth and the World-Ender have their own giant bodies, for everyone with
  GeckoLib, with `tier_looks` on or off. Their flashing lasts as long as the great blast takes to
  come.
- A raid captain that is an evoker with its own look carries its banner on its back.
- A creeper's body shrinks again when its fuse is called off, and a mob lying asleep in its grave
  is drawn lying down.
- All seven titled minibosses have their own model, animations and attacks, and each is a different
  fight. The models need GeckoLib and are optional for players.
- Iron and Diamond mobs are much more common, and Leather a little less. A kill gives less iron and
  fewer diamonds. About 72% of mobs are ordinary.
- Mobs with a titled miniboss are called by their form from Leather to Diamond, and the titles
  players read are new, one for Netherite and one for Nether Star. IDs and commands stay the same.
- An older config is kept as `slop_mob_affixes.json.old`, and its tiers and rewards are reset to
  the new defaults.
- The enderman boss has a weak state, Sightless: its eye seals shut and it hunts by sound, so
  sneaking and standing still hide you.
- The Marrow King and Ossuary Leviathan have a weak state: he falls apart and his skull flees while
  the bones gather.
- Mobs grow with their tier, and the Netherite and Nether Star bosses are giants. Their areas and
  warnings grow with them. The sizes and hitboxes are in the config under `sizes`.
- A giant boss without room to spawn breaks open the space it needs, without drops and without
  touching containers, unbreakable or blast-proof blocks. `sizes.break_blocks_to_spawn` or the
  `mobGriefing` game rule turns this off.
- A charged creeper's blast warns long enough to walk out of it.
- Giant bosses step higher, break leaves and plants in their way (`giants` in the config), and move
  to a target that they can't reach.
- A mob with a tier now turns to whoever hurt it most in the last 10 seconds. A boss shows it with
  a turn, a sound and a line of particles to its new target. `aggro` in the config tunes this or
  turns it off, and `/affix inspect` shows the list.
- Zombies that a mob calls no longer come as chicken jockeys, which stayed behind on their chicken.
- The Blight Matron and the Mother of Plagues have a weak state, the Reckoning: her lantern dims
  with each move, then every curse she laid flies back to her and she flees, the easier to hurt the
  more curses she got back. A green flame by her shoulder shows how many moves are left, and she
  stops for breath after each step of her flight.
- `/affix move` makes a titled miniboss use one of its moves.
- The Crimson Pontiff and the Sleeping God can be caught paying their Blood Price: chained to
  their knees without their ward, while those they called walk to them to be sacrificed.
- Iron and Diamond creepers have their own abilities, weaker forms of the Bloodfire Behemoth's: a
  Cinder Husk spits embers or leaps at you, and a Furnace Abomination cracks the ground and survives
  its first blast.
- Iron and Diamond zombies have their own abilities, weaker forms of the Charnel Titan's: a
  Rustbound Corpse slams the ground or wears a plate on its back, and a Corpse Goliath drags you in
  with a chain and gets up from its grave unless you stand on it.
- Iron and Diamond skeletons have their own magic: a Runebound Adept's enchanted arrow hangs in the air
  before it flies, or his unsteady magic backfires when you hit him mid-draw, and a Fleshless Magus
  closes a ring of bone shards on you and burns away his flesh with each spell.
- The Diamond skeleton (the Fleshless Magus) has no bow any more: he draws back his arm and throws a
  shard of bone, as hard and as often as he shot, which you can sidestep, block or hide from. He drops
  bones where he dropped arrows. Skeletons of this tier in saved worlds lose their bows. The numbers
  are under `tiers.bone_shard` in the config.
- Iron and Diamond endermen have their own abilities, weaker forms of the Rift Colossus's: a
  Riftwalker steps out behind you or sends a homing orb, and a Faceless Omen burns those who look
  at it and drags you aside with a small rift.
- Iron and Diamond evokers have their own abilities, weaker forms of the Crimson Pontiff's: a
  Silent Zealot opens fangs in a cross or throws you back with a rusted halo, and a Flesh
  Hierophant is warded by its vexes and sweeps a beam of blood.
- Iron and Diamond spiders have their own abilities, weaker forms of the Crimson Matriarch's: a
  Silk Stalker spits a slowing strand or leaps onto a web, and a Brood Horror drops from a thread
  and wraps itself to heal unless you hit it hard.
- Iron and Diamond witches have their own abilities, weaker forms of the Blight Matron's: a Charm
  Hag curses with her potions or marks a circle that weakens, and a Rotwood Horror tethers you to
  drain you and vanishes in smoke when you get close.
- The settings of the titled minibosses have new names, so old values for them in the config are
  replaced by the new defaults.

# 0.1.0

First version.

- Six tiers of hostile mobs with 60 keywords, two of them miniboss tiers
- Tier unlocks, miniboss warnings, boss bars, rewards and trophies
- `/affix` commands and a config for every number
