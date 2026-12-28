# How people really fought

Notes for drawing how weapons move, see [Slop Combat](../mods/combat/README.md#drawn-animations). In
our own words, with links to the sources. What is planned here isn't all built.
What became of it for each kind of weapon is in [combat-moves.md](combat-moves.md).

**Marks.** [S] = in the source linked. [P] = physics or measured data. [M] = my own derivation or modern practice, not proven by a source.
**Numbers in poses** are the engine's: `blade [side, up]` in degrees seen from the player, + is the weapon's side; key times `at` -1 pressed, 0 wound up, 1 hit, 2 end. All poses, ticks and percentages are [M] unless marked: no old book gives a time or an angle. They are starting values for the eye to judge.
**Translations** on Wiktenauer were read, not copied. Where I read only the original, it says so.

---

# Principles

## 1. What the sources agree on

| # | Principle | Source |
|---|---|---|
| 1 | **A cut ends in a guard, and the guard is the next cut's beginning.** Meyer: you always move from one stance into another in all cuts, and you should never rest in one | [S] Meyer 1570, Dusack ch. 2 §3 ([Wiktenauer](https://wiktenauer.com/wiki/Joachim_Meyer)) |
| 2 | **The hilt already rises while the blade is still passing.** As the blade runs back past the left side, *in the same moment* the hilt goes up beside it and around the head for the next cut | [S] Meyer 1570, Dusack ch. 3 §4, again in Sword ch. 10 §2 |
| 3 | **The rear foot is gathered during that same moment**, so that the next step is ready | [S] Meyer 1570, Dusack ch. 3 §4 and §11 |
| 4 | **Each strike has its own step, at the same time as the strike.** Too early or too late spoils it | [S] Meyer 1570, Sword ch. 7 §2 |
| 5 | **The body always turns to where the weapon cuts** | [S] Figueiredo 1651, simple rule 1 ([Wiktenauer](https://wiktenauer.com/wiki/Diogo_Gomes_de_Figueyredo)) |
| 6 | **The hand starts, the body and foot come with it.** Silver's true times are hand / hand+body / hand+body+foot; a foot that goes first is a false time | [S] Silver 1599, Paradoxes, grounds 14 and 18 ([Wiktenauer](https://wiktenauer.com/wiki/George_Silver)) |
| 7 | **A blade moves on a circle; the outer quarter is fastest.** Wrist cuts are quick and weak, shoulder cuts strong and slow; di Grassi prefers elbow and wrist | [S] di Grassi, English 1594, on the sword and the arm ([Wiktenauer](https://wiktenauer.com/wiki/Giacomo_di_Grassi)) |
| 8 | **A heavy head must not carry you round** in a duel; the blow is stopped before it passes the opponent | [S] Jeu de la Hache ¶22, ¶60 ([Wiktenauer](https://wiktenauer.com/wiki/Le_Jeu_de_la_Hache_%28MS_Fran%C3%A7ais_1996%29)) |
| 8b | **The point must draw a round line, never one with a corner.** Wu Shu, 17th century, on the spear: if its track is round, wide movements can later become small and light; if it has the shape of 人, practice only makes it worse | [S] *Shoubi lu*, scroll 1, "On shedding" ([Chinese text](https://zh.wikisource.org/wiki/手臂錄/卷一), my reading) |
| 9 | **Against many, the opposite holds:** full circles, one foot to the other, never stopping | [S] di Grassi, two-hand sword; Figueiredo, rules 3, 7, 8 |

**Where they disagree.** 6 and the measured body chain below look opposite: Silver starts with the hand, sport science with the legs. Both hold: the hand *shows* first (it threatens and covers), the *power* comes from the ground. For the engine: the hand leaves the guard first and slowly, hips lead the acceleration. 8 and 9 are two styles. The game's player fights groups of undead: use 9 for light combos, 8 for blocks and the end of a combo.

## 2. Three ways to join two cuts

Every change of direction in the books is one of these. **None of them is "stop, turn the wrist, go back".**

| Link | What happens | Edge | Source | Use |
|---|---|---|---|---|
| **A. Round** (moulinet) | The blade runs past, falls behind the shoulder and comes over the head to cut again. It never changes its sense of rotation | The same edge leads throughout, **no roll** or little | Meyer, Sword ch. 5 "the round", single and double; Dusack ch. 3 §4 | Heavy weapons, vertical finishers |
| **B. Eight** | The blade falls through on one side, rises behind on that side, falls through on the other. Seen from the side it turns the same way all the time: **down in front, up behind** | Rolls about 90° slowly while high and behind | Meyer, Dusack ch. 3 §11, "cross" alternation | The basic combo of almost everything |
| **C. Back along the line** | The cut runs out, then returns on the same line with the **other** edge, or the hook | **No roll at all**: the back of the weapon leads | Meyer, Dusack ch. 3 §11 (tears up with the short edge); Halberd 1570, III.33r (cut down, tear back up; my reading of the German) | Double-edged swords, axes with a hook, hammers with two faces |

If a single edge must lead both ways on a flat path (sword right-left, then left-right), the roll of about 160-180° is real, but Meyer does it **in the air at the end of the cut while the blade rises to the shoulder** (Dusack ch. 3 §5), and the way back starts higher or lower than the first cut ended. [S for the moment, M for the degrees]

## 3. What overlaps with what

One whole cycle = hit to hit = 100 %. Today's engine has these one after another; here they overlap. [M, from the sources' "in the same moment"; order from P]

```
hit                                                              next hit
0%        20%        40%        60%        80%        100%
|strike's rest|
   |---- blade brakes ----|
      |------- hilt/hand rises --------|
         |---- roll of the edge ----|
      |-- rear foot gathers --|
                    |-- hips turn back in, blade still trails --|
                                     |---- foot steps ------|
                                         |-- blade falls in -->|
```

| Pair | Overlap |
|---|---|
| Braking and gathering | **60-80 %** of the braking is already the next wind-up. There is no pose called "end of swing" |
| Hand rises before the blade has stopped | starts **5-15 %** of the cycle after the hit |
| Roll of the edge | spread over **30-40 %** of the cycle, fastest where the tip is slowest. Never more than about 25° per tick |
| Hips turn into the next cut before the blade's sense changes | **10-15 %** of the cycle (1-2 ticks). This lag is what reads as weight |
| Step | lifts at 55-65 %, **lands on the hit** or 1 tick before |
| Tip speed at its slowest | light weapon, link A or B: **25-35 %** of its peak; heavy: **40-60 %** (it is cheaper to let it run); link C: goes to zero, for **1 tick at most**, while hips, elbow and feet keep moving |

**The rule that prevents phases:** at every moment at least two of {tip, hands, hips, feet} are moving, and *no two of them have their slowest moment in the same tick*.

**The path rule:** the tip never returns through its own path. A turning point is a **loop** (a drop or teardrop) at least a quarter of the weapon's length wide, not a corner. Link C is the exception.

## 4. The body

- **Order of the acceleration:** foot, hips, chest, upper arm, forearm, hand, weapon. In baseball the hips peak at 714°/s, then the shoulders at 937°/s, then the bat at 31 m/s ([Welch 1995](https://pubmed.ncbi.nlm.nih.gov/8580946/)) [P]. Engine: offset hips, chest, arm, weapon by about **1 tick** each; for a heavy weapon 1.5-2. [M]
- **The same order in braking.** Hips stop first, weapon last. So hips can already turn back while the weapon still flies out. This is the whole secret of the overlap. [M]
- **Shoulder and elbow make the turning over, not the wrist.** The forearm rolls about 80° to each side from neutral; close to that limit it looks broken. Give a third or more of the roll to the elbow (up or down) and to the chest. [M, common anatomy]
- **A blocky fist can't open.** Real cuts let the grip roll into the fingers, so that the blade tips nearly into line with the arm at the end. Without fingers that looks like a loose weapon. Engine: in one's own view at most 28° from square between grip and forearm; elbow and shoulder give the rest, and the arm reaches instead of the wrist. The elbow never passes the breastbone. [M]
- **Hips stay on a level line.** They sink 1-2 pixels at the hit and rise in the gathering. They go *forward or round* all through a combo; hips that go forward, back, forward are what makes separate attacks out of it. [M]
- **Counterweight:** the more the weapon weighs, the further the hips lean away from it while it is far out. [P: hammer throwers and hammer turn around a shared centre, [review](https://www.frontiersin.org/articles/10.3389/fspor.2022.853536/full)]
- **Two feet down speeds up, one foot down loses speed.** Hammer throwers gain speed in double support and lose it in single support (same review) [P]. Engine: the step lifts in the gathering, not in the last third of the strike.

## 5. Light against heavy

Peak speed falls only slowly with moment of inertia: **speed ~ I^-0.26** for hard swings, over bats, clubs and rods ([Cross & Bower 2006](https://people.stfx.ca/smackenz/Courses/DirectedStudy/Articles/Cross%20and%20Bauer%202006%20Effects%20of%20swing-weight%20on%20swing%20speed%20and%20racket%20power.pdf)) [P]. Turning a weapon round at a given strength takes **time ~ I^0.5** [P, simple mechanics]. So weight shows mostly in the gathering and hardly in the strike, which is what the owner asked for.

With I measured **around the shoulder, arm included**, and two hands giving 1.7 times the torque [M; masses are my typical values]:

| | Mass | Strike time | Gathering time | Weapon alone, around the main hand |
|---|---|---|---|---|
| Dagger | 0.35 kg | 0.84 | 0.7 | 0.1 |
| Sickle | 0.6 | 0.9 | 0.8 | 0.2 |
| **Sword** | 1.2 | **1** | **1** | **1** |
| Hatchet | 1.1 | 1.05 | 1.15 | 1.8 |
| Mace | 1.4 | 1.15 | 1.3 | 2.7 |
| Greatsword | 2.6 | 1.1 | 1.2 | 5 |
| Spear, edge and sweep | 1.9 | 1.2 | 1.4 | 11 |
| Scythe | 2.7 | 1.3 | 1.7 | 16 |
| Battle axe | 2.2 | 1.35 | 1.8 | 20 |
| Two-handed hammer | 4 | 1.6 | 2.4 | 37 |

- **Formula:** `I = Σ m·(0.5 m + distance from main hand)² + own inertia + arm (0.4 one hand, 0.75 two)`. Then `strike = (I / 1.02 / hands)^0.26`, `gather = (I / 1.02 / hands)^0.5`, hands = 1 or 1.7.
- Last column: what the **wrist** feels. Above about 4 the wrist can no longer steer it: shoulders and hips must, and the second hand slides to help.
- **Do not lift a heavy head from rest between blows.** A 2.7 kg head at 10 m/s carries about 135 J; raising it 1.5 m costs 40 J. Letting it swing on and up leaves it 84 % of its speed. Braking it throws all 135 J away and needs 40 J again [P, my calculation]. Heavy weapons therefore loop, and light ones may turn back.
- Measured sword cuts, informal: an all-out cut takes 250-350 ms from the first motion, a normal one 600 ms and more; the fast part is under 50 ms; 1000-2000°/s; acceleration over only 30-40° ([Science and Fiction, cutting mechanics](https://science-and-fiction.org/swordfighting/cuts.html)) [P, one hobby author]. Our 3 ticks of strike are right.

## 6. Common mistakes in games and film

1. **Attack, pose, attack.** Each clip begins and ends at rest. Cure: section 3, hand over *with speed*.
2. **The weapon rewinds:** a second wind-up further back after the end pose.
3. **Wrist as a hinge:** the roll happens on the spot in a few frames.
4. **Everything arrives together.** Hips, arm and blade reach their key in the same frame.
5. **Sliding hips:** forward in the strike, back in the recovery, forward again.
6. **Corners in the tip's path.** Look at the drawn curve of the tip: every kink is a fault.
7. **The arm is stretched all the time.** It is long only around the hit and folds in between, which makes the loop small and fast.
8. **Constant speed.** Peak to slowest should be at least 3 : 1, heavy 2 : 1.

## 7. For the engine: one attack as a link in a chain

- **Key 2 of attack n is key 0 of attack n+1**, minus the last 15-25 % of the gathering. The way from 1 to 2 *is* the wind-up. From -1 to 0 the weapon may only go **on** in the same sense, never further back on the old line.
- Clicks during a swing do nothing (decided), so there is a gap of unknown length. At key 2 let the weapon arrive **slowly and still drifting** along the loop (about 5-10 % of peak speed, 5-10° over the next 10 ticks), feet gathered. If the click comes, it speeds up from there. If not, it sinks to the fight stance the same way round.
- Give the chain one tangent per hand-over: velocity at key 2 = velocity at key -1 of the next, for tip, hands *and* hips.
- Hitting something: the body keeps its flow, only the weapon slows (cut: to about 70 %, blunt: to 20-30 % and a small bounce that starts the way back). [M]

---

# Sword (straight blade, short handle)

**Sources:** Meyer's dusack, the only big old book on *cutting* combos with one hand ([1570, book 2](https://wiktenauer.com/wiki/Joachim_Meyer)); his longsword for the logic; Silver and di Grassi for the arm; Marozzo 1536 for guards. Well attested.

**Grip and guards.** One hand near the cross; the free hand on the hip or in front of the chest, never hanging. Meyer's guards: *Wrath* (blade behind the right shoulder), *Bull* (hilt by the head, point at the enemy), *Middle* (out to the side), *Boar* (low, point forward), *Change* (low, point down across), *Longpoint* (stretched out).
Idle: upright as decided. Fight stance: hilt at chest height, point up and at the enemy, left foot forward; between Watchtower and Longpoint.

**Attacks**

| Attack | Path | Leads | Feet and body |
|---|---|---|---|
| **Wrath cut**, Meyer's strongest | High right to low left, 45°, through neck and hip | Long edge | Step with the right foot or a slide forward; right side turns fully in |
| **Middle cut** | Level, shoulder height | Long edge | Hips do it, arm long |
| **Low cut** | Low side up to the opposite shoulder | Long edge | Hips rise 1-2 px, ends high |
| **High cut** | Straight down the middle | Long edge | Deep step, body sinks |
| **Thrust** | From Bull or Boar straight on; all cuts can turn into it | Point | Lunge; hand turns a little, arm first, foot lands last |

**The combo.** From Meyer's six-cut drill (Dusack ch. 3 §11): Wrath from the right, Middle from the left, Low from the right, ... and a High cut as the last. I take cuts 1, 2 and 6. [S for order and lines, M for the numbers]

| | Path of the blade | How it goes on | Slowest | Feet |
|---|---|---|---|---|
| **1 Wrath**, right high to left low | `[110,60]` → hit `[0,0]` → `[-95,-40]` | Blade runs past the left hip. At once the **elbow lifts forward-left**, the hilt goes from hip to left chest height, the tip swings back **and up** in a drop-shaped loop: `[-125,-25]` → `[-130,10]`. The roll (palm up to palm down) is spread over that whole loop | 25 % at `[-130,-5]` | Step lands on the hit; then the rear foot closes half a step |
| **2 Middle**, left to right, a little rising | `[-125,15]` → hit `[0,8]` → `[95,20]` | The blade does **not** stop on the right. The hilt lifts to the brow, the tip goes on back and **up over the shoulder** `[130,50]` → `[90,120]` → behind the head `[10,150]`. A round (link A), roll only 60-90° | 35 %, high behind | Hips turn right; the rear foot passes or gathers |
| **3 High cut** | `[5,140]` → hit `[0,0]` → `[-25,-45]` | Falls out of the round by itself; ends low left in *Change*, then the point rises into the fight stance on the left side, back to attack 1 through a small round over the head | end 10-15 % | Deep step, hips sink 4 px |

- 1 to 2 is the critical place. **The second cut must start higher than the first one ended**, by at least 30°.
- Variant without any roll (link C): 1 as above, then **tear up along the same line with the back edge** `[-95,-40]` → `[60,60]`, then High cut. Meyer drills it (Dusack ch. 3 §11, "cross alternation"). The best cure for the uncanny wrist, if the blade is double-edged. Single-edged heads (katana-like) must use the loop.
- A fourth attack, if wanted: Low cut from the right between 2 and 3.

**Heavy:** Wrath cut from *Wrath guard*, blade hanging down behind the shoulder, step with the right foot. Held: the body breathes and the point sinks 5°, no freeze. Run-out: single round back to the right shoulder.
**Block:** *hanging*: hilt high, point down and forward, so the blow slides off (Meyer's Hanging Point). Perfect block: the slide turns directly into the round and the riposte cut. That is what "round" is for.
**Only the sword:** the **feint pulled round**: begins as a cut, is drawn round the head before it touches, and lands on the other side (Meyer, Sword ch. 5, "failing", "flying off").

**Timing of a cycle:** strike 20 %, run-out and gathering as one 60-65 %, last gathering 15-20 %.
**Longer or heavier:** loops grow with length, passes rise by the length lost to the ground; roll time × gathering factor; from a wrist factor of 4 use only links A and B.
**Leave out:** binding, winding at the blade, cuts to the hand (not readable), half-swording, very low cuts (undead at eye level; the blade leaves the view).
**First person:** the loop on the left leaves the picture at `[-90]`. That is fine and even right, but the **hand stays in the picture**, low left, and rises there. The view may turn 1-2° with the hips.
**Dance:** a waltz. One, two, three, the third falls; the body never stops turning.

---

# Two-handed hammer (hammer head, long handle)

**Sources:** the poleaxe: *Le Jeu de la Hache*, about 1460-85 ([Wiktenauer](https://wiktenauer.com/wiki/Le_Jeu_de_la_Hache_%28MS_Fran%C3%A7ais_1996%29)); Fiore's axe in armor, about 1409 ([Wiktenauer](https://wiktenauer.com/wiki/Fiore_de%27i_Liberi)); Meyer's halberd. Good, but for lighter weapons (2-3 kg) with a hook and a spike. **No fencing book for a maul.** For its swing: smiths' helpers, who held the biggest sledge at the far end of the handle and swung it for the heaviest blow they could ([Moxon, Of the Hammer and the Sledge](https://archive.org/details/mechanickexercis00moxo); the scan I read is damaged there, so the arc itself is [M]); gym and work practice.

**Grip and guards.** Rear hand fixed near the end, lead hand **slides**: up toward the head while lifting, back to the rear hand while striking [M, common [coaching](https://www.advancedhumanperformance.com/blog/master-the-sledgehammer-for-strength-and-performance)]; the *Jeu* too lets the shaft run through the left hand (¶4, ¶15).
Guards: butt forward, head behind (*queue*); head forward (*croix*); Fiore's *Lady*: head on the shoulder, the natural fight stance for a heavy one; *Long Tail*: head low behind.
Fight stance: *Lady*, weight on the rear leg, shaft across the chest.

**Attacks**

| Attack | Path | Leads | Feet and body |
|---|---|---|---|
| **Swinging blow** (*tour de bras*) | High right to low left, 45° | Face | Pass with the rear foot, body falls into it |
| **Overhead** | From the shoulder over the head straight down | Face | Hips sink 5-6 px, both hands meet at the end of the shaft |
| **Level sweep** | Hip or chest height | Face, or the back face returning | Hips and feet turn; arms only hold |
| **Blow at the knee** | Feint high, then low | Face or hook | *Jeu* ¶22, ¶61 |
| **Butt jab** | Butt straight at the face, shaft runs through the lead hand | Butt | Half step. Fast, 40 % of a blow's gathering |

**The combo: a lying eight.** [M, joining the swinging blow with Meyer's halberd cross and the energy in Principles 5]

| | Path of the head | How it goes on | Slowest | Feet |
|---|---|---|---|---|
| **1 Swinging blow**, right high to left low | `[120,45]` → `[0,-5]` → `[-80,-35]` | Knees and hips let it pass the left leg. The head **runs on up behind** the left side; lead hand slides toward the head, elbows fold, shaft climbs: `[-125,0]` → `[-120,60]` → over the left shoulder `[-60,125]` | 45 %, above the shoulder | Rear foot passes on the hit; hips lean away from the head |
| **2 Blow from the left**, left high to right low | `[-60,125]` → `[0,-5]` → `[80,-35]` | Same mirrored: up behind the right side, to `[60,125]` | 45 % | The other foot passes |
| **3 Overhead** | Keeps rising to the middle `[0,150]` → `[0,-45]` into the ground | Bounce of 5-8°, body stands up **under** the hammer, pulls it back along the ground to the right hip and up to the shoulder | here it may truly stop for 2-3 ticks | Big step, sink |

- **The head turns over by itself.** On an eight the shaft rolls 60-90° while it lies high behind the shoulder, nothing is flipped. On the level sweep and back (today's 1 and 2) use link C: a hammer has **two faces**, so it needs no turn at all, or a roll during the last 40 % of the braking.
- The owner likes today's hammer. If level sweeps stay, change only the turning point: drop the head 15° while braking and let it come back 20-30° higher, a flat eight instead of a line.
- For duels the *Jeu* warns against going past the opponent (¶22, ¶60). A guard or champion could fight that way: short, stopped blows, butt first.

**Heavy:** overhead, from *Long Tail* round behind: the head goes **down and back first**, up behind, over, down. The long way is the wind-up; nothing has to be stopped and restarted.
**Block:** shaft across, hands a shoulder width apart (*demy hache*), caught between the hands, arms give 2-3 px. **Perfect block:** the butt answers.
**Only the hammer:** **butt jab, then the same movement goes on as a blow** (*Jeu* ¶4, ¶6): pushing the butt forward already carries the head back.

**Timing of a cycle:** strike 15 %, run-out with gathering 70 %, last lift 15 %. Gathering 2.4 × sword; strike 1.6 × by physics, in the game capped at 3-4 ticks.
**Heavier or longer:** slide of the lead hand grows (up to 60 % of the shaft); lag of the head behind the hands 20° for 2 kg, 45° for 4 kg; more hip lean; combo 3 to 2 attacks. **Lighter:** links C, less slide, more butt.
**Leave out:** tripping with the shaft, pushing over, hooking legs (needs contact with a second body); Fiore's axe with poison powder, sadly.
**First person:** keep the head's rise outside the picture and the hands inside; the shaft crossing low through the view shows the flow. Never let the head pass between eye and enemy during gathering.
**Dance:** swinging a bell. The hammer dances, you follow it.

---

# A pair of swords

**Sources:** Marozzo 1536, chapters 76-84 ([Wiktenauer](https://wiktenauer.com/wiki/Achille_Marozzo)); di Grassi, "Double Rapiers" ([Wiktenauer](https://wiktenauer.com/wiki/Giacomo_di_Grassi)). Good for guards and roles, **thin for flowing combos**: both teach one action and back to guard. Continuous weaving is modern practice (Filipino *sinawali*), which I use for the rhythm. [M]

**Hands and guards.** The two swords **never do the same**: one in front and low, the other back and high (Marozzo: left in *porta di ferro*, right in *coda lunga alta*, left foot forward). That is the fight stance. Idle: both low at the sides, uneven.
Di Grassi: both *can* strike together, but one should always ward while the other strikes; first the warding one, then the striking one.

**The exchange** (di Grassi, high ward): the rear sword thrusts together with the rear foot; as it lands low in front, the other one, now behind, rises into the high place. **Each attack puts the other sword in position.** The body's one turn does both.

**Attacks:** falling cut and rising *falso* (back edge) at the hand as a pair (ch. 77); one sweeps aside while the other thrusts with a step (di Grassi); falling cut right, then at once falling cut left with the foot going back (ch. 80); both together: scissors, inside out; crossed parry, then both open.

**The combo:** one figure eight per hand, half a cycle apart.

| | Main hand | Other hand | Feet, hips |
|---|---|---|---|
| **1** | Falling cut right to left: hit `[0,0]`, runs under the left arm | Lifts from front-low out to its shoulder `[-110,60]` **while** the first one cuts: hips turning left carry it back | Right foot comes with it |
| **2** | Loops under the arm, rises back to the right shoulder | Falling cut left to right: hit 45-50 % of a cycle after 1 | Hips swing right, left foot |
| **3** | Rising back-edge cut or level cut from the left, tip goes on over the head | Runs on below the main arm, comes up outside | Small pivot, feet close |
| **4** | Both fall from above, main hand **1 tick ahead** | Both open outward and low, then settle: one high, one low | Deep step |

- **Main arm passes over, other arm under**, changing each time. Keep 4 px between the forearms.
- Braking of one sword and strike of the other are the same hip turn: the slowest moment of the pair as a whole is never under 50 %.
- Roll: each blade in link A or B; no flips needed.
- Clicks alternate the hands. So after attack 1 the *other* sword must already stand at 80 % of its gathering at key 2.

**Heavy:** both from one side, 2 ticks apart, on one full hip turn; or a turning step with both level (showy, safe only with a game's stagger).
**Block:** crossed in front, high (Marozzo ends every retreat by crossing the swords). **Perfect block:** the cross opens, one blade carries away, the other cuts.
**Only a pair:** **ward and strike in one time.**

**Timing:** each blade's cycle like a sword's × 1.1; hits every 50-55 % of it. **Heavier pair:** more lag between the hands, up to 60 %; from hatchet or mace on, only eights, no turning back. **Unequal pair:** the longer one leads, the shorter one stays closer and wards.
**Leave out:** both always in parallel (looks like a windmill), long thrust play, blades crossing while striking.
**First person:** the waiting blade must be visible at the edge of the picture, tip up, moving slightly.
**Dance:** a tango with yourself. One leads, the other answers.

---

# Axe (axe head, short handle)

**Sources: thin.** No fighting book for a one-handed axe. The sagas tell of single moments, collected by [Hurstwic](https://hurstwic.org/history/articles/manufacturing/text/viking_axe.htm) (the page calls itself partly out of date): hooking a neck and dragging the man along (*Sturlu saga* 22), hooking a shield's edge (*Þorskfirðinga saga* 10), stabbing with the blade's sharp horn (*Grænlendinga þáttr* 5), and in *Njáls saga* 146 **the backswing kills a man behind with the hammer side, and the forward swing then cuts**. Cuts and links are therefore Meyer's dusack [M]; the hook is Meyer's halberd [S].

**Grip and guards.** One hand, near the end for a blow, **up behind the head** for hooking and guarding; it slides in between. Fight stance: axe at the shoulder, edge forward, weight back. Idle: upright.

**Attacks:** falling cut (45°, edge); level cut; **back blow** with the poll on the same way back; **hook and pull** (the beard catches, elbow comes to the hip, body steps back); horn thrust (short, straight).

**The combo**

| | Path | How it goes on | Slowest | Feet |
|---|---|---|---|---|
| **1 Falling cut** right to left | `[115,55]` → `[0,0]` → `[-85,-40]` | Head pulls the arm down past the left knee; wrist stays firm, elbow lifts | 30 % | Right foot lands on the hit |
| **2 Back blow**, poll leads, rising | `[-90,-35]` → `[0,10]` → `[80,45]` | **No roll** (link C). Rises steeper than 1 fell, tip runs on over the shoulder `[60,120]` | zero for 1 tick at the left, 35 % at the top | Rear foot gathers |
| **3 Falling cut** or straight down | `[20,140]` → `[0,0]` → stops at `[-10,-25]`, bites | The head **sticks** 2-3 ticks | stop, on purpose | Deep step |
| **4 Tear out** | Pull straight back to the hip, `[0,-20]` → `[30,40]`, hand slides up the haft | Ends at the shoulder: ready for 1 | | Step back or draw the front foot in |

**Heavy:** falling cut from far behind, whole body turn; ends with the hook-pull if it hit. **Block:** hand slides up under the head, haft across; perfect block: beard hooks the enemy's weapon down and away. **Only the axe:** hook and pull a small enemy or a shield.
**Timing:** strike 20 %, bite 10 %, rest 70 % in one flow. Gathering 1.15 × sword.
**Heavier head:** drop link C, use the eight; the bite gets longer. **No beard:** no hook, 4 becomes a normal round. **Double-bitted:** back blow is a full cut.
**Leave out:** throwing, chopping at the haft. **First person:** the hook and pull reads best of all weapons, straight toward the eye.
**Dance:** a stamping folk dance. Fall, bite, tear.

---

# Dagger (short blade, short handle)

**Sources:** very good: Fiore's nine masters ([Wiktenauer](https://wiktenauer.com/wiki/Fiore_de%27i_Liberi)), Meyer 1561 and 1570 ([Wiktenauer](https://wiktenauer.com/wiki/Joachim_Meyer)). But most of it is grappling with the free hand, and most daggers there are stabbing daggers.

**Grip and guards.** Point **down** from the fist (reverse) for blows from above, point **up** for below. Changing grip in a combo looks fussy: pick one, forward by default; reverse as a look for certain blades. **The free hand always covers** while you strike (Fiore, dagger intro [12]): in front of the chest, open. Guards: Meyer has high, low (by the knee) and crossed in front. Fight stance: low, crouched, dagger back by the hip or the cheek, *free hand in front*. It is the only one-handed weapon with the weapon behind.

**Attacks:** from above into neck and shoulder; from below under the ribs; across at the temple, both sides (Fiore: head to elbow, not lower); short slashes. Measured entry speed: about 10 m/s from above, 7 m/s from below ([Gilchrist et al.](https://arxiv.org/abs/0811.3955)) [P].

**The combo.** Meyer 1561, dagger [4]: from above, again through the cross, a third one level, then up with the pommel leading into the guard. [S for the order]

| | Path of the point | How it goes on | Slowest | Feet |
|---|---|---|---|---|
| **1 Slash** right to left | `[60,40]` → `[0,0]` → `[-50,-20]` | Hand turns over the elbow, small drop, 6-8 px wide | 30 % | Small step |
| **2 Back slash**, rising | `[-50,0]` → `[45,25]` | Tip circles over the wrist | 30 % | Rear foot in |
| **3 Slash or stab from above** | `[30,70]` → `[0,0]` | Hand falls to the hip, **that is the draw for 4** | 30 % | Shoulders turn |
| **4 Stab from below** | from the hip straight forward and up | Snaps back **faster than it went in**, while the free hand comes forward | stop for 1 tick | Lunge, then feet together |

- Free hand and dagger hand always move **against each other**, like walking: one comes, one goes.
- Shoulders turn much (±35°), hips little (±15°). The feet are small and never still.

**Heavy:** both hands on it, from above, falling into it (Fiore strengthens the dagger with both hands in the doubled guard). **Block:** crossed forearms, blade along the arm (Meyer's third guard); perfect block: beat aside with the free hand and stab in the same time. **Only the dagger:** stab, stay close, circle a quarter round the enemy with the next step.
**Timing:** strike 25-30 %, gathering 0.7 × sword; nearly symmetrical in and out. **Longer blade:** more slash, loops of the sword's size. **Pair:** rowing, one in while the other comes out.
**Leave out:** locks, throws, disarms. **First person:** the free hand in front is what makes it look like a knife fight; the dagger may lie flat, tip in the picture.
**Dance:** boxing. Bouncing, close, hands taking turns.

---

# Greatsword (straight blade, long handle)

**Sources: the best of all for flow.** Figueiredo, *Memorial da Prattica do Montante*, 1651, 16 simple and 16 composed rules ([Wiktenauer](https://wiktenauer.com/wiki/Diogo_Gomes_de_Figueyredo)); di Grassi on circles against many; Meyer's longsword for lighter ones.

**Grip and guards.** Right hand at the cross, left at the pommel, 2-4 hand widths apart, not sliding (the ricasso above the cross may be taken for a thrust). Fight stance: *in front of the face*, hands at the brow, point forward and up; or on the right shoulder. Idle: upright as decided; in peace, point on the ground (rule 1 begins so).

**What grows out of what**, in Figueiredo's own closing words: the end of a cut from the right gives a **thrust over the right arm**; the end of a cut from the left a **thrust over the left arm**, or one with the pommel at the right shoulder. Cuts give birth to cuts of either side. After every rule the next begins at its end. **One step per blow**, right foot with a cut from the right, left foot with one from the left. **The body must be steady when the blow lands**, or the weight throws you.

**Attacks:** rising or level cut from the right (*talho*) and left (*revés*); straight down (*altibaixo*), from letting the blade **fall** over the shoulder; the **ringed cut**, round the head and the whole body; the thrust, standing, from the end of a cut.

**The combo.** From composed rule 2 (cut, over the head, ringed back cut) and simple rule 5 (thrust from its end). [S for order, M for numbers]

| | Path | How it goes on | Slowest | Feet |
|---|---|---|---|---|
| **1 Cut from the right**, rising a little | `[120,-20]` → `[0,0]` → `[-80,35]` | Hands rise to the brow; blade goes **on over the head and behind the shoulders** | 50 % | Right foot |
| **2 Cut from the left**, ringed | falls over the left arm `[-120,20]` → `[0,0]` → `[80,20]` | On and up behind the right shoulder; hands crossed, then opening | 50 % | Left foot |
| **3 Full ring from the right** | once round the head, 360° | Runs out left, **hands stay there, point swings forward**: arms are now crossed over the right arm | 45 %, while the point comes in line | Right foot, hips ahead of the blade by 25° |
| **4 Thrust** out of that end | `[-15,5]` straight | Withdraw = the blade falls right and back: start of 1 | short stop | **Standing**, only the weight shifts |

**Heavy:** rule 9: cut from low to high, let it fall over, straight down, with pommel to the shoulder and thrust; for the game: a full ring with a pass of both feet and then straight down. **Block:** hanging in front, hands high left; perfect block with the back edge, with a step (rule 6). **Only the greatsword:** the **ring against many**; and "guarding the lady" (rule 10): cuts to all sides around a friend.
**Timing:** strike 20 %, no pose at all; hits every 100 %, all links A and B. Gathering 1.2 × sword by physics; make it 1.4 for the look.
**Longer or heavier:** more rings, fewer turns back; hands higher so the blade clears the ground and the shoulder; steps wider.
**Leave out:** half-swording, the long one-handed thrust of di Grassi (good for a boss, though). **First person:** the ring passes over the camera; show only hands and the start and end of the blade, no blade flat across the eyes.
**Dance:** a grand waltz with a partner heavier than you. You turn together.

---

# Spear (short blade, long handle)

**Sources:** excellent and from two worlds: Wu Shu, *Shoubi lu* scroll 1 ([Chinese text](https://zh.wikisource.org/wiki/手臂錄/卷一), my reading); Fiore's spear masters; Meyer's staff ([Wiktenauer](https://wiktenauer.com/wiki/Joachim_Meyer)); Silver's short staff.

**Grip and guards.** Rear hand at the end, by the hip or chest: it pushes, turns and steers. **Front hand is a ring** through which the shaft slides. 3-4 hand widths apart, much more for sweeps. Meyer: upper, lower, middle guard, and the rudder. Fight stance: point at the enemy's chest, rear hand at the hip, body side on, **left foot forward**, weight a little back. The point is never still.

**How long decides who leads** (Wu Shu): the short stiff spear (about 3 m) is worked **from both wrists, turning against each other**; arms help the wrists, the body the arms, the feet the body. The long soft one **from the feet**: body follows feet, arm follows body, wrist follows arm. A direct rule for the engine: *the longer the weapon, the earlier the feet and the later the hands.*

**Attacks:** thrust with a step; **turn aside and thrust as one** (Fiore: step and beat are one movement); blow with the shaft from above on hand or head; sweep low with the blade; **butt** when the point has gone past (Fiore's counter: turn the spear, hit with the other end).

**The combo**

| | Path | How it goes on | Slowest | Feet |
|---|---|---|---|---|
| **1 Thrust** | Point `[0,5]`, rear hand from hip to front hand, 10-12 px | Withdraws only **half**; point draws a small circle (8-10° wide) by the two hands turning | short stop out in front | Front foot, small |
| **2 Circle and thrust** | circle down, round and in | Same, second one longer, body falls further forward | circle keeps 30 % | Front foot again, rear one follows |
| **3 Sweep** | The point does not come back: it runs out to the right `[60,10]`, front hand slides back, blade sweeps level to `[-80,0]` | Butt comes forward by itself | 40 % | Rear foot passes |
| **4 Butt**, or down on the head | Butt swings up `[180]` turned, or point round over the head and down | Blade falls back into line: 1 | 40 % | Feet change, body square to side on |

**Heavy:** long thrust with a pass, rear arm fully out, the front hand lets the shaft run (one-handed at the end is Meyer's staff). **Block:** shaft across with a small circle; perfect block: circle and thrust in one. **Only the spear:** thrust again from the half withdrawn position, faster than any other second attack.
**Timing:** thrust out 20-25 %, back 25 %, circle 50 % which already belongs to the next. Thrusts need **no** weight factor beyond mass^0.25; sweeps use 1.4.
**Longer:** circle smaller in degrees, hips and feet lead, more flex in the shaft (2-4° lag at the tip). **Shorter:** more butt, more wrist.
**Leave out:** throwing, pinning against a wall. **First person:** shaft low right to centre, both hands seen; point ahead on the crosshair, its circle visible. Do not let it shoot straight at the eye when withdrawing.
**Dance:** a snake, or a needle. Little circles, then a sudden line.

---

# Mace (hammer head, short handle)

**Sources: thin.** Talhoffer 1467 shows clubs with the big duelling shield, with captions of one line ([Wiktenauer](https://wiktenauer.com/wiki/Hans_Talhoffer)). Living practice: Indian wrestlers swing the *gada* and *mugdar* behind the back in circles ([overview](https://en.wikipedia.org/wiki/Mudgar)). That is exercise and not fighting, but it shows exactly how a body moves a top-heavy thing. Everything below is [M].

**Grip and guards.** One hand, near the end, loose at the top of the swing and firm at the hit. Fight stance: head resting on or hanging just behind the shoulder, elbow forward and high. It costs no strength there.

**Attacks:** falling blow; level blow at the temple; back blow the same way back (a mace hits with every side: **no roll, ever**); blow from behind the back over the head; short jab with the top.

**The combo: a pendulum behind the back**

| | Path | How it goes on | Slowest | Feet |
|---|---|---|---|---|
| **1 Falling blow** right to left | `[110,60]` → `[0,0]` → `[-80,-45]` | Swings through past the knee, up behind the left shoulder; elbow leads high | 40 % | Step on the hit |
| **2 Back blow** from the left, falling a little | `[-110,60]` → `[0,5]` → `[90,-10]` | Head runs out right and drops behind the back; elbow points at the enemy | 40 % | Rear foot gathers |
| **3 Crusher** | hangs behind the back `[10,200]` → over → `[0,-10]` | Bounces 10-15° back; the bounce is taken **up into the shoulder** | brief stop at the hit | Deep step, knees give |

**Heavy:** once round behind the back, then crusher; held: the head swings slightly behind the back like a pendulum. **Block:** haft across, other hand under the head; perfect block: shove and level blow. **Only the mace:** the **bounce**: after a hit the way back is faster than after a miss.
**Timing:** strike 20 %, bounce or run-out plus lift 80 %. Gathering 1.3 × sword.
**Heavier:** the hang behind the back is longer, the arc larger, hips lean away. From 2 kg on, nearly the two-handed hammer in one hand.
**Leave out:** precise parries, thrusts as a main attack. **First person:** the high elbow and forearm carry the picture while the head is behind you. **Dance:** a bell clapper.

---

# Scythe (scythe blade, long handle)

**Sources: better than expected.** Paulus Hector Mair, about 1540, has ten plays with farm scythes ([Wiktenauer](https://wiktenauer.com/wiki/Paulus_Hector_Mair), "Scythe"), plus mowing itself ([overview](https://en.wikipedia.org/wiki/Scythe)). Scythes for real war had the blade set upright and are nearly halberds; that is not our look.

**What the shape forces.** The blade stands across the shaft and its edge looks **inward**. So it cuts by **sweeping and drawing**, not by chopping. The point arrives first.

**Grip and guards.** Left hand at the lower end, right hand at the middle, about half the shaft apart; Mair also **swaps the hands** to escape and turn (play 6). Guards from Mair: on the right side, high in front of the face, low cut, straight at the man. Fight stance: shaft across the body, blade low behind on the right, point forward. Idle upright, blade above and forward.

**Attacks** (Mair): sweeping cut to head or neck; cut at the front leg; cut from below between arms or legs; **"wind the scythe behind your head and out again"** to the other side, arms crossing: his standard link; laying the blade round the neck and **pulling**; parrying with the shaft between the hands.

**The combo**

| | Path of the point | How it goes on | Slowest | Feet |
|---|---|---|---|---|
| **1 Mow**, right to left, level, hip high | `[130,-10]` → `[0,-5]` → `[-110,5]` | Arms nearly straight, **hips do it all**. At the end the blade rises and lies back over the left shoulder: Mair's winding | 45 % | Small step on each stroke, as in mowing; weight right to left |
| **2 Wind behind the head** | `[-110,60]` → behind the head → `[120,60]` | The shaft turns above the head like a rotor, the edge stays leading | 55 % | Rear foot passes under it |
| **3 Harvest**, falling right to left | `[110,60]` → `[0,0]` → `[-70,-40]` | Point goes in and past; blade hangs low left | 35 % | Deep wide step |
| **4 Draw** | Blade hooks behind the target, both hands pull to the **right hip** `[-60,-30]` → `[60,-20]` | The pull is the wind-up for 1 | firm, no stop | Step **back**, hips turn right |

- The way back from left to right cannot cut with the inner edge. Either over the head (2) or as a **draw** (4). Never a level backhand with the edge ahead: the roll would be 180° with the longest lever we have.

**Heavy:** full turn of the body with the blade at hip height, long gathering low behind; ends with the winding behind the head. **Block:** shaft high across; perfect block: blade drops behind the attacker and draws. **Only the scythe:** the **draw**, pulling several small enemies inward; and best at the tip.
**Timing:** strike 25 % (long arc), rest 75 %, very even: slowest never below 35 %. Gathering 1.7 × sword. Mowing has a steady rhythm: give all strokes of the combo the same length.
**Longer or heavier:** flatter, wider, more body turn, feet wider. **Shorter blade:** more point, more pull.
**Leave out:** hand swaps in close play, cuts to the feet. **First person:** level sweeps pass the whole picture beautifully; the winding behind the head leaves it, only the shaft shows. Keep the blade 10° under the eye.
**Dance:** mowing. Breathing in, breathing out, always the same calm measure, and then the harvest.

---

# Sickle (scythe blade, short handle)

**Sources:** good. Mair's sickle plays, about 1540 ([Wiktenauer](https://wiktenauer.com/wiki/Paulus_Hector_Mair), "Sickle"; the English there is from the Latin). Again and again: the **free hand grabs** the sickle arm, lifts it, the sickle cuts, then *is pulled back at once*.

**Grip and guards.** One hand, blade forward and in. Free hand on the hip, under the weapon arm, or stretched toward the enemy; it is as active as with a dagger. Fight stance: sickle high beside the head, free hand out in front. 

**Attacks:** from high at head or neck; across from the other shoulder; from below at arm or leg; point hooked in; **every cut ends in a pull toward oneself**.

**The combo**

| | Path | How it goes on | Slowest | Feet |
|---|---|---|---|---|
| **1 Hook** right to left | `[90,40]` → `[0,0]`, then **curves in** toward the left hip `[-70,-30]` | The track is a comma. The elbow leads the hand | 30 % | Small step |
| **2 Back cut** left to right with the **point** ahead | small loop at the left hip, hand turns over 100-120°; `[-60,20]` → `[60,20]` | Up over the right shoulder | 30 % | Rear foot in |
| **3 High hook** | `[20,130]` → `[0,0]` → pulled to the belt | Pull = wind-up | bites 1-2 ticks | Lunge, then **step back with the pull** |

**Heavy:** hook with a pull and a turn of the body: past the enemy. **Block:** hook outward, high; perfect block: the hook turns the weapon aside and cuts. **Only the sickle:** **goes round a guard**: the point reaches behind the shield. **Pair:** arms crossing and opening like shears, half a cycle apart.
**Timing:** 25 % strike, 75 % rest; gathering 0.8 × sword. **Bigger blade:** more pull, slower roll.
**Leave out:** arm grabs, throws. **First person:** the comma toward the viewer is its signature. **Dance:** picking fruit very, very fast.

---

# Battle axe (axe head, long handle)

**Sources: middling.** Nothing for the Dane axe itself. The Bayeux Tapestry shows it swung with both hands; combat hafts about 0.9-1.2 m, 1-2 kg ([overview](https://en.wikipedia.org/wiki/Dane_axe)). Best relatives: Mair's poleaxe with a **blade** ([Wiktenauer](https://wiktenauer.com/wiki/Paulus_Hector_Mair), "Poleaxe"), Meyer's halberd, 1570, III.32v-35r (original read, no English there). Silver puts the battle axe with halberd and bill, fought like the staff.

**Grip and guards.** As the hammer: rear hand fixed, lead hand slides. But the head is lighter (1 kg): it is quick, **not** a slow hammer. Fight stance: on the shoulder, blade out, or Meyer's upper guard.

**Attacks:** falling cut; rising cut with the edge, ending high; **tear back with the hook or beard** along the same line; level cuts there and back; thrust with the top; one-handed long cut.

**The combo: Meyer's cross.** His first halberd drill, read in the original: cut from the left high through the face, let the blade run past and shoot up again, then **tear with the hook** down to the other side, and so on. In another (III.33r) he cuts down into the low guard and **tears back up along the same line**; row 2 is that one. [S for both; sides mirrored to our right-handed start, the sequence of four is mine]

| | Path | How it goes on | Slowest | Feet |
|---|---|---|---|---|
| **1 Falling cut** right to left | `[120,55]` → `[0,0]` → `[-85,-40]` | Runs past, up behind the left side; lead hand slides up | 40 % | Rear foot passes |
| **2 Rising tear** left to right, **hook ahead** | `[-85,-30]` → `[0,15]` → `[70,60]` | No roll. Runs on over the right shoulder | short stop low, 45 % high | Weight back, front foot drawn in |
| **3 Ring** round the head and level cut | over the head once → `[110,10]` → `[-90,0]` | Meyer's jerk round the head; the ring gathers | 50 % | Step under the ring |
| **4 Long cut** with one hand (optional, no light attack) | Lead hand lets go at the ring's end, the cut reaches a third further, the hand **catches the shaft again** as it rises | Back to 1 | 35 % | Wide step |

**Heavy:** full ring, then the falling cut from the upper guard. **Block:** shaft between the hands; perfect block: hook down and tear away. **Only the battle axe:** the **released hand** (Meyer III.34v): longer, wider, riskier.
**Timing:** strike 20 %, rest 80 %; gathering 1.8 × sword with the hand at the end, about 1.4 with the lead hand slid up, which is **why** the hand slides.
**Heavier:** turns into the hammer's eight, no tearing back. **Double blade:** the tear is a cut. **No hook or beard:** use the ring in place of 2.
**Leave out:** hooking necks and knees of players. **First person:** blade turned flat to the eye during the ring. **Dance:** a Cossack dance: round, stamp, round.

---

# Tethers: general rules for a head on a chain or rope

**Sources.** A mixed bag. Mair and Talhoffer show the two-handed **peasant flail** (a stick on a stick, short link). The one-handed ball on a chain is **doubted by many** as a real weapon ([Medievalists.net](https://www.medievalists.net/2025/01/myth-medieval-flail/)); Holdsworth 2024 argues flails were [more widespread](https://research.manchester.ac.uk/en/publications/fantastic-flails-and-where-to-find-them-the-body-of-evidence-for-) than thought. Rope dart and meteor hammer: pictures from the 15th century on, few books, much of it **street show** ([Petty](https://theravenswoodacademy.squarespace.com/new-page-69)). Kusarigama: living schools, e.g. Isshin-ryū with a chain of about 3.6 m ([overview](https://en.wikipedia.org/wiki/Isshin-ry%C5%AB_kusarigamajutsu)). No measured data found. So: physics.

1. **A rope only pulls.** The head can never be pushed, stopped in the air or turned back. **Links C and any retreat on the same path are impossible.** Only circles, eights and straight shots. [P]
2. **The hand leads, the head lags** by 30-60° while speeding up, 0° at full speed, and *overtakes* when the hand stops. Stopping the hand early is the strike. [P]
3. **Changing direction = wrapping.** The rope winds round arm, neck, leg or body and leaves the other way round; this is how chain whips do it ([Chain whip](https://en.wikipedia.org/wiki/Chain_whip)) [S, modern]. In the game: around the forearm, the back of the shoulders, the waist.
4. **Shorter means faster round.** Winding on to a fixed thing keeps the speed, so half the radius gives twice the turns per second; pulling the rope in with the hand even speeds the head up. [P]
5. **It is always moving.** In the fight stance the head circles slowly (0.8-1 turn a second, small radius, beside the weapon side, never across the view); idle it hangs and swings after the steps.
6. **The other hand feeds:** it holds the coils or the end (the anchor), the weapon hand is a guide ([Rope dart](https://en.wikipedia.org/wiki/Rope_dart)). It gives rope for a shot and takes it in.
7. **Numbers** [P, computed]: at 10 m/s and 0.6 m radius a turn takes 7-8 ticks, at 1.5 m 19 ticks. A shot over 4 m at 14 m/s takes 6 ticks. A 1 kg head at 10 m/s on 1.5 m pulls with about 67 N: the body leans back a little (3-5°), at 2.5 kg clearly (8-10°).
8. **The rope is taut in a turn and in a shot, slack only on the way back.** A slack curve during a strike looks wrong at once.
9. **Cycle:** spin up 25 %, release and strike 20 %, wrap or pull back 40 %, next spin 15 %. A miss costs the whole way back; a hit lets the head bounce.

---

# Flail (hammer head, tether)

**Sources:** Mair's ten flail plays, about 1540 ([Wiktenauer](https://wiktenauer.com/wiki/Paulus_Hector_Mair), "Flail"); Talhoffer has pictures and hardly text. Both two-handed. **The game's flail with a short handle and chain has no book:** Mair gives posture and roles, the mace's pendulum and rules 1-9 give the motion. [M]

**Grip and stance.** Mair: left hand at the end, right in the middle; or **head and staff held together in the right hand**, let go only in the strike. That is a fine fight stance: head caught in the hand, or circling low.
**Attacks:** falling, at the side of the head; level at the body; low at the front leg; **with the butt** (Mair uses it like the poleaxe); parry with the staff.

**The combo:** **1** falling right to left, the head runs through and under the left arm, half round behind the back → **2** comes out over the left shoulder as a falling blow left to right → on over the head, one free turn that **speeds up** (rope drawn in) → **3** straight down, hand stops at chest height, head overtakes and hits the ground, bounces. Slowest: 55 %, never lower. Feet: one step per blow, hips always **ahead of the head by a quarter turn**.

**Heavy:** two turns over the head, each faster, then down. **Block:** poor; staff or both hands on the taut chain. **Only the flail:** **goes over a shield**: the hand stops at the guard, the head goes on.
**Heavier head:** slower turn, more lean, less wrist. **Longer chain:** fewer turns a second, earlier release (lag grows). **Leave out:** wrapping round weapons and pulling them off. **First person:** hand and handle in view, the head passes through the picture only in the strike. **Dance:** a carousel.

---

# Rope dart (short blade, tether)

**Sources:** a drawing in a Shaolin boxing manual and Qing pictures (Petty); technique from living practice: spinning, shooting, fetching back, one hand as anchor, arms, legs and neck helping. [S modern]

**Stance:** other hand with coils at the hip, weapon hand circling the dart on 0.5 m of rope beside the leg.
**Attacks:** **shot** from the circle, straight; shot **out of a wrap** round elbow or knee, or kicked with the foot; wide sweep; drop from above.

**The combo:** **1 Shot** from the low circle, released when the dart is at its lowest and going forward → hits, bounces; pulled back with a big **arm swing to the rear**, body turns side on → the returning dart is not stopped but **led past the hip into a circle behind** → **2 Elbow shot**: rope lays itself round the bent elbow, one short fast turn, elbow opens → shot → same return on the other side → **3 Sweep**: the return goes over the head as a ring with full rope, level, 270° → winds itself round the shoulders (rope shortens, turns faster), the body turns with it → unwinds into the stance circle.
Hands work **against each other**: one throws, one pulls. Feet: side on, back foot turning, light hops; body turn instead of steps.

**Heavy:** full turn of the body, kicked shot. **Block:** none worth the name; a fast circle in front. **Only this:** **the return can hit** too.
**Timing:** shot 4-6 ticks out, 6-8 back; circle never stops. **Longer rope:** return grows in proportion, damage window at the end only. **Leave out:** neck wraps in first person, wraps on legs with a blocky figure (rope cuts through the cube): elbow, shoulder, waist only.
**First person:** the shot goes to the crosshair, the return passes low right, **never at the eye**. **Dance:** ribbon gymnastics with a wasp at the end.

---

# Chain blade (straight blade, tether), chain sickle, chain axe

**History has no chain blade.** Nearest: the Indian *urumi*, a flexible sword handled like a flail, always kept in spinning motion ([overview](https://en.wikipedia.org/wiki/Urumi)); the chain whip; the kusarigama. Everything here is [M] from these and from physics.

**Physics of a blade on a chain:** it needs to fly **edge first**, and nothing holds the edge. Believable only if the blade flies like a flag: point outward, edge in the plane of the turn. So all its strikes are **level or slanting circles**, and thrusts are shots. When it goes slack, it flutters: show that only on the way back.

| | Chain blade | Chain sickle | Chain axe |
|---|---|---|---|
| Relative | Urumi, chain whip | Kusarigama, **reversed**: there the weight flies and the sickle stays in the hand | Flail, meteor hammer |
| Strikes | Wide ring at chest height, eight in front, shot | Throw, **hook, pull** | Ring at hip height, drop from above |
| **Combo** | eight right, eight left, ring over the head with full length, shot | shot past the target, pull back so that the point comes **from behind**, ring | ring, second ring lower and faster, overhead drop, sticks 3 ticks, torn out with both hands and a step back |
| Own move | **Coil**: winds round the waist and unwinds as a ring to all sides | Drags small enemies closer | Tears loose: second hit on the way out |
| Lean of the body | 3-5° | 3-5° | 8-10° |
| Slowest | 55-60 % | 35 % (pull) | 45 % |
| Dance | Ribbon and veil | Fishing | Hammer throw |

**All:** two hands, one at the handle, one at the chain; no real block: hold the chain taut between the hands, high. **Close to the enemy:** take it short, 0.5 m, small eights, weak. **Heavier:** wraps get rarer, rings larger, hips lead by up to a quarter turn. **Leave out:** tying up weapons and limbs, throwing the whole weapon. **First person:** hands and first links are the picture; flying part only in the strike.

---

# Shared moves

**S** = standard move of this kind, **v** = possible variant, **own** = needs its own path. All others: lengths, weights and links from the description of the weapon.

| Move | Sword | Dagger | Axe | Mace | Sickle | Greatsword | Spear | Battle axe | Hammer | Scythe | Tethers |
|---|---|---|---|---|---|---|---|---|---|---|---|
| **1 Falling cut**, 45°, running out low on the other side | S | v | S | S | S (comma) | S | – | S | S | S | S as part of an eight |
| **2 Level cut** | S | S | v | v | v | S | S (sweep) | S | S | **S main** | S (ring) |
| **3 Rising cut** | v | S | v | – | v | **S main** | v | S | – | v | v |
| **4 Straight down** | S | S | S | S | S | S | v | S | S | v | S (drop) |
| **5 Back along the line** with the other side ahead | S if two-edged | v | S | S | – | v | – | S (hook) | v (two faces) | – | **never** |
| **6 Round**: over the head to a new strike on the same side | S | – | v | S (behind the back) | – | **S main** | v | S | S | S | **S main** |
| **7 Eight**: from side to side, no stop | v | v small | S | v | v | S | – | v | **S main** | v | S |
| **8 Thrust**, shot | S | S | v (horn) | v | v | S | **S main** | v | v (butt) | – | S (dart, blade) |
| **9 Hook and pull** to the hip | – | – | S | – | **S main** | – | v | S | v | **S main** | S (sickle) |
| **10 Butt strike** | v (pommel) | – | – | – | – | v | S | S | S | v | v (flail) |
| **11 Full body turn** (heavy) | v | – | v | v | v | S | v | S | v | S | S |
| **Block** across in front | S hanging | S on the arm | S | S | S outward | S hanging | S | S | S | S | taut rope |

**Seven paths carry nearly everything:** falling cut, level cut, rising cut, straight down, thrust, hook and pull, butt. **Three links** (round, eight, back along the line) join them. Combo = list of paths + the rule that picks the link:

```
if tether                              -> round, eight or wrap; never back along the line
else if the back can hit (two edges, hook, poll, two faces)
     and weight factor alone in hand < 4 (or hook/poll on a battle axe)
                                       -> back along the line allowed
else if next strike starts on the side where this one ended
                                       -> eight (drop-shaped loop)
else                                   -> round over the head
```

**Data a weapon needs for this:** length, mass, distance of the balance point, places of both hands and how far the front one slides, which sides hit (front, back, point, butt), whether the blade stands across the shaft, whether it bites (sticks 0-3 ticks), whether it bounces, tether length.

**Needs something of its own**

| Weapon | What |
|---|---|
| **Tethers** | A simulated rope and all wraps; pose alone can't do it. The biggest piece |
| **Scythe** | Shaft-over-head winding, because the edge stands across the shaft and the grip crosses |
| **Spear** | The circling point and the shaft gliding through the front hand |
| **Dagger, sickle** | An active free hand, in opposition to the weapon |
| **Pairs** | Two eights half a cycle apart, over and under |
| **Greatsword** | Only the full ring; the rest is a sword's paths with other links |

**Derived when longer or heavier** (all kinds): gathering × I^0.5, strike × I^0.26 within the 3-4 tick limit; slowest point rises from 25 % (light) to 55 % (heavy); lag of weapon behind hips from 1 to 3 ticks; loops as wide as a quarter of the length; hips lean away 1° per 0.4 kg beyond 1.2 kg; feet stand wider by a tenth of the extra length; from "alone in hand" 4 upward no wrist-made turning over.

# Where the sources are weak

- **No measured times** for historical cuts beyond one hobby author. All percentages for overlap and all angles are mine.
- Axe, mace, Dane axe, short flail, chain blade: no fighting book. Told in each sheet.
- The books teach duels, mostly against one equal opponent. Only the montante and di Grassi's remarks speak about many. For the game that makes the montante the most important source.
- Wiktenauer's translations of Meyer 1561/1563 call themselves drafts; Mair's sickle is translated from Latin. Halberd 1570 and Wu Shu are my own readings of the originals.
- Not reached: Fiore's and Talhoffer's pictures were not studied, only text; Marozzo's greatsword book, Alfieri's *Lo Spadone* and the Ming long-spear manuals beyond Wu Shu were not read.
