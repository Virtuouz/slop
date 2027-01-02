# Moves: the contract of the combat rebuild

What every part of the rebuild (#457) shares. It is frozen: whoever needs a change asks the orchestrator, because others build on it. Numbers in files aren't frozen, their shape is. Today's combat runs beside it, untouched, until a weapon's new moves are approved.

Everything is in `mods/combat`. Packages are below `io.github.virtuouz.slop.combat`.

## The idea

- A **move** is a file, asked for by ID. The engine knows no weapon, no boss and no creature.
- A move is a **graph** of **nodes**. One click plays one node. A node may hold several blows, of both hands.
- A **blade path** says where each blade is at any time. The server sweeps it, the picture draws the weapon along it, the trail follows it. Nothing else says where a blade is.
- A **blow** is one pass of one edge. It strikes a victim once. Two hands are two blows.

## One way to count

| What | How |
|---|---|
| Axes | x to the **left**, y up, z forward, in blocks from the feet. The same as glTF, and as the world for someone who looks south (yaw 0) |
| Files | Drawn for a right-handed player. Left-handed ones are mirrored once, in `Run.world` |
| Blade | From the middle of the fist, +z along the blade. A butt end is an edge with z below 0 |
| Time in files | Ticks of the node's own clock. Fractions are fine everywhere |
| Time in the game | The server's ticks as `double`. Tick `n` covers the time from `n - 1` to `n` |
| Look up and down | Blades turn around the shoulders (`shoulders`) by the look's pitch, up to the node's `tilt` |

Nothing in the engine is random. If something ever has to be, its seed goes into the trace.

## Files

`data/<pack>/slop_combat/graph/<id>.json`. An example with every shape is [phrase.json](../mods/combat/src/test/resources/trace/graph/phrase.json); `leap.json` and `return.json` beside it have a leap and a throw.

| Field | Meaning |
|---|---|
| `clock` | `{"swing": 12.5}`: so many of the file's ticks are one swing at the weapon's speed. `{"least": 1.6}`: the game's ticks, but at least so many swings in all. Left out: the game's ticks |
| `ways` | Where it begins; the first that fits. `from`: `ground`, `sprint`, `air`, `roll`, `perfect_block`, `leap` (see below), or left out for always. `to`: a node. `step`: instead of the node's |
| `edges` | Names for what cuts: at least 2 points |
| `shoulders` | How high above the feet, 1.23 if left out as for a player. A tall boss needs its own |
| `keep` | Ticks after a node's end in which its links still count, 10 if left out |
| `nodes` | By name, see below |

A way in that stands for the second click is a node of its own whose link leads to the third.

| In a node | Meaning |
|---|---|
| `ticks` | How long |
| `clip`, `from` | The clip and path (one ID for both) and the tick in it where the node begins. One clip can hold a whole combo |
| `rest` | `[first, end]` of the clip, drawn if nothing follows. Only a picture: the player is free by then |
| `turn` | `[first, end, degrees a tick]`: when and how fast blows may turn toward the look. Otherwise the aim is locked |
| `tilt` | How far blades follow the look up and down, 45 degrees if left out |
| `roll_until` | Until when a roll may call it off. Left out: always. 0: never |
| `step` | `[tick, x, y, z]`, how far from the start. Several stages and steps back are fine |
| `air_phase` | Optional [fall and landing marks](combat-moves/landing.md) for an existing jump or ballistic throw |
| `lift`, `ease_lift`, `cross_edges`, `inherit_speed` | Optional [height curve and step controls](combat-flight.md) |
| `distance` | How near a player's step comes to whoever stands ahead, in blocks from the middle of the body to their edge. Left out: 0.7 of how far ahead the blade reaches in the node's blows, the shortest of them. See below |
| `pass` | `reach`, `behind`, `wide` and maybe `side`: a player's step goes past whoever stands ahead and ends behind them. See below |
| `face` | `[first, end, degrees a tick]`: when and how fast the move turns to whom it passed. Only with `pass`. See below |
| `steer` | Other steps for `forward`, `back`, `left`, `right`, by the key held at the press. No key, or one that isn't there: `step` |
| `links` | `on` (`light`, `heavy`), `if` (`hurt`: this action hurt somebody), `to` |
| `flight` | `launch`, `land` (first and last tick), `to`: the node that a landing leads into. See below |
| `throw` | `track`, `hand`, `leave`, `back`, and maybe `lock`: a weapon that leaves the hand. See below |
| `blows` | `id` (once in the file), `at` (`[first, end]`), `track`, `edge`, `radius`, `damage` (a factor), `stagger` (points), `interrupts`, `cue` |

`data/<pack>/slop_combat/path/<id>.json` is the blade path: keys `[tick, x, y, z, qx, qy, qz, qw]` for `main`, `off` and things of their own. `assets/<pack>/slop_combat/clip/<id>.clip` is the drawn body, without blades. The compiler writes both from one glTF, see [art](../mods/combat/art/README.md).

**Two kinds of throw.** Both have a path of their own (`track`), and the blows on it lie between `leave` and `back`.

- **With `lock`** it flies away. From that tick on its path stays where the body stood then and is shown as a warning. It stops at the first block.
- **Without `lock`** it only turns loose near the hands and goes with the body and its step. No weapon's phrase does that; it is there for later abilities. As it leaves, the engine looks once whether a block is in its way. If so, it stays in the hand (`Run.held`): the blows then follow the hand's own path, `main` or `off`, so that path must have the same turns in it. A wall between the eyes and a victim protects as with any blow.

`Run.track` picks the right path, so sweep, picture and trail agree. As soon as the run ends, by a roll, a guard or a hit, the weapon is in the hand again.

**Distance.** A step that ends in the enemy's face leaves the blade no room, and in first person they hide it. So a player's step ends at `distance` from the first one it would run into, big or small, friends too, but not one's own pets.

- If they are nearer already, it doesn't go forward, and it never pushes back. Steps past somebody, back or aside are free.
- The default grows with the weapon's length. A thrown weapon doesn't count for it. Without a blow, and in a leap, the step stops only right before them.
- `0` does the same, for a dash. A step still doesn't go through anybody.
- Nothing is sent for it: both games reckon it from the move and the bodies around. Theirs shows an enemy who comes a little later, so there it may end a little nearer, and that counts.

**Passing.** A node with a `pass` looks once, before its step first moves the body, whether it can go past the first one ahead. An example is [pass.json](../mods/combat/src/gametest/resources/data/slop_combat_test/slop_combat/graph/pass.json):

```json
"step": [[2, 0, 0, 0], [9, 0, 0, 3]],
"pass": {"reach": 3.5, "behind": 1.1, "wide": 1.6},
"face": [3, 19, 30]
```

- **Whom.** The first body that the step would run into, straight along the facing of the move, whose near edge is within `reach` blocks of the body's middle. Nobody is picked by the look, and a player's game names nobody. It is passed only if the player may hurt it (no ally, no player whom teams or the server's rules protect, no pet of their own) and it is no wider than `wide`. A large boss is too wide.
- **Which way.** Out to their side, along it and back in behind them, 0.15 blocks clear of them all the way, ending straight behind them with the body's middle `behind` blocks from their far edge. Their left as the body sees it is tried first, then their right; `"side": "right"` and a left-handed body turn that round.
- **Only a way the body can walk whole:** ground under every part of it, no more than a walking step up or down at a time (slabs and stairs are fine), room for the body, nobody else in it, no water and no lava, and a free place to stand at the end. So it never goes through a wall, off a ledge, through a doorway that the enemy fills or into a closed crowd, and it never pushes anybody.
- **Otherwise the step is the node's own,** with its `distance`: with nobody ahead, somebody who can't be passed, or no way on either side. The node's blows are the same either way. That is the cut on the spot, and the gliding cut with nobody there.
- **How fast.** The way takes as long as the node's `step`: at any moment the body has gone as much of its way as the step has gone of its own. A longer way is a faster glide. `steer` and a way in's own step don't count in a pass. No `flight` in such a node.
- **While it passes** the step keeps no `distance`, but still stops before anybody who walks into its way, at ledges and at lava, as every step does.
- **Both sides reckon it** (`Pass.find`), the server as the truth. The server tells what it found for every such node, with `RunMessage` once more; a player's game that saw it differently, because it shows others a little late or doesn't know the server's rules for players, takes the server's way and walks the difference off (`Run.passed`, `Prediction.agree`).
- Only players pass. A creature's node with `pass` runs its own step.

**Facing.** While a node's `face` lasts and it has passed somebody, the move turns to them by itself, the shortest way, by at most so many degrees a tick. It takes 3 ticks to get up to that speed and slows down toward the end, so nothing jerks. The pitch stays.

- **The look adds nothing to the facing meanwhile.** Both sides reckon the turn from where the body and the passed one are (`Travel.turned`), so no player's game can gain a wider or a longer turn than the file gives. `turn` doesn't count in those ticks. Without somebody passed, `face` does nothing and `turn` counts as ever.
- **The view goes with it** in the player's own game, if they want that: `turn_look` in `slop_combat_client.json`, on if left out. `LookTurn` adds what the move turned in the last tick to the look, a part with every picture, and never reads or holds the mouse: what the player turns comes on top. With the setting off the view stays, and the move, its step and its blows are the same.
- **The server is told nothing new.** What follows the node faces where the body looks then (rules 13 and 17), which the server knows from the game's own words about the look, as for any turn of the mouse; they wait with the presses after a hitch. So with `turn_look` off the next blow follows the real look by itself.
- **One question for whoever else turns the look,** such as the camera's lock (#485): `LookTurn.turns()` says whether a move turns this player's look now. It waits meanwhile.
- End `face` a few ticks before the node does, so the turn has come to rest when the next blow begins.

**From move to move.** A creature begins its next move in `Doer.over`. After a move that ran its course the new one begins at that very moment, also in the middle of a tick, and players hear of both as one. `MoveDriver.Entry` says how it gets there: by how many degrees it turns, how far it steps the new way (`approach`), and how long that takes.

- **Blows go the new way from the start**, only the drawn body still turns. So no blow, throw or leap may come before that time is over, or the move doesn't begin.
- `MoveView.Shown.passage` says how far the body has got. Until it is 1, whoever draws it blends the last move's end into the new one. `at` always gives the running move's own path.
- After its move a creature faces the way its blows went.

**Leaps.** A node with a `flight` moves by its `step`, also up and down. The engine finds out by itself what no file has to say:

- **May it begin?** A way in with `"from": "leap"` needs firm ground, no water or lava, and air above the leap's own path for the whole body. Put a move on the ground after it as the next way, or nothing begins. A wall or a drop ahead is no reason against a leap.
- **How far?** In the tick of the take-off it looks again (`Leap.reach`). If something is in the way, or no safe ground is where it would land, it gets shorter, as high as before: down to the last place where it can land, or on the spot if there is none (`Run.far`). Ground counts if the step reaches down to it by the last `land` tick, so a step that ends 1.5 lower may leap down 1.5. It looks along the facing of the move, not where the body looks by then. That is why `turn` must end before the launch.
- **Landing late:** draw the flight up to the last `land` tick, with the blade waiting.
- **Landing early:** the next node begins at once. If both nodes are parts of **one clip**, with the landing's `from` after the flight, the blade doesn't jump: within one tick it runs through what is left of the flight and the first tick of the landing (`Run.behind`). The node's clock is below 0 until its own first tick comes. So its blow is swept whole, only faster, and what the blade passes before that hurts nobody. Sweep, trail and weapon follow by themselves. The body jumps in shape, so area 4 blends it over that tick. With two clips the blade jumps too, and area 4 blends both.
- **Not landing** by the last `land` tick, or too early: the move is over (`FELL`), and the body falls.

Graphs and paths are read as the world starts and sent to players. A wrong file is named in the log with the place and the reason, and left out.

### Ground contacts

A moveset can set `impact` to a whole number from 0 to 2. A named graph node
can override it in either direction with 0 to 3. For example, put `"impact": 3`
beside `"ticks"` on the node that lands a slam. The kit writes the same field
from `Move(..., impact=3)`. Omit it to use the striking hand's weapon.

| Impact | Intended mark | Weapon default |
|---|---|---|
| 0 | None | Dagger, unknown or empty hand |
| 1 | Scuff | Sword, axe, mace |
| 2 | Crack | Hammer, ultra greatsword |
| 3 | Crater | Explicit node only |

Older movesets without the field use the table by moveset path. Each visit
reports the earliest block face touched in each distinct blow interval
`[first, end)`. Blows with identical intervals share that first touch.
Calibrated moves use the solid section. Stock moves observe the edge without
changing what stops a blow. A landing has its own event on the flight visit
with an empty blow name. It needs a supporting collision face under the feet.
The destination node's impact takes precedence over the flight node's.
Only landings of impact 2 or higher are meant to leave a mark.

`ClientRuns.onGround` receives a `GroundMessage` for the attacker and observers.
`GroundContact.time` is the server tick including its fraction. Use `phase` and
`clip` for the two animation clocks. Speed is in blocks per server tick at the
touching point. On landing use the first landing blow's tip on approach, the
main grip for a landing without a blow, or the feet if the track is missing.
Strength is `impact × min(speed, 1)`. The [kit](../mods/combat/art/README.md#effect-cues) can cue a Core effect at the contact. Stock moves have no cues.

The recorder's `ground` row uses the sweep's `point`, `normal`, `contact` time
and `surface` (block state). Its `reason` lists `impact`, `speed` and `strength`.
Match by visit and blow. Late hit checks and joining spectators never replay marks.

## Rules

These are the stock rules. See [Move profiles](#move-profiles) for the version 2 contract.

1. **Presses.** One counts in the last 4 ticks of a node, or in the last half of the time after its last blow if that is shorter. The newest player down up to `buffer` game ticks earlier waits for that opening (profile node overrides graph, graph overrides moveset, default 6, nonnegative). Once open the attack is reserved, and the next node begins exactly at the end of this one, with its fraction.
2. **Rolls.** One cancels, except less than 2 ticks before a blade lands: then it waits until that blow is over.
3. **Slow weapons** gather and recover longer. A strike never takes more than 3 of the game's ticks, unless the file says so.
4. **Reach** is where the blade passes. The asker's length stretches the edge, never the victim's box.
5. **Blocks.** A solid block between the eyes and the place that was struck stops a blow. A thrown weapon stops at the first block on its way and hurts nobody after that. A blade that only brushes a wall goes on.
6. **Once.** A victim is noted before anything is done to it, also if it guards or rolls. At most 16 victims an action.
7. **Effects count by share.** What a hit sets off counts by `Blow.share()`, where a whole swing is 1. Otherwise a kind with more, smaller blows would be stronger. The engine says it with the core's `HitShare.during`, effects read `HitShare.of(attacker)`.
8. **Balance.** With `clock.swing`, the damage of a whole phrase is worth its time within 2 %, and that of each node within a quarter. The log says so if not. A pair's bonus isn't in the file.
9. **Order in a tick:** may it go on, movement, hits by time and then by entity number, what comes next.
10. **Delay.** All of it goes by the line as the server measures and smooths it, never by what a player's game says, and by 4 ticks at most.
    - **A player strikes a creature:** the server looks back to where it was. Never for players or bosses.
    - **A creature strikes a player** (`Late`): the server waits that long and then looks whether the blade of back then meets the player where they are now. So a dodge that is in time on their screen counts. Nothing they did meanwhile is taken back, and red flash, throw and sound come with the damage. The blow is dropped if the creature dies, unloads or is stopped, or if the player leaves, dies or changes dimension.
    - **Between players** nothing of this applies.
11. **Steps are whole.** The next node begins in the middle of a tick. That tick still moves by the old one, and the next tick makes up for it (`Travel.wanted`). So a phrase goes exactly as far as its steps say. A player's game must count the same way. A node takes longer than a tick.
12. **Put elsewhere.** If a body got more than 2 blocks further in a tick than its speed explains, the tick begins at the new place: nobody in between is struck, and the move goes on. In another dimension, or after death, the move ends (`STOPPED`).
13. **The ended move.** A link still counts `keep` ticks after the end, but the engine forgets a run that is over. **Area 1 remembers it**, in `PlayerMoves`: the last run and its end, as `Fighter.over` gives them. After `DONE` a press goes through `Rules.link` and then `Engine.start(fighter, run)`, and otherwise begins anew with `Ask`. Either way the run faces where the body looks at that moment, because it was free in between. A link that was pressed in time keeps the facing of the running move. The action number goes on either way. Anything but `DONE`, another weapon or a roll forgets it. Area 3 remembers nothing: it sends what `Sync` is told.
14. **The server decides.** A player's game sends presses and keys, never a move, a place or a hit.

## Move profiles

The numbered rules above describe **v1**. D1–D4 (2026-12-30, #772) authorize the following opt-in
replacement. Stock weapons still use v1.
All Java names below are in `impl.move`. See the [complete test companion](../mods/combat/src/test/resources/profile/sword_heavy.json).

### Files and binding

For graph `pack:cut`, use `data/pack/slop_combat/profile/cut.json`. One companion per graph, including
heavy, pass and reply graphs. Keep graph and path bytes independent. `Profile.codec(file)` names the
file on decode errors. `Profile.Source.codec(file)` reads the pair as `{graph, profile?}` for tools.
T2 can call `new Profile.Source(graph, profile).problem()` on decoded registry values (null means valid).
Reject errors including partial results.

* No companion, `{}` or `{"version":1}` means `Profile.LEGACY`. Use exactly today's Graph, Plan,
  Timing, Rules, press gates, late links, roll delays, speed, movement, contact, guard, rewards,
  selection and fallback. No synthesized windows or extra asset requirements. Existing swings stay swings.
* `Profile(version, rules)` requires numeric 2 for `rules` and requires `rules` for 2.
  `Companion(binding, nodes, openers?, plunge_height?, air_limit?)` covers exactly the graph's node names. Each
  `Node(motion, exits, roll, budget, blows, milestone?, dodge?)` covers exactly that node's blow IDs.
  Omit milestone for no credit. Empty lists/maps explicitly allow none. All other fields required
  unless marked `?` below. Use snake_case in JSON, Java camelCase, lower-case enum names,
  Graph names for local keys, resource IDs for files. Bounds inclusive and finite.
* `Binding(stance, rig, main, off?, manifest, required, responses, milestones)` names the animation,
  rig, main and optional second calibration (absent for one implement), and release manifest by ID.
  `required` lists one or more graph IDs including self. `responses` maps any of `weapon`, `shield`, `roll`,
  `perfect_dodge` and the [weapon roll variants](#weapon-rolls) to a Target. Omission grants nothing. `milestones` lists ordered local names,
  last is finisher, empty disables phrase reward. The light graph's binding governs the style.
* T2 stages all required graphs transitively in effective pack order. Require declared heavy, ability,
  pair hands and eligible replies, matching rigs, unique names in the milestone list, reachable targets, valid windows
  and no automatic cycles. Keep Graph's reachability checks (include structural links for internal
  branches). Check paths, rest, stand, hand tracks, sockets, hashes, entry bridges and support with P1.
  Bind by selected style and graph ID. Use a distinct graph ID for incompatible bindings.
  A v2 required list demands valid v2 companions even for otherwise legacy IDs. Treat a present
  but unreadable companion as a failed revision. Only absence outside that list or a valid v1
  companion outside it selects compatibility.
  Pin manifest revision across data and client art, switch together at a boundary. Invalid declared v2
  keeps the last valid bundle or disables the route on first load. Never silently use v1 or an arc.
  Log pack, pair, style, graph/node, file, field, expected revision and reason. Restart for world-start
  registries. Roll back matching peers and data together.

### Weapon rolls

Use `engine_26` on both ends. The server returns the paid roll's duration,
attack recovery, cooldown and comparison with the base. The protection
snapshot uses inclusive server ticks. Guard or an early attack exit cuts
it short without changing the expiry of a dodge already earned.

#### Import a kit roll

The [kit format](../mods/combat/art/README.md#the-roll-file) is a **build-time**
input. Run `:mods:combat:rollTrial` from the repository root. It bakes the
three Python files, runs ClipCompiler and writes a pack under
`mods/combat/build/rollTrial/pack`. With `-Pshots`, BossShots makes its clips
available and `2 packs slop_testbed:rolls;` enables the data in a new world.
Hold a dagger, two daggers or an iron sword. The pair has left and right
drawings only. The stand supplies the borrowed attack clips. Run
`:mods:combat:test -Pshots --tests '*RollPackTest'` to check the bindings.

[roll_pack.py](../mods/combat/art/roll_pack.py) reads a version 1 sibling
JSON or the same object from `extras.slop_roll`. If both exist they must
agree. `way` selects the response. `may_begin_in_air` adds the corresponding
air response. `step` supplies cumulative root travel and `travel` checks its
endpoint. Kit `turn` quaternions and `height` describe the drawn silhouette.
Both are already in the body joints. The importer checks their time rows
and sets `drawn:true`. This bypasses stance blending and foot and fist
placement. Never add a second turn or lift. The upright collision box
follows the step. The first-person drawing leaves aim and horizon alone.

The kit derives steps and gaps from the plants. Plant points and brushes
are drawing references. During `air` spans [from,to) root motion ignores
the floor probe and stops at walls. Outside them the player falls if the
body has no floor, even when the drawing shows a plant. Protection is
independent. The kit's `protect` gives inclusive start and end, `cost`
is before equipment and `rest` is cooldown after the full duration.

Each stroke becomes a blow on its named hand's baked track, with the
direction prefixed to keep IDs unique. Only IDs in `dodge.optional` need
Attack held during the sweep. The trial splits a 0.7 damage budget across
the cuts. `leave` is the earliest buffered light exit. Resolve named
`exits` against the weapon's attack nodes at that tick, specific conditions
before the generic After roll. The trial borrows the approach cut for singles
and the previous dagger attacks for the pair. These bindings and prices
are for rehearsal only.

#### Author a graph directly

Start with a v2 light graph. The runnable placeholder is
[wheel.json](../mods/combat/src/gametest/resources/data/slop_combat_test/slop_combat/profile/wheel.json)
and its [graph](../mods/combat/src/gametest/resources/data/slop_combat_test/slop_combat/graph/wheel.json).
The test stand maps bamboo to this style. Its drawing is the Combat sword trial.
No shipped weapon has an air roll.

For a style `pack:cut` and drawing `pack:wheel`, export the usual files.

* In `data/pack/slop_combat/weapon/cut.json` route the main-hand item to
  `pack:cut`. In `moveset/cut.json` set `moves.light` to `pack:cut`.
  Use the matching main/off binding when authoring a pair. For legacy swings
  the [separate graph convention](../mods/combat/README.md#roll-responses-in-a-version-2-profile) still works for roll strokes and perfect replies.
* Put the full-body SLCP in `assets/pack/slop_combat/clip/wheel.clip`.
  Put the full baked support file in `assets/pack/slop_combat/support/wheel.json`
  for client sockets and feet. Mark the feet released while inverted.
  Export its matching `data/pack/slop_combat/path/wheel.json` and
  `support/wheel.json` with stand, calibrated grip tracks, strike and solid
  sections and an entry at the first frame. Register the clip ID, duration,
  sockets, bridges and digest in the style's manifest. Keep the body turn
  below **out** of the baked tracks and SLCP. A first-person companion can
  animate hands and items independently. Keep the sight line clear.
* In `graph/cut.json` add the node below to `nodes`. Make it reachable
  structurally, e.g. append `{"to":"wheel"}` after the ordinary default
  in `ways`. Use normal attack nodes for openers. The step uses cumulative
  blocks from the feet, positive left, up and forward. Use the usual `steer`
  map to supply more than one curve for the same drawing. Graph `turn`
  limits following aim. It does not spin the model.

```json
{"clip":"pack:wheel","ticks":12,"from":0,
 "step":[[0,0,0,0],[3,0.8,0.4,0],[7,2,0.5,0],[12,3,0,0]]}
```

In `profile/cut.json` set
`rules.binding.responses.roll_left` to
`{"graph":"pack:cut","node":"wheel","entry":"start"}` and use this
`rules.nodes.wheel` (assuming entry `start` at clip tick 0 and a low attack
with its own `low` entry). Keep the ordinary profile version, manifest and
required graph list. A response in a different graph must repeat the same
target in the destination binding.

```json
{
  "motion":{"support":"pack:wheel","carry":0,"trim":0,"air_turn":0,"brake":0},
  "roll":[],
  "dodge":{"ticks":12,"cost":20,"recovery":2,"cooldown":8,"protect_from":1,"protect_through":6,
           "mirror":false,"turn":[[0,0,0,0],[0.5,0,0,-180],[1,0,0,-360]]},
  "exits":[
    {"on":"light","open":4,"yield_at":12,"late":0,"when":["crouch"],
     "target":{"graph":"pack:cut","node":"low","entry":"low"}},
    {"on":"light","open":4,"yield_at":12,"late":0}
  ],
  "budget":{"damage":0,"stagger":0,"push":0,"exhaustion":0,"proc":0,"resource":0,"wear":0},
  "blows":{}
}
```

* Use `roll` as the ground default and `air_roll` as the airborne default.
  Append `_forward`, `_back`, `_left` or `_right` to override either.
  The larger component relative to aim selects the variant. Idle rolls back.
  Left-handed players swap the lateral selection and mirror the drawing.
  Set `mirror` on a second node to reuse the same clip, path, body turn
  and base step reflected left to right. Explicit steer curves follow the key.
  Missing ground responses retain the configured tumble. An air response
  requires a positive `air_limit` and spends one action until supported.
  Without one the stock ground grace still applies.
* `dodge.ticks` is at least 2 game ticks for the entire node. All file times,
  including blows and exit windows, stretch uniformly. `cost` is 0–10000
  stamina before the usual equipment modifiers. `recovery` is the number of game
  ticks before an ordinary attack after the roll. Explicit exits can
  leave earlier. `cooldown` independently sets the ticks before the next
  roll, measured from the original end even after guard. Older profiles
  without `cooldown` use `recovery` for cooldown alone. Protected ages are inclusive from `protect_from`
  (default 0) to `protect_through` (at most duration, 0 disables).
  Second rolls halve the span and double cooldown. A guard ends motion,
  future strikes and protection immediately. An earned grant keeps its expiry.
* Optional `dodge.turn` has increasing
  `[fraction,yaw,pitch,roll]` keys. Fraction runs from 0 to 1. Use
  finite unwrapped degrees. Angles interpolate linearly from zero,
  then hold the last value. Finish upright. The engine uses Y-X-Z rotation
  about a pivot 0.9 blocks above the feet, with roll around forward.
  The third-person rig and swept tracks share the turn. Camera and aim stay
  independent. The upright collision box follows the step including Y,
  so a ceiling can shorten lift. Use Y keys for a flight phase within a roll,
  without a separate `flight` landing or `pass`. Blocked travel is discarded.
* Add ordinary graph blows and matching profile shares for a damaging roll.
  Leave the node's `roll` windows empty. Buffer attacks with `exits` and
  yield by the last file tick with zero late time. Sample crouch, movement
  or rising at exit, including a normal jump out of a carried step.
  A paid interception with `perfect_dodge` takes priority. The existing
  `roll` response **without** `dodge` still times a stroke over the stock
  tumble and leaves travel to it.

### Context stances

Protocol `engine_22` extends the synced v2 binding. Update both ends. A scalar
`stance` retains the original manifest check and moveset-based animation lookup.
To draw a bound file instead, use this value for `rules.binding.stance` in **every**
graph of the style, including the light graph.

```json
{"animation":"trial:load","rows":[
  {"when":["air"],"pose":"lift"},
  {"when":["crouch"],"pose":"low"},
  {"when":["supported","sprint","moved"],"pose":"run"},
  {"when":["supported","moved"],"pose":"walk"},
  {"pose":"rest"}
]}
```

Use 1–64 ordered rows. First match wins. All conditions must hold. End with
one unconditional row. No repeated conditions, contradictions or earlier
subset shadows. Allowed movement facts are `supported`, `air`, `hop`, `rising`,
`falling`, `plunge`, `landed`, `landed_hop`, `landed_sprint`, `slide`, `sprint`,
`crouch`, `wading`, `swimming`, `shield`, `moved`, `stopped`, `idle`, `forward`,
`back`, `left` and `right`. A tracking client skips predicates requiring keys,
including idle. Travel can disagree with keys. Guard overlays the winning pose.
The off slot selects a variant inside that pose. These rows have no targets,
events, contacts, input buffering or effect on move selection.

The manifest still contains the scalar animation ID and SHA-256 of its exact
bytes. The client checks local names in the solo section or, with an off
calibration, in `pair`. A failed replacement keeps previously accepted bound art.
Servers need no animation assets. See the [drawing format](../mods/combat/art/README.md#draw-a-stance)
for cycles, roles and the optional resource-only table.

### Replacements for v2

Times in files are fractional node ticks (converted with Timing, see [clock limits](combat-flight.md)), except `late` in game
ticks. Intervals are half-open except the inclusive press deadline. Graph still owns the clock,
ways, steering, flight, turn, clip, track and active spans. Rules 3, 8, 10, 12 and 14 stand.

| Rule | What stays | What changes and who implements it |
|---|---|---|
| 1 | Keep one press and its steering | Save the newest down until open. I2 uses ordered `exits` for ask, yield and entry instead of the last four ticks and Graph links. |
| 2 | Paid rolls cancel future work | I2 uses `roll` windows instead of `roll_until` and repeated two-tick delays. M2 owns motion, G1 guard interruption, G2/K1 replies. |
| 4 | Sweep the weapon, keep victim boxes | C1 maps each hand's saved roll to visible length about the grip, capped by calibration. C2 uses Stroke.surface on the graph track. No invisible extension or extra step. |
| 5 | Eye clearance and throw stops | C2 also tests Stroke.solid against collision shapes. First solid ends that stroke, even a shaft brush. Use the wall catch. Ignore noncolliding grass. |
| 6 | Reserve before callbacks, including denied hits, limit 16 | C2/C3 count distinct victim owners per action. Key by actor life, action, visit, blow ID (or tagged group) and owner. Preserve first part, point, normal and time. |
| 7 | HitShare and fractional wear | C3 pays each Budget channel by Stroke.share and milestone, replacing automatic damage-based credit. |
| 9 | Server order and fractional time | N1 stamps one queue. M1/C2 split at decisions and resolve by the order below. G1 defense wins unresolved ties. |
| 11 | Cumulative steps, one movement authority | M1 spends the remainder in the successor immediately. M2 combines trim, jump and roll. No next-tick debt. |
| 13 | Policy remembers normal completion, engine forgets | I2 uses explicit expiry and entry, renews speed at yield and hands back a woven predecessor once. N1/N2 replicate identity and correction. |

**Openers.** On a fresh player attack, resolve light or heavy as usual. In that graph
`rules.openers` is an ordered list of `Opener(when?, target?)` rows. Absent or empty
preserves Graph's ordered ways, including their step overrides. Otherwise evaluate once at
dispatch, after any wait. Use the first row whose conditions all hold. An absent target
refuses. End with an unconditional row. A later row containing every condition of an earlier
one is unreachable and fails loading. Use the exit Target format, in the selected graph,
with the same marker and offset checks. Take that node's steering and step directly.
Keep structural Graph links for reachability. Abilities, automatic transitions and a live
or remembered predecessor use their own rules.

```json
"openers": [
  {"when":["hop","forward"],"target":{"graph":"pack:cut","node":"aerial","entry":"start"}},
  {"when":["crouch"],"target":{"graph":"pack:cut","node":"low","entry":"start"}},
  {"target":{"graph":"pack:cut","node":"cut","entry":"start"}}
]
```

Openers and exits share the following observations.

* Direction starts with the accepted down. Every exit uses the latest accepted keys
  relative to look, including ability and auto. Diagonals match both axes. `idle` means neither
  axis. `moved` and `stopped` measure horizontal displacement, including drift or a step.
  To require both still feet and no input use `["idle","stopped"]`. Put directional rows
  before a broad `stopped` row so a wall cannot turn a forward press into an idle attack.
* Read `crouch` from the player's current sneak flag at dispatch. Use normal sneak walking
  between authored steps. By default sneak keeps the entire authored step. Set
  `motion.sneak_scale` (0–1, default 1) to scale horizontal step travel while sneaking.
  Normal collision and edge checks still apply.
* `hop` requires air and a transition from support with a rise over 0.2 blocks and
  at least 0.08 blocks of forward displacement along yaw in that sample. It lasts for
  the first ten airborne ticks at most, including descent, and clears on support.
  Combine with `rising` for early pickup or `forward` to require continued input at press.
  Walking off a ledge lacks the rise. This infers motion, so an upward shove can qualify.
  `landed` covers touchdown and the next three supported game ticks, even between attacks.
  `landed_hop` and `landed_sprint` restrict that catch to a detected hop or a sprint
  maintained through the air. Taking off clears the window.
* `rising` and `falling` use the sign of vertical travel. A fall at least
  `rules.plunge_height` blocks below last support (at least 0.1, default 3) also
  matches `plunge`. A ledge drop can qualify. The apex is not the reference.
* `sprint` includes the four ticks after sprinting. Pressing sneak on support in that
  window or during a sprint gives `slide` while sneaking on support. Author the slide
  distance with the node's step. Set `motion.keep_sprint` to true to restore sprint
  after vanilla attack knockback if the player was sprinting and isn't sneaking.
  The default is false.
* Openers also see air, rising, falling, supported, sprint, wading, swimming, shield,
  wall (horizontal collision), held (settled heavy), perfect and roll (unused recent roll,
  within ten ticks of its end). Visit events such as hurt and whiff belong to exits.

**Exits.** List `Exit(on, open, yield_at, late, when?, target?)` in priority order.
`on` is light, heavy, ability or auto (no press). Ask from open through yield_at,
then through yield_at + late (nonnegative game ticks). Require open ≤ yield_at ≤ node end
except for the landing hold below.
Keep the newest attack down in the buffer before open. Once open ignore repeats. That down can upgrade on
server-verified hold. Dispatch at the later of yield and settlement within the deadline.
Without a heavy, down settles light immediately. For wrath set open 3.2, yield 8, late 10.
At speed 1.6, age 18 still counts, 19 needs a fresh opener. Never cut at 5. A pending hold may settle after 8.
A live exit keeps action facing. After DONE a late start takes current look. A paid ability spends cooldown
on entry. A legal weave supersedes the tap and restores the predecessor's remaining link time only
on normal completion. Alone requires idle. A finisher ends the phrase. Cancellation clears memory.

At dispatch choose the first eligible exit with all `when` conditions true (default empty).
Latch hurt, blocked, wall and perfect on resolution. Whiff means no contact after the final attempt.
Sample rising, falling, landed, sprint, supported, air, wading, swimming, moved, stopped, held,
forward, back, left, right, shield, roll and perfect_dodge at exit using actual travel and controls.
`Target(graph, node, entry)` names the destination and its gameplay marker or numeric tick relative to the destination node. Absent target explicitly
refuses. Refuse if none matches. T2 requires a final unconditional case per offered input and
matching timing among variants. For ability exits match the target graph against the server-resolved
slot before applying conditions. Moveless abilities retain their own immediate policy. Auto normally fires
at yield without a command and has zero late time. To change moves on ordinary touchdown
give an auto row `landed` and open it before the expected contact. On a non-flight landing
table only, auto yield may exceed the node duration. Each excess tick holds
the final pose for one game tick without repeating steps or blows. Flight uses its own
landing target. The last row is the timeout case.

```json
"exits": [
  {"on":"auto","open":0,"yield_at":40,"late":0,"when":["landed"],
   "target":{"graph":"pack:cut","node":"catch","entry":"start"}},
  {"on":"auto","open":0,"yield_at":40,"late":0}
]
```

For a separate press saved in the air, put `landed` on a light or heavy return and
set its yield inside the catch window. A same-action auto transition takes no new press.
Give each new attack its own action and each node entry (including flight and auto
continuations) a new visit. Continuations retain action
caps. Freeze speed per visit. Ordinary wear or speed changes do not restart a cut.

**Air.** Set `rules.air_limit` to a positive number of attacks per stretch off support. Zero (default)
keeps the old unrestricted inputs. `air_ready` means ordinary air with budget remaining.
A new airborne action spends once even on miss. Auto and flight continuations share it.
The count follows the actor across nodes and weapons and clears on support.
With a positive limit a non-flight node may set `motion.hang` to a number of game ticks (default
0). The first damaging hit in eligible air holds height from the next tick, once per
stretch. The hold ends with the visit or an outside push. The ordinary fall resumes
with the saved vertical speed. No extra launch or fall-distance reset. Prediction waits
for confirmed contact and the server corrects feet during the hold.

**Defense.** List sorted disjoint `Window(open, close)` within the node. A roll outside a window
waits for the next opening or is refused if none remains. For R07 open at 3 so a roll at 1 drops the
later blows. G1 takes eligible guard immediately from either source, even in a roll. End roll protection.
Cancel any hit hang, landing window and slide on both sides. Keep spent air actions
and the spent hang until support returns. Clear
buffered commands, voluntary motion, deferred contacts, legacy reports and hand-back. Suppress
the old attack hold until release. Advance generation. Retain commitments and outside impulse. Lock ordinary
offense to the old recovery deadline. G2 grants one automatic reply for the first perfect per raise, after the protected
group (weapon or shield, ages 0–5 or 0–7 inclusive, rearm 10 after lowering). Spend 15 mob stagger
once. The stock counter cuts at [3,4) and ends at 7. The shield shoves at [1,2) and ends at 5.
No recursion, passive cover or new perfect on held return.
K1 uses roll for a roll attack and perfect_dodge for one dash only on intercepted hostile offense.

**Motion and art.** `Motion(support, carry, trim, air_turn, brake, sneak_scale?, keep_sprint?, hang?)`
names P1's support sidecar. Author the dash itself with the graph's step or steer curve.
The approach trial uses 0.6-block curves with zero extra carry. Sneak scale applies to
the horizontal step before collision and edge checks.
Carry and trim are limits in blocks, air_turn in degrees/game tick, brake in node
ticks. Zero grants no extra travel or turn and zero brake means immediate stop. Rotate cumulative
differences by permitted facing. Take only excess positive projected speed once within remaining
distance and stopping room. Brake before reversal. Trim substitutes distance on the same curve.
Discard denied displacement. Apply outside forces and gravity once. Ordinary jumps keep time and
spent blows. Lifted attack steps keep normal fall damage. Targeted flight has separate landing rules.

P1 owns the generated format at `data/<pack>/slop_combat/support/<id>.json`. Leave SLCP v1 intact.
Supply cumulative root, pelvis, left/right heel and toe transforms, plant/release/pivot/slide spans, grip sockets, strike and
solid sections, gameplay entry offsets and separate cosmetic markers. Use clip ticks, feet axes
above, positions in blocks, normalized xyzw rotations. Bake at quarter ticks and check eighths
and boundaries. A gameplay marker maps entry name to clip tick. Use node.from for a fresh Graph way.
A late pickup uses the same marker with a separate bridge from rest.
Named offsets need a compatible catch or validated bridge. Numeric entries use the
normal pose correction. Skip earlier beats, travel and danger, keeping only the rest
of a spanning strike. Never skip a cost, throw lock, release or launch. P2 anchors on actual support, releases on lost floor and smooths free joints only.
P3 can use independent eye tracks. C1 calibration IDs in `slop_combat/calibration` resolve grip, socket, visible
length range in blocks and named sections in grip space. Static items have equal min and max. Include radius
and numerical allowance inside the visible surface. Never derive damage from a cosmetic marker.

**Contact and credit.** `Stroke(hand, surface, solid, group?, share)` names main/off implement,
damaging and obstructing sections (include harmless haft in the latter), optional shared reservation
group (otherwise independent) and fractions. Both budget and share use
`Budget(damage, stagger, push, exhaustion, proc, resource, wear)`. Budget stagger is points
0–1000, others 0–10 times one ordinary swing's amount. Each share is 0–1 of its channel,
e.g. .5/.25/.25. Use these totals in place of Graph blow damage and stagger for v2. T2 checks the
Graph values match budget × share for balance warnings. First visit sets the cap. Cap per
owner per action, wear per striking hand regardless of victims. Limit proc via HitShare.
Charge heavy or evade once on start even on miss. Several nodes in any required graph
may name the same milestone. The light binding's
one-based index supplies `Doing.click` on a light action, regardless of variant.
An unmarked light advances the display count but breaks full credit. A new first
milestone starts a fresh round. Auto continuations and woven moves add no click.
Pay a phrase once for the full ordered sequence
of successful milestone IDs. Miss, swap, guard, timeout or invalid branch resets credit.
Loops, shortcuts and borrowed actions cannot substitute for milestones.

**Order and replication.** N1 sequences down/up, hold, guard, roll, steering, aim and slot together
per actor life. Stamp server receipt, equipment and generation before deferral. Order observed
swaps there too. Reject stale work including same-slot changes to item, relevant roll, eligibility,
shield or breakage. Validate rate, hands, funds, cooldown, aim and hold on server. Live commands
take the next uncommitted boundary. Forced invalidation precedes guard, evade, grant, ability,
attack and walking, in that order then by sequence. Split at commands, launch, active, turn,
landing, obstruction, yield and end. Stop with diagnostic above eight transitions/tick.
Preview collision in stable actor order, commit vanilla movement once per accepted segment to the
earliest event, resweep actual endpoints on disagreement. Resolve by due time, original contact
time, solid first, actor ID, visit, blow order, victim owner then part ID. Recheck after each result
and recompute remaining motion. Preserve old and current obstruction checks for delayed hits.

Protocol `engine_21` adds the inclusive start and last server ticks of the last paid
roll to each snapshot. An end before the start means no protection. Guard truncates
the interval. Only the server resolves a perfect dodge. Both views use the snapshot
for the interval and the observer uses it for the pose.

Protocol `engine_19` added a numbered `STEER` command and reply with a 0–8
direction code and zero slot. A change of keys in a trial follows the same rate,
order and stale checks as a graph press. It never creates a click. V1 sends no
steering updates. Active snapshots carry the actor's airborne action count
(`aerials`) and whether this stretch already spent its hang (`hung`). The owner
restores both on an airborne correction. N1 negotiates the protocol, rejects incompatible peers and sends contiguous ack,
explicit skips and one terminal disposition per command. Snapshot Visit, equipment and revision,
State below, pinned speed map, server phase, offset, facing, accepted feet, support anchors, hold,
roll, guard and cancellation reason on tracking, then on change/drift including turns. Deltas need
a known base. N2 restores confirmed simulation immediately on mismatch, replays only still-valid
commands once without spending (64 retained, request full state on overflow). Ignore stale ends,
duplicate reactions and past cues on join. N1 owns packet formats.

### How to read a trace

Use a BossShots `film` take with a stock weapon. The integrated recorder saves
`events.jsonl` beside the frames. With Python and a JDK run
`python3 testbed/film/timeline.py path/to/events.jsonl timeline.png --title "Sword"`.
The two rows share elapsed time from the first plotted event (`sample.nanos`).
Each side counts its own ticks. Never subtract monotonic clocks from different processes.

1. Read owner `key`, then `send`. A local `skip` may have no packet. Match command and
   `detail.number` within the actor life to server `receive`, then `sample.sequence` to
   `disposition` and the owner's `ack`. Read `result` and `reason` together. Acceptance
   can mean queued. A press outside the window can leave a release with `no_press`.
2. Check input steering and context against the actual `choice` and `entry`. A `yield`
   names the destination from the outgoing visit. Profile exits include sampled
   conditions. `milestone` names a profile marker, throw beat or earned full combo.
   A `guard` and its `cancel` rows retain the generation they cut off. Roll protection
   runs from `start` to `protectedUntil` exclusive unless canceled. A `defense` records
   a protection check that turned away damage or a projectile.
3. Join `active`, `solid` and `contact` by visit and blow. For each victim and part
   read the matching `result` and `cue`. A contact alone proves no damage. Subtract
   health and absorption after from before separately. A missing cue uses the graph
   default. The wire already identifies a stroke by visit and blow. Client capture
   looks up that visit's graph even after a transition. A cue confirms the result. It does not prove
   the sound played. Server-only measurements are unavailable on the client.

The server assigns a sequence at receipt. Before that, use the channel number in
`detail.number`. Unavailable times, health and absorption use −1. Victims use
life 0 when only their UUID can be resolved on both sides. A client keeps up
to 256 visits for late confirmations. Missing victims or visits produce gaps.

Treat gaps and missing peers as inconclusive. This timeline does not establish frame
alignment, a complete miss or agreement with a remote observer.

### Observation contract

`TraceEvent(id, sample, reason, detail)` is the shared record for T3's server, client and film.
Use record field names, lower-case enum names, UUID strings, XYZ triples in world blocks, degrees,
velocities per game tick, fractional game ticks unless noted. Empty optionals mean unavailable.
Keep every observation including duplicates. Empty reason means normal, otherwise a stable
lower-case reason (e.g. expired, ignored, superseded, immune, canceled, missing_history).

* `Actor(uuid, life)` includes a server incarnation renewed on spawn/rejoin/world change.
  `Visit(actor, generation, action, visit)` pins the server cancellation epoch, increasing action
  within life and increasing node occurrence within action. Positive counters, zero before assignment.
  `Id(visit, blow, victim?, part?, kind, occurrence)` uses graph blow name (empty outside a blow),
  victim owner and actual part as Actors. Server numbers repeated events from 1 per preceding tuple.
  Local samples without server IDs use occurrence 0. For each blow use one active ID on all views
  even on a miss. Keep local frame samples keyed to that blow and visit.
  Forward the same ID on every view. Deduplicate cues by that ID, never frame proximity.
* `Sample(take, view, observer, row, frame, sequence, equipment, revision, tick, nanos, phase, clip)`
  records shared take UUID, server/owner/remote/film, observer UUID (zero for server), increasing
  local row, source frame, input number, equipment revision, manifest revision, local tick and
  monotonic nanoseconds, node and clip ticks. Frame and sequence −1 if absent, unavailable times
  −1. Join pending owner predictions by take + Actor + sequence through server disposition to
  Visit. Use take + Visit + blow for phase comparisons, full Id for event matches. Keep observer
  and row separate. Report unmatched rows, missing frames and overflow as inconclusive.
* `TraceEvent.Kind` is the exhaustive vocabulary. Key/send/receive/queue/dispatch/disposition/ack/skip
  use Input (command, steering code 0–8, slot, receipt/due/dispatch, contiguous ack, raw and
  filtered jump). Live commands also include the channel-local number, result and a list of
  context flags. Add new movement conditions to that list. Choice and yield name the request,
  steering, tested conditions and destination. Profile markers use State. Roll start,
  interception and roll cancellation use Protection (start, protectedUntil, end).
  For `perfect_dodge`, pair `grant` and `expire` by actor and roll number. Dodge records
  the attacker entity ID and inclusive last roll age. Guard stops new grants without
  moving expiry. The client records receipt and local expiry on its own roll clock.
  Guard and queue cancellation use Marker with the guard type or canceled work in reason.
  Hold/entry/end/node cancellation/snapshot use State (graph/node,
  entry, way, steering, start, attacks/s, mirror, effective lengths, pass corners, guard, flight,
  optional lock). Travel/footing use Motion (segment times, start, requested and accepted endpoints
  and yaw, velocity, footing and support). Pose/frame use Pose per named joint, anchor, socket or
  surface and weight. Correction carries feet, yaw and phase deltas and snapshot base.
* Active/sweep/solid/contact/miss use Sweep with hand, surface, sampled edge, radius, optional
  box, history tick, signed gap (positive separation), solid and victim times, point and normal.
  Record every active blow even with no candidates. Emit one terminal miss with empty victim and
  part if no contact after all pending judgments. A blocked attempt has a contact and defense.
  Preserve additional victims and parts. Defense/result/impulse/cue use Result with defense,
  before/after health, absorption and stagger, interrupt, impulse, reaction and cue. Cost/reward
  use Payment (resource, signed change, hand). Marker is for gaps or events with no detail.

Trial entries emit `entry` State rows on server and predicting owner with the
chosen node and steering. A server hang emits `hold` with reason `hang`.
Join the node to its profile for the milestone and motion settings. Unassigned local
visits and unavailable sequence use zero UUIDs, zero counters or −1.

**Core interface.** `CombatEvents.observe(Consumer<Observation>)` returns
an `AutoCloseable` subscription. Core's immutable `Observation` mirrors the above fields using
core/JDK value types only. T3 adapts at the Combat boundary and in testbed. Fire synchronously
on the emitting thread. Pass no mutable game objects. Observers cannot veto a result and their
exceptions must stay inside the sink. No subscribers means no event construction. Keep existing callbacks.
The recorder is off by default and bounded with explicit gap rows. Combat emits on both sides
without a dependency on testbed. Bump core and consuming minimums together when added. M2 precedes C3 on version files.
Keep C3 and G1 PlayerMoves edits separate and merge C3 first.

## Types

In `impl.move`, all immutable:

| Type | What it is |
|---|---|
| `Graph`, `BladePath`, `Track` | The files |
| `Plan` | A graph with its paths found and checked. `MoveData.plan(registries, id)` gives it on both sides |
| `Timing` | The node's clock against the game's |
| `Ask` | A wish for a move: ID, speed, length of each hand's edge, mirrored, what is true of the body, keys held |
| `Run` | A running move. `Run.world` and `Run.edge` say where a blade is in the world |
| `Stand`, `Footing` | Where a body stands and aims; what the server accepted for one tick |
| `Target`, `Field`, `Room` | A victim's box over a tick; what a sweep and what a leap ask of the world |
| `Contact` | Who, which action, blow and hand, when, whom, where |
| `Fighter` | Whoever does a move. The engine asks it and tells it |
| `End` | Why it is over |
| `Beat` | What happens by the clock alone: a node or a blow begins, a weapon leaves or comes back |
| `Seen` | A run as a player's game sees it, with the last 10 ticks for trails |
| `Run.Passed` | The way of a step past somebody: whom, and the corners in the world. `NONE` if the step is the node's own, null until it was looked at |

`impl.move.net`: `InputMessage` to the server; `RunMessage`, `EndMessage`, `ContactMessage` back. `impl.clip.Clip`: the drawn body and the own view. In the core: `MoveDriver` for bosses and creatures, `MoveView` for their picture, `HitShare` for effects.

**A boss's picture.** `MoveView.of(entity)` gives a boss's client code the move, the node, its tick, the times of its blows and throw, and `at(track, point, time)`: where a point is in the world, also a little in the past and across two nodes. A trail samples it at least 32 times a turn, not once a frame. It is empty without Slop Combat. On the server `MoveDriver.Doer` hears of `begins`, `strikes`, `leaves` and `returns`, for sounds and particles.

## Test traces

`mods/combat/src/test/resources/trace/*.json`, played by `TraceTest`. A trace says what happens (`move`, `speed`, `from`, `held`, `press`, `roll`, `targets`, `walls`, `drop` of the floor after take-off, `yaw` and `pitch` of the look, `facing`, `stands` to ask where the feet end up, `ends` for where the floor ends, `beats` to ask what the clock did) and exactly what must come of it: `nodes` with their start, `contacts` as `[tick, blow, hand, victim, time]`, `end`. Tick, blow, hand and victim must match to the letter, the time within 0.05.

Never change what an existing trace expects. New ones are welcome. Whoever replaces a stub or the sweep plays all of them through the new code too.

## Who owns what

Everybody may **call** the types above and what the table names. A file belongs to one area; the others don't touch it. New files go into your own package.

| | Area | Owns | May call | Must not touch |
|---|---|---|---|---|
| 1 | **Engine** | `impl.move.engine`; `AttackKey`, `SwingTimer`, `Swings`, `ClientSwings`, `Rolls`; `impl.data`, `Moveset`, `DualEntry` | `Sweep`, `Travel.move`, `Sync`, `PlayerStrikes` | Damage, movement, messages |
| 2 | **Hits** | `impl.move.hit`; `Targets`, `Blocks`, `StaggerBars`, `PlayerMixin`, `HandSwap`, `Dual`; effects in the core by share | `Past.target`, `HitShare` | Clock and links |
| 3 | **Movement and network** | `impl.move.travel`, `client.move`; `Steps`, `ClientSteps`, `StepMotion`, movement mixins, `MoveMessages`, `JoinCheck` | `Rules`, `PlayerMoves.input`, `Engine.of` | Fields of the messages, damage |
| 4 | **Clips and poses** | `impl.clip` except `Clip`; `impl.pose`, `client.pose`, `art/bake.py` | `ClientRuns.of`, `Seen.at` | Paths: a pose follows them, never the other way round |
| 5 | **Effects and reactions** | new `client.effect`; its textures and sounds | `ClientRuns.of`, `ClientRuns.onContact`, `Seen.at` | Poses, server code |
| 6 | **Camera and lock** | new `client.camera`; `RollCameraMixin` | `ClientRuns.of` | Facing of blows: it turns the player's look, and `turn` limits the rest |
| 7 | **Bosses and creatures** | `impl.move.creature`; attacks in `mods/bosses` and `mods/mob-affixes` | the core's `MoveDriver` and `MoveView` | `slop_combat` from other mods |
| 8 | **Abilities** | new `impl.ability`; in `PlayerMoves`, `OwnMove` and `InputMessage` only what [Abilities](#abilities) names | `Engine.start`, `Rules`, `Run.linked`, the core's `Actions` and `Fx` | Clock, sweep and damage of a blow |

Shared by all: `SlopCombat`, `SlopCombatClient`, the mixin lists, `ClientSettings`, `CHANGELOG.md`. Add lines for your area, change nobody else's.

**What is a stub now:** Areas 1, 2 and 3 have none left. For 3, see below.

## A step over a slow line

- **Both sides reckon alike.** `Stride` moves a player for one tick, on the server and in their own game: through blocks as in walking, and it stops at ledges and before others. While a step lasts, the keys add nothing. Water, lava and whatever slows the player shorten it, but not a leap. A creature's step is only its file's: it isn't stopped by anybody.
- **On the server** `Walk` moves the body and only notes what the player's game says of its place. After the step their word counts again. Where something held the step up here and not there, they are told, with the same `RunMessage` once more.
- **In their own game** `Prediction` runs travel and key windows at once. Only an active snapshot starts a visible cut. Until then the shared wind-up holds. A matching delayed visit keeps the original movement clock. It compares the server's word with where the body was at the same tick of the move, and walks a difference off, at most 0.15 blocks in a tick. Nobody is teleported.
- **A creature's picture** goes by its file as well, in `Onlooker`. The game's own picture of a body comes a few ticks late, and in a leap the blade would be drawn blocks beside the hit. The server only tells of a creature again when it is 0.05 blocks from where the file has it, because of a wall, a fall or a push, and every second tick while it turns after somebody in a step.
- **In a move and right after it** the server doesn't follow a place in the middle of somebody, as their game shows others a little late. Whoever walks on is right again with the next word. Who stands still is told where the body is, until both agree.
- **After a hitch in the line** a press comes late, and all that follows comes too early for it. As long as that move lasts, the server lets those words wait for as many ticks, 6 at most.
- **Keys** go from `MoveKeys` to `OwnMove.send`, which numbers, predicts and sends them. `Wish` makes the same `Ask` there as on the server. A roll ends the move in their own game at once; if the server lets it wait for a blow, its answer only comes later, and if it refuses the roll, the move goes on.
- **Others** see a run on their own clock. `RunClock` keeps nodes joined although messages come unevenly.
- A knockback or a teleport ends the step of that node, on both sides. The move goes on.
- **Lava is no ground.** A step, and a way past somebody, stops before lava as before a ledge, also where it lies on the floor. Who stands in it already steps out freely.

## Abilities

An addition for #522, on which #523 to #528 build. It is built, in `impl.ability` and `impl.move.engine.Weaving`. The sword ships with Passing Cut. Rules 1 to 14 stay as they are; where an ability differs, it says so here.

- An **ability** is a file, named by a kind of weapon or by an item, and set off by a key with a number.
- It may have a **move**, which is an ordinary graph, and it may **do** things: give a state, run an action, play an effect. Either part can be left out.
- A **state** is a file too: something that is true of a body for a time, such as taking less damage. Others see it through its effect.
- The engine knows no ability by name. Nothing here draws anything: a file names an effect of [the effects engine](effects.md), and that draws it.

### Which abilities a weapon has

| Slot | From | Named by |
|---|---|---|
| 1 | The kind of weapon | `"ability": "<id>"` in its moveset. With a pair, the main hand's moveset, never the pair's |
| 2 and up | The item itself | Mods, through the core: `Abilities.own(rank, (registries, stack) -> ids)`. Lower ranks come first: named weapon 100, spell 200, gem 300 |

- A named weapon may put another ability in slot 1: `Abilities.base((registries, stack) -> id)`. Its cooldown is then that ability's own.
- Slot 1 stays empty for an item without a moveset or whose moveset names none. A bow or a staff can still have slots from 2 on. Nine slots at most.
- Both sides reckon the slots alike from the item in the main hand, so nothing is sent for them. A missing or wrong ability file leaves its slot empty, and the log says so as the world starts.
- The **kind** of a weapon is the ID of its moveset, or the item's ID without one. Two swords are one kind.

### The file

`data/<pack>/slop_combat/ability/<id>.json`, read with the graphs and sent to players.

| Field | Meaning |
|---|---|
| `sort` | `woven`, `finisher` or `alone`: when it may begin and what comes after, see below |
| `cooldown` | Seconds, 0 to 3600 |
| `move` | A graph, if it has one. Its `ways` decide whether it can begin, as ever. Its own `links` are a mistake: one press, one ability |
| `does` | A list, see below. Left out: nothing |

| In `does` | Meaning |
|---|---|
| `when` | `begin`: as the ability begins. `hit`: each time a blow of its move hurt somebody, once a blow and victim (rule 6). `end`: as its move ran its course; not after a roll or a stop |
| `blow` | With `hit`: only this blow. Left out: all |
| `to` | `self`, or with `hit` also `victim`, which is the default there |
| `state` | The ID of a state to give |
| `action` | An action of the core, as in a gear effect: `{"type": ..., ...}`. It gets the player, the victim if `to` is one, the blow's damage, and `strength` |
| `strength` | For the action, 1 if left out |
| `effect` | The ID of an effect, played once on `to` |

An entry has exactly one of `state`, `action` and `effect`. Without a move only `begin` and `self` make sense, and anything else is a mistake. A victim is only ever somebody a blade met: no ability picks a target by the look, and a player's game never names one.

**Names and pictures** for #523 follow the ID: `ability.<pack>.<name>`, `ability.<pack>.<name>.does`, and `textures/ability/<name>.png`.

### States

`data/<pack>/slop_combat/state/<id>.json`.

| Field | Meaning |
|---|---|
| `seconds` | How long. Or `"lasts": "move"`: as long as the ability's move that gave it, however that ends |
| `most` | How high it counts, 1 if left out. Given again, it lasts anew and counts one higher |
| `deals` | A factor on the damage of its holder's own attacks. It counts once for each count: 1.15 at a count of 3 is 1.45 |
| `takes` | The same on all damage its holder takes, from anybody |
| `blows` | It ends after so many of the holder's blows that hurt somebody. A whole swing is one: it counts by share (rule 7) |
| `steady` | No hit pushes the holder or makes it flinch, so a step it is in goes on |
| `untouchable` | Blows pass through the holder, as in a roll. Built for players, as rolls are |
| `hurt` | Another state, given to the holder each time it loses health to a hit |
| `boss` | On a boss, `deals` and `takes` are only this share as far from 1. 0.5 if left out |
| `effect` | An effect on the holder for as long as it lasts. It is told `count` and `left`. Until the effects engine is in `main` nothing is drawn: `States.show` is where it plugs in |
| `stays` | `true`: it stays when its weapon leaves the hand, see below. `false` if left out |
| `per_giver` | `true`: each giver has a count and a time of their own on the body. `false` if left out |

- A body has a state once, whoever gave it. Four players who give the same one renew it; they don't add up. Only with `per_giver` each of them has their own, and `deals` and `takes` go by the highest count among them.
- **A state doesn't change weapons.** One that an ability gave its own player ends as soon as that kind of weapon isn't in the main hand any more, unless it `stays`. A second weapon of the same kind keeps it. States on enemies aren't touched by what the giver holds.
- **States don't multiply.** Of all states on a body, only the `takes` furthest above 1 and the one furthest below 1 count, and so for `deals`.
- A state on an enemy is given only if the player may hurt it. It ends with its time, its blows, death, or when the body unloads or leaves. States aren't saved.
- **Where damage changes.** At the very beginning of a hit, on what the attack itself does: before a guard, armor, absorption, gems and being downed see it. `deals` counts for blows and for what the holder shot, not for what gear effects, gems and spells do in its name. A body without a state costs one look into a map that is empty nearly always.
- Mods reach them through the core: `CombatStates.give(body, state, by)`, `count(body, state, by)` and `take(body, state, by)`, which ends it and says how high it counted. What a dagger plants on an enemy for each player is a state with `per_giver`, and its ability uses it up with `take`; only a count whose parts each run out by themselves would have to be the item's own data.

**The building blocks.** States: the fields above, nothing else. Actions: all that the core has (`shove`, `stagger`, `slow`, `pin`, `around`, `heal`, `bonus_damage`, `damage_over_time`, `if_boss`) and any that a mod adds with `Actions.register`; this is where an item of its own brings its own. New with the abilities that need them: `slop_combat:pull` for Reap (#525) and `cover` as a field of a state for Planted Blade (#526).

### Three examples

**An attack woven into a combo** (Passing Cut). The glide, the cut and where it ends are the move's.

```json
{ "sort": "woven", "cooldown": 8, "move": "slop_combat:passing_cut" }
```

**A state on the player, without an attack** (Unbroken). It begins at the press, and the combo doesn't notice.

```json
{ "sort": "woven", "cooldown": 14,
  "does": [{ "when": "begin", "state": "slop_combat:unbroken" }] }
```

`state/unbroken.json` and `state/unbroken_edge.json`:

```json
{ "seconds": 3, "takes": 0.6, "steady": true, "hurt": "slop_combat:unbroken_edge",
  "effect": "slop_combat:unbroken" }
```
```json
{ "seconds": 6, "most": 5, "deals": 1.15, "blows": 1, "effect": "slop_combat:unbroken_edge" }
```

**A state on an enemy** (Cracked Armor). Whoever the blow hurts takes more from everyone.

```json
{ "sort": "woven", "cooldown": 12, "move": "slop_combat:cracked_armor",
  "does": [{ "when": "hit", "state": "slop_combat:cracked" }] }
```
```json
{ "seconds": 6, "takes": 1.2, "effect": "slop_combat:cracked" }
```

### When it begins

15. **An ability's press** counts at any time in a node, not only in its last ticks. The first one is kept, and the ability begins exactly at the end of that node, with its fraction, as a link would. Its move faces where the body looks at that moment, as a new move does. A press of the attack key that was kept for the same node is dropped, and a later one does nothing. In a leap it is kept through the landing. Nothing is paid before it begins.
16. **By sort**, for an ability with a move:

    | Sort | Out of a node | With no move running | After it |
    |---|---|---|---|
    | `woven` | Yes | Yes | It hands back, rule 17 |
    | `finisher` | Yes | Yes | Nothing is remembered: the next press begins a combo anew |
    | `alone` | No: the press does nothing | Yes, once nothing is remembered either (`keep` is over) | As a finisher |

    With no move running it begins as soon as a move could: not in a roll, with the guard up, or in the time of a move given up for another weapon.
17. **Handing back.** An ability is an action of its own, with the next number, but not a click. While it runs and for `keep` ticks after it, area 1 remembers the node it came out of, or the last run if it began in the time after one (rule 13). A press of the attack key counts by rule 1 on the ability's own last node and is answered from **that remembered node's links**, so the combo goes on with the node that would have come next. `if: hurt` is true if that node or the ability hurt somebody. The next node faces where the body looks as it begins: the ability may have turned it. Several abilities in a row hand the same node on.
18. **The count for a full combo** doesn't see an ability: it is no click, counts for none and breaks none, whether it hurt somebody or not. After a finisher the combo is over; it was full if its last click had come before.
19. **Without a move** an ability begins at the press itself, if the player may fight: also in the middle of a node, which goes on untouched. `alone` still waits for the combo to be over. Not in a roll.
20. **Rolls** call an ability's move off by rule 2 and its `roll_until`. Its cooldown stays spent, and states with `"lasts": "move"` end.
21. **What it is worth.** Blows of an ability do damage as any blow, with what full combos have earned. Rule 8 doesn't weigh an ability's move: #528 measures it. What `does` sets off counts whole, not by share.
22. **Weapons that still swing the old way** can have an ability. A press during a swing is kept until the swing is over, and the old combo begins anew after it. Weaving is for moves only.

### Cooldowns and the lock

- A cooldown begins as the ability begins, not at the press. If it can't begin (no way in, no room for a leap), nothing is spent.
- It belongs to the **ability's ID**, so to the kind of weapon: a second sword isn't a second Passing Cut. It is kept on the player as the game time (`getGameTime` of the overworld) at which it is over, through swapping, leaving, dying and a restart. `/time set` and sleeping don't change that time. It runs on while they are away, as long as the world runs. A stored time further ahead than the ability's own cooldown, as after a world was restored, counts as that cooldown from now.
- **Chaining.** By default, changing weapons adds no wait. Ready abilities can follow one another directly out of a combo, including across weapon kinds. Each still follows its sort and move timing. Every cooldown keeps running when its weapon is put away.
- **Optional lock.** Set `lock_abilities_on_swap` to `true` on the server to restore the lock. When an ability ends (at its press without a move), other weapon kinds wait for `ability_swap_lock` seconds (default 3). A press during this wait is refused. Only a positive lock sent by the server draws a padlock. Turning the setting off and running `/slop reload` clears it for connected players.
- Swapping in the middle of an ability's move stops it as any move, and the next weapon waits out its time as ever. A thrown weapon is home at once.
- Death stops the move and ends states. Cooldowns and the lock go on.

### Over the network

| Message | Way | Says |
|---|---|---|
| `InputMessage`, new kind `ABILITY` | To the server | Its number, the slot (1 to 9), the movement keys. No ability, no weapon, no victim |
| `AbilityMessage` | To the player alone | For each cooldown that runs: the ability, ticks left, ticks in all. The ticks the lock still lasts and the kind it spares. Sent on joining, after death, on settings reload, when an ability begins and when a lock starts |

The press shares the numbers of the other presses, so it keeps its place among them over a slow line, waits with them after a hitch, and falls under the same limit of 40 a second.

`RunMessage` has since got the way of a step past somebody (`Run.passed`: not looked at yet, the node's own step, or up to 8 corners and whom). Synced graph nodes now also carry `fall_bonus` and `knockout`. The join check asks for `engine_26`.

**The server checks**, in this order, and believes nothing else: the number; that the player may act; that the slot has an ability for what is in the main hand **now**, and still the same item when it begins; the cooldown; the lock; the sort against what runs; the move's ways in. A press that fails is answered as any refused press, with `EndMessage` `REFUSED`; so is one that counted and can't begin when its turn comes.

**In the player's own game** the ability is predicted as a press is: it knows the files, the slots, the cooldowns and the lock, begins the move at the node's end and hands back the same way. A refusal ends what it began. States and actions are never predicted.

**Others** see the move as any move, through `RunMessage`, with clip, trail and a thrown weapon's path; who comes late sees it running. They see a state only through its effect, which the core sends to all who see the holder, also to who comes late. There is no other message.

**For other mods**, in the core: `CombatSignals.ABILITY` fires on the server as one begins, with the player and its ID.

### The old skill key

The weapon V binding and its packet are gone. Slop Weapons supplies implicit woven abilities
for keyed spells, other `slop_weapons:use` effects and then awake gem skills, in socket order.
A gem that overrides `GemBehavior.skill` needs no new file. Its one begin action calls that
method only on the chosen main-hand gem. Its ability cooldown is zero, so Left-Behind Shade
keeps its own return window and rest. The optional swap lock applies as usual.
Slop Armor keeps its separate key for worn gems.

### Left out on purpose

- **Drawing.** States and abilities only name effects. Until the effects engine is in `main`, a state has no picture.
- **Targets by the look.** Every victim comes from a blow. An ability that needs somebody far off throws something.
- **Abilities with several presses, held or charged.** Planted Blade's cover is a node of its move, not a held key.
- **Costs** other than the cooldown, and anything that shortens a cooldown.
- **A base ability for kinds without a moveset.** A bow gets slots from the item today; a file that gives all bows slot 1 comes when one is approved.
- **Abilities for creatures and bosses.** They have `MoveDriver`.
- **Saved states**, states that tick damage (the core's `damage_over_time` does), and states that change speed (the core's `slow` does).
- **A press kept for after the ability.** The attack key is pressed again while it runs.

## Done when

1. **Engine.** Movesets and pairs can name a move for light and heavy with an optional field, and old files work as before. A player with such a weapon plays a combo from the keys, with ways in, steering, holding, stamina, slowdown and full combo rewards. A press that led nowhere (`Course.unspent`) begins anew. Swapping, dying, leaving and being held end a move.
2. **Hits.** Player's blows do damage per hand, with enchantments, wear, guard, perfect block, roll, stagger and `interrupts` (never bosses). `CombatSignals.HIT` comes once per blow and victim, and effects count by share, with a test that two kinds with the same damage over time set off the same. Parts of a dragon count as one body. 30 fighters are measured.
3. **Movement and network.** A player's step runs on the server through normal collision, stops at ledges, walls, crowds and at the enemy, and is predicted without jerks at 0, 100 and 200 ms. Leaps and landings follow the ground. Messages are numbered, limited in size and rate; tests cover forged, repeated, late and missing ones. Looking back works as in rule 10. Who comes late sees the running move.
4. **Clips and poses.** A clip plays in both views, blends in from any pose and out through `rest`. While a node runs, fist and weapon lie on `Seen.at` within a pixel. While a weapon is loose, it lies on its own path and the closed fists on the hand's. Held back, the first frame of the heavy move is the pose. Left-handed, slim, sneaking, armored and unarmed cases look right. Without a clip the usual body follows the path.
5. **Effects and reactions.** Trails follow `Seen.at` between frames. Sparks and the short hold come only from a `ContactMessage` that hurt. All of it has settings. Under 1 ms a frame with 30 fighters, measured.
6. **Camera and lock.** Optional, first person stays complete. The lock picks, keeps and lets go of an enemy, never works through walls, and turns a blow no further than `turn` allows.
7. **Bosses and creatures.** Aveline's flight runs as a move, hurts out and back at most once each, shows its way in time and cleans up after death, a restart and a player leaving. Without Slop Combat she does her own attack.
8. **Abilities.** Game tests cover each sort out of every blow of a combo with the full combo still earned, early and late presses, an ability without a move in the middle of a node, three abilities over two weapons, the optional lock, two weapons of different kinds and two of the same, death and rejoining with a running cooldown, 200 ms of delay, and forged, repeated and flooding messages. A state changes damage dealt and taken, doesn't multiply, is weaker on a boss, and ends on its own player when another kind of weapon is taken, but not with a second one of the same kind. A weapon without an ability behaves to the bit as before: every existing trace and test passes unchanged.
9. **Passing and facing.** Graphs without `pass` and `face` run as before: every existing trace and test passes unchanged. A player's step passes enemies of every width up to `wide`, on the left or else on the right, and ends behind them, turned to them; it stays in front of one who is too wide, before a wall, a drop, water, lava, in a doorway and in a crowd without room behind the first. It climbs slabs and stairs. At 0, 100 and 200 ms, also on an uneven line, both ends come to the same place and facing with nothing put right, and against one who walks meanwhile with nothing put back. Two players pass each other. The join check asks for `engine_26`.
