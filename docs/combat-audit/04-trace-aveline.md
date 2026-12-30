# Aveline’s first cut · Part of #772

Inspected commit `fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099`.

**Derived · review §3 confirmed.** Keep the shared move engine.
Aveline and the sword already enter the same server clock and edge sweep.
The useful difference is how her artist plans the floor, body and weapon together,
then checks what survives export. The first place to challenge that advantage is
a stopped step during contact. A perfect bake can still give a misleading picture.

**Evidence key.** Verified means code or stock data. Derived means a calculation
or consequence of cited evidence. Ran means local output. Hypothesis includes
untested symptoms and proposed changes. Review dispositions refer to the supplied
Slop Combat review. All times below are ticks unless stated. No live observations.

| Key | Repository path |
|---|---|
| B | `mods/bosses/src/main/java/io/github/virtuouz/slop/bosses` |
| V | `mods/bosses/src/client/java/io/github/virtuouz/slop/bosses/client` |
| A | `mods/bosses/art/scripts/aveline_fight` |
| R | `mods/bosses/src/main/resources` |
| F | `R/data/slop_bosses/boss_fight/aveline.json` |
| G | `R/data/slop_bosses/slop_combat/graph/aveline/first.json` |
| P | `R/data/slop_bosses/slop_combat/path/aveline/first.json` |
| C | `mods/combat/src/main/java/io/github/virtuouz/slop/combat/impl` |
| M | `C/move` |
| D | `mods/combat/src/client/java/io/github/virtuouz/slop/combat/client` |
| S | `mods/combat/src/main/resources/data/slop_combat/slop_combat` |
| K | `core/src/main/java/io/github/virtuouz/slop/core/api/combat` |

## 2. One phase-one exchange

**Verified.** B/entity/Bosses.java KINDS 68–96 binds Aveline to AvelineBehavior.
B/aveline/AvelineBehavior.java hasFightFile, perform, tick 21–45 opts in,
offers an ordered cast and updates her boxes. Normal selection runs through
B/entity/Boss.java constructor 224–233 and serverTick 990–1044. B/attack/FightFiles.java FILES 41–46 locates the encounter data.
B/attack/Attacks.java tickMeasured, goOn, choose, begin 251–316,326–352,474–524,550–575
steps running attacks, gates new choices and retries a failed start.
Its lookAbout and Situation 713–737,956–1001 can shift focus to a neglected player.
The file phase is boss.phase() + 1. Distance here is boss.distanceTo(focus).

**Verified.** F first_pause_seconds, choice, phases, attacks.first 2–111 gives
0.4 s initial pause, no ordinary phase-one pause, no immediate repeat,
a six-second attention rule and quotas for wide attacks and openings.
`first` is one candidate through phase 1, weight 10, range 0–7.5 blocks.
Recent attacks and near/far distance alter its weight. Its name guarantees no order.
B/attack/Choice.java draw, shares, factor, own 199–222,270–326,414–449
checks phase, players, cooldown, refusal and range before weighting eligible options.
An ordered cast bypasses selection (B/attack/Attacks.java castOver 778–837).
**Hypothesis · proposed.** Log a natural draw before forcing repeatable contacts.

**Verified.** B/attack/MoveAttack.java register, begin, next, aim 59–132 stops navigation.
Default TARGET uses focus or first prey. B/attack/MoveSettings.java Stroke and Way.to
94–100,225–241 take one horizontal bearing relative to yaw and previous stance.
F way 89–98 yields approach = clamp(horizontal distance − 4.9, −1.6, 1.6).
Entry lasts max(6, |relative turn| / 15) with a 180° limit.
The request adds the previous stance back to the turn. The next stance is −15°.
K/MoveDriver.java Entry.share 54–57 eases the approach with cubic smoothstep.

**Verified.** M/creature/CreatureMoves.java register, start, Creature 26–94 bridges
MoveDriver to Fighter. It sets yaw immediately, restores it on failure and supplies
a new action number, speed 1 from MoveAttack, lengths 1, mob handedness,
ground/air, no steering and that entry. M/MoveData.java register, plan 34–69
resolves synced graphs and paths. M/engine/Engine.java start 124–165 rejects a
client start, busy body, invalid plan, illegal entry or unable fighter.
M/Run.java begin, at, entersInTime 118–150,283–292 selects the first matching way
and requires entry to finish by the first blow. G ways, stroke 2–7,56–61,255–267
has just one route to `stroke`, zero tilt and no turn window. M/travel/Travel.java turned 165–178 caps later steering at zero here.
**Derived.** Even 180° takes 12 ticks, just inside 12.2. Moving the target
after selection cannot redirect this cut. The visible turn can still be going on.

**Verified.** Without Combat, B/attack/MoveAttack.java ENGINE, plain, act, sweep
37–40,113–116,352–399 uses F plain 99–107. It faces early, stops tracking eight
ticks before the first hit and schedules `fight_first`, 19 ticks, one test at 14.
B/attack/MoveSettings.java Plain.meets 283–290 tests horizontal reach 6 and
±75° after a box query. With Combat loaded a failed start returns false at
MoveAttack 92–99. It never switches to plain inside that branch.

### Where the movement comes from

**Verified · review §3 confirmed.** A/first.mjs moving, first 1–25,33–45
sets a high right guard, sinks onto the back leg, passes the right foot forward,
cuts to the left hip and prepares the low return. Grip offsets are +7 and −11
model units. The right foot arrives at source 14, the left at 18.6.
A/actor.mjs steps, actor.local, solve 39–111 transforms room targets into the
turning body frame, blends planted and free feet, fits the shaft to shoulders,
iterates the root against reach and can slide the support grip.
A/first_moves.mjs made, first 14–25 stretches source 5–9.5 by 1.5. A/first_plan.mjs first 9–11 crops at 1.5 and yields at 20.5.
**Derived.** The two offsets cancel for late keys. The right plant is at local
14, inside the cut. The left catches at 18.6. The playable span is 19.

**Verified.** A/bake.mjs there, EDGES, baked 18–31,65–74,78–136 samples every
quarter tick. It extracts actual solved horizontal root travel into step keys,
leaves height on the clip and subtracts horizontal translation from the scythe.
Model −Z forward becomes engine +Z. X flips too. Positions divide by
16/1.27 units per block (A/math.mjs man 5–7, mods/bosses/art/scripts/aveline_lib.mjs SIZE 7, V/move/BossMoves.java SHAPES 32–34).
The bake keeps quaternion signs continuous, thins bone and step keys separately,
writes clip times in seconds and keeps up to eight extra ticks for blending.
G edges.blade 7–55 is a nine-point line including the heel and part of the shaft.
P tracks.main and stand line 1 hold pivot transforms and inverse step.
R/assets/slop_bosses/animations/entity/aveline.animation.json fight_first line 1
and R/assets/slop_bosses/move/aveline/first.json rows, grips, sounds line 1
carry the body and scene. The path lasts to 27. Damage stops much earlier.

### A worked hit and a clean miss

**Verified.** M/engine/Engine.java ACTIVE, register, tick, after 42–70,211–251
owns one active course per UUID on the server thread. At tick end it judges
pending hits first, then iterates a copy in insertion order. It checks eligibility,
reserves pass planning for players and moves before contact.
M/Run.java stepped, drawn 268–318 adds entry travel to the sampled cumulative step.
M/travel/Travel.java move, gone, since 44–102 rotates the difference by facing,
calls body.move(SELF) for the boss and records actual feet. A large discontinuity
resets the start. M/Footing.java at 3–13 interpolates straight between accepted endpoints. It has no intermediate wall-stop time.

**Derived.** Assume a fresh integer start T, right-handed, yaw 0, flat floor,
origin at her feet, stationary target at (0,0,4.9), no displacement from elsewhere.
Approach and turn are zero. G stroke 56–61,145–211,247–267 has no swing clock.
M/Timing.java of, strike 24–62,84–86 therefore gives factor 1 throughout. At nominal 20 TPS each tick takes 50 ms.

| Local time | ms | Derived result |
|---|---:|---|
| 0–6 | 0–300 | Enter high guard. Facing for collision is already fixed. |
| 11.6 | 580 | Scene swing sound becomes due even on a miss. |
| 12.2–15 | 610–750 | One cut. Test [12.2,13), [13,14), [14,15). |
| 14 | 700 | Desired step (0.1065,0,1.3429) blocks. Right foot down. |
| 15–19 | 750–950 | Four ticks clear of this edge. Left foot recovers. |
| 19 | 950 | Step ends at (0.1326,0,1.7261). AI may choose again. |

**Verified · review §§4.5, 4.7 confirmed.** M/engine/Course.java tick, beats,
sweep 141–188,229–251,273–319 clips intervals to each blow. The STRIKE beat
calls threaten within six blocks even on a miss (B/attack/MoveAttack.java
242–248,334–337). M/Run.java pose, world, edge 329–367 scales edge Z, rotates
by the sampled track, translates, mirrors X if needed and applies the stand.
M/Track.java Key.turn, Pose.point, at 58–72,142–151 normalizes rotations and
uses linear position interpolation and spherical rotation interpolation.
M/Stand.java world 16–32 uses left/up/forward in blocks from feet, then pitch
limited by tilt and yaw in degrees. M/hit/Sweep.java find, first 24–75,181–205
advances by separation over a speed bound against a moving box. It accepts
within radius 0.35 plus 1/64 block tolerance and checks eyes to closest box point.
M/hit/WorldField.java near, clear 21–60 uses collider blocks and ignores fluids.

**Derived overlap.** At 13.25, interpolate the accepted integer feet
at 13 and 14 from G step 164–192. This gives (0.059625,0,0.9514).
Rotate blade point two (0,2.103,1.905) from G 14–18 by the normalized
P main key at 13.25, add its pivot translation and those feet. Result ≈ (0.221,1.866,4.901). For a test box x ±0.3, y 0–1.8,
z 4.6–5.2 the gap is about 0.066. That is inside the radius in open air.
This sample proves overlap under the assumptions. It gives neither first touch
nor actual HP loss. Using the 13.25 graph step directly would give z 0.977.

**Verified.** WorldField.near excludes server players for this attacker.
M/engine/Engine.java Active.swept 91–96 hands their intervals to M/hit/Late.java
swept, judge, meets, strike, Those 63–93,99–177. It queues alive players
within 128 blocks, tests immediately if due and checks again on later ticks.
M/travel/Past.java target, delay 64–79,106–114 gives round(latency ms / 50),
clamped to 0–4. The old blade and footing meet the player's previous-to-current
box **at judgment**, collapsing movement over four blocks to the current box.
This is distinct from a player attacking a remembered creature. Late orders by contact time then victim ID within the pending batch.
It rechecks the fighter and spends blow ID plus victim entity ID before damage.
A defended attempt cannot keep trying the same player every sample.

**Derived failed version.** Keep the selection and move the target to z 12
before local 12, stationary through 19. The entry is unchanged.
With zero approach the root stays below z 1.5 during contact (G 145–211).
P main 12–15 line 1 peaks at z 1.2038. G blade 7–55 extends at most 3.283.
Even 1.5 + 1.2038 + 3.283 + 0.35 + 1/64 < 6.36, well short of z 11.7.
With nobody else in the sweep, there is no strike callback or contact packet.
The warning, sound, step and recovery still play. A bystander in the old lane
can take the blow. At 150 ms the tick-14 interval is due at T+17. A player
who escapes before judgment can also miss a blade that overlapped at T+13.25.

### Damage, defense and interruption

**Verified.** M/creature/CreatureMoves.java Creature.aims, strike 69–79 and
B/attack/MoveAttack.java Doer 284–349 exclude spectators, nonliving targets,
bosses and same-side followers. The adapter sends victim, blow, damage factor,
stagger and place. Doer checks successful sibling blows in any once group.
F first has one cut, no pull or such group. MoveAttack.strike, pastOthers
250–273 marks threat and preserves protection from the same boss. Otherwise it
zeros invulnerableTime and restores the prior value on failure if still zero.
B/attack/Attack.java hurt 332–340 calls victim.hurt with boss as direct source
and attacker. F damage (85) is 20. G damage (265) is ×1. R/data/slop_bosses/damage_type/weapon.json
scaling 1–5 allows difficulty scaling. No explicit shove, player weapon wear,
attacker stamina charge, combo payout or use of strike.stagger occurs in Doer.
Armor, final knockback, shield durability and other hurt hooks remain unmeasured.

**Verified · review §4.3 confirmed.** mods/combat/src/main/java/io/github/virtuouz/slop/combat/mixin/BlockingMixin.java
slop_combat$block, noShieldDelay, notWhileRolling 25–70 wraps the shield test
during hurt. C/Blocks.java hit, shieldHit, weaponHit, stops, first, perfect
276–384,401–435 checks shield first, then held guard and source direction.
Ordinary shield takes available stamina up to cost. Weapon leak is before armor.
Failure to pay breaks guard and leaves full damage. Eligible perfect defense
stops the blow, signals, plays effects and adds mob stagger. Repeat costs and
signals also have an attacker/time gate. C/BlockSettings.java DEFAULT 21–36
gives weapon/shield 0.25/0.35 s, rearm 0.5 s and 15 stagger.
M/engine/PlayerMoves.java AFTER_BLOCK, ask 56–57,336–344 retains context
for 15 ticks. S/graph/sword.json ways 2–4 has no special retaliation.

**Verified · review §7 confirmed.** B/config/BossConfig.java Numbers.DEFAULT,
big 66–82,137–147 and B/config/BossSettings.java 24–39 give 250 solo,
six seconds weak, 25 seconds minimum gap after weakness. C/StaggerBars.java
add, size 214–247 counts connected players in bar.hurt for scaling.
C/StaggerSettings.java DEFAULT, size 25–33,64–68 sets +50% per extra up to
four, decay 3/s after 8 s (C/StaggerBars.java pool.tick 319–325). B/entity/Boss.java stagger, endWeak,
isBroughtDown, serverTick 202–221,880–891,966–974,1022–1043 closes capacity
during arrival, change, weakness or departure. Full sets a flag.
F kneels 3 says after_attack. B/attack/Attacks.java isBusy, kneelsLater,
goOn 193–200,220–232,326–352 defers while held and prevents a fresh normal
choice when due. MoveAttack.strokeOver 223–240 checks before another stroke.

**Derived.** Fill from 235 with an eligible perfect block during this cut,
outside the gap in a stable phase. Expect full, finish through 19, then kneel
on the next eligible boss tick. A threshold crossing alone does not cancel
this attack. B/entity/BossBehavior.java staggered 186–188 calls expose.
**Verified forced interruption.** Successful Boss.expose at 13 instead
(B/entity/Boss.java expose, breakOff 859–877,286–290) stops navigation and breaks attacks with WEAK.
B/attack/Attacks.java breakOff 635–650 stops the driver first. MoveAttack.ended 275–282 marks the doer stopped on abnormal end.
CreatureMoves.stop 53–56 → Engine.stop, finish 198–205,253–282 removes
pending Late work for the body, ends the course and syncs an end unless replaced.
Resolved hits stand. Doer.over ignores stopped or superseded callbacks.

**Verified.** On normal completion Course.follow 190–208 ends this unlinked
node. Engine.finish preserves delayed hits on DONE. Creature.over calls
Doer.over → strokeOver → B/attack/Attack.java goOn 202–205 → Attacks.goOnFrom.
With no successor MoveAttack.turnRound applies the −15° stance. With an
immediate successor Engine.start 124–165 uses the exact prior end and processes
remaining time on stationary footing. Travel.since 90–97 catches up step time
next tick. **Derived.** This integer example leaves zero remainder.
A fractional predecessor can start the clock before the new body moves.

### The observer’s picture

**Verified.** M/travel/Sync.java register, changed, stood, met, over, late
54–67,88–168,178–196 sends tracking clients the run, corrections, node-relative
contacts with hurt boolean and end. New trackers get current footing and run
at tick end if still active. For this turnless node the correction threshold
is more than 0.05 block off expected travel. M/net/RunMessage.java 40–62
includes entity, acknowledgment, action, move, node, way, steering, age, timing,
lengths, mirror, stand, feet, entry and join state. No per-frame bones.

**Verified.** D/move/MoveReceiver.java register, run, end, met 20–76 dispatches
on the client main thread. Unknown monster plans end local playback. Older
ends cannot kill newer actions. D/move/ClientRuns.java register, go, stand,
watch 46–127 publishes K/MoveView and positions watched creatures.
M/travel/RunClock.java start 25–47 starts at local now minus age for a newcomer.
M/travel/Onlooker.java told, follow, snap, tick, drawnYaw 21–26,62–128,141–193
replays step deltas, retains 70% of positional error per tick, snaps above
two blocks and eases visible yaw over entry. M/Seen.java now, passage 162–175 uses last tick − 1 + partial tick.

**Verified.** V/render/BossModel.java setCustomAnimations 132–165 applies aim
then V/move/BossMoves.java look, begin, pose, body, pass 102–157,292–346,394–409,503–543.
The stand track supplies origin and facing. Action changes start a Played.
The renderer samples fight_first bones and adds scene travel. During entry
it steps the feet, blends the shaft, reaches both hands and shifts the weapon
by missing main-hand reach. Once entered it puts the sampled body directly.
An end fades toward the underlying pose over eight ticks (FADES 36–37).
V/move/MoveSounds.java tick, hear, play 19–44 crosses scene cues.
V/move/MoveLight.java draw 41–56 draws floor, blade and limb effects separately.

**Ran · review §§1, 3 confirmed.** `node mods/bosses/art/scripts/aveline_fight/check.mjs`
exited 0. Forty move reports. Exact relevant output follows, with other rows omitted.

```text
first the picture is off by 0.014 blocks at 18.125 a hand by 0.79 units at 27.00
   cut 12.2 to 15 metal beyond the edge 0.04
quarrel the picture is off by 0.023 blocks at 35.000 a hand by 3.56 units at 29.63
row the picture is off by 0.046 blocks at 24.625 a hand by 0.12 units at 20.75
cross the picture is off by 0.046 blocks at 11.875 a hand by 0.89 units at 6.63
```

**Verified.** A/check.mjs HAND, LOOSE, move loop 14–56 checks three scythe
points every 0.125 tick against normalized linear quaternion interpolation.
Limits are <0.1 block there, <0.4 for selected limb deviations and <0.15
for selected metal corners beyond edge radius. Wrist distance error relative
to 2.2 model units is printed only. **Derived.** First’s worst hand sample
is eight ticks past yield. This one-way metal coverage test cannot bound
empty space inside the hit radius. Neither Java interpolation nor final joins, wall correction, armor or multiplayer were exercised.

### What a player already has

**Verified · review §§4.1–4.4, 4.8 confirmed for these branches.** M/engine/Weapon.java
of, whole 24–45 tries the pair first and requires all named light/heavy plans.
Missing plans return empty. S/moveset/sword.json moves 51–60 names sword,
sword_heavy and a separate passing_cut ability. D/MoveKeys.java before 82–90
sets busy time. C/AttackKey.java press 54–80 can discard an early tap or turn
a held press into mining. M/travel/Inbox.java read, act 43–78 rejects old numbers,
can defer via Walk.java waits 264–280 and sends REFUSED on failed act.
M/engine/PlayerMoves.java input, may, counts, settle, go, begin 189–254,270–344
checks use and guard, settles release/light or timed hold/heavy and tries
continuation before fresh entry. M/engine/Rules.java open, link 14–51 and
S/graph/sword.json wrath, middle 6–24 give opening 6.5, yield 8, pickup at
clip 8 at speed 1.6. Three ticks of server tolerance (PlayerMoves 47–51)
cannot recover an unsent tap. M/engine/Weaving.java press 75–118 checks ability
and cooldown and can unpress a queued link. PlayerMoves.roll 414–422 forgets
keys and continuation. M/engine/Wish.java of, from 41–74,96–123 carries speed,
hand, steering and sprint, air, post-roll and perfect-block contexts into Ask.

**Verified · review §4.6 confirmed.** mods/combat/art/clips/sword.py pose, write
211–244 emits slop_combat/sword.gltf. C/clip/ClipCompiler.java compile, blade,
files 44–124,239–269 derives the fist from synchronized hips, chest, arm and
elbow keys, turns blade −Z to +Z and splits path/sword.json from the client
clip/sword.clip including optional own tracks. C/clip/Playing.java find, joined
179–201,215–245 handles break, rest, weight and continuity. D/pose/ThirdPerson.java
pose 96–101 calls MovePoses.java drawing, pose, holdItem 446–489,516–573,627–645.
C/clip/Drawing.java body 46–77 mirrors trunk and limbs. Feet mix with walking,
riding masks legs, pitch is limited and running hands can follow Seen.
Missing clip falls back to path hands on base pose. C/pose/Stance.java solve
373–414 adjusts chest and hips for reach. ItemGrip orients the item. An unpaired
shield keeps its usual transform. D/mixin/ModelPartMixin.java copy, draw 17–52
propagates bends to armor. D/pose/OwnMoves.java render 50–86 uses own or usual
hands in first person. M/travel/Walk.java go 127–163 and M/travel/Stride.java
go 97–122 add player crowd, ledge, fall and correction rules to Travel.move. Aveline’s direct step cannot replace them.

## Where to test first

**Hypotheses · review symptoms unproven.** Each row names the first suspect,
a control and a test. Review §§4.5–4.7, 7 code paths confirmed, fixes proposed.

| Symptom | First loss and counterexample | Experiment and owner |
|---|---|---|
| Aveline swings at a pillar or stalls | B/entity/Boss.java move 1178–1193 stops chase at 3 + width and ignores moveTo result. Choice.own gates on distance. Way.to drops height. Same range on level ground can work. | Compare level, pillar and recessed pool. Log navigation result, actual rise, active driver and legal edge overlap. Combat policy should require a reachable approach before choosing. |
| A cut reaches around a corner | Sweep.find 57–63 asks about the eye ray. A clear ray can coexist with a blocked shaft. A full wall blocks both. | Place one block across the shaft only. Compare first solid and victim times with open air. Shared runtime should clip the swept span at obstruction. |
| Steel misses on screen after a stop | Footing.at loses stop time. Onlooker.tick smooths accepted feet. Free straight travel needs neither correction. | Stop half the tick-14 step, remove wall at 15. Log collision fraction, server edge and rendered tip at equal phase. Shared runtime retains stop time. Presentation corrects live geometry first. |
| A return slides or loses its legs | sword.py STEPS, FEET, carried 14–18,111–116,170–194 subtract planned travel. Gait mixing in D/pose/MovePoses.java tick 195–227 can replace feet in air. Full middle step matches S/graph/sword.json 15–24. | Compare 100/50/0% step and takeoff. Zero leaves 0.6 × 16/0.9375 = 10.24 model pixels before solving (derived). Measure final right sole and hip. Authored performance supplies plant/release. Shared runtime supplies accepted travel. |
| Stagger looks empty | C/StaggerBars.java view, send 379–432 distinguishes LOCKED from FILLING. D/SlopTitlesSupport.java stagger 30–36 reduces both empty states to zero and false. A perfect block can add 15. | Trial below. Presentation should preserve lock reason. Combat policy owns gain and deferred kneel. |
| Several parts seem to pay twice | B/entity/BossPart.java skipAttackInteraction 94–107 forwards to boss. M/hit/PlayerStrikes.java body 292–294 special-cases dragon parts. Strike.java firstAttack 95–104 can still reject a second forwarded boss attack. | Cross torso and head versus torso alone. Count attempts, forwarded IDs, health, stagger and rewards. Shared runtime retains part and owner separately. |
| A turning head takes a hit outside its picture | B/aveline/AvelineBoxes.java INTO, fights 35,157–173 blends for six ticks from B/attack/Attacks.java beginsMove, moveAge 167–170,187–190. BossMoves.look follows variable entry. Straight entry also takes six. | Compare 0° and 180° at tick 8. Overlay server head box and drawn head. Shared runtime should export entry phase to parts if they diverge. |
| Same slot keeps old reach or wrong side | M/engine/PlayerMoves.java Grip, able 84–103,450–453 compare slot and items. M/travel/Prediction.java Known, told, agree 53–70,540–631 can retain predicted ask and way for matching node. It does repair pass changes. | Replace same item with different reach, then force opposite steering into same node. Compare to different-slot refusal (told 681–699). Shared runtime compares both profiles and branch. |
| Tip hits beyond the item | Wish.length 83–94 and Run.edge 356–367 extend local Z. MovePoses.holdItem rotates about grip. Creature lengths stay 1. | Overlay base and increased reach on a thin target in both hands. Shared runtime requires visible calibrated length or accepted travel. |
| Tap vanishes or guard loses to offense | AttackKey.press can drop tick 5 before transport. C/Blocks.java raise 134–158 rejects C/Swings.java swinging 431–438 including PlayerMoves.moving 385–394. Idle guard can work. | Compare taps at 5 and 6.5 and hold over grass versus air. Raise guard during passing_cut versus idle. Log sent, deferred, accepted, canceled and spent IDs. Combat policy owns priority and mining eligibility. |

**Verified · review §7 confirmed.** S/graph/sword.json blows 13,24,35 omit
stagger, default zero (M/Graph.java Blow 338–343). S/graph/sword_heavy.json
shoulder 14 gives 15. M/hit/Strike.java damage 157–174 requires hurt and positive
loss. C/net/StaggerMessage.java STEPS 21–33 uses 182. R/assets/slop_bosses/titles/style/aveline.json
second 131–150 gives 148 × 2. mods/titles/src/client/java/io/github/virtuouz/slop/titles/client/draw/Bars.java
second 438–456 rounds width. **Derived trial.** Solo, open, empty, no bonuses
or decay, one heavy should give ceil(182 × 15/250) = 11, then round(148 ×
11/182) = 9 pixels. Log loss, capacity, contributors, pool, state, boss UUID,
viewer and drawn width. Repeat during change and at 235. Separate zero gain, missing update and delayed kneel before tuning.

## 4.2 What the two controllers should share

**Verified · review §4.7 confirmed in scope.** M/engine/PlayerMoves.java Body.strike, begins,
finish 460–476,488–547 uses PlayerStrikes, counts enemy hits, excludes borrowed
abilities from ordinary progress and pays heavy stamina at start.
M/hit/Strike.java once, enchants, wearLater 106–131 budgets by share and
defers wear by blow and hand. The boss enters through a different Fighter.

**Hypothesis · review §5 proposed.** Extend Ask, Run and Course behind the core
driver. Keep old packs on current defaults. Version new fields and wire format
together. Reject mismatched content before play. No feature-to-feature imports.

1. **Combat policy.** AI keeps attention, phase, cooldown, anatomy, immunity
   and allowed kneel. Players keep tap/hold, mining, loadout and costs. Submit
   actor, sequence, button down or up, or AI move ID, direction, target hint and equipment revision.
   Server stamps receipt, validates and resolves the move. One pending tap
   has an expiry. Distinguish request time, legal yield and successor pose.
2. **Shared runtime.** Key by actor life, action generation and node visit.
   Pin graph revision, way, steering, hand, lengths, speed map and start.
   Split at transitions and contact boundaries. Resolve desired root and turn
   through world collision once. Keep accepted segments, discard denied travel,
   preserve outside impulses and run the remainder in the legal successor.
3. **Combat policy and shared runtime.** At equal server time apply forced
   invalidation, legal guard, evade, attack then locomotion. Guard cancels old
   voluntary work including deferred input, travel, blows and ability returns.
   Keep paid costs. Sweep accepted paths. Sort by due time, contact time,
   actor, blow and owner ID. Revalidate after each result. Earlier stagger
   removes later offense unless policy defers it. No retroactive defense.
4. **Shared runtime.** For the sample at 150 ms, guard accepted before judgment
   at T+17 protects against an eligible unresolved hit. After commitment it cannot
   undo damage. Record miss, block, perfect, loss, impulse and reaction by
   generation, visit, blow and victim owner. Retain part and contact point.
   Replicate accepted identity, acknowledgment, phase, root, facing, correction,
   cancellation and event IDs. Send current state on tracking. Replay only
   valid unacknowledged inputs. Keep geometry server-safe and bones client-side.
5. **Presentation.** Deduplicate sound and effects by event. Smooth free joints.
   Compare rendered edge, both sockets and loaded sole to server samples on a
   dedicated server with a defender and late observer at 0 and 150 ms.

## 4.4 Could her weapon keep the cut?

**Verified.** B/fight/Loot.java dropSet 103–117 requests scored BOSS gear.
R/data/slop_bosses/loot_table/{entities,bags}/aveline.json pools 1–30 and
1–40 name no scythe. **Hypothesis · proposed.** Treat obtaining one as a design
choice. **Authored performance** should keep high right load, passing right plant,
diagonal catch low left and rising answer. Refit both sockets to one rigid shaft
on the player rig. Rebake its own edge, support intervals, shortened-step catch,
mirrored lead, airborne legs and guard exit. Validate after blending on slim and
armored bodies. Give first person its own framing. **Combat policy** should trial
a heavy with sword-style early steering only, no target approach, player stamina,
item-scaled damage and a longer whiff recovery. Blind-test recognition without FX.
**Shared runtime** should compare exported and final grips and edge under turns,
stops and corrections. Keep boss phase rules and dimensions out of the item.

**Verified counterexample.** B/entity/Bosses.java KINDS 132–154 gives
morwenna_beast separate left and right scythe parts. B/beast/SwipesAttack.java
begin, clip, swipe, lock 112–177 chooses one or both, schedules warnings and
locks an Arc. **Hypothesis.** Share timing and reaction events. A two-handed
player shaft cannot reproduce two independently placed body weapons.
