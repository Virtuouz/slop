# 08 · Player intent, guard and jumping

**Verified base** `fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099` · issue #772

**Derived verdict (§4.2–4.4).** A sword tap can disappear before the server sees it. The
server already knows how to wait for a return. It cannot choose that return by footing. A
running attack blocks weapon guard. Shield use takes another route.

**Hypothesis · proposed first change.** Keep the graph. Give combat policy one saved attack
and a separate guard command. Have the shared runtime invalidate all outstanding work from the
interrupted action. Prove this on wrath and Passing Cut before adding more branches. A wider
link alone fails both tests.

## Reading the evidence

**Verified paths.** Expand the prefixes below. Java names denote `.java` files. A label covers
its paragraph or table. Hypotheses include proposed experiments and expected symptoms. All
times are in game ticks unless stated otherwise.

- `I` = `mods/combat/src/main/java/io/github/virtuouz/slop/combat/impl`
- `M` = `I/move`, `E` = `M/engine`, `T` = `M/travel`
- `C` = `mods/combat/src/client/java/io/github/virtuouz/slop/combat/client`
- `D` = `mods/combat/src/main/resources/data/slop_combat/slop_combat`
- `G` = `mods/combat/src/gametest/java/io/github/virtuouz/slop/combat/test`
- `K` = `core/src/client/java/io/github/virtuouz/slop/core/client`
- `S` = `core/src/main/java/io/github/virtuouz/slop/core`

## Which press gets through?

**Verified (§4.1 routing, confirmed).** `E/Weapon.of,whole:22–45` tries the pair first. The
chosen moveset needs a plan for light and every declared heavy. `D/moveset/sword.json:51–60`
selects sword, sword_heavy and a separate ability. Missing plans leave the old swing path
available. `C/ClientSwings.weapon,held:243–270` also checks server support, item use, raised
weapon, player state and special vanilla targets. `register,attackKey,tick:169–172,285–354`
calls the key before vanilla attack, then settles it at client tick end. The old path waits
for the timer, roll and equipment lock. It uses `swing:436–462` and
`I/AttackKey.GRACE,busy:17,133–135`, based on time after the hit.
`I/Swings.attackUnmeasured:215–255` rejects a graph weapon on that route and charges a heavy
at start.

**Verified (§4.2, confirmed).** `I/AttackKey.press,tick,steering:54–126` and
`E/Presses.tick:22–54` distinguish these cases. `C/MoveKeys.tick:95–98` forwards them through
`C/move/OwnMove.send,reads:54–70,121–134`.

| Key on an eligible target | Graph messages and meaning |
|---|---|
| No heavy available | PRESS alone requests light. |
| Sword down then up | PRESS saves steering. RELEASE settles light, possibly in that same tick. Opening a screen abandons the hold. |
| Sword stays down | One HOLD at threshold if affordable. No repeat. A second click while undecided settles the first as light and consumes the new press. |
| Press too early | NOTHING consumes it. With no new click, keeping it down cannot rescue it or start a heavy. |
| Hold drifts onto a mineable block before settlement | MINE drops the hold. A sent PRESS can be left without a RELEASE or HOLD. |

**Verified.** `M/net/InputMessage:9–26` carries number, kind, steering and ability slot.
`T/Inbox.read,act:38–86` checks sequence, rate, steering and actor.
`E/PlayerMoves.input,press,may,due,settle,go,tick:189–289,346–374` checks equipment, item use,
guard and affordability. A new PRESS clears an undecided press. HOLD needs a press and waits
until due. RELEASE needs a press too. No heavy means immediate settlement.
`Body.begins:488–524` spends up to the remaining stamina at heavy start.
`I/CombatConfig:20–32,45–57,129–131` sets 20 stamina and 0.3 s. **Derived.** Six ticks include
the press tick. A valid press at 7 held through 12 can start shoulder at 12, given matching
clocks and free hands. A hold starting on a rejected tap at 5 cannot.

### Wrath at 1.6 attacks/s

**Verified inputs (§4.2, confirmed).** See `D/graph/sword.json:2–35` (clock, ways, nodes),
`D/graph/sword_heavy.json:2–14` and `D/graph/passing_cut.json:2–15`.
`M/Timing.of,strike:24–62,84–86` scales the whole node, caps stretched strike pieces and
distributes the balance over the rest. `M/Run.tick,time,end,pose:252–265,329–332` maps back to
file time. `M/Graph:31–38,430–431,562–563` defaults `from` to 0 and `keep` to 10.
`E/Rules.open,link:15–51` uses the latest blow end, even on a miss.

**Derived (§4.2 table, confirmed).** At 20 TPS, 20 / 1.6 = 12.5 ticks per nominal swing. Each
file's factor is 20 / (12.5 × 1.6) = 1. No cap binds. From each node start, open = end −
min(4, (end − last blow end) / 2). Open permits a request even on nodes with no outgoing link.

| Node | Clip and entry tick | Active span | Open | End | Open to end | Ordinary light destination |
|---|---|---|---|---|---|---|
| wrath | sword 0 | 3.2–5 | 6.5 | 8 | 75 ms | middle |
| middle | sword 8 | 3.2–5 | 9 | 13 | 200 ms | high |
| high | sword 21 | 7.2–9 | 15 | 19 | 200 ms | wrath |
| shoulder | sword 60 | 3.2–5 | 14.75 | 18.75 | 200 ms | none |
| pass | passing_cut 0 | 6.6–9.2 | 18 | 22 | 200 ms | none |

**Verified.** `C/MoveKeys.before:82–92` sets openAt to key ticks plus Rules.open minus
ClientRuns.now. `C/ClientSwings.attackKey:285–294` passes key ticks **plus one**.
`C/move/ClientRuns.register,now:46–55,140–143` counts the last completed tick.
`C/SlopCombatClient.onInitializeClient:39–51` registers that advance before ClientSwings.
`I/AttackKey.press:54–80` tests strict less-than.

**Derived (§4.2 lost tap, confirmed as a code path).** Let t be the last completed client tick
minus wrath start. For a fresh click with wrath visible, no pending attack and no mining, the
key passes when **t + 1 ≥ 6.5**. The upcoming sample is what matters. Do not equate a video
frame with it.

| Client t | Upcoming sample | Result |
|---|---|---|
| 4 or 5 | 5 or 6 | Consumed locally. No PRESS. |
| 5.49 / 5.50 / 5.51 | 6.49 / 6.50 / 6.51 | Drop / pass / pass for a fractional start. |
| 6 | 7 | First passing sample for an integer start. A same-tick tap can send both messages. |

**Verified.** `E/PlayerMoves.counts,go,tick:47–59,180–182,225–288,346–374` gives PRESS three
ticks of tolerance plus 0.000001. A settled request waits in wanted until open.
`E/Engine.press,now:179–182,207–209` dates the course press when forwarded.
`E/Course.press,tick,follow:86–100,141–208` stores the first and traverses a matching link at
the boundary, including a fractional one. `E/Rules.link:44–52` starts at max(end, pressed).
`E/PlayerMoves.begin,Body.over:291–334,550–583` tries a retained link first. A counted input
with no destination gets another chance as a new move on DONE.
`E/Engine.start,finish:124–165,253–279` uses current server time for a fresh player Ask. Only
the creature callback sets `ending`.

**Derived.** With integer server start at 0 and no conflicts, PRESS at 3 fails, at 4 or 5
passes the 3.5 threshold. Inject PRESS and RELEASE at 5 directly and the server can count
light at 7 and link at 8. No such packet comes from the rejected client sample. At 6.49 a
direct Course press still fails. At 6.5 and 6.51 it counts. Those are relative boundary
probes. An ordinary integer clock never polls at 6.5 from start 0. A settled light at 9 or
exactly 18 can still start middle then. At 19 it starts wrath. The 75 ms is only the pre-end
interval. At speed 2 the factor is 0.8, giving active 2.56–4, open 5.2 and end 6.4. A queued
fresh start after shoulder at speed 1.6 can begin at 19 instead of 18.75. **Hypothesis ·
proposed (shared runtime).** If a restart feels late, compare that 0.25-tick gap to a woven
start at 18.75. Log predecessor end and successor start. Pass the exact boundary to fresh
starts too.

**Verified.** `M/Graph.Input,From,If,Link:46–78,211–224` separates entry conditions from
light/heavy links with optional HURT. `M/Run.begin,linked:118–167` takes the first matching
way on entry. A link advances action number and reuses plan and Ask with way −1. It rechecks
steering, lateral first. `M/Ask:29–44` and `M/Run.entry:278–281` give these player starts no
creature entry. `I/clip/Playing.find,joined:162–245` samples from plus local time, uses rest
after end and blends changes. `C/pose/MovePoses.pose,intoPass:461–499` also adjusts the foot
into a pass.

**Derived.** A continuous return arrives at the same sword tick 8 that wrath leaves. The
source pose has hips −40°, chest −56° and both feet planted (`mods/combat/art/clips/sword.py
BODY,FEET:20–28,111–116`). After a pause the player may already be in rest 40–46. Middle still
targets 8. High ends at 40 and loops to 0. Shoulder is a fresh entry at 60, never a heavy link
from wrath. These values describe the source pose.

**Hypothesis · proposed test and fix (combat policy).** A player tapping on impact may see the
sword settle. A new tap at sample 7 can chain. Replay the table through the callback and
separately through PlayerMoves. Log key sample, openAt, coming, messages, wanted, counted,
action and clip tick. Retain one eligible press from first active time through end. Preserve
its steering. Only its own hold may upgrade it. Move both key and server admission earlier.
Keep the existing late timeout for settled returns. Log supersession by ability or guard.
Spend once at dispatch. Authored performance should compare the continuous catch with a late
pickup from rest before adding a separate late pose.

## Context that disappears

**Verified (§4.2 and §4.4, confirmed).** `E/Wish.of,from:25–26,52–75,96–124` samples
attributes and footing on a fresh Ask. Roll and perfect flags can coexist. A passenger stops
there. Ground includes collision within 0.6 below. Sprint requires that ground test. Air
excludes water, lava, climbing, gliding and creative flight. LEAP needs ground and a room
check in `M/Run.begin:118–133`. The three graphs above each have one unconditional way. None
tests direction for a new node. Even adding an air opener would leave wrath → middle intact.

**Hypothesis · proposed test and fix (combat policy and authored performance).** Sprint,
standing and airborne taps may feel identical. Compare a fresh tap one block up with sprint on
level ground. Then leave the ground between a saved tap and tick 8. Log Wish flags, link
choice and actual ground at exit. Choose a rising, falling, landing or grounded return at exit
with the saved direction. Preserve the primary cut with a shield. Give sprint a driving entry
and air a tucked pickup from the outgoing blade side.

### Jump

**Verified (§4.4 suppression, confirmed).**
`C/mixin/RollInputMixin.slop_combat$noSteering:20–31` zeros jump while the roll moves, a
legacy step moves or OwnMove carries. Roll also zeros both steering impulses and sneak.
`C/move/OwnMove.carries:196–199`, `T/Prediction.carries:342–348`, `I/Steps.may:44–55` and
`T/Stride.carries:60–85` test next tick, push state, movement eligibility and the moving part
of the step. `T/Travel.since:95–97` supplies its start. `T/Walk.go,carries:127–156,197–202`
and `T/Stride.go:97–122` take movement over and carry vertical speed. Removing only the key
filter is insufficient.

**Derived.** At reference speed, unpushed wrath from tick 0 carries ticks ending 1, 2, 3. Its
last two step positions are equal. Tick 4 is free of that filter although contact is still
live. A jump at 2 may never take off. A jump at 4 does not itself fail
`E/PlayerMoves.Body.able:450–453` or `I/Swings.canFight:570–576`. Neither checks ground.

**Verified (§4.4 pose path, confirmed).** `C/pose/MovePoses.tick,drawing:195–227,502–545`
drives walk toward one by at most 0.34 per tick in ordinary air outside player flight. It
mixes clip feet toward base feet. Authored graph flight skips that override.
`E/Rules.open,landing:25–36,102–112` shuts ordinary input throughout graph flight.
`E/Course.tick:165–180` can end it as FELL or land in the same action via
`M/Run.landed:169–179`. No stock sword node above has flight.

**Hypothesis (§4.4 universal animation cancellation, unproven).** A jump that succeeds may
lose the authored stance while the blade continues. Compare single-tick jump presses at 2 and
4 with a held jump, then repeat under a low ceiling. Record raw and filtered jump, carry,
vertical velocity, ground, action, clip time, foot mix, contacts and payments. A continuing
action with changing feet isolates the pose problem. Shared runtime should apply one legal
takeoff and gravity alongside horizontal travel. Keep the action and hit history through
ceiling contact and landing. Combat policy should use actual footing at yield. Authored
performance supplies the legs and landing catch. Never launch again just because a link was
taken.

### Roll into attack

**Verified (§4.4, confirmed).** `C/ClientRolls.tick,mayRoll,start,step:36–52,131–241`
remembers R for four ticks, longer while a blow makes it wait. It checks recent ground, rest
and stamina. Direction defaults backward. Sprint can resume on forward input.
`C/MoveKeys.mayRoll,rollWaits:63–74` consults `E/Rules.roll:79–93`.
`I/Rolls.rollUnmeasured,moveOver,begin:167–249` can defer again on the server, checks cost
before waiting, pays at start and lowers guard. `E/PlayerMoves.roll:414–421` clears keys and
the last combo even when scheduling. `E/Course.roll,tick:102–107,141–168` sweeps to the cut
and ends ROLLED before a link. `T/Prediction.roll,rollRefused:292–316` can restore a
still-live predicted run on refusal.

**Derived (§4.4 flurry, confirmed as synthetic).** Each unfinished blow with start minus
candidate below 2 − 0.000001 moves the candidate to its end. Wrath at 1 can yield now. At 2 it
waits to 5. For active spans 2–3, 4–5, 6–7, 8–9 the candidate goes 1 → 3 → 5 → 7 → 9. That is
400 ms at 20 TPS. A roll_until of 8 rejects that request. A two-tick gap stops the cascade.
**Hypothesis · proposed (combat policy).** If evasion feels stuck, replay both gaps and log
each candidate. Commit only the current blow and drop later ones once the evade wins.

**Derived (§4.4 partial success, confirmed).** For an ordinary first roll starting at R,
`I/RollConfig.DEFAULT,ticks,protectedTicks:10–16,42–48` gives 8 ticks, 3.5 nominal blocks and
25 base stamina before modifiers. `I/Rolls.protects,of:131–151` and
`I/RollCurve.protects:31–37` include elapsed 0 through 6. `C/ClientSwings.roll:208–217` calls
AttackKey.busy with length twice. The key sample opens at R+4. Server counts can admit R+1 (8
− 4 grace − 3 early). With no other lock, a settled graph light waits until R+8 via
`I/Rolls.endsAt:126–129` and `E/PlayerMoves.go:270–288`. `C/move/OwnMove.roll:146–158` and
`T/Prediction.press,tick:161–185,433–441` also wait for free time. The first unused roll can
flag a fresh Ask through R+18 (`E/PlayerMoves.begin,ask:53–57,315–344`). Sword still picks
wrath. Earliest nominal contact is R+11.2. There is no in-roll sword hit or saved middle.

**Hypothesis · proposed (combat policy, authored performance).** Attack during travel may feel
disconnected. Even direction may be gone when ClientSwings reads the filtered impulses. Roll
right out of wrath and tap at key samples R+3 and R+4. Compare with R+8. Log raw and sent
steering, roll end, node, velocity, hit and stamina. Use an explicit low exit from the
supporting foot with the roll direction. Give a damaging paired roll its own active span and
one roll payment. Keep protection independently timed.

**Verified (§4.4 trim, confirmed with corrected evidence).** The rule is
`mods/armor/src/main/resources/data/slop_armor/slop_armor/trim_pattern/aveline.json:3`
(step_in, 3–7 blocks). The review's bosses path
`mods/bosses/src/main/resources/data/slop_bosses/trim_pattern/aveline.json:2–5` names the
template. `mods/armor/src/main/java/io/github/virtuouz/slop/armor/impl/trim/StepIn.java
register:41–58` offers the stride.
`S/impl/combat/RollDashes.register,swing,tick:29,60–71,88–121,188–201` consumes the first
swing opportunity with a 20-tick post-roll window. It requires ground and a target to dash. It
sets velocity and hurtMarked. `T/Walk.go:127–147` can suppress the graph step on that flag.
**Hypothesis (double movement unproven).** Compare trim on/off facing a reachable dash target
beside a wall and ledge. Trace both requested deltas, hurtMarked and actual travel. Shared
runtime should resolve both together if the step doubles or disappears.

### Ability, equipment and mining

**Verified (§4.2 hand-back, confirmed).** `S/api/combat/Abilities.SLOTS:35`,
`K/AbilityKeys.register,route:34–43,74–89` and `K/mixin/AbilityKeyMixin:32–35` share 1–9 with
the hotbar. Screens, spectators and creative toolbar modifiers bypass routing.
`I/ability/AbilityData.slots:121–152` takes a main-hand base override or moveset ability
first, then item abilities. `C/ability/AbilitySigns.register:42–54` leaves empty slots alone
but consumes an occupied one even on refusal. `C/move/OwnMove.ability:80–109` checks cooldown
and lock, sends carried slot first, then ABILITY with steering and slot. It predicts graph
abilities.

**Verified.** `E/Weaving.press,go,begun:75–143,205–239` checks slot, guard, cooldown and kind
lock. ALONE rejects a run or remembered combo. A legal ability without a move fires
immediately outside a roll. The first legal move ability may queue before ordinary open. It
displaces any counted attack. It waits through a run or roll and revalidates at start. Only
WOVEN saves the predecessor. FINISHER ends the chain (`I/ability/Ability.Sort:26–32`,
`E/Weaving.start,begins,ended,follows:153–203,266–273,297–325`). `I/ability/Deeds.begin:36–47`
spends cooldown at start. `I/ability/Cooldowns.locked,spend,shut:108–146` applies a
configurable other-kind lock at end, disabled by default (CombatConfig above).

**Derived.** With `D/ability/passing_cut.json:2–4` and
`I/ability/Ability.cooldownTicks:187–189`, slot 1 at wrath 5 can start pass at 8 and spend 160
ticks of cooldown. Its contact is 14.6–17.2 absolute. Light settled at 26 can start middle at 30. `E/Rules.handedBack:54–76` shifts wrath's end to pass end and combines hurt flags.
Body.over uses it on DONE only. A pass from idle has no wrath to return to.

**Verified (review equipment check, confirmed).** `C/ClientSwings.tick:307–324` clears pending
key state on selected slot or main item change, including a click read earlier that tick.
`C/move/OwnMove.changed:176–187` stops prediction and retains busy time.
`E/PlayerMoves.Grip,Body.able,over:84–104,450–453,550–583` checks slot and item type plus off
item only for pairs. A failed grip stops the run and locks to its end.
`I/Swings.holds,stillSwinging:578–598` uses similar identity. **Hypothesis (stale profile
unproven).** A same-item replacement with different reach, or a changed shield on a solo
sword, could keep an obsolete attack. Swap at wrath 2 and during hold. Compare slot change,
same-item replacement and ordinary wear. Log both hands, accepted Ask, current profile, stop
and next start. Shared runtime should invalidate on relevant profile changes and preserve
ordinary wear.

**Verified (review mining, confirmed).** `C/ClientSwings.mines:296–300` uses the first legacy
light shape even for graph weapons. `I/Targets.enemy,mines:66–95` allows block mining when no
qualifying enemy is found. AttackKey can give the press back to vanilla even mid-hold.
**Hypothesis (actual break unproven).** Tap over grass and hold from sky onto stone with and
without a nearby enemy. Swap to a pick. Log callback result, destroy progress and server block
changes. Combat policy should consume the entire press for combat-only melee, including
misses. Reset break progress on equip, enforce on server and preserve deliberate tool use.

## Guard must own the interruption

**Verified (§4.3 weapon refusal, confirmed).** `mods/combat/README.md:553–579` gives
interactions priority and excludes swings during guard and vice versa.
`C/mixin/MinecraftMixin.slop_combat$block:12–24` tries weapon guard at use tail. Earlier
interaction can consume use. `C/ClientBlocks.raise:61–92` and
`C/ClientSwings.swinging:163–167` refuse any visible run or busy timer.
`I/Blocks.raise:134–159` independently rejects rolling, broken weapon guard, item use and
swinging. `I/Swings.EARLY,swinging:74,431–438` allows one tick of slack.
`E/PlayerMoves.moving:385–394` still blocks for counted input, queued ability or flight.
**Derived.** Idle weapon guard can succeed. A request during pass 7 fails. With nothing
queued, a direct server raise at pass 21 can pass that test even while the client sees a run.

**Verified (§4.3 shield delay, confirmed).**
`mods/combat/src/main/java/io/github/virtuouz/slop/combat/mixin/BlockingMixin.java
slop_combat$noShieldDelay,slop_combat$shieldUp:25–89` changes the server player's five-tick
delay to zero, suppresses blocking during rolls and records shield use.
`C/mixin/MultiPlayerGameModeMixin.slop_combat$noShieldInARoll:15–22` checks roll. Neither hook
cancels offense. PlayerMoves.may checks use on start. Body.able and stillSwinging omit it on
continuation. `C/pose/MovePoses.tick:175–181` reports item use as busy but
`I/clip/Playing.tick:68–87` uses busy to break playback only without a run. **Hypothesis (§4.3
coexistence unproven).** With shield, pass may still travel or hit while protected. Repeat
pass 7 with empty offhand, shield and a usable door. Log use consumption, raisedAt, run, step
and both hits. A faster pose alone leaves the refusal and missing cancellation intact.

**Verified (§4.3 perfect, confirmed).** `I/BlockSettings.DEFAULT:21–36`,
`I/BlockRules.fresh,perfect,leak:9–21,37–48` and
`I/Blocks.raised,hit,shieldHit,weaponHit,first,perfect:199–210,276–385,393–435` give sword 60%
base reduction over 120° before modifiers and shield full eligible coverage at default 180°.
Perfect prevents damage without stamina. Ordinary weapon stamina failure breaks guard. Timing
is inclusive. **Derived.** Weapon through +5, shield through +7, rearm at +10 after lowering.

**Verified.** A qualifying perfect emits feedback, a signal and 15 default stagger for a mob
attacker. Different attackers can qualify on one raise.
`E/PlayerMoves.register,ask:148–155,336–344` records a timestamp for 15 ticks.
`I/Shows.register:40–51` sends PERFECT for weapon guard only.
`C/pose/PlayerPoses.seen:238–247` and `C/move/OwnMove.perfectBlock:169–174` remember that cue.
No counter request is created here. Normal attack requires lowering guard. Sword has no
perfect way. Ordinary shield knockback described in the README is distinct from a perfect-only
shove.

**Hypothesis · proposed proof (combat policy).** Hold guard through two frontal hits from
different mobs. Compare fresh raises at +5/+6 for sword, +7/+8 for shield, a rear hit and a
re-raise after nine ticks. Count signals, mitigation, costs and offensive actions. Today
expect no automatic sword return. Require exactly one quick cut or one shield push on the
first qualifying perfect per raise. Keep mitigation and existing stagger once per eligible
event. Sweep actual reach, allow a miss and forbid counter loops. Return to held guard without
a fresh perfect window. Authored performance supplies a short rising cut and shield-face
drive. Give no passive cover during their release.

### Decision for the first playable test

**Verified (review ordering mechanism, confirmed).** `T/Walk.waits,release:269–313` can defer
Inbox work. `I/net/Messages.register:47–70` handles roll and weapon guard separately.
`E/Engine.stop,tick:198–235` moves before Course sweeps. `E/Course.sweep:273–319` orders
contacts within a course. `M/hit/Late.swept,judge:64–80,99–127` can defer creature hits
against players. `E/PlayerMoves.Body.over:550–583` on STOPPED drops counted continuation and
ability return but does not call `E/PlayerMoves.State.forgetKeys:132–137`.

**Hypothesis · proposed (shared runtime, stale attack unproven).** Delay a move input in Walk,
raise then lower guard before release. Compare no delay. Log receipt, dispatch, gear revision,
action, stop reason and remaining work. Prevent an old swing after release. Version the input
protocol for shared ordering across commands. Stamp delayed work at receipt and reject
obsolete generations even if the hands are free again. Clear charge through button-up, wanted,
counted, saved combo, queued ability, roll request, pending legacy hits and voluntary dash.
Use STOPPED cleanup, including Weaving.ended and `I/Swings.leave:448–460` for legacy work.
Keep paid heavy stamina, spent cooldown, committed effects and external impulses. Charge
nothing for an ability that never started.

**Hypothesis · proposed (combat policy, supersedes README exclusion).** Use a remappable guard
key before interactions. Preserve ordinary use. After forced invalidation and gear checks,
legal guard wins immediately over roll, attacks and abilities. End roll protection if
interrupted. Order unresolved ties by guard first, then contact time, actor, blow and victim
ID. Use server acceptance g. Never rewind a committed result. For pass against a frontal
strike, place both contacts at local 7.

| Accepted guard | Outgoing pass | Incoming strike |
|---|---|---|
| Before 7 | Stop travel at g. Drop the blow. | Test guard at 7. |
| At 7 before resolution | Same. No tied offensive hit. | Guard already covers. |
| After both resolve | Keep hit and distance traveled. Cancel remaining step to 10.5 and later work. | Keep damage already dealt. |

**Hypothesis · proposed.** Judge delayed creature hits when due. Log original sweep and
resolution separately. Repeat with held heavy and queued return on a dedicated server with an
observer. Presentation predicts cover at once and corrects on refusal. Authored performance
plants the braking foot and catches the blade from its current side with shield or weapon
covering on the first defended frame. Keep commitment by delaying renewed offense until the
old recovery ends, except the perfect reward. Alternative combat policy allows attack two
ticks after lowering instead. Compare repeated guard taps for faster heavy cycling while
keeping defense instant in both versions.

**Verified (§4.2 tests, confirmed as assertions only).**
`G/SwordGameTest.outOfASprintTheAirARollAndAPerfectBlockThePhraseBegins,aGuardAndACutExcludeEachOther:621–673`
expects wrath across contexts and refusal mid-cut. It injects the perfect signal.
`G/BlockGameTest.aBlockAndASwingExcludeEachOther:375–393` covers legacy.
`mods/combat/src/test/java/io/github/virtuouz/slop/combat/impl/AttackKeyTest.java
aPressDuringASwingDoesNothingEvenLater,miningStaysTheGamesUnlessASwingIsRunning:237–247,298–308`
expects a lost early hold and mining outside busy time. These fixtures do not measure a
physical jump, client sampling or shield cancellation.
