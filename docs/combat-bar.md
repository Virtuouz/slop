# The bar for the player's blows

> From 2026-12-27. Stance, speed and footwork have been decided anew since. Where this page differs, the
> [combat-animation skill](../.agents/skills/combat-animation/SKILL.md) wins. The stand and its table still work.

Every new combo is filmed and measured on the same stand before it is judged. This page has the bar and
the first verdicts. How to run the stand is in [testbed/film/README.md](../testbed/film/README.md).

```bash
testbed/film/combat.py sword pair     # film, picture sheet and table of two combos
testbed/film/combat.py sword --data   # only the table, without the game
```

## How to read it

- 1 px is a pixel of the player's model, 1/16 of a block and a little less. A tick is 1/20 s.
- **Light** is a sword, a pair of swords or a dagger, **middle** an axe, **heavy** a hammer or an ultra
  greatsword.
- The numbers find what is wrong. They don't say that a move is beautiful: a move that keeps the whole bar
  still has to be looked at, at full speed first.
- A move that misses a number may be right all the same. Then say why in its pull request, with the film.
- Two films of the sword gave the same numbers within a few tenths, with two exceptions, both in blow 1: the
  edge missed by 7.0 and 8.3 px, and the lead of hips and chest differed by up to 1.6 ticks. So film a lead
  that only just misses the bar twice before mending it.
- The husk stands two blocks away. "Seen by others" and all numbers of the body come from the side view,
  the wrist, elbow and crosshair of the own view from the first person.

## The bar

| | Light | Middle | Heavy | Why |
|---|---:|---:|---:|---|
| From the last hit | 7 to 18 | 13 to 26 | 20 to 37 | The study's ranges. A quick pair and then a longer wait, but nobody stands around |
| Gathering | at least 4 | at least 7 | at least 10 | Weight is a longer wind-up. A link shorter than this can't be read as one |
| Edge is fast for | at most 3.5 | at most 3.5 | at most 3.5 | The owner's rule: whatever hits is fast, however heavy it is. Above half of its top speed for 3 ticks, and one picture for the film |
| Weapon rests between hits | at most 1 | at most 2 | at most 3 | Blows flow into each other: the slowing down of one is the wind-up of the next |
| Edge arrives before (−) or after the server's hit | -1.5 to 1 | -1.5 to 1 | -1.5 to 1 | More is seen as a miss that hurts, or a hit that doesn't. The film's two clocks may be a tick apart |
| Edge misses the body by, px | at most 2 | at most 2 | at most 2 | An edge that hurts goes through what one sees of the body, at two blocks away |
| Meets the body with, 0 grip to 1 tip | at least 0.4 | at least 0.4 | at least 0.4 | The outer half of a blade cuts. Nearer to the grip, the two stand chest to chest |
| Hips turn, ° | at least 25 | at least 30 | at least 35 | Half of the 50 to 80° that a whole combo should have, in every blow |
| Chest turns, ° | at least 50 | at least 60 | at least 70 | The same of 100 to 160° |
| Hips fastest before the edge | 0.5 to 3.5 | 0.8 to 4 | 1 to 5 | From the ground up. Less is all at once, more is a body that is done before its arm begins |
| Chest fastest before the edge | 0.3 to 3 | 0.5 to 3.5 | 0.5 to 4 | Between hips and hand |
| Head sinks, px | at most 8 | at most 9 | at most 10 | The study's deepest catch. Lower is a squat |
| Foot goes, px | at least 4 | at least 5 | at least 8 | 4 to 8 for a short cut, 8 to 12 for a passing step |
| Standing foot slides at the hit, px | at most 1 | at most 1 | at most 1 | One foot carries the blow. A picture of the film moves it by less than one sees |
| Worst foot slides, px | at most 3 | at most 3 | at most 3 | A foot that goes somewhere is lifted |
| Worst jump in one picture, px | at most 1.5 | at most 1.5 | at most 1.5 | Nothing is suddenly somewhere else, but for the strike |
| Wrist, own view, ° | at most 30 | at most 30 | at most 30 | The fist never opens: 28° either way, as in docs/animation.md, and 2 for what lies between two pictures |
| Wrist, seen by others, ° | at most 45 | at most 45 | at most 45 | The same fist from outside. A default of this page: 28° and a little for an arm that has no wrist |
| Elbow from the breastbone, px | at least 0 | at least 0 | at least 0 | An elbow stays on its own side of the breastbone |
| Elbow strays, own view, blocks | at most 0.1 | at most 0.1 | at most 0.1 | The same in the own view, as FlowTest has it |
| Weapon out of the own view | at most 4 | at most 4 | at most 4 | Whoever fights knows where their weapon is |
| Weapon over the crosshair, not striking | at most 1.5 | at most 1.5 | at most 1.5 | Whoever aims sees the aim, but for the strike |
| Longest gap by the shortest | at least 1.4 | at least 1.3 | at least 1.15 | Approved: quick pairs and pauses instead of an even beat |
| Hip height between blows, px | at least 3 | at least 3 | at least 4 | 2 to 4 deep in passing, 5 to 7 on the last blow |
| Blows that look alike | at most 0 | at most 0 | at most 0 | Each blow has a shape of its own: other hand, way or height |
| Last hit to rest | at most 18 | at most 24 | at most 30 | Then the weapon is back upright and at rest. A default of this page |

The numbers come from the study of combat (#458) and the owner's rules: a hand that never opens, elbows on
their own side, a long wind-up and a fast strike, blows that flow into each other, a last blow the player
steers, and a weapon held upright at rest. Not in the table, because one sees it better than one
measures it: can the player steer the last blow, is the rest upright, and is the shape clear from behind.

These are guesses of this page, open to change: 45° for the wrist seen by others, the time to rest, how much
the edge may miss, and the half of the study's turn that every single blow should have.

## First verdicts

Filmed on 2026-12-27 at `c06c8326`. The trial of five blows (#460) is `68ffe1b2`.

**All of today's combos** share three faults, so they are best mended once for all:

- The wrist seen by others stands at 70 to 90°. Only the trial keeps it, at 28 to 46°.
- The beat is even: the longest gap is 1.01 to 1.12 times the shortest (ultra greatsword 1.23).
- But for the ultra greatsword, no edge reaches the body at two blocks. It misses by 3 to 11 px while the husk
  turns red.

| Combo | Weakest moment | Why | What to change |
|---|---|---|---|
| Sword | The hit of blow 1 | The edge stops 7 to 8 px short of the husk. In blow 2 hips, chest and edge arrive all at once (0.1 to 0.3 ticks apart) | Step in by 8 px or more (now 4.0), and start the hips of blow 2 a tick earlier |
| Pair of swords | The wait before blow 3 | The weapons rest 3.5 ticks, and the foot goes 0.6 px. Before blows 2 and 4 they rest 2.3 | Let the end of blow 2 carry the other blade back, and pass a foot in blows 3 and 4 |
| Dagger | The start of blow 1 | The hand snaps 9 px in one picture, from rest into the wind-up. Later the arm cuts alone: hips turn 1 to 9° | Lead into the wind-up over 2 ticks or more, and turn the hips 25° |
| Axe | The start of blow 1, then the wait before blow 2 | The same snap (9.6 px). Then the axe hangs still for 5.4 ticks over hips that turn 2° and feet that stand | A wind-up from the legs, one step of 5 px a blow, and an axe that swings round instead of waiting |
| Hammer | The hit of blow 2 | A good turn (hips 60 to 69°, chest 130°), but the head passes 5.1 px short, and both blows are at the same height | Step 8 px (now 3 to 5), sink into one blow and rise into the other |
| Ultra greatsword | The turn, blow 3 | The planted feet are dragged 22 px over the floor, and 7 to 11 px in the other blows. In 1 to 4 the husk is met with the grip's third of the blade. The blade rests 4.8 ticks before blow 4 | Lift the feet while the dash moves the body, or turn on one. End the dash a block earlier. Two blows look alike: change the height of one |
| Trial of five | The turn, blow 4 | Next to no wind-up of its own (0.3 ticks), and against one who stands the blade is through the body 2 ticks before the hit. In the film it reads as a pirouette with the feet close together, not as a blow | Let the blade trail the hips by 2 ticks more, plant a foot before the edge arrives, and keep a block of distance |

The trial is far ahead of today's pair: every edge goes through the body, no planted foot slides at a hit,
the beat is uneven (2.1), and each blow has a shape of its own. Three more things to mend: the start snaps
(3.3 px), in blows 3 and 5 the edge arrives before the hips are at their fastest, and from blow 3 on the two stand
chest to chest, so the second edge of the last blow can't be seen.
