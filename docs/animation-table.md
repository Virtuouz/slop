# Every move of every boss and mob

Made by `testbed/film/measure.py`: don't edit it here, but `testbed/film/verdicts.json`. The rules it goes by are in
[animation.md](animation.md).

- **Before, after**: seconds from the first movement to the fastest moment, and from there to the last movement.
- **Bones**: how many move, of those that aren't light or sparks.
- **Pace**: the fastest bone, in body heights a second.
- **Spread**: from the first bones that set off to the last.
- **Left out**: bones that move while it stands and have no key here. They jump to rest.
- **From**: `film` is a first verdict after looking at pictures of the move in the game, from the front. `numbers` is a
  guess: too short, no echo, all at once, doesn't come home. Numbers can't see beauty or character, so film the move
  before working on it.

The Bloodfire Behemoth, the Charnel Titan, the Rift Colossus and the Marrow King were filmed and have their own death times. The looks from Leather to Diamond were not filmed. Their `attack` and `death` keep to the times of the game.

| Verdict | Seen on film | From numbers only |
| --- | --- | --- |
| Fine | 223 | 538 |
| Touch up | 15 | 159 |
| Make anew | 1 | 13 |

## Aveline

5.5 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle_0` | 5 s | loop | 58 of 274 | 0.08 | 0.55 s |  | Fine | film | breath and balance change as the left side grows heavier |
| `walk_0` | 0.9 s | loop | 56 of 274 | 1.09 | 0.1 s |  | Fine | film | each point bears weight for half a stride at the registered speed |
| `run_0` | 0.64 s | loop | 57 of 274 | 1.41 | 0.06 s |  | Fine | film | both landings match the step sounds, even in the shortest stride |
| `dash_0` | 1.4 s | 1.25, 0.15 | 65 of 274 | 6.32 | 0.52 s |  | Fine | film | the tails warn before launch at 0.55 s and the catch leads back to guard |
| `turn_0` | 1.2 s | 0.55, 0.5 | 53 of 274 | 13.47 | 0.45 s |  | Fine | film | the left point plants on the axis and the chest unwinds into the cut |
| `idle_1` | 6 s | loop | 62 of 274 | 0.07 | 0.85 s |  | Fine | film | breath and balance change as the left side grows heavier |
| `walk_1` | 0.72 s | loop | 56 of 274 | 1.12 | 0.08 s |  | Fine | film | each point bears weight for half a stride at the registered speed |
| `run_1` | 0.56 s | loop | 56 of 274 | 2.32 | 0.05 s |  | Fine | film | both landings match the step sounds, even in the shortest stride |
| `dash_1` | 1.4 s | 1.3, 0.1 | 64 of 274 | 9.75 | 0.53 s |  | Fine | film | the tails warn before launch at 0.55 s and the catch leads back to guard |
| `turn_1` | 1.2 s | 0.55, 0.5 | 59 of 274 | 12.21 | 0.45 s |  | Fine | film | the left point plants on the axis and the chest unwinds into the cut |
| `idle_2` | 4 s | loop | 66 of 274 | 0.15 | 0.65 s |  | Fine | film | breath and balance change as the left side grows heavier |
| `walk_2` | 1 s | loop | 56 of 274 | 0.9 | 0.12 s |  | Fine | film | each point bears weight for half a stride at the registered speed |
| `run_2` | 0.62 s | loop | 56 of 274 | 2.69 | 0.05 s |  | Fine | film | both landings match the step sounds, even in the shortest stride |
| `dash_2` | 1.4 s | 0.55, 0.8 | 73 of 274 | 6.16 | 0.5 s |  | Fine | film | the tails warn before launch at 0.55 s and the catch leads back to guard |
| `turn_2` | 1.2 s | 0.75, 0.35 | 61 of 274 | 14.02 | 0.55 s |  | Fine | film | the left point plants on the axis and the chest unwinds into the cut |
| `idle_3` | 2.8 s | loop | 97 of 274 | 0.17 | 0.4 s |  | Fine | film | breath and balance change as the left side grows heavier |
| `walk_3` | 2.4 s | loop | 96 of 274 | 0.11 | 0.4 s |  | Fine | film | each point bears weight for half a stride at the registered speed |
| `run_3` | 1.6 s | loop | 97 of 274 | 0.17 | 0.25 s |  | Fine | film | both landings match the step sounds, even in the shortest stride |
| `dash_3` | 1.4 s | 0.85, 0.45 | 98 of 274 | 7.28 | 0.55 s |  | Fine | film | the tails warn before launch at 0.55 s and the catch leads back to guard |
| `turn_3` | 1.2 s | 0.6, 0.5 | 72 of 274 | 10.04 | 0.55 s |  | Fine | film | the left point plants on the axis and the chest unwinds into the cut |
| `arrival` | 2.5 s | 0.55, 1.3 | 65 of 274 | 1.65 | 0.57 s |  | Fine | film | rises behind the shaft, one point at a time |
| `death` | 7.7 s | 0.75, 5.45 | 224 of 274 | 3.06 | 1.75 s |  | Fine | film | her armor falls first and lies still, on her knees she clings to the scythe, then tips over with it |
| `change_0_1` | 2.5 s | 1.55, 0.85 | 55 of 274 | 5.63 | 0.43 s |  | Fine | film | the hand follows the burning eye before she recovers the blade |
| `change_1_2` | 3.5 s | 1.8, 1.5 | 141 of 274 | 4.78 | 1.65 s |  | Fine | film | the ash climbs fingers, elbow and shoulder before the arm drags her down |
| `change_2_3` | 4.5 s | 1.65, 2.7 | 206 of 274 | 3.37 | 3.07 s |  | Fine | film | she holds her heart in before it lifts her, and the glove closes last |
| `hurt_0` | 0.55 s | 0.05, 0.45 | 2 of 274 | 0.69 | 0 s | 31 | Fine | film | only the pauldron and neck take the blow over the continuing body motion |
| `weak_start_0` | 0.8 s | 0.45, 0.3 | 54 of 274 | 2.58 | 0.33 s |  | Fine | film | steps down from the guard into the first pose of the loop |
| `weak_0` | 2.6 s | loop | 50 of 274 | 0.45 | 0.2 s |  | Fine | film | two unequal breaths, hands braced differently in each stage |
| `weak_end_0` | 0.8 s | 0.25, 0.5 | 54 of 274 | 2.34 | 0.33 s |  | Fine | film | stands back up in the time left after the blend |
| `hurt_1` | 0.55 s | 0.2, 0.3 | 2 of 274 | 0.69 | 0 s | 60 | Fine | film | only the pauldron and neck take the blow over the continuing body motion |
| `weak_start_1` | 0.8 s | 0.45, 0.25 | 60 of 274 | 3.47 | 0.28 s |  | Fine | film | steps down from the guard into the first pose of the loop |
| `weak_1` | 2.6 s | loop | 50 of 274 | 0.5 | 0.2 s |  | Fine | film | two unequal breaths, hands braced differently in each stage |
| `weak_end_1` | 0.8 s | 0.45, 0.3 | 60 of 274 | 3.44 | 0.32 s |  | Fine | film | stands back up in the time left after the blend |
| `hurt_2` | 0.55 s | 0.25, 0.25 | 2 of 274 | 0.97 | 0 s | 64 | Fine | film | only the pauldron and neck take the blow over the continuing body motion |
| `weak_start_2` | 0.8 s | 0.45, 0.3 | 67 of 274 | 2.96 | 0.4 s |  | Fine | film | steps down from the guard into the first pose of the loop |
| `weak_2` | 2.6 s | loop | 60 of 274 | 0.58 | 0.2 s |  | Fine | film | two unequal breaths, hands braced differently in each stage |
| `weak_end_2` | 0.8 s | 0.4, 0.35 | 67 of 274 | 2.35 | 0.35 s |  | Fine | film | stands back up in the time left after the blend |
| `hurt_3` | 0.55 s | 0.2, 0.3 | 1 of 274 | 1.03 | 0 s | 96 | Fine | film | only the pauldron and neck take the blow over the continuing body motion |
| `weak_start_3` | 0.8 s | 0.45, 0.2 | 101 of 274 | 3.22 | 0.28 s |  | Fine | film | steps down from the guard into the first pose of the loop |
| `weak_3` | 2.6 s | loop | 72 of 274 | 0.77 | 0.2 s |  | Fine | film | two unequal breaths, hands braced differently in each stage |
| `weak_end_3` | 0.8 s | 0.4, 0.35 | 101 of 274 | 2.8 | 0.35 s |  | Fine | film | stands back up in the time left after the blend |

## Bula

10 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 12 s | loop | 115 of 148 | 0.05 | 4 s |  | Touch up | numbers | jumps where the loop begins again |
| `walk` | 8 s | loop | 115 of 148 | 0.07 | 2.7 s |  | Touch up | numbers | jumps where the loop begins again |
| `staff_strike` | 1.8 s | 0.85, 0.8 | 20 of 148 | 8.12 | 0.8 s | 15 | Fine | numbers |  |
| `throw` | 2.2 s | 0.85, 0.1 | 21 of 148 | 24.01 | 0.77 s | 13 | Touch up | numbers | no echo |
| `binding` | 2 s | 0.7, 1.15 | 14 of 148 | 0.99 | 0.5 s | 15 | Fine | numbers |  |
| `possess` | 3.2 s | 0.35, 2.85 | 12 of 148 | 1.19 | 0.1 s | 14 | Touch up | numbers | all bones set off at once |
| `hurt` | 0.5 s | 0.05, 0.45 | 27 of 148 | 0.36 | 0 s | 14 | Fine | numbers |  |
| `phase` | 1.5 s | 0.6, 0.9 | 52 of 148 | 1.4 | 0 s | 14 | Make anew | numbers | short for 10 blocks, all bones set off at once, doesn't come home |
| `peel` | 8.7 s | 3, 5.05 | 87 of 148 | 0.47 | 2.45 s | 10 | Touch up | numbers | doesn't come home |
| `spawn` | 4.2 s | 1.6, 2.5 | 81 of 148 | 0.48 | 0.45 s | 12 | Fine | numbers |  |
| `weak_start` | 2.5 s | 2.45, 0.05 | 82 of 148 | 1.4 | 1 s | 11 | Fine | numbers |  |
| `weak` | 4 s | loop | 50 of 148 | 0.04 | 0 s | 11 | Fine | numbers |  |
| `weak_end` | 2.2 s | 0, 2.1 | 82 of 148 | 1.43 | 0.41 s | 11 | Fine | numbers |  |
| `weak_hurt` | 0.4 s | 0, 0.4 | 5 of 148 | 0.63 | 0 s | 74 | Touch up | numbers | a jerk of 0.4 s for 10 blocks |
| `death` | 3.4 s | 0.1, 3.3 | 51 of 148 | 0.7 | 0.5 s | 12 | Fine | numbers |  |
| `gaze_open` | 2 s | 0.9, 0.85 | 49 of 148 | 0.35 | 0.4 s | 10 | Fine | numbers |  |
| `gaze` | 3 s | loop | 1 of 148 | 0 | 0 s | 13 | Fine | numbers |  |
| `gaze_close` | 1.7 s | 0.6, 0.95 | 49 of 148 | 0.33 | 0.4 s | 10 | Fine | numbers |  |
| `vortex` | 5.8 s | 3.35, 1.85 | 91 of 148 | 4.12 | 3.11 s | 10 | Fine | numbers |  |
| `severance` | 2.6 s | 1.4, 0.1 | 60 of 148 | 3.92 | 1.44 s | 11 | Touch up | numbers | no echo |
| `severance_wait` | 3 s | loop | 13 of 148 | 0.01 | 0 s | 16 | Fine | numbers |  |
| `severance_catch` | 2.4 s | 0.15, 1.8 | 56 of 148 | 1.88 | 1.28 s | 12 | Fine | numbers |  |
| `judgment` | 1.5 s | 0.3, 0.95 | 27 of 148 | 0.71 | 0.65 s | 10 | Touch up | numbers | short for 10 blocks |
| `judgment_wait` | 2 s | loop | 13 of 148 | 0.01 | 0 s | 14 | Fine | numbers |  |
| `judgment_pulse` | 1 s | 0.25, 0.65 | 63 of 148 | 1.63 | 0.25 s | 10 | Touch up | numbers | short for 10 blocks, doesn't come home |
| `judgment_end` | 2 s | 1, 0.4 | 27 of 148 | 0.59 | 0.75 s | 10 | Fine | numbers |  |
| `cavalcade` | 6.2 s | 2.75, 0.9 | 87 of 148 | 6.11 | 1.46 s | 12 | Fine | numbers |  |
| `procession` | 4 s | 1, 2 | 68 of 148 | 2.17 | 1.25 s | 12 | Fine | numbers |  |
| `garden` | 4.4 s | 1.5, 2.45 | 57 of 148 | 2.09 | 1.45 s | 11 | Fine | numbers |  |
| `firmament` | 4.8 s | 1.4, 2.25 | 58 of 148 | 6.21 | 1.49 s | 10 | Fine | numbers |  |
| `hand_raise` | 3 s | 0.05, 0.15 | 92 of 148 | 11.09 | 1.5 s | 10 | Fine | numbers |  |
| `hand_lie` | 4 s | loop | 13 of 148 | 0.01 | 0.58 s | 13 | Fine | numbers |  |
| `hand_home` | 3 s | 0.8, 1.15 | 92 of 148 | 2.15 | 0.4 s | 10 | Fine | numbers |  |
| `hand_sweep` | 5.2 s | 1.6, 2.5 | 77 of 148 | 5.08 | 0.25 s | 13 | Fine | numbers |  |

## Celophane

40 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `doom_start` | 3 s | 2.45, 0.15 | 245 of 255 | 1.3 | 1.97 s |  | Fine | film | the right hand leads through the middle, the left comes by a wider way |
| `doom` | 4 s | loop | 93 of 255 | 0.53 | 0.3 s | 1 | Fine | numbers |  |
| `doom_limp_left` | 4 s | loop | 75 of 255 | 0.53 | 0 s | 4 | Fine | numbers |  |
| `doom_limp_right` | 4 s | loop | 77 of 255 | 0.53 | 0 s | 3 | Fine | numbers |  |
| `doom_hit_left` | 1.3 s | 0.15, 1.05 | 19 of 255 | 0.59 | 0.1 s | 65 | Fine | film | the hand gives way joint by joint and comes back, over the cast that goes on |
| `doom_last_hit_left` | 1.3 s | 0.15, 1.05 | 19 of 255 | 0.59 | 0.1 s | 65 | Fine | numbers | the same with the other hand down |
| `doom_down_left` | 2.2 s | 0.75, 0.35 | 227 of 255 | 2.11 | 0.93 s |  | Fine | film | shoulder, elbow, wrist fall one after the other, and she is drawn along |
| `doom_down_left_beam` | 2.2 s | 0.75, 0.35 | 227 of 255 | 2.11 | 0.93 s |  | Fine | film | the same with her face open |
| `doom_limp_left_beam_wait` | 4 s | loop | 75 of 255 | 0.53 | 0 s | 4 | Fine | numbers |  |
| `doom_hit_right` | 1.3 s | 0.15, 1.05 | 19 of 255 | 0.62 | 0.1 s | 65 | Fine | numbers | the hand gives way joint by joint and comes back, over the cast that goes on |
| `doom_last_hit_right` | 1.3 s | 0.15, 1.05 | 19 of 255 | 0.62 | 0.1 s | 65 | Fine | film | the same with the other hand down |
| `doom_down_right` | 2.2 s | 0.75, 0.35 | 221 of 255 | 2.11 | 0.97 s |  | Fine | numbers | shoulder, elbow, wrist fall one after the other, and she is drawn along |
| `doom_down_right_beam` | 2.2 s | 0.75, 0.3 | 221 of 255 | 2.11 | 0.97 s |  | Fine | numbers | the same with her face open |
| `doom_limp_right_beam_wait` | 4 s | loop | 77 of 255 | 0.53 | 0 s | 3 | Fine | numbers |  |
| `doom_broken` | 2.5 s | 0.5, 1.8 | 268 of 255 | 2.28 | 1.03 s |  | Fine | numbers | her hips give with the arms, and the bow grows out of the fall |
| `doom_broken_left` | 2.5 s | 0.5, 1.8 | 267 of 255 | 2.26 | 1.07 s |  | Fine | numbers | her hips give with the arm, and the bow grows out of the fall |
| `doom_broken_right` | 2.5 s | 0.5, 1.8 | 267 of 255 | 2.22 | 1.07 s |  | Fine | film | her hips give with the arm, and the bow grows out of the fall |
| `doom_hurt` | 0.9 s | 0.05, 0.85 | 2 of 255 | 0.38 | 0 s | 82 | Fine | numbers | the same small turn, over the cast |
| `doom_face_open` | 2.5 s | 1, 1.5 | 97 of 255 | 0.53 | 0.75 s | 1 | Fine | numbers |  |
| `doom_beam_charge` | 8 s | 4.3, 3.7 | 100 of 255 | 0.89 | 0.6 s | 1 | Fine | film | goes on breathing until the light falls |
| `doom_beam_fire` | 1 s | loop | 35 of 255 | 2.1 | 0 s | 1 | Fine | numbers |  |
| `doom_beam_end` | 2.8 s | 1, 1.8 | 100 of 255 | 0.53 | 0.5 s | 1 | Fine | numbers | the face closes in its time |
| `doom_limp_left_face_open` | 2.5 s | 0.95, 1.55 | 79 of 255 | 0.53 | 0.8 s | 4 | Fine | numbers |  |
| `doom_limp_left_beam_charge` | 8 s | 4.25, 3.75 | 82 of 255 | 0.89 | 0.65 s | 4 | Fine | numbers |  |
| `doom_limp_left_beam_fire` | 1 s | loop | 20 of 255 | 2.1 | 0 s | 4 | Fine | numbers |  |
| `doom_limp_left_beam_end` | 2.8 s | 0.95, 1.85 | 82 of 255 | 0.53 | 0.55 s | 4 | Fine | numbers |  |
| `doom_limp_right_face_open` | 2.5 s | 0.95, 1.55 | 81 of 255 | 0.53 | 0.8 s | 3 | Fine | numbers |  |
| `doom_limp_right_beam_charge` | 8 s | 4.35, 3.65 | 84 of 255 | 0.89 | 0.65 s | 3 | Fine | numbers |  |
| `doom_limp_right_beam_fire` | 1 s | loop | 20 of 255 | 2.1 | 0 s | 3 | Fine | numbers |  |
| `doom_limp_right_beam_end` | 2.8 s | 0.95, 1.85 | 84 of 255 | 0.53 | 0.55 s | 3 | Fine | numbers |  |
| `bowed` | 4 s | loop | 109 of 255 | 0.03 | 0.3 s |  | Fine | numbers |  |
| `always` | 16 s | loop | 5 of 255 | 0.13 | 0 s | 83 | Fine | numbers |  |
| `idle` | 16 s | loop | 123 of 255 | 0.03 | 2.5 s |  | Fine | numbers |  |
| `walk` | 8 s | loop | 133 of 255 | 0.08 | 1.5 s | 29 | Fine | film | she glides and hardly moves, as she should |
| `weak_start` | 2.5 s | 1.2, 1.1 | 226 of 255 | 0.95 | 0.8 s |  | Fine | film | the bow is slow and dignified |
| `weak` | 4 s | loop | 109 of 255 | 0.03 | 0.3 s |  | Fine | numbers |  |
| `weak_end` | 2.5 s | 1.05, 1.25 | 226 of 255 | 0.95 | 0.9 s |  | Fine | film |  |
| `phase` | 4.5 s | 3.9, 0.25 | 229 of 255 | 1.47 | 2.07 s |  | Fine | film | made anew: she gathers something unseen between her hands and gives it back to the sky |
| `beam_charge` | 12 s | 0.1, 11.8 | 231 of 255 | 1.43 | 0.75 s |  | Fine | film | the right hand leads, and both breathe out of step until the light falls |
| `beam_fire` | 1 s | loop | 5 of 255 | 2.1 | 0 s |  | Fine | film |  |
| `beam_end` | 2.8 s | 2.1, 0.25 | 230 of 255 | 1.43 | 1.3 s |  | Fine | film | the hands float on, turn over and sink, the left one first |
| `hurt` | 0.9 s | 0.05, 0.85 | 4 of 255 | 0.32 | 0 s | 82 | Fine | film | made anew: her face turns from the hit, a shoulder follows, nothing below cares |
| `weak_hurt` | 0.9 s | 0.05, 0.85 | 4 of 255 | 0.33 | 0 s | 82 | Fine | numbers | the same small turn, over the bow |
| `arm_in_left` | 2.6 s | 2.05, 0.4 | 165 of 255 | 0.88 | 0.38 s |  | Fine | film | made anew: she reaches in wrist first and leans after it, and the elbow opens |
| `arm_held_left` | 4 s | loop | 29 of 255 | 0.02 | 0 s |  | Fine | numbers |  |
| `arm_out_left` | 2.6 s | 0.45, 2 | 136 of 255 | 0.87 | 0.95 s |  | Fine | film | made anew: elbow first, the hand is drawn out last and sinks home |
| `arm_in_right` | 2.6 s | 2.05, 0.4 | 165 of 255 | 0.87 | 0.33 s |  | Fine | numbers | made anew: she reaches in wrist first and leans after it, and the elbow opens |
| `arm_held_right` | 4 s | loop | 29 of 255 | 0.02 | 0 s |  | Fine | numbers |  |
| `arm_out_right` | 2.6 s | 0.45, 2 | 136 of 255 | 0.87 | 0.93 s |  | Fine | numbers | made anew: elbow first, the hand is drawn out last and sinks home |
| `lightning_wave_left` | 1.5 s | 1.15, 0.35 | 96 of 255 | 0.27 | 0.55 s | 1 | Fine | film | the sample of docs/animation.md, third version, for the owner to judge |
| `lightning_reach_left` | 1.5 s | 0.7, 0.7 | 96 of 255 | 0.49 | 0.2 s | 1 | Fine | numbers | not filmed, drawn from the same curves as its neighbours |
| `lightning_lift_left` | 0.8 s | 0.75, 0.05 | 93 of 255 | 0.44 | 0.38 s | 1 | Fine | film | the sample of docs/animation.md, third version, for the owner to judge |
| `lightning_down_left` | 2.1 s | 1.1, 0.8 | 138 of 255 | 0.42 | 0.27 s | 1 | Fine | film | the sample of docs/animation.md, third version, for the owner to judge |
| `lightning_again_left` | 0.8 s | 0.4, 0.4 | 173 of 255 | 0.85 | 0.12 s | 1 | Fine | numbers | not filmed, drawn from the same curves as its neighbours |
| `lightning_upbeat_left` | 1.5 s | 1.15, 0.35 | 111 of 255 | 0.27 | 0.57 s | 1 | Fine | numbers | not filmed, drawn from the same curves as the other hand's |
| `lightning_rise_left` | 0.8 s | 0.25, 0.55 | 108 of 255 | 0.47 | 0.25 s | 1 | Fine | numbers | not filmed, drawn from the same curves as the other hand's |
| `lightning_inward_left` | 0.8 s | 0.25, 0.55 | 174 of 255 | 0.61 | 0.1 s | 1 | Fine | numbers | not filmed, drawn from the same curves as the other hand's |
| `lightning_outward_left` | 0.8 s | 0.65, 0.15 | 171 of 255 | 0.51 | 0.2 s | 1 | Fine | numbers | not filmed, drawn from the same curves as its neighbours |
| `lightning_last_left_out` | 0.8 s | 0.45, 0.35 | 199 of 255 | 0.96 | 0.1 s | 1 | Fine | numbers | not filmed, drawn from the same curves as its neighbours |
| `lightning_last_left_in` | 0.8 s | 0.3, 0.5 | 186 of 255 | 0.9 | 0.18 s | 1 | Fine | numbers | not filmed, drawn from the same curves as the other hand's |
| `lightning_fade_left` | 3.6 s | 1.75, 1.65 | 188 of 255 | 0.34 | 0.3 s | 1 | Fine | numbers | not filmed, drawn from the same curves as the other hand's |
| `lightning_wave_right` | 1.5 s | 0.95, 0.4 | 96 of 255 | 0.28 | 0.37 s | 1 | Fine | film | the sample of docs/animation.md, third version, for the owner to judge |
| `lightning_reach_right` | 1.5 s | 0.65, 0.7 | 96 of 255 | 0.52 | 0.33 s | 1 | Fine | numbers | not filmed, drawn from the same curves as its neighbours |
| `lightning_lift_right` | 0.8 s | 0.75, 0.05 | 93 of 255 | 0.44 | 0.38 s | 1 | Fine | film | the sample of docs/animation.md, third version, for the owner to judge |
| `lightning_down_right` | 2.1 s | 1.1, 0.8 | 138 of 255 | 0.41 | 0.27 s | 1 | Fine | film | the sample of docs/animation.md, third version, for the owner to judge |
| `lightning_again_right` | 0.8 s | 0.4, 0.4 | 173 of 255 | 0.85 | 0.12 s | 1 | Fine | numbers | not filmed, drawn from the same curves as its neighbours |
| `lightning_upbeat_right` | 1.5 s | 0.85, 0.5 | 111 of 255 | 0.32 | 0.55 s | 1 | Fine | film | the sample of docs/animation.md, third version, for the owner to judge |
| `lightning_rise_right` | 0.8 s | 0.2, 0.6 | 108 of 255 | 0.46 | 0.25 s | 1 | Fine | film | the sample of docs/animation.md, third version, for the owner to judge |
| `lightning_inward_right` | 0.8 s | 0.25, 0.55 | 174 of 255 | 0.62 | 0.1 s | 1 | Fine | film | the sample of docs/animation.md, third version, for the owner to judge |
| `lightning_outward_right` | 0.8 s | 0.65, 0.15 | 171 of 255 | 0.51 | 0.2 s | 1 | Fine | numbers | not filmed, drawn from the same curves as its neighbours |
| `lightning_last_right_out` | 0.8 s | 0.45, 0.35 | 199 of 255 | 0.96 | 0.1 s | 1 | Fine | numbers | not filmed, drawn from the same curves as its neighbours |
| `lightning_last_right_in` | 0.8 s | 0.3, 0.5 | 186 of 255 | 0.91 | 0.18 s | 1 | Fine | film | the sample of docs/animation.md, third version, for the owner to judge |
| `lightning_fade_right` | 3.6 s | 1.9, 1.45 | 188 of 255 | 0.33 | 0.3 s | 1 | Fine | film | the sample of docs/animation.md, third version, for the owner to judge |
| `lightning_hurt` | 0.4 s | 0, 0.4 | 1 of 255 | 0.5 | 0 s | 82 | Fine | numbers | only her head, over the raised hands |
| `spawn` | 2.5 s | 1.8, 0.65 | 212 of 255 | 2.65 | 0.2 s |  | Fine | film | approved by the owner; it is bent into her standing |
| `face_open` | 2.5 s | 0.95, 1.55 | 4 of 255 | 0.03 | 0 s | 83 | Fine | numbers |  |
| `farewell` | 5 s | 0.9, 3 | 49 of 255 | 1.74 | 0.6 s | 48 | Fine | film | the crossed arms are hers alone |
| `death` | 0.9 s | 0.2, 0.25 | 308 of 255 | 0.08 | 0 s |  | Touch up | numbers | all bones set off at once |
| `rise` | 4 s | 1.6, 1.7 | 227 of 255 | 1.4 | 1.5 s |  | Fine | numbers |  |

## Celophane arm

4.1 blocks tall. Her hand that comes through the crack. The height is that of the part one sees.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `out_left` | 1.6 s | 0.25, 1.3 | 35 of 80 | 2.59 | 0.32 s |  | Fine | film | the fingertips feel for the air, then the arm slides after them |
| `strike_left` | 2.2 s | 0.9, 0.4 | 16 of 80 | 8.1 | 0.1 s |  | Fine | film | made anew: the wrist lifts, the hand waits, falls with all its weight and slaps down last |
| `rest_left` | 2 s | loop | 14 of 80 | 0.54 | 0.55 s |  | Fine | film | its fingers tap once |
| `fist_left` | 2.7 s | 1.4, 1.2 | 16 of 80 | 5.1 | 0.28 s |  | Fine | numbers | closes from the little finger, one blow, opens where it lies |
| `back_left` | 1.7 s | 1.3, 0.35 | 35 of 80 | 3.23 | 0.5 s |  | Fine | film | the wrist goes first, the fingers are drawn in last |
| `out_right` | 1.6 s | 0.25, 1.3 | 35 of 80 | 2.59 | 0.32 s |  | Fine | numbers | the fingertips feel for the air, then the arm slides after them |
| `strike_right` | 2.2 s | 0.9, 0.4 | 16 of 80 | 8.06 | 0.1 s |  | Fine | numbers | made anew: the wrist lifts, the hand waits, falls with all its weight and slaps down last |
| `rest_right` | 2 s | loop | 14 of 80 | 0.54 | 0.55 s |  | Fine | numbers | its fingers tap once |
| `fist_right` | 2.7 s | 1.4, 1.2 | 16 of 80 | 5.06 | 0.28 s |  | Fine | numbers | closes from the little finger, one blow, opens where it lies |
| `back_right` | 1.7 s | 1.3, 0.35 | 35 of 80 | 3.23 | 0.5 s |  | Fine | numbers | the wrist goes first, the fingers are drawn in last |

## Celophane cosmos

40 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `doom_start` | 3 s | 0.25, 2.3 | 103 of 99 | 2.61 | 0.7 s |  | Fine | numbers |  |
| `doom` | 4 s | loop | 73 of 99 | 0.27 | 0.55 s | 1 | Fine | numbers |  |
| `doom_limp_left` | 4 s | loop | 54 of 99 | 0.27 | 1.15 s | 4 | Fine | numbers |  |
| `doom_limp_right` | 4 s | loop | 54 of 99 | 0.27 | 1.15 s | 3 | Fine | numbers |  |
| `doom_hit_left` | 1.3 s | 0.15, 1.05 | 19 of 99 | 0.6 | 0.1 s | 23 | Fine | numbers |  |
| `doom_last_hit_left` | 1.3 s | 0.15, 1.05 | 19 of 99 | 0.6 | 0.1 s | 23 | Fine | numbers |  |
| `doom_down_left` | 2.2 s | 0.8, 0.2 | 83 of 99 | 2.45 | 0.98 s |  | Fine | numbers |  |
| `doom_down_left_beam` | 2.2 s | 0.8, 0.2 | 83 of 99 | 2.46 | 0.98 s |  | Fine | numbers |  |
| `doom_limp_left_beam_wait` | 4 s | loop | 54 of 99 | 0.27 | 1.15 s | 4 | Fine | numbers |  |
| `doom_hit_right` | 1.3 s | 0.15, 1.05 | 19 of 99 | 0.64 | 0.1 s | 23 | Fine | numbers |  |
| `doom_last_hit_right` | 1.3 s | 0.15, 1.05 | 19 of 99 | 0.64 | 0.1 s | 23 | Fine | numbers |  |
| `doom_down_right` | 2.2 s | 0.8, 0.2 | 83 of 99 | 2.44 | 0.98 s |  | Fine | numbers |  |
| `doom_down_right_beam` | 2.2 s | 0.8, 0.2 | 83 of 99 | 2.44 | 0.98 s |  | Fine | numbers |  |
| `doom_limp_right_beam_wait` | 4 s | loop | 54 of 99 | 0.27 | 1.15 s | 3 | Fine | numbers |  |
| `doom_broken` | 2.5 s | 0.95, 1.1 | 113 of 99 | 2.87 | 0.83 s |  | Fine | numbers |  |
| `doom_broken_left` | 2.5 s | 0.95, 1.1 | 112 of 99 | 2.86 | 0.83 s |  | Fine | numbers |  |
| `doom_broken_right` | 2.5 s | 0.95, 1.25 | 112 of 99 | 2.13 | 0.83 s |  | Fine | numbers |  |
| `doom_hurt` | 0.9 s | 0.05, 0.85 | 2 of 99 | 0.1 | 0 s | 41 | Fine | numbers |  |
| `doom_face_open` | 2.5 s | 2.3, 0.2 | 77 of 99 | 0.27 | 0.6 s | 1 | Fine | numbers |  |
| `doom_beam_charge` | 8 s | 7.95, 0.05 | 80 of 99 | 0.44 | 1.2 s | 1 | Fine | numbers |  |
| `doom_beam_fire` | 1 s | loop | 36 of 99 | 1.03 | 0 s | 2 | Fine | numbers |  |
| `doom_beam_end` | 2.8 s | 2.3, 0.5 | 80 of 99 | 0.27 | 1 s | 1 | Fine | numbers |  |
| `doom_limp_left_face_open` | 2.5 s | 2.35, 0.15 | 58 of 99 | 0.27 | 1.15 s | 4 | Fine | numbers |  |
| `doom_limp_left_beam_charge` | 8 s | 7.95, 0.05 | 61 of 99 | 0.44 | 1.3 s | 4 | Fine | numbers |  |
| `doom_limp_left_beam_fire` | 1 s | loop | 21 of 99 | 1.03 | 0 s | 4 | Fine | numbers |  |
| `doom_limp_left_beam_end` | 2.8 s | 2.35, 0.45 | 61 of 99 | 0.27 | 1.15 s | 4 | Fine | numbers |  |
| `doom_limp_right_face_open` | 2.5 s | 2.25, 0.25 | 58 of 99 | 0.27 | 1.05 s | 3 | Fine | numbers |  |
| `doom_limp_right_beam_charge` | 8 s | 7.95, 0.05 | 61 of 99 | 0.44 | 1.25 s | 3 | Fine | numbers |  |
| `doom_limp_right_beam_fire` | 1 s | loop | 21 of 99 | 1.03 | 0 s | 3 | Fine | numbers |  |
| `doom_limp_right_beam_end` | 2.8 s | 2.25, 0.55 | 61 of 99 | 0.27 | 1.05 s | 3 | Fine | numbers |  |
| `bowed` | 4 s | loop | 21 of 99 | 0.02 | 0.1 s |  | Fine | numbers |  |
| `always` | 16 s | loop | 21 of 99 | 0.06 | 2.67 s | 42 | Fine | numbers |  |
| `idle` | 16 s | loop | 49 of 99 | 0.02 | 1.5 s |  | Fine | numbers |  |
| `walk` | 8 s | loop | 22 of 99 | 0.05 | 1.5 s | 32 | Fine | numbers |  |
| `weak_start` | 2.5 s | 1.25, 1.15 | 71 of 99 | 0.81 | 0.5 s |  | Fine | numbers |  |
| `weak` | 4 s | loop | 21 of 99 | 0.02 | 0.1 s |  | Fine | numbers |  |
| `weak_end` | 2.5 s | 1.1, 1.3 | 71 of 99 | 0.81 | 0.6 s |  | Fine | numbers |  |
| `phase` | 4.5 s | 3.6, 0.6 | 79 of 99 | 1.65 | 1.77 s |  | Touch up | numbers | no echo |
| `beam_charge` | 12 s | 0.2, 2.3 | 81 of 99 | 2.96 | 1.15 s |  | Fine | numbers |  |
| `beam_fire` | 1 s | loop | 6 of 99 | 1.03 | 0 s |  | Fine | numbers |  |
| `beam_end` | 2.8 s | 0.25, 2.35 | 81 of 99 | 1.13 | 1.43 s |  | Fine | numbers |  |
| `hurt` | 0.9 s | 0.05, 0.85 | 4 of 99 | 0.08 | 0 s | 41 | Fine | numbers |  |
| `weak_hurt` | 0.9 s | 0.05, 0.85 | 4 of 99 | 0.08 | 0 s | 41 | Fine | numbers |  |
| `arm_in_left` | 2.6 s | 0.6, 1.6 | 68 of 99 | 2.21 | 0.47 s |  | Fine | numbers |  |
| `arm_held_left` | 4 s | loop | 24 of 99 | 0.01 | 0 s |  | Fine | numbers |  |
| `arm_out_left` | 2.6 s | 1.45, 0.55 | 67 of 99 | 1.81 | 0.93 s |  | Fine | numbers |  |
| `arm_in_right` | 2.6 s | 0.2, 1.9 | 68 of 99 | 2.87 | 0.5 s |  | Fine | numbers |  |
| `arm_held_right` | 4 s | loop | 24 of 99 | 0.01 | 0 s |  | Fine | numbers |  |
| `arm_out_right` | 2.6 s | 1.8, 0.2 | 67 of 99 | 2.08 | 0.9 s |  | Fine | numbers |  |
| `lightning_wave_left` | 1.5 s | 0.45, 0.8 | 62 of 99 | 2.22 | 0.33 s |  | Touch up | numbers | short for 40 blocks, no echo |
| `lightning_reach_left` | 1.5 s | 0.5, 0.8 | 62 of 99 | 2.22 | 0.42 s |  | Touch up | numbers | short for 40 blocks, no echo |
| `lightning_lift_left` | 0.8 s | 0.5, 0.3 | 66 of 99 | 0.51 | 0.33 s |  | Touch up | numbers | short for 40 blocks, no echo |
| `lightning_down_left` | 2.1 s | 1.75, 0.2 | 66 of 99 | 2.1 | 0.75 s |  | Fine | numbers |  |
| `lightning_again_left` | 0.8 s | 0.45, 0.35 | 69 of 99 | 1.05 | 0.25 s |  | Make anew | numbers | short for 40 blocks, no echo, all bones set off at once |
| `lightning_upbeat_left` | 1.5 s | 1.1, 0.2 | 62 of 99 | 1.19 | 0.65 s |  | Touch up | numbers | short for 40 blocks, no echo |
| `lightning_rise_left` | 0.8 s | 0.5, 0.3 | 65 of 99 | 0.51 | 0.25 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_inward_left` | 0.8 s | 0.35, 0.45 | 55 of 99 | 0.58 | 0.15 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_outward_left` | 0.8 s | 0, 0.8 | 52 of 99 | 0.49 | 0.22 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_last_left_out` | 0.8 s | 0.3, 0.5 | 70 of 99 | 1.42 | 0.28 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_last_left_in` | 0.8 s | 0.3, 0.5 | 67 of 99 | 1.41 | 0.28 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_fade_left` | 3.6 s | 2.75, 0.6 | 69 of 99 | 0.85 | 0.4 s |  | Touch up | numbers | no echo |
| `lightning_wave_right` | 1.5 s | 0.3, 0.95 | 62 of 99 | 2.1 | 0.3 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_reach_right` | 1.5 s | 0.15, 1.15 | 62 of 99 | 2.64 | 0.3 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_lift_right` | 0.8 s | 0.5, 0.3 | 66 of 99 | 0.52 | 0.33 s |  | Touch up | numbers | short for 40 blocks, no echo |
| `lightning_down_right` | 2.1 s | 1.6, 0.35 | 66 of 99 | 1.59 | 0.75 s |  | Fine | numbers |  |
| `lightning_again_right` | 0.8 s | 0.45, 0.35 | 69 of 99 | 1.1 | 0.25 s |  | Make anew | numbers | short for 40 blocks, no echo, all bones set off at once |
| `lightning_upbeat_right` | 1.5 s | 0.3, 0.95 | 62 of 99 | 2.1 | 0.55 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_rise_right` | 0.8 s | 0.5, 0.3 | 65 of 99 | 0.52 | 0.28 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_inward_right` | 0.8 s | 0.35, 0.45 | 55 of 99 | 0.61 | 0.15 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_outward_right` | 0.8 s | 0, 0.8 | 52 of 99 | 0.51 | 0.22 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_last_right_out` | 0.8 s | 0.3, 0.5 | 70 of 99 | 1.54 | 0.28 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_last_right_in` | 0.8 s | 0.3, 0.5 | 67 of 99 | 1.53 | 0.28 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_fade_right` | 3.6 s | 2.85, 0.5 | 69 of 99 | 0.88 | 0.4 s |  | Touch up | numbers | no echo |
| `lightning_hurt` | 0.4 s | 0, 0.4 | 1 of 99 | 0.13 | 0 s | 41 | Fine | numbers |  |
| `spawn` | 2.5 s | 1.9, 0.55 | 49 of 99 | 1.29 | 0.15 s | 5 | Touch up | numbers | all bones set off at once |
| `face_open` | 2.5 s | 0.95, 1.55 | 4 of 99 | 0.02 | 0 s | 42 | Fine | numbers |  |
| `farewell` | 5 s | 0.45, 0.95 | 55 of 99 | 1.44 | 0.6 s | 3 | Fine | numbers |  |
| `death` | 0.9 s | 0.25, 0.65 | 151 of 99 | 0.07 | 0 s | 3 | Touch up | numbers | all bones set off at once |
| `rise` | 4 s | 3.2, 0.05 | 60 of 99 | 1.15 | 1.23 s | 1 | Fine | numbers |  |
| `descend` | 4 s | 3.45, 0.35 | 55 of 99 | 1.38 | 1.67 s | 1 | Fine | numbers |  |
| `false_death` | 6.4 s | 0.15, 0.65 | 231 of 99 | 2.38 | 0.57 s | 3 | Fine | numbers |  |

## Celophane cosmos arm

4.1 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `out_left` | 1.6 s | 0.25, 1.3 | 35 of 80 | 2.63 | 0.32 s |  | Fine | numbers |  |
| `strike_left` | 2.2 s | 1.2, 0.4 | 16 of 80 | 9.3 | 0.1 s |  | Touch up | numbers | all bones set off at once |
| `rest_left` | 2 s | loop | 14 of 80 | 0.71 | 0.55 s |  | Fine | numbers |  |
| `fist_left` | 2.7 s | 1.4, 1.2 | 16 of 80 | 5.48 | 0.28 s |  | Fine | numbers |  |
| `back_left` | 1.7 s | 1.3, 0.35 | 35 of 80 | 3.27 | 0.5 s |  | Touch up | numbers | no echo |
| `out_right` | 1.6 s | 0.25, 1.3 | 35 of 80 | 2.63 | 0.32 s |  | Fine | numbers |  |
| `strike_right` | 2.2 s | 1.1, 0.4 | 16 of 80 | 10.24 | 0.1 s |  | Touch up | numbers | all bones set off at once |
| `rest_right` | 2 s | loop | 14 of 80 | 0.71 | 0.55 s |  | Fine | numbers |  |
| `fist_right` | 2.7 s | 1.4, 1.2 | 16 of 80 | 6.33 | 0.28 s |  | Fine | numbers |  |
| `back_right` | 1.7 s | 1.35, 0.35 | 35 of 80 | 3.27 | 0.5 s |  | Touch up | numbers | no echo |

## Celophane veil

40 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `doom_start` | 3 s | 0.2, 2.45 | 118 of 121 | 2.02 | 1.5 s |  | Fine | numbers |  |
| `doom` | 4 s | loop | 82 of 121 | 0.42 | 0.8 s | 1 | Fine | numbers |  |
| `doom_limp_left` | 4 s | loop | 63 of 121 | 0.42 | 0.95 s | 4 | Fine | numbers |  |
| `doom_limp_right` | 4 s | loop | 63 of 121 | 0.42 | 0.85 s | 3 | Fine | numbers |  |
| `doom_hit_left` | 1.3 s | 0.15, 1.05 | 19 of 121 | 0.6 | 0.1 s | 48 | Fine | numbers |  |
| `doom_last_hit_left` | 1.3 s | 0.15, 1.05 | 19 of 121 | 0.62 | 0.1 s | 48 | Fine | numbers |  |
| `doom_down_left` | 2.2 s | 0.75, 0.3 | 106 of 121 | 2.12 | 0.98 s |  | Fine | numbers |  |
| `doom_down_left_beam` | 2.2 s | 0.75, 0.35 | 106 of 121 | 2.12 | 0.98 s |  | Fine | numbers |  |
| `doom_limp_left_beam_wait` | 4 s | loop | 63 of 121 | 0.42 | 0.95 s | 4 | Fine | numbers |  |
| `doom_hit_right` | 1.3 s | 0.15, 1.05 | 19 of 121 | 0.61 | 0.1 s | 48 | Fine | numbers |  |
| `doom_last_hit_right` | 1.3 s | 0.15, 1.05 | 19 of 121 | 0.63 | 0.1 s | 48 | Fine | numbers |  |
| `doom_down_right` | 2.2 s | 0.8, 0.25 | 105 of 121 | 2.06 | 0.98 s |  | Fine | numbers |  |
| `doom_down_right_beam` | 2.2 s | 0.8, 0.3 | 105 of 121 | 2.06 | 0.98 s |  | Fine | numbers |  |
| `doom_limp_right_beam_wait` | 4 s | loop | 63 of 121 | 0.42 | 0.85 s | 3 | Fine | numbers |  |
| `doom_broken` | 2.5 s | 0.55, 1.75 | 128 of 121 | 2.12 | 0.9 s |  | Fine | numbers |  |
| `doom_broken_left` | 2.5 s | 0.55, 1.75 | 127 of 121 | 2.1 | 0.87 s |  | Fine | numbers |  |
| `doom_broken_right` | 2.5 s | 1.25, 1.05 | 127 of 121 | 2.03 | 0.83 s |  | Fine | numbers |  |
| `doom_hurt` | 0.9 s | 0.05, 0.85 | 2 of 121 | 0.29 | 0 s | 66 | Fine | numbers |  |
| `doom_face_open` | 2.5 s | 0.55, 1.95 | 86 of 121 | 0.42 | 0.7 s | 1 | Fine | numbers |  |
| `doom_beam_charge` | 8 s | 3.85, 4.15 | 89 of 121 | 0.7 | 0.85 s | 1 | Fine | numbers |  |
| `doom_beam_fire` | 1 s | loop | 35 of 121 | 1.68 | 0 s | 1 | Fine | numbers |  |
| `doom_beam_end` | 2.8 s | 0.55, 2.25 | 89 of 121 | 0.42 | 0.85 s | 1 | Fine | numbers |  |
| `doom_limp_left_face_open` | 2.5 s | 0.5, 2 | 67 of 121 | 0.42 | 0.95 s | 4 | Fine | numbers |  |
| `doom_limp_left_beam_charge` | 8 s | 3.75, 4.25 | 70 of 121 | 0.71 | 1.05 s | 4 | Fine | numbers |  |
| `doom_limp_left_beam_fire` | 1 s | loop | 20 of 121 | 1.68 | 0 s | 4 | Fine | numbers |  |
| `doom_limp_left_beam_end` | 2.8 s | 0.5, 2.3 | 70 of 121 | 0.42 | 0.95 s | 4 | Fine | numbers |  |
| `doom_limp_right_face_open` | 2.5 s | 0.5, 2 | 67 of 121 | 0.42 | 0.85 s | 3 | Fine | numbers |  |
| `doom_limp_right_beam_charge` | 8 s | 3.7, 4.3 | 70 of 121 | 0.7 | 0.95 s | 3 | Fine | numbers |  |
| `doom_limp_right_beam_fire` | 1 s | loop | 20 of 121 | 1.68 | 0 s | 3 | Fine | numbers |  |
| `doom_limp_right_beam_end` | 2.8 s | 0.5, 2.3 | 70 of 121 | 0.42 | 0.85 s | 3 | Fine | numbers |  |
| `bowed` | 4 s | loop | 45 of 121 | 0.21 | 1.3 s |  | Fine | numbers |  |
| `always` | 16 s | loop | 11 of 121 | 0.11 | 2.67 s | 67 | Fine | numbers |  |
| `idle` | 16 s | loop | 77 of 121 | 0.03 | 1.5 s |  | Fine | numbers |  |
| `walk` | 8 s | loop | 49 of 121 | 0.07 | 1.5 s | 35 | Fine | numbers |  |
| `weak_start` | 2.5 s | 1, 1.3 | 86 of 121 | 1.29 | 0.5 s |  | Fine | numbers |  |
| `weak` | 4 s | loop | 45 of 121 | 0.21 | 1.3 s |  | Fine | numbers |  |
| `weak_end` | 2.5 s | 1.25, 1.05 | 86 of 121 | 1.29 | 0.6 s |  | Fine | numbers |  |
| `phase` | 4.5 s | 2.35, 1.75 | 93 of 121 | 2.24 | 1.77 s |  | Fine | numbers |  |
| `beam_charge` | 12 s | 0.2, 11.7 | 95 of 121 | 2.03 | 0.9 s |  | Fine | numbers |  |
| `beam_fire` | 1 s | loop | 5 of 121 | 1.68 | 0 s |  | Fine | numbers |  |
| `beam_end` | 2.8 s | 2.25, 0.35 | 95 of 121 | 0.98 | 0.9 s |  | Fine | numbers |  |
| `hurt` | 0.9 s | 0.05, 0.85 | 4 of 121 | 0.28 | 0 s | 66 | Fine | numbers |  |
| `weak_hurt` | 0.9 s | 0.05, 0.85 | 4 of 121 | 0.25 | 0 s | 66 | Fine | numbers |  |
| `arm_in_left` | 2.6 s | 0.55, 1.85 | 78 of 121 | 1.58 | 0.5 s |  | Fine | numbers |  |
| `arm_held_left` | 4 s | loop | 24 of 121 | 0.06 | 0.3 s |  | Fine | numbers |  |
| `arm_out_left` | 2.6 s | 1.8, 0.6 | 69 of 121 | 1.18 | 0.95 s |  | Fine | numbers |  |
| `arm_in_right` | 2.6 s | 0.2, 1.85 | 78 of 121 | 2.27 | 0.38 s |  | Fine | numbers |  |
| `arm_held_right` | 4 s | loop | 24 of 121 | 0.06 | 0.3 s |  | Fine | numbers |  |
| `arm_out_right` | 2.6 s | 2.15, 0.2 | 69 of 121 | 2.01 | 1.02 s |  | Fine | numbers |  |
| `lightning_wave_left` | 1.5 s | 0.4, 0.95 | 69 of 121 | 1.64 | 0.52 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_reach_left` | 1.5 s | 0.4, 0.95 | 69 of 121 | 1.64 | 0.45 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_lift_left` | 0.8 s | 0.15, 0.65 | 65 of 121 | 0.69 | 0.23 s |  | Make anew | numbers | short for 40 blocks, no echo, all bones set off at once |
| `lightning_down_left` | 2.1 s | 0.75, 1.2 | 76 of 121 | 1.18 | 0.4 s |  | Fine | numbers |  |
| `lightning_again_left` | 0.8 s | 0.3, 0.5 | 82 of 121 | 2.72 | 0.18 s |  | Make anew | numbers | short for 40 blocks, no echo, all bones set off at once |
| `lightning_upbeat_left` | 1.5 s | 0.5, 0.95 | 69 of 121 | 0.63 | 0.6 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_rise_left` | 0.8 s | 0.15, 0.65 | 64 of 121 | 0.69 | 0.25 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_inward_left` | 0.8 s | 0.35, 0.45 | 68 of 121 | 0.66 | 0.12 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_outward_left` | 0.8 s | 0.6, 0.2 | 65 of 121 | 0.56 | 0.22 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_last_left_out` | 0.8 s | 0.3, 0.5 | 84 of 121 | 1.65 | 0.3 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_last_left_in` | 0.8 s | 0.3, 0.5 | 80 of 121 | 1.57 | 0.3 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_fade_left` | 3.6 s | 0.25, 3.1 | 82 of 121 | 0.82 | 0.43 s |  | Fine | numbers |  |
| `lightning_wave_right` | 1.5 s | 0.35, 1 | 69 of 121 | 1.6 | 0.33 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_reach_right` | 1.5 s | 0.2, 1.15 | 69 of 121 | 2.37 | 0.33 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_lift_right` | 0.8 s | 0.15, 0.65 | 65 of 121 | 0.67 | 0.23 s |  | Make anew | numbers | short for 40 blocks, no echo, all bones set off at once |
| `lightning_down_right` | 2.1 s | 0.75, 1.2 | 76 of 121 | 1.17 | 0.4 s |  | Fine | numbers |  |
| `lightning_again_right` | 0.8 s | 0.3, 0.5 | 82 of 121 | 2.74 | 0.18 s |  | Make anew | numbers | short for 40 blocks, no echo, all bones set off at once |
| `lightning_upbeat_right` | 1.5 s | 0.35, 1 | 69 of 121 | 1.6 | 0.55 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_rise_right` | 0.8 s | 0.15, 0.65 | 64 of 121 | 0.67 | 0.27 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_inward_right` | 0.8 s | 0.35, 0.45 | 68 of 121 | 0.66 | 0.12 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_outward_right` | 0.8 s | 0.6, 0.2 | 65 of 121 | 0.57 | 0.22 s |  | Touch up | numbers | short for 40 blocks, all bones set off at once |
| `lightning_last_right_out` | 0.8 s | 0.3, 0.5 | 84 of 121 | 1.65 | 0.33 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_last_right_in` | 0.8 s | 0.3, 0.5 | 80 of 121 | 1.56 | 0.3 s |  | Touch up | numbers | short for 40 blocks |
| `lightning_fade_right` | 3.6 s | 0.3, 3.05 | 82 of 121 | 0.8 | 0.43 s |  | Fine | numbers |  |
| `lightning_hurt` | 0.4 s | 0, 0.4 | 1 of 121 | 0.35 | 0 s | 66 | Fine | numbers |  |
| `spawn` | 2.5 s | 1.9, 0.55 | 76 of 121 | 2.11 | 0.15 s | 8 | Touch up | numbers | all bones set off at once |
| `face_open` | 2.5 s | 0.95, 1.55 | 4 of 121 | 0.03 | 0 s | 67 | Fine | numbers |  |
| `farewell` | 5 s | 1.2, 2.8 | 56 of 121 | 0.81 | 0.6 s | 24 | Fine | numbers |  |
| `death` | 0.9 s | 0.2, 0.7 | 173 of 121 | 0.08 | 0 s |  | Touch up | numbers | all bones set off at once |
| `rise` | 4 s | 3.25, 0.65 | 87 of 121 | 1.98 | 1.63 s | 1 | Fine | numbers |  |
| `descend` | 4 s | 0, 3.8 | 85 of 121 | 2.99 | 0.83 s |  | Fine | numbers |  |
| `false_death` | 6.4 s | 0.15, 5.05 | 253 of 121 | 0.85 | 0.57 s |  | Fine | numbers |  |

## Celophane veil arm

4.1 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `out_left` | 1.6 s | 0.25, 1.3 | 35 of 80 | 2.62 | 0.32 s |  | Fine | numbers |  |
| `strike_left` | 2.2 s | 0.9, 0.2 | 16 of 80 | 8.44 | 0.1 s |  | Touch up | numbers | no echo, all bones set off at once |
| `rest_left` | 2 s | loop | 14 of 80 | 0.55 | 0.55 s |  | Fine | numbers |  |
| `fist_left` | 2.7 s | 1.4, 1.2 | 16 of 80 | 5.38 | 0.28 s |  | Fine | numbers |  |
| `back_left` | 1.7 s | 1.3, 0.35 | 35 of 80 | 3.26 | 0.5 s |  | Touch up | numbers | no echo |
| `out_right` | 1.6 s | 0.25, 1.3 | 35 of 80 | 2.62 | 0.32 s |  | Fine | numbers |  |
| `strike_right` | 2.2 s | 0.9, 0.2 | 16 of 80 | 8.56 | 0.1 s |  | Touch up | numbers | no echo, all bones set off at once |
| `rest_right` | 2 s | loop | 14 of 80 | 0.55 | 0.55 s |  | Fine | numbers |  |
| `fist_right` | 2.7 s | 1.4, 1.2 | 16 of 80 | 5.49 | 0.28 s |  | Fine | numbers |  |
| `back_right` | 1.7 s | 1.3, 0.35 | 35 of 80 | 3.26 | 0.5 s |  | Touch up | numbers | no echo |

## Frater

3 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 12 s | loop | 30 of 93 | 0.07 | 0 s |  | Fine | numbers |  |
| `watched` | 1 s | loop | 0 of 93 | 0 | 0 s | 20 | Fine | numbers |  |
| `walk` | 4 s | loop | 36 of 93 | 0.02 | 0 s | 15 | Fine | numbers |  |
| `vanish` | 0.7 s | 0.05, 0.1 | 28 of 93 | 0.3 | 0 s | 7 | Fine | film | folds up and is gone; quick on purpose |
| `appear` | 0.9 s | 0.05, 0.2 | 28 of 93 | 0.15 | 0 s | 7 | Fine | film | quick on purpose |
| `gesture` | 4 s | 0, 2.9 | 29 of 93 | 1.26 | 0 s | 16 | Touch up | film | both hands go up alike in 0.3 s and stay there like a doll's |
| `behind` | 3 s | 0, 2 | 2 of 93 | 0.2 | 0 s | 20 | Fine | numbers |  |
| `spawn` | 2.5 s | 0.05, 0.65 | 28 of 93 | 0.43 | 0 s | 7 | Fine | film | unfolds like a page, nobody else could do it |
| `hurt` | 0.45 s | 0, 0.45 | 6 of 93 | 1.06 | 0 s | 17 | Fine | film | only the ring in his face answers |
| `weak` | 6 s | loop | 12 of 93 | 0.02 | 0 s | 13 | Fine | numbers |  |
| `phase` | 1.5 s | 0.1, 0.55 | 7 of 93 | 3.21 | 0.65 s | 17 | Touch up | film | the mask flips up at once, and the rest of him doesn't notice |
| `death` | 3 s | 1.25, 1.35 | 49 of 93 | 1.24 | 0.26 s | 5 | Fine | film | falls apart and leaves the robe |
| `idle_1` | 12 s | loop | 30 of 93 | 0.07 | 0 s |  | Fine | numbers |  |
| `watched_1` | 1 s | loop | 0 of 93 | 0 | 0 s | 17 | Fine | numbers |  |
| `walk_1` | 4 s | loop | 36 of 93 | 0.02 | 0 s | 13 | Fine | numbers |  |
| `weak_1` | 6 s | loop | 12 of 93 | 0.01 | 0 s | 12 | Fine | numbers |  |
| `vanish_1` | 0.7 s | 0.05, 0.1 | 28 of 93 | 0.3 | 0 s | 5 | Fine | numbers | not filmed, made like `vanish` |
| `appear_1` | 0.9 s | 0.05, 0.2 | 28 of 93 | 0.15 | 0 s | 5 | Fine | numbers | not filmed, made like `appear` |
| `gesture_1` | 4 s | 0, 2.9 | 29 of 93 | 1.26 | 0 s | 16 | Touch up | numbers | not filmed, made like `gesture` |
| `hurt_1` | 0.45 s | 0, 0.45 | 5 of 93 | 0.91 | 0 s | 17 | Fine | numbers | not filmed, made like `hurt` |
| `death_1` | 3 s | 1.15, 1.25 | 51 of 93 | 2.92 | 0.36 s | 5 | Fine | numbers |  |
| `weak_start` | 1 s | 0.5, 0.5 | 47 of 93 | 0.84 | 0 s | 13 | Fine | film | the mask slides off its place |
| `weak_end` | 1 s | 0.45, 0.55 | 47 of 93 | 0.84 | 0 s | 13 | Touch up | numbers | all bones set off at once |
| `weak_hurt` | 0.45 s | 0, 0.45 | 6 of 93 | 1.06 | 0 s | 17 | Fine | numbers |  |
| `weak_start_1` | 1 s | 0.5, 0.5 | 47 of 93 | 0.84 | 0 s | 12 | Fine | numbers | not filmed, made like `weak_start` |
| `weak_end_1` | 1 s | 0.45, 0.55 | 47 of 93 | 0.84 | 0 s | 12 | Touch up | numbers | all bones set off at once |
| `weak_hurt_1` | 0.45 s | 0, 0.45 | 6 of 93 | 1.06 | 0 s | 17 | Fine | numbers |  |

## Frater brother

3.5 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 12 s | loop | 27 of 77 | 0.01 | 1.5 s |  | Fine | numbers |  |
| `watched` | 1 s | loop | 0 of 77 | 0 | 0 s | 16 | Fine | numbers |  |
| `walk` | 4 s | loop | 27 of 77 | 0.01 | 0.5 s |  | Fine | numbers |  |
| `vanish` | 0.7 s | 0, 0.05 | 11 of 77 | 0 | 0 s | 10 | Touch up | numbers | short for 3.5 blocks, all bones set off at once |
| `appear` | 0.9 s | 0, 0.05 | 11 of 77 | 0 | 0 s | 10 | Touch up | numbers | all bones set off at once |
| `gesture` | 4 s | 1.1, 2.9 | 7 of 77 | 0.83 | 0.6 s | 16 | Fine | numbers |  |
| `spawn` | 2.5 s | 0, 0.05 | 12 of 77 | 0 | 0 s | 10 | Touch up | numbers | all bones set off at once |
| `hurt` | 0.45 s | 0, 0.05 | 1 of 77 | 0 | 0 s | 16 | Fine | numbers |  |
| `weak` | 6 s | loop | 1 of 77 | 0 | 0 s | 16 | Fine | numbers |  |
| `phase` | 1.5 s | 0.55, 0.35 | 2 of 77 | 0.09 | 0 s | 16 | Touch up | numbers | no echo |
| `death` | 3 s | 0.65, 0.05 | 12 of 77 | 11.17 | 0 s | 10 | Touch up | numbers | all bones set off at once |
| `idle_1` | 12 s | loop | 27 of 77 | 0.01 | 1.5 s |  | Fine | numbers |  |
| `walk_1` | 4 s | loop | 27 of 77 | 0.01 | 0.5 s |  | Fine | numbers |  |
| `hurt_1` | 0.5 s | 0, 0.5 | 32 of 77 | 1.61 | 0 s |  | Fine | numbers |  |
| `idle_2` | 12 s | loop | 27 of 77 | 0.01 | 1.5 s |  | Fine | numbers |  |
| `walk_2` | 4 s | loop | 27 of 77 | 0.01 | 0.5 s |  | Fine | numbers |  |
| `hurt_2` | 0.5 s | 0, 0.35 | 33 of 77 | 3.48 | 0 s |  | Fine | numbers |  |
| `idle_3` | 12 s | loop | 27 of 77 | 0.01 | 1.5 s |  | Fine | numbers |  |
| `walk_3` | 4 s | loop | 27 of 77 | 0.01 | 0.5 s |  | Fine | numbers |  |
| `hurt_3` | 0.5 s | 0, 0.35 | 33 of 77 | 5.02 | 0 s |  | Fine | numbers |  |
| `break` | 1.2 s | 0.1, 0.95 | 22 of 77 | 0.68 | 0 s | 10 | Touch up | numbers | all bones set off at once |
| `gone` | 1 s | loop | 0 of 77 | 0 | 0 s | 16 | Fine | numbers |  |
| `return` | 1.5 s | 0.15, 1.3 | 22 of 77 | 0.55 | 0 s | 10 | Touch up | numbers | all bones set off at once |

## Frater mirror

2 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 12 s | loop | 4 of 35 | 0.62 | 0 s |  | Touch up | numbers | only 4 bones move while it stands |
| `watched` | 1 s | loop | 0 of 35 | 0 | 0 s | 2 | Fine | numbers |  |
| `walk` | 4 s | loop | 3 of 35 | 0.01 | 0 s |  | Fine | numbers |  |
| `vanish` | 0.7 s | 0, 0.05 | 15 of 35 | 0 | 0 s |  | Touch up | numbers | all bones set off at once |
| `appear` | 0.9 s | 0, 0.05 | 15 of 35 | 0 | 0 s |  | Touch up | numbers | all bones set off at once |
| `gesture` | 4 s | 1.35, 2.65 | 7 of 35 | 1.42 | 0.6 s |  | Fine | numbers |  |
| `spawn` | 2.5 s | 0, 0.05 | 15 of 35 | 0 | 0 s |  | Touch up | numbers | all bones set off at once |
| `hurt` | 0.45 s | 0, 0.45 | 3 of 35 | 1.23 | 0 s | 3 | Fine | numbers |  |
| `weak` | 6 s | loop | 1 of 35 | 0 | 0 s |  | Fine | numbers |  |
| `phase` | 1.5 s | 0.35, 0.9 | 1 of 35 | 0.43 | 0 s | 2 | Fine | numbers |  |
| `death` | 3 s | 0.6, 0.3 | 26 of 35 | 0.18 | 0 s |  | Touch up | numbers | all bones set off at once |
| `break` | 1.2 s | 0.35, 0.7 | 9 of 35 | 0.88 | 0 s |  | Touch up | numbers | all bones set off at once |
| `gone` | 1 s | loop | 0 of 35 | 0 | 0 s | 3 | Fine | numbers |  |
| `return` | 1.5 s | 0.2, 1 | 8 of 35 | 0.76 | 0 s |  | Touch up | numbers | all bones set off at once |
| `idle_1` | 12 s | loop | 4 of 35 | 0.62 | 0 s |  | Touch up | numbers | only 4 bones move while it stands |
| `walk_1` | 4 s | loop | 3 of 35 | 0.01 | 0 s |  | Fine | numbers |  |
| `hurt_1` | 0.5 s | 0, 0.35 | 11 of 35 | 2.63 | 0 s |  | Fine | numbers |  |
| `idle_2` | 12 s | loop | 4 of 35 | 0.62 | 0 s |  | Touch up | numbers | only 4 bones move while it stands |
| `walk_2` | 4 s | loop | 3 of 35 | 0.01 | 0 s |  | Fine | numbers |  |
| `hurt_2` | 0.5 s | 0, 0.35 | 11 of 35 | 4.15 | 0 s |  | Fine | numbers |  |
| `idle_3` | 12 s | loop | 4 of 35 | 0.62 | 0 s |  | Touch up | numbers | only 4 bones move while it stands |
| `walk_3` | 4 s | loop | 3 of 35 | 0.01 | 0 s |  | Fine | numbers |  |
| `hurt_3` | 0.5 s | 0, 0.35 | 11 of 35 | 4.57 | 0 s |  | Fine | numbers |  |

## Morwenna

7 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 8 s | loop | 42 of 76 | 0.02 | 0.75 s |  | Fine | numbers |  |
| `walk` | 6 s | loop | 49 of 76 | 0.34 | 1.25 s |  | Fine | numbers |  |
| `spawn` | 2.5 s | 0.8, 1.35 | 30 of 76 | 1.19 | 1.4 s | 14 | Fine | film | the pool, the hands, the crown, then she |
| `sink` | 0.8 s | 0.6, 0.15 | 26 of 76 | 4.84 | 0.25 s |  | Touch up | film | 8 blocks gone in 0.6 s; good idea, but the hair and crown should be dragged after her |
| `rise` | 1 s | 0.35, 0.5 | 14 of 76 | 4.43 | 0 s |  | Touch up | film | she jumps into standing at the end; the sun arriving first is good |
| `hurt` | 0.5 s | 0.05, 0.45 | 31 of 76 | 3.28 | 0 s | 9 | Touch up | film | the crown and both arms jerk; head and shoulders are enough |
| `weak_start` | 1 s | 0.3, 0.6 | 68 of 76 | 0.96 | 0.2 s |  | Fine | film | sinks to her knees, legible |
| `weak` | 4 s | loop | 42 of 76 | 0.03 | 0.6 s |  | Fine | numbers |  |
| `weak_hurt` | 0.5 s | 0.05, 0.45 | 22 of 76 | 1.29 | 0 s |  | Touch up | numbers | a jerk of 0.5 s for 7 blocks |
| `weak_end` | 1 s | 0.4, 0.4 | 68 of 76 | 0.96 | 0.15 s |  | Touch up | numbers | all bones set off at once |
| `dance_start` | 1 s | 0.9, 0.1 | 52 of 76 | 1.13 | 0.55 s |  | Fine | film | the example of docs/animation.md |
| `dance` | 1.6 s | loop | 45 of 76 | 1.09 | 0.15 s |  | Fine | film | the example of docs/animation.md |
| `dance_end` | 1.2 s | 0.6, 0.6 | 52 of 76 | 2.13 | 0.05 s |  | Fine | film | the example of docs/animation.md |
| `revive_start` | 0.6 s | 0.3, 0.3 | 43 of 76 | 0.82 | 0 s |  | Touch up | film | everything sets off at once and the sun hops off her back |
| `revive` | 1.6 s | loop | 37 of 76 | 0.63 | 0 s |  | Fine | numbers |  |
| `revive_end` | 0.6 s | 0.1, 0.5 | 43 of 76 | 2.61 | 0.3 s |  | Make anew | film | the arms are flung up in 0.1 s without any wind-up, and she is standing again at once |
| `phase` | 2.4 s | 1.05, 1.25 | 40 of 76 | 2.71 | 0.25 s | 9 | Fine | film | folds in and opens; the sun swells after her hands |
| `death` | 3 s | 2.6, 0.25 | 41 of 76 | 1.81 | 1.05 s | 6 | Fine | numbers |  |
| `shut` | 1 s | loop | 0 of 76 | 0 | 0 s | 27 | Fine | numbers |  |

## Morwenna beast

6.4 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 16 s | loop | 69 of 80 | 5.05 | 0.07 s |  | Fine | film | a twitch runs into the next, with a tremble between them |
| `walk` | 5.6 s | loop | 66 of 80 | 3.7 | 0.23 s |  | Fine | numbers | toe planted at 2.35 blocks/s, gown follows the knee, hips and chest turn against each other |
| `run` | 3.2 s | loop | 66 of 80 | 3.65 | 0.1 s |  | Fine | numbers | toe planted at 7.2 blocks/s, with both feet in the air between steps |
| `swipe_right` | 1.1 s | 0.55, 0.5 | 69 of 80 | 13.92 | 0.03 s |  | Fine | film | the crescent beside her head shows its broad side |
| `swipe_left` | 1.1 s | 0.9, 0.2 | 69 of 80 | 14.85 | 0.03 s |  | Fine | numbers | not filmed, mirror of `swipe_right` |
| `swipe_right_follow` | 0.9 s | 0.4, 0.5 | 69 of 80 | 13.77 | 0.1 s |  | Fine | numbers | not filmed, mirror of `swipe_left_follow` |
| `swipe_left_follow` | 0.9 s | 0.7, 0.2 | 69 of 80 | 14.86 | 0.08 s |  | Fine | film | begins where the right swipe ends |
| `swipe_both` | 1.3 s | 0.65, 0.55 | 69 of 80 | 14.68 | 0.1 s |  | Fine | numbers | not filmed, made like `swipe_both_follow_left` |
| `swipe_both_follow` | 1.1 s | 0.05, 0.95 | 69 of 80 | 15.08 | 0.05 s |  | Fine | numbers | not filmed, made like `swipe_both_follow_left` |
| `swipe_both_follow_left` | 1.1 s | 0.05, 0.95 | 69 of 80 | 15.22 | 0.08 s |  | Fine | film | begins where the left swipe ends |
| `dive` | 0.8 s | 0.3, 0.5 | 68 of 80 | 6.97 | 0.1 s |  | Make anew | numbers | short for 6.4 blocks, no echo, all bones set off at once |
| `rise` | 1.6 s | 0.15, 1.45 | 68 of 80 | 6 | 0.4 s |  | Fine | numbers |  |
| `uppercut` | 1.2 s | 0.05, 1.1 | 68 of 80 | 10.68 | 0.18 s |  | Touch up | numbers | short for 6.4 blocks, all bones set off at once |
| `pool_swipe` | 1.3 s | 0.3, 0.9 | 70 of 80 | 13.35 | 0.28 s |  | Touch up | numbers | short for 6.4 blocks |
| `portal_dash` | 1.1 s | 0.6, 0.45 | 67 of 80 | 6.9 | 0.47 s |  | Fine | numbers |  |
| `volley` | 2.2 s | 1.15, 1 | 69 of 80 | 11.97 | 0.07 s |  | Touch up | numbers | all bones set off at once |
| `prayer` | 12 s | loop | 50 of 80 | 2.36 | 0.35 s |  | Fine | numbers |  |
| `weak` | 8 s | loop | 55 of 80 | 1.96 | 0.28 s |  | Fine | numbers |  |
| `weak_start` | 0.8 s | 0.35, 0.45 | 66 of 80 | 4.29 | 0.2 s |  | Touch up | numbers | short for 6.4 blocks |
| `weak_end` | 1 s | 0.85, 0.15 | 66 of 80 | 4.27 | 0.53 s |  | Fine | numbers |  |
| `hurt` | 0.35 s | 0.05, 0.15 | 2 of 80 | 3.76 | 0 s | 65 | Touch up | numbers | a jerk of 0.35 s for 6.4 blocks |
| `death` | 3.2 s | 0.8, 2.4 | 67 of 80 | 4.8 | 0.23 s |  | Fine | numbers |  |
| `spawn` | 1.6 s | 0.15, 1.45 | 68 of 80 | 6 | 0.4 s |  | Fine | numbers |  |

## Morwenna nun

1.7 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 4 s | loop | 7 of 21 | 0.06 | 0 s |  | Fine | numbers |  |
| `walk` | 2 s | loop | 10 of 21 | 0.25 | 0.08 s |  | Fine | numbers |  |
| `cast` | 1.2 s | 0.4, 0.8 | 10 of 21 | 2.97 | 0.05 s |  | Touch up | numbers | all bones set off at once |
| `cast_hold` | 2 s | loop | 7 of 21 | 0.11 | 0 s |  | Fine | numbers |  |
| `hurt` | 0.4 s | 0, 0.4 | 8 of 21 | 3.11 | 0 s |  | Fine | numbers |  |
| `death` | 0.9 s | 0.15, 0.5 | 16 of 21 | 1.89 | 0 s |  | Touch up | numbers | all bones set off at once |
| `revive` | 1.5 s | 0.55, 0.3 | 16 of 21 | 1.91 | 0 s |  | Touch up | numbers | all bones set off at once |

## Ondine

6.5 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 4.8 s | loop | 53 of 100 | 0.49 | 0.6 s |  | Fine | numbers |  |
| `walk` | 1.6 s | loop | 45 of 100 | 0.59 | 0.1 s |  | Fine | numbers |  |
| `hover` | 3.2 s | loop | 55 of 100 | 0.65 | 0.3 s |  | Fine | numbers |  |
| `fly` | 2.4 s | loop | 54 of 100 | 0.83 | 0.2 s |  | Fine | numbers |  |
| `takeoff` | 1.2 s | 0.35, 0.7 | 33 of 100 | 1.33 | 0.5 s | 5 | Fine | film |  |
| `land` | 1.2 s | 0.45, 0.75 | 35 of 100 | 0.52 | 0.15 s | 5 | Fine | film |  |
| `pose_tail_bite` | 0.5 s | 0.45, 0.05 | 12 of 100 | 1.6 | 0 s | 29 | Touch up | numbers | 0.5 s and only the tail |
| `pose_tail_reach` | 0.5 s | 0.45, 0.05 | 12 of 100 | 2.06 | 0 s | 29 | Touch up | film | only the tail moves; her hips and shoulders should throw it |
| `pose_tail_swallow` | 1.6 s | 0, 0.4 | 19 of 100 | 0.15 | 0 s | 29 | Touch up | numbers | all bones set off at once |
| `pose_shroud` | 1 s | 0.5, 0.5 | 36 of 100 | 1.62 | 0.5 s | 10 | Fine | film | the wings close one behind the other, very legible |
| `spawn` | 2.5 s | 0.5, 1.05 | 49 of 100 | 4.85 | 0.25 s |  | Fine | film | the cocoon with the two eyes opens into her; the best arrival of all |
| `hurt` | 0.45 s | 0.1, 0.25 | 30 of 100 | 2.96 | 0 s | 21 | Touch up | film | wings and tail jerk at once |
| `weak` | 3.6 s | loop | 21 of 100 | 0.08 | 0.1 s |  | Fine | numbers |  |
| `phase` | 1.5 s | 0.5, 0.9 | 54 of 100 | 1.59 | 0.65 s |  | Touch up | film | the burst is good, the crouch before it is hardly visible |
| `death` | 3 s | 1.85, 0.85 | 71 of 100 | 1.14 | 1.75 s |  | Fine | film | wings first, then she, the tail last |
| `weak_hurt` | 0.45 s | 0.1, 0.3 | 30 of 100 | 1.61 | 0 s | 21 | Touch up | numbers | a jerk of 0.45 s for 6.5 blocks |

## Creeper diamond

2.7 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 5 s | loop | 3 of 38 | 0.72 | 0 s |  | Touch up | numbers | only 3 bones move while it stands |
| `walk` | 0.85 s | loop | 17 of 38 | 2.6 | 0.22 s |  | Fine | numbers |  |
| `attack` | 0.45 s | 0.15, 0.3 | 14 of 38 | 3.08 | 0.1 s |  | Touch up | numbers | short for 2.7 blocks |
| `hurt` | 0.4 s | 0.05, 0.35 | 6 of 38 | 1.28 | 0.04 s |  | Fine | numbers |  |
| `death` | 0.9 s | 0.5, 0.4 | 17 of 38 | 1.87 | 0.45 s |  | Fine | numbers |  |
| `cinder_spit` | 1.8 s | 0.75, 0.05 | 17 of 38 | 7.05 | 0.52 s |  | Touch up | numbers | no echo |
| `cinder_dash` | 2.5 s | 0.85, 1 | 16 of 38 | 3.76 | 0.9 s |  | Fine | numbers |  |
| `lesser_fissure` | 2.5 s | 0.7, 0.1 | 16 of 38 | 6.57 | 0.8 s |  | Touch up | numbers | no echo |
| `swell` | 1.5 s | 1.2, 0.15 | 6 of 38 | 1.41 | 1.19 s |  | Fine | numbers |  |
| `burnt_out` | 1.6 s | loop | 2 of 38 | 0.12 | 0 s | 1 | Fine | numbers |  |

## Creeper gold

2 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 4.6 s | loop | 3 of 37 | 1.17 | 0 s |  | Touch up | numbers | only 3 bones move while it stands |
| `walk` | 0.9 s | loop | 16 of 37 | 3.04 | 0.51 s |  | Fine | numbers |  |
| `attack` | 0.45 s | 0.15, 0.3 | 13 of 37 | 3.67 | 0.1 s |  | Touch up | numbers | short for 2 blocks |
| `hurt` | 0.4 s | 0.05, 0.35 | 5 of 37 | 1.46 | 0 s | 1 | Fine | numbers |  |
| `death` | 0.9 s | 0.35, 0.55 | 16 of 37 | 2.08 | 0.45 s |  | Fine | numbers |  |
| `cinder_spit` | 1.8 s | 0.95, 0.05 | 16 of 37 | 7.65 | 0.52 s |  | Touch up | numbers | no echo |
| `cinder_dash` | 2.5 s | 0.1, 1.05 | 15 of 37 | 4.18 | 0.9 s |  | Fine | numbers |  |
| `lesser_fissure` | 2.5 s | 0, 0.1 | 15 of 37 | 8.09 | 0.8 s |  | Touch up | numbers | no echo |
| `swell` | 1.5 s | 1.25, 0.15 | 5 of 37 | 0.93 | 1.19 s |  | Fine | numbers |  |
| `burnt_out` | 1.6 s | loop | 2 of 37 | 0.08 | 0 s |  | Fine | numbers |  |

## Creeper iron

2.2 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 4 s | loop | 5 of 38 | 1.91 | 1.12 s |  | Touch up | numbers | only 5 bones move while it stands |
| `walk` | 0.8 s | loop | 18 of 38 | 2.18 | 0.27 s | 1 | Fine | numbers |  |
| `attack` | 0.45 s | 0.15, 0.3 | 14 of 38 | 3.84 | 0.1 s | 2 | Touch up | numbers | short for 2.2 blocks |
| `hurt` | 0.4 s | 0, 0.4 | 6 of 38 | 1.2 | 0.04 s |  | Fine | numbers |  |
| `death` | 0.9 s | 0.45, 0.45 | 17 of 38 | 1.71 | 0.45 s |  | Fine | numbers |  |
| `cinder_spit` | 1.8 s | 0.45, 0.05 | 17 of 38 | 6.37 | 0.52 s |  | Touch up | numbers | no echo |
| `cinder_dash` | 2.5 s | 0.85, 1.05 | 16 of 38 | 4.55 | 0.9 s |  | Fine | numbers |  |
| `lesser_fissure` | 2.5 s | 0.75, 1.05 | 16 of 38 | 5.98 | 0.8 s |  | Fine | numbers |  |
| `swell` | 1.5 s | 1.1, 0.15 | 6 of 38 | 1.33 | 1.19 s |  | Fine | numbers |  |
| `burnt_out` | 1.6 s | loop | 2 of 38 | 0.11 | 0 s | 1 | Fine | numbers |  |

## Creeper leather

1.7 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 3.4 s | loop | 3 of 37 | 1.85 | 0 s |  | Touch up | numbers | only 3 bones move while it stands |
| `walk` | 0.66 s | loop | 16 of 37 | 2.52 | 0.36 s |  | Fine | numbers |  |
| `attack` | 0.45 s | 0.15, 0.3 | 12 of 37 | 3.86 | 0.1 s |  | Touch up | numbers | short for 1.7 blocks |
| `hurt` | 0.4 s | 0.05, 0.35 | 5 of 37 | 1.72 | 0 s | 1 | Fine | numbers |  |
| `death` | 0.9 s | 0.4, 0.5 | 16 of 37 | 2.13 | 0.45 s |  | Fine | numbers |  |
| `cinder_spit` | 1.8 s | 0.95, 0.05 | 16 of 37 | 9.54 | 0.52 s |  | Touch up | numbers | no echo |
| `cinder_dash` | 2.5 s | 0.1, 1.05 | 15 of 37 | 4.68 | 0.9 s |  | Fine | numbers |  |
| `lesser_fissure` | 2.5 s | 0.05, 0.05 | 15 of 37 | 9.64 | 0.8 s |  | Touch up | numbers | no echo |
| `swell` | 1.5 s | 1.25, 0.15 | 5 of 37 | 1.21 | 1.19 s |  | Fine | numbers |  |
| `burnt_out` | 1.6 s | loop | 2 of 37 | 0.11 | 0 s |  | Fine | numbers |  |

## Creeper nether star

8 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 8 s | loop | 31 of 41 | 1.76 | 1.39 s |  | Fine | numbers |  |
| `walk` | 1.9 s | loop | 31 of 41 | 2.91 | 0.15 s |  | Fine | numbers |  |
| `magma_breath` | 4.3 s | 1.2, 2.75 | 31 of 41 | 3.49 | 0.31 s |  | Fine | film | the head goes back and the fan follows its sweep |
| `fissure` | 2.5 s | 1.35, 0.1 | 31 of 41 | 6.87 | 0.07 s |  | Touch up | film | the slam is good, but it goes back at once; let the hands stay in the ground for a moment |
| `lunge` | 2.5 s | 1.45, 1 | 30 of 41 | 3.32 | 0.16 s |  | Fine | film | crouches, leaps, lands with its whole weight |
| `spawn` | 2.5 s | 2, 0.35 | 31 of 41 | 1.89 | 0.4 s |  | Fine | numbers |  |
| `cataclysm` | 3 s | 1.85, 0.15 | 31 of 41 | 4.41 | 0.25 s |  | Fine | film | the chest dips, then heaves both arms high and wide before the fall |
| `burnout` | 3.2 s | loop | 31 of 41 | 0.23 | 0.12 s |  | Fine | film | the spent chest still heaves under the hanging jaw |
| `crawl` | 3.2 s | loop | 31 of 41 | 0.42 | 0.2 s |  | Fine | film | the front claws drag with the weight of the head |
| `headbutt` | 2.3 s | 0.9, 1.4 | 31 of 41 | 2.7 | 0.27 s |  | Fine | film | rears above both forefeet and drops jaw and hands together at 1.1 s |
| `pulse` | 2 s | 1.45, 0.2 | 31 of 41 | 2.77 | 0.16 s |  | Fine | film | the ribs arch over the heels and the hands fall through the smoke |
| `ember_spit` | 2.6 s | 1.3, 1.3 | 31 of 41 | 2.04 | 0.25 s |  | Fine | film | plants a hand wide and lifts the jaw between the three launches |
| `enrage` | 2.4 s | 0.85, 1.55 | 31 of 41 | 3.41 | 0.2 s |  | Fine | film | the whole front opens, hands reaching past each other as the jaw sweeps round |
| `relight` | 2.75 s | 1.05, 1.6 | 31 of 41 | 1.48 | 0.77 s |  | Fine | film | leans out of a cold crouch and turns back through the rising flame |
| `hurt` | 1.55 s | 0.1, 1.45 | 31 of 41 | 1.36 | 0.09 s |  | Fine | film | the arm buckles into a step and the opposite shoulder takes up the recoil |
| `death` | 4 s | 2.35, 0.45 | 31 of 41 | 1.81 | 0.35 s |  | Fine | film | the legs give way in turn, the last breath fails and the open jaw stays on the ground |
| `swell` | 1.5 s | 0, 0.05 | 1 of 41 | 0 | 0 s | 27 | Fine | numbers |  |

## Creeper netherite

5.7 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 6 s | loop | 30 of 41 | 0.93 | 3.65 s |  | Fine | numbers |  |
| `walk` | 1.3 s | loop | 30 of 41 | 2.3 | 0.08 s |  | Fine | numbers |  |
| `magma_breath` | 4.3 s | 1.25, 2.8 | 30 of 41 | 2.34 | 0.51 s |  | Fine | numbers |  |
| `fissure` | 2.5 s | 1.35, 1 | 30 of 41 | 4.31 | 0.08 s |  | Touch up | numbers | all bones set off at once |
| `lunge` | 2.5 s | 1.4, 1 | 29 of 41 | 3.98 | 0.17 s |  | Touch up | numbers | all bones set off at once |
| `spawn` | 2.5 s | 1.3, 1.1 | 30 of 41 | 1.45 | 0.42 s |  | Fine | numbers |  |
| `cataclysm` | 3 s | 1.8, 0.2 | 30 of 41 | 3.05 | 0.2 s |  | Fine | film | the hind legs spring last, throwing the shoulders wide above the blast |
| `burnout` | 2.4 s | loop | 30 of 41 | 0.17 | 0.14 s |  | Fine | film | even at rest the head swings between the planted arms |
| `crawl` | 2.4 s | loop | 30 of 41 | 0.52 | 0.17 s |  | Fine | film | drags the left fist towards the fire |
| `headbutt` | 1.9 s | 0.75, 1.15 | 30 of 41 | 2.91 | 0.13 s |  | Fine | film | the hips sink, the neck folds and the leading fist plants with the low blow at 0.9 s |
| `pulse` | 1.95 s | 1.45, 0.15 | 30 of 41 | 2.16 | 0.12 s |  | Fine | film | one arm sweeps back past the rising jaw, both catch the weight at the ring |
| `ember_spit` | 2.4 s | 1.3, 1.1 | 30 of 41 | 1.49 | 0.21 s |  | Fine | film | braces on a forward hand and turns the chin through the volley |
| `enrage` | 2.1 s | 1.35, 0.75 | 30 of 41 | 1.91 | 0.25 s |  | Fine | film | the fire draws one arm high above the other, then the ribs fall with the fist |
| `relight` | 2.5 s | 0.95, 1.45 | 30 of 41 | 1.68 | 0.51 s |  | Fine | film | the first spark lifts the ribs, then the hand follows the rising fire |
| `hurt` | 1.25 s | 0.1, 1.15 | 30 of 41 | 1.46 | 0.1 s |  | Fine | film | a backward step catches the shrug and the head rolls back over the shoulder |
| `death` | 3.4 s | 2.05, 0.55 | 30 of 41 | 1.69 | 0.33 s |  | Fine | film | tries to breathe again, rolls onto its right side and settles in the smoke |
| `swell` | 1.5 s | 0, 0.05 | 1 of 41 | 0 | 0 s | 24 | Fine | numbers |  |

## Enderman diamond

4 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 10 s | loop | 2 of 55 | 0.28 | 0 s |  | Touch up | numbers | only 2 bones move while it stands |
| `walk` | 0.85 s | loop | 20 of 55 | 1.62 | 0.17 s |  | Fine | numbers |  |
| `run` | 0.76 s | loop | 21 of 55 | 2.28 | 0.15 s |  | Fine | numbers |  |
| `attack` | 0.55 s | 0.2, 0.35 | 8 of 55 | 7.94 | 0.04 s |  | Make anew | numbers | short for 4 blocks, no echo, all bones set off at once |
| `hurt` | 0.35 s | 0, 0.35 | 6 of 55 | 2.29 | 0 s |  | Fine | numbers |  |
| `death` | 0.9 s | 0, 0.9 | 15 of 55 | 3.29 | 0.55 s |  | Fine | numbers |  |
| `angry` | 1.6 s | loop | 4 of 55 | 0.18 | 0 s | 1 | Fine | numbers |  |
| `carry` | 1 s | loop | 0 of 55 | 0 | 0 s | 1 | Fine | numbers |  |
| `rift_step` | 2.2 s | 0.05, 0.75 | 6 of 55 | 6.61 | 0.7 s |  | Fine | numbers |  |
| `stray_orb` | 1.8 s | 0.95, 0.85 | 5 of 55 | 4.84 | 0.2 s |  | Fine | numbers |  |
| `glance` | 2.9 s | 0.15, 1.5 | 10 of 55 | 1.64 | 0.12 s |  | Touch up | numbers | all bones set off at once |
| `undertow` | 2.1 s | 1.45, 0.65 | 8 of 55 | 3.89 | 0 s |  | Touch up | numbers | all bones set off at once |

## Enderman gold

3.1 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 6.5 s | loop | 4 of 46 | 0.39 | 0 s |  | Touch up | numbers | only 4 bones move while it stands |
| `walk` | 0.7 s | loop | 20 of 46 | 2.05 | 0.14 s |  | Fine | numbers |  |
| `run` | 0.65 s | loop | 21 of 46 | 2.99 | 0.13 s |  | Fine | numbers |  |
| `attack` | 0.55 s | 0.2, 0.35 | 5 of 46 | 10.28 | 0.04 s |  | Touch up | numbers | short for 3.1 blocks, no echo |
| `hurt` | 0.35 s | 0, 0.35 | 4 of 46 | 1.56 | 0 s |  | Fine | numbers |  |
| `death` | 0.9 s | 0, 0.9 | 13 of 46 | 2.3 | 0.55 s |  | Fine | numbers |  |
| `angry` | 1.6 s | loop | 4 of 46 | 0.22 | 0 s | 1 | Fine | numbers |  |
| `carry` | 1 s | loop | 0 of 46 | 0 | 0 s | 1 | Fine | numbers |  |

## Enderman iron

3.5 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 8 s | loop | 3 of 50 | 0.16 | 0 s |  | Touch up | numbers | only 3 bones move while it stands |
| `walk` | 0.73 s | loop | 19 of 50 | 1.85 | 0.15 s | 1 | Fine | numbers |  |
| `run` | 0.67 s | loop | 20 of 50 | 2.67 | 0.13 s | 1 | Fine | numbers |  |
| `attack` | 0.55 s | 0.2, 0.35 | 8 of 50 | 13.24 | 0.04 s |  | Make anew | numbers | short for 3.5 blocks, no echo, all bones set off at once |
| `hurt` | 0.35 s | 0, 0.35 | 4 of 50 | 2.51 | 0 s | 2 | Fine | numbers |  |
| `death` | 0.9 s | 0, 0.9 | 13 of 50 | 3.61 | 0.55 s | 1 | Fine | numbers |  |
| `angry` | 1.6 s | loop | 4 of 50 | 0.2 | 0 s | 3 | Fine | numbers |  |
| `carry` | 1 s | loop | 0 of 50 | 0 | 0 s | 1 | Fine | numbers |  |
| `rift_step` | 2.2 s | 0.05, 0.75 | 6 of 50 | 7.94 | 0.7 s |  | Fine | numbers |  |
| `stray_orb` | 1.8 s | 0.95, 0.85 | 7 of 50 | 5.49 | 0.2 s | 2 | Fine | numbers |  |

## Enderman leather

3 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 5 s | loop | 15 of 44 | 0.3 | 0 s |  | Fine | numbers |  |
| `walk` | 0.67 s | loop | 20 of 44 | 2.1 | 0.13 s | 1 | Fine | numbers |  |
| `run` | 0.63 s | loop | 21 of 44 | 3.17 | 0.13 s | 1 | Fine | numbers |  |
| `attack` | 0.55 s | 0.2, 0.35 | 5 of 44 | 9.89 | 0.04 s |  | Touch up | numbers | short for 3 blocks, no echo |
| `hurt` | 0.35 s | 0, 0.35 | 4 of 44 | 1.62 | 0 s | 1 | Fine | numbers |  |
| `death` | 0.9 s | 0, 0.9 | 13 of 44 | 2.4 | 0.55 s | 1 | Fine | numbers |  |
| `angry` | 1.6 s | loop | 4 of 44 | 0.23 | 0 s | 2 | Fine | numbers |  |
| `carry` | 1 s | loop | 0 of 44 | 0 | 0 s | 1 | Fine | numbers |  |

## Enderman nether star

9.1 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 12 s | loop | 32 of 56 | 0.12 | 3.77 s |  | Fine | numbers |  |
| `walk` | 1.21 s | loop | 32 of 56 | 1.29 | 0.36 s |  | Fine | numbers |  |
| `run` | 1.06 s | loop | 32 of 56 | 1.69 | 0.44 s |  | Fine | numbers |  |
| `swipe` | 2.55 s | 0.8, 1.2 | 35 of 56 | 8.6 | 0.82 s |  | Fine | film | the arm drifts far behind, hip and chest follow, and it comes round as one long curve; head arrives last |
| `attack` | 2.55 s | 0.8, 1.2 | 35 of 56 | 8.6 | 0.82 s |  | Fine | numbers |  |
| `veil` | 3.05 s | 1.65, 1.15 | 38 of 56 | 6.95 | 1.07 s |  | Fine | film | opens its arms wide, folds them over its face and is gone; unfolds behind its target |
| `void_pull` | 3.1 s | 0.65, 2.25 | 37 of 56 | 3.24 | 0.95 s |  | Fine | film | reaches up into the sky and draws a piece of it down and behind itself |
| `void_gaze` | 4.9 s | 1.05, 3.8 | 40 of 56 | 1.28 | 1.55 s |  | Fine | film | stretches its neck out low, both arms wide like a mantis; the hands go on moving |
| `rift_orbs` | 3.7 s | 1.35, 1.7 | 36 of 56 | 3.9 | 1.12 s |  | Fine | film | picks each one from above, first one hand, then the other |
| `rift_orbs_enraged` | 4.9 s | 2.55, 1.7 | 36 of 56 | 3.93 | 1.4 s |  | Fine | numbers |  |
| `enrage` | 3 s | 1.25, 1.5 | 40 of 56 | 4.54 | 1.05 s |  | Fine | film | folds to the ground, then rises to its full height with both arms |
| `eye_seals` | 1.8 s | 0.4, 0.9 | 38 of 56 | 2.51 | 0.52 s |  | Fine | numbers |  |
| `sightless` | 5 s | loop | 29 of 56 | 0.1 | 1.48 s |  | Fine | numbers |  |
| `sightless_swipe` | 2.55 s | 1, 1.45 | 36 of 56 | 8.61 | 0.8 s |  | Fine | numbers | ends in `sightless`, with the hands at the face, and not in `idle` |
| `sightless_walk` | 1.21 s | loop | 33 of 56 | 1.33 | 0.41 s |  | Fine | numbers |  |
| `eye_opens` | 2 s | 0.95, 1 | 38 of 56 | 2.61 | 0.83 s |  | Fine | numbers |  |
| `hurt` | 1.7 s | 0.4, 1.2 | 35 of 56 | 1.49 | 0.5 s |  | Fine | numbers |  |
| `death` | 4.6 s | 0.15, 3.15 | 40 of 56 | 1.57 | 1.42 s |  | Fine | film | opens its face, sinks to its knees, tips over and folds up on the ground like a spider |
| `spawn` | 3.2 s | 2, 1.15 | 40 of 56 | 0.87 | 1.18 s |  | Fine | numbers |  |
| `angry` | 1.6 s | loop | 6 of 56 | 0.1 | 0 s | 26 | Fine | numbers |  |
| `carry` | 1 s | loop | 0 of 56 | 0 | 0 s | 21 | Fine | numbers |  |

## Enderman netherite

6.1 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 8 s | loop | 24 of 48 | 0.47 | 1.87 s |  | Fine | numbers |  |
| `walk` | 1.17 s | loop | 24 of 48 | 3.56 | 0.13 s |  | Fine | numbers |  |
| `run` | 0.95 s | loop | 24 of 48 | 5.26 | 0.12 s |  | Fine | numbers |  |
| `swipe` | 1.9 s | 0.7, 0.9 | 26 of 48 | 14.24 | 0.28 s |  | Fine | film | steps in, the whole arm sweeps past and swings out behind it |
| `attack` | 1.9 s | 0.7, 0.9 | 26 of 48 | 14.24 | 0.28 s |  | Fine | numbers |  |
| `veil` | 2.6 s | 1.4, 0.8 | 30 of 48 | 9.38 | 0.45 s |  | Fine | film | crosses its arms before itself like a curtain and tears them open behind its target |
| `void_pull` | 2.6 s | 1.4, 1 | 29 of 48 | 5.39 | 0.42 s |  | Fine | film | takes hold of the air, heaves with back and hips, and the air gives way late |
| `void_gaze` | 4.2 s | 3.8, 0.35 | 30 of 48 | 1.88 | 0.38 s |  | Fine | film | stands low on both hands, only neck and head reach out; the back carries them |
| `rift_orbs` | 3 s | 0.95, 1.5 | 26 of 48 | 9.06 | 0.7 s |  | Fine | film | tears each one out behind its shoulder and throws it with the whole arm |
| `rift_orbs_enraged` | 4.2 s | 0.95, 2.7 | 26 of 48 | 9.06 | 0.7 s |  | Fine | film | the same five times, hand after hand, without a stop |
| `enrage` | 2.5 s | 0.9, 1.25 | 30 of 48 | 8.09 | 0.78 s |  | Fine | film | folds over its fists, rears up screaming and sinks back onto its hands |
| `eye_seals` | 1.2 s | 0.2, 0.9 | 27 of 48 | 2.55 | 0.18 s |  | Touch up | numbers | all bones set off at once |
| `sightless` | 2.8 s | loop | 24 of 48 | 1.22 | 0.45 s |  | Fine | numbers |  |
| `sightless_swipe` | 1.9 s | 0.7, 0.95 | 27 of 48 | 14.21 | 0.28 s |  | Fine | numbers | ends in `sightless`, with a hand on the face, and not in `idle` |
| `sightless_walk` | 1.17 s | loop | 25 of 48 | 4.01 | 0.13 s |  | Fine | numbers |  |
| `eye_opens` | 1.3 s | 0.65, 0.55 | 27 of 48 | 3.89 | 0.7 s |  | Fine | numbers |  |
| `hurt` | 1.15 s | 0.35, 0.75 | 28 of 48 | 1.42 | 0.1 s |  | Fine | numbers |  |
| `death` | 3.7 s | 1.45, 1.1 | 30 of 48 | 1.83 | 0.48 s |  | Fine | film | the arms give way one after the other, then hips and head; it lies there for a second |
| `spawn` | 2.4 s | 1.55, 0.7 | 31 of 48 | 3.91 | 1.23 s |  | Fine | numbers |  |
| `angry` | 1.6 s | loop | 6 of 48 | 0.15 | 0 s | 17 | Fine | numbers |  |
| `carry` | 1 s | loop | 0 of 48 | 0 | 0 s | 15 | Fine | numbers |  |

## Evoker diamond

3.3 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 4 s | loop | 19 of 51 | 0.03 | 0.35 s |  | Fine | numbers |  |
| `walk` | 1 s | loop | 24 of 51 | 0.41 | 0.12 s | 2 | Fine | numbers |  |
| `hurt` | 0.4 s | 0.05, 0.35 | 18 of 51 | 1.65 | 0.05 s | 3 | Fine | numbers |  |
| `death` | 1 s | 0.45, 0.55 | 28 of 51 | 2.26 | 0.4 s |  | Fine | numbers |  |
| `fang_line` | 1.7 s | 0.95, 0.75 | 25 of 51 | 5.72 | 0.8 s | 1 | Fine | numbers |  |
| `dark_congregation` | 3.4 s | 2.45, 0.95 | 28 of 51 | 3.97 | 0.9 s |  | Fine | numbers |  |
| `iron_halo` | 1.8 s | 0.95, 0.85 | 24 of 51 | 4.43 | 0.55 s |  | Fine | numbers |  |
| `crimson_verdict` | 6.3 s | 1.5, 4.8 | 28 of 51 | 0.99 | 1.4 s |  | Fine | numbers |  |
| `grimoire_pages` | 2.5 s | 0.95, 1.55 | 28 of 51 | 2.63 | 0.95 s |  | Fine | numbers |  |
| `blood_sigil` | 3 s | 1.6, 0.85 | 29 of 51 | 7.7 | 1.05 s |  | Fine | numbers |  |
| `enrage` | 1.8 s | 0.95, 0.85 | 29 of 51 | 5.89 | 0.95 s |  | Fine | numbers |  |
| `blood_price` | 3 s | loop | 14 of 51 | 0.07 | 0 s |  | Fine | numbers |  |
| `price_paid` | 1.5 s | 0.15, 1.05 | 30 of 51 | 1.81 | 0.55 s |  | Fine | numbers |  |
| `attack` | 0.9 s | 0.4, 0.5 | 14 of 51 | 6.27 | 0.32 s | 6 | Touch up | numbers | short for 3.3 blocks |
| `cast` | 2.6 s | loop | 21 of 51 | 1.12 | 1.1 s | 1 | Fine | numbers |  |
| `fang_cross` | 1.9 s | 1.1, 0.8 | 19 of 51 | 3.98 | 0.63 s | 1 | Fine | numbers |  |
| `rusted_halo` | 1.7 s | 1, 0.7 | 29 of 51 | 3.1 | 0.84 s | 1 | Fine | numbers |  |
| `single_verdict` | 5.1 s | 1.45, 3.65 | 19 of 51 | 2.05 | 0.6 s | 2 | Fine | numbers |  |
| `blood_ward` | 2.4 s | loop | 1 of 51 | 0 | 0 s | 13 | Fine | numbers |  |

## Evoker gold

2.7 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `walk` | 0.95 s | loop | 23 of 52 | 0.44 | 0.12 s | 1 | Fine | numbers |  |
| `attack` | 0.9 s | 0.4, 0.1 | 19 of 52 | 8.4 | 0.32 s | 1 | Touch up | numbers | no echo |
| `cast` | 2.6 s | loop | 26 of 52 | 1.56 | 1.1 s |  | Fine | numbers |  |
| `hurt` | 0.4 s | 0.05, 0.35 | 17 of 52 | 0.22 | 0.15 s | 2 | Fine | numbers |  |
| `idle` | 6 s | loop | 19 of 52 | 0.76 | 0.34 s |  | Fine | numbers |  |
| `death` | 1 s | 0.65, 0.2 | 30 of 52 | 3.11 | 0.46 s | 1 | Fine | numbers |  |

## Evoker iron

3.2 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `walk` | 1.1 s | loop | 58 of 136 | 0.32 | 0.14 s | 2 | Fine | numbers |  |
| `attack` | 0.9 s | 0.4, 0.5 | 34 of 136 | 8.3 | 0.32 s | 4 | Touch up | numbers | short for 3.2 blocks |
| `cast` | 2.6 s | loop | 61 of 136 | 1.51 | 1.06 s | 2 | Fine | numbers |  |
| `hurt` | 0.4 s | 0, 0.4 | 12 of 136 | 0.44 | 0.15 s | 4 | Fine | numbers |  |
| `fang_cross` | 1.9 s | 1.1, 0.8 | 59 of 136 | 5.21 | 0.77 s | 4 | Fine | numbers |  |
| `rusted_halo` | 1.7 s | 1, 0.7 | 70 of 136 | 4.14 | 0.77 s | 4 | Fine | numbers |  |
| `idle` | 6 s | loop | 56 of 136 | 0.35 | 3.35 s |  | Fine | numbers |  |
| `death` | 1 s | 0.8, 0.15 | 22 of 136 | 2.93 | 0.42 s | 2 | Fine | numbers |  |

## Evoker leather

2.5 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `walk` | 0.8 s | loop | 20 of 51 | 0.68 | 0.03 s |  | Fine | numbers |  |
| `attack` | 0.9 s | 0.4, 0.5 | 15 of 51 | 7.58 | 0.32 s | 1 | Fine | numbers |  |
| `cast` | 2.6 s | loop | 22 of 51 | 1.37 | 1.1 s |  | Fine | numbers |  |
| `hurt` | 0.4 s | 0.05, 0.35 | 13 of 51 | 0.24 | 0.15 s |  | Fine | numbers |  |
| `idle` | 6 s | loop | 13 of 51 | 0.05 | 0 s |  | Fine | numbers |  |
| `death` | 1 s | 0.45, 0.15 | 26 of 51 | 3.67 | 0.37 s |  | Fine | numbers |  |

## Evoker nether star

7.5 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `blood_price` | 4 s | loop | 8 of 96 | 0.02 | 0 s | 10 | Fine | numbers |  |
| `idle` | 12 s | loop | 37 of 96 | 0.11 | 1.35 s |  | Fine | numbers |  |
| `walk` | 3.2 s | loop | 39 of 96 | 0.07 | 0.4 s |  | Fine | numbers |  |
| `hurt` | 0.4 s | 0, 0.4 | 9 of 96 | 0.16 | 0 s | 24 | Fine | numbers |  |
| `death` | 1 s | 0.45, 0.5 | 26 of 96 | 1.72 | 0.25 s | 13 | Fine | numbers |  |
| `iron_halo` | 1.8 s | 0.15, 1.6 | 38 of 96 | 6.03 | 0.59 s | 20 | Fine | film | the wheel comes off its back and turns around it, nobody else could do it |
| `crimson_verdict` | 6.3 s | 0.15, 5.75 | 49 of 96 | 5.98 | 0.64 s | 1 | Touch up | film | it hangs almost still while the beam sweeps for 4 s; the body should turn against its weight |
| `blood_sigil` | 3 s | 1.75, 1 | 49 of 96 | 8.98 | 0.59 s | 2 | Fine | film | lifts the sign out of the ground and brings it down |
| `fang_line` | 1.7 s | 0.1, 1.35 | 39 of 96 | 5.9 | 0.31 s | 9 | Touch up | film | one thin arm points; against such rows of stones the gesture is small |
| `dark_congregation` | 3.4 s | 0.3, 2.55 | 51 of 96 | 6.3 | 0.4 s | 2 | Fine | film | rises, spreads four arms before the wheel, and they come |
| `grimoire_pages` | 2.5 s | 2, 0.3 | 38 of 96 | 5.95 | 0.31 s | 8 | Touch up | film | one arm waves the pages on; the rest hangs |
| `enrage` | 1.8 s | 0.7, 0.9 | 47 of 96 | 8.3 | 0.25 s | 6 | Fine | film | curls up around the wheel and is torn open |
| `price_paid` | 1.5 s | 0.65, 0.6 | 28 of 96 | 0.77 | 0.05 s | 10 | Touch up | numbers | all bones set off at once |
| `cast` | 1 s | loop | 9 of 96 | 0.09 | 0 s | 20 | Fine | numbers |  |
| `spawn` | 2.5 s | 1.05, 1.15 | 24 of 96 | 1.18 | 0.78 s | 14 | Fine | numbers |  |

## Evoker netherite

4.8 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `blood_price` | 4 s | loop | 3 of 54 | 0.02 | 0 s |  | Fine | numbers |  |
| `idle` | 10 s | loop | 16 of 54 | 0.16 | 5.9 s |  | Fine | numbers |  |
| `walk` | 2.4 s | loop | 15 of 54 | 0.47 | 0.15 s | 6 | Fine | numbers |  |
| `hurt` | 0.4 s | 0, 0.4 | 2 of 54 | 0.12 | 0 s | 7 | Fine | numbers |  |
| `death` | 1 s | 0.55, 0.4 | 23 of 54 | 1.13 | 0.2 s | 2 | Fine | numbers |  |
| `iron_halo` | 1.8 s | 1.1, 0.55 | 22 of 54 | 8.52 | 0.2 s | 2 | Fine | numbers |  |
| `crimson_verdict` | 6.3 s | 1.35, 4.9 | 23 of 54 | 1.88 | 0.3 s |  | Fine | numbers |  |
| `blood_sigil` | 3 s | 1.8, 0.95 | 26 of 54 | 9.08 | 1.65 s | 1 | Fine | numbers |  |
| `fang_line` | 1.7 s | 0.6, 0.85 | 19 of 54 | 2.85 | 0.15 s |  | Fine | numbers |  |
| `dark_congregation` | 3.4 s | 2.3, 0.9 | 19 of 54 | 4.43 | 0.4 s |  | Fine | numbers |  |
| `grimoire_pages` | 2.5 s | 2.2, 0.25 | 17 of 54 | 1.59 | 0.15 s | 1 | Touch up | numbers | no echo |
| `enrage` | 1.8 s | 0.05, 0.9 | 23 of 54 | 7.85 | 0.1 s |  | Touch up | numbers | all bones set off at once |
| `price_paid` | 1.5 s | 0.7, 0.6 | 36 of 54 | 0.67 | 0 s |  | Touch up | numbers | all bones set off at once |
| `cast` | 1 s | loop | 2 of 54 | 0.08 | 0 s | 6 | Fine | numbers |  |
| `spawn` | 2.5 s | 1.05, 1.05 | 23 of 54 | 0.62 | 0.45 s | 2 | Fine | numbers |  |

## Skeleton diamond

2.3 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 4 s | loop | 22 of 45 | 0.28 | 0.35 s |  | Fine | numbers |  |
| `walk` | 2 s | loop | 22 of 45 | 0.62 | 0.2 s |  | Fine | numbers |  |
| `attack` | 0.7 s | 0.25, 0.45 | 12 of 45 | 4.58 | 0 s | 9 | Make anew | numbers | short for 2.3 blocks, all bones set off at once, doesn't come home |
| `hurt` | 0.4 s | 0, 0.4 | 12 of 45 | 3.6 | 0 s | 11 | Fine | numbers |  |
| `ride` | 1 s | loop | 0 of 45 | 0 | 0 s | 16 | Fine | numbers |  |
| `death` | 0.9 s | 0.2, 0.5 | 18 of 45 | 7.73 | 0.24 s | 4 | Fine | numbers |  |
| `bone_throw` | 1.4 s | 0.9, 0.5 | 10 of 45 | 5.38 | 0.73 s | 12 | Touch up | numbers | doesn't come home |
| `rune_circle` | 2.2 s | 1.4, 0.75 | 22 of 45 | 4.74 | 0.57 s |  | Fine | numbers |  |

## Skeleton gold

1.8 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 3 s | loop | 10 of 35 | 4.91 | 1.9 s |  | Fine | numbers |  |
| `walk` | 0.9 s | loop | 14 of 35 | 2.17 | 0.05 s | 1 | Fine | numbers |  |
| `attack` | 0.7 s | 0.05, 0.65 | 5 of 35 | 11.01 | 0 s | 5 | Touch up | numbers | short for 1.8 blocks |
| `hurt` | 0.4 s | 0, 0.4 | 8 of 35 | 4.38 | 0.03 s | 2 | Fine | numbers |  |
| `ride` | 1 s | loop | 0 of 35 | 0 | 0 s | 10 | Fine | numbers |  |
| `death` | 0.9 s | 0.1, 0.65 | 15 of 35 | 7.75 | 0.49 s | 3 | Fine | numbers |  |
| `draw_bow` | 1 s | 0.15, 0.65 | 11 of 35 | 4.55 | 0.27 s | 3 | Fine | numbers |  |

## Skeleton iron

1.9 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 5 s | loop | 10 of 38 | 1.59 | 2.55 s |  | Fine | numbers |  |
| `walk` | 0.92 s | loop | 15 of 38 | 3.9 | 0.02 s |  | Fine | numbers |  |
| `attack` | 0.7 s | 0.05, 0.65 | 5 of 38 | 10.82 | 0 s | 4 | Touch up | numbers | short for 1.9 blocks, doesn't come home |
| `hurt` | 0.4 s | 0, 0.4 | 7 of 38 | 4.03 | 0 s | 1 | Fine | numbers |  |
| `ride` | 1 s | loop | 0 of 38 | 0 | 0 s | 9 | Fine | numbers |  |
| `death` | 0.9 s | 0.6, 0.15 | 15 of 38 | 6.29 | 0.55 s | 2 | Fine | numbers |  |
| `draw_bow` | 1 s | 0.15, 0.65 | 11 of 38 | 4.6 | 0.3 s | 2 | Fine | numbers |  |
| `rune_arrow` | 2.1 s | 1.65, 0.35 | 13 of 38 | 16.12 | 0.6 s |  | Touch up | numbers | doesn't come home |
| `unsteady_magic` | 1.5 s | 0.05, 1.3 | 15 of 38 | 12.75 | 0 s |  | Touch up | numbers | all bones set off at once, doesn't come home |

## Skeleton leather

1.8 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 6 s | loop | 10 of 35 | 1.64 | 3.85 s |  | Fine | numbers |  |
| `walk` | 0.84 s | loop | 12 of 35 | 2.47 | 0.1 s |  | Fine | numbers |  |
| `attack` | 0.7 s | 0.05, 0.65 | 5 of 35 | 9.84 | 0 s | 4 | Touch up | numbers | short for 1.8 blocks |
| `hurt` | 0.4 s | 0, 0.4 | 7 of 35 | 2.67 | 0 s | 2 | Fine | numbers |  |
| `ride` | 1 s | loop | 0 of 35 | 0 | 0 s | 9 | Fine | numbers |  |
| `death` | 0.9 s | 0.45, 0.25 | 17 of 35 | 4.78 | 0.41 s |  | Fine | numbers |  |
| `draw_bow` | 1 s | 0.15, 0.65 | 11 of 35 | 4.17 | 0.27 s | 3 | Fine | numbers |  |

## Skeleton nether star

6.9 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 8 s | loop | 26 of 66 | 0.24 | 0.35 s |  | Fine | film | slow ripples up the ribs and an answering roll of the jaw |
| `walk` | 3.2 s | loop | 26 of 66 | 0.93 | 0.23 s |  | Fine | film | each hand hauls the wake past the planted one |
| `spawn` | 2.5 s | 1.1, 1.3 | 28 of 66 | 1.36 | 1 s |  | Fine | film | the two hands surface in succession and the crest follows the jaw |
| `aimed_arrow` | 1.8 s | 0.95, 0.75 | 31 of 66 | 2.95 | 0.18 s |  | Fine | film | one hand braces as the head lunges |
| `arrow_rain` | 2.3 s | 1.45, 0.75 | 31 of 66 | 3.22 | 0.3 s |  | Fine | film | antlers dive and the open jaws break the surface pointing up |
| `soul_lance` | 2.4 s | 1.45, 0.85 | 31 of 66 | 3.17 | 0.23 s |  | Fine | film | light passes down the back into wide open jaws |
| `bone_prison` | 2.3 s | 1.25, 0.9 | 30 of 66 | 4.44 | 0.25 s |  | Fine | film | raises both hands then bears down between them |
| `royal_guard` | 2.8 s | 2.15, 0.6 | 30 of 66 | 2.03 | 0.38 s |  | Fine | film | dives and lifts the two hands in a wide sweep |
| `enrage` | 1.8 s | 0.45, 1.25 | 30 of 66 | 2.7 | 0.2 s |  | Fine | film | rears with arms cast back and antlers wide |
| `hurt` | 1.05 s | 0.15, 0.85 | 28 of 66 | 2.34 | 0.1 s |  | Fine | film | rolls onto the hooked hand and flings the other out |
| `collapse` | 1 s | 0.35, 0.4 | 29 of 66 | 4.58 | 0.27 s |  | Fine | film | breaks from the far end and brings the antlers in around the skull |
| `death` | 3.6 s | 1.75, 0.5 | 29 of 66 | 2.52 | 1.02 s |  | Fine | film | the spine breaks in a wave and the rack falls after the jaw |
| `rebuild` | 1.5 s | 0.5, 0.7 | 29 of 66 | 2.39 | 0.58 s |  | Fine | film | the back arches up into the skull and the last charms swing home |
| `rebuild_cracked` | 4 s | 1.65, 1.9 | 29 of 66 | 4.14 | 0.17 s |  | Fine | film | the back tries twice to lift the head before the horns unfurl |
| `unstrung` | 0.8 s | loop | 18 of 66 | 2.72 | 0.12 s |  | Fine | film | pitches in flight with the charms trailing |
| `unstrung_rest` | 0.8 s | loop | 18 of 66 | 1.8 | 0.12 s |  | Fine | film | jaws open close to the floor and the antlers sway |

## Skeleton netherite

6.2 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 8 s | loop | 34 of 50 | 0.08 | 0.45 s |  | Fine | film | the hanging skull searches while the pages pass the shoulders |
| `walk` | 1.4 s | loop | 35 of 50 | 0.88 | 0.1 s |  | Fine | film | the book drops onto each stride and the planted toes hold |
| `aimed_arrow` | 1.8 s | 0.95, 0.6 | 41 of 50 | 1.88 | 0.24 s |  | Fine | film | the knees load the draw and the spine straightens to sight |
| `arrow_rain` | 2.3 s | 1.45, 0.65 | 41 of 50 | 1.89 | 0.38 s |  | Fine | film | arches back and sights high along the shaft |
| `soul_lance` | 2.4 s | 1.4, 0.75 | 42 of 50 | 2.78 | 0.39 s |  | Fine | film | draws the lance from his own ribs |
| `bone_prison` | 2.3 s | 1.3, 0.75 | 39 of 50 | 6.32 | 0.73 s |  | Fine | film | lifts a bent arm and drives the hand down from the hips |
| `royal_guard` | 2.8 s | 2.25, 0.35 | 39 of 50 | 2.45 | 0.96 s |  | Fine | film | opens the elbow and the pages sail out after the order |
| `enrage` | 1.8 s | 0.75, 0.95 | 39 of 50 | 1.81 | 0.53 s |  | Fine | film | flings the pages wide and throws his head back |
| `hurt` | 1.05 s | 0.15, 0.8 | 38 of 50 | 1.83 | 0.19 s |  | Fine | film | one shoulder takes the weight and the pages follow |
| `collapse` | 1 s | 0.4, 0.5 | 37 of 50 | 4.03 | 0.32 s |  | Fine | film | knees go first and the crown lands among falling pages |
| `death` | 3.6 s | 1, 1.25 | 37 of 50 | 1.93 | 0.77 s |  | Fine | film | legs buckle and the last pages settle well after the hands |
| `rebuild` | 1.5 s | 0.7, 0.6 | 37 of 50 | 2.19 | 0.6 s |  | Fine | film | feet return first and the pages catch up after the shoulders |
| `rebuild_cracked` | 4 s | 1.7, 2 | 37 of 50 | 2.91 | 0.28 s |  | Fine | film | two failed lifts before the arms catch |
| `unstrung` | 0.4 s | loop | 14 of 50 | 3.96 | 0.07 s |  | Fine | film | braid whips after the hopping crown |
| `unstrung_rest` | 0.8 s | loop | 14 of 50 | 0.73 | 0.12 s |  | Fine | film | small rocking motion on the chin |

## Spider diamond

4.4 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 8 s | loop | 30 of 69 | 0.47 | 4.34 s |  | Fine | numbers |  |
| `walk` | 1.2 s | loop | 30 of 69 | 4.27 | 0.35 s | 2 | Fine | numbers |  |
| `attack` | 0.55 s | loop | 12 of 69 | 4.03 | 0 s | 13 | Fine | numbers |  |
| `hurt` | 0.5 s | loop | 12 of 69 | 1.85 | 0 s | 13 | Fine | numbers |  |
| `death` | 0.9 s | 0.25, 0.45 | 25 of 69 | 6.39 | 0.1 s | 3 | Touch up | numbers | all bones set off at once |
| `climb` | 1.2 s | loop | 29 of 69 | 4.27 | 0.35 s | 2 | Fine | numbers |  |
| `silk_strand` | 1.7 s | loop | 25 of 69 | 3.12 | 0.2 s | 3 | Fine | numbers |  |
| `snare_leap` | 2.5 s | loop | 29 of 69 | 1.96 | 1.3 s | 3 | Fine | numbers |  |
| `ceiling_drop` | 4.6 s | loop | 36 of 69 | 11.83 | 0.47 s | 1 | Fine | numbers |  |
| `brood_wrap` | 2 s | loop | 19 of 69 | 0.8 | 0.15 s | 2 | Fine | numbers |  |

## Spider gold

1.8 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 6.4 s | loop | 31 of 61 | 1.5 | 3.02 s |  | Fine | numbers |  |
| `walk` | 0.88 s | loop | 27 of 61 | 8.68 | 0.27 s | 2 | Fine | numbers |  |
| `attack` | 0.55 s | loop | 16 of 61 | 10.71 | 0 s | 12 | Fine | numbers |  |
| `hurt` | 0.5 s | loop | 16 of 61 | 4.98 | 0 s | 12 | Fine | numbers |  |
| `death` | 0.9 s | 0.25, 0.5 | 28 of 61 | 6.97 | 0.1 s | 3 | Fine | numbers |  |
| `climb` | 0.88 s | loop | 26 of 61 | 8.68 | 0.27 s | 2 | Fine | numbers |  |

## Spider iron

2.2 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 7 s | loop | 28 of 64 | 1.01 | 3.8 s |  | Fine | numbers |  |
| `walk` | 1 s | loop | 29 of 64 | 7.34 | 0.3 s | 2 | Fine | numbers |  |
| `attack` | 0.55 s | loop | 12 of 64 | 6.17 | 0 s | 12 | Touch up | numbers | jumps where the loop begins again |
| `hurt` | 0.5 s | loop | 12 of 64 | 2.79 | 0 s | 12 | Fine | numbers |  |
| `death` | 0.9 s | 0.25, 0.45 | 25 of 64 | 6.75 | 0.13 s | 3 | Fine | numbers |  |
| `climb` | 1 s | loop | 28 of 64 | 7.34 | 0.3 s | 2 | Fine | numbers |  |
| `silk_strand` | 1.7 s | loop | 25 of 64 | 4.55 | 0.23 s | 3 | Fine | numbers |  |
| `snare_leap` | 2.5 s | loop | 29 of 64 | 3.62 | 1.23 s | 3 | Fine | numbers |  |

## Spider leather

1.5 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 6 s | loop | 26 of 57 | 1.82 | 2.83 s |  | Fine | numbers |  |
| `walk` | 0.72 s | loop | 27 of 57 | 7.26 | 0.2 s | 2 | Fine | numbers |  |
| `attack` | 0.55 s | loop | 10 of 57 | 7.3 | 0 s | 14 | Touch up | numbers | jumps where the loop begins again |
| `hurt` | 0.5 s | loop | 10 of 57 | 3.72 | 0 s | 14 | Fine | numbers |  |
| `death` | 0.9 s | 0.3, 0.4 | 23 of 57 | 10.15 | 0.1 s | 3 | Fine | numbers |  |
| `climb` | 0.72 s | loop | 26 of 57 | 7.26 | 0.2 s | 2 | Fine | numbers |  |

## Spider nether star

5 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 8 s | loop | 39 of 72 | 1.78 | 1.75 s |  | Fine | numbers |  |
| `walk` | 1.8 s | loop | 39 of 72 | 1.94 | 0.28 s |  | Fine | numbers |  |
| `reel` | 2 s | loop | 4 of 72 | 0.24 | 0 s |  | Touch up | numbers | jumps where the loop begins again |
| `slash` | 2.6 s | 0.8, 1.35 | 39 of 72 | 19.7 | 0.57 s |  | Fine | film | the hub lifts, then the legs cut one after another and the knot comes after them |
| `web_pounce` | 3 s | 1.9, 0.9 | 39 of 72 | 12.41 | 0.59 s |  | Fine | film | it folds up small, leaps, and its weight lands last |
| `silk_spit` | 2.2 s | 0.9, 1.1 | 39 of 72 | 12.98 | 0.34 s |  | Fine | film | rears back and throws the whole knot after the spit |
| `silk_lash` | 4 s | 1.2, 2.6 | 39 of 72 | 3.93 | 0.42 s |  | Fine | film | the knot swings round like a wrecking ball, the front legs step over it |
| `ambush` | 1.8 s | 1.5, 0.2 | 39 of 72 | 12.29 | 0.64 s |  | Fine | film | the legs come in until it stands on a point; only the mouth moves |
| `ambush_drop` | 2.8 s | 0.25, 1.4 | 39 of 72 | 10.91 | 0.45 s |  | Fine | film | the legs strike first, the knot falls through them |
| `enrage` | 2.3 s | 0.9, 1.25 | 39 of 72 | 9.29 | 0.52 s |  | Fine | film | the faces spread one after another while the knot is thrown about |
| `cocoon_spin` | 1.5 s | 0.55, 0.8 | 41 of 72 | 3.66 | 0.1 s |  | Touch up | numbers | all bones set off at once |
| `cocoon` | 3 s | loop | 29 of 72 | 0.38 | 0.17 s |  | Fine | numbers |  |
| `cocoon_heal` | 0.7 s | 0.35, 0.35 | 37 of 72 | 1.48 | 0.06 s |  | Touch up | numbers | short for 5 blocks, all bones set off at once |
| `cocoon_frayed` | 0.8 s | loop | 39 of 72 | 0.51 | 0.1 s |  | Fine | numbers |  |
| `cocoon_hatch` | 1.2 s | 1, 0.2 | 41 of 72 | 1.78 | 0.09 s |  | Fine | film | the halves are pressed apart, wider each time |
| `cocoon_burst` | 1.5 s | 0.45, 0.95 | 41 of 72 | 2.76 | 0.22 s |  | Fine | film | one leg after another heaves the knot up |
| `cocoon_back` | 1.6 s | loop | 39 of 72 | 1.45 | 0.42 s |  | Fine | numbers |  |
| `cocoon_torn` | 1.6 s | 0.2, 1.4 | 41 of 72 | 4.92 | 0.1 s |  | Touch up | numbers | all bones set off at once |
| `cocoon_rise` | 1.4 s | 0.45, 0.9 | 39 of 72 | 2.68 | 0.36 s |  | Fine | numbers |  |
| `hurt` | 1.15 s | 0.1, 1 | 39 of 72 | 4 | 0.12 s |  | Fine | film | the knot is thrown and two legs catch it |
| `spawn` | 2.5 s | 0.6, 1.75 | 39 of 72 | 5 | 1.57 s |  | Fine | numbers |  |
| `death` | 4.8 s | 0.8, 3 | 39 of 72 | 4.07 | 0.42 s |  | Fine | film | the knot falls first, the legs slide out one by one |

## Spider netherite

3.2 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 8 s | loop | 37 of 99 | 1.82 | 2.98 s |  | Fine | numbers |  |
| `walk` | 1.07 s | loop | 36 of 99 | 2.64 | 0.13 s |  | Fine | numbers |  |
| `slash` | 2.1 s | 0.7, 1.05 | 40 of 99 | 20.18 | 0.28 s |  | Fine | film | rears up on its last legs and falls into the cut, one blade after the other |
| `web_pounce` | 3 s | 1.95, 0.95 | 40 of 99 | 11.22 | 0.72 s |  | Fine | film | the sac rises over the head, then the leap; all legs land one by one |
| `silk_spit` | 2.2 s | 0.9, 1.15 | 40 of 99 | 9.55 | 0.3 s |  | Fine | film | draws up and back, then throws head and forelegs after the silk |
| `silk_lash` | 4 s | 2.05, 1.8 | 40 of 99 | 4.6 | 0.42 s |  | Fine | film | the whole body turns with the strand, a foreleg points the way |
| `ambush` | 1.8 s | 0.9, 0.25 | 40 of 99 | 18.42 | 0.81 s |  | Fine | film | almost still but for one tapping claw, then gone up the thread |
| `ambush_drop` | 2.8 s | 0.25, 1.35 | 40 of 99 | 21.36 | 0.1 s |  | Fine | film | the closed legs open just above the ground, the body lands after them |
| `enrage` | 2.3 s | 1.45, 0.8 | 40 of 99 | 11.66 | 0.33 s |  | Fine | film | stands up, four legs open round it like a crown |
| `cocoon_spin` | 1.5 s | 1.3, 0.15 | 48 of 99 | 7.59 | 0.17 s |  | Fine | numbers |  |
| `cocoon` | 3 s | loop | 10 of 99 | 0.39 | 0 s |  | Fine | numbers |  |
| `cocoon_heal` | 0.7 s | 0.6, 0.1 | 9 of 99 | 0.13 | 0 s |  | Touch up | numbers | short for 3.2 blocks, all bones set off at once |
| `cocoon_frayed` | 0.8 s | loop | 10 of 99 | 0.73 | 0 s |  | Fine | numbers |  |
| `cocoon_hatch` | 1.2 s | 0.9, 0.3 | 25 of 99 | 7.8 | 0.78 s |  | Fine | film | bulges, then one leg comes through |
| `cocoon_burst` | 1.5 s | 0.9, 0.5 | 49 of 99 | 10.69 | 0.12 s |  | Fine | film | unfolds from small to full size |
| `cocoon_back` | 1.6 s | loop | 40 of 99 | 1.78 | 0.17 s |  | Fine | numbers |  |
| `cocoon_torn` | 1.6 s | 0.25, 1.2 | 48 of 99 | 13.98 | 0.11 s |  | Touch up | numbers | all bones set off at once |
| `cocoon_rise` | 1.4 s | 0.35, 1.05 | 41 of 99 | 16.15 | 0.39 s |  | Fine | numbers |  |
| `hurt` | 0.95 s | 0.05, 0.85 | 43 of 99 | 4.27 | 0.05 s |  | Fine | film | a stagger from the shoulder to the sac, one leg gives |
| `death` | 4.4 s | 2.15, 1.05 | 42 of 99 | 12.32 | 1.13 s |  | Fine | film | rears up, rolls onto its back, the legs close one by one |
| `climb` | 1.07 s | loop | 36 of 99 | 2.64 | 0.13 s |  | Fine | numbers |  |

## Witch diamond

4.6 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 6.4 s | loop | 27 of 97 | 0.1 | 0.3 s |  | Fine | numbers |  |
| `walk` | 1.2 s | loop | 46 of 97 | 0.27 | 0.05 s | 3 | Fine | numbers |  |
| `attack` | 1 s | 0.35, 0.6 | 7 of 97 | 5.97 | 0.05 s | 10 | Touch up | numbers | short for 4.6 blocks, all bones set off at once |
| `drink` | 1.2 s | loop | 12 of 97 | 0.51 | 0 s | 7 | Fine | numbers |  |
| `hurt` | 0.45 s | 0, 0.45 | 24 of 97 | 2.95 | 0 s | 4 | Fine | numbers |  |
| `lesser_hex` | 2.1 s | 1.3, 0.75 | 29 of 97 | 2.68 | 0.1 s | 1 | Touch up | numbers | all bones set off at once |
| `lantern_thread` | 4.1 s | 0.7, 2.15 | 23 of 97 | 1.01 | 0.8 s | 8 | Fine | numbers |  |
| `ash_step` | 1 s | 0.2, 0.8 | 28 of 97 | 2.96 | 0 s | 4 | Touch up | numbers | short for 4.6 blocks, all bones set off at once |
| `death` | 0.9 s | 0.35, 0.4 | 52 of 97 | 2.24 | 0.15 s | 3 | Fine | numbers |  |

## Witch gold

3.1 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 4.8 s | loop | 17 of 82 | 0.32 | 0.05 s |  | Fine | numbers |  |
| `walk` | 1.75 s | loop | 24 of 82 | 1.08 | 0.1 s |  | Fine | numbers |  |
| `attack` | 1 s | 0.3, 0.6 | 9 of 82 | 5.8 | 0.05 s | 8 | Touch up | numbers | short for 3.1 blocks, all bones set off at once |
| `drink` | 1.2 s | loop | 7 of 82 | 0.28 | 0 s | 7 | Fine | numbers |  |
| `hurt` | 0.45 s | 0, 0.45 | 15 of 82 | 2.17 | 0 s | 2 | Fine | numbers |  |
| `death` | 0.9 s | 0.2, 0.4 | 43 of 82 | 3.72 | 0.1 s | 2 | Touch up | numbers | all bones set off at once |

## Witch iron

3.3 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 5.6 s | loop | 14 of 90 | 1.02 | 1 s |  | Fine | numbers |  |
| `walk` | 1 s | loop | 24 of 90 | 1.35 | 0.15 s | 1 | Fine | numbers |  |
| `attack` | 1 s | 0.3, 0.6 | 11 of 90 | 6.55 | 0.25 s | 7 | Touch up | numbers | short for 3.3 blocks |
| `drink` | 1.2 s | loop | 8 of 90 | 0.31 | 0 s | 5 | Fine | numbers |  |
| `hurt` | 0.45 s | 0, 0.45 | 15 of 90 | 2.75 | 0.1 s | 3 | Fine | numbers |  |
| `lesser_hex` | 2.1 s | 1.3, 0.15 | 18 of 90 | 8.96 | 0.15 s | 3 | Touch up | numbers | no echo |
| `death` | 0.9 s | 0.15, 0.5 | 44 of 90 | 3.13 | 0.15 s | 1 | Fine | numbers |  |

## Witch leather

2.3 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 5.2 s | loop | 12 of 73 | 1.41 | 1.1 s |  | Fine | numbers |  |
| `walk` | 0.8 s | loop | 21 of 73 | 1.83 | 0.1 s |  | Fine | numbers |  |
| `attack` | 1 s | 0.3, 0.6 | 9 of 73 | 7.46 | 0 s | 6 | Touch up | numbers | all bones set off at once |
| `drink` | 1.2 s | loop | 6 of 73 | 0.36 | 0 s | 5 | Fine | numbers |  |
| `hurt` | 0.45 s | 0, 0.45 | 13 of 73 | 2.88 | 0 s | 3 | Fine | numbers |  |
| `death` | 0.9 s | 0.2, 0.45 | 38 of 73 | 4.29 | 0.15 s |  | Fine | numbers |  |

## Witch nether star

5.7 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 8 s | loop | 78 of 116 | 0.73 | 0.4 s |  | Fine | numbers |  |
| `walk` | 1 s | loop | 79 of 116 | 3.56 | 0.05 s |  | Fine | numbers |  |
| `hurt` | 0.4 s | 0, 0.4 | 75 of 116 | 4.4 | 0.05 s | 2 | Touch up | numbers | a jerk of 0.4 s for 5.7 blocks |
| `death` | 0.9 s | 0.45, 0.25 | 80 of 116 | 3.9 | 0.15 s |  | Touch up | numbers | all bones set off at once |
| `potion_bolt` | 1.6 s | 0.85, 0.55 | 79 of 116 | 11.05 | 0.1 s | 2 | Fine | film | the cauldron flares above her before the throw |
| `triple_hex` | 2.9 s | 1.85, 0.8 | 82 of 116 | 12.61 | 0.25 s |  | Touch up | film | three throws that look like one long one; each needs its own beat |
| `smoke_step` | 1.3 s | 0.7, 0.45 | 80 of 116 | 4.97 | 0.05 s |  | Touch up | film | stands for 0.7 s, then sinks at once; wrap the wings around her first |
| `lantern_ray` | 6.2 s | 1.4, 4.8 | 81 of 116 | 3.3 | 0.15 s |  | Fine | film | the lantern on high is the clearest warning of all |
| `crow_swarm` | 1.8 s | 0.85, 0.85 | 79 of 116 | 5.2 | 0.05 s |  | Fine | film | bows deeply and throws the crows up |
| `reckoning` | 0.9 s | loop | 81 of 116 | 4.18 | 0.05 s |  | Fine | numbers |  |
| `relight` | 1.5 s | 1.35, 0.15 | 79 of 116 | 5.48 | 0 s | 1 | Touch up | numbers | all bones set off at once |
| `enrage` | 1.8 s | 0.8, 0.8 | 78 of 116 | 12.03 | 0.15 s |  | Fine | film | the wings unfold, the flames follow |
| `spawn` | 3 s | 1.45, 0.85 | 78 of 116 | 4.04 | 1.45 s | 1 | Fine | numbers |  |

## Witch netherite

5.9 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 6 s | loop | 69 of 101 | 0.28 | 0.25 s |  | Fine | numbers |  |
| `walk` | 1.6 s | loop | 70 of 101 | 1.55 | 0.05 s |  | Fine | numbers |  |
| `hurt` | 0.4 s | 0, 0.4 | 65 of 101 | 3.44 | 0.05 s | 5 | Touch up | numbers | a jerk of 0.4 s for 5.9 blocks |
| `death` | 0.9 s | 0.4, 0.35 | 73 of 101 | 5.82 | 0.2 s | 1 | Fine | numbers |  |
| `potion_bolt` | 1.6 s | 0.85, 0.65 | 71 of 101 | 9.31 | 0.1 s | 4 | Touch up | numbers | all bones set off at once |
| `triple_hex` | 2.9 s | 1.8, 0.75 | 72 of 101 | 8.95 | 0.15 s |  | Touch up | numbers | all bones set off at once |
| `smoke_step` | 1.3 s | 0.65, 0.5 | 70 of 101 | 3.96 | 0.05 s | 3 | Make anew | numbers | short for 5.9 blocks, no echo, all bones set off at once |
| `lantern_ray` | 6.2 s | 1.3, 4.7 | 69 of 101 | 2.9 | 0.2 s | 4 | Fine | numbers |  |
| `crow_swarm` | 1.8 s | 0.9, 0.8 | 72 of 101 | 4.99 | 0.05 s |  | Touch up | numbers | all bones set off at once |
| `reckoning` | 1.2 s | loop | 73 of 101 | 3.05 | 0.05 s |  | Fine | numbers |  |
| `relight` | 1.5 s | 1.4, 0.1 | 69 of 101 | 3.46 | 0 s | 4 | Touch up | numbers | all bones set off at once |
| `enrage` | 1.8 s | 0.55, 0.8 | 69 of 101 | 9.6 | 0.15 s | 2 | Touch up | numbers | all bones set off at once |

## Zombie diamond

3.3 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 4.8 s | loop | 7 of 36 | 0.02 | 0 s |  | Fine | numbers |  |
| `walk` | 1.15 s | loop | 12 of 36 | 1.37 | 0.36 s |  | Fine | numbers |  |
| `attack` | 0.9 s | 0.45, 0.45 | 7 of 36 | 2.78 | 0.1 s |  | Touch up | numbers | short for 3.3 blocks, all bones set off at once |
| `hurt` | 0.45 s | 0.05, 0.4 | 2 of 36 | 0.4 | 0 s | 3 | Fine | numbers |  |
| `death` | 0.9 s | 0.45, 0.2 | 10 of 36 | 5.02 | 0.49 s |  | Fine | numbers |  |
| `grave_slam` | 1.85 s | 0.65, 0.85 | 11 of 36 | 7.79 | 0.36 s |  | Fine | numbers |  |
| `short_chain` | 2.4 s | 1.4, 0.8 | 13 of 36 | 8.88 | 0.46 s |  | Fine | numbers |  |
| `buried` | 4 s | loop | 1 of 36 | 0 | 0 s |  | Fine | numbers |  |
| `rise` | 2.2 s | 1.95, 0.25 | 14 of 36 | 1.75 | 0.97 s |  | Fine | numbers |  |

## Zombie gold

2.1 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 3.8 s | loop | 12 of 28 | 1.4 | 1.1 s |  | Fine | numbers |  |
| `walk` | 0.95 s | loop | 17 of 28 | 4.76 | 0.29 s |  | Fine | numbers |  |
| `attack` | 0.8 s | 0.35, 0.4 | 11 of 28 | 9.01 | 0.05 s | 1 | Make anew | numbers | short for 2.1 blocks, all bones set off at once, doesn't come home |
| `hurt` | 0.45 s | 0.05, 0.4 | 3 of 28 | 1.65 | 0 s | 7 | Fine | numbers |  |
| `death` | 0.9 s | 0.05, 0.8 | 17 of 28 | 3.54 | 0.19 s |  | Fine | numbers |  |

## Zombie iron

2.6 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 4.2 s | loop | 13 of 29 | 0.06 | 0.59 s |  | Fine | numbers |  |
| `walk` | 0.95 s | loop | 18 of 29 | 2.71 | 0.12 s |  | Fine | numbers |  |
| `attack` | 1 s | 0.5, 0.4 | 11 of 29 | 10 | 0.12 s | 1 | Fine | numbers |  |
| `hurt` | 0.45 s | 0.05, 0.4 | 4 of 29 | 2.22 | 0 s | 7 | Fine | numbers |  |
| `death` | 0.9 s | 0.7, 0.2 | 15 of 29 | 6.23 | 0.33 s | 1 | Fine | numbers |  |
| `grave_slam` | 1.85 s | 0.9, 0.15 | 18 of 29 | 18.68 | 0.33 s |  | Touch up | numbers | no echo |

## Zombie leather

2.1 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 3.2 s | loop | 12 of 30 | 2.68 | 1.7 s |  | Fine | numbers |  |
| `walk` | 0.9 s | loop | 17 of 30 | 3.56 | 0.13 s |  | Fine | numbers |  |
| `attack` | 0.7 s | 0.3, 0.35 | 12 of 30 | 8.21 | 0.06 s |  | Touch up | numbers | short for 2.1 blocks, all bones set off at once |
| `hurt` | 0.45 s | 0.05, 0.4 | 3 of 30 | 2.11 | 0 s | 7 | Fine | numbers |  |
| `death` | 0.9 s | 0.3, 0.55 | 17 of 30 | 5.1 | 0.47 s |  | Fine | numbers |  |

## Zombie nether star

5.6 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 6 s | loop | 70 of 100 | 0.72 | 0.5 s |  | Fine | film | a slow swell travels the length of the backs |
| `walk` | 1.2 s | loop | 72 of 100 | 3.21 | 0.15 s |  | Fine | film | each pair of feet steps behind the next as the backs roll forward |
| `hurt` | 1.2 s | 0.45, 0.75 | 72 of 100 | 2.78 | 0.28 s |  | Fine | film | the shoulder turns away and the flinch runs down the spine |
| `cleave` | 2.2 s | 0.95, 0.85 | 72 of 100 | 15.63 | 0.35 s |  | Fine | film | the tail sends a crest up to the hands and a smaller wave travels back |
| `raise_dead` | 2.75 s | 1.75, 0.6 | 72 of 100 | 13.91 | 0.55 s |  | Fine | film | each back rises slowly and stamps down before the hands land |
| `grasping_dead` | 2.3 s | 1.25, 0.95 | 72 of 100 | 6.86 | 0.57 s |  | Fine | film | a surge overtakes the low reach and hauls the dead up |
| `chain_drag` | 2.4 s | 1.25, 1.05 | 72 of 100 | 8.24 | 0.43 s |  | Fine | film | each pair of feet plants closer to the head until the cast releases the tail |
| `enrage` | 1.8 s | 0.85, 0.9 | 72 of 100 | 5.33 | 0.45 s |  | Fine | film | the first toll sends a shiver from throat to tail |
| `stone_falls` | 1.9 s | 1.05, 0.75 | 72 of 100 | 8.4 | 0.42 s |  | Fine | film | arches against the stone and sends the shock back down the legs |
| `unburdened` | 2.4 s | loop | 71 of 100 | 0.32 | 0.4 s |  | Fine | film | the head comes up and the body ripples faster |
| `unburdened_walk` | 1 s | loop | 72 of 100 | 3.87 | 0.14 s |  | Fine | film | the feet take turns faster with the weight gone |
| `unburdened_cleave` | 2.2 s | 0.9, 1.15 | 72 of 100 | 9 | 0.25 s |  | Fine | film | the backs push up in turn into a wide sweep |
| `stone_lift` | 1.5 s | 1, 0.5 | 72 of 100 | 4.89 | 0.32 s |  | Fine | film | a rolling arch levers the front under the returning stone |
| `death` | 3.4 s | 2.1, 0.9 | 72 of 100 | 5.74 | 0.32 s |  | Fine | film | the dead fall in turn before the trunk gives way and the last legs fold |
| `spawn` | 2.5 s | 1.05, 1.15 | 72 of 100 | 2.33 | 0.53 s |  | Fine | film | the legs wake in turn before the first head rises |

## Zombie netherite

3.4 blocks tall.

| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| `idle` | 6 s | loop | 29 of 40 | 0.19 | 0.17 s |  | Fine | film | rocks between planted hands, the smaller heads stir behind it |
| `walk` | 2 s | loop | 29 of 40 | 3.48 | 0.32 s |  | Fine | film | hauls the hips over each hand, dragging the dead behind |
| `hurt` | 1.2 s | 0.55, 0.65 | 29 of 40 | 1.25 | 0.09 s |  | Fine | film | rolls a shoulder under the blow and sinks back over the hands |
| `cleave` | 2.2 s | 0.55, 0.15 | 29 of 40 | 17.43 | 0.31 s |  | Fine | film | one hand props up the whole body as the other swings down |
| `raise_dead` | 2.75 s | 1.2, 0.55 | 29 of 40 | 17.09 | 0.29 s |  | Fine | film | pulls against the ground, one shoulder rising before the other |
| `grasping_dead` | 2.3 s | 1.15, 0.75 | 29 of 40 | 7.61 | 0.23 s |  | Fine | film | reaches low, then wrenches both hands up |
| `chain_drag` | 2.4 s | 1.15, 0.9 | 29 of 40 | 7.41 | 0.35 s |  | Fine | film | leans into the throw and hauls back with the crook of the elbow |
| `enrage` | 1.8 s | 0.3, 1.15 | 29 of 40 | 15.34 | 0.27 s |  | Fine | film | two downstrokes before it throws its head back |
| `stone_falls` | 1.9 s | 1.05, 0.85 | 29 of 40 | 4.5 | 0.19 s |  | Fine | film | bucks against the chains and sags as the stone lands |
| `unburdened` | 2.4 s | loop | 29 of 40 | 0.33 | 0.12 s |  | Fine | film | searches from side to side with the weight gone |
| `unburdened_walk` | 1.6 s | loop | 29 of 40 | 3.78 | 0.28 s |  | Fine | film | hands take shorter turns carrying the load |
| `unburdened_cleave` | 2.2 s | 0.65, 0.15 | 29 of 40 | 16.44 | 0.39 s |  | Fine | film | arms sweep wide and land together, then come back one by one |
| `stone_lift` | 1.5 s | 1.25, 0.15 | 29 of 40 | 5.79 | 0.15 s |  | Fine | film | one palm holds firm as the back turns under the slab |
| `death` | 3.4 s | 0.75, 1.8 | 29 of 40 | 4.92 | 0.6 s |  | Fine | film | one arm fails, then the other, and the face rolls onto its side |
