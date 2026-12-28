# The moves of every kind of weapon

The script for whoever draws them (#471, part of #457). Nothing here is built yet: today's movesets stay in the game until a weapon's new moves are approved.

**Marks.** The order of blows, the guards and the links come from fencing books where [combat-sources.md](combat-sources.md) has one, and each page says so. Every tick, step, reach and angle is ours, a starting value for the eye. Kinds marked * aren't in the game yet; their pace is a proposal.

## The rhythms

![All rhythms on one time axis](combat-moves/pictures/rhythms.svg)

<!-- numbers:overview -->
| Kind | Count | Ticks between hits, last one back to the start | Phrase | Clicks | Steps | Reach: first blow, farthest |
|---|---|---|---|---|---|---|
| Sword | one-two ... and THREE | 8 17 15 | 40 ticks, 3.2 | 3 | 1.9 | 2.4, 2.6 (today 3-3.2) |
| Short sword | one ... two .. three-four | 12 9 6 13 | 40 ticks, 3.2 | 3 | 1.9 | 2.3, 2.3 (today 3-3.2) |
| Dagger | one-two-three ...... STAB | 7 7 14 12 | 40 ticks, 4 | 3 | 1.9 | 1.8, 2.4 (today 2.5-2.8) |
| Hatchet | STAMP-rip ..... STAMP-rip ...... | 5 13 6 16 | 40 ticks, 2 | 2 | 1.4 | 2.2, 2.2 (today 3-3) |
| Mace * | dum ... dum ..... DOOM | 14 17 24 | 55 ticks, 3.3 | 3 | 1.8 | 2.1, 2.3 |
| Sickle * | one-two-three-four-PULL ...... | 6 6 6 6 16 | 40 ticks, 3.2 | 3 | 1.9 | 1.7, 2 |
| Hammer (two hands) | BOOM ....... tok-BOOM | 18 9 23 | 50 ticks, 2 | 3 | 1.9 | 2.7, 2.8 (today 3.2-3.2) |
| Battle axe (two hands) * | ONE ........ two-three-four | 21 8 8 19 | 56 ticks, 2.8 | 4 | 2.3 | 2.8, 2.9 |
| Greatsword (two hands) * | one .. two ........ three-FOUR | 13 25 8 24 | 70 ticks, 4.2 | 4 | 2.4 | 3, 3.2 |
| Ultra greatsword (two hands) | ONE ... TWO .... THREE-DOWN ... DASH | 32 40 18 36 39 | 165 ticks, 6.6 | 5 | 4.1 | 3.2, 4.7 (today 3.5-3.8) |
| Spear (two hands) * | tick-tick ...... swish-tock-THRUST | 6 17 7 8 18 | 56 ticks, 3.5 | 3 | 2.6 | 2.9, 3.6 |
| Scythe (two hands) * | ONE ..... two ... three-four .... FAR .. HOME | 20 13 7 18 8 18 | 84 ticks, 4.2 | 4 | 2.3 | 2.9, 3.4 |
| Paired blades | one-two .... three-four .... TA-DAM | 8 16 9 17 2.5 12.5 | 65 ticks, 5.98 | 5 | 2.8 | 2.2, 2.7 (today 3-3.2) |
| Paired daggers | trr ..... trr ..... TRR | 3 11 3 15 2 16 | 50 ticks, 5.75 | 3 | 1.5 | 1.7, 2.3 (today 2.5-2.8) |
| Paired hatchets or maces | drum, drum, drum, drum ....... DA-DUM | 16 16 16 26 2 24 | 100 ticks, 5.75 | 5 | 2.9 | 2, 2.4 (today 3-3) |
| Sword and dagger | ONE . two-three ..... FOUR ... FIVE-six | 9 5 16 12 2 13.8 | 57.78 ticks, 5.98 | 4 | 2.5 | 2.3, 2.7 (today 3-3.2) |
<!-- /numbers:overview -->

*Phrase*: its length and its damage, where 1 is a single swing. *Steps*: all of them together, in blocks. *Reach*: step and blade of one blow together, from where the player stood.

**Short weapons reach less than today**, because a blow now hits only where the blade really is: a sword's first cut 2.4 blocks instead of 3, a hatchet's 2.2, a dagger's 1.8 instead of 2.5. The steps win back a part. Longer steps would make every tap a leap. **Decided:** we try it like this first. If it feels too short in the game, the weapons get longer, not the steps.

## Rules for every kind

**The dance**
- Slowing down is winding up. The column "Into the next" is the most important one: there is no pose called "end of swing".
- The beat is uneven, but the whole phrase takes as long and does as much damage as today.
- Order of a blow: foot, hip, chest, shoulder, elbow, fist, weapon. They brake in the same order, so the hip is already turning back while the weapon still flies.
- Heavy means a longer way to gather and a later weapon. The strike itself is as fast as a dagger's: at most 3 ticks.
- A blocky hand stays closed. The wrist gives at most 28 degrees, the elbow stays on its own side, and the rest comes from feet, hips and shoulders.

**Clicks**
- One click, one part of the phrase. Hits less than 7 ticks apart belong to one click, because nobody can click that evenly.
- Clicks in the middle of a swing still do nothing.
- The first hit comes a little later than today, so that there is something to see before it: sword and hatchet 4 ticks after the click (today 2 and 3), dagger 3 (2), paired blades 5 (2), as in #460. Hammer 7 as today, ultra greatsword 8 (7).
- Every click pays for its own time, within a quarter more or less. Stopping early is never a trick to do more damage.
- Some phrases have more hits than today (hatchet 4 instead of 2, hammer 3 instead of 2). **Effects that trigger on a hit must count by the hit's share of the damage**, or those weapons get stronger.

**Steps and reach**
- A blow hits where the weapon passes. The numbers for a step are the most it goes: it stops when the enemy is at the weapon's end, and never pushes into them.
- The foot lands a tick before the hit. Ledges, walls and crowds stop a step as they do now.
- The lengths of the weapons are estimates. Whoever draws a kind measures the real model and corrects `tip`.

**Ways in**
- Out of a sprint, a jump, a roll and a perfect block, a first blow of its own **stands for** one click of the phrase: it takes that click's time and damage, and the phrase goes on after it. So a way in is never stronger, only better placed.
- A jump blow lands feet first, then the weapon. It has no bonus beyond today's critical hit.

**The last blow** can be steered with the movement keys for blades and points, the scythe among them. Hammer, mace, battle axe and paired heads can't: there the weight decides, and that is their character.

**Very strong blows** interrupt ordinary creatures, never bosses: every heavy attack, and the last blow of mace, hammer, battle axe, scythe and ultra greatsword.

**Never, for any kind:** a weapon that goes back the way it came to wind up again, a hinge in the wrist, hips that slide forward and back, a corner in the path, both arms doing the same.

## Who shares what

| Head | One hand | Two hands |
|---|---|---|
| Straight blade | [Sword](#sword), [short sword](#short-sword) | [Greatsword](#greatsword) |
| Great blade | - | [Ultra greatsword](#ultra-greatsword) |
| Short blade | [Dagger](#dagger) | [Spear](#spear) |
| Axe | [Hatchet](#hatchet) | [Battle axe](#battle-axe) |
| Hammer | [Mace](#mace) | [Hammer](#hammer) |
| Scythe blade | [Sickle](#sickle) | [Scythe](#scythe) |

Blows are drawn from eight shared moves, named by `move` in the data: falling cut, level cut, rising cut, straight down, thrust, hook and pull, butt, full turn. A sword's and a mace's falling blow are the same clip with other weight, length and grip. What a kind owns is the order, the beat and the links.

| Held | Uses |
|---|---|
| Vanilla swords | Sword |
| Short swords | The sword's numbers, with [moves of their own](#short-sword). Not a kind of its own |
| Vanilla axes | Hatchet |
| Two swords, short swords or sickles | [Paired blades](#paired-blades); a sickle's cuts curl inwards |
| Two daggers | [Paired daggers](#paired-daggers) |
| Two hatchets or maces, or two-handed weapons made to fit one hand | [Paired heads](#paired-hatchets-or-maces) |
| A long and a short one | [Sword and dagger](#sword-and-dagger); the longer one takes the sword's part |
| Named weapons | May have moves of their own |

A faster or slower weapon stretches the whole phrase, but the strikes stay as they are: the difference goes into the gathering.

---

# One hand

## Sword

**Idea:** a waltz. Two cuts from the hips, then the blade hangs behind the head for a breath and falls.
**Source:** Meyer's six-cut drill for the dusack, 1570: Wrath, Middle and High cut.

<!-- numbers:sword -->
![Sword: the way of each blow](combat-moves/pictures/sword.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Wrath cut** | 0 / **4** / 8 | 0.7 right | 23 % | falls from the back foot onto the right | right hip, then shoulder | From high right to low left through neck and hip. | The hilt climbs past the left hip while the blade still runs out. That climb is the wind-up of two. |
| 2 | **Middle cut** | 8 / **12** / 21 | 0.3 left | 30 % | on the right foot, the left closes up behind it | left elbow side opens, hips turn right | Level, back from left to right, a hand higher than the first cut ended. | The blade does not stop on the right. It rises over the shoulder and hangs behind the head: the long "and". |
| 3 | **High cut** | 21 / **29** / 40 | 0.9 right | 47 % | sinks deep over the right knee | hips drop first, both shoulders follow square | Straight down the middle out of the round. | Ends low left, point down. The point rises past the left shoulder back into the first cut. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Wrath from the shoulder** | - | 4 / 18.75 | 0.9 right | Held: blade hangs down behind the right shoulder, the point sinks a little with the breath. Let go: back heel, hip, shoulder, one wide falling cut. It runs once round back to the shoulder. |
| Out of a sprint | **Cut in passing** | click 1 | 4 / 8 | 1 left | Blade carried low behind the right hip. Brake on the left foot, let the hip swing past it, cut level. |
| Out of a jump | **Falling high cut** | click 3 | 7 / 19 | 0.3 both | Knees tuck, blade over the head. The feet land one tick before the edge, the knees take the rest. It ends the phrase. |
| After a roll | **Cut out of the crouch** | click 2 | 4 / 13 | 0.4 right | Come up off the front leg. The blade rises with the body from low left. The high cut follows. |
| After a perfect block | **Round and answer** | click 2 | 4 / 13 | 0.5 left | The blow slides off the hanging blade and drives it round. Step off the line, cut from the side it left open. The high cut follows. |

Steered last blow, in blocks: forward 0.9, back 0.6, left 0.7, right 0.7.
<!-- /numbers:sword -->

**You know it by** the long "and" before THREE. **First person:** the hand stays in the picture low left between one and two; the edge leaves it.
**Must not happen:** the second cut starting on the line the first one ended on; the blade turned over on the spot; a stop behind the head. It drifts there.

## Short sword

**Idea:** closing in. Each blow comes sooner and smaller than the one before, until you stand at arm's length.
**Source:** Silver's hand that starts before the foot, and Meyer's rule that every cut can turn into a thrust. The order is ours.

<!-- numbers:short_sword -->
![Short sword: the way of each blow](combat-moves/pictures/short_sword.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Reaching cut** | 0 / **4** / 11 | 0.8 right | 28 % | thrown forward onto the right foot | the hand first, then the foot | Falling cut from the right with a long arm: it has to bridge the gap. | The rear foot closes up. The hilt lifts across the chest, the arm is already shorter. |
| 2 | **Turning cut** | 11 / **16** / 21 | 0.4 left | 25 % | between the feet, hips low | right elbow pulls back | Level back cut from left to right, arm half bent. | Elbow comes to the ribs, blade stands up close beside the head. |
| 3 | **Short cut** | 21 / **25** / 28 | 0.2 right | 16 % | on the front foot | forearm and shoulder, elbow stays home | A tight falling cut at the neck. Half the way of the first one. | The blade stops low left with the point already forward: that is the draw. |
| 4 | **Close thrust, *same click*** | 28 / **31** / 40 | 0.5 left | 31 % | pushed off the back foot, chest almost over the hilt | back heel, then hip and fist together | Straight up and in from the left hip, free hand covering. | The fist comes back to the right shoulder over a small round, one step's breath. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Long diagonal** | - | 4 / 18.75 | 0.9 right | Held: fist beside the brow, weight back. Let go: spring off the back leg, one long diagonal, the shoulder goes through with it. |
| Out of a sprint | **Upward cut on the run** | click 1 | 4 / 11 | 1.1 left | Blade low beside the leg. Brake left, the right shoulder turns up through the cut. |
| Out of a jump | **Chop onto one knee** | click 1 | 4 / 11 | 0.3 left | Rear heel tucks, short chop down, land soft on the left foot with the hilt already rising. |
| After a roll | **Flick out of the roll** | click 2 | 4 / 10 | 0.4 right | Unwind off the lead leg, low cut left to right. The quick pair three-four follows at once. |
| After a perfect block | **Straight answer** | click 3 | 4 / 19 | 0.5 right | The guard drops, the point is already in line. A thrust over the turned weapon, no wind-up to see. |

Steered last blow, in blocks: forward 0.5, back 0.8, left 0.6, right 0.6.
<!-- /numbers:short_sword -->

**You know it by** the acceleration: 12, 9, 6. No other light weapon speeds up. **First person:** the arm gets shorter with each blow.
**Must not happen:** four cuts of the same size, or a long lunge at the end. That would be the sword.
**Decided:** it only has its own moves. It isn't a kind of its own and keeps the sword's numbers.

## Dagger

**Idea:** boxing. Three small ones to keep their hands busy, a pause that hides the knife, then the one that counts.
**Source:** Meyer's dagger drill of 1561 for the order, Fiore for the covering hand.

<!-- numbers:dagger -->
![Dagger: the way of each blow](combat-moves/pictures/dagger.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Slash** | 0 / **3** / 7 | 0.6 right | 16 % | light on both feet, knees bent | shoulders against hips | Short falling slash, elbow in front. | The fist turns over a still elbow, the point makes a small drop. |
| 2 | **Back slash, *same click*** | 7 / **10** / 14 | 0.2 left | 19 % | gathered on the right foot | right shoulder opens | Rising flick from left to right, up to the cheek. | The fist is up at the cheek: it only has to drop. |
| 3 | **Drop slash** | 14 / **17** / 27 | 0.2 right | 28 % | sinks onto the front knee | right shoulder rolls over | Steep slash from the cheek down. | The hand falls to the right hip and stays low there while the feet close up. The empty hand comes forward and hides it. |
| 4 | **Stab from the hip** | 27 / **31** / 40 | 0.9 right | 38 % | a full lunge over the front knee | back foot, hip, then the arm | Low, straight, a little upward, under the ribs. | Out again faster than it went in. The free hand takes its place in front. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Both fists on the knife** | - | 3 / 14 | 0.8 right | Held: free hand closes over the grip fist, both above the brow. Let go: step in deep and fold over the knife. Then the fists part again. |
| Out of a sprint | **Running stab** | click 1 | 4 / 14 | 1.1 left | Lean in, plant the left foot outside, the arm shoots out of the run. Then on to the drop slash. |
| Out of a jump | **Stab from above** | click 2 | 3 / 13 | 0.2 both | One knee lifts, fist high, the whole small weight comes down behind the point. |
| After a roll | **Up from the floor** | click 2 | 3 / 13 | 0.4 right | Spring off the rear leg with the point first. The stab from the hip follows. |
| After a perfect block | **Hand aside, point in** | click 3 | 3 / 13 | 0.6 left | The free hand brushes the weapon away, in the same time the stab goes in. |

Steered last blow, in blocks: forward 0.9, back 0.9, left 0.8, right 0.8.
<!-- /numbers:dagger -->

**You know it by** the three light taps and the silence before the stab. **First person:** the empty hand is always in front, except in the stab.
**Must not happen:** a still free hand; big arcs; feet that stand; a change of grip.

## Hatchet

**Idea:** a stamping dance. It falls, it sticks, it is torn out, and the tearing out is the next wind-up.
**Source:** thin. Hooking with the beard is in the sagas and in Meyer's halberd; the rest is what the weapon does.

<!-- numbers:hatchet -->
![Hatchet: the way of each blow](combat-moves/pictures/hatchet.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Falling chop** | 0 / **4** / 6 | 0.7 right | 30 % | drops onto the right foot with a stamp | right shoulder, wrist firm | From high right into neck and collarbone, edge first. The head stays in for two ticks. | The body does not stop with the axe: the hips are already going back. |
| 2 | **Tear out, *same click*** | 6 / **9** / 18 | - | 15 % | back over the left heel | hips, back, elbow | Beard first, back to the right hip. | The pull throws the axe up behind the shoulder and over the head. |
| 3 | **Splitting chop** | 18 / **22** / 25 | 0.7 right | 38 % | everything on the front knee | both hips square, belly tight | Straight down out of that lift. Sticks for three and a half ticks while the body sinks behind the haft. | Free hand on the hip, heel already digging in. |
| 4 | **Rip free, *same click*** | 25 / **28** / 40 | -, then 0.4 back | 18 % | thrown onto the back foot | back heel, hips, elbow to the hip | Beard first and with the whole weight, one step back with it. | The hand slides up the haft, the axe goes to the shoulder. The longest breath of all short weapons. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Whole-turn chop** | - | 7 / 32 | 1 right | Held: axe far behind, back turned to the enemy. Let go: hips unwind, the arm comes last. It bites and is torn out over a step back. |
| Out of a sprint | **Running chop** | click 1 | 4 / 18 | 1 right | The last stride becomes the stamp. It bites and is torn out over the braking foot. |
| Out of a jump | **Bite from above** | click 2 | 4 / 22 | 0.2 both | Heels up behind, haft over the head. Land wide, stick, rip free. |
| After a roll | **Back of the head** | click 1 | 4 / 18 | 0.4 left | Rising out of the crouch from low left with the blunt back of the head. The axe is never turned over; it runs on up over the right shoulder. |
| After a perfect block | **Beard pulls it down** | click 2 | 4 / 22 | 0.3 left | The beard drags the weapon down and aside, the head goes on over it into the body, and out. |

Steered last blow, in blocks: back 1, left 0.5, right 0.5.
<!-- /numbers:hatchet -->

**You know it by** the double beat of each click: a thud and a rip. **First person:** the tear comes straight at the eye, then past it.
**Must not happen:** a body that freezes with the stuck axe; a blade pulled out like a sword; an axe without a beard that hooks (it bites and is levered up instead).

## Mace

**Idea:** a bell clapper. Each swing goes wider, takes longer and lands harder.
**Source:** none for fighting. The path behind the back is how Indian wrestlers swing the gada.

<!-- numbers:mace -->
![Mace: the way of each blow](combat-moves/pictures/mace.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Falling blow** | 0 / **5** / 14 | 0.6 right | 26 % | over the right foot | right hip, high elbow | From behind the shoulder down to the left. | It swings through past the knee like a bell clapper and up behind the left shoulder. |
| 2 | **Back blow** | 14 / **19** / 30 | 0.4 left | 29 % | left foot, body leaning away from the head | left hip, elbow still high | Falling a little from left to right. No turning over: every side of a mace hits. | The head runs out right and drops behind the back. The elbow points at the enemy and waits for it. |
| 3 | **Crusher** | 30 / **36** / 55 | 0.8 right | 45 % | both knees give, all weight under the blow | knees, belly, then the elbow opens | Up from behind the back, over the head, straight down. | It bounces a hand high. The bounce is not braked: it is taken up and round to the shoulder. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Once round behind the back** | - | 6 / 26.67 | 0.8 right | Held: the head swings slowly behind the back like a pendulum. Let go: it goes once down and round, then over the top. |
| Out of a sprint | **Shoulder and blow** | click 1 | 5 / 14 | 1 left | Mace trailing low. The left shoulder goes in first, the head follows round it. |
| Out of a jump | **Meteor** | click 3 | 6 / 25 | 0.2 both | Hangs behind the back all through the air. Lands with the feet, bounces with the knees. |
| After a roll | **Swing up out of the roll** | click 2 | 5 / 16 | 0.4 right | The head was left behind by the roll and now overtakes the body from the left. |
| After a perfect block | **Shove and temple** | click 1 | 4 / 14 | 0.4 left | Shove with the haft between the hands, then a short level blow. |
<!-- /numbers:mace -->

**You know it by** the growing gaps: 14, 17, 24. It has no quick pair at all. **First person:** the high elbow carries the picture while the head is behind you.
**Must not happen:** the mace turned over between blows (every side hits); a braked bounce; an arm that lifts the head from rest.

## Sickle

**Idea:** picking fruit, very fast. Four small cuts without an accent, then the hook behind the guard and the pull.
**Source:** Mair's sickle plays, about 1540: cut, and pull back at once. The run of four is ours.

<!-- numbers:sickle -->
![Sickle: the way of each blow](combat-moves/pictures/sickle.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **High hook** | 0 / **3** / 6 | 0.4 right | 14 % | on the balls of the feet | elbow ahead of the hand | Right to left at the neck, curling in: the path is a comma. | The curl ends at the left ribs, the point already looks right. |
| 2 | **Point back, *same click*** | 6 / **9** / 12 | 0.2 left | 14 % | on the front foot | back of the fist | Left to right with the point ahead. | A small loop out right, hand dropping to the hip. |
| 3 | **Low hook** | 12 / **15** / 18 | 0.4 right | 16 % | knees bend, one hand lower | elbow again | Same comma, at the thigh. | Curls in at the belt. |
| 4 | **Point up, *same click*** | 18 / **21** / 24 | 0.2 left | 16 % | rises out of the knees | shoulder opens | Low left to high right. | The hand is already over the head. |
| 5 | **Hook and pull** | 24 / **27** / 40 | 0.7 right, then 0.5 back | 41 % | lunges in, then sits back on the left foot | fist over the top, then hips and elbow | Over the guard, point behind it, and draw to the belt. | The pull is the breath: step back, sickle returns beside the head, free hand out in front. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Hook and turn past** | - | 3 / 17.5 | 0.8 left | Held: sickle behind the ear, free hand pointing. Let go: hook at the neck and turn past the enemy, pulling as the body goes by. |
| Out of a sprint | **Reaping in passing** | click 1 | 4 / 12 | 1.1 left | Arm out wide, blade level, the run does the cutting. Curl in as you brake. |
| Out of a jump | **Hook from above** | click 3 | 4 / 16 | 0.2 both | Over the guard from above. Land, pull, sit back. |
| After a roll | **Low hook from the crouch** | click 2 | 3 / 12 | 0.4 right | Stay low out of the roll and take the leg first. |
| After a perfect block | **Turn it aside, hook behind** | click 3 | 3 / 16 | 0.4 left | The curve catches the weapon and turns it outward. The point goes round behind and pulls. |

Steered last blow, in blocks: back 1, left 0.8, right 0.8.
<!-- /numbers:sickle -->

**You know it by** four even ticks and a long step out. **First person:** each cut is a comma that curls towards you.
**Must not happen:** straight cuts; arcs as wide as a sword's; a pull done by the arm alone.

---

# Two hands

## Hammer

**Idea:** ringing a bell. The hammer dances and you go with it.
**Source:** *Le Jeu de la Hache*, about 1460: the butt jab that is already the lift of the next blow. The level sweep and the overhead are today's two, which the owner likes.

<!-- numbers:hammer -->
![Hammer (two hands): the way of each blow](combat-moves/pictures/hammer.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Level sweep** | 0 / **7** / 19 | 0.7 right | 38 % | passes from the left foot to the right, hips leaning away from the head | hips and feet, the arms only hold on | Right to left at the ribs. | The head keeps its speed, climbs behind the left shoulder. The front hand slides up the shaft towards it. |
| 2 | **Butt jab** | 19 / **25** / 29 | 0.4 left | 16 % | forward on the left foot, shoulders square | left hand, belly | The butt end goes straight at the face while the head is still behind. | Pushing the butt forward throws the head up and over. The jab is the lift of the last blow. |
| 3 | **Overhead** | 29 / **34** / 50 | 0.8 right | 46 % | sinks between both feet, seat low | knees, belly, hands slide together | Straight down into the ground. | It bounces. Stand up under the bounce and let it carry the hammer to the right shoulder. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Long way round, then down** | - | 9 / 40 | 0.8 right | Held: head low behind the right leg. Let go: it goes back first, then up behind and over. The long way is the wind-up; nothing stops and starts again. |
| Out of a sprint | **Butt first** | click 1 | 4 / 19 | 1 left | Dig in the heel; the run goes through the shaft into a short jab. The head swings on into the next lift. |
| Out of a jump | **Ground breaker** | click 3 | 6 / 21 | 0.2 both | Heels behind, hammer behind the back. The feet land, then the head, late. |
| After a roll | **Side blow from the knee** | click 1 | 7 / 19 | 0.5 right | Come up off the bent leg, the head swinging out low and rising after the hit. |
| After a perfect block | **The butt answers** | click 2 | 4 / 10 | 0.4 left | The blow is caught between the hands, the arms give, the butt goes in where it came from. The overhead follows. |
<!-- /numbers:hammer -->

**You know it by** the dry "tok" right before the last BOOM. **First person:** the head stays out of the picture while it rises, the shaft crosses low.
**Must not happen:** lifting the head from rest; a slow strike; hands that don't slide; the jab as a separate little push.

## Battle axe

**Idea:** a Cossack dance: round, then stamp, stamp, stamp.
**Source:** Meyer's halberd, 1570: cut, tear back with the hook along the same line, and the jerk round the head.

<!-- numbers:battle_axe -->
![Battle axe (two hands): the way of each blow](combat-moves/pictures/battle_axe.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Falling cut** | 0 / **6** / 21 | 0.7 right | 34 % | passes onto the right foot | right hip under the falling head | High right to low left. | It runs past the leg, up behind, and once round over the head. The front hand slides up to steer the ring. |
| 2 | **Cut out of the ring** | 21 / **27** / 31 | 0.6 left | 20 % | the left foot steps under the ring | hips ahead of the axe by a quarter turn | Level, right to left again: the ring has not changed its sense. | The hips are already sitting back when the blade reaches the left. |
| 3 | **Tear back** | 31 / **35** / 39 | 0.2 left | 15 % | on the back foot, front foot drawn in | back and rear elbow | Along the same line, hook ahead, rising. The axe is not turned over. | Runs up over the right shoulder. The front foot is free for the last step. |
| 4 | **Stamp cut** | 39 / **43** / 56 | 0.8 right | 31 % | a wide stamp, both knees deep | right hip and shoulder as one | Falling again, on the line of the tear. | A slow round over the left shoulder brings it home. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Ring and fall** | - | 7 / 34 | 0.9 right | Held: axe over the head, edge back. Let go: one full ring over the head, then the falling cut out of it. |
| Out of a sprint | **Long low cut** | click 1 | 6 / 21 | 1.1 left | Axe trailing behind. Plant left, the head overtakes the body. |
| Out of a jump | **Splitting cut** | click 4 | 4 / 17 | 0.2 both | Straight down behind both knees. It ends the phrase. |
| After a roll | **Tear from the ground** | click 3 | 4 / 8 | 0.3 left | Hook low, stand up, pull it through. The stamp cut follows. |
| After a perfect block | **Hook it down** | click 3 | 4 / 8 | 0.3 left | The hook drags the weapon aside and runs on up over the right shoulder. The stamp cut comes down after it. |
<!-- /numbers:battle_axe -->

**You know it by** one blow, a whole ring of silence, then three in a row. **First person:** the blade lies flat to the eye during the ring.
**Must not happen:** the pace of the hammer; the axe turned over for the tear; a pause between two, three and four.

## Greatsword

**Idea:** a grand waltz with a partner heavier than you. The blade never stops and never comes back the way it went.
**Source:** Figueiredo's *Montante*, 1651, the best book there is for this: cut, ringed cut, the ring against many, and the thrust that grows from its end. One step to each blow.

<!-- numbers:greatsword -->
![Greatsword (two hands): the way of each blow](combat-moves/pictures/greatsword.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Rising cut** | 0 / **6** / 13 | 0.7 right | 20 % | onto the right foot, hips rising | right foot and hip | From low right up to the left: the cut lifts the hands to the brow. | On over the head and behind the shoulders, without a halt. |
| 2 | **Ringed back cut** | 13 / **19** / 36 | 0.6 left | 29 % | onto the left foot | left hip, chest a tick later | Falls over the left arm, level through to the right. | The blade never comes back. It climbs behind the right shoulder and goes round over the head: the long silence. |
| 3 | **Full ring** | 36 / **44** / 47 | 0.6 right | 19 % | turns on the left foot, lands on the right | hips a quarter turn ahead of the blade | The whole circle drops to chest height and passes all sides, still left to right. | Hands stay right, arms crossed. Only the point swings forward into line. |
| 4 | **Thrust from the end of the ring** | 47 / **52** / 70 | 0.5 left | 32 % | feet stand, the weight goes from back to front | back leg, then both hands as one | Straight over the crossed arms. | Pulling back lets the blade fall right and behind: the first cut again. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Ring, then the point** | - | 6 / 26.67 | 1.2 right | Held: hilt at the right shoulder, pommel against it, point at the enemy. Let go: drive off the rear leg behind the point, then let it fall out low right. |
| Out of a sprint | **Wave cut** | click 1 | 6 / 13 | 1.1 right | Blade streams behind. The first braking step throws it forward and up. |
| Out of a jump | **Straight down** | click 2 | 6 / 23 | 0.2 both | Blade falls over the shoulder in the air. The feet are down before the edge. The ring gathers out of the crouch. |
| After a roll | **Low ring** | click 2 | 6 / 23 | 0.4 left | Up off the outside foot in a wide low cut. The ring follows. |
| After a perfect block | **Back edge, step across** | click 3 | 5 / 11 | 0.5 right | The weapon glances off high. Step across and turn the back edge in below it. The thrust follows. |

Steered last blow, in blocks: forward 0.5, back 0.7, left 0.7, right 0.7.
<!-- /numbers:greatsword -->

**You know it by** the long silence in the middle while the blade goes round overhead. **First person:** hands and hilt pass over the view, never the blade flat across the eyes; the view doesn't turn with the ring.
**Must not happen:** dragging, touching the ground or a halt. That is the ultra greatsword.

## Ultra greatsword

**Idea:** the blade is the heavier of the two. You drag it, it drags you.
**Source:** the owner's phrase, blow by blow: horizontal, horizontal, whirlwind, overhead smash, then the dash.

<!-- numbers:ultra_greatsword -->
![Ultra greatsword (two hands): the way of each blow](combat-moves/pictures/ultra_greatsword.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **First horizontal** | 0 / **8** / 31 | 0.5 right | 19 % | dragged up from the right foot, passes onto it | right leg and hip, the blade a quarter turn late | Off the ground behind, level, right to left. | Goes round the back, low, and drags. The hips stop first, the blade last. |
| 2 | **Second horizontal** | 31 / **40** / 70 | 0.5 left | 20 % | from the left foot over the right, leaning far away from the blade | left hip, chest, then arms | Level, left to right. | Runs out behind the right side, sinks nearly to the ground. The body keeps turning after it: the whirl has begun. |
| 3 | **Whirlwind** | 70 / **80** / 90 | 0.5 right | 14 % | turns on the left foot under the blade | head and hips first, the blade pulled along | One full turn with the blade out level. | The turn is not braked. It is steered upwards: one hand lower, blade climbing behind the right shoulder. |
| 4 | **Overhead smash** | 90 / **98** / 124 | 0.6 left | 26 % | from full stretch into a deep crouch | belly folds, knees give, arms last | Out of the whirl straight over the head into the ground. | The blade lies in the ground and rests. The body rises first and walks round it; the blade is dragged low behind the right side. |
| 5 | **Dash cut** | 124 / **134** / 165 | 2 right | 20 % | the whole body leans into the way, back foot trailing | the leading shoulder, then the back leg | Two blocks flat over the ground in five ticks, blade cutting low across as the feet stop. | Goes round the back again, slow, to the drag on the right. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Front flip slam** | - | 16 / 45 | 2.6 both | Held: a deep crouch, chest on the knee, the blade dragged as far out behind as the arms go. Let go: the blade starts alone, comes up from behind and over the head, and takes the body with it. The body tucks and goes over the hilt while the blade passes under it. Both feet land together, the blade a tick later, knees deep. It lies in the ground for 14 ticks. Then the body rises, walks round it and drags it low behind the right side. |
| Out of a sprint | **Dragged up** | click 1 | 8 / 31 | 1.1 right | The blade ploughs behind the run. Brake wide on the right, it swings past the body. |
| Out of a jump | **Falling cleave** | click 4 | 8 / 34 | 0.3 left | In the air the body is wound up to the right, the blade high behind the right shoulder. Land, left foot ahead, and unwind: it falls slantwise through the front, never sticks, and runs on round the back into the drag. |
| After a roll | **Rising horizontal** | click 2 | 9 / 39 | 0.5 right | The roll leaves the blade behind on the left. Stand up and let it follow. The whirlwind comes next. |
| After a perfect block | **Yield and whirl** | click 3 | 8 / 20 | 0.5 left | Give way with the blow, turn with it, and come out of the other side as the whirlwind. |

| Front flip slam | Tick | |
|---|---|---|
| Let go | 0 | out of the deep crouch |
| Last moment to roll | 3 | the blade is coming up behind, the feet still stand |
| Take-off | 5 | both feet |
| First pass cuts | 5.4 to 7 | damage 0.3 |
| Top | 10 | 1.2 blocks up, body upside down |
| Feet land | 15 | 2.6 blocks ahead |
| **Blade in the ground** | **16** | damage 1.7, its end 5.4 blocks from the start |
| Blade comes out | 30 | it has rested 14 ticks |
| Free again | 45 | blade low behind the right side |

Steered last blow, in blocks: forward 2, back 2, left 2, right 2.
<!-- /numbers:ultra_greatsword -->

**The heavy attack: a front flip slam.** The mass is in the blade. It starts first, and the body only hangs on to it.

- **The weight shows at the top.** For two ticks, just before it, the blade hangs nearly still under the body, its end just over the ground, and the body goes over it as over a pole. The hilt is at the belly, the knees at the chest. With straight arms the blade would plough the ground. Then everything opens at once.
- **Where it hurts.** Only ahead, and only twice: a light first pass as the blade comes down in front of the leap (0.3), and the slam (1.7). The slam cuts in the last tick alone, from a hand over a creature's head down to the ground. Going up, under the body and behind, the blade hurts nobody, so it has no trail there either. Only the slam interrupts, and it carries all the stagger.
- **Unlike its neighbours.** In its last quarter the body lies in the air with its back to the ground, and then both feet land side by side. The phrase's overhead smash never leaves the ground, comes out of a whirl and lands on the left foot. The jump attack was too close, so it changed: it now falls slantwise, left foot ahead, and runs on round the back without sticking.
- **First person.** The view never turns over and never tilts. Held: the hilt low at the right edge. Let go: the blade rises past on the right and is gone over the top. At take-off the view dips a little (not with view bobbing off, as with a roll). The blade flashes down through the middle, hilt and fists pass close under the eye, and for a moment there is only the ground ahead and the height. Then the blade comes down through the middle from above. The hit: one short knock downward, and the blade lies in the picture until it is pulled out to the right.
- **A roll** counts while it is held and up to tick 3. Then the blade has you: in the air a roll does nothing. As soon as the slam is over, a roll leaves the blade's rest early.
- **Hit in the air:** the damage counts in full, and the flip goes on. A push moves the landing. Whoever aims at the leaper hits an upright body at the height of the leap, not the turning picture. What stops every move stops this one too: the body turns on forward to its feet, never back, and there is no slam.

| Where | What happens |
|---|---|
| Less than 3 blocks of air anywhere on the way | A smash with both feet on the ground: the blade comes up behind, once over the head and down. Same ticks, one blow of 2 damage, 0.6 blocks ahead. A usual room 3 blocks high is enough for the flip |
| In water or lava, or let go in the air | The same smash |
| No room ahead, or an enemy close | The flip goes up and over as far as there is room, on the spot if need be. It never lands in somebody. A wall between eyes and victim protects |
| An edge | As with every step it stops there, and turns over on the spot. It only leaps down where there is ground up to 1.5 blocks lower |
| Up to 1.5 blocks down | Lands up to 3 ticks later. The blade waits over the head, just before the slam, and the whole attack takes that much longer |
| Up a slab or one block | Lands up to 3 ticks sooner. The blade makes up for the rest of its way in the first tick on the ground |
| The ground is gone, or water where it should land | No slam. The body comes upright and falls |

It counts for the full combo as today's heavy attack does: not at all, and it breaks a running one.

**In the engine** it is a move of its own with `least` 1.8, because a leap can't follow a weapon's speed: a faster weapon rests less and leaps the same. Leap and landing are two nodes: `launch` 5, `land` 12 to 18, first pass in the one, slam in the other. Three things don't fit yet:
- `ways` can't ask for air above. It needs a condition like `low` for the smash on the ground.
- An early landing starts the second node with the blade ahead of where it was. The picture has to blend that within a tick.
- A leap must be looked at before take-off for its headroom, and for ground at its end.

**You know it by** two huge slow beats, then the whirl that tumbles into the smash: 18 ticks instead of 40. **First person:** the turn doesn't move the view, the hilt passes.
**Must not happen:** a dash that looks like quick walking (the body leans flat into it, back foot trailing, no steps); a slow strike; a blade carried instead of dragged; the player waiting for the smash to end before the body moves; a flip that looks like an acrobat's jump with a sword in hand.
**Stays as today:** the bonus for full combos, and the ways of the dash: ahead, back with a small hop, left, right.

## Spear

**Idea:** a snake. Little circles, then a sudden line.
**Source:** Wu Shu's round point, 17th century, and Fiore's counter with the butt.

<!-- numbers:spear -->
![Spear (two hands): the way of each blow](combat-moves/pictures/spear.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Thrust** | 0 / **4** / 7 | 0.4 left | 16 % | a little back, side on, left foot in front | rear hand from the hip | Straight along the look, shaft running through the front hand. | Drawn back only half way. The point draws a small round with both hands turning. |
| 2 | **Thrust again, *same click*** | 7 / **10** / 22 | 0.4 left | 23 % | falls further forward | rear hand, then shoulder | Out of the round, longer than the first. | The point does not come home. It veers out right, the front hand slides back. |
| 3 | **Sweep** | 22 / **27** / 31 | 0.6 right | 17 % | passes onto the right foot | hips, body turning square | Level, right to left, with the blade. | The turn that carries the blade behind brings the butt forward. |
| 4 | **Butt, *same click*** | 31 / **34** / 38 | 0.3 left | 11 % | over the left foot | right hand pushes, left pulls | The butt rises at the chin. | The blade is behind and falls over the head back into line. |
| 5 | **Long thrust** | 38 / **42** / 56 | 0.9 left | 33 % | far over the left knee, rear arm fully out | back heel, hip, rear hand | The whole length, straight. | Back half way, feet gather, point never still. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Pass and let the shaft run** | - | 4 / 22.4 | 1.2 right | Held: point low, rear hand far back. Let go: a full passing step, the shaft runs through the front hand until both fists meet. Draw back short. |
| Out of a sprint | **Couched run** | click 1 | 4 / 22 | 1.1 left | Shaft under the arm. The run goes straight through the point, then brake into the round. |
| Out of a jump | **Point down** | click 2 | 5 / 16 | 0.3 left | Rear heel tucks, the point looks down first and the body follows it. Rock back into line. |
| After a roll | **Up the middle** | click 3 | 4 / 18 | 0.6 left | Point first from low, stand up behind it. It ends the phrase. |
| After a perfect block | **Beat and thrust** | click 3 | 3 / 18 | 0.4 left | One small circle beats the weapon aside, the same circle ends in the thrust. |

Steered last blow, in blocks: forward 0.9, back 0.9, left 0.5, right 0.5.
<!-- /numbers:spear -->

**You know it by** the double tick at the start: no other weapon hits again so soon at that distance. **First person:** the point stays on the crosshair and draws its circle there; it never shoots at the eye when it is drawn back.
**Must not happen:** a front hand that holds on (the shaft slides through it); a full pull back between one and two; a point that ever stands still.
**Price:** close up, only the butt helps.

## Scythe

**Idea:** the scythe never rests. It circles the body, over the head, behind the back, from hand to hand, and every blow falls out of that circle. It is long but light, and it draws the body along.
**Source:** Mair's scythe plays, about 1540: the blade wound behind the head and out again, and the pull. The order is ours, and so is the wide reap before the pull.

<!-- numbers:scythe -->
![Scythe (two hands): the way of each blow](combat-moves/pictures/scythe.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Reap** | 0 / **6** / 17 | 0.6 left | 21 % | rolls from the right foot onto the left, the body hangs back from the blade | hips, then a long rear arm | Level and wide, right to left, hip high. | It is not caught. It runs on behind the back, passes from hand to hand there and climbs over the head. |
| 2 | **Turning reap** | 17 / **26** / 34 | 0.5 right | 21 % | turns on the left foot, both heels light, lands on the right | head and hips go under the shaft, the scythe pulls the rest along | The same way round, a hand lower, with a whole turn of the body. | Straight on past the left and up behind: it is over the right shoulder before the feet are quiet. |
| 3 | **Right arc** | 34 / **39** / 43 | 0.3 left | 12 % | onto the left foot, right shoulder dropping | right shoulder, elbows close | Falls from high right across to low left. | Down in front, up behind: past the left hip and over the left shoulder. |
| 4 | **Left arc, *same click*** | 43 / **46** / 56 | 0.3 right | 14 % | onto the right foot, left shoulder dropping | left shoulder, the hands cross | Falls from high left across to low right. The two arcs make a cross in front of the body. | Up behind the right side and once round over the head. The hands slide to the end of the shaft. |
| 5 | **Far reap** | 56 / **64** / 67.5 | 0.6 left | 13 % | a long step onto the left foot, hips low, the whole body leaning back against the blade | hips, then both arms as long as they get | The turn overhead opens like a spiral into one very wide reap, chest high, right to left. Both hands are at the end of the shaft: the longest reach of the phrase. | It does not run on round the body, for the only time. The body sits back against it, the blade floats up in a small bow and sinks in behind the enemy. |
| 6 | **Hook home, *same click*** | 67.5 / **72** / 84 | -, then 0.3 back | 18 % | falls back off the left foot, sits down over the right heel | seat and back, then the elbows; the arms are only ropes | The blade is behind the enemy and comes home hard, through him, past the right hip. | The pull carries it on past the hip and out behind, the hands slide back up the shaft: the first reap has begun. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Wide harvest** | - | 8 / 34 | 0.9 right | Held: the scythe lies level far out behind the right side, in one long arm, the point drifting. Let go: the whole body goes once round with it, and it runs out over the head. |
| Out of a sprint | **Trailing reap** | click 1 | 6 / 17 | 1.1 left | The scythe trails level behind in one long arm. Plant the left foot and let it overtake you; the heels lift for a moment as it pulls. |
| Out of a jump | **Falling point** | click 3 | 7 / 22 | 0.2 both | It hangs behind the back in the air. The feet land, then the point goes down behind the guard, and it runs on up into the turn overhead. |
| After a roll | **Wheel out of the crouch** | click 2 | 6 / 17 | 0.5 right | The roll goes on as the turn: up off the left foot, the scythe comes round last and low. |
| After a perfect block | **The blow turns it** | click 3 | 5 / 22 | 0.4 left | The shaft takes the blow at one end and turns about the fists with it. The other end is the blade: it falls from high left, behind the guard. |

| Blow | What cuts, and where edge and flat look |
|---|---|
| Reap | The point first, then the whole inner edge. The point looks left, the edge back at you, the flat up. |
| Turning reap | As before: point left, edge back at you, flat up. It has not been turned over. |
| Right arc | The point first, then the inner edge. The point looks down and left, the edge back at you, the flat up and left. |
| Left arc | Point, then inner edge. The point looks down and right, the edge back at you, the flat up and right. That is a quarter turn of the shaft, made behind the left shoulder. |
| Far reap | The point and the outer third of the inner edge. The point looks left, the edge back at you, the flat up again: the turn overhead rolled it back. |
| Hook home | The inner edge alone, along its whole length, drawn home. It looks straight at you, the flat up. What only a scythe does. |
| Wide harvest | Point, then the whole inner edge, flat up. |
| Trailing reap | Point, then inner edge, flat up. |
| Falling point | The point, straight down. The edge looks back at you, the flats to both sides. |
| Wheel out of the crouch | Point, then inner edge, flat up. |
| The blow turns it | Point, then inner edge. The point looks down and right, the edge back at you, the flat up and right. |

Steered last blow, in blocks: forward 0.6, back 0.9, left 0.8, right 0.8.
<!-- /numbers:scythe -->

**You know it by** the circle that never stops, and the hook that brings it home. **First person:** the reaps pass the whole picture 10 degrees under the eye, the arcs cross in its middle, the far reap fills it chest high. Then the blade stands behind the enemy, edge toward you, and comes at you past the right hip.
**Must not happen:** a level stroke from left to right (the point would trail, and the edge can't bite); chopping; a pause between two blows (behind the enemy the blade floats, it never stands); a pull with the arms alone; hands that open or let go; flying. Both feet belong to the ground, only the heels may lift for a moment.

**Behind the back.** The scythe changes from one fist to the other in the tick in which the body hides it.

**The ending, blows 5 and 6**
- The hands never leave the shaft. They slide to its end during the turn overhead and back up during the pull.
- **Far reap:** the only stroke that stops short instead of running on round the body. That needs the whole weight: hips low, both feet on the ground, leaning back against the blade. The point is past the enemy, the shaft beside him, the blade behind his back.
- **Hook home:** about five ticks in which the blade floats up and sinks in behind the enemy, then two in which everything comes at once. It cuts whoever stands between the blade and you. It cuts, it doesn't drag anybody along.
- The movement keys at click 4 choose the step of the far reap. The hook always comes home to the body. Only the hook interrupts.

**Unlike its neighbours**

| Next to | What tells them apart |
|---|---|
| Reap, turning reap | They are hip high, half as wide in the arms, and run on behind the back. The far reap is chest high, half a block longer, and stops. No turn of the body |
| Wide harvest, the heavy attack | It gathers low behind, goes round with the whole body and rises over the head. The ending comes down from over the head and goes home |
| Battle axe | Its ring overhead ends in a falling head that runs on low. Here the turn overhead opens out level. And an axe never pulls |
| Sickle | It also ends in a hook and a pull, but right after four quick cuts, over the guard and to the belt, at arm's length |

**Trail:** the one of its rarity, as thin as on other weapons. Big glowing sweeps belong to named weapons and bosses.

**A named scythe** could have the great cross in full: the scythe pulls its bearer off the ground, and the two arcs become wide glowing crescents that cross in the air. It needs numbers of its own. The far ring is [kept for abilities](#kept-for-combat-abilities).

---

# One in each hand

The two hands never do the same. One hits while the other is on its way, and one turn of the hips does both.

## Paired blades

**Idea:** a tango with yourself.
**Source:** the five blows of #460, which the owner approved as the direction for all weapons, with their times, steps and heights. Guards after Marozzo, the exchange after di Grassi.

<!-- numbers:pair_blades -->
![Paired blades: the way of each blow](combat-moves/pictures/pair_blades.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Overhead cut** | 0 / **5** / 9 | 0.52 right | 14 % | falls onto the right foot | right hip and shoulder | Right blade down through the front. | The left arm coils low behind as the right one drops. That turn is its wind-up. |
| 2 | **Scoop** | 9 / **13** / 19 | 0.32 left | 15 % | left foot, body rising | left hip, chest opening | Left blade from low behind, up through the middle. | It carries on over the head. The right elbow folds, point up beside the cheek. |
| 3 | **High thrust** | 19 / **29** / 33 | 0.52 right | 22 % | pushed long over the right foot | back leg, then fist | Right point at the face. | The left shoulder is already going round. The thrust's end is the start of the turn. |
| 4 | **Level turn** | 33 / **38** / 46 | 0.4 left | 20 % | spins on the front foot, lands on the left | head first, then hips, the blade last | Left blade level through a whole turn. | Everything rises: blades cross high, one breath. |
| 5 | **Double cut, first edge** | 46 / **55** / 56 | 1.02 right | 15 % | drops from full height into a deep step | knees and belly | Right blade down and across, low. | The second edge is half a turn behind. |
| 6 | **Double cut, second edge, *same click*** | 56 / **57.5** / 65 | - | 15 % | both knees deep | left shoulder | Left blade through the same place, two and a half ticks later. | Both open wide, then one rises to the shoulder and one stays low. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Two edges from one side** | - | 4 / 18.75 | 0.8 right | Held: both blades back on the right, one high, one low. Let go: a full turn of the hips, both sweep the same way, the left two ticks behind. |
| Out of a sprint | **Left covers, right darts** | click 1 | 5 / 9 | 1.1 right | Lean in behind the left blade, thrust past it. |
| Out of a jump | **Scoop and rise** | click 2 | 4 / 10 | 0.2 both | Knees scissor. The left blade comes up as the body comes down. |
| After a roll | **Low into high** | click 3 | 5 / 14 | 0.6 right | Unwind off the outside foot, low to high, straight into the turn. |
| After a perfect block | **The cross opens** | click 2 | 3 / 10 | 0.3 left | Both blades crossed in front. One carries the weapon away, the other cuts in the same opening. |

Steered last blow, in blocks: forward 1.02, back 0.8, left 0.8, right 0.8.
<!-- /numbers:pair_blades -->

**You know it by** two couples and the double landing. **First person:** the waiting blade shows at the edge of the picture, point up, moving a little.
**Must not happen:** both arms in parallel; two blows at the same height one after the other; a turn on one flat foot.

## Paired daggers

**Idea:** rowing. One goes in because the other comes out.
**Source:** ours, from Fiore's covering hand. No book found with two daggers.

<!-- numbers:pair_daggers -->
![Paired daggers: the way of each blow](combat-moves/pictures/pair_daggers.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Right in** | 0 / **4** / 5.5 | 0.3 right | 14 % | front foot, chest over it | right shoulder forward | Right stab at the ribs. | Pulling it out is what pushes the left one in. |
| 2 | **Left in, *same click*** | 5.5 / **7** / 14 | - | 14 % | same foot | left shoulder forward | Left stab through the same place, three ticks later. | Both elbows home, feet close up. |
| 3 | **Left slash** | 14 / **18** / 19.5 | 0.3 left | 16 % | left foot | left elbow | Left blade across to the right. | The right one is already cocked over it. |
| 4 | **Right slash, *same click*** | 19.5 / **21** / 30 | - | 16 % | same foot, hips turning back | right shoulder | Right blade across to the left. | The arms cross at the chest and coil: head down, back round. |
| 5 | **Leap, right point** | 30 / **36** / 37 | 0.9 both | 20 % | both feet leave the ground a hand high and land together | both legs | Right point. | No link: the second follows inside it. |
| 6 | **Leap, left point, *same click*** | 37 / **38** / 50 | stands | 20 % | deep over both knees | back closes | Left point, two ticks later. | Both tear out to the sides and come home to the cheeks. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Crossed over the head** | - | 3 / 14 | 0.7 both | Held: both points up behind the head, fists crossed. Let go: both fall and part, one tick between them. |
| Out of a sprint | **Two points on the run** | click 1 | 4 / 14 | 1.1 left | Arms trail, then both shoot out, right just ahead. |
| Out of a jump | **Pounce** | click 3 | 6 / 20 | 0.3 both | Both points above. Land on the ball of both feet, points first. |
| After a roll | **Shears** | click 2 | 4 / 16 | 0.4 left | Out of the crouch with the arms crossed; they open. |
| After a perfect block | **One holds, one bites** | click 2 | 3 / 16 | 0.4 left | The right blade holds the weapon off, the left goes in under it. |

Steered last blow, in blocks: forward 0.9, back 1, left 0.8, right 0.8.
<!-- /numbers:pair_daggers -->

**You know it by** the roll of two in every click, like a drummer's grace note. **First person:** the points cross in the middle of the picture, one long, one short.
**Must not happen:** both hitting in the same tick; long pauses with both arms out.

## Paired hatchets or maces

**Idea:** two drums on one belt. Heavy eights, hips swinging, then both at once.
**Source:** ours, from the eights of modern stick fighting.

<!-- numbers:pair_heads -->
![Paired hatchets or maces: the way of each blow](combat-moves/pictures/pair_heads.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **First drum** | 0 / **6** / 16 | 0.5 right | 16 % | right foot | right hip | Right head falls from right to left. | Goes on up behind the left shoulder. The same turn lifts the left head. |
| 2 | **Second drum** | 16 / **22** / 32 | 0.5 left | 16 % | left foot | left hip | Left head falls from left to right. | Up behind the right. The arms pass over and under each other. |
| 3 | **Third drum** | 32 / **38** / 48 | 0.5 right | 16 % | right foot | right shoulder goes back | Right head falls back from left to right. | Up over the right shoulder, and there it waits. |
| 4 | **Fourth drum** | 48 / **54** / 70 | 0.5 left | 19 % | left foot | left shoulder goes back | Left head falls from right to left. | Joins the other one high behind the head. Chest open, one long breath. |
| 5 | **Both fall, right** | 70 / **80** / 81 | 0.9 right | 18 % | whole body drops over the front knee | knees, belly, both elbows | Straight down. | Half a beat ahead of the left. |
| 6 | **Both fall, left, *same click*** | 81 / **82** / 100 | - | 15 % | as before | as before | Straight down beside it, two ticks later. | Bite and tear, or bounce: whichever head it is. Then back to the shoulders, one after the other. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Both from behind** | - | 7 / 32 | 0.9 right | Held: both heads hang behind the back. Let go: both come over together, the left one just late. |
| Out of a sprint | **Rolling start** | click 1 | 6 / 16 | 1 right | Both trail. The first drum falls out of the last stride. |
| Out of a jump | **Both from the air** | click 5 | 8 / 30 | 0.2 both | Both behind the head in the air. Land, then both. |
| After a roll | **Backhand up** | click 2 | 6 / 16 | 0.4 left | The left head was left behind and overtakes. |
| After a perfect block | **Scissors** | click 2 | 5 / 16 | 0.3 left | The crossed hafts throw the weapon up, the left head falls through the gap. |
<!-- /numbers:pair_heads -->

**You know it by** four steady drums, a long lift, and both. **First person:** the heads rise outside the picture, the hafts cross low.
**Must not happen:** turning the heads over; stopping them; arms at the same height when they cross.
**Hatchets** stick for three ticks after the last blow, **maces** bounce. Same time either way.

## Sword and dagger

**Idea:** the sword opens the door, the dagger goes through it twice.
**Source:** di Grassi, 1594: first the warding one, then the striking one.

<!-- numbers:pair_sword_dagger -->
![Sword and dagger: the way of each blow](combat-moves/pictures/pair_sword_dagger.svg)

| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |
|---|---|---|---|---|---|---|---|---|
| 1 | **Sword opens** | 0 / **4** / 10 | 0.6 right | 14 % | right foot | right hip | Falling cut, right to left, knocking the way free. | The sword stays low left as a bar. The left shoulder comes through over it. |
| 2 | **Dagger in** | 10 / **13** / 15.5 | 0.5 left | 17 % | left foot, close now | left shoulder | Short stab over the sword arm. | Half out, no more. |
| 3 | **Dagger again, *same click*** | 15.5 / **18** / 28 | 0.1 left | 18 % | same foot | left hip | A hand lower. | Back to the chest as a guard. The sword has gone round over the head behind it. |
| 4 | **Sword clears** | 28 / **34** / 42 | 0.4 right | 18 % | steps back round, right foot | hips | Long level cut, right to left, to make room. | The sword folds in to the left hip, point forward. |
| 5 | **Both points, sword** | 42 / **46** / 47 | 0.9 right | 12 % | full lunge | back leg | Sword point. | Dagger right behind. |
| 6 | **Both points, dagger, *same click*** | 47 / **48** / 57.8 | - | 20 % | same lunge | left shoulder | Dagger under the sword arm. | The dagger stays out as the ward, the sword goes back to the shoulder. |

| | Move | Stands for | Hit / end | Step | How |
|---|---|---|---|---|---|
| Heavy | **Dagger wards, sword falls** | - | 4 / 16.67 | 0.9 right | Held: dagger out in front, sword behind the shoulder. Let go: the sword falls past the ward, the dagger goes in two ticks later. The main hand's heavy. |
| Out of a sprint | **Sword point first** | click 1 | 4 / 10 | 1.1 right | Dagger covers the face, sword thrusts out of the run. |
| Out of a jump | **Sword falls** | click 3 | 5 / 14 | 0.2 both | Sword straight down, dagger held back for the landing. |
| After a roll | **Dagger from the floor** | click 2 | 3 / 18 | 0.4 left | Up off the rear leg behind the short point. The sword clears after it. |
| After a perfect block | **Ward and strike in one** | click 2 | 3 / 18 | 0.5 left | The sword binds the weapon, the dagger answers in the same time. |

Steered last blow, in blocks: forward 0.9, back 0.8, left 0.8, right 0.8.
<!-- /numbers:pair_sword_dagger -->

**You know it by** the quick double inside the first bar: ONE, two-three. **First person:** the dagger's stabs come from the left edge under the sword arm.
**Must not happen:** the dagger swung like a small sword; the sword idle while the dagger stabs. It stays low as a bar.
**Damage** of each hand counts in that weapon's own hits, as today.

---

# Kept for combat abilities

**No weapon has these in its combo, its heavy attack or its ways in.** A weapon that leaves the hands is reserved for abilities that may come later. They are written down so that the work isn't lost. Cost, waiting time and damage are open; the numbers below are the ones the ring had as the last click of the scythe.

## The loosed ring

<!-- numbers:loosed_ring -->
![Loosed ring, in no weapon's combo](combat-moves/pictures/loosed_ring.svg)

28 ticks and 1.3 damage at speed 1. Out of the hands from tick 7 to 16, its middle 1 block ahead of the fists at most.

| Blow | From / **hit** / to | Step | Damage | Reach | Weapon | What cuts |
|---|---|---|---|---|---|---|
| **Loosed ring** | 0 / **8** / 11 | 0.6 left | 0.65 | 2.77 | Out of the turn overhead into a level ring. The shaft leaves the fists and turns by itself, a block ahead of them, at the height of the hips. | The point and the outer third of the inner edge. The edge looks to the middle of the ring, the flat up again: the turn overhead rolled it back. |
| **Ring comes home** | 11 / **14** / 28 | -, then 0.3 back | 0.65 | 2.4 | A second turn, already coming back. It cuts towards you and snaps into the fists. | The inner edge alone, drawn home. It looks straight at you, the flat up. What a scythe does best. |
<!-- /numbers:loosed_ring -->

**Drawn with closed fists**
- The scythe hangs on a point of its own, not on a hand. The point starts one block ahead of the fists, never goes farther, and comes home on a curve.
- It leaves when shaft and fists lie in one line. The shaft slides out past the thumbs, so no hand has to open. It comes back the same way, on the same line.
- Meanwhile the fists stay closed and half a block apart. They circle a hand's width after the shaft, as if they were still leading it. The trail runs over the gap.
- One and a half turns, no more. The blade hits only where it passes: no wave, nothing flies off.
- A roll, a block or a hit taken puts it back into the fists within one tick. With a wall inside the ring, the same turns are made in the hands.

## The far ring

For a named scythe. It leaves the hands for good, circles a spot some blocks away, and comes back when called, cutting on both ways. It has no numbers yet.

---

# Read again as a skeptic

- **Short sword and hatchet felt alike.** Both began with 12 ticks and ended in a quick double, in the same 40 ticks. The short sword kept its acceleration. The hatchet lost its row of three stamps and now tears after every chop. Its blow with the back of the head moved to the way in after a roll.
- The sickle first had two couples and a single, which is the rhythm of the paired blades at a faster pace. It got the even run of four.
- **Closest now:** mace and hammer. Both have three blows, and the hammer's quick jab is what separates them. If the jab gets lost in drawing, they are one weapon. Next are short sword and battle axe: the same shape, but the axe is much slower and has the ring.
- **The scythe against its neighbours, by rhythm alone.** Greatsword: clearly apart, it has one long wait in the middle where the scythe has two couples. Paired blades: apart, their couples come from the start and the last is almost one sound. **Battle axe: the first two blows are the same** (20 ticks apart, the axe's 21). Only the third tells them: it comes 8 ticks later with the axe, 13 with the scythe. Until then the look has to do it, a level circle against a falling head. The endings differ too: the axe's last three blows are 8 ticks apart, the scythe waits 18 and then has its far-home.
- **Hatchet and sickle share a beat.** Every hit of the hatchet falls within a tick of one of the sickle's. The sickle has one more, and that is all the ear gets. To look at again when the sickle is drawn.
- Greatsword and ultra greatsword both turn once. One never stops, the other drags, rests in the ground and dashes.
- Rhythms were compared as numbers (below). Nobody has felt them in the hand yet.

# Files

| File | What it is |
|---|---|
| `combat-moves/data/<kind>.json` | All numbers and words of a kind. **Change them here only** |
| `combat-moves/kept/loosed_ring.json` | The same for the move kept for abilities. No kind reads it |
| `combat-moves/body.py` | Works out the body in a leap, for the drawing and the checks |
| `combat-moves/draw.py` | Draws the pictures and writes the tables above. Run it after a change |
| `combat-moves/check.py` | Checks time, damage and heavy attacks against the shipped movesets, the damage of each hand in a pair, the clicks, the steps, that each path passes the front at its hit, never stands still unless it is stuck, and closes into a loop, how alike two rhythms are, that no weapon leaves the hands in a combo, and that tables and pictures are up to date |

Both need only Python, no packages. In the data:

| Field | Meaning |
|---|---|
| `status` | `today`: checked against the shipped moveset. `borrowed`: uses another kind's numbers. `proposed`: planned, pace is ours |
| `speed`, `swings`, `ticks`, `damage` | Attack speed the ticks are for, length of the phrase in swings and in ticks, damage in single swings |
| `phrase` | The blows: `start`, `hit` and `end` in ticks of the phrase, `tap` (which click), `hand`, `damage`, `tip` (from the shoulders to the weapon's end at the hit, in blocks), `step` |
| `edge` | `hook` or `butt` where it isn't the blade or face |
| `hold_after`, `hold_before`, `bounce`, `turn` | Ticks it sticks, degrees it bounces back, degrees the body turns |
| `cuts` | Which part cuts, and where point, edge and flat look at the hit |
| `loose`, only in `kept/` | Ticks in which the weapon turns out of the hands, and how many blocks ahead of them its middle is |
| `path` | For each hand: `[tick, side, up, out]`. Side and up in degrees seen from the player, + is the weapon's side; up beyond 90 is over the head to behind. Out is in blocks from the shoulders. Side keeps counting through full turns |
| `steer` | How far the last blow goes each way |
| `heavy` | Its ticks begin when the key is let go. `second_hit`: the other hand's |
| `flight`, `body`, `blows` of a heavy attack | One that leaves the ground. `way`: `[tick, ahead, up]` of the feet. `body`: `[tick, lean, hip over the feet, tuck]`, where 360 degrees of lean are a whole flip and tuck goes to 1. `blows`: when it cuts and for how much |
| `ways_in` | `instead_of_tap` is the click it stands for; ticks count from its own start |

The final format is made in #469. These files are the script, not that format.
