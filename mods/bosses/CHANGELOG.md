# Unreleased

With Slop Combat, [warned attacks](../combat/bosses.md) can knock a player down.
After one follow-up, the boss changes targets or waits for them to stand.

- Tell Combat version 2 trials which boss owns each extra hitbox. Requires Slop Core 0.97.0.

- Box a boss in during a fight and it can smash a way out. Fire marks the wall a second before
  it bursts. Step back to dodge the pieces. The new `break_out` setting respects `mobGriefing`.

- Mobile bosses look for another angle, climb out of pools or end an unreachable fight in smoke.
  Aveline can aim overhead at a pillar, and solid walls stop her scythe.

- Clarify death messages, stagger, cooldowns and arena commands.

- Slop Combat can track a single hand or other hitbox when the boss can take damage. Needs Slop Core 0.89.0.

- Celophane’s hand hitboxes follow her palms. During Doom they used to rise ahead of her hands.

- Two command previews for Morwenna, `bride` and `refusal`. The Bride's gown ends at her
  feet. Her loose hair falls over a gold-stitched gown. The burning sun keeps its tilt and a solid
  black centre as you walk around either form. Needs Slop Core 0.83.0.

- Morwenna, Eclipsed has a halo, an eclipse that breaks open when she strikes, and black flames behind her like
  wings. The fire trails a turn and sheds sparks even at rest. A resource pack can replace either effect
  (`morwenna_halo`, `morwenna_flames`). Needs Slop Core 0.81.0.
- Other mods can ask whether somebody is in the fight of a boss, also between two of its lives. Needs Slop Core 0.60.0.
- What only bosses give is marked as special in the tags `slop_core:special`, so no other mob carries it by chance.
- A `force_field` or `possession` file with a mistake is left out whole and named in the log. Before, the part that
  could be read counted, with the usual numbers for the rest.
- Aveline fights. She has fourteen moves with her scythe, goes from one into the next, and picks them by how her
  foes stand. Best with Slop Combat; without it her hits are
  plainer. Players and server need the same version (`bosses_22`).
- In her second stage Aveline fights in another way, with thirteen attacks of her own: the claw has its own
  will and strikes too, hooks people in and tears the floor open. Hit the claw while the scythe is stuck, and her arm
  obeys her for a while.
- In her last stage Aveline flies and throws her scythe, turns it round herself and calls it back, with twelve attacks of
  her own. When it is stuck in the floor she is low enough for a sword. Killed in the middle of a move, she passes from it
  into her death.
- A hit from somebody else no longer shields a player from a boss's weapon for half a second.
- For makers of data packs: a boss's attack can be moves of the combat engine, one after the other
  without a gap. The file can name sorts of attacks and say how often each comes, what never follows
  what, that nobody is left alone for long, and that a full stagger bar waits for the end of an attack. A blow can haul people along, several blows
  can count as one, and a hit on a part of the boss can keep a sort of attacks away for a while.
- No boss is left-handed any more. The game drew that for one in twenty.
- Other mods can ask whether somebody is in the fight of a boss, also between two of its lives. Needs Slop Core 0.60.0.
- A boss's fight locks the order of choices supplied by other mods until the player is out of
  the fight. Needs Slop Core 0.56.0.
- Aveline has a new body: pale ceremonial armor that burns away, a banner for a cape, a broken
  circlet and a new face. She stands about a quarter taller, and her hitboxes with her. In her last
  stage she floats, her empty armor around her. A dull glow wanders through the burned edge of her
  banner.
- Aveline's arrival, moves, changes of stage and death are made for that body: her white armor breaks
  off and falls, and her cape rises as a sail. Her hitboxes for head, body and claw follow every move,
  also in the air.
- Aveline changes to her next stage at 66% and 33% of her health, which only a command did before. It
  takes 3.5 and 4.5 seconds, in which nothing hurts her. Her death takes 7.7 seconds instead of 3:
  she falls to her knees, her armor drops to the ground piece by piece, and only then she loses
  her hold on the scythe and tips over with it. A
  `death_seconds` still at its old default becomes 7.9.
- Aveline has sparks and ash of her own, and her armor trim glints turquoise and red instead of
  orange. Players need this version to join.
- In her last stage, Aveline's sail, hair and floating armor now trail behind her: they lag, swing
  past and settle with each blow, turn and stop. Only the picture changes, no hit. `trailing` in
  `config/slop_bosses_client.json` switches it off.
- Aveline's title card, boss bar and loot bag show her scythe and her red banner.
- Draw sky breaks over scene backgrounds and share cloud fading with Slop Core 0.51.0.

- With Slop Combat, a hit bends the head, chest and arms of the bosses' followers. Bosses keep
  their stagger. Needs Slop Core 0.48.0.
- Scenes and the record of blocks players placed now use Slop Core 0.42.0. Commands, packs and
  old saves keep working. Arena resets also count placements recorded by the core before
  Slop Bosses was installed.
- Aveline keeps her footing when struck and braces herself differently at each stage when weak.
  Her dash and turn return to guard.
  She can stop mid-stride without sinking through the floor, steps through each change of stage
  and kneels for her last bow.

- The embers on Aveline's loot bag glow and fade, and the rim of the eclipse burns on Morwenna's. Needs Slop Core 0.35.0.
The base for six bosses of their own. Morwenna has the first of her fight and Bula has his; the
others have none yet. Aveline, Morwenna, Celophane, Ondine,
Frater 474 and Bula have their models.

- For what is to come: Celophane's last form, a giant beside the End's island, with `/slop_bosses giant`. No
  fight leads there yet. New setting `simple_giant` for each player, if she looks wrong with another mod's
  renderer. Players need the same version as the server.
- The giant pulls herself up by the rim and follows players with her eyes. Like a conductor she turns
  before she lifts a hand, balancing with the other. Her fist hangs high before it falls, her fingers
  rake the ground and a hit makes her recoil. When weak she rests on a forearm. At death she opens
  both arms and sinks away. Both blows keep their marks and their 6.3 seconds of warning.
- The giant can break the End's island: the ground warns for 18 seconds, then both fists fall in the east and in the
  west at the same moment, and both sides go down together. Only the middle is left to fight on, about 46 blocks wide,
  with her hands on its edges. `/slop_bosses giant shatter` shows it. What she drops lies beside the exit portal
  and not in it. A Shard of the Sky on a falling side is moved to the middle.
- Morwenna, Eclipsed has her own fight. She strides on tiptoe in a torn, burning gown, lashes out
  with one scythe or both, hunts from a pool and throws a volley of orbs. Her blows are marked on
  the ground. Only `/slop_bosses spawn morwenna_beast` brings her.
- Bosses flash red about half as strongly when hurt. Their glow keeps its own colors.
- With Slop Biomes, Bula prefers arrival sites in land that names him. He comes just as often
  and can still appear anywhere in the Overworld. Needs Slop Core 0.37.0.
- With Slop Titles, a new optional mod: every boss has a title card and a boss bar of its own, with
  notches where phases begin. Celophane's name in her scenes becomes a card. A scene's `title` step
  has a new field `style` for that.
- `weapon_score` in the settings says how good a boss's weapon is, in place of `weapon_min_tier` and
  `weapon_max_tier`. Your file is moved over (version 3). Needs Slop Core 0.34.0.
- For what is to come: a boss can have several lives and change its form in the middle of a fight, all of it in
  data files (`boss_lives`). No boss does yet but the placeholder, with `/slop_bosses lives
  slop_bosses:trial`. Needs Slop Core 0.31.0, and players need the same version as the server.
- With Slop Downed: bosses turn to those who still stand first, but spare nobody, and the fight goes on
  until the last player is dead. Being taken by Doom, Celophane's great beams and being struck down while
  possessed still kill at once. Nobody who is down is possessed. Needs Slop Core 0.27.0.
- For Celophane's last phase, which is still to come: each side of the End's main island can break away in a
  wave, after a long warning on the ground. It falls apart in slabs that tip, snap and tumble into the void, and
  its towers topple after it. It grows back as it was, also after a
  crash. Pets, villagers and whatever has a name tag are taken to safety.
  `/slop_bosses island` tries it, and `island give_up` is for blocks on it whose mod is gone for good.
- While Celophane's fight goes on, the exit portal lets nobody through and no dragon can be summoned.
- Weapons from these bosses are rolled as a boss's: better than anything crafted of the same
  material. Needs Slop Core 0.30.0.
- An armor trim for each of the six bosses, with a smithing template that can be copied for six diamonds and a
  netherite ingot. One in four of a boss's loot bags holds its template. With Slop Armor each does something.
- Bosses can call creatures into their fight: in waves, out of a portal that players can destroy or out of
  the ground. What comes, how it moves and what it does are data files. The placeholder boss shows it;
  no other boss does it yet. Each further player adds 50% to a wave and to a portal's health. New commands `/slop_bosses called` and `called end`. Needs Slop Core 0.29.0.
- A creative tab with a spawn egg for each boss.
- A boss drops one set of loot, for whoever takes it, and everyone who took part gets a loot bag of their
  own. What is in it is luck. This replaces the set of drops for everyone with 10% of the damage
  (`reward_min_damage_percent`), which is taken out of older configs. New setting `weapon_drop_percent`.
  Needs Slop Core 0.28.0.
- On every boss the blows of several players all count. Before, one player's hit blocked everybody's
  for half a second. Each further player adds 50% health to a boss, to Bula and with Slop Combat too.
  Config version 2: a file that still has 75 there with Slop Combat gets 50.
- Other Slop mods know who is possessed, so nothing they wear acts for them.
- Nothing throws players about or takes them through walls while they are in a boss's fight, such as
  Slop Armor's trims. Rolls, ender pearls and chorus fruit work as before.
- An order between the bosses: scenes can't bring Aveline or Ondine before three great horrors of
  different families have fallen, Morwenna before both of those, or Celophane before the Ender
  Dragon. A player who is near learns why. Data packs can change it.
- `/slop_bosses spawn <boss>` summons one: Aveline, Morwenna, Celophane, Ondine, Frater 474 or Bula.
- What they share: an arrival in which they can't be hurt, phases, a weak state, a boss bar, more
  health for a group, no despawning, and the way
  back to their place when nobody is left. A fight goes on after a restart.
- Frater 474 has his look, with his two shadow brothers. His attacks are still to come.
- Celophane casts quick lightning: a ring warns while her hand rises from below, then a bolt strikes. Later
  she conducts rows of them with both hands. No fire, no block damage.
- Celophane moves with the same calm grace in everything she does: how she changes phase, raises her hands for
  Doom, loses them and falls, opens her face for the beam, and turns from a hit. No move of hers breaks off
  into the next any more.
- Celophane has two further looks, `veil` and `cosmos`. Each does everything she does in a way of its own, at
  the same moments, and can also rise into the sky, come down again and seem to die. Their arms are the looks
  `arm_veil` and `arm_cosmos`. Her fight doesn't use any of them yet; `/slop_bosses look <name>` shows them.
- Celophane is as bright from afar as from near: fog no longer swallows her head. Blindness still hides her.
- Celophane's rings no longer cross the view right before a player's eyes, and they don't jump as she dies.
- Celophane's fight is a data file now, as Morwenna's: `data/slop_bosses/boss_fight/celophane.json`. She plays
  as before, and what owners changed under `doom` and `lightning` in `config/slop_bosses.json` still counts.
  New choices, off as she comes: blades count against her hands, and Doom kills after a time.
- For makers of fights: attacks that come during another, parts of the body as targets with hits of their own,
  and `off` to switch an attack off.
- Celophane's fists come out of the Wound, a golden tear into another time: she reaches into one beside her,
  and a ring that shuts on the ground shows where the fist comes down. It is stuck for two seconds, and
  hits on it hurt her. Other bosses can use Wounds too: `slop_wound` files, `WoundAttack`, and
  `/slop_bosses wound` to look at one. A barrage of fists is ready but switched off.
- Below 66 % of her health Celophane's volley ends with two uppercuts out of the ground, which throw up whoever
  stays in their rings. Then both fists are stuck for 7 seconds, limp and open to every blow. Players and
  server need the same version (`bosses_18`).
- Bula has his model, twenty blocks tall. He hovers and wanders, comes down to the ground in his
  weak state, and has the animations for his staff, throw, binding and possession, which the fight
  will use.
- Bula wears what this world does to him: half faded and frayed as he wanders, and in his fight his
  surface breaks and flakes away. His nine instruments are dull until each wakes. He moves more slowly and
  heavily, and his arrival, weak state and death are new. `/slop_bosses bula` tries it.
- Bula has his fight: nine attacks, one for each instrument, a binding, and possession for groups.
  From the second phase on they come in pairs. He comes into the Overworld by himself, very rarely,
  and leaves an enchanted book and bottles o' enchanting besides the usual drops.
- A shared engine for the attacks of bosses. Bula was the first to use it. A data file per boss says
  which attacks it has, when each comes and how hard it hits. Data packs can change parts of it, and
  so can a server's owner in `config/slop_bosses/fights/<boss>.json`. Operators are told in the game
  about a file with a mistake.
- A boss's file can say what speaks for an attack: how near and how close together players are, their health, who
  heals, shoots, hides or is down, lost followers, the space around it. The best move is then likely, never
  certain, and one that waits gets likelier until it must come. Attacks and scenes can belong to a share of
  the boss's health, once or again and again, and phases can start anywhere. `/slop_bosses attacks why` tells the
  reasons. No boss of ours uses it yet, so all fights are as before.
- Morwenna is on that engine too, and fights as before. Her numbers moved from `config/slop_bosses.json` to
  her own file; what an owner had changed there still counts.
- `/slop_bosses move <attack>` starts an attack, and `/slop_bosses attacks` says what a boss could do
  now and why it chose the last one.
- What players carried when Doom takes them falls straight down from the hole, not far and wide.
- Large bodies have several hitboxes that move with them.
- Numbers are in `config/slop_bosses.json`.
- `/slop_bosses reset`, for admins: clears what players built in an area such as the End's main
  island, after a preview and a confirmation. Only Celophane's arrival does it by itself.
- From now on the mod remembers which blocks players placed.
- Celophane has her model: she bows in her weak state until her face is in reach, takes her
  farewell before she dies, and has the animations for her Doom, which the fight will use.
- With Slop Combat they have a stagger bar. Without it, everything else works.
- Force fields, places that pull, push or lift, for the fights to come. `/slop_bosses field place slop_bosses:doom` tries one.
- Followers: creatures that fight beside a boss, take turns, and can be revived. The placeholder
  boss has two for trying them out.
- The world remembers which of these bosses were slain, and each player which fights they were in.
- A data pack can gate a boss: a scene that would place one doesn't start while
  `<namespace>:spawn/<boss>` is closed, and players near learn why. The command is never gated. No
  gate comes with the mod.
- A great beam's marking on the ground has a gold border, light that runs through it and posts
  of light to be seen from within.
- Great beams: a slow charge, a silence, a thin line and a column that sweeps, with the struck ground marked from the start. `/slop_bosses beam`, and a scene step.
- A black hole with a turning disk for fights to come, violet and gold for Celophane, drawn without
  shaders: `/slop_bosses hole`.
- Celophane arrives when the first Ender Dragon dies: the sky breaks, her face looks through the
  hole and opens, and a beam 64 blocks wide falls out of it over most of the End's main island. It
  clears what players built there, chests included. The shadows of the obsidian towers and the
  island's rim are safe. Then she comes down. `config/slop_bosses_arrival.json` switches it off.
- A shard of the sky calls Celophane back: used twice on the End's exit portal, after a warning to
  everyone on the island. One lies there after her first visit, also in worlds whose dragon died long
  ago, she leaves one when she is defeated, and the one that was used comes back after a lost fight. After a
  won one she rests for a day of the game: `celophane_pause_days` in `config/slop_bosses_arrival.json`.
- When nobody who fought her is left, Celophane goes back behind the sky if she came by herself or was called.
- Scenes, for entrances: `/slop_bosses scene` and data pack files.
- A sky that breaks like glass, as a scene step, from code and with `/slop_bosses sky`. The clouds
  fade away while it is broken. The scene `slop_bosses:sky_break` shows it.
- Morwenna dances: waves of her hands call pillars of black flame rimmed in red-orange, each warned of by a circle.
- Morwenna leaves those who crowd her: she sinks into her pool and rises from another, and the pool
  she left stays dangerous for a while.
- The three nuns at Morwenna's feet fight for her: fire, a slowing grasp and a thread that shields
  her. They can be felled, and she raises them again.
- Possession, for the fights to come: a player's body attacks the others for a few seconds, with
  their weapon and their health, while they look on. `/slop_bosses possess` tries it.
