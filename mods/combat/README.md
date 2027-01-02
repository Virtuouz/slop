# Slop Combat

Light and heavy attacks, one weapon or a pair, rolls, blocks, stamina and boss stagger bars.

For Fabric on Minecraft 1.21.1. The server and every player need it. A player without it is told
what to install when joining. Fabric API is required, and the Slop core is included.

The agreed design is in [combat-and-weapons.md](../../docs/combat-and-weapons.md). Attacks are being
rebuilt as [moves](../../docs/combat-engine.md). [Swords](#swords) are the first to fight with them;
every other weapon swings as described below.
The [weapon animation audit](../../docs/animation/weapon-needs.md) separates
current Combat settings from proposed axe, polearm, ranged and paired moves.

The trial hammer’s wheel and sprint-jump vault follow your own jump.
Their [air phase](../../docs/combat-moves/landing.md) waits for your feet
to reach ground or water before playing the landing.
## Knight shield trial

Run `./gradlew :testbed:runClient` from the repository root. Enter a disposable
survival world with commands enabled. Give yourself both items and equip the
sword in the main hand and the marked shield in the off hand.

```mcfunction
/give @s iron_sword
/give @s shield[custom_data={slop_knight:1b}]
```

Ordinary shields keep the current game. Hold **right mouse** to guard. Hold
the direction before impact. Press **left mouse** during guard to use an earned
counter first. Otherwise tap with no movement key to bash, W to advance or
A/D to sweep. S alone has no attack. On diagonals W or S wins.
Hold Shift on the ground to plant your shield. Attack while planted to trip,
in the air after Space to slam, or while holding Ctrl to charge. Hold guard
and press **2** for Ram or **3** for Stand Behind Me. Lower the shield early
to release the wall. The usual ability tiles show both cooldowns. Release
guard to use the normal sword chain or Passing Cut. Use F5 for the drawn moves.
The marked pair follows your main arm setting. First person keeps the standard view.

Set `knight_tempo` in `config/slop_combat.json` to a number from 0.6 through
1.0. The default is 0.8. The round-seven sword chain hits at 7.5, 17.5,
26.25 and 36.25 ticks if linked immediately. Keep the shield raised through
the hit when using a shield attack or a counter.
Raising, blocking, effect durations and ability cooldowns keep their own clocks.
The table gives timing at the default tempo.

Stand behind a teammate on the same scoreboard team to receive cover. With
PvP disabled any other player can take cover. To hide the OPEN ring and
dropped guard set `show_open` to `false` in `config/slop_combat_client.json`.

| Rule | Default |
|---|---|
| Timing | 20 ticks/s, intervals below exclude the end unless marked inclusive |
| Guard | Immediate, 180° front, rearm after 10 ticks down |
| Perfect guard | Through tick 7 inclusive from server raise, no stamina cost |
| Ordinary catch | 0.5 × min(40, 5 × hit share + stopped damage) × armor cost, limited to remaining stamina. Same attacker normally counts once in 10 ticks |
| Braced walking | 60% W, 45% sideways, diagonally or back |
| OPEN | 30 ticks (1.5 s), no attacks, ×1.5 damage, 4-tick flash, fading broken ring and lowered arms, no renewal |
| Repeat shield contacts | Push only for 80 ticks (4 s) since last bash, sweep or advance against that victim |
| Perfect, none or W | Push 2 blocks forward |
| Perfect, A or D | Lead 1.6 blocks sideways and 0.4 behind, turn away |
| Perfect, S | Pass to 1.6 blocks behind |
| Perfect, arrows and bolts | Return at incoming speed along look. Piercing shots bypass guard |
| Bosses and big mobs | 15 stagger points instead of opening or displacement. Big starts at width 1.4 or height 2.5 blocks. Existing boss parry eligibility applies |
| Shield attacks | 25 ticks recovery, 3-block high contact band, no direct damage |
| Bash | Tick 9. Nearest in 1.8 blocks, 70° arc, 0.4 push |
| Advance | 3 steps at ticks 9, 17 and 24 over 2.5 blocks, 1.55 reach, 130° arc, 0.5 final push |
| Rim | Tick 10. 2.2 reach, 110° arc centered 45° to chosen side, 0.55 push |
| Counter | Attack within 19 ticks (0.95 s) of a catch. Single use, same raised shield and weapon, 19 ticks recovery. A new catch grants another counter |
| Sword thrust after ordinary or frontal catch | Tick 18. 4 reach, 42° arc, nearest |
| Sword cut after A/D | Tick 10. 3 reach, 120° arc centered 90° to caught side |
| Sword turning cut after S | Tick 10. 3 reach, 150° arc centered 180° behind |
| Sword counter contact | ×1 attack damage before OPEN, 5 stagger, 1 weapon wear per successful swing |
| Slot 1 | Passing Cut |
| Cover | 3 blocks, 100° behind, line of sight. Front melee ×0.5. Projectile face 1.6 × 2 blocks, 0.55 ahead |
| Cover cost | Ordinary shield cost per interception. Arrows use speed × base damage rounded up, other projectiles estimate 4 damage |
| Slot 2, Ram | 7 blocks accelerating over 26 movement ticks, turn up to 3°/tick, 12 s cooldown. First enemy carried, others pushed 1.3 aside |
| Rush contact | From tick 15. A close target can delay travel during the wind-up. 1.35 reach, 135° arc. Stops at a wall, a drop over 3 blocks or a big target. Wall impact opens the carried enemy for 1.5 s |
| Slot 3, Stand Behind Me | Up to 4 s stationary, 3 × 2.5 blocks, turn up to 3°/tick, 22 s cooldown |
| Wall | Stops frontal blows and shots. Explosions and piercing shots ×0.5. Five ticks after early release, pushes 2 blocks in a 130° arc within 2.5 blocks |
| Crouch | Fixed position. Low rim at tick 20 trips for 1 s, reach 2.25, 120° arc |
| Jump | Drive 0.32 forward and 1 down, knock down and OPEN on the ground during ticks 18–23, reach 2.5, 160° arc |
| Sprint | 4 blocks in 15 movement ticks, runs over ordinary enemies for 1 s, same edge and boss stops as Ram |

The server reads shield geometry from `slop_combat/shield_move` and reads the
four weapon choices from `slop_combat/shield_partner/<moveset>.json`.
The light chain uses the generated knight graph. Fixed targets get a frontal counter. Counter arcs are measured
from the defender's facing at impact. A release or item change cancels the
counter. As for other trial attacks, test in open ground first. Advance
uses server movement with position updates for each step.

## Attacking

Holding a weapon is enough, there is no combat mode. Each tap of the attack key plays the next
attack of the weapon's combo and, at its hit moment, hits up to 16 enemies in its shape that you can
see (see below). Holding the key for 0.3 seconds does the heavy attack instead. Holding the key
longer doesn't repeat. It is the attack key as you have set it, and the use button is left alone.

You can tap up to six ticks (0.3 seconds) before the next attack window opens.
Until it opens the newest click replaces the previous one. A released tap is ready
immediately. Holding counts from the original down, including time in the buffer.
Rolling, being interrupted or changing weapons clears the waiting attack. A roll itself
still accepts a fresh press only near its end. Pressing earlier and keeping the key
down starts no attack. Where the movement ends before the weapon is
ready again (a roll after the hit, another item in the hand), a click counts, draws the weapon back
and swings as soon as it is ready.

- **Light attacks** cost nothing. A weapon with a heavy attack swings them when you let go of the
  key, one without swings at once.
- **Heavy attacks** cost 20 stamina, take longer and hit harder. The weapon goes back while you
  hold, heaves once more and strikes. A heavy attack ends the combo. Without enough stamina there is none: the bar
  shakes red with a low note.

- **The hit** comes early in the swing and the rest is follow-through. With a sword or a dagger a
  light attack hits within 0.1 seconds of letting go of the key, an axe 0.15 and a hammer 0.2. A
  heavy one hits after the hold: a dagger 0.15 seconds later, a sword 0.2, an axe 0.35, a hammer
  0.45.
- **Damage** is vanilla's own attack, so enchantments, armor, critical hits, sprint knockback,
  statistics and other mods' checks work as before. A swing costs durability once, however many it
  hits. Vanilla's sweep is off. Each light attack of a combo scales the damage a little, and the combo as a
  whole does what single swings would.
- **Speed** follows the weapon's attack speed, including haste and mining fatigue. There is no
  weak early hit: a new swing starts when the last one ends.
- **While swinging** you walk at 60% speed (the moveset's `move_speed`). Switching items, dying or
  changing dimension ends the swing and its slowing, and its hit is lost.
- **Enemies:** a swing takes along monsters, mobs that are attacking, and other players you can
  hurt. Neutral monsters, such as endermen, zombified piglins and piglins, count only while they
  attack.
- **Spared:** villagers, traders, animals and neutral mobs that aren't attacking, golems, your own
  pets, allies of your team, armor stands, boats and other things that aren't alive are only hit
  when you aim at them.
- **Mining** with a melee weapon from Slop Weapons is off. Tap to swing or hold for a heavy
  attack even when aiming at a block. With vanilla swords and axes a click at a block still mines
  it unless an enemy is where the swing would go.
- **Two or more players** on one enemy all do full damage. In vanilla they would take turns.
- Batting back a ghast's fireball happens at once, as in vanilla.

## Weapon abilities

Swords come with [Passing Cut](#passing-cut). The main hand can have up to nine abilities.
**1** is the weapon kind's ability. **2** through **9** are the item's own, in order of
named ability, keyed spell, other use effects and gem skills. An empty place
leaves its number to the hotbar. Rebind a key under Controls → Slop Combat to free its
number. The wheel, offhand swap and creative hotbar shortcuts still work.

Look to the right of the hotbar for the keys. The shade drains during a cooldown and the
edge lights up when ready. A ready ability can follow another straight out of a combo.
Switching weapons adds no delay. Each cooldown runs on while the weapon is put away.
A server can set `lock_abilities_on_swap` to `true` to restore the wait for other weapon
kinds. Only then does a padlock show during that wait.
A short red edge means you pressed too soon. Check the held item's tooltip for each ability's
effect and cooldown. In `config/slop_combat_client.json`, set `show_abilities` to `false`
to hide the signs or change `ability_size` (14 to 20 interface pixels, default 18).

For an ability named `mypack:thrust`, supply a square icon at
`assets/mypack/textures/ability/thrust.png` and translations for `ability.mypack.thrust`
and `ability.mypack.thrust.does`. A missing picture gives a plain diamond.
See [Abilities](../../docs/combat-engine.md#abilities) for the data files.

## Swords

A sword turns its edge into each cut, including Passing Cut.
A sword's attacks are drawn moves: the body, the arm and the blade follow one path, and the blade
hurts whom it passes. This goes for vanilla's swords, other mods' in `#minecraft:swords`, the sword of
Slop Weapons, and any other item with attack damage that no entry [names](#which-item-uses-which).

| | Tap 1: wrath cut | Tap 2: middle cut | Tap 3: high cut | Held: from the shoulder |
|---|---|---|---|---|
| Time at 1.6 swings a second | 8 ticks | 13 | 19 | 18.75 |
| The blade passes | tick 3 to 5 | 3 to 5 | 7 to 9 | 3 to 5 |
| Damage | 0.75 | 0.95 | 1.5 | 1.7 |
| Boss stagger | 5 | 5 | 10 | 15 |
| Knockdown | 10 | 10 | 20 | 20 |
| Step toward the enemy, at most | 0.7 blocks | 0.6 | 0.9 | 0.9 |

- **As strong as before.** The three taps take 40 ticks and do 3.2 swings' damage, as the three swings
  did, and the heavy cut costs, hurts, staggers and lasts the same. The last cut does more of it and
  the first less.
- **Reach is where the blade is.** An enemy may stand 2.5 blocks away, from middle to middle, for the
  first cut to reach it after its step; a swing took along what was 3.3 away. The first cut lands 4
  ticks after the tap, a swing's hit came after 2. Animals, villagers and pets are still only cut when
  aimed at.
- **A step ends where the blade has room,** about a block from whoever stands ahead, and never pushes
  into them. Ledges, walls and crowds stop it.
- **Clicks** can queue at 0.5, 3 and 9 ticks into the three cuts at normal speed.
  The windows still open at 6.5, 9 and 15 and the cuts still last 8, 13 and 19 ticks.
  A roll calls a cut off, except less than 2 ticks before the blade lands. Out of a sprint, the air or a roll the phrase begins with its
  first cut; a falling blow is critical as in vanilla.
- **What a hit sets off counts by the cut's damage,** where a whole swing is 1: effects, gems and
  spells that count hits get 3.2 a phrase instead of 3. For wear a cut above a swing counts as one, so
  a phrase wears a sword by 2.7 instead of 3.
- **Two swords** weave today's swings together, as [below](#a-weapon-in-each-hand), until pairs have
  moves of their own. A sword still stands, sprints and blocks as before.

### Passing Cut

Every item with the sword's moveset has Passing Cut in its first ability slot. Press **1** by
default. The player glides past the enemy with a flat cut that opens them on
the way and ends behind them, facing their back. The combo goes on from there with the blow that would have come next.

| | |
|---|---|
| Time | 22 ticks |
| The blade passes | tick 6.6 to 9.2 |
| Damage | 3.5 swings, a little more than the three taps together |
| Cooldown | 8 seconds |
| Passes | the first enemy in line within 2.5 blocks, if it is at most 1.5 wide, and ends 1 block behind it |
| Without that | a cut with a step of 3.2 blocks straight on, which ends before whoever stands there |

- **Woven:** press during a blow or another ability to start as that move ends. The glide takes no
  click of the phrase. From a stand, out of a sprint and after a roll it begins at once.
- **On the left** of the enemy, or on the right if the left is shut, for a left-handed player the
  other way round. It never goes through a wall, off a ledge, into water or lava, or through anybody:
  where there is no room beside the enemy or behind it, it cuts from the front.
- **Nobody is passed from the air,** and nobody whom the player may not hurt.
- **The view turns with the body,** by at most 20 degrees a tick, eased in and out, and the mouse counts
  on top at all times. `turn_look` in `config/slop_combat_client.json` turns that off: the view then
  stays under your control. With a lock, the camera waits while `LookTurn.turns()` is true,
  keeps the target and eases back from the direction the cut leaves you facing. With
  `turn_look` off, the lock follows as usual. The next blow goes where you look.
- **A roll calls it off;** its cooldown stays.
- **With a sword in each hand** the main hand's ability counts and looks the same, while the pair's own
  attacks still swing the old way.

At normal sword speed, weaving the cut in whenever ready adds about 13% damage against one
enemy in the [fixed-position test](../../docs/combat-moves/abilities.md). The glide can change
who is in reach.

The files are `slop_combat/ability/passing_cut.json`, `graph/passing_cut.json`, the path and clip
`passing_cut`, and the drawing [art/clips/passing_cut.py](art/clips/passing_cut.py).

The files are `slop_combat/graph/sword.json` and `sword_heavy.json`, the path and clip `sword`, and the
drawing [art/clips/sword.py](art/clips/sword.py). [combat-moves](../../docs/combat-moves/README.md)
says how the next kind of weapon gets there.

## A weapon in each hand

Put a weapon with a moveset into the off hand and both fight. Nothing to switch on.

- **Who:** any two weapons with a moveset. One-handed ones pair freely. A two-handed one in either
  hand needs the player's **grip** (the attribute `slop_combat:grip`, 0 unless something raises it)
  to be at least its moveset's `grip` (1), or the item component `slop_combat:one_handed` on that
  stack. Check **each** weapon. With Slop Weapons, Featherweight and Giant's Grip no longer
  roll, but both still work. Two ultra greatswords can pair with the effect on one and the gem
  in the other. They use the paired hammer motion unless a resource pack gives them their own.
- **Main hand only:** if either weapon lacks grip, a line above the hotbar tells you. You keep the
  main weapon's whole moveset. Changing either weapon so the pair no longer qualifies stops pending
  hits. Damage already dealt stays and the next combo starts over.
- **A shield, or anything you can use in the off hand** (food, a totem, a bow, a torch or another
  block) works as ever and is never a pair.
- **Attacks:** the light combo alternates the hands, the heavy attack uses both. A weapon's hits use
  its own damage, reach, enchantments, effects, gems and stagger, and wear its own durability. With
  both at once each does its share, not the whole.
- **Damage:** 15% more over time than one weapon (`dual.damage_bonus`). Each hand's hits count by
  that weapon's own numbers, so a weak weapon in the other hand lowers the pair's damage, and no
  pair does more than 15% above its stronger weapon.
- **Speed** is the average of both attack speeds.
- **Blocking** prevents 40% instead of 60% (`dual.block_reduction`). If the weapons themselves block
  better, such as those of bone, the average of both counts.
- **Gems:** a hit sets off only the gems in the weapon that lands it. What gems and effects do on
  other occasions (a block, a roll, being hurt, Blood Debt holding damage back) stays
  as with one weapon: effects act from the main hand, gems from both. Numbered abilities always belong to the main hand.

Without a file the pair's combo is the two movesets woven together: main, off, main, off, then the
third attack of each together (wrapping around shorter combos). The main hand sets the timing
and step of a shared blow. On a heavy attack each strikes its own heavy, or the off hand's third
light if it has no heavy. A narrow thrust can miss an enemy the other blade sweeps up.

Attacks that [move you](#steps) do so in a pair too, and a [full combo](#full-combos) earns what the main
hand's moveset says.

### Pairs in data packs

`data/<pack>/slop_combat/dual/<name>.json` gives some pairs their own combo. For example,
`data/mypack/slop_combat/dual/sword_and_dagger.json`:

```json
{
  "main": { "items": "#minecraft:swords" },
  "off": { "moveset": "slop_combat:dagger" },
  "priority": 0,
  "speed": 1.0,
  "move_speed": 0.6,
  "combo_reset": 1.0,
  "light": [
    { "hand": "main", "attack": { "shape": { "type": "arc", "reach": 3.0, "angle": 100 }, "hit_at": 0.45, "hit_ticks": 2, "duration": 1.0, "damage": 1.0 } },
    { "hand": "off", "attack": { "shape": { "type": "line", "length": 2.8, "width": 1.0 }, "hit_at": 0.4, "hit_ticks": 2, "duration": 0.8, "damage": 0.8 } },
    { "hand": "both", "attack": { "shape": { "type": "arc", "reach": 3.2, "angle": 120 }, "hit_at": 0.5, "hit_ticks": 3, "duration": 1.3, "damage": 1.3, "stagger": 8 } }
  ],
  "heavy": { "shape": { "type": "arc", "reach": 3.2, "angle": 140 }, "hit_at": 0.55, "hit_ticks": 4, "duration": 1.5, "damage": 1.7, "stagger": 15 },
  "block": { "angle": 120, "reduction": 0.4 }
}
```

- `main` and `off`: each either `items` (an ID, a `#tag` or a list) or `moveset`.
- `light`: 1 to 16 attacks, as in a moveset, each with the `hand` that strikes: `main`, `off` or
  `both`. An attack's `damage` only shares the pair's damage out between the hits: the engine scales
  them to the 15%.
- `heavy` (none), `block` (the main hand's angle with `dual.block_reduction`), `speed` (a factor on
  the average attack speed, 1), `move_speed` (0.6), `combo_reset` (1), `full_combo` (none), `moves` (none).
- `ability` (none): the ID of the base ability of this kind of weapon, a file in `slop_combat/ability`.
  A moveset takes the same field. [The engine's contract](../../docs/combat-engine.md#abilities) has the
  format of abilities and of the states they give. The sword's moveset has [Passing Cut](#passing-cut).
- `moves`: `light` and, if there is one, `heavy`, each the ID of a move in `slop_combat/graph`. The pair
  then does these instead of the attacks above. A moveset takes the same field, and the sword's has
  it. With legacy profiles a missing move leaves the attacks above in place.
  [Version 2](#move-profiles-for-pack-authors) refuses the incomplete style.

The file that names both hands most exactly wins (an item over a tag over a moveset), then the
higher `priority`, then the ID in alphabetical order.

## Combat camera

Set `"combat_camera": true` in `config/slop_combat_client.json` to try it. It starts off, also
with older files. F5 still changes view. From behind you look over your right shoulder. Walls
bring the view closer. The small cross shows the first thing along your aim, out to 64 blocks.
Arrows still fall and spells keep their own paths.

- **Z** follows the enemy closest to your aim in either first person or the rear view. Look
  within 45 degrees of a visible enemy up to 32 blocks away. Distance counts from your eyes to
  the edge of its body. Other players are left out.
- Hold a movement key and tap **M** to switch in that direction on the screen within
  the same cone. M alone goes right and wraps. Two gold marks show which one you follow.
  Change both keys under Controls, Slop Combat.
- **Z again** or a mouse flick of 25 degrees in half a second lets go. Smaller movements
  shift your aim briefly, then the view eases back. Turns set by the server do not count.
  A wall stops the turn and hides
  the marks at once. After six ticks without sight, or beyond 40 blocks, the lock ends.
  It also ends when the enemy dies or stops being an enemy, when you die, go down, sleep,
  mount up, open a screen, change worlds, spectate or switch to the front view.

Aim at a boss’s hand or another part that takes damage to follow its centre. The rear
view frames that part by its own height. If it goes away, becomes invulnerable or
passes the lock’s limits, the lock tries another visible target near your aim.
If it finds none, a message appears above your hotbar.

At close range the rear view lifts and moves farther to the side. For tall enemies it
backs away and drops. It uses the height of the body, the eyes or the point you follow,
whichever stands highest. Above four blocks, each extra block adds 0.55 blocks of distance
up to 17 extra blocks. Walls still come first. In tight quarters or right under a giant
you may only see part of it. The sight stays on your aim as the camera moves.

Only your look turns. How far a blow can turn and what it hits stay up to the server.

### Trying a camera for one move

With the combat camera on, sprint and tap with the
[trial hammer](#trying-the-large-hammer-drawing). From behind, the view rises
and pulls back for the height and travel of the vault. In first person, the
hand and world views widen to 105 degrees if narrower. You keep your aim
and perspective. Walls can shorten the pullback and a swing behind your eyes
can still leave the frame. The front view stays unchanged.

For a big move, put `big=0` in the kit move's `markers` dictionary. The
presence of `big` in the version 2 support art's `cosmetic` map selects
`wide` for the whole node. Unmarked moves keep the usual view.

To override a move, join its graph ID and node name with `#` in
`config/slop_combat_client.json`. The map starts empty. For example,
keep the raised rear camera but skip the wider first-person view with

```json
{
  "combat_camera": true,
  "move_cameras": {"sketch:cut#s1_sprint": "rear"}
}
```

- `off` skips both changes for that move.
- `rear` raises the rear view only.
- `wide` gives both defaults above.
- `shoulder` remains an explicit override for players who want to cut
  to the rear view while in first person.

Without a separate first-person drawing, both arms follow the body drawing.
The client shifts them and the weapon together to fit a broad head beside
your aim. The actual hit path stays unchanged. Try the
[vault study](art/README.md#derive-the-first-person-view).

## Drawing a bow

With Slop Weapons, hold use to draw a bow. The arms follow the grip and
string, also for other players. As the bow rises, the arrow lines up with the
crosshair at 20 blocks. Keep the bow in the main slot. Your main hand draws
the string to your cheek while your other hand carries the bow. If that
hand holds an item, it lowers the item and takes the grip as you start to
draw. Walking and shaking move the hands around the sight line.
Arrows still drop in flight. Release at full draw for extra damage and 10 stagger
on the first hit. Holding past full draw costs one stamina per tick. When you cannot
pay, the bow lowers without firing. Roll to cancel the draw. Keep holding use to draw
again as the roll ends. With `drawn_animations` off the game supplies the pose.

A longbow has a stance of its own: feet wide, side on, the string by the ear. The bow goes out from
there with the weight of the body behind it, and tips forward in the hand once the arrow is gone. Which
stance a bow has is `DrawnBow.Stance` in the core, which its item tells.

## Rolling

Press **R** (changeable under Controls, "Slop Combat") to roll the way you are moving, or backward if
you stand still. It costs 25 stamina by default. These are the standard roll rules.
A pack can give a weapon [its own roll](#roll-responses-in-a-version-2-profile).
No shipped weapon rolls in the air.

- **No damage for the first 0.3 seconds**, 6 server ticks from when the server accepts the roll.
  After that hitboxes count as normal. No attack is excepted: only the void and `/kill` get through.
- A hit kept off this way does nothing at all: no knockback, pull, fire, frost, harmful effect,
  armor wear or hurt sound. Projectiles fly past, and a poison cloud or burning ground you are still
  in affects you as soon as the protection ends. What already burns or poisons you goes on, without
  damage for those ticks.
- The roll takes 0.4 seconds and goes 3.5 blocks, faster than a sprint. Another can start 0.4 seconds
  after it. You can't attack or steer until it ends.
- **A swing** is called off by a roll up to 2 ticks before its hit. Pressed later, the roll waits
  for the hit and then starts. The body goes into the roll from whatever pose it is in. Light hits
  come so early that this means a roll pressed in the same tick; a heavy swing has longer.
- **Where:** from the ground, water or lava, also just after stepping off. Not while a screen is
  open, riding, sleeping, gliding, flying or using an item. It lowers a raised shield.
- **Terrain:** walls and steps count as when walking. Over an edge you fall, with normal fall damage.
  On ice you slide on a little at the end. In water and lava you get 60% as far.
- **Armor** changes nothing, unless Slop Armor makes it [light or heavy](../armor/README.md#weight),
  which only changes the cost. Whatever slows you shortens the roll as much. Speed doesn't lengthen it.
- The view sinks a little in first person, unless view bobbing is off. Others see dust or a splash
  and hear a rustle.

### Two daggers

Hold a dagger in each hand and roll through an enemy. The roll cuts once per body,
even if you never tap Attack. A wall can stop the blade. If you roll through a hostile
blow, listen for the chime and watch the blades flash. Aim before the roll ends.
The dash starts automatically and cuts again on its way through. For instance, roll
back from a zombie while keeping it in front of you.

The dash takes the line of your look at launch. A moving target can dodge it.
With room to pass, you finish behind the target and turn to face it. The camera
follows unless you disable `turn_look`. Walls and drops can shorten the step.
Guard or changing weapons interrupts it. The dash adds no protection or stamina
cost. The tumble, paired cut, chime and flash are placeholders for K2.

### Roll timing on a delayed link

Your movement and camera start locally. Protection starts when the server accepts
and pays for the roll, including any wait for a committed blow. By default a hit
after acceptance on that tick or at ages 1 through 6 is protected. Age 7 is exposed.
A quick second roll halves the duration, rounding down. Zero protects nothing.
A guard ends protection immediately. A hit earlier in that tick keeps its outcome.

Both clients receive the same inclusive server ticks from
`ClientRuns.protection(player)`. Check `covers(serverTick)` on that clock.
The server tests the hit when it resolves, with no rewind to the key press.
The roller can already be moving while the request travels to the server.
An observer starts the pose once, from the remaining time in the snapshot.

### Perfect dodge hook

A paid roll can earn one `perfect_dodge` confirmation. Any weapon can earn it.
A near miss, a bare immunity check, a hazard or an ally earns nothing. The
server checks the whole protected span, including a second roll's shorter protection.
It checks the hit against other immunity and the damage cooldown before issuing the grant.
The first qualifying contact wins. A projectile must actually intersect on the game's
clipped flight path. It still flies through. The check uses base impact without rolling
critical damage or applying enchantments. Packs can add direct boss attacks to the
`#slop_combat:blows` damage type tag. Keep lingering hazards out.

`Rolls.perfectDodge(player)` and the owner's `ClientRolls.perfectDodge()` return the
same kind of read-only `EvadeGrant` or null. The number identifies the paid roll.
The attacker's entity ID is a cue only. The grant lasts through the later of the roll
exit and final protected tick (age 8 by default), within this life and world, until
replaced by a paid roll. Guard stops further interceptions immediately. A dodge already
earned keeps its original expiry. The client counts the grant's age from receipt of the paid roll reply.
This keeps the outward trip from using up the response before it arrives.
Only the server can award or spend it. A stalled return link can still delay a cue.
The server checks the original grip and consumes the grant before starting the
response. Neither stroke uses the armor trim reserved for the next swing.

## Stamina

You have 100. It comes back at 20 a second, starting a second after you last used some. Only that
refills it: leaving the game, dying, changing dimension and switching weapons don't. Creative mode
uses none. A small bar below the crosshair shows it while it isn't full, with a mark at the cost of
a heavy attack. Below the mark the bar turns dull.

## How it looks

Swings, rolls and blocks have poses in first and third person, also for the other players you see.
A swing's pose is made from the attack's own numbers, so a moveset from a data pack looks right
without any art:

- **Which movement:** a `line` thrusts, a `circle` around you spins and one in front of you slams,
  and an `arc` sweeps from one side to the other. A narrow arc (up to 60 degrees, or 100 for a heavy
  attack) chops down from over the head.
- **Which way:** the light combo goes there and back. A backhand rises, a narrow arc falls on the
  slant, and a heavy attack comes down from high with the body behind it. Standing still, you step
  into a hard hit.
- **When:** the blade passes the enemy at the hit moment, and stays there for a moment. That moment
  changes nothing about the timing.
- **How heavy:** slow weapons and two-handed ones wind back further, strike later and bounce where
  they stop. A dagger is quick and close.
- **Holding** the attack key draws the weapon back for the heavy attack. Others see it too.

A `pose` in an attack changes this, see [Movesets](#movesets). During a swing only the hands and
the weapon move in your own view. [Passing Cut](#passing-cut) can also turn the view. A roll
takes your hands down, and others see you tumble. Hitboxes never change with a pose. A shape that
another mod adds, a weapon being eaten or drawn like a bow, and a player in a state without a pose
all move as in vanilla.

### Drawn animations

[Whole-body turns](art/README.md#turn-around-a-joint) let pack authors pitch,
roll and yaw a move about the hips, feet or a hand. The drawn pose and
weapon path rotate. Collision stays
upright at the player's accepted position. A version 2 move can also
[turn its target with the body](#taking-hits-in-a-drawn-pose).
The camera follows the usual look.

A resource pack can draw how a kind of weapon moves, instead of the worked-out poses: with the whole
body, bending elbows, knees and waist, a stance, and feet that stay where they are set down. The own
view then shows the arms too, as the plain blocks they are, with the grip square through the fist. A weapon
stands upright there as the game shows it, points outward as it strikes, and comes back up. It never
changes what an attack does or when. Swords and hammers are drawn, also as pairs, in
`assets/slop_combat/slop_combat/animation`. `sword.json` is a good one to start a new kind from, and
`hammer.json` for one that takes both hands.

The file is `assets/<namespace>/slop_combat/animation/<name>.json` and belongs to the moveset
`<namespace>:<name>`. So a new kind of weapon needs a moveset and this file, and no code. The pack in
[src/gametest/resources](src/gametest/resources) does it with a glaive on the golden shovel: a stance,
a combo of two and a thrust as heavy attack, in three small files.

| Part | What it is |
|---|---|
| `light` | The light combo: a list of attacks, each a list of keys. The only part that must be there |
| `heavy` | The heavy attack's keys. Without it, the last light attack's |
| `forward`, `back`, `left`, `right` | In place of an attack's list of keys: one list for each of its [choices](#steps). One that isn't drawn looks like the first of these that is |
| `ready` | The pose of standing with the weapon in peace |
| `fight` | The pose of standing in a fight, until 5 seconds after the last blow. Without it, `ready` |
| `sprint` | The pose of carrying it in a sprint. Without it, `ready` |
| `block`, `perfect` | The pose of blocking, and the jolt of a perfect block |
| `weight` | How heavy it is, 0 to 1. The heavier, the further the body goes ahead of the weapon, the less the weapon slows between two attacks, and the further it lags behind the view as that turns. 0.35 without it |
| `pair` | The same parts once more, for one in each hand. `light` are then the main hand's attacks, `other_light` the other hand's, and `both_light` those of both at once |

A combo is one movement. Its attacks go over into each other, so draw the end of each on the way to
where the next one begins: what follows through after one hit is already what gathers for the next.
The weapon slows down between two strikes, but never stops. The last attack goes over into the
first, and if none follows, the rest of the swing runs out into the stance.

A key is a pose with a time, `at`. The time is told by the attack: `0` is where the strike begins,
`1` the hit and `2` the swing's end. The strike takes 3 ticks, or less if the hit comes sooner, so
it is fast with every weapon. A slow or heavy one is led around for longer, which `hit_at` and
`hit_ticks` of its attack say. At `0` the weapon should be furthest from where it hits, or the
strike begins too early. The hit is exactly at its key. All other times only say in which part and
in which order the keys come: until `1.3` the weapon flies on, and from there to `0` of the next
attack it is led around. How far it is from key to key says when it passes them. A held heavy attack
is drawn back from `-1`, the stance, and waits at `-0.25` until it is let go. In a pose, everything
is seen from the player and mirrored for left-handed ones: to the weapon's side, up, and forward.
Places are in the player model's pixels, 32 to a player's height, up from the ground. What a pose
leaves out stays as in the stance, and what a key leaves out moves on from the key before to the one
after.

| In a pose | Meaning |
|---|---|
| `hips` | How far the hips are moved from standing straight: side, up, forward |
| `turn` | How far hips and chest are turned to the weapon's side, in degrees |
| `lean` | How far the chest leans forward and to the weapon's side, in degrees |
| `spin` | How far the whole body has turned about itself with everything it holds, to the weapon's side, in degrees (-720 to 720). A whole turn is where it began: the next attack goes on from 0. The view and where the player looks never turn |
| `hand`, `other_hand` | Where the hands are. Elbows follow by themselves, and rise where the wrist would have to turn too far. An arm reaches about 9 pixels from the shoulder |
| `front_foot`, `rear_foot` | Where the feet are when standing. The front one is across from the weapon. Knees follow |
| `blade` | Where the blade points: degrees to the weapon's side, and up. Past 90 it points back over the head |
| `flat` | The direction in which the picture's front faces. Best left out: in an attack the striking side, which is the lower right one of the weapon's picture, then leads by itself. Between two strikes it turns over spread over the whole way, as the wrist has it easiest |
| `other_blade`, `other_flat` | The same for the weapon in the other hand, of a pair |
| `hold` | Where the two hands hold one weapon: the main hand, the other one, and how much the other one holds on, 0 to 1. Places are parts of the way from the grip to the tip, below 0 toward the other end |
| `view_hand`, `view_blade`, `view_flat` | The main hand and its weapon in the player's own view. `view_hand` is in blocks from the eyes |
| `view_other`, `view_other_blade`, `view_other_flat` | The same for the other hand |
| `aim` | How far the upper body follows the look, 0 to 1 |
| `drag` | How far to lower a trailing blade to the ground, from 0 (usual) to 1 (rests on its back). Seen from outside |
| `walk` | How much walking shows in legs and hips while the body moves, 0 to 1. At 0 they stay as drawn. 1 without it |

For a drawn first-person pose, `wrist_degrees` in `config/slop_combat_client.json`
sets how far a weapon may tilt from square to the forearm. The default is 28 degrees.
Use 0 for square or 90 to allow the full range. This applies to both hands.
A move with [arms derived from its body](art/README.md#derive-the-first-person-view)
uses the drawn elbows and grip directly.

The legacy swing solver prefers an elbow below and behind its fist on the
same side of the chest. It plans the forearm's path through the movement
and plans again after an interruption. Tests check the stock drawings at
the default setting. For an arm that crosses the chest or turns back
toward the player, try a move with derived arms.

Feet and hips go ahead of the chest, that of the hands, and those of the weapon, by themselves. What
is hit stops the weapon for a moment in the attacker's own game.

For `drag`, the held model supplies a `BladeModel` outline. The blade turns about the fist,
edge up, until its back touches a collision shape along its length. This can be the lip of a
step nearer the player than the tip. The ground under the feet alone would leave it hanging
when you walk uphill and buried when you walk downhill. Set `drag` to 0 as the blade lifts for an attack or
block. It fades out in the air. A model without an outline keeps the drawn angle.

Walking, sprinting, sneaking, jumping and landing are added to the pose. Whatever begins goes on
from the pose and the speed the body has. A long blade stays above the ground, and rolling, the
weapon lies along the line the body tumbles around. How people really fought with such weapons, and
what follows for drawing them, is in [docs/combat-sources.md](../../docs/combat-sources.md). A file with a mistake is reported in the log,
saying where, and its weapons use the worked-out poses.

What the hands really do decides, not what a weapon is made for. With both hands on a weapon, the
other one is on the shaft at all times, the arms bend to reach it, and it slides along where they
are too short. If something makes the weapon one-handed, or the other hand carries a shield or a
torch, the other hand goes to `other_hand` instead. Two weapons that fight as a pair move by the
`pair` of the main hand's. Without one, they use the worked-out poses.

Each player can turn drawn animations off for their own game with `drawn_animations` in
`config/slop_combat_client.json`. `turn_look` there (on) lets a move that turns the body to an enemy
it went past, such as [Passing Cut](#passing-cut), turn the view with it.

### Carry by context

Pack authors can add [stance loops](art/README.md#draw-a-stance) to a drawn weapon.
A moving carry follows the feet. It can change with sprint, sneak, takeoff, landing
or a shield, and use a different pose when the second hand supports a shaft or
holds another weapon. Guard uses the selected pose's block and perfect targets.
The same pose supplies separate own-view hand and blade channels. Attacks still
use their usual clips and return to the current carry.

Put ordered `rows` and named `poses` inside `locomotion` in the animation file.
A [version 2 binding](../../docs/combat-engine.md#context-stances) can instead
select the file and supply its rows. The first match wins. End with a default.
Key directions are private to the player. Use measured movement for a carry
that others can see. No stock weapon opts in. Omit the tables for the original
stance, breathing and arm swing.

### Trails and hits

A version 2 move can [cue Core effects](art/README.md#effect-cues) at a
clip tick, on a hit, at a blade contact or on a flight landing. The attacker and onlookers use the same
confirmed move and world sockets. A blow's optional `cue` names an effect
at the contact point. Turn down `trail` for timed cues and `sparks` for
contacts. Stock moves have no cues.

In the same file each player can set these from 0 (off) to 1 (full). Missing fields use the defaults.

| Setting | Default | What changes |
|---|---|---|
| `trail` | 1 | How bright a streak follows each drawn weapon |
| `stop` | 1 | How long your drawn swing holds on a confirmed hit, up to 29 ms for a light attack and 52.5 ms for a heavy one |
| `sparks` | 1 | How many sparks fly from the enemy |
| `shake` | 0.55 | A small vertical shift in first person. Distortion Effects scales it too. The view never turns |
| `reactions` | 1 | How far a mob's model recoils |

A trail follows the tip and part of the striking edge, which the held model gives with
`BladeModel.edge()`. For other models the game finds the edge in a square sprite, or takes the
diagonal from the grip. The trail ends exactly on the drawn weapon. Behind it, sudden turns of the
pose are rounded off. Only the sixteen closest players in front of the camera and within 32 blocks
leave trails. Beyond twelve blocks the strokes merge into one band and there are fewer sparks.
Beyond 32 there are none.

The moves of the new engine use the same styles and settings, but their trails follow the blade path
that the server strikes with, at least 32 places a turn, at any frame rate. They stay open however
long a weapon spins, go on from one attack to the next, and fade by themselves after a move ends or is
called off. A thrust, which moves the edge along itself, leaves a thin streak off the point instead,
with one or two finer lines beside it from Epic on. A thrown weapon trails along its own way, fainter
while it can't hurt. Sparks fly as the blade is seen to arrive, on the side of the enemy that it met.
The enemy also turns red, cries out and falls dead only then, though the server decides a moment
earlier. Your own pain never waits.
By default the weapon pauses on the first hit of an attack and again on blows that interrupt.

A resource pack can replace `assets/slop_combat/textures/trail/metal.png`, `bone.png` and
`arcane.png`. Time runs from the left to the right, the tip along the top.

A resource pack chooses the look by ID under `assets/<namespace>/slop_combat/trail/`.

| File | Example contents |
|---|---|
| `style/steel.json` | `{"width":0.44,"ticks":2.2,"opacity":0.48,"profile":"split"}` |
| `rarity/rare.json` | `{"style":"example:steel"}` |
| `named/moon.json` | `{"style":"example:eclipse"}` |
| `style/eclipse.json` | `{"width":1.4,"ticks":4,"opacity":1,"texture":"example:textures/trail/moon.png"}` |

In the namespace `example`, this maps the rarity `example:rare` to `example:steel`.
A named weapon's mapping wins. Unknown or missing rarities use `slop_combat:common`.
The IDs come from Core's `GearMod.identity`. No gear mod is required. Crafted items stop at the
width, time, opacity and profile of `slop_combat:rare`. The material changes only color and grain.

Width is a fraction of the edge from tip to midpoint. Ticks are how long the streak lasts.
All three numbers must be positive. Normal styles allow up to 0.85 width, 4 ticks and 0.7
opacity. The optional `profile` sets the strokes. From Common through Legendary they are
`thread` (one fine line), `edge` (a clearer rim), `band` (the default), `split` (a band
and a second line) and `crown` (two extra lines). Only named weapons and bosses can have a style
with a `texture` or a larger one, up to 2 wide, 5 ticks and opacity 1. Bosses ask for any style
directly.
The first-person view reduces the sweep and fades it close to the crosshair. Reload the resource
packs with F3 + T after edits.

The trial scythe and hammer use the same item identities and profiles. The common
scythe keeps its silver threads. The wider profiles follow the sampled edge or drum
and can linger for up to five ticks. The scythe scores a furrow within 0.35 blocks
of the floor. Changing rarity leaves ground contact and hits alone. Use the
`rarity` argument to `art/trial/scythe/main/joint.py` with both trials staged
for the five scythes in the hotbar and the five hammers in the inventory.

The server sends one impact per enemy damaged in a swing. Direction, damage and knockback resistance
decide the recoil. The head and shoulders give way before the arms and hips. A reaction peaks after
two to three ticks and takes seven more to settle. Humanoids, quadrupeds and spiders keep their
normal foot motion. Vanilla has their legs fly apart when hurt, which is held back. Other vanilla
models compress and turn a little. Bosses, protected creatures and riders keep their own movements.
Custom renderers can use Core's `MobRecoil` to join in.

An enemy that flinches, staggers or ducks keeps its feet on the ground. Vanilla lifts everything it
knocks back, so the push is made stronger instead, by as much as the hop would have carried it
further on that ground. Strong level and rising hits lift as in vanilla. So does what Knockback or a
sprint adds, and all knockback in water, in the air or by anything but a swing.

Only the striker's own pose pauses. Attack timing, movement and hit detection stay the same.

### Body movements

Other mods can have a player's whole body do something, such as crawling hurt or kneeling beside
somebody. A movement is `assets/<namespace>/slop_combat/body/<name>.json`, and a resource pack can
replace it. Slop Downed brings nine; its `crawl.json` uses nearly everything here.

| Part | What it is |
|---|---|
| `still` | What the body does by the clock: `seconds`, `keys`, and `repeats`, which is `true` without it. The only part that must be there |
| `moving` | What it does by the way it covers: `blocks` for one round, and `keys` |
| `spent` | What it turns into as something runs out, such as the time on the ground: like `still` |
| `pose` | What all keys share |
| `blend_seconds` | How long the body takes to go over into it, 0.35 without it |

A key is a pose with `at`, from 0 to 1. What a key leaves out moves on from the key before to the one
after. What repeats needs no key at 1, as that is 0 again. What doesn't repeat stays at its end.
Everything goes on from the pose and the speed the body has, also when it is broken off.

Everything is seen from the player and mirrored for left-handed ones: to the main hand's side, up,
and forward. Places are in the player model's pixels, up from the ground.

| In a pose | Meaning |
|---|---|
| `hips` | How far the hips are moved from standing straight: side, up, forward |
| `chest` | How far the chest is turned: forward, to the main hand's side, leaning to that side |
| `waist` | How far the waist bends the chest from the hips: forward, to the side |
| `head` | How the head is turned: down, to the side, leaning to the side |
| `look`, `look_at_other` | How far the head follows the player's look instead, and how far it turns to the other player, 0 to 1 |
| `hand`, `other_hand`, `foot`, `other_foot` | Where they are. `foot` is the one on the main hand's side |
| `elbow`, `other_elbow` | Where the elbows point, as a direction |
| `knee`, `other_knee` | How far the knees point outward |
| `blade`, `flat` | Where the weapon points (degrees to the side, and up), and where its flat side faces |
| `laid`, `laid_at` | How far the weapon lies on the ground instead, 0 to 1, and where |
| `other_item` | How much is seen of what the other hand holds, 0 to 1 |
| `face` | How far the body turns to the other player and is drawn at a good distance, 0 to 1 |
| `touch` | How far the main and the other hand go to the other player's body, 0 to 1 each. Draw the hands as if that were 11 pixels in front |
| `clasp` | The same for the middle between the two, where their hands meet |
| `ground` | How far the body lies along a slope, 0 to 1 |
| `view_hand`, `view_arm`, `view_thumb` | In the own view: where the hand is, in blocks from the eyes, and where forearm and thumb point. `view_other_hand` and so on for the other hand |
| `view_blade`, `view_flat`, `view_item` | In the own view: the weapon, and how much of it is seen |

With `face`, a player may be drawn up to 0.4 blocks from where they are, with their name, items and
shadow, so that hands meet. With a wall or an edge in between they aren't. Nobody is moved, and
hitboxes stay.

A file with a mistake, or a movement without a file, is reported in the log once, and the body moves
as it would without it. `drawn_animations` turns these off too.

## Blocking

Hold **Guard** to block with a shield if equipped, otherwise with your weapon.
Assign it under Controls → Slop Combat. It starts unbound and works even when you
are looking at a door. You can still hold the use key with a weapon to block. A click that would do something else does that instead:
doors, chests, villagers and everything else you can use work as before, as do stripping logs with
an axe, and whatever your off hand holds (food, a shield, a bow, a potion).

| | Weapon | Shield |
|---|---|---|
| Damage prevented | 60% | 100%, as in vanilla |
| Normal hit knockback strength received | 40% on a partial block | None |
| Angle in front | 120° | 180° |
| Perfect if raised at most | 0.25 s before the hit | 0.35 s before the hit |
| Stamina cost | 5 + 1 per point of damage prevented, at most 40 | half of that |

- A partial block keeps the guard pose and sparks without the full hurt flash.
  A broken guard still takes the full hit.
- A **perfect block** stops the hit for free. If several blows land together, you
  stop them together. The first earns one automatic reply and adds 15 stagger
  to the attacking mob. No attack press is needed.
- A weapon answers with a short cut for 75% weapon damage. A shield steps
  forward and shoves enemies caught by its face. The shove briefly interrupts
  ordinary mobs and deals no damage. Look for sparks above their heads. Neither reply earns another reply.
- The counter cut takes seven ticks and hits from tick 3 to 4. The shield
  shove takes five ticks and hits from tick 1 to 2.
  A wall, distance or a sidestep can spoil the reply. You lose cover until
  it ends. Keep holding to resume ordinary guard, or release and raise again
  to interrupt. The [guard trial](art/README.md#guard-clips) adds drawn guards and a shield shove.
- Named bosses in `#c:bosses` allow perfect blocks only for damage types
  in `#slop_combat:perfect_blockable` (empty by default). Ordinary blocking
  still applies. A shove can't move an immovable boss.
- After lowering, a raise within 0.5 s blocks but can't be perfect, so clicking fast doesn't help.
- With too little stamina your weapon's **guard breaks**: the hit does full damage and you can't
  block with a weapon for a second. A shield never breaks this way.
- What goes through vanilla's shields goes through every block, and weapons don't stop explosions
  either.
- A weapon's part is taken off **before armor**, where vanilla's shield acts: armor then works on
  the smaller hit and wears less.
- Raise either guard during a swing, weapon ability, jump or roll. Cover starts at once.
  You can steer again. The remaining step, future hits, queued attack and combo return
  are lost. Damage already dealt, knockback, stamina spent and cooldowns stay.
- Release a held attack and press again when the old move would have ended. Lowering
  early or changing weapons doesn't shorten that wait. While blocking with a weapon
  you walk at half speed and can't swing.
- Shields block immediately. They still wear and axes can disable them.
  A shield stops the hit’s recoil. Only a perfect catch shoves enemies away.
- Rolling lowers a block. Raising again during the roll ends its protection and travel.
  If you roll out of a block the rearm time still counts from the scheduled end of the roll.
- Each block has its sound and sparks, a perfect one and a broken guard their own. A weapon that
  blocks is held across in front, and glints on a perfect block.
- The server decides all of it, timed by when it heard of the raise.

## Stagger

### Knockdown

Three places to watch in play, in order of concern

1. Rolling through a fall gives you just 0.2 seconds. The server judges when it hears
   the roll. On a slow link you may already look flat before you can act.
2. Players, zombies and skeletons use the #1228 clips in `Falls`. Other bodies
   tip as a whole. Long bodies and held weapons can clip walls.
3. A wide creature hits hard even when short. Size uses the larger of width divided by
   0.6 and height divided by 2. Test spiders and ravagers before tuning the scale.

Two hits of the hammer’s main attack (20 + 20) put a fresh 30-point zombie
on its back two blocks away. A sword takes three (10 + 10 + 20). The scythe
gives 12 per ordinary blow. Its two airborne cuts share 12, so the first
of them brings the opening 24 to exactly 30. The zombie topples half a block.
The hammer’s final blow alone gives 40. After one 20-point hit it sends the
same zombie five blocks. Leave a gap of 2 seconds and the
bar starts losing one point each tick. The same gap and drain apply to you.

Four close zombie hits fill your bare 60-point bar. Each armor point adds two, up
to 100 at 20 armor. Watch for an amber line under the crosshair at three quarters.
An intact guard keeps the hit out of the bar even when damage gets through. A broken
weapon guard adds half a bar. A protected roll adds nothing.

The filling hit replaces ordinary knockback. An exact fill moves you half a
block. Each excess point adds 0.15 blocks, up to six. Ten excess points throw
you two blocks. A wall stops you. Mobs and players can fly over an edge.
A drop carries your speed and deals ordinary fall damage. You cannot roll in
midair over a drop. Set `players_thrown_over_edges` to false to stop players
at the edge, regardless of who hit them.

Up to 1.5 blocks the fall takes 8 ticks. Longer throws arc for up to 16 ticks
including the last half block of slide. Press **R** in the last four ticks to
roll through. Otherwise you lie for 12 ticks after landing and stand over 10.
Two ticks after landing **R** gets you up immediately. Both rolls cost normal
stamina. You can still look around and take normal damage.
A low ceiling keeps you down until there is space.
The next 8 seconds after recovery are safe from another
knockdown. Ordinary mobs get 3 seconds. Creepers lose their fuse.

A full bar waits for landing and for a move node with a `committed: true` blow to
finish. The flag defaults to false. The trial hammer's slam uses it. Water, riding,
sleeping, gliding, creative flight, creative and spectator modes, grave downs and
holds exclude knockdown. Bosses and mobs with their own bars keep their existing rules.

Set `knock_points` on the attack or graph blow for ordinary mobs and players.
Zero opts out. Without the field the family sets the points, with 10 for
unknown families. Tune finishers and individual hits in the pack. A shaft
contact gives half the hammer head’s points. The hammer’s ring gives 8. The scythe’s finishers and specials give 24.
A dagger builds 5, 6, 8 and 12. A shield shove gives 15 on contact.
The ultra greatsword gives 20 and its smash gives 40. For new packs, give
a spear 10 and its finisher 20, and set staff blasts from 8 to 30 by size.
`stagger` and the trial’s `boss_points` still feed dedicated bars.
`Stagger.fill(player, source, excess)` lets a broken force shield spend
the rest of the player’s bar and use just the breaking blow as excess.
It respects knockdown protection even when the attacker is a boss.

### Bosses hitting players

Quick hits give 8 and strong ones 25. Seven quick hits leave an unarmored player at
54 of 60. Another quick hit cannot finish the bar, but a zombie can. A [named
knockdown](bosses.md) fills exactly what remains. Save a roll for its warning.
A fall starts a 240-tick limit across all attackers. The boss can land one
follow-up from tick 11, then chooses another fighter or waits. A paid roll
on tick 10 protects the recovery. Damage values stay the same.

### Short holds and boss bars

A blow can opt into ordinary mob stagger with `stagger_ticks` (default zero).
The mob flinches, breaks off its attack and cannot walk, aim or attack.
Creepers lose their fuse progress. Knockback resistance reduces the time.
Overlapping hits keep the longer duration measured from the first hit.
New staggers in the next second last half as long. Players only take the push.
Bosses use their bar instead.

The trial hammer's slam asks for one second. Its spin reads head speed at
contact from the drawn path and interpolates push, duration and boss points
from `speed_response`. Laps request up to half a second and the rising swing
up to 1.2 seconds. The rise ignores recovery from its own laps.
Separate moves still respect recovery. Handle contacts halve push, time and points.

Light attacks fill a boss's stagger bar a little. Finish the combo for a bigger gain.
A perfect block adds 15. Some weapon effects add points too.

| Weapon | Light hits in order | Heavy hit |
|---|---|---|
| Dagger | 3, 3, 3, 6 | 9 |
| Sword | 5, 5, 10 | 15 |
| Axe | 6, 12 | 18 |
| Hammer | 16, 24 | 40 |

For player moves with several blows, each enemy can take up to 40 points from the move,
or as much as its strongest landed blow if a pack gives it more. Each new attack in a
combo starts afresh. A striped bar is locked. Wait until it clears to build stagger again.

- **Who has one:** the Wither, the Warden and the Elder Guardian (the entity tag
  `slop_combat:staggerable`), and the mobs another mod registers. Ordinary mobs and players have
  hidden bars instead. The Ender Dragon keeps its own flight phases even in the tag.
- **Size:** 100 for a vanilla boss. Each further player who has hurt it in the last minute adds half
  of that, up to four of them (300).
- **Falling:** after 8 seconds without a gain it loses 3 points a second.
- **Full:** a vanilla boss can't act for 3 seconds and takes 1.25 times the damage. It counts as a
  weak state, so effects that wait for one work, and nothing goes into the bar meanwhile. The Wither
  takes nothing while it appears, nor the Warden while it digs itself in or out.
- **Where you see it:** a thin bar right under the boss's own bar. A mob without a boss bar, such as
  the Warden, gets its name and the bar below the last boss bar, for the players who fought it in the
  last minute and are within 48 blocks, once something is in it. Full, it lights up and pulses, and
  runs out while the boss is stopped.

Nothing is saved: a bar is gone when its mob dies or unloads and when the server stops.

## Settings

`config/slop_combat.json` on the server. `/slop reload` reads it again.

| Setting | Meaning | Default |
|---|---|---|
| `config_version` | Leave it as it is: an older file is moved to new defaults by it | `2` |
| `stamina_max` | The most stamina a player has (1 to 10000) | `100` |
| `stamina_per_second` | What comes back each second (0 to 10000) | `20` |
| `stamina_delay_seconds` | How long after a use nothing comes back (0 to 60) | `1` |
| `heavy_cost` | What a heavy attack costs (0 to 10000) | `20` |
| `heavy_hold_seconds` | How long the attack key is held for a heavy attack (0.1 to 2) | `0.3` |
| `roll_cost` | What a roll costs (0 to 10000) | `25` |
| `roll_protection_seconds` | How long no damage gets through (0 to 2) | `0.3` |
| `roll_seconds` | How long a roll takes (0.1 to 2) | `0.4` |
| `roll_distance` | How far it goes, in blocks (0 to 8) | `3.5` |
| `roll_rest_seconds` | How long after a roll the next one can start (0 to 10) | `0.4` |
| `early_mob_movement` | Show pushes and pulls sooner by sending each viewer up to six extra position messages per struck mob per blow. | `false` |
| `lock_abilities_on_swap` | Make other weapon kinds wait after an ability ends | `false` |
| `ability_swap_lock` | Length of that wait when enabled, in seconds (0 to 60) | `3` |

Under `stagger.knockdown`, times are in server ticks unless stated otherwise.

| Settings | Default | Effect |
|---|---|---|
| `player_bar`, `armored_bar` | 60, 100 | At 0 and 20 armor |
| `mob_bar`, `largest_bar` | 30, 80 | Multiply the first by size, clamped between these limits |
| `drain_delay`, `drain_per_second` | 40, 20 | Quiet time, then points lost per second |
| `player_protection`, `mob_protection` | 160, 60 | Ignore points after getting up |
| `fall_ticks`, `lie_ticks`, `rise_ticks` | 8, 12, 10 | Phase lengths |
| `roll_through_ticks`, `roll_from_ticks` | 4, 10 | Final roll window and earliest recovery on a short throw. Longer flights extend the latter by their extra ticks |
| `push_base`, `push_per_point`, `push_cap` | 0.5, 0.15, 6 | Blocks at an exact fill, per excess point and maximum |
| `players_thrown_over_edges` | true | Allow players to fly over ledges like mobs |
| `sources.melee`, `sources.tier_max` | 15, 30 | Melee points times size, or scaled by ordinary tier |
| `sources.arrow`, `sources.explosion_cap` | 5, 60 | Per arrow, or one point per damage up to the cap |
| `sources.bosses_give_points` | true | All boss knockdown rules. Old files with false keep them off |
| `sources.bosses.quick`, `strong`, `ceiling` | 8, 25, 0.9 | Points and maximum share of the player bar |
| `sources.bosses.protection_ticks`, `follow_delay_ticks` | 240, 11 | Count from the fall. The first roll opportunity always comes before the follow-up |
| `sources.bosses.minimum_warning_ticks` | 20 | Minimum time for named strokes and affix windups |
| `sources.bosses.attacks` | [Table](bosses.md) | Map of attack IDs to quick, strong or knockdown. Missing IDs are quick |

Leather through Diamond take one through four quarter steps from base to maximum
for both bar and melee points. PvP uses the weapon's `knock_points` where
the server and teams allow damage.

The rest of `stagger` controls boss bars and short interrupts.

| In `stagger` | Meaning | Default |
|---|---|---|
| `vanilla_bar` | A vanilla boss's bar, for one player | `100` |
| `per_extra_player`, `max_extra_players` | How much of it each further player adds, and for how many | `0.5`, `4` |
| `player_memory_seconds` | How long after their last hit a player still counts | `60` |
| `fall_per_second`, `fall_delay_seconds` | How fast a bar falls, and how long after the last gain | `3`, `8` |
| `stun_seconds`, `stun_damage` | How long a vanilla boss is stopped, and the factor on damage meanwhile | `3`, `1.25` |
| `full_hold_seconds` | How long another mod's full bar waits for its weak state | `60` |
| `interrupt_seconds` | How long a move's blow that interrupts keeps an ordinary creature from acting (0 to 10), never a boss. Applies to the shield shove | `0.5` |

The `block` setting holds the values of blocking:

| In `block` | Meaning | Default |
|---|---|---|
| `cost_base`, `cost_per_damage`, `cost_max` | What a block costs | `5`, `1`, `40` |
| `max_reduction` | The most a weapon's block prevents with the help of armor and material (0 to 1). A moveset that prevents more by itself keeps that | `0.8` |
| `min_cost_factor` | The least they leave of its cost (0 to 1) | `0.5` |
| `shield_cost_factor` | The part of it a shield pays (0 to 1) | `0.5` |
| `shield_angle` | A shield's angle in front (180 to 360) | `180` |
| `perfect_seconds`, `shield_perfect_seconds` | How long before a hit a perfect block is raised | `0.25`, `0.35` |
| `rearm_seconds` | How soon after lowering a raise can't be perfect | `0.5` |
| `guard_break_seconds` | How long a broken guard stays down | `1` |
| `move_speed` | Speed while blocking with a weapon (0 to 1) | `0.5` |
| `perfect_stagger` | Stagger a perfect block counts | `15` |

A weapon's angle and the part it prevents are its moveset's `block`.

The `dual` setting is for a weapon in each hand:

| In `dual` | Meaning | Default |
|---|---|---|
| `damage_bonus` | A pair's damage over time, where one weapon's is 1 (0.1 to 4) | `1.15` |
| `block_reduction` | The part of the damage a pair's block prevents (0 to 1) | `0.4` |
| `items` | By item ID or `#tag`: `moveset`, `two_handed`, `dual_wield` | none |
| `pairs` | `main`, `off` (ID or `#tag`) and `style`: a pair file's ID, or `light` and the rest as in one | none |

What is set here wins over data packs, which win over the guess. An entry with a mistake is named in
the log and skipped. Players get the server's values when they join. For example:

```json
"dual": {
  "damage_bonus": 1.15,
  "block_reduction": 0.4,
  "items": {
    "#minecraft:axes": { "dual_wield": false },
    "somemod:big_blade": { "moveset": "slop_combat:hammer", "two_handed": true }
  },
  "pairs": [
    { "main": "minecraft:iron_sword", "off": "#minecraft:swords", "style": "mypack:sword_and_dagger" }
  ]
}
```

Bare hands, items without a moveset (tools, bows, the trident) and servers without the mod behave
exactly as in vanilla.

## Movesets and weapons in data packs

The server and every player get the server's values. Changes need a restart of the world:
`/reload` doesn't read these files again.

A file with a wrong or unknown field is skipped, and the log names the file and the field. A file
that isn't valid JSON at all stops the world from loading, as with other data pack files of this
kind.

### Calibrated legacy weapons

An item assignment in `slop_combat/weapon` may name a `calibration` alongside its
`items` and `moveset`. For legacy swings this supplies the held length. The swing
shapes still decide hits. The Great Hammer trial borrows `slop_combat:hammer`
and binds `slop_weapons:great_hammer` at 1.875 blocks from grip to tip. Its
`face`, `head` and `haft` sections are available for the future drawing.
A moveset override takes precedence. Graph moves keep their own profile bindings.

### Movesets

`data/<pack>/slop_combat/moveset/<name>.json` says how a kind of weapon fights. It has the ID
`<pack>:<name>`. The engine's own are `slop_combat:sword`, `axe`, `dagger` and `hammer`. To change
one, put a file at the same path into your data pack.

```json
{
  "two_handed": true,
  "move_speed": 0.6,
  "combo_reset": 1.0,
  "light": [
    { "shape": { "type": "arc", "reach": 3.2, "angle": 140 }, "hit_at": 0.55, "hit_ticks": 7, "duration": 1.0, "damage": 0.95, "stagger": 16 },
    { "shape": { "type": "arc", "reach": 3.2, "angle": 60 }, "hit_at": 0.6, "hit_ticks": 7, "duration": 1.0, "damage": 1.05, "stagger": 24 }
  ],
  "heavy": { "shape": { "type": "arc", "reach": 3.5, "angle": 90 }, "hit_at": 0.65, "hit_ticks": 4, "duration": 1.6, "damage": 1.8, "stagger": 40 },
  "block": { "angle": 120, "reduction": 0.6 }
}
```

| Field | Meaning | If left out |
|---|---|---|
| `light` | The light attacks of the combo, in order, 1 to 16 | required |
| `heavy` | The heavy attack | none |
| `block` | `angle` in front in degrees, and `reduction`, the part of the damage prevented (0 to 1) | can't block |
| `two_handed` | Takes both hands | `false` |
| `grip` | How much grip holding it in one hand of a pair takes, if two-handed (0 to 1024) | `1` |
| `move_speed` | Speed while swinging, as a part of the normal one (0 to 1) | `0.6` |
| `full_combo` | What a light combo earns in which every attack hits, see [Full combos](#full-combos) | nothing |
| `combo_reset` | How long after a swing the next click still continues the combo, where 1 is one swing (0 to 10). Later it starts over, as it does after switching items | `1.0` |
| `moves` | `light` and maybe `heavy`: moves in `slop_combat/graph` that it does instead of the attacks above, as [swords](#swords) do. The attacks stay for a pair, which weaves them | swings |

An attack:

| Field | Meaning |
|---|---|
| `shape` | Where it hits, see below |
| `hit_at` | When it hits, as a part of the duration (0 to 1) |
| `hit_ticks` | The hit comes no later than this many ticks into the swing, however slow the weapon. Optional, without a limit if left out |
| `duration` | At least 0.1. 1 is one swing at the weapon's attack speed: `20 / attack speed` ticks |
| `damage` | Factor on the weapon's damage (0 to 10) |
| `stagger` | Points for a dedicated stagger bar (0 to 1000, 0 if left out) |
| `knock_points` | Points against players and ordinary mobs (0 to 1000, family default if omitted) |
| `pose` | How it looks, where the shape shouldn't decide. Every field may be left out, see below |
| `step` | How it carries the attacker, see [Steps](#steps). Without it they only walk |
| `choices` | What the movement keys make of it, see [Steps](#steps) |

| In `pose` | Meaning |
|---|---|
| `style` | `sweep`, `overhead`, `thrust`, `slam`, `spin`, or `vanilla` for the game's own arm swing |
| `from` | The side a swing starts on: `main` hand's or `off` |
| `tilt` | How far a sweep falls from its start to its end, in degrees (-90 to 90). Below 0 it rises |
| `weight` | From 0, quick and light, to 1, slow to start and hard to stop |

The light combo must do as much damage over time as single swings, so that a moveset never changes
how strong a weapon is: the sum of `damage` divided by the sum of `duration` is 0.98 to 1.02.
Otherwise the log warns. Where the player has [choices](#steps), this holds for all of them.

Shapes are measured from the attacker's eyes, in blocks and degrees:

| `type` | Fields | What it covers |
|---|---|---|
| `arc` | `reach`, `angle`, `height` (3) | A slice in front. `angle` is the whole opening. Its height is a band that tilts up and down with the look, at most 60 degrees |
| `circle` | `radius`, `offset` (0), `height` (3) | A flat circle around the attacker, or `offset` blocks in front. It ignores looking up and down |
| `line` | `length`, `width` | A thrust straight along the look |

Another mod can add shapes. Their type is written with its namespace.

### Steps

An attack, light or heavy, can carry the attacker over the ground, and the movement keys held as it
begins can direct it:

```json
{
  "shape": { "type": "arc", "reach": 3.8, "angle": 160 }, "hit_at": 0.35, "duration": 1.5, "damage": 1.5,
  "step": { "distance": 2.5, "from": 0.2, "to": 1.2 },
  "choices": {
    "usual": "forward",
    "forward": { "shape": { "type": "line", "length": 4.2, "width": 1.2 }, "duration": 1.6, "damage": 1.6 },
    "back": { "step": { "distance": 2, "from": 0.3, "to": 1.4, "jump": 0.4 } },
    "left": {},
    "right": {}
  }
}
```

| In `step` | Meaning | If left out |
|---|---|---|
| `distance` | How far, in blocks | required |
| `from`, `to` | When it begins and is over: `0` is the swing's beginning, `1` its hit and `2` its end | `0`, `1` |
| `jump` | How high it leaves the ground, in blocks | `0` |
| `way` | `forward`, `back`, `left` or `right`, as the player looks when the swing begins | the choice's way, or `forward` |
| `dash` | `true` for a push of the whole body in which nobody walks, see below | `false` |

In `choices` there are one to four ways, and `usual` names the one for whoever holds no key, or one
without a choice. A choice changes what it names of the attack (any field but `choices`), and leaves
the rest as it is. Of two keys, the one to the side counts. The keys held as the swing begins count.
If there are none, those held at the click do, which may come a moment before.

- **It is one movement with the swing.** A step takes over the speed the body has, pushes off quickly,
  and runs out into walking. Walking and running count toward the distance, so nobody gets further
  by an effect of speed. Whatever slows the player shortens the step as much, water and lava to 60%.
- The step uses the chosen interval rounded to whole ticks. Very fast client movement can trigger the game’s movement check.
- **A dash shows no walking.** While it lasts and the weight is caught after it, the legs do only what
  is drawn for them, the body keeps facing where the player looks, and the view doesn't rock. This
  holds for every weapon, drawn or not, and for all who watch. What makes it look like a push is
  still up to you: a short time from `from` to `to`, such as 5 ticks for 2 blocks, and drawn poses
  that lean into it.
- **It stops** at walls, right before mobs, hitboxes and other players, before lava, and where the
  ground ends by more than a step, unless the keys are held that way. It climbs what walking climbs.
- It protects from nothing. A knockback ends it, and so does a roll, as it ends any swing.
- It needs the ground. There is none in the air, or while riding, gliding, swimming, climbing or
  flying, or if something else holds the player. The attack itself is the same then.
- A hop is no jump: coming down from it makes no critical hit.
- It is the player's own game that moves them, as in a roll. The server knows the way, the distance
  and the time, and takes no hits from anywhere else. It doesn't put the player back.

### Full combos

```json
"full_combo": { "damage": 0.04, "stacks": 5, "seconds": 7 }
```

A light combo from its first attack to its last, each of which hurts an enemy, earns a stack. Each
stack adds `damage` (0 to 1) to the damage of this moveset's blows, up to `stacks` (1 to 10). All of
them end `seconds` (0.5 to 60) after the last full combo.

The next combo must be over within that time, or there is never more than one stack. A combo takes
the sum of its `duration`s divided by the weapon's attack speed: the ultra greatsword
of Slop Weapons takes 6.6 at a speed of 0.8, or 8.25 seconds. It gives you 12 seconds to finish
another combo.

- **What counts** is an enemy as a swing [takes it along](#attacking): no animals, villagers or
  armor stands.
- A miss earns none, but takes none away. The combo starts over after a heavy attack, a roll that
  calls a swing off, another weapon or too long a pause.
- The stacks belong to the moveset. With another weapon in the hand they wait, and run out. Death
  takes them.
- They add to light and heavy blows, each once, also to each weapon's of a pair and against all
  enemies of a swing. Stagger stays the same. What effects and gems do as a part of a hit's damage
  grows with the hit, and no more. What they do on their own doesn't.
- Fields right below the stamina bar show the stacks, and a line their time.

### Which item uses which

`data/<pack>/slop_combat/weapon/<name>.json` names either items or what their attributes must be:

```json
{ "items": "#slop_weapons:hammers", "moveset": "slop_combat:hammer", "priority": 10 }
```

```json
{ "attributes": { "min_attack_speed": 1.8 }, "moveset": "slop_combat:dagger" }
```

- `items`: an item ID, a tag with `#`, or a list of both. Items of mods that aren't installed are
  ignored.
- `attributes`: any of `min_attack_speed`, `max_attack_speed`, `min_attack_damage` and
  `max_attack_damage`, as the item's tooltip shows them. `{}` matches every item with attack damage.
- `moveset`: a moveset's ID, or `slop_combat:none` to keep vanilla behavior.
- `priority`: a whole number, 0 if left out.

The engine looks first at the entries that name the item. The highest `priority` wins, then an item
ID over a tag, then the file's ID in alphabetical order. Only if none matches, the entries with
`attributes` guess, again by priority. An item with no match, or without attack damage for a guess,
behaves as in vanilla. An entry for a moveset that doesn't exist is passed over.

| Own entry | Items | Moveset | Priority |
|---|---|---|---|
| `swords` | `#minecraft:swords` | sword | -10 |
| `axes` | `#minecraft:axes` | axe | -10 |
| `tools` | pickaxes, shovels, hoes | none | -10 |
| `trident` | the trident, whose throw would clash with blocking | none | -10 |
| `guess_axe` | speed at most 1.2, damage at least 6 | axe | 0 |
| `guess_dagger` | speed at least 1.8 | dagger | 0 |
| `guess_sword` | every other item with attack damage | sword | -10 |

So an entry of your own without a `priority` already beats these. To switch a weapon back to
vanilla:

```json
{ "items": "minecraft:mace", "moveset": "slop_combat:none" }
```

## Bending the spine in move clips

The [testbed figure](art/trial/figure/README.md) films a wide player with
independent shoulders, boots and attached props. Its trial keys run in
BossShots only.

The [optional waist track](art/README.md#bend-the-middle-of-a-move) lets the
chest and waist lean, bend and twist separately. In third person, on your own
player and on others, the skin, jacket and armor boxes that follow the body
bend together. The neck and shoulders move with the chest. Held items follow
the fists on the baked path. First person shows hands and weapons on its own
tracks or derives both arms from the body and weapon path. The camera stays put.
Clips without a waist track use the original bend.

## Trying a sword drawing

[Match a chain to a private film](art/roto.md) with a floor grid, keyed camera,
frame-by-frame overlays, silhouette overlap and estimated room tracks.

The [marks command](art/marks.md) measures a finished clip or chain and drafts
danger, contacts, exits and travel alongside the author's timings. Speed
stays separate from impact. [Compare with a film](art/truth.md) to see
the rendered weapon path, server contacts and health changes.

The [glTF exchange study](art/exchange.md) lets you pose the fighter and sword in an external editor and replay the cut offline.

The [headless Blender study](art/exchange.md#headless-blender-study) compares a waist and wrist edit
with the packed kit preview. Run `art/rehearse_cut.py` to film both views side by side and
measure blade roll, both hands and the feet.

The [animation ledger](../../docs/combat-animation-ledger.md) traces the timing,
travel and pose choices in the trials and lists what to redraw first.

The [sketch kit](art/README.md#sketch-a-sword-cut) bakes a pose file, checks the packed
move and films first- and third-person views offline. See the [illustrated review](art/gates.md)
for a long airborne example and a guide to the checks. Try the studies in `art/test` with
`art/sketch.py`. The disposable iron sword trial leaves stock moves unchanged.

Try the optional [wrist studies](art/README.md#turn-a-wrist) for a sword cut
in line with the arm and two hands turning on a haft. These third-person tracks
leave the existing weapon paths and clips alone.

For the [first sword slice](art/README.md#draw-a-cut-the-body-can-hold), enable
both `sketch` packs in a test world. Tap once on the rise of a sprint jump, again
within four ticks of landing, again while sneaking and once more on the way up
from a new jump. The four light attacks are a hop spin, rising landing cut,
full-circle sweep and another hop spin. From rest, compare three taps with
openers on forward, back, left, right, sneak and descent. Left and right arc around a
point one block ahead. The drawing faces that point during the cut and
turns back on recovery. The camera stays with your aim. Hold attack for
six ticks at default settings to flip in the air or draw upward from a
crouch. Hold during the return of a light to try the same heavy mid-chain.
The upward draw lifts the pose while the player stays on the ground.
The trial sword arm opens through contact. Stage with `SLOP_OFF=loose` or
`SLOP_OFF=firm` to compare the open elbow with the sprint, draw and third
standing cut variations. The default remains `balance`.
The trial’s empty arm swings against the cut. With an `empty_arm` pose,
`empty_swing` sets the idle, walking and sprinting amplitudes in degrees.
The balance trial uses `[3, 10, 18]`. At rest one breath takes 64 ticks.
Omit the field for the original `[0, 4, 9]`. A held item keeps its own pose.
Authored locomotion cycles control the sleeve directly.
Remove both packs and restart the world to return to the stock iron sword.

### Secondary motion for a move

A client resource pack can add follow-through to a version 2 move. Match the clip ID,
so `sketch:s1_still` reads `assets/sketch/slop_combat/overlap/s1_still.json`.
Moves that reuse a clip share its settings. No shipped clip opts in.

```json
{"head": 1, "arm": 1, "torso": 1, "weapon": 0.32}
```

Each strength goes from 0 (also the default) to 1. The head trails its own turn and the
chest. The torso keeps turning briefly after a stop. The empty arm follows its fist's
path with a delay. The weapon swings about the main fist without adding shaft roll.
A second grip on the main track moves with it. A separate off-hand weapon stays
on its own track. First person uses the hand channels on its own drawing.

The springs sample the previous eight ticks of the clip, so pausing, seeking or arriving
late needs no render history. At a link the blend carries the previous visible motion
into the new clip's springs. A shared grip uses the socket spread and release on
the blended shaft. Holds, dodges and throws skip this layer.

To keep the main weapon at contact while the body follows through, add a pin.

```json
{"weapon": 1, "torso": 1, "pin": {"at": 11, "ticks": 0.8, "release": 2}}
```

`at` is an optional nonnegative clip tick. With it, the weapon catches on the drawn
path even on a miss. Omit it to catch on a confirmed main-hand ground strike or
damaging hit. The hold lasts `ticks × impact × stop` game ticks. The node's
`impact` overrides the moveset's. The client's `stop` slider still turns it off.
Use positive numbers for `ticks` and `release`. Over the release interval in game
ticks, the weapon eases into the moving spring. A link takes over from the pose
on screen. Neither the sweep nor the input windows wait.

Third person holds the path at its world position, even as the fighter steps.
The point stays where the blow landed if the target moves. First person holds
the corresponding hand drawing relative to the eyes. Check both views for
clearance and reach. A pin cannot put a missed drawing on the floor.

To compare, stage either [trial slice](art/README.md) and run
`python3 -B mods/combat/art/trial/overlap.py hammer` (or `sword`) from the repository
root. It writes a separate resource pack and prints a BossShots script. In a disposable
world with both sketch packs, tap twice at rest with the mace or iron sword. Toggle
the extra overlap resource pack and repeat. The study uses full weapon strength on
the hammer and 0.32 on the sword. Add `--pin` after staging a fresh slice to
keep the springs on in both takes and toggle just the pin on the second hammer
blow or first sword cut.

## Trying the ultra greatsword

The [ultra rehearsal](art/README.md#rehearsing-the-ultra) uses the long-handled
iron coulter at 0.8 attack speed. Both packs are for the film stand only.
Tap in the air to open with a falling cut, tap on landing for a rising cut,
or start crouched to sweep low. Jump into light two, three or four to flip.
A held attack uses the thrust. The table can switch between the original side
finishes and an earlier blade beat. The comparison is still under review.

## Trying the dual dagger drawings

The [crossing step](art/trial/tracks/README.md) times the legs, trunk and each blade
separately while a trial pair changes direction in midair.

Stage the [dagger rehearsal](art/README.md#a-weapon-in-each-hand) and enable both
`sketch` packs in a fresh test world. Equip two daggers. Tap three times at rest
for the hook, cross and paired finish. Tap as you step sideways for a slip,
sneak for a low cut or hold for the pin and hammer. Try a sprint jump and tap on
the way up, on landing and on the way down from another jump. Tap just after
rolling past an enemy to stab behind you.

The trial keeps the roll cut. A perfect dodge launches the pinwheel. Both blades
sweep wide during one tilted turn. Hold left or right as the roll ends to pick
which side of the enemy to pass. Release both to take the nearer side. If
the enemy is slightly left of your aim, you pass on its right. Within 1/16
block of centre you keep your last side. The first tie and a dash without a
target go right. Tap during the spin to link at tick 6, or let the turn play out.
The trial steps up to 5.5 blocks. The level lunge opens a sprint attack.
Without the packs, two daggers keep the usual paired combo and the [passing dash](#two-daggers) of up to seven
blocks. The rehearsal adds no sword binding.

## Trying the large hammer drawing

[Pose the large hammer in Blender](art/hammer_rig.md) with sliding grips,
shin-driven boots and a drum pivot. Rebind older Actions and compare the
lift and low sweep directly with the packed preview. This offline study
needs no game pack.

[Film a clip or chain from six angles](art/films.md) in the kit or the game.
The offline chain accepts both named entry marks and numeric pickup ticks,
including the standing hammer finisher at tick 1.5.

The [offline path study](art/trial/paths/README.md) compares drawing
a hammer head through two blows with setting individual poses. It leaves
the playable drawings alone.

[Chart a clip or chain](art/README.md#chart-motion) offline to compare head
and hip speeds, roll, lift, travel and changes at each link.

[Bake an evaluated Blender hammer Action](art/hammer-bake.md) into a disposable
trial and compare the packed fists, feet, travel and drum with the source.

[Preview a sequence offline](art/README.md#watch-a-chain-offline) before
trying it in the client. The study treats both ends of the hammer head as
striking faces. Its optional `main_half_turn` marker in support art tells
the client that a half-turn around the haft is equivalent during blending.
Keep it off asymmetric weapons. See the [audit](../../docs/animation/hammer-audit.md).

The [hammer study](art/README.md#two-hands-on-a-haft) uses a mace in a disposable
world with both sketch packs on. Carry the head behind the hip, tap for a scoop,
tap again for a drop and once more for the finisher. Tap out of a sprint for
the pole vault slam or hold for the ram. Jump and tap for the wheel, sneak
for the launcher or hold attack while moving sideways for the orbit. The
sprint vault moves the player up and forward. The finisher still lifts only
the drawing.
The study has two carry angles to compare. Remove both packs and restart the
world to restore the usual mace. The shipped hammer keeps its two swings.

### Holding a hammer charge

Stage [charge.py](art/trial/hammer/charge.py) instead of the slice. With the
mace, hold attack past the heavy threshold. Walk and aim while circling.
Release during the first lap for the scoop, the second for the launcher,
or later for the rising orbit. Roll away to cancel. Each lap in this
stand-in lasts one second at normal game speed. Use
`film_slice.py --study charge --rate 10` to record the three releases.

A version 2 heavy node can have a `charge` like this one.

```json
{"walk":0.72,"levels":[
  {"after":0,"node":"scoop","velocity":[0,0,0]},
  {"after":20,"node":"lift","velocity":[0.3,0,0]},
  {"after":40,"node":"orbit","velocity":[0.6,0,0]}
]}
```

- Use a closed drawing without blows or ordinary exits. The graph's
  `ticks` give one lap in game ticks. Use `turn` and profile `roll` windows
  across that lap. `walk` is the fraction of walking speed from 0 to 1.
- `levels` start at zero. Increase `after` in elapsed game ticks since
  charge began, including previous laps. The last reached level lasts
  until release. `node` names a release in the same graph at its start.
  Keep these nodes reachable through graph links. One heavy payment and
  one action budget cover all laps and the release.
- `velocity` is the weapon momentum stored by the spin in blocks per tick
  [left, up, forward] in the right-handed drawing. The release node's
  `momentum.curve` uses that velocity. The trial values are estimates.
- Charge weapons use the existing slot byte on HOLD and the subsequent
  RELEASE. Values 1 through 127 encode (value − 1) / 127 of a tick.
  The server counts whole ticks and chooses the level. A screen cancels
  with RELEASE −1. Guard, equipment loss and an accepted roll also stop
  the wind-up. Only this charge and its release show locally before the
  server confirms the cut.

### Momentum at a link

Stage [the momentum table](art/trial/hammer/momentum.py) instead of the slice.
With a mace, tap from standing. Tap again as the head passes your knee to carry
the rise into a drop. Wait for recovery and tap again for the full lift.
Use `film_slice.py --study momentum` for the shoulder and side views.

On a version 2 profile node try
`"momentum": {"decay":5, "direction":[0,0,-1], "minimum":0.12, "full":0.38, "curve":[[0,0,0],[3,13,6],[10,24,12]]}`
for a ten-tick drawing. In a kit table, define `momentum(name, rule)` to edit each
node before validation and export the hips as the `body` track.

- Give the earlier exit `"when":["momentum"]` and an entry matching the swing.
  Keep an unconditional fallback. The source tests positive speed at least
  `minimum` (default 0) in blocks per game tick along `direction` (left, up,
  forward, mirrored with the fighter). Omit direction for any heading.
  Set `body` to true to use body velocity. The destination chooses its own projection.
- Server and prediction sample the last half game tick since entry, or less
  for a shorter visit. Server choice and yield context show `momentum.weapon`
  (first striking edge midpoint, main grip without a blow) and `momentum.body`
  (hips if supplied). Both include drawn step travel. These local velocities
  exclude collision corrections, walking and camera turns. After the drawing
  ends they fade linearly over `decay` game ticks. A fresh start supplies zero.
- Curve rows give node tick and elapsed game ticks at rest and at `full` speed
  (default 1). Increase all columns from zero through the node end. Incoming
  speed blends the time columns up to full. Entry skips the elapsed prefix.
  The curve replaces the graph clock for movement, contacts and playback.
  Omit it for ordinary timing. Paid rolls retain their own clock.

## Move profiles for pack authors

The [version 2 contract](../../docs/combat-engine.md#move-profiles) is for development.
The paired dagger roll uses it. For graph `pack:cut`, the companion is
`data/pack/slop_combat/profile/cut.json`. Absent, `{}` and `{"version":1}` keep the old
rules, including the switch to swings if a named heavy is broken. Omitting the heavy keeps
a light-only move. A present unreadable companion or a failed version 2 bundle refuses
both attacks and logs why. Fix the named file and restart the world.

The light profile names the whole style. Include self and all dependencies in `binding.required`
(directly or through another required graph). Use the same manifest, rig, stance and hand
calibrations throughout. Include the heavy if named, ability moves and replies. Each graph
needs its own v2 profile. Each path needs `stand`, `main` and, for two implements, `off`.

For `binding.manifest` equal to `pack:release`, put the release index in
`data/pack/slop_combat/manifest/release.json`. Its fields are

- `revision` (a nonempty string), `rig`, `stance` and `stance_sha256` for the animation JSON.
- `support`, keyed by each node's `motion.support` ID. Each value names `clip`, its
  `sha256` and duration in `ticks`, `sockets` mapping hands to calibration IDs, and
  `bridges`, the list of entry names validated for late or offset pickup. Hash the exact
  file bytes and use 64 lower-case hex digits. Give a changed release a new revision.

The matching `support/<id>.json` supplies gameplay entries, sockets and strike and solid
section tracks under `art`. The bake owns pose and plant validation. The client checks
local art against the synced index and keeps its previous valid clip set if a reload fails.
Peer agreement is still in development. Keep trial packs off live servers.

### Planted feet in a version 2 trial

[Hold a point in the room](art/trial/anchors/README.md) through a turn,
a step or a pole vault. The kit can anchor a toe, heel, either fist on
a shared haft or the hammer head. The client holds both sockets together
until release. If another grip takes over at that tick, the bake and client
both use the new grip immediately. Preview reports low swings outside the danger spans.

Use the same P1 file at `data/<pack>/slop_combat/support/<id>.json` and
`assets/<pack>/slop_combat/support/<id>.json`. The server syncs the gameplay
index. Only the client needs the dense drawing. A missing or invalid client
bake logs a warning and leaves the old drawing in place.

For a standing player at normal scale, a plant or pivot holds the named
toe or heel in the world from its first visible sample. The model uses the
interpolated feet of the current move and checks for floor under that point.
A slide follows the track. An authored release eases out the remaining
offset over at most two clip ticks. Losing the floor clears the contact.
A new observer picks up the contact where they first see it. The current
server sends no earlier plant positions.

In the air a version 2 clip keeps its drawn legs while both feet are
released. A plant earlier or later in the clip doesn't interrupt the tuck.
A linked cut can blend the hand from the previous pose
during the load. It locks to the socket half a tick before the first blow
at the latest.

During a live cut, correction smoothing applies to the body and free joints.
The implement and its loaded hands use the current path and socket offsets.
The [grip study](art/README.md#sliding-and-letting-go) adds an optional
`track_main_grip` node with a translation key at each `blade_r` key. Its Z is
the main fist’s signed distance in blocks from the painted grip, positive toward
the tip. The compiler subtracts that distance along the weapon to keep the
server path at the painted grip. The main socket carries the same offset.
The other socket on that path can move off axis to release and return. Omit
the track for the usual fixed main grip.

`PlantedTest` bakes the existing sword with the test contacts from
`art/test/planted.py` and records the middle cut at eighth ticks in
`build/planted.csv` in this module. Rebuild the metadata with
`python3 art/test/planted.py` from this folder. The fixture only labels
support through the middle cut. Stock assignments are untouched.

To stage the paired test packs after the test, run
`python3 mods/combat/art/test/planted_pack.py testbed/run/shots` from the root.
Enable `packs file/p2` and `pack p2 on` in a disposable BossShots world.
Wait for the client reload before equipping the sword. The trial overrides
the Slop sword with a light-only style, a stationary stand track and the
straight sword calibration. Remove both packs to restore stock selection.

### Visible length in a version 2 trial

Each hand names a calibration through the manifest socket and the profile binding.
For example, `slop_combat:straight_sword` reads
`data/slop_combat/slop_combat/calibration/straight_sword.json`. The socket is the origin of
the hand track, at the painted grip. Points in `sections` are blocks from there at
`base` length, with +Z toward the tip. The sword trial uses a straight blade.
Give a different shape its own calibration and matching drawing.

- The graph edge must equal the named strike section. Name the whole obstructing
  section too. `blade` includes the grip. Both sections use the length of the
  striking hand. The sweep bounds each section's speed by its own reach.
- Set `min`, `base` and `max` in blocks, all equal for a static model. Reserve
  the blow radius plus 1/64 block inside the shortest surface. Loading checks
  the tip bound and section names. Check width, thickness and curved edges against
  the art separately. The example uses radius 0.01 and strike Z 0.30 through 0.815.
- A fresh player visit takes the additive main-hand entity range of each stack
  separately, even for the other hand. Add that to base and clamp to the range.
  Creative mode and other changes on the player contribute nothing. The default
  spacing uses the same points. No step is added.
- The server sends the two resulting factors with the move. Slop Weapons reads
  the current visit for a held model and the single weapon's light profile for
  inventory details. The optional Fabric object share `slop_combat:blade_length`
  takes registry access, stack and nullable holder and returns an optional length
  in blocks. Other renderers need to honor that length or use a static calibration.

### Sketching a movement table

The [drawing kit](art/README.md#build-a-movement-table) turns light combo steps and movement
contexts into one trial graph and profile. Check the block player, calibrated sword and
black silhouettes offline. The trial pack stays under `build/sketch`. Stock attacks are unchanged.

### Choosing the first attack

Graph ways already allow a sprint or air start. For the same movement conditions as exits
on a fresh attack, add `rules.openers` to its light or heavy profile. See the
[trial profile](src/gametest/resources/data/slop_combat_test/slop_combat/profile/approach.json)
and its [graph](src/gametest/resources/data/slop_combat_test/slop_combat/graph/approach.json).
Each row has `when` and a local graph target with an entry marker. Put the most specific
row first. Finish with a target without conditions, or `{}` to refuse. Removing the
table restores Graph ways. A buffered return still consults the predecessor's exits.

- `hop` remembers a rising takeoff with forward travel through the first ten air ticks.
  It can catch the descent. Use `hop` with `forward` for a running approach, or
  `air` and `falling` later in the list to catch a ledge drop too. A shove can look
  like a hop. The [contract](../../docs/combat-engine.md#move-profiles) gives the thresholds.
- `crouch` reads sneak at the decision. The author can put a full step on a low attack.
  Ordinary sneak walking resumes when the curve releases the body.
- `idle` means no direction. On returns it reads the latest held keys. `stopped` means no horizontal
  travel. A player pressing into a wall can be stopped while holding forward. In the
  trial `still` requires both. Each node offers four 0.6-block steps over three ticks
  through `steer`, with no default step. A diagonal takes the sideways step. Give the
  sideways rules priority too if the cut must match the step.

`ApproachGameTest` equips rabbit hide in the test pack. The player jumps forward and
taps once in the air, taps for the ground cut, sneaks for the third cut and jumps
before the last return. The four placeholders use wrath, middle, high and shoulder
from Combat's current sword. The stationary stand and entry markers are for routing
tests. No low or aerial choreography or new landing pose is supplied.

### Steering a chain

The [approach trial](src/gametest/resources/data/slop_combat_test/slop_combat/profile/approach.json)
also lets the player change direction after the tap. Hold left by the time the
aerial returns, sneak for the low step, release sneak to sprint, then sneak again
for the slide. Jump during its return to get the last cut. Hitting in that jump
buys three ticks of hang. See [Move profiles](../../docs/combat-engine.md#move-profiles)
for the full bounds and defaults.

- `landed` lasts four ticks including touchdown. A light return can read it after
  an air tap. Use `auto` with `landed` for an immediate same-action catch. The
  trial's `rise` holds its final pose until touchdown or tick 40.
- `plunge` reads the drop below last support while falling. `air_limit` counts
  airborne actions. `motion.hang` requires a positive limit and damage.
- `motion.sneak_scale` defaults to full travel. `slide` reads a sneak press
  within four ticks of sprint. `motion.keep_sprint` preserves sprint on hit.
- Give variants the same `milestone` for
  the same combo number. Keep each name once in `binding.milestones` and each
  blow ID unique in the graph.

### Terrain choices in the hammer trial

Run `:mods:combat:prepareSketch`, then
`python3 -B mods/combat/art/trial/terrain/terrain.py --stage`. Use both sketch
packs in a disposable world. Tap a mace from level ground with a clear view.

- Leave room for a twelve-block leap. Try a rise of layered snow, stairs,
  shallow water or a floor that falls away during the descent. The fighter
  can brace on an early landing, drag the head in water or stay tucked until
  touchdown. If still airborne after 60 extra ticks, the trial ends without
  a ground recovery.
- Put a roof three blocks above the floor over the start or just the landing.
  The fighter bounds low and swings sideways instead of lifting overhead.
- Stand just under two blocks from a waist-high wall. Compare the rebound
  with a sneaking tap that lets the drawing run on. Both stop hit checks at
  the first solid contact. [The film script](art/trial/terrain/film.py)
  sets up the comparisons.

A version 2 opener can require `"clearance":[[0,3,2],[-1,4,3]]`. Each point
centers a one-block cube in blocks left, up and forward from the starting
feet. The offsets turn with yaw and mirror for a left-handed fighter. A block
collision in any cube skips the row. Put the variant needing more room first and
finish with an unconditional row. This samples the space the author marks
once. It cannot anticipate turns, shoves or new blocks during the move.
The trial samples a straight corridor. When even the starting swing lacks
room it refuses the tap. See [the opener rows](art/trial/terrain/terrain.py)
for the full set of probes and the landing exits.

Use `"when":["weapon_stop"]` on an `auto` exit for a recoil. A swept solid
contact in this visit can take the exit from `open` onward, ahead of
`yield_at`. A shoulder against a wall only supplies `wall`. The server
makes the decision at a tick boundary. The recoil uses the incoming
[momentum](#momentum-at-a-link) to set its pace. The drawing can still
overlap the wall during the handoff. Choose a solid section that matches
the part of the weapon that should bounce.

### Weapon boxes and ground slams

In a version 2 profile, add `volumes` to a blow under `rules.nodes.<node>.blows`.
These three example boxes describe two equal faces and a weaker haft.

```json
"volumes": [
  {"min":[-0.28,0.65,1.125], "max":[0.28,0.875,1.875],
   "slam":{"radius":2,"height":0.5,"power":0.5}},
  {"min":[-0.28,-0.875,1.125], "max":[0.28,-0.65,1.875],
   "slam":{"radius":2,"height":0.5,"power":0.5}},
  {"min":[-0.047,-0.047,-0.625], "max":[0.047,0.047,1.125], "power":0.35}
]
```

- Give opposite corners in grip space in blocks at base length. +Z runs to the tip.
  The server scales and turns the boxes with the track and sweeps them against
  both bodies and blocks. Include every solid piece, even the butt. Keep the usual
  edge, surface and solid for the drawing and pack checks. Omitting the list
  or leaving it empty keeps the standard capsule sweep.
- The first box to touch wins. List order breaks ties. `power` (0 to 1, default 1)
  multiplies this blow's damage and stagger shares. Other credits stay unchanged.
- An optional `slam` on a descending box triggers at the first solid stop on a top
  face. It covers a cylinder above the impact in world blocks, with its own power
  relative to the blow. Both the eyes and the impact need a clear path. Direct
  hits and the area share one attempt per enemy. No ground means no area.
- To try the full hammer after staging a disposable clip, run
  `python3 -B mods/combat/art/trial/sweep.py <study.json> <staged-profile.json>`
  before loading the pack. This writes the study model's boxes to each hammer
  blow in that profile and adds a ground area to the blow named `slam`.

### Walls and contact order in a version 2 trial

During a blow the server sweeps `solid` against block collision shapes. A brush
with the haft or grip ends that blow, even when the eyes can see the target.
Only touches strictly before the brush can hit. A later blow can still land.
Use the `wall` condition for a catch at the exit. Grass without collision
neither ends the blow nor breaks. The normal sight and throw checks still apply.

The server runs trial actors to a common boundary. Contacts due in that interval
go by due time, original touch time, solid first, actor ID, visit start, blow
position in the node, victim owner ID and part ID. An earlier hit can cancel
the next. A creature's delayed cut uses saved steel and current player motion.
The original obstruction still counts. A new wall can also prevent the hit.
For example, a touch at 13.5 with three ticks of delay precedes a live touch
at 16.5. Version 1 keeps its old order and sight check.

For replay fields implement `Sweep.Collision` with scaled grip-space points and
world-space collision boxes. Plain `Field` fixtures have no swept solids.
`Late.Visit` shares attempts between direct and delayed hits. A landing or
automatic continuation renews attempts and wall cutoffs within the same
16-body limit. The first part touched reserves its body even on a block or
an immune target. Set the same `group` on strokes that share one attempt.

### Guard clips

Add `guard` beside `block` in a moveset's animation file. Either hand state and
each clip are optional. Keep `block` and `perfect` as the fallback. Here is
part of the [iron sword trial](art/README.md#guard-clips).

```json
"guard": {
  "empty": {
    "raise": "guard:sword_raise",
    "hold": "guard:sword_hold",
    "walk": "guard:sword_walk",
    "release": "guard:sword_release",
    "recoil_light": "guard:sword_recoil_light",
    "recoil_heavy": "guard:sword_recoil_heavy",
    "perfect": "guard:sword_perfect",
    "broken": "guard:sword_broken"
  },
  "shield": {
    "raise": "guard:shield_raise",
    "hold": "guard:shield_hold",
    "walk": "guard:shield_walk"
  }
}
```

For each ID supply the compiled `clip` with own view in the resource pack and
its matching `path` in the data pack. The hands follow `main` and, with a shield,
`off`. Other off-hand items keep the old poses. Guard still covers immediately.
The raise blends from the current stance over the first tick and settles into
the hold. The walk loops under the hold, advancing with distance. Draw for
0.108 blocks per tick with a weapon (half speed) and 0.043 behind a shield
(one fifth of normal walk). These are reference speeds for the feet.

The server chooses heavy recoil at **6 or more damage points prevented**,
light below that. For example, a 10-point hit at 60% reduction is heavy.
Perfect and broken guards have their own reactions. Only actual knockback
moves the player during recoil. A confirmed reply takes over from the perfect
pose and follows the step drawn for its node.

### Automatic guard replies

Set `binding.responses.weapon` and `binding.responses.shield` on a version 2
light graph. Each target names a graph, node and entry in the same validated
bundle. Use the start of a node without a speed clock, exits, milestone, throw
or flight. Give it zero stagger and one blow. The stock counter uses seven
ticks with the blow at `[3, 4]`. The stock shove uses five ticks with the blow
at `[1, 2]`. Packs can use either timing for either response.
Use the main `edge` for a weapon or the actual shield hand's `face` for a shove.
The shove spends the push budget as knockback strength per body. Set
`interrupts` to open ordinary enemies for the configured interval.
Leave out a response to disable it for that style.

A moveset can also name a separate version 2 reply graph in `moves.guard`.
This takes priority with an empty off hand or an off-hand shield. It lets the
trial use the stock sword's light and heavy attacks. Put each reply's own
`clip` on its graph node, with matching motion support and manifest entry.

By default weapons without a version 2 style use `slop_combat:guard_reply`, as do
offhand shields. A main-hand shield uses `slop_combat:shield_reply`.
The cut uses damage and wear credit. Neither stock reply pays proc,
resource or combo credit.

### Several blows in one move

[Draw several passes](art/README.md#several-blows-in-one-drawing) on the same
clock. Give each graph blow its own `id`, `at` interval and matching profile
stroke. Each can hit the same victim once unless the strokes share a group.
Gaps do no damage. In an ordinary multi-hit cut the hands lock to the path
half a game tick before each pass and release at its end.

A blow's optional `contact` marks the intended contact in node ticks inside
`at`, including its endpoints. The sweep decides when it actually connects.
The optional `sound` plays at the point of confirmed damage alongside the usual
sounds. Use `cue` for a contact effect. The film stand records the marks and
actual hits separately.

Author new first-person swings in Blender.
Start with a rough on the eye camera, check the projected drum at 80 Hz
and review at real speed through the start of the next attack. Keep the
reference beside the rough until the follow-through and return are approved.
For the 56-tick hammer study, play the reference at 1.5× and check how
much of the head remains in view through each low turn. Compare shaft
twist, both forearm turns and fist speeds in the same phases. The centre
alone can trace a smooth line while the wrist flips. Main matches the
damage marks at 8, 21⅓ and 41⅓ ticks. Use Long to compare the rise
with three extra ticks before the second hit. Check the two sleeve
entries along the bottom edge and watch the rear fist through each hit.
The arm solve leaves the hammer curves intact.

The current trial still uses a [`swing` word](art/README.md#first-person-swings) on each blow.
The first-person view uses the stock hammer’s light cut, mirrored or
tilted 36 degrees for the descending cuts. A long
wind-up or pause leaves the weapon quiet at the side. The contact tick still
comes from the third-person take. Stock weapons keep their existing moves.

Three optional fields on a graph blow control its impact on a player attack.

- `push_strength` scales the existing push share from 0 to 1 (default 1).
  The profile budget still limits what the blow can spend.
- `push_direction` gives the direction as [left, up, forward] relative to the
  move's facing. Use a finite vector at least .0001 long. Its length is ignored
  after normalization. Mirroring flips left. For example, `[1, 0, 0]` sends
  the target left without a hop. The reaction follows the same direction.
  Resistance, blocking and collisions still apply. Sprint and enchantment
  bonuses keep their vanilla direction. Omit the field for the usual push
  away from the attacker and reaction along the weapon path.
- `hit_stop` holds the attacker's pose for 0 to 2 game ticks on the first
  confirmed hit of this blow, scaled by the client's `stop` setting.
  Zero skips the pause. Omit it for the usual .58 tick on the first damaging
  blow and on interrupting blows. The pose catches up within four ticks.
  The attack clock, movement, contacts and input windows keep running.

### Hit credit in a version 2 trial

Each node sets a `budget`. Multiply each value by the matching stroke's
`share` to get damage, stagger points, push, exhaustion, proc, resource and
wear. The first node sets the action limits even on a miss. For example,
split 30 stagger points with shares 0.5, 0.25 and 0.25 for 15, 7.5 and 7.5.
A fourth blow has no points left. A second enemy gets its own 30. Keep
graph damage and stagger consistent with these products to avoid warnings.

Only actual health or absorption loss earns hit credit. Effects read
`HitShare.of` and resource consumers read `HitShare.resourceOf`. A resource
share grants no stamina by itself. A guard costs according to the damage
share. Wear counts once per successful blow of each hand across the crowd.
A missing hand contributes nothing. Fractional wear and enchantment progress
carry over, with at most one vanilla call of each kind per eligible hit.

List light steps in `binding.milestones`, for example `["open", "turn", "finish"]`.
Give variants of a step the same `milestone`. A click must hurt an enemy
on its marked node. A landing may carry the mark. Two marks in one click,
a missed step, a shortcut or a repeated step break the sequence. A normal
woven ability preserves progress without adding a step. A heavy, guard,
interruption, changed grip or expired link ends the attempt. Completing the
list pays the full combo once. An empty list grants no full combos.

### Choosing a return

Set `buffer` on a moveset in game ticks (nonnegative, default 6). A pair inherits the main
hand setting. Set it on a graph to override the weapon for that move.
A profile node’s own `buffer` wins over both. Zero disables early queuing. The newest down in the buffer wins. Once the window opens the
attack is reserved. A change of direction can still steer its return. Release settles light. A heavy requires an explicit
hold message and enough elapsed server ticks, including the down tick. Without a heavy, down settles immediately. An abandoned opening
press times out after the hold threshold plus the existing three ticks of network allowance.

In the test style, wrath opens at 3.2 and accepts a buffered press from its start through 18 at speed 1.6. A tap at 5 returns
at 8. A hold at 5 can settle at 10. At 19 a fresh tap starts wrath. The deadline includes
the last tick and also applies to settlement. At dispatch the first matching exit wins.
Omitting its target refuses the request. Each entry takes the current speed and starts
at the target’s `entry`. Use a clip marker such as `"catch"` or a node tick such
as `1.5` (before the node end). Earlier strikes, cues and step travel are skipped.
A strike spanning entry sweeps only its remaining interval. Throws and launches
must still be ahead. The usual correction blends during the new clip.
A live return keeps the action facing. A late one takes current aim.

At a clip change both views carry the last visible motion into the new drawing.
The client estimates velocity from two rendered poses. It fades the position and
rotation differences to zero while the new clip runs. Consecutive parts of the
same drawing can play straight through. For a version 2 move, set the cosmetic
marker `blend_end` to an absolute clip tick. Entering at 3 with a marker at 8
allows five clip ticks at normal speed, subject to the hand lock before a blow.
Without a marker the default is three game ticks. This changes no server path.

Roll windows include their start and exclude their end. A roll at 1 in the test flurry
waits until 3. It cancels later blows and keeps the node for a fresh return within the
original deadline. A legal weave supersedes the tap, pays on entry and pauses the
predecessor's clock until normal completion. Interrupting it discards the return.

During a live move, `Course` moves and sweeps up to the later of `yield_at` and
settlement. It then asks the player to decide and spends any remaining fraction of
the tick on the chosen node. A refusal consumes the request. At the same instant a
legal weave takes priority over an attack, then an automatic exit gets its turn.
The sprint test opener lasts 12 ticks. A tap at 5 leaves at 8 on both server and
prediction. A second tap at 12 leads to high at 13.5, then automatically to wrath
at 16. An automatic continuation keeps the action and click. C3 still needs to
carry the victim cap across that transition. `ExitTest` pins the current reset.

### Recovering from a fall

For an isolated trial run `:mods:combat:prepareSketch` and then
`python3 -B mods/combat/art/trial/recover/recover.py --stage` from the root.
Enable both sketch packs in a disposable world. Tap the mace once and wait.
The fighter drops after the head, rests low and gets up. Tap again during the
fall or while down to lift into a blow. A tap on one knee picks up the same
blow at its knee marker. Roll or guard during the get-up to break away.
[film.py](art/trial/recover/film.py) writes the two branches for BossShots.

A version 2 profile node can declare a `body` track in node ticks.

```json
"body": [
  {"at": 0, "state": "standing"},
  {"at": 28, "state": "kneeling"},
  {"at": 31, "state": "prone"}
]
```

Start at zero and increase through at most the node end. The last key reached
at dispatch supplies an exit condition, including on late entries. Pick the
next attack with `light` or `heavy` and a resting clip with `auto`. For example,
give the slam an automatic exit with `"when": ["prone"]` to the low wait.
End each list with an unconditional row. Author the wait and rise as nodes
with their own body tracks, empty blows, attack exits and roll windows. Guard
uses its usual interruption. Ending the run releases the posture. Omitting
the track leaves targeting and exit facts alone.

| State | Combat target height | Incoming hit condition |
|---|---|---|
| `standing` | Full | `struck_standing` |
| `kneeling` | 65% | `struck_kneeling` |
| `prone` | 35% | `struck_prone` |
| `airborne` | Full at the moving feet | `struck_airborne` |

Without a drawn target these heights scale the player box from the feet.
They affect
Combat swings and move sweeps against players. The footprint, terrain collision,
vanilla projectiles and eyes stay unchanged. Use a lift or flight for travel.
The `airborne` posture alone never launches the player.

Damage and knockback follow the usual rules in every state. Unblocked damage
from another living entity records the condition for the rest of that node,
even if the player changes posture. In this study only a hit during the first
low wait adds a second wait. Both waits accept input. Other hits let the
movement continue. The existing `hurt` condition describes outgoing hits.

### Taking hits in a drawn pose

Set `hurt=True` on a sketch `Move` to follow the pelvis, upper chest and head.
The recovery pack above and the trial dagger dash use it. Fire an arrow
horizontally 1.55 blocks above the floor during the low wait, then aim low
at the head. Try a cut across the space the dash leaves above the hips.
The movement box and eyes stay where the game puts them.

The compiler reads `extras.slop_hurt` alongside `slop_support`. It writes
`hurt_pelvis`, `hurt_chest` and `hurt_head` from the packed joints into the
blade path. All three tracks on a version 2 player move replace the posture
height for hits. The posture still selects exits. Each target is a half-block
cube. Arms, legs and client-only pose corrections are outside this model.

Combat moves sweep each part between server ticks and count the earliest
visible contact once. A delayed creature sweep can read the parts from the
stroke's tick for up to four ticks. Player attacks still use current targets.
Legacy swings test the parts without the usual extra reach for latency.

Vanilla projectiles using the shared projectile sweep keep their usual
margin, block checks and target search. A body part outside the upright
candidate search can still be missed. Ordinary mobs check their whole
attack box against each part. A mob at floor level can still reach a prone
player. There is no sword arc in that check. Attacks using their own
collision code, direct damage and player crosshair picking keep their rules.

### Jumping and rolling through a cut

When a weapon roll interrupts a cut, its drawing starts on the tick the
server takes payment. A drawn dodge without blows also starts on the
acting player's screen with the local step. Confirmation keeps that clock.
A roll requested before its window still waits for the opening.

In version 2 an ordinary jump can start even while the step carries the player.
The move keeps its clock, buffered input and spent blows through takeoff, a ceiling
and landing. A flight or a step with `lift` supplies its own launch while it
carries the player. The exit reads the change in height at the feet. The stock
tumble still takes the movement keys and suppresses jump.

A graph node can give its own `step` optional fields alongside it.

```json
{
  "step": [[0, 0, 0, 0], [1, 0, 0, 0.05], [4, 0, 0, 2], [6, 0, 0, 3]],
  "lift": [[1, 0], [2, 0.34375], [3, 1.34375], [4, 1.34375], [6, 0]],
  "inherit_speed": true
}
```

- [`ballistic`](../../docs/combat-flight.md#a-ballistic-vault) launches the
  fighter once. Gravity and optional impulses set the arc. The fall pose
  lasts longer over a ledge. Interrupt a carried leap in the air and the
  player tumbles on, skids and gets up. Try the sprint vault in the hammer
  trial or stage `art/trial/leaps/plunge.py` for the same launch from rest.
- `lift` gives pairs of node tick and drawn height in blocks. Use two or
  more increasing ticks inside the step and nonnegative heights with at least
  one positive height. Leave step Y at zero. Straight lines join the keys by default.
  Set `ease_lift` to ease into and out of each height. Repeat a height to hang.
  Set `cross_edges` to clear gaps even on arcs that start and end at zero.
  An attack leap protects its landing. Losing two hearts in the air ends
  the move and ordinary fall damage counts from release. Add `"fall_bonus": {}`
  beside `step` to scale damage and impact with the actual descent, from 1×
  at three blocks to 4× at 24. In the kit use `Motion(fall_bonus={}, knockout=4)`.
  See [curve settings and the ledge trial](../../docs/combat-flight.md#landing-a-blow).
  The player, collision box and weapon rise together. There is no protection
  from hits. A low ceiling or the edge of the floor can cut the rise short.
  Touchdown on a block reports a landing in the same node. Linking out early
  gives the next move control immediately.
- `inherit_speed` needs a forward step from tick zero. Out of a sprint, the
  first game tick can borrow forward distance from the rest of the step to
  match incoming speed as far as the step allows. The endpoint stays put.
- A step selected by steering or a way in replaces the node's own step and
  its options. Use neither option with a pass or flight. Old steps keep
  their own Y values.
- In the drawing kit use `Motion(lift=..., inherit_speed=True)` or supply
  combined height and forward keys with `travel`. The exporter takes the
  lifted height out of the drawing once. Try the trial hammer on a mace.
  Sprint and tap to vault, crouch and tap for the launcher, or tap three
  times from standing for the finisher.

For a step lasting at least 13 ticks from tick zero, try two arcs with `"lift": [[0,0],[2,0.75],[4,0],[5,0],[9,1.85],[13,0]]`.
A zero separates arcs. Two zeroes leave time on the ground. Each takeoff
uses the feet reached by the previous move and gets its own ceiling check.
A block can end the descent early. Touchdown reports a landing without
changing the node, its clock or its remaining blows.

For an aerial opener, start at tick zero with a positive height. For example,
`"lift": [[0,1.25],[2,1.05],[4,0.45]]` starts at the fighter's real height,
moves down 0.8 blocks over four node ticks, then releases into gravity with
the downward speed of the last leg. An arc open at either end can cross a
ledge. A positive last height ends the drawn lift, even if the step and swing
continue. Leave time in the step for the fall. A stationary step works too.
The actual floor decides where the fighter lands. If the move ends first,
ordinary movement takes over.

The kit measures the support path from its first position. Draw the full
heights when using `travel` or `lift`. Set `relative=True` with `lift`
when the poses are already relative to the moving feet. To rehearse both
paths, prepare the sketch classpath and run
`python3 -B mods/combat/art/sketch.py set mods/combat/art/trial/arcs/arcs.py --stage`.
Enable both sketch packs in a disposable world. With a mace, tap on level
ground or jump and tap at the top beside a three-block drop. The
[BossShots take](art/trial/arcs/arcs.shots) shows both from the side.
On a stand without Git, prepend `0 revision <commit>;` with the checkout's ID.

`motion.trim` limits the total horizontal distance in blocks of a post-roll step.
Core checks the target and the offer. If the lesser of the limit and the distance to
the target gap exceeds the drawn distance, the server scales the step along its
existing curve. It tells the owner where the feet arrived. A wall, a ledge or another
body can still shorten that step. Zero, no step, a pass or a flight leaves the offer
unspent. No second dash follows. The first swing uses up the opportunity in every case.

`MotionGameTest` uses flint and a test offer. The step covers 0.75 blocks on its own
and 1.5 or 4.9 with the offer. The test return starts at clip tick 10 on the rise,
9 on the way down and 8 on the ground. These are test markers. A1 still owns the
appearance of the feet in the air and on landing. Guard clears the move and its step together. The roll stroke adds no movement.

For integration, C1 should keep the fresh `Wish` at entry when calibrating the hands.
For integration, M2 owns jump, roll and trim movement. Supply actual support and travel
at the decision. Keep the fresh `Wish` at entry to measure each hand.
C2 can latch blade obstruction with `Rules.Facts.record(WALL)`.
Guard invalidates receipts, clears attack and ability state and drops the predecessor.
Only a hostile hit intercepted before cancellation can earn a perfect dodge.
Guard keeps an earned dodge until its original expiry. The recorder shows both events.
Peer agreement, new input rules and calibrated contact come in later rows. Keep trial
packs off live servers until those pieces are in place.

The [drawing tools](art/README.md#support-for-version-2) can also
export and check a support file with travel, foot contacts, grip sockets, weapon sections
and entry markers. Existing clips keep their format.

A client resource pack can supply [first-person clips](art/README.md#first-person-companions-for-version-2)
for a move and a separate version for a shield in the off hand. They change only
your view. The server still tests the same blade. No stock move includes these clips.
For a pinned trial revision, the server moves up to each decision and sweeps from the
feet it reached. At attack speed 2, wrath ends at 6.4. A linked middle cut spends the
remaining 0.6 tick immediately (0.078 blocks straight ahead on open ground), then asks
for 0.29 blocks in tick 8. A wall or another body can shorten either step. Removing it
doesn't restore lost distance. V1 still takes those first 0.368 blocks together in tick 8.

`Course.tick` takes a `Motion` for the trial. It receives absolute times within the tick.
Use `Footing.segments()` for the accepted path, including a stop or slide, and
`Footing.at(time)` on each segment. The four-argument footing still spans a whole tick.
The movement switch follows `Sync.pin`. Restore revision `v1` at a move boundary to
return to the stock path.

`Footing.forSweep()` extends one straight segment to give the existing sweep its
per-tick speed bound. Only sample it inside the segment's original time range.

The [drawing tools](art/README.md#support-for-version-2) can also
export and check a support file with travel, foot contacts, grip sockets, weapon sections
and entry markers. Existing clips keep their format.
The [version 2 contract](../../docs/combat-engine.md#move-profiles) and test reader
cover opt-in trials. Stock moves still use their existing graphs and paths.
The [drawing tools](art/README.md#support-for-version-2) export and check travel,
foot contacts, grip sockets, weapon sections and entry markers alongside the
existing clip format. To rebuild the stationary exit fixture, run
`python3 mods/combat/art/test/exits.py` and `:mods:combat:compileTestClips`.
If the clip changes, update its SHA-256 in the test manifest.

In the sword test a tap as wrath lands queues one middle cut at tick 8. Keeping the first press down through tick 8
can still give a heavy instead.

For integration, `Presses.provide` takes a lookup for the player and running move. Supply
the validated profile on both sides. It defaults to `Profile.LEGACY`. The key samples the
upcoming tick and the server checks its own clock. The trial changes when a press counts.
Both sides use the same opening and fractional exit times.

### Ground contacts

A move can report where the weapon touched a floor, wall or other solid face.
A leap also reports its landing on a block. These events change no blocks,
damage or timing. Authored ground cues use the contact position, surface
and strength. Ordinary jumps do not trigger flight landing cues.

Set `impact` on the moveset (0–2) or a named graph node (0–3). The node wins.
The [impact table](../../docs/combat-engine.md#ground-contacts) gives the defaults,
the speed scale and the fields in a `ground` trace row. Client effects can
listen with `ClientRuns.onGround`.

### Developer trace

[Compare a recorded take with a reference shot](art/compare.md) offline.
Review motion, silhouette, camera and light alongside the two clocks.

Core 0.98.0 or later can record live input and refusal reasons, node transitions,
milestones, wall stops, contacts and their cues, damage, guards and rolls. Recording
is off by default. Open `new CombatTrace(limit)` for a take, close it and use
`write(path)` for JSON Lines or `rows()` for an immutable snapshot. At overflow
the last slot marks the first lost row. Start a new take after a gap.

[How to read a trace](../../docs/combat-engine.md#how-to-read-a-trace) explains the
server and client rows. The [film stand](../../testbed/film/README.md#comparing-combat-observations)
records both in one process. No extra packets or profile changes are needed.

### Roll responses in a version 2 profile

Set either or both of `binding.responses.roll` and `binding.responses.perfect_dodge`
on the light profile. Each names a graph, node and entry. When the graph differs,
repeat the response on the destination profile so snapshots identify it. For weapons that still
use ordinary swings, put the independent graph and profile at `roll/<moveset>`
in the moveset namespace. For pairs append `/<off namespace>/<off moveset>`.
The shipped example is `slop_combat:roll/dagger/slop_combat/dagger`. It leaves
the usual paired combo intact.

A roll target with a `dodge` block on its profile node plays the node's full-body
clip and moves by its step. It sets its own price, duration, protection,
attack recovery and roll cooldown. Press F3 to see the paid numbers beside
the base for four seconds. A difference above 25% in duration or horizontal
travel produces a warning and still loads. The optional BossShots data pack
`slop_testbed:rolls` rehearses the kit drawings on daggers and an iron sword.
In that pack only, hold a diamond sword and press Roll with back for a
spring, right for a diagonal step, forward for a skid or left for a
shoulder roll. Start from rest and tap Attack during the move to try the
borrowed cut at ticks 10, 8, 18 or 6 respectively. Interrupting a cut can
still move the player without playing the spring. The
[trial drawings](art/trial/evade.py) mark `art.cosmetic.afterimage` in clip
ticks for a future pose capture. The mark alone draws nothing.

Use `roll_forward`, `roll_back`, `roll_left` and `roll_right` for movement variants,
or `air_roll` and the same suffixes for an airborne start. The latter spends an
air action. The body can turn through a cartwheel without tilting the camera.
Y steps lift the player and the collision box together. Guard keeps the original
recovery deadline. Queue an attack and change direction, crouch or jump to
choose an exit. See the [file guide](../../docs/combat-engine.md#weapon-rolls).

Without `dodge`, the roll stroke starts at the origin of a single node without flight or input exits.
The roll stroke has no step. Its swing clock scales to the configured roll length
and its sweep follows the player's accepted feet. The perfect dodge needs its own
milestone. It starts a fresh action with a separate per-body budget at roll exit.
It starts at the node origin without flight and can take ordinary buffered exits.
Add `perfect_dodge_left` and `perfect_dodge_right` beside the default response to
select other targets by held strafe at launch. Missing sides use the default.
With both variants and a default pass that specifies `beside`, the default
lane also selects the nearer side when neither strafe key is down. Give the
variants matching lanes and opposite pass sides. Both the choice and the
path mirror with the main hand. Omit the default to
leave the grant unused.

On a perfect dodge, `pass` normally measures a straight line along the look.
For a timed crossing, add these fields inside `pass` alongside `reach`, `wide`
and `behind`.

```json
{
  "side": "right",
  "beside": {"offset": 0.7, "tick": 3, "lane": 0.3}
}
```

`lane` adds blocks to each side of acquisition (0–8, default 0). The feet aim
`offset` blocks (0.7–1) beside the target centre on the named clip tick,
strictly between the step's first and last movement. After crossing, the
fighter stays in that lane and accelerates out to `behind` beyond the far
edge at the last moving key. The whole route must fit the step length and
clear terrain. Otherwise the ordinary step runs. The launch fixes the route.
Use `face` for a turn that tracks the target during recovery. An early link
can leave before that turn.

The dagger trial enables [drawn targets](#taking-hits-in-a-drawn-pose)
on both sides of the pass. Its collision box stays upright.

## Move networking

Guard cancels a hit hang, a landing window or a slide immediately. Guarding in
the air keeps the action and hang spent until the player lands.

Update the server and all players together. Configuration requires `slop_combat:engine_28`.
Use matching jars and packs to roll back.

The following notes extend [Move profiles](../../docs/combat-engine.md#move-profiles).

- The server numbers received commands across channels within an actor life. Match
  `CommandReply.command` and `number` to the original input. Graph commands share one counter for
  attacks, abilities and trial direction changes (`STEER`). A nonzero `skip` closes missing graph numbers from `skip` up to
  but excluding `number`. Duplicates and floods never enter the graph queue. `header.acknowledged`
  covers only the contiguous prefix of final server decisions. A later receipt can finish first.
  `header.graphAck` uses the graph counter. A v1 `REFUSED` end names the exact refused input.
- V1 still delegates immediately to the existing policy, including its own internal waits.
  Acceptance means that policy took the command. The trial retains a deferred decision with
  `Inbox.retain`, checks `Inbox.current` and answers with `Inbox.complete`.
  `PlayerMoves.guard` stops pending contacts through `Engine.stop` and calls
  `Sync.invalidate` on an accepted interruption. It closes old pending work even if
  the guard has already dropped by dispatch time.
- Each terminal `CommandReply` carries a lower-case `reason`. For example, a press
  outside the link window gets `outside_window`, its unmatched release gets
  `no_press`, and a second press after the window has taken one gets `ignored`. Missing,
  duplicate and flooded graph numbers still create no receipt.
- Bind the validated manifest with `Sync.pin` before trial input. Supply the entry name, clip
  offset and current support anchors. The default revision is `v1`, with the graph's own offset
  and no anchors. The trial checks both hands and pair eligibility on receipt, on dispatch and
  each tick. Wear alone does not advance the equipment revision. Server aim is sampled alongside
  commands. A changed trial aim also gets its own receipt.

### Which cut you see

The attack key starts the shared wind-up. The feet and the next input window
run locally. Even a numbered acceptance can leave the choice open until dispatch.
Except for the [charge trial](#holding-a-hammer-charge), both players see the blade follow the server's first active snapshot
for each visit. This can add about a round trip on the attacking screen. A refused
press shows no cut. The client spreads a clock correction across the pickup.
A link received late begins at its chosen catch. Joining a fight already in
progress still shows the current pose.
A matching step keeps its original start, even if the confirmation comes after
the step ended. Spacing uses the target's latest reported horizontal position
during knockback. Physical stops still check the body where it appears.

### Client corrections

The owner and spectators subscribe to full snapshots. The owner also listens for terminal
command replies. A visit identifies one occurrence of a node, even on a loop. The snapshot
selects the graph, entry, step, steering, hands, speed map, clip offset, pass route and flight
state. Its current feet and facing are independent of a thrown weapon's lock. Walking corrections
still use collision checks. The server alone charges costs and decides hits.

- `Prediction` keeps the last 64 command replies, handles gaps and exact refusals and asks for a
  full snapshot if it loses history. Recheck the waiting attack against the corrected window.
  Never send it again. A new life, generation, equipment or manifest drops old work.
- `RunClock` filters old visits, ends and duplicate contacts. `MoveReceiver` restores spectators
  from the current state, including a weapon block, wind-up or remaining roll time. Shield use
  still comes from the game's item state. A snapshot plays no past impacts.
- `Onlooker.player` follows the pass target between updates. The current snapshot in
  `MoveReceiver.latest` also carries ground and support anchors for presentation.
- `BranchReplayGameTest` covers correction at the same node, a server-only wall during Passing
  Cut, a late observer, a held guard, and command ordering. It compares simulation samples.
  Use a second client under latency to check the rendered grip, foot placement and camera.

The server answers snapshot requests at most once per tick.

`Playing` applies the correction after `MoveReceiver` selects a confirmed
visit or the matching predicted lift. It keeps the previous clip position
on the revised speed curve and eases the remaining time difference away.
An on-time part-tick exit keeps its fraction. Both views, hand paths and
grip sockets sample the corrected pose. World positions, hit decisions,
input windows and trail history keep their own clocks.

The easing takes at least twice the absolute time difference in game ticks.
This keeps its rate positive even when a predicted lift ends several ticks
ahead. A large correction can therefore outlast the pose blend and leave
the picture temporarily off the server's contact time. Compare both clients
in the [clock rehearsal](../../testbed/film/README.md#quarter-speed-clock-comparison).

## For other mods

`io.github.virtuouz.slop.combat.api` is stable: `Movesets.of(registryAccess, stack)` tells an
item's moveset, on the server and in the player's game, `HitShapes.register` adds a shape,
`Stamina.get` and `Stamina.spend` read and use a player's stamina on the server. A roll fires the
core's `CombatSignals.ROLL` once, and `ROLL_END` when it is over, on the server.

What a player's armor changes about rolls, stamina, blocks and knockback comes from the core's
`ArmorWeight`. A mod about armor gives it with `ArmorWeight.provide`. What a single weapon changes
about blocking with it comes from `WeaponGuard` in the same way.

`DualWielding.of(player)` tells the pair a player fights with. `DualWielding.ALLOW` adds a rule for
who may (register it on both sides), `DualWielding.grip()` is the grip attribute and
`DualWielding.oneHanded()` the component. A mod without this one adds a rule for one-handed stacks
with the core's `DualWield.oneHandedWhen`, as Slop Weapons does for its effect and gem. The core's `DualWield.paired` and `DualWield.striking`
tell other mods the same without this mod: during a hit of a pair, the striking weapon reads as the
main hand's item and the other as the off hand's.

A mod starts a [body movement](#body-movements) with the core's `BodyMoves.when(id, rank, rule)`, in
players' games: the rule gives a player's movement and since when, or null. It needs nothing of this
mod, and without this mod nobody asks. If several rules have an answer, the highest rank wins, and
among equal ones the ID that comes first in the alphabet. Use 0 for what a player does by themselves,
100 for a state such as being down, 200 for what somebody else does to them.

A mob gets a stagger bar with the core's `Stagger.register`. Its `StaggerTarget` gives the size for
one player (0 while it can't be filled), is told once when the bar is full, and may give the mob's
boss bar to draw under. A full bar is emptied when `WeakStates.STARTED` fires for the mob.
