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
| `edges` | Names for what cuts: 2 to 9 points |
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
| `distance` | How near a player's step comes to whoever stands ahead, 0 to 8 blocks from the middle of the body to their edge. Left out: 0.7 of how far ahead the blade reaches in the node's blows, the shortest of them. See below |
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

## Rules

1. **Presses.** One counts in the last 4 ticks of a node, or in the last half of the time after its last blow if that is shorter. An earlier one does nothing. The first that counts is kept, and the next node begins exactly at the end of this one, with its fraction.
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

Shared by all: `SlopCombat`, `SlopCombatClient`, the mixin lists, `ClientSettings`, `CHANGELOG.md`. Add lines for your area, change nobody else's.

**What is a stub now:** Areas 1, 2 and 3 have none left. For 3, see below.

## A step over a slow line

- **Both sides reckon alike.** `Stride` moves a player for one tick, on the server and in their own game: through blocks as in walking, and it stops at ledges and before others. While a step lasts, the keys add nothing. Water, lava and whatever slows the player shorten it, but not a leap. A creature's step is only its file's: it isn't stopped by anybody.
- **On the server** `Walk` moves the body and only notes what the player's game says of its place. After the step their word counts again. Where something held the step up here and not there, they are told, with the same `RunMessage` once more.
- **In their own game** `Prediction` runs the move at once. It compares the server's word with where the body was at the same tick of the move, and walks a difference off, at most 0.15 blocks in a tick. Nobody is teleported.
- **A creature's picture** goes by its file as well, in `Onlooker`. The game's own picture of a body comes a few ticks late, and in a leap the blade would be drawn blocks beside the hit. The server only tells of a creature again when it is 0.05 blocks from where the file has it, because of a wall, a fall or a push, and every second tick while it turns after somebody in a step.
- **In a move and right after it** the server doesn't follow a place in the middle of somebody, as their game shows others a little late. Whoever walks on is right again with the next word. Who stands still is told where the body is, until both agree.
- **After a hitch in the line** a press comes late, and all that follows comes too early for it. As long as that move lasts, the server lets those words wait for as many ticks, 6 at most.
- **Keys** go from `MoveKeys` to `OwnMove.send`, which numbers, predicts and sends them. `Wish` makes the same `Ask` there as on the server. A roll ends the move in their own game at once; if the server lets it wait for a blow, its answer only comes later, and if it refuses the roll, the move goes on.
- **Others** see a run on their own clock. `RunClock` keeps nodes joined although messages come unevenly.
- A knockback or a teleport ends the step of that node, on both sides. The move goes on.

## Done when

1. **Engine.** Movesets and pairs can name a move for light and heavy with an optional field, and old files work as before. A player with such a weapon plays a combo from the keys, with ways in, steering, holding, stamina, slowdown and full combo rewards. A press that led nowhere (`Course.unspent`) begins anew. Swapping, dying, leaving and being held end a move.
2. **Hits.** Player's blows do damage per hand, with enchantments, wear, guard, perfect block, roll, stagger and `interrupts` (never bosses). `CombatSignals.HIT` comes once per blow and victim, and effects count by share, with a test that two kinds with the same damage over time set off the same. Parts of a dragon count as one body. 30 fighters are measured.
3. **Movement and network.** A player's step runs on the server through normal collision, stops at ledges, walls, crowds and at the enemy, and is predicted without jerks at 0, 100 and 200 ms. Leaps and landings follow the ground. Messages are numbered, limited in size and rate; tests cover forged, repeated, late and missing ones. Looking back works as in rule 10. Who comes late sees the running move.
4. **Clips and poses.** A clip plays in both views, blends in from any pose and out through `rest`. While a node runs, fist and weapon lie on `Seen.at` within a pixel. While a weapon is loose, it lies on its own path and the closed fists on the hand's. Held back, the first frame of the heavy move is the pose. Left-handed, slim, sneaking, armored and unarmed cases look right. Without a clip the usual body follows the path.
5. **Effects and reactions.** Trails follow `Seen.at` between frames. Sparks and the short hold come only from a `ContactMessage` that hurt. All of it has settings. Under 1 ms a frame with 30 fighters, measured.
6. **Camera and lock.** Optional, first person stays complete. The lock picks, keeps and lets go of an enemy, never works through walls, and turns a blow no further than `turn` allows.
7. **Bosses and creatures.** Aveline's flight runs as a move, hurts out and back at most once each, shows its way in time and cleans up after death, a restart and a player leaving. Without Slop Combat she does her own attack.
