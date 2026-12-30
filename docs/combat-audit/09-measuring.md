# 09 Measuring combat

Inspected commit `fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099` · Part of #772

**Derived · review §8 confirmed.** A green offline sword table can survive a broken `wrath`. It plays three legacy swings and invents three hurt events. H · Start with one tap. Keep its identity through selection, contact and display. D · The live Passing Cut stand already checks more of this chain than the general report.

V = verified in source or data. D = derived. R = ran. H = hypothesis, including proposed tests, thresholds and ownership. Labels cover the paragraph or list item. Review
dispositions apply to the named claim. All live symptoms below are unproven.

## Evidence key

Java references omit `.java`. Append the path after the prefix. J means `java/io/github/virtuouz/slop`. C means `mods/combat/src`. T means `testbed/src`.

| Prefix | Directory |
|---|---|
| M | C/main/J/combat/impl |
| A | C/client/J/combat/client |
| U | C/test/J/combat/impl |
| G | C/gametest/J/combat/test |
| L | C/gametest/J/combat/impl/move/travel |
| B | mods/bosses/src/main/J/bosses |
| D | C/main/resources/data/slop_combat/slop_combat |
| W | mods/weapons/src/main/resources/data/slop_weapons/slop_combat |
| F | testbed/film |
| JUnit, Live, Combined | T/test/J/testbed, T/client/J/testbed, T/gametest/J/testbed |

## What a pass proves

V · confirmed. D/weapon/swords.json:2–4 maps the sword tag. W/weapon/{sword,hammer,dagger,ultra_greatsword}.json:2–4 map the four Slop items.
Combined/WeaponMovesetGameTest.theWeaponsHaveTheirMovesets:14–27 checks those IDs. M/move/engine/Weapon.of,whole:25–40 resolves a pair first and requires plans for light and any
declared heavy. Missing either leaves ordinary swings available. M/dual/Dual.of,style:99–131,232–240 excludes a usable shield and can guess a pair.
C/main/J/combat/api/DualStyle.guess:117–139 weaves five legacy strikes.

V · confirmed. D/moveset/sword.json:4–59 retains arcs alongside graph references. D/graph/sword.json:2–35 uses one sword clip for wrath, middle and high.
D/graph/sword_heavy.json:2–14 takes shoulder from 60 in that same clip. D/ability/passing_cut.json:2–4 points separately to D/graph/passing_cut.json:2–15 with its own clip.
W/moveset/ultra_greatsword.json:1–63 and D/moveset/{hammer.json:1–44,dagger.json:1–66} declare shapes without graph moves.
G/SwordGameTest.everySwordHasTheComboAndAPairStillSwings:267–298 checks actual swords and the legacy pair. The graph pair in
C/gametest/resources/data/slop_combat_test/slop_combat/dual/keys.json:2–3,21 uses golden hoes. Live/Trial.run:30–34,51–73 can override selection. H · Keep trial runs separate.

V · confirmed. F/combat.json:3–32,51–91 gives sword presses 0/10/23 and hits 7/17/35. F/combat.py combo,script:52–71,103–139 equips real stacks and schedules key presses. The hit
list supplies expected rows. Live hurt times come from Trace. F/combat.py data:180–197 passes file names, lengths, pair flag and speed to Java. It skips jobs without animation
including sword_heavy, sword_common, dagger and axe. JUnit/MoveSamples.Keys,play,samples:59–103,121–202 reads AnimationSet, uses light attacks, guesses a pair from the same set
twice, picks usual direction and advances StepMotion. It emits hurt at start plus hitTick without a victim query. The Python schedule is never replayed as input there.
JUnit/MoveSamplesTest.theStandsMovesPlayFromTheirFiles:16–54 checks four jobs, increasing time, tips and counts. F/test_combat.py PassingCut and test methods:46–125,152–179 check
schedule arithmetic, synthetic motion, script structure and rubric consistency.

H · proposed, shared runtime. A player could lose the return while the offline table stays green. Selection is first lost at data. Change only middle's step in a disposable pack.
Expect identical old samples and a changed live root. Keep Keys for legacy controls. Add a graph job with resolved stacks and plans, timed commands, footing and target boxes. Reuse
M/move/Timing.of,strike:24–62,84–86 and M/move/engine/Course.tick,sweep:142–166,255–318. Compare its events with a server replay. A new pose Source alone cannot fix synthetic hits.

V · confirmed. U/clip/DrawingTest.all,through,fistsAndWeaponsAreWhereTheRunHasThem:59–97,144–205 loads one first-node clip if present from each combat main or game-test graph root.
It samples **every node** with that clip every 0.125 ticks, mirrored, at five pitches and both arm widths. It checks fist and a 16-pixel direction probe within 0.2 model px. Its
fallback test at 301–316 also starts with through. Drawn.run:41–44 fixes speed at 1.6 and both reach factors at 1. A/pose/MovePoses.drawing:502–545 looks up each node and can carry the hands over a base pose if the clip is absent.

H · proposed, authored performance owns calibration, shared runtime owns validation. A return could lose its torso while tests sample the opener. Stock sword shares its clip. Give
middle a distinct clip in another pack, then remove just that clip. Require a named failure for the missing body. Walk all reachable entries, links, abilities and eligible pairs in
the loaded pack order. Check each node's time span, path, edge, grip and actual attachment. Report pack, stack, graph, node, missing resource and fallback on both sides.

V · confirmed. F/README.md:116–119 and Live/Trace.tick,register,start,stop:56–135 distinguish live sampling. It uses an integrated server. AFTER_DAMAGE for mobs records damage,
serverTick, optional node and age, plus t from the frame clock. Trace.isMe,body,item,frame:138–225,240–275 records local joints and item transforms, using BladeModel outline or a
default diagonal. F/combat.py traces,verdict:173–177,247–284 copies trace.jsonl, scores data/stand/walk and labels short counts as server counts. F/combat_measure.py blows:112–119
takes t on target zero, merges within three ticks of the last kept hit and truncates to expected count. F/passing_cut.py presses,table:49–59,137–171,236 instead reads ticks.jsonl
too, checks both node sequences, pass hurt ages and frame gaps.

D · Hurt times 5, 7, 7 on one mob become [5]. A second mob vanishes. Two spaced cuts on one mob can survive. An extra hit or a whiff can look like a clean combo.
Trace loses contact identity before blows loses multiplicity. Frame time can differ from Contact.time in M/move/hit/Sweep.find:57–71. Passing Cut still collapses repeated node
names.

H · proposed, shared runtime. Feed that example and a no-contact action through both reports. Keep one row per attempted blow and per candidate, including refusals and misses. Join
server, owner and observer by actor, input sequence, action generation, node visit, blow, hand, part, owner and cue ID. Retain both clocks, fractional contact, damage and result.
Fail on absent evidence or unexpected extras. Group presentation only after checking counts. Use fresh output directories. V · F/combat.py main:418–437 clears `*_*.jsonl` only for
new live takes while verdict reads all JSONL, so an older data trace can accompany a new film.

## Which ruler still works

V · confirmed historical only. docs/combat-bar.md:13–23,27–62,66–83 records c06c8326, including 22 px ultra slide and 5.1 px hammer miss. F/combat.json bar:93–177 still carries the
limits. F/test_combat.py test_the_page_has_the_bar:158–159 compares table text. F/combat_measure.py PIXEL,STEP,STRIKING,RESTS:9–18 and Trace:46–83 use 0.9375/16 block per model
pixel and interpolate at 0.1 tick. mods/combat/art/clips/sword.py BLOCK:14 agrees.

D · 1 px = 0.05859375 block. A game tick is 50 ms at 20 TPS, 66.7 ms at 15. V · F/combat.py main:397 defaults to 5 TPS capture. Playback cannot establish input latency.

V · F/combat_measure.py body:184–230,232–242,311–318 measures root-relative tip speed above half peak, gather only between cuts and rest below 2 px/tick across armed tips.
leap:349–354 uses three samples per “picture”. D · that spans 0.3 tick, independent of real FPS.

H · proposed, authored performance. Retain heavy gather ≥10 ticks, fast span ≤3.5, rest ≤3 and hip lead 1–5 as provisional style flags. Include preceding catch. Measure opener
separately from press to first visible preparation. V · The single shoulder starts danger at 3.2 and F/combat.json:15–23 even classes it light. H · Score heavy intent separately. A
missing gather value must not clear a slow opener. Compare single and chained cuts.

V · U/clip/DrawingTest.WRIST,OWN_WRIST:38–39,233,270 checks ≤45° outside and <28.1° inside. The film allows 30° inside. H · Keep the two checks distinct.

V · F/combat_measure.py torso,gap,body:136–151,195–219,291–306 compares a grip line to a standing proxy, samples 16 points for distance and substitutes nearest time on a miss.
slide,body:166–173,189,259–260 uses the least sliding grounded corner per step, zero if none, then the better foot at impact. F/combat.py verdict:269–277 drops contact limits for
data and drops them plus foot limits for walking.

H · proposed, presentation. A passing arrival can accompany a short blade, or zero slide a floating foot. Compare a shortened diagonal and lifted sole with a planted clean hit.
Keep −1.5 to +1 tick arrival and ≤2 px miss as visual flags only. Mark no crossing explicitly. Use final calibrated world surfaces at matched action times. Measure both
hand-to-socket errors in blocks, planted anchor displacement relative to support and lift separately. Flag >1 px at impact or >3 per stable plant provisionally. Exclude marked
pivots around their anchor. Repeat on stair and moving support. Record joint position and velocity jumps per real frame. Judge own-view wrist and crosshair separately from remote
contact.

## Ten cases and ten replays

H · proposed. Use flat stone, a fresh survival
player facing +Z, iron sword, full stamina and a stationary husk at (0,0,2) relative to feet unless specified. Reset between trials. Use actual keys plus a separate exact-time
simulation. Never infer fractional key delivery from whole ticks.

### 1. Tap at impact · R01

V · confirmed. M/move/engine/Rules.open,link:25–52 and M/move/Graph.KEEP:38,562 govern links. A/MoveKeys.before:82–92 sets busy time. A/ClientSwings.attackKey:285–294 passes `ticks + 1`
 to M/AttackKey.press,busyUntil:54–80,138–140. G/SwordGameTest.Fight.tap, hammeringTheKeyPlaysThePhraseInItsRhythm:169–177,302–318 sends messages directly and repeats.
M/move/engine/PlayerMoves.EARLY,press,counts,go:51,205–214,225–238,258–282 can retain an early request. U/AttackKeyTest.aPressDuringASwingDoesNothingEvenLater:237–246 uses a 12.5 tick swing.

D · confirmed. From sword clock 12.5 and Timing above, factor = 20/(12.5 × 1.6) = 1. Wrath strikes 3.2–5. Open = 8 − min(4,(8−5)/2) = 6.5. Seamless time is 75 ms at 20 TPS. Link
expiry is 18. At client age 5, 5+1 < 6.5 suppresses a lone press. At 6 it need not. Server age 5 plus 3 clears the timing check. Recompute with Timing per speed. At 0.8 the 3.6
tick strike caps at 3, leaving 13 for 6.2 authored rest ticks.

H · combat policy. Start wrath. Compare a single second tap at 5, 6.5 and 18 with ±0.01 around both boundaries, then adjacent client ticks, no repeats. Log down, release, busy cutoff, sent, received,
retained, consumed and expired. New profile owes exactly one middle at 8 or later for a valid tap, or a named supersession. Beyond expiry expect fresh wrath. Keep old losses
visible.

### 2. Jump, landing and roll · R02 and R07

V · confirmed. A/mixin/RollInputMixin.slop_combat$noSteering:20–31 clears jumping during roll or carried steps.
G/SwordGameTest.outOfASprintTheAirARollAndAPerfectBlockThePhraseBegins:621–662 starts airborne at wrath. M/move/engine/PlayerMoves.begin,roll:291–307,414–421 tries a link first and
clears keys and history on roll. M/move/engine/Rules.landing:102–111 concerns flight.

H · combat policy. A lost takeoff can look like a canceled cut. Queue middle, jump before dispatch and land halfway through it. Repeat under two blocks of clearance and off a
ledge. Log key, allowed jump, actual footing, vertical velocity, node, pose weight and payment. Require air return on actual takeoff, ground on refusal and continuous phase on
landing. No second impulse or hit. Universal jump cancellation is unproven.

D · confirmed synthetic. M/move/engine/Rules.roll:79–93 advances a tick-1 request across windows 2–3, 4–5, 6–7, 8–9 to 9 or refuses at an earlier cutoff. V ·
G/RollGameTest.aRollCostsStaminaAndNeedsARest:236–275 is a cost control. V · mods/armor/src/main/resources/data/slop_armor/slop_armor/trim_pattern/aveline.json:3 and
mods/armor/src/main/J/armor/impl/trim/StepIn.register:41–57 offer distance. core/src/main/J/core/impl/combat/RollDashes.swing:88–118 can schedule a separate dash.

H · combat policy owns commitment. A roll could feel stuck until the flurry ends. Try release after blow one, discarding later blows. Roll into a dual dagger attack with and without trim through a low doorway. Compare empty space
with three overlapping hostile contacts during immunity. Shared runtime should log prevented contacts, trim and M/move/travel/Walk.go:127–138 motion separately. Expect one paid
roll, at most one earned offensive dash, none on empty space and one clipped displacement budget.

### 3. Interrupt and defend · R03 and R04

V · confirmed. A/ClientBlocks.raise:61–74 and M/Blocks.raise:134–158 reject busy states including M/Swings.swinging:431–438. G/SwordGameTest.aGuardAndACutExcludeEachOther:665–673
protects refusal. G/BlockGameTest.aBlockAndASwingExcludeEachOther:376–383 uses SwingingSword.

H · combat policy. In F/passing_cut.py CASES:32–37 use after1. Schedule incoming contact at pass age 8. Guard at 8 ±0.01 and at equality, then release attack. Repeat with shield. Log receipt, defense pose, damage
order, step, costs and M/move/engine/Rules.handedBack:54–76. Accepted guard wins unresolved ties, keeps earlier damage and paid costs, ends travel and cancels return, old hits and
mining. A shield coexisting with offense remains unproven.

V · confirmed. M/Blocks.shieldHit,perfect:293–314,425–435 signals perfect and adds mob stagger. M/BlockSettings.DEFAULT:29–36 gives 0.35 s shield perfect and 0.5 s rearm.
G/BlockGameTest.rapidClickingIsNeverPerfect,aShieldIsPerfectForSevenTicks:236–267,460–488 cover timing. H · proposed, combat policy. A signal alone cannot show a shove. Raise
against three simultaneous frontal hits, hold through response, release and raise inside rearm. Compare a fresh raise after rearm. Log raise ID, sources, prevented damage, stagger
and reward consumption. One shove per qualifying raise, no sword counter, recursive reward or refreshed window. Presentation must show cover on first protection.

### 4. Sidestep and punish · additional to R01–R10

V · confirmed limit. M/move/travel/Travel.turned:133–178 clamps ordinary yaw and pitch from tick-start phase. Shoulder allows 20° per tick in [0,3).
U/move/travel/PassTest.itTurnsToThemTheShortestWayNoFasterThanTheFileSaysAndWithoutAJump:264–295 tests special facing. H · authored performance. A tracking miss may look
unavoidable. Use shoulder, move a thin target laterally at 1 versus 3 and replay the same aim change relative to its step. Pick offset inside the early rotated edge only. Expect
early hit, late miss and a punish before next offense. Log desired/accepted angles, swept clearance, last steering tick, active end, first legal guard and counter-hit tick. Late
tracking unproven.

### 5. Short step · R06

V · confirmed. L/PredictionGameTest.walk,itStopsAtAWall:122–154,290–297 uses L/Line.MOVE,phrase:71,224,644–655 (test stride, default stand-in L/Line.engine:171–172). mods/combat/art/clips/sword.py
STEPS,FEET:14–18,111–116 and D/graph/sword.json:15–24 assume 0.6 forward on middle. A/pose/MovePoses.tick:195–222 adjusts walking. D · total denial leaves 10.24 model px of
authored compensation before solving. Visible skate is unproven.

H · authored performance owns replant. Limit travel by wall clearance to 0.6/0.3/0, repeat with approaching mob, remove wall one tick after step ends. Compare full travel. Log
desired and accepted deltas, sole anchors, pelvis and both shaft sockets on a two-handed ultra repeat at equivalent fractions. Shared runtime must discard denial. No surge,
reopened blow or detached hand. Require a stable plant or visible release and new plant.

### 6. Thin target and corner · R05

V · confirmed. G/SwordGameTest.theFirstCutReachesAsFarAsTheBladeGoes:541–558 scans distance against a legacy control.
U/move/hit/SweepTest.findsTheFirstTouchAndMissesNone:30–32,62–77 uses synthetic tracks. Ultra light one selects a 210° arc at reach 3.5. M/move/engine/Wish.of,length:52–94 and
M/move/Run.edge:356–367 scale local Z.

D · +0.18 takes 0.90 to 1.08. V · A/pose/MovePoses.holdItem:619–645 aligns grip and rotation. M/move/hit/Sweep.find,first:34–74,183–205 tests moving boxes and eye clearance.

H · shared runtime. Phantom reach remains unproven. Sweep a thin box along the arc outside filmed steel, then just across it. Repeat sword at nominal and extended range, mirrored,
pitch ±85°, stationary and crossing. Add an inside corner blocking the shaft with clear eye ray. Log rendered edge, radius, target history, first solid and victim times. Require
visible support for each new hit, an outcome for each valid crossing and no hit beyond stone. A clear eye alone does not establish weapon clearance.

### 7. Hands, parts and rewards · R09 contact

V · confirmed. G/StrikeGameTest.everyBlowOfANodeHurtsAndTheRestStaysProtected, hitboxesOfOneBodyAreStruckOnce:437–492 uses synthetic blows and interaction entities. Its boss pause
test at 552–565 uses a husk. M/move/engine/Course.sweep:255–318 keys by blow and victim. M/move/hit/Strike.firstAttack:95–104 also checks body identity.
B/entity/BossPart.skipAttackInteraction:94–107 forwards to boss. M/move/engine/PlayerMoves.strike:460–475 special-cases dragon parts for combo credit. Double payment on a real boss
is unproven.

H · shared runtime. Cross two actual parts of one boss, then two bosses with one hammer heavy. Repeat using fixture blows main at 1, main and off at 3 with shares ½,¼,¼. Offset one
hand to miss. Log part, forwarded owner, dedup key, reaction location, HP, stagger, wear, procs, stamina and reward. Expect one result per reached owner per intended blow,
independent hands, named part response and no more than one swing's shared budget.

### 8. Boss opening, approach and threshold · R09 continued

V · confirmed. Combined/AvelineFightGameTest.meets,fight:117–154,203–259 tests aimed moves and activity. B/entity/Boss.move:1178–1193 can stop chase by distance while busy moves
bypass it.

H · shared runtime. Compare flat pursuit with a two-block pillar, sealed box and recessed water with and without stairs. Dodge Aveline’s `first` after its last turn. Log active
controller, path result, progress, line, legal moves and recovery. Require a real punish, then legal approach, visible reposition or disengagement. No wall hits. Trapping unproven.

V · confirmed. Combined/StaggerBossGameTest.heavy,fillAlmost,exposes:115–164 tests near-full. B/config/BossConfig.Numbers.DEFAULT,big:66–82,144–147 and B/config/BossSettings:24–34
give Aveline 250. B/entity/Boss.stagger,isBroughtDown,serverTick:202–221,967–974,1025–1030 can close capacity or delay kneeling. M/StaggerBars.add,size,view:214–248,379–401 rounds up using
M/net/StaggerMessage.STEPS:23. M/StaggerSettings.DEFAULT,size:21–33,65–67 sets decay and scaling.

D · open solo, no bonuses, sword heavy 15 → 11/182, hammer 22.5 → 17/182. Sword light omits stagger (M/move/Graph.Blow.CODEC:338–340 defaults zero).

H · combat policy. An apparently inert bar may be correct. Compare those hits on empty, then just below full during a committed move, phase change, after nine idle seconds and with
two contributors. Log accepted points, immunity, capacity, decay, locked/full/deferred, weak onset and viewer UUID. Presentation owns packet-to-pixel comparison. Isolate first
missing change before tuning.

### 9. Invalid equipment and delayed decisions · R08 and R10

V · confirmed. Combined/TwoHandedPairGameTest.theEffectOrTheGemEachLetsAHammerPair:84–110 covers hammer. M/move/engine/PlayerMoves.Grip.holds:84–103 and M/Swings.holds:578–590
compare slots and item types. H · shared runtime. Try two qualifying ultras, then a dedicated greatsword pair fixture. Replace one with same ID minus Featherweight before last
contact. Compare durability loss alone. Log both stack revisions, eligibility, selected pair and remaining contacts. Revalidate and cancel invalid future work only. Stale hits
unproven.

V · confirmed matching risk. L/PassGameTest.theSwordsPassingCutIsTheSameAtBothEnds:266–285 checks stock pass. L/MoveNetGameTest.aRefusedMoveEndsInTheirOwnGameToo:150–174 tests
refusal. M/move/travel/Inbox.read:43–60 can defer via M/move/travel/Walk.waits:269–279. M/move/travel/Prediction.told,agree:540–631 can rebind by node but explicitly repairs
changed non-null Passed. Persistent divergence unproven.

H · shared runtime. Adapt L/PassGameTest.aWallOnTheLeftSendsItRight:349–358. Predict left, force right via server-only left wall. Compare ordinary correction with delayed movement processing, then guard or swap before draining the queue.
Repeat with same node and different steering. Log sequence, generation, route, ack, root, edge and cue IDs on owner, observer and late join. Expect convergence, no revived attack,
second cost or repeated cue. Measure peak error and time to agreement.

### 10. Miss then mine · additional to R01–R10

V · confirmed. A/ClientSwings.mines:296–300 asks M/Targets.mines:89–95 about the first legacy shape. M/AttackKey.press:54–80 can convert a hold to mining.
U/AttackKeyTest.miningStaysTheGamesUnlessASwingIsRunning:298–308 injects a boolean.

H · combat policy. Aim past a husk at grass then stone, repeat without enemy. Tap, hold from sky onto block, swap to pick while held, release and click again. Log route, destroy
packets, server progress, block state and swing. Combat-only sword must swing without breaking either block. Fresh tool press mines normally. Actual break unproven.

## Smallest useful run

V · build-logic/src/main/groovy/slop.mod.gradle configureTests,runGameTest,test:52–61,101–107,188–191 enables server game tests. testbed/build.gradle
bossShots,moveSamples,prodServer,stressServer:83–110,112–133,159–166 separates film, offline Java, finished jars and load. T/main/J/testbed/stress/Stress.join,end:292–308,459–467
requests rolled gear and counts swings. T/main/J/testbed/stress/FakeClient.fight:298–310 increments before sending legacy AttackMessage. M/Swings.attackUnmeasured:215–241 refuses a
graph weapon.

H · shared runtime. A busy crowd could leave graph cost invisible. Force iron sword versus ultra. Count attempts, refusals and started actions by route before trusting any timing.

H · proposed, shared runtime. Future tasks in order, each via the build helper. Run `:mods:combat:test :testbed:test`, then `:mods:combat:runGameTest :testbed:runGameTest`. Archive
stock ultra, sword, pair, hammer and passing_cut before changing them. Run `:testbed:prodServer` with clean settings and matching stock clients, no trial packs or external combat
mod. Check startup, join, equip and replay with a second observer. Use `:testbed:stressServer` separately after validating its input route. Add dedicated client capture and a
server event recorder first. R · No Gradle, game, film, pictures, profiling or human trials here. The review's Gradle failure is unproven here.

H · proposed matrix. Start every case on row A. Change one variable for R01, R03, R05, R06 and R10, then combine stressors. Verify effective attribute and actual cadence. Use seed
772 for bounded uniform jitter per direction, preserving packet order.

| Run | Sword attacks/s | FPS | TPS | RTT ms ± one-way jitter ms |
|---|---|---|---|---|
| A dedicated loopback | 1.6 | 60 | 20 | 0 added |
| B speed only | 0.8 then 2.4 | 60 | 20 | 0 added |
| C render only | 1.6 | 30 then 144 | 20 | 0 added |
| D server only | 1.6 | 60 | 15 | 0 added |
| E remote | 1.6 | 60 | 20 | 80 ±10 |
| F combined | 2.4 | 30 | 15 | 160 ±20 |

H · shared runtime. Compare A/E/F in a duel and eight attackers against four multipart bosses plus 24 mobs, synchronized flurries and staggered starts. Fix gear, seed, hardware,
camera, view distance, packs and config. Save hashes. Warm 30 s then three 60 s runs. Report median/p95/p99 frame, pose, server tick and combat ms, allocations per tick, GC pauses,
candidate boxes, sweep pieces, narrow tests, block and path queries, packet counts and bytes per direction per second and per confirmed blow. Include missed frames and ticks.
Separate key-to-first-pose, receipt, first contact, damage and first legal recovery in ticks and wall ms. Count duplicates and corrections. Cost limits await baseline.

H · presentation and authored performance. Hide labels, disable effects and randomize old/new rear, side and remote films at normal speed before stepping frames. Try both live. Ask which side threatened,
when the next press registered, why the cut missed, where weight settled and when it felt safe to punish. Compare ultra preference. Restore effects and require identical outcomes.

## R · commands and output from repository root

Python ran with PYTHONDONTWRITEBYTECODE=1. Exit 0.

```text
python3 testbed/film/test_combat.py
................
----------------------------------------------------------------------
Ran 16 tests in 0.425s

OK
```

V · mods/bosses/art/scripts/aveline_fight/check.mjs plan loop:14–56 samples baked clip against path every 0.125 tick. It asserts scythe error <0.1 block, selected body edge error
<0.4 and selected metal excess <0.15. Hand residual from 2.2 units is printed without an assertion. H · authored performance. Perturb only a grip key while keeping the path fixed.
A floating hand could pass. Compare unchanged grip and require a separate calibrated hand limit. R · review confirmed. Two Node runs exited 0. Full second output below.

D · 40 summaries. Largest printed picture error 0.046 (row and cross), hand 3.56 (quarrel).

```text
node mods/bosses/art/scripts/aveline_fight/check.mjs
first the picture is off by 0.014 blocks at 18.125 a hand by 0.79 units at 27.00
   cut 12.2 to 15 metal beyond the edge 0.04
answer the picture is off by 0.021 blocks at 2.000 a hand by 0.78 units at 0.50
   cut 12.4 to 16 metal beyond the edge 0.04
shaft the picture is off by 0.022 blocks at 2.750 a hand by 0.34 units at 18.38
   butt 11.6 to 14.6 metal beyond the edge -0.01
reap the picture is off by 0.021 blocks at 8.000 a hand by 0.12 units at 9.38
   pull 14.5 to 21.1 metal beyond the edge 0.04
moon the picture is off by 0.035 blocks at 15.875 a hand by 1.01 units at 21.88
   circle 12.9 to 23.5 metal beyond the edge 0.04
verdict the picture is off by 0.020 blocks at 45.625 a hand by 0.36 units at 16.63
   verdict 13.9 to 17.3 metal beyond the edge 0.04
measure the picture is off by 0.034 blocks at 16.000 a hand by 0.79 units at 55.75
   left 12.5 to 18.3 metal beyond the edge 0.04
   right 23.7 to 29.9 metal beyond the edge 0.04
   held 37.9 to 44.1 metal beyond the edge 0.04
waltz the picture is off by 0.032 blocks at 32.125 a hand by 1.05 units at 34.13
   low 12.4 to 21.2 metal beyond the edge 0.04
   wide 26.8 to 36.8 metal beyond the edge 0.04
parting the picture is off by 0.027 blocks at 21.250 a hand by 0.28 units at 32.50
   pass 14.7 to 28.7 metal beyond the edge 0.01
fullmoon the picture is off by 0.027 blocks at 17.125 a hand by 2.68 units at 13.13
   circle 12.9 to 23.1 metal beyond the edge 0.04
leap the picture is off by 0.020 blocks at 47.375 a hand by 0.35 units at 18.38
   verdict 15.085 to 19.078 metal beyond the edge 0.04
long_leap the picture is off by 0.021 blocks at 49.375 a hand by 1.93 units at 19.75
   verdict 16.344 to 20.967 metal beyond the edge 0.04
leash the picture is off by 0.019 blocks at 61.625 a hand by 0.48 units at 27.13
   drag head is off its edge by 0.22 at 24.75
   bend 17.8 to 31 metal beyond the edge 0.01
split the picture is off by 0.017 blocks at 16.250 a hand by 1.07 units at 12.63
   split 23.5 to 27.2 metal beyond the edge 0.04
   tear 62.5 to 71 metal beyond the edge 0.04
anchor the picture is off by 0.018 blocks at 53.375 a hand by 0.17 units at 12.25
   right_leg tip_right is off its edge by 0.02 at 22.125
   left_leg tip_left is off its edge by 0.02 at 22.125
phrase the picture is off by 0.019 blocks at 54.125 a hand by 0.81 units at 47.63
   claw s23_claw_2b is off its edge by 0.13 at 29
   wrong_hand s23_claw_2b is off its edge by 0.17 at 70.375
   hook 10.4 to 24 metal beyond the edge 0.04
   cut 44.8 to 50.5 metal beyond the edge 0.04
wrong the picture is off by 0.017 blocks at 14.750 a hand by 3.47 units at 9.88
   wrong_hand s23_claw_2b is off its edge by 0.19 at 36.125
   cut 10.2 to 15.9 metal beyond the edge 0.04
dragged the picture is off by 0.020 blocks at 31.000 a hand by 0.12 units at 30.88
   low 11.6 to 21 metal beyond the edge 0.04
   wide 27.8 to 35.6 metal beyond the edge 0.04
quarrel the picture is off by 0.023 blocks at 35.000 a hand by 3.56 units at 29.63
   claw_behind s23_claw_2b is off its edge by 0.02 at 15.125
   claw_before s23_claw_2b is off its edge by 0.08 at 33.125
   blade_before 11.6 to 16.4 metal beyond the edge 0.04
   blade_behind 30 to 35 metal beyond the edge 0.04
raked the picture is off by 0.015 blocks at 2.250 a hand by 0.06 units at 25.75
   claw s23_claw_3b is off its edge by 0.11 at 13.875
   rake s23_claw_4b is off its edge by 0.19 at 14.5
minds_cut the picture is off by 0.014 blocks at 11.500 a hand by 3.21 units at 10.38
   cut 11.2 to 17 metal beyond the edge 0.04
minds_claw the picture is off by 0.023 blocks at 9.250 a hand by 0.66 units at 8.13
   claw s23_claw_2b is off its edge by 0.18 at 10.625
harvest the picture is off by 0.017 blocks at 80.250 a hand by 0.33 units at 74.38
   hook 14 to 23.6 metal beyond the edge 0.04
   blow 38.5 to 42.2 metal beyond the edge 0.04
own_first the picture is off by 0.014 blocks at 18.125 a hand by 0.42 units at 18.88
   cut 12.2 to 15 metal beyond the edge 0.04
own_answer the picture is off by 0.021 blocks at 2.000 a hand by 0.16 units at 17.00
   cut 12.4 to 16 metal beyond the edge 0.04
own_measure the picture is off by 0.034 blocks at 16.000 a hand by 0.21 units at 42.38
   left 12.5 to 18.3 metal beyond the edge 0.04
   right 23.7 to 29.9 metal beyond the edge 0.04
   held 37.9 to 44.1 metal beyond the edge 0.04
row the picture is off by 0.046 blocks at 24.625 a hand by 0.12 units at 20.75
   row 11.8 to 18.4 metal beyond the edge 0.04
   again 22 to 28.4 metal beyond the edge 0.04
throw the picture is off by 0.015 blocks at 19.250 a hand by 0.37 units at 37.13
   out 15.6 to 28.4 metal beyond the edge 0.04
   back 28.8 to 35.4 metal beyond the edge 0.04
ring the picture is off by 0.018 blocks at 32.125 a hand by 0.11 units at 44.00
   first 19.7 to 29.1 metal beyond the edge 0.04
   second 29.2 to 38.6 metal beyond the edge 0.04
shears the picture is off by 0.016 blocks at 35.500 a hand by 0.37 units at 44.13
   shears 21.1 to 25.6 metal beyond the edge 0.04
   across 31.1 to 35.6 metal beyond the edge 0.04
fall the picture is off by 0.020 blocks at 31.250 a hand by 0.37 units at 44.13
   fall 23.9 to 26.6 metal beyond the edge 0.01
hang the picture is off by 0.021 blocks at 53.375 a hand by 0.34 units at 10.38
   fall 23.9 to 26.6 metal beyond the edge 0.01
   torn 49.1 to 52.7 metal beyond the edge 0.04
hook the picture is off by 0.020 blocks at 26.000 a hand by 0.39 units at 38.13
   lands 17.6 to 20 metal beyond the edge 0.04
   hook 28.8 to 33.6 metal beyond the edge 0.04
plunge the picture is off by 0.015 blocks at 34.750 a hand by 0.19 units at 13.00
   plunge 12.8 to 15.6 metal beyond the edge 0.04
pass the picture is off by 0.025 blocks at 20.750 a hand by 0.89 units at 24.63
   body head is off its edge by 0.21 at 17.625
   pass 8.7 to 17.726 metal beyond the edge 0.04
cross the picture is off by 0.046 blocks at 11.875 a hand by 0.89 units at 6.63
   body head is off its edge by 0.16 at 14.625
   cross 7.526 to 14.711 metal beyond the edge 0.04
pendulum the picture is off by 0.015 blocks at 14.750 a hand by 0.12 units at 7.63
   far_bow 10.8 to 25 metal beyond the edge 0.01
   near_bow 31 to 44 metal beyond the edge 0.01
bows the picture is off by 0.015 blocks at 14.750 a hand by 0.12 units at 7.63
   far_bow 10.8 to 25 metal beyond the edge 0.01
   near_bow 31 to 44 metal beyond the edge 0.01
halo the picture is off by 0.014 blocks at 27.000 a hand by 0.14 units at 1.88
   claw s23_claw_4b is off its edge by 0.09 at 20.125
   ring 11 to 23 metal beyond the edge 0.04
halo_again the picture is off by 0.014 blocks at 24.500 a hand by 0.19 units at 20.50
   claw_again s23_claw_4b is off its edge by 0.09 at 11.125
   ring 0 to 16 metal beyond the edge 0.04
```
