# How our bosses and mobs move

A boss should move grandly and like nobody else. This page has the rules, the example we measure by, the
tool that films a move in the real game, and how to work on one. What every move looks like today is in
[animation-table.md](animation-table.md). The player's own blows have a [bar of their own](combat-bar.md).

## The example: Morwenna's dance

`dance_start`, `dance` and `dance_end` in `mods/bosses/art/scripts/morwenna_anims.mjs`. She calls pillars of light with
her raised hands, left and right in turn. Why it works:

- **It has a beginning and an end.** 1 s of lifting both arms, the dance itself (1.6 s, repeated), and
  1.2 s in which both hands sweep up, she sinks, and stands spent before she straightens. The first arm is
  already on its way out of the lift, so the dance begins without a stop.
- **The hand and the pillar are one.** A wave takes 0.8 s, and the hand is highest exactly when the pillar
  is called.
- **The whole body carries the hand.** The hips go against the raised arm. Everything but the arms does
  the same movement later: chest 0.10 s, hips 0.18, neck 0.20, head 0.25, crown 0.42.
- **Cloth and hair come last.** Skirt 0.10, 0.20 and 0.32 s from the waist to the hem, hair 0.30 to 0.48,
  train 0.40 to 0.55. A sleeve hangs from the arm and swings after it.
- **Nothing jumps.** The light swells, and the last pose is the first one of standing.

## The rules

1. **Every move has four parts**: getting ready, the act, its echo (she holds or follows through), and the
   way back. Nothing snaps back into standing. The way back takes at least as long as getting ready.
2. **The whole body takes part, one thing after the other.** The weight shifts first, then hips, chest,
   shoulder, upper arm, forearm, hand, fingers. Hair and cloth follow last.
3. **Size sets the pace.** Large bodies usually move slowly. Morwenna, Eclipsed is the exception. A bolt may be fast while the one who calls it
   is calm: start the body long before the effect rather than hurry it.
4. **It belongs to this boss.** Say in one sentence who is moving and how, before setting a key. If
   another boss could do the same movement, look for a better one. See
   [everyone's language](#everyone-has-a-language-of-their-own).
5. **Moves join up.** A move starts in the pose the body is in. Strikes in a row flow into each other: one
   hand rises while the other sinks, and nobody goes back to standing in between.
6. **Standing still is alive.** Breath, weight from foot to foot, hair and cloth, each with its own length
   so that the whole doesn't repeat visibly.
7. **Players can read it.** The pose before a hit is unmistakable from where a player stands, and held.
   A nicer movement never shortens a warning. If it needs more time, it starts before the warning.
8. **Weight is a longer wind-up, never a slow blow.** Whatever hits, a fist, a hammer or a tail, is always
   fast in the moment it hits, however heavy it is. Between two blows in a row it is seen to be caught:
   it slows down, the body leans against it, and then it comes back as fast as before.

### Numbers to start from

| Height | A whole move | Echo | From the first bone to the last | Fastest part |
| --- | --- | --- | --- | --- |
| Under 3 blocks | 0.9 s | 0.3 s | 0.1 s | 8 |
| 3 to 5 | 1.2 s | 0.4 s | 0.15 s | 6 |
| 5 to 12 | 1.6 s | 0.6 s | 0.2 s | 4 |
| 40 | 3 s | 0.9 s | 0.3 s | 1.5 |

The first three are at least, the last is at most, in body heights a second. The last isn't for the blow
itself (rule 8): what hits may be much faster, as may the tip of a long weapon. It is for everything else, above all
for gestures like Celophane's that hit nobody. For the delay between neighbours in the chain of rule 2 take 0.05 to 0.1 s for a person and 0.1
to 0.2 s for 40 blocks; each part of a strand of hair or a skirt adds about as much again. A flinch may be
short, but then it moves only the head and shoulders, over what the body is doing.

These are for finding what is wrong, not proof that something is right. Look at the film.

### How the game joins clips

- A clip must have keys for **every bone that its neighbours move**, standing above all. A bone it leaves
  out jumps back to rest at once, without blending. The table counts them as "left out".
- What never stops (floating rings, a flame) belongs into a clip that always runs, not into standing.
  Otherwise it jumps with every move. Celophane's is `always`; a boss that has a clip of that name gets it.
- Blending is a straight line to the first pose of the next clip, and that clip waits meanwhile. It hides
  a small difference, not a large one. `Look.blendTicks` in `mods/bosses` has the times.
- **Smooth joins** do without that blending. A model asks for them with an empty bone `smooth_joins`, so far only
  Celophane's (`SmoothJoins`, `Glide` in `mods/bosses`). The next clip runs from its first moment. The body goes on as
  it was moving and is bent into the clip over 0.3 to 1.2 seconds, the longer the farther apart they are. So a
  move may be interrupted anywhere, and what a clip leaves out floats home. It suits large, slow bodies. A clip that has to
  be exact in its first half second must still begin where the body is. Her lightning keeps its own times.
- With a blend of 0, the next clip must begin in the pose, and at the speed, in which the last one ends.
  `CelophaneClipsTest` checks the poses for her lightning. There are two ways:
  - Every clip begins and ends in a named pose where the movement rests for an instant. Simple, but a row of
    such clips stops at every seam.
  - Clips are pieces of one curve that goes on beyond their ends, as in `celophane_lightning.mjs`. All curves
    that go through a seam have the same place and speed there (`round`, `VIA`). Then nothing stops.
- **What trails** (hair, cloth, loose parts named in `trails/<model>.json` in `mods/bosses`) is calculated on top of
  the clip. Pose it as it would hang in a slow move, and leave the lag to the game. A clip in which it has
  to be exact, such as one where it falls to the ground, goes on the list `still` in that file.
- `measure.py --flow` tells how fast a bone moves through clips that follow each other, where it nearly stops,
  and whether its speed jumps at a seam.
- The server decides when a move strikes. Where that happens in a clip is written in both places, so
  change both.

### Long deaths and staggers

For mobs with a look (`mods/mob-affixes`) this takes only data. Without these fields everything is as in the
normal game: a body lies for 20 ticks and is red all the while, and `hurt` is cut off with the red flash.

**How long a dead body stays** is the server's: `data/<namespace>/slop_death_ticks/<mob>.json` in
`mods/mob-affixes/src/main/resources`, such as `data/minecraft/slop_death_ticks/creeper.json`:

```json
{ "netherite": 70, "nether_star": 82 }
```

- 20 to 1200 ticks for each tier. A tier that isn't there keeps 20. Data packs can change it.
- Two ticks go into the blend, so it takes at least the length of `death` in seconds times 20, plus 2. `DeathTicksTest`
  checks this for every look but the evokers', which are cut 0.1 s short today.
- It counts for every mob of that kind and tier, whatever its title, as they all have the same look.
- Loot, experience and advancements still come with the killing blow.

**The rest** is in the look's settings file, `looks/<mob>/<look>.json`. Each look needs its own, also if
it shares the animation of a lower one:

```json
{
  "hurt": { "to_end": true, "loops": ["unburdened"], "steady": ["leg_left", "leg_right"] },
  "death": { "red_ticks": 10 },
  "own_recovery": ["headbutt", "ember_spit"]
}
```

| Field | What it does |
| --- | --- |
| `hurt.to_end` | `hurt` moves the whole body and plays to its end. While the mob walks, runs or climbs, it is [added to that](#a-hit-on-the-way) instead. A move takes over at once, and it doesn't come back after that. A new hit doesn't break into it. If the body still flashes from one when it ends, it plays again |
| `hurt.loops` | It doesn't play during a loop of the server, such as a weak state, unless that is named here. Only for loops in which the body stands as in `idle`, since `hurt` begins and ends there. A loop that only plays while it walks may always be named |
| `hurt.steady` | The bones that a hit on the way leaves to the walk. Left out: every bone with `leg`, `shin` or `foot` in its name |
| `hurt.planted` | Limbs that keep their place then although the chest that carries them moves, such as arms that the mob walks on |
| `death.red_ticks` | The body is red for so many ticks after its death |
| `own_recovery` | The warning still stretches to the server's time, but after the strike the move goes on at the speed it was made for. For moves whose recovery on the server has a fixed length |

A wrong value is named in the game's log and counts as left out. `LookMotionTest` fails on one in our own files.

#### A hit on the way

With `hurt.to_end` a mob that walks shows its `hurt` too, without an animation of its own for it. The game takes how
far each bone has moved from the first frame of `hurt`, and adds that to the walk. The feet stay with the walk alone:

- The bones of `steady` get nothing, nor do the bones they carry and the bones that carry them. So with a leg on
  `body`, `body` stays too, and `torso` beside it moves.
- `body` stays even where the legs hang beside it. Otherwise the hips could come off the legs. If the hips have room
  for it, `"steady": []` with the legs in `planted` lets the whole body sink between them, as in the Netherite creeper.
- The limbs of `planted` keep their place as well, but what carries them moves. This is for arms on the ground: the
  chest rears up between them. The joint opens by as much as the chest moves there, so only name limbs whose upper end
  reaches far into the body.
- Every bone that the walk sets on the ground or drags along must be in one of the two. A list in `steady` replaces the
  names above, so put the legs into it as well. `[]` leaves nothing to the walk, for one that hovers.
- `hurt` must end in the pose in which it begins. It fades out over its last 2 ticks in any case.
- A mob that stops or walks off in the middle finishes the same reaction, with its legs already doing the new thing.

`Jolt` in `mods/mob-affixes` has the times and the choice of the bones, `JoltTest` the rules.

## Players: a fist never opens, an elbow stays home

Players' weapons keep rule 8, and two more. A player's hand is a closed block. It can't open its fingers
to let a weapon tip forward, and a weapon that does it anyway looks loose.

- **In the player's own view a weapon tilts by at most 28° either way from standing square to the
  forearm.** Whatever it needs beyond that comes from the arm: forearm, elbow and shoulder turn with the
  weapon, and in the strike the arm reaches.
- **With two hands on a shaft it counts for each fist.**
- **An elbow stays on its own side.** A right arm comes into the picture from the lower right or from
  below, or it looks like somebody else's. Its elbow is no further across than the breastbone, lower than
  the fist, and not in front of it.
- **Where the two collide, the drawing gives**, not the rules: the hand stays nearer to the middle, a raised
  weapon leans back over the shoulder, a cut from the far side comes in flat. The moment of contact stays.
- **An arm moves because its weapon does.** One that swings out and back, or spins about itself, while the
  blade hardly turns looks broken, and so does one that whips around as a roll or a block breaks a swing
  off. The forearm gets a way of its own, planned ahead, not a straight line between two directions.
  `CalmArmTest` limits how fast it may turn, alone and compared with its weapon, how suddenly, and how
  fast it may spin.
- The code plans every drawn weapon's arms so (`Forearm`, `ArmWay` and `SeenArm` in `mods/combat`). `aFistNeverOpens`
  and `anElbowStaysOnItsOwnSide` in `FlowTest` check combos, late clicks, held attacks, stances and blocks.
  A new kind of weapon belongs into their list.
- Look at the film as well, and only at where the forearm comes into the picture.
- Seen by others, the arms don't keep to this yet.

How to draw a weapon's moves is in [the README of Slop Combat](../mods/combat/README.md#drawn-animations).

## Everyone has a language of their own

The dance taught us how a movement is made. It did not teach us what others should do. The first lightning
for Celophane kept every rule and still failed: arms spread, both hands rising, the body swaying. That was
Morwenna in Celophane's gown. So every boss has a language, one sentence long, and **no boss may borrow
another's**. Take the timing from the example, never the gestures.

These two are the owner's:

| Boss | Language |
| --- | --- |
| Morwenna | **She dances.** Her whole body calls: hips against arms, turns, a train that follows |
| Morwenna, Eclipsed | **Something wears a dancer and doesn't know how.** Her weight snaps from toe to toe and one scythe scrapes the ground. Her head twitches back toward her prey. Even between fits she trembles. Every turn runs smoothly through the snap and its recoil. |
| Celophane | **She conducts, and all of it is elegant.** The hand comes from below, palm up, and offers the strike. See [below](#celophane-elegance) |

These are suggestions, taken from who they are, until the owner has judged them:

| Boss or family | Language |
| --- | --- |
| Aveline | **She fences with a scythe.** Exact steps on pointed feet and a hero's salute; the more the growth has of her, the more an arm acts before she does |
| Ondine | **She flutters and settles.** Never a straight line: she drifts, stops dead in the air and opens her wings like eyes; the tail behind her always wants something else |
| Frater 474 | **He performs a rite.** Few, square, equal gestures with a pause after each, hands back in the sleeves; his brothers do the same a moment later, or wrongly |
| Bula | **He juggles.** Many hands, each busy with its own thing, about a body that hovers without moving; when he means it, all hands stop at once |
| Zombies | **They haul.** Dead weight is dragged up and let fall; the body follows the load, never the other way round |
| Skeletons | **They recite.** Students of magic: a sign drawn in the air joint by joint, held to be read, and then the bones click into place |
| Creepers | **They hold it in.** Everything draws inward, shivers and swells; the release is the only wide movement they have |
| Spiders | **They feel their way.** One leg tests, the rest are still; then all of them at once |
| Endermen | **They are simply elsewhere.** Long stillness, a head that tilts too far, and no way seen between two poses |
| Witches | **They stir.** Round movements close to the body, from the wrist, with things picked, dropped in and offered |
| Evokers | **They preside.** An upright body and lifted, open palms: they give the sign, and others do the work |

## Celophane: elegance

The owner's rule for every ability she has: **elegance is the theme.** Her lightning, Doom, the beam, her
entrance and whatever comes later are judged by it. In practice:

- **She offers, she doesn't throw.** Gestures come from below, palm up, and open outward. No fist, no
  chop from above, no hand hanging from a bent wrist.
- **One line per hand.** Loops are round. A hand never turns back on the way it came, never stops and never
  holds a pose until the move is over; the end of one gesture is the beginning of the next.
- **A wave from the body outward.** Breath and chest, shoulder, elbow, wrist, fingers, and the first
  finger last. The elbow floats: never locked, never the farthest point.
- **Slow at the turns, quicker between them, no jerk even at a strike.** The lightning is the sharp thing.
- **Two hands are never mirror images**, and don't take turns like Morwenna's. Each has its own task.
- **Nothing starts or ends abruptly.** The move fades: the hand floats on, turns over and sinks, and hair, sleeves
  and rings settle after it.
- **The test: would it be beautiful without any effect?**

Which of her moves fall short today is in [the table](animation-table.md#celophane).

## The sample: Celophane's lightning

She is 40 blocks tall, ancient and calm. She doesn't throw lightning; she invites it, as a conductor invites
a section to play. The first version was Morwenna's dance. The second pointed from above, with a stop at
each point. This is the third.

It borrows from how conductors work in slow, singing music. A preparing gesture has the character of what
follows. The beat is a soft low point that the hand passes, not a place where it stops, and the rebound out
of it already prepares the next one. The wrist leads and the hand trails. One hand can keep time while the
other shapes the phrase.

**One hand**, in her first phase. It is the hand on the side of whoever she means; straight ahead they take
turns. The other one rests and breathes along.

| Clip | Length | What happens |
| --- | --- | --- |
| `lightning_wave_*` | 1.5 s | She breathes in, the hand sinks and gathers low before her |
| `lightning_reach_*` | 1.5 s | The same from farther across her. One time in three |
| `lightning_lift_*` | 0.8 s | The ring shows as the hand passes its lowest point. It is carried out and up, palm up, the fingers unroll, and the first one opens towards the place as the bolt falls |
| `lightning_down_*` | 2.1 s | The hand floats on, turns over and sinks |
| `lightning_again_*` | 0.8 s | With short pauses: round and down for the next lift |

**Both hands**, for a row. `*` is the hand that calls every strike, with one round for each. The other keeps the
beat in a low eight lying on its side, lowest and softest at each strike.

| Clip | Length | What happens |
| --- | --- | --- |
| `lightning_upbeat_*`, `lightning_rise_*` | 1.5 and 0.8 s | As wave and lift, while the other hand takes up the beat |
| `lightning_inward_*`, `lightning_outward_*` | 0.8 s | From one strike to the next, a little nearer to her and farther out in turns |
| `lightning_last_*_out`, `lightning_last_*_in` | 0.8 s | The last and widest lift. The hand of the beat opens too, low |
| `lightning_fade_*` | 3.6 s | Both float on and sink, the beat first |

What to take from it:

- **The warning is part of the movement.** The strikes and warnings are as before. The way up takes exactly the time
  from the ring to the bolt, so whoever watches the hand sees when it comes.
- **Clips join while everything moves.** See [below](#how-the-game-joins-clips), "at the speed".
- **Clips go from strike to strike in a row.** With several players the next ring shows before the last
  strike. `LightningStrikes` stretches the clips to the time between two strikes, so the finger is always there with
  the bolt.
- **Look through the eyes of whoever is meant.** From there an arm points straight at the camera. What is
  a flowing line from the front was a raised hand that seemed to greet, until the hand went out instead of up.
- **She really points there.** A clip can't know where a player stands. The bone `aim_*` tells how much of
  the turn towards the true place is made (its height, 0 to 1), and `Aim` in the client turns the forearm.
  Any model with `aim_*` and `aim_*_at` can use it, together with `Boss.aim`.

## Filming a move

    testbed/film/film.py celophane_conduct --old origin/main

films it in the real game, with its effects, from the front, from the side and through the eyes of a player
who stands where players stand. It starts the game by itself and needs a screen (or Xvfb) and ffmpeg.
In `testbed/build/film` (or `--out`) it leaves:

| File | What it is |
| --- | --- |
| `<move>.mp4` | Full speed, old above new |
| `<move>_quarter.mp4` | A quarter of the speed |
| `<move>_sheet.png` | 12 single pictures |
| `frames/<old or new>/<move>/<view>/` | Every picture, 60 a second |

| To film | Name |
| --- | --- |
| A move of `testbed/film/moves.json` | `celophane_conduct` |
| Any animation of our own bosses | `morwenna:phase` |
| A move of a mob's Nether Star boss, as a fight starts it | `zombie_nether_star:cleave` |

For [Morwenna's last form](../testbed/film/README.md#morwenna-eclipsed), film the walk and run over a
striped floor at their own speeds. The art script checks each step at 120 samples a second. A planted toe
must stay within 0.2 model units of its landing place (1/80 block). The hips must drop more than 4 units
and turn through more than 28°, the chest through more than 24° in opposition. The front strip beside the
leading knee must move more than 7 units and stay within 4 of the knee along the line of travel.

Several names in one call share one start of the game. `--views front` leaves the others out, and `--views beside` looks from
a little to the side, near the ground.

The game runs slowly while it is filmed (`--rate 5`, ticks a second) and the film is put together at full
speed, so a slow computer makes no difference. If the tool reports doubled pictures, lower the rate.

For a single short clip without anything around it, as for the wiki, take one view and no `--old`:
`--views player`. It has no title strip then. The world always has the same seed, and names, bars and hands are hidden.

`--old <commit>` checks that commit out into a folder of its own, puts today's film tool into it and films
there too. The folder is kept for the next time. `git worktree remove --force` deletes it.

Settings in the environment, all optional:

| Name | Meaning |
| --- | --- |
| `FFMPEG` | Path of ffmpeg |
| `DISPLAY` | The screen the game opens on |
| `SLOP_GRADLE` | Another command for Gradle, `{tree}` being the name of the folder |
| `SLOP_FILM_TREES` | Where the old commits are checked out |

### Adding a move to `moves.json`

Needed when a move is more than one animation, or has effects that the server makes.

| Key | Meaning |
| --- | --- |
| `boss` | One of `bosses`, which gives the height and how far away a player stands (`stand`) |
| `start` | Commands by tick: `{"0": ["slop_bosses move dance"]}`. `{ahead 17}` is the ground 17 blocks before the boss, `{ahead 17 left 9}` as far ahead and 9 blocks to its left |
| `ticks` | Length of the film |
| `old` | What is different in the old commit, such as other start ticks so that the strikes fall together |
| `time` | `night` or `day` |
| `config` | Lines `<mod> <json>`, such as `slop_bosses {...}`, that replace the settings of a mod first |
| `setup`, `end` | Commands before the film and after it |
| `rest` | Ticks to wait after it, 40 if left out |
| `spawn`, `height`, `stand` | Instead of the boss's own |

A boss of `bosses` may also have `back` (how far away the camera is, in heights, 1.2 if left out), and a
mob's boss needs `clips`, `spawn`, `play` and a target from `setup`, as those of the seven families have.

## Working on a move

1. Read its row in the table and film it as it is.
2. Write down in a sentence what the movement says about the boss. Then change the script in
   `mods/<mod>/art/scripts`, never the JSON.
3. Look at single pictures for poses, at a quarter of the speed for joins, at full speed for the pace.
   Look from the player's place last: that is the view that counts.
4. Film a real fight too: the move out of standing, twice in a row, and cut short by a blow, a weak state
   or death.
5. Update the table: put your verdict into `testbed/film/verdicts.json` as
   `"<clip>": ["fine", "film", "why"]` (`fine`, `touch` or `anew`; `film` if you looked at it, else
   `numbers`; `*` stands for any letters), then run `testbed/film/measure.py`.
   `testbed/film/measure.py celophane lightning` only prints the numbers. For moves of several clips:
   `testbed/film/measure.py --flow celophane hand_left lightning_wave_left lightning_lift_left lightning_down_left`.
