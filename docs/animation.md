# How our bosses and mobs move

A boss should move grandly and like nobody else. This page has the rules, the example we measure by, the
tool that films a move in the real game, and how to work on one. What every move looks like today is in
[animation-table.md](animation-table.md).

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
3. **Size sets the pace.** Something large never twitches. A bolt may be fast while the one who calls it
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
- With a blend of 0, the next clip must begin in the pose, and at the speed, in which the last one ends.
  `CelophaneClipsTest` checks this for her lightning. The simplest way: name the poses, and have every clip
  begin and end in one of them where the movement rests for an instant, as `celophane_lightning.mjs` does.
- The server decides when a move strikes. Where that happens in a clip is written in both places, so
  change both.

## Everyone has a language of their own

The dance taught us how a movement is made. It did not teach us what others should do. The first lightning
for Celophane kept every rule and still failed: arms spread, both hands rising, the body swaying. That was
Morwenna in Celophane's gown. So every boss has a language, one sentence long, and **no boss may borrow
another's**. Take the timing from the example, never the gestures.

These two are the owner's:

| Boss | Language |
| --- | --- |
| Morwenna | **She dances.** Her whole body calls: hips against arms, turns, a train that follows |
| Celophane | **She commands, by hand and finger.** The body stays calm. One finger is enough, and later she conducts |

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

## The sample: Celophane's lightning

She is 40 blocks tall, ancient and calm. She doesn't throw lightning; she points, and the sky obeys.

**One hand**, in her first phase. It is the hand on the side of whoever she means; straight ahead they take
turns. The other arm hangs still, and body and head hardly move.

| Clip | Length | What happens |
| --- | --- | --- |
| `lightning_wave_*` | 1.5 s | A wave runs from the shoulder through elbow, wrist and fingers, over her shoulder and down into the point. The first finger stays out, the others fold |
| `lightning_reach_*` | 1.5 s | Another way there, from across her waist. One time in three |
| `lightning_hold_*` | 0.8 s | The ring shows as the finger arrives, and the finger stays on it. A light at its tip grows; the wrist tips down, and the bolt falls |
| `lightning_again_*` | 0.8 s | With short pauses: round and into the point anew |
| `lightning_down_*` | 2.1 s | The elbow sinks, the hand floats after it |

**Both hands**, for a row. She conducts, and the strikes are the music. `*` is the hand that gives the beat.

| Clip | Length | What happens |
| --- | --- | --- |
| `lightning_upbeat_*` | 1.5 s | The beat hand waves into the first cue; the other waits low with an open palm |
| `lightning_open_*` | 0.8 s | First strike. The other hand draws the sound up and points: second cue |
| `lightning_cross_*` | 0.8 s | Second strike. The beat hand goes across her and high over into the third cue, the largest movement |
| `lightning_sweep_*` | 0.8 s | In longer rows: the other hand sweeps out wide and points |
| `lightning_last_*` | 0.8 s | The last strike. The hand that isn't pointing is drawn up |
| `lightning_cut_*` | 2.8 s | The hand that struck is gathered in and cuts it off, flat to the side; the raised one closes. Silence, then both sink |

What to take from it:

- **A clip runs from cue to cue.** A cue is the instant a finger arrives, and also the instant the ring
  appears. `LightningStrikes` stretches clips to the time between two cues, so the hands always tell the truth.
- **The snap comes last.** The wave takes 1.2 s, the way into the point 0.3 s (rule 8).
- **The hand reads against the sky.** With a stretched arm, whoever she points at saw the hand in front of
  her gown and nothing else. The elbow stays high beside her, and only the forearm points.
  The wrist drops the finger a little below the line to the place, or whoever is meant would see only its tip.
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

Several names in one call share one start of the game. `--views front` leaves the others out.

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
   `testbed/film/measure.py celophane lightning` only prints the numbers.
