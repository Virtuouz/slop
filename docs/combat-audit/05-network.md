# Combat over the network · #772 · section 2

Audited commit `fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099`

**Derived.** Yes, two runs named `pass` can go round opposite sides. Even after the route agrees, a spectator can
see the attacker facing the wrong way. The first network change should make the accepted action and its cancellation
unambiguous. Keep the server sweep. Test facing separately from position.

Evidence labels apply through each paragraph or table. **Verified** means source or data. **Derived** means a
consequence under the stated inputs. **Hypothesis** includes proposed changes and experiments. No live results
are claimed.

Paths below start at `mods/combat/src/`. Use these prefixes and append `.java` to class paths. A class with no
prefix uses M. A member after a class names the symbol in that file. R paths include the extension.

| Prefix | Path |
|---|---|
| M | `main/java/io/github/virtuouz/slop/combat/impl/` |
| C | `client/java/io/github/virtuouz/slop/combat/client/` |
| E, T, H | M + `move/engine/`, `move/travel/`, `move/hit/` respectively |
| G | `gametest/java/io/github/virtuouz/slop/combat/impl/move/travel/` |
| R | `main/resources/data/slop_combat/slop_combat/` |

## Packet inventory

**Verified.** Namespace `slop_combat`. M/../SlopCombat.MOD_ID and onInitialize 35–69, net/Messages.register
18–71, move/net/MoveMessages.register 11–17, T/Sync.register 54–67. The server uses the connection's player for
all requests. The tables give each wire name, record fields, trust boundary and evidence. The class column also
gives the path to its record, TYPE and codec.

**Verified.** Configuration S→C has one empty capability, `engine_16`. JoinCheck.register 13–39 checks canSend
and disconnects incompatible clients. It never sends the payload. C/SlopCombatClient.onInitializeClient 33–38
registers it. The check establishes receiver support. It does not compare the visual assets.

**Verified.** Play C→S. Only `hold` also goes S→C under the same name.

| Wire name | Class and lines | Fields | What the server accepts |
|---|---|---|---|
| move_input | move/net/InputMessage 9–51 | number, kind (PRESS, RELEASE, HOLD, ABILITY), held, slot | Steering code 0–8 and key intent. Only ABILITY uses the one-based slot (ability/AbilityData.slots and slot 117–153). No client time, action, position, weapon or victim. T/Inbox.read, act 39–86 and E/PlayerMoves.input 189–203. |
| attack | net/AttackMessage 11–34 | number, kind, held | Legacy light or heavy request. Invalid steering becomes neutral. Swings.attackUnmeasured 215–273, M/../api/Steering.of 22–37. |
| hits | net/HitsMessage 11–31 | number, entities (up to 64 IDs) | Legacy candidate list and its order matter. Swings.hitsUnmeasured 374–410, strike 668–705 and canHit 723–748 recheck it. |
| hold | net/HoldMessage 17–31 | entity, down | Ignores supplied entity. Filters repeated state and floods. Checks readiness and heavy availability on down. Relays actual player ID to trackers for the wind-up. No charge credit. Swings.hold 332–359, C/ClientSwings.seen 418–434. |
| block | net/BlockMessage 15–26 | number, up | Weapon guard. Number pairs replies, never orders raises. Lower always drops. Up has a 60 per 20 tick cap. Already up updates number without rearming. Blocks.MOST_MESSAGES 61, requestUnmeasured and raise 117–158. |
| roll | net/RollMessage 16–29 | number, x, z | World direction request. Checks increasing number against last taken, finite nontrivial vector, body, ground grace, rest or second roll, commitment and cost. Can wait for a blow. Normalizes on start. Rolls.rollUnmeasured, moveOver, begin, mayRoll 167–291. |

**Verified.** Play S→C in addition to `hold`. Clients use the server's decisions for prediction, display or both.
T/Sync.changed, met, over, tell and send 88–99, 127–176 send graph changes, contacts and ends to the actor and
trackers when supported. Refusals and T/Walk.correct 399–406 go to the owner.

| Wire name | Class and lines | Fields | Client use and evidence |
|---|---|---|---|
| move_run | move/net/RunMessage 40–65,115–185,188–298 | entity, answered, action, move, node, way, steered, age, before, behind, speed, mainLength, offLength, mirrored, locked, held, far, at, feet, entry, joined, passed | Owner reconciles. Others reconstruct a run. C/move/MoveReceiver.run 30–57. Nested fields below. |
| move_end | move/net/EndMessage 17–36 | entity, answered, action, end | DONE, FELL, ROLLED, STOPPED or REFUSED (move/End 4–13). Owner and trackers apply different filters. T/Prediction.told 681–701, C/move/MoveReceiver.end 59–69. |
| move_contact | move/net/ContactMessage 11–45 | contact (attacker, action, blow name, side, node-relative time, victim, world place), hurt | Server result. Owner may unlock a hit link. Clients schedule feedback. C/move/MoveReceiver.met 71–76, T/Prediction.met 703–708, C/ClientImpacts.met 96–112. |
| abilities | ability/AbilityMessage 19–66 | resting (up to 32 entries of ability, left, whole), lock, optional spared weapon kind | Owner counts down remaining ticks. ability/Cooldowns.message and tell 157–176, C/ability/ClientAbilities.told and left 26–66. |
| swing_reply | net/SwingReply 19–40 | number, accepted, step, length, tired, carries | Owner corrects legacy combo and step or cancels pending swing. C/ClientSwings.answered 517–559. |
| guard | net/GuardMessage 16–27 | number, brokenTicks | Owner applies break timer and lowers matching prediction. No positive raise acknowledgment. Blocks.raise and drop 134–158,186–197, C/ClientBlocks.down 125–139. |
| roll_reply | net/RollReply 15–29 | number, accepted, tired | Matching refusal stops local roll and asks for the previous move back. C/ClientRolls.answered 262–277. |
| roll_settings | net/RollSettingsMessage 16–35 | cost, ticks, restTicks, distance, second | Owner predicts roll with server settings. Rolls.settings 362–374, C/ClientRolls.register and step 86–94,226–241. |
| dual_settings | net/DualSettingsMessage 15–24 | json | Join sends dual overrides if supported and within 262144 characters. Client installs and clears on disconnect. net/Messages.register 35–46, C/SlopCombatClient.onInitializeClient 36–38. |
| action | net/ActionMessage 24–69 | entity, kind, step, length, way, x, z | Trackers play light, heavy, roll, weapon block (step as up flag) or perfect. Weapon perfect also goes to owner. Shows.register and block 25–63, C/pose/PlayerPoses.seen 238–279. |
| impact | net/ImpactMessage 17–68 | attacker, number, blow index, target, reaction, x, z, tilt, force | Swing number or graph action. Attacker and target trackers get reaction and world direction. Impacts.send 137–162, C/ClientImpacts.receive 149–174. |
| stamina | net/StaminaMessage 17–33 | stamina, max, heavyCost, holdTicks | Owner bar and input gate. C/StaminaBar.register 44–80, C/ClientSwings.tick 325–342. |
| stacks | net/StacksMessage 18–34 | weapon, stacks, most, ticks | Owner reward display. Swings.tellStacks 813–820, C/StackPips.register and holds 36–60. |
| stagger | net/StaggerMessage 20–54 | entity, optional bossBar UUID, filled, state | Boss viewers or nearby participants get changed views. GONE, FILLING, LOCKED, FULL. StaggerBars.view and send 379–443 round up on 182 steps. C/ClientStagger.register 82–96. Review §7 packet scale confirmed. |

**Verified.** move/net/RunMessage.of, write, read and run 129–298 send node age in ticks, elapsed time before
this node, early landing offset behind, hand length factors, flight fraction far and throw state. Here held means
the throw stayed in hand. The stand `at` contains feet XYZ and yaw and pitch in degrees. A lock freezes that stand
and adds separate current feet. The joined flag precedes optional entry turn, approach and ticks on wire. Pass
count byte 0 means undecided, 1 means ordinary step. Otherwise subtract one for the corner count. Body ID and
world XZ offsets follow. Invalid routes fall back to ordinary step after checking 2–8 corners and reach. See
move/Run.Passed 50–89. T/Prediction.sane 710–726 checks numeric bounds and finiteness. Reconstruction uses a
local plan, known node, upper way bound and supported steering.

**Verified.** Registry sync is separate. data/CombatData.register 40–42 and move/MoveData.register and plan 24–69
supply movesets, weapon mappings, dual entries, graphs and blade paths. Plans are cached by graph registry and
ID. ability/AbilityData.register 36–40 and ability/Ability.SENT 162–173 send sort, cooldown and optional move.
State definitions and effect lists stay server-side.

## Sword from press to confirmed action

**Verified.** R/moveset/sword.json 51–59 names light, heavy and Passing Cut. E/Weapon.of and whole 22–45 prefer a
pair and require all named attack plans. A missing plan allows legacy routing (review §4.1 confirmed). C/ClientSwings.weapon, held and
attackKey 244–270,285–300 check the channel, item use, guard, target and mining.
C/SlopCombatClient.onInitializeClient 39–54 registers the run clock before swing processing and connects MoveKeys
to OwnMove.

**Verified.** C/ClientSwings.tick and hold 302–354,372–404 settle keys at client tick end. E/Presses.tick 22–54
captures direction on PRESS and reuses it on RELEASE or HOLD. A short sword tap can send both PRESS and RELEASE
in one tick. A locally unaffordable heavy skips HOLD. Separate `hold` display starts after four ticks of
qualifying preparation. C/move/OwnMove.send, ability and reads 54–144 flush the carried item before sending.
Attack and ability share one incrementing number. A sword predicts light on release, heavy on HOLD. A weapon
without a heavy predicts light on PRESS.

**Verified.** T/Prediction.press, ability, weave and begin 161–289 link from a completed run or start from an
Ask. One attack may wait. A move ability can replace it. E/Wish.of, length and from 41–124 compute speed,
per-hand reach, mirror, footing, sprint, recent roll and perfect block on each side. move/Run.begin and steer
118–162 take the first matching entry with leap clearance and prefer lateral steering. C/mixin/StepMovementMixin
15–25 and T/Prediction.travel, look, tick and follow 355–391,415–461,477–537 predict steps, pass, leap, turn,
landing and continuation. They do not deal damage.

**Verified.** On the server T/Inbox.read and act 18–86 allow 40 attempts per 20-tick window. Stale numbers and
excess messages drop without a reply. Gaps pass. A fresh number is spent before validation. At execution the
server sets answered, checks steering, life, removal, spectator, sleep and restraint, then calls
E/PlayerMoves.input, press, counts, due, settle and go 189–289. A new PRESS clears an unsettled press. RELEASE
needs a press. HOLD may arrive early but must wait until press tick + configured hold ticks − 1. The stored press
supplies direction. Guard, use, gear, move availability, queued work, roll and stamina constrain acceptance or
dispatch.

**Verified.** E/PlayerMoves.begin, tick, Body.beat and begins 291–375,480–525 try a retained link before a fresh
Ask, retry waits and charge heavy on start up to available stamina. M/../SlopCombat.onInitialize 65–69 registers
this tick before E/Engine.tick and player impact processing. E/Course.press, tick and follow 87–100,142–208 take
one link, sweep to the boundary and process remaining time. T/Travel.since 90–97 catches up successor travel next
tick. move/Run.linked and landed 164–179 increment action on a link but preserve it on landing.
E/PlayerMoves.state 169–178 preserves the count on body change.

**Verified.** R/ability/passing_cut.json 1–5 is woven. E/Weaving.press, go, start and begun
75–142,153–176,206–240 check slot, cooldown, lock and grip. A move replaces queued offense and rechecks ability
membership at dispatch. A non-move ability can execute immediately. E/Weaving.ended and follows 297–325 and
E/PlayerMoves.Body.over 551–583 gate hand-back on normal finish. A stopped run drops retained combo state. See
E/Rules.handedBack 61–77.

### R01 · The tap that never reaches the server

**Derived · review §4.2 confirmed.** At speed 1.6, factor 20/(12.5 × 1.6) is 1. R/graph/sword.json 2–24 and
move/Timing.of and strike 24–62,84–86 give wrath contact 3.2–5, end 8. E/Rules.open and link 15–51 give 8 −
min(4, (8 − 5)/2) = 6.5. With move/Graph.KEEP and codec 38,562–563 the last eligible time is 18 inclusive. A
qualifying light goes to middle at max(8, link time), clip offset 8. Heavy has no such link.

**Derived.** The owner can get silence on impact. The first loss is C/MoveKeys.before 82–92 setting the gate and
AttackKey.press 54–80 choosing NOTHING. C/ClientSwings.attackKey 285–294 compares ticks + 1 against ticks + open
− ClientRuns.now(). With last completed age 5 the test is 6 < 6.5. No press reaches E/Presses.tick. At age 6 it
is 7 < 6.5, false. E/PlayerMoves.EARLY and counts 47–51,225–239 would tolerate age 5 if delivered and go 258–288
can wait. Extending server tolerance alone cannot recover that tap.

**Hypothesis · R01 proposed.** Combat policy owns retention. Shared runtime owns single consumption. Use a fresh
grounded sword each trial, no mining, fixed 1.6 speed, no roll. Tap once, then down and up within one input tick
at completed ages 4, 5, 6, 7, 18 and 19. Record both clocks, openAt, coming, outbound numbers, server execution
age, wanted, counted and next action. Separately call Rules.link at 6.49, 6.50, 6.51, 18 and 18.01. Expect no,
yes, yes, yes, no. Fractional probes are not keyboard samples. Check actual release age at expiry. In the trial
profile retain one impact tap through 8, consume it once or log supersession, and start fresh after expiry.

**Verified.** G/Line.tap 353–364 sends PRESS alone and directly predicts light. It cannot establish the stock sword key result.

## Ordering and correction

**Verified · review §4.7 ordering confirmed.** M/../mixin/MovePacketMixin 17–29 hooks server movement after
thread transfer. T/Walk.waits, before, delay and release 241–313 can queue movement even at zero lead. Graph
input waits only for a live run with nonzero lead and room below 64 entries. A burst or a fit against claimed
horizontal travel estimates lead up to six ticks (T/Walk 45–50,166–187,283–294). Due work drains in queue order
before a tick and with positive lead after the engine. When the run ends, release ignores due times. T/Sync.register 54–72
and T/Walk.tick 415–425 define these phases. net/Messages.register 47–70 dispatches block, roll, hold, legacy
attacks and hits directly. Ordered arrival gives no common execution order.

**Derived.** Even the graph acknowledgment `answered` can decrease. Queue input 11 with positive lead. Let measure reduce lead to zero
before its due tick. Deliver 12 while 11 still waits. T/Inbox.read checks came at receipt, but act 63–78 assigns
answered unconditionally. Execution can report 12 then 11. With constant positive lead and space both wait in
order. This is a constructed schedule.

**Verified · review §4.3 weapon refusal confirmed.** C/ClientBlocks.raise 61–92 refuses while C/ClientSwings.swinging 164–167 sees any move.
Blocks.raise 134–158 uses Swings.swinging 431–439 and E/PlayerMoves.moving 385–394 with one tick of tolerance
(Swings 74). A successful raise does not purge T/Walk.waiting. Shield use goes through M/../mixin/BlockingMixin
58–87. E/PlayerMoves.Body.able 450–453 checks combat eligibility and grip, unlike the start check in may 217–222.
Roll uses its own number. C/ClientRolls.start, step and answered 193–241, 262–277 predict velocity and stop it on
refusal. T/Prediction.roll and rollRefused 291–316 can restore a still-live canceled run. Rolls.begin 214–258
pays and lowers guard. E/PlayerMoves.roll 414–421 clears keys and combo memory. E/Rules.roll 79–93 can delay or
disallow the roll.

**Hypothesis · stale offense unproven.** The owner may see no guard, or an earlier attack after lowering guard.
First loss for an ordinary raise is the client gate. For deferred work it is T/Walk.Waiting 83–86 storing only
due time and a callback. A still-raised guard can reject a later press via may. Test a queued tap with guard held
versus raised then lowered before drain. Inject server requests separately from real keys. Record actual
acceptance, queue contents and action start. Repeat the 11/12 schedule and swap equipment. Combat policy owns
guard priority. Shared runtime owns ordering and invalidation.

**Verified · review §4.7 equipment confirmed.** E/PlayerMoves.Grip 84–104 stores slot and item types, offhand
only for a pair. Swings.holds and stillSwinging 578–598 do likewise. C/ClientSwings.tick 310–324 watches slot and
main item. E/PlayerMoves.Body.able and over 450–453,578–581 stop a changed grip and retain the old deadline.
H/PlayerStrikes.strikeUnmeasured 162–216 combines stored action data with refreshed equipment.

**Hypothesis · effect unproven.** A replacement in the same slot could finish with the earlier reach or pair
speed. Grip loses component identity first. Replace one stack before contact with the same item and different
reach or pair eligibility. Compare with a slot change and ordinary wear. Log both hands, Ask lengths, pair,
speed, contact and charged stack. Shared runtime should version effective combat properties. Combat policy should
preserve normal wear and cancel future incompatible work without reversing committed results.

### What confirmation actually corrects

**Verified · review §4.7 identity confirmed.** T/Prediction.Known, begin and told 53–70,275–289,540–587 retain 16
starts. Matching uses action and node. With no match, an answer covering the current unconfirmed input and the
same node can renumber the local run while preserving local plan, Ask and timing. agree 589–631 handles lock,
held throw, flight fraction and pass route in successive early-return cases. Ordinary first confirmation skips
place. It does not compare move ID, way, steered, speed, lengths, mirror or entry. Another accepted branch can
use adopt 634–651 to rebuild from the packet, backdated by rounded estimated delay. landsLater 583–587 can defer adoption
when the server has already landed.

**Verified.** T/Prediction.told, met and tick 681–708,443–448 match REFUSED by exact input for pending work or an
unconfirmed run. Other matching ends except DONE stop the run. DONE lets it finish locally. Hurt marks the current action.
An unconfirmed current run times out after 40 ticks. T/Inbox.act 63–78 sends last action + 1 on refusal.
Acceptance into a wait need not yield a later reply if retry fails (E/PlayerMoves.go and tick 258–288,361–374).
E/Weaving.start 169–176 explicitly refuses some deferred ability failures.

**Hypothesis · missed refusal unproven.** The owner might finish a predicted attack that the server never starts.
The first loss is an ignored retry result in E/PlayerMoves.tick 361–374. Queue a release behind a roll,
then invalidate only the server grip before dispatch. Compare with immediate refusal. Record the last answered
number and the tick the local pose stops. Shared runtime should return a terminal result for each queued intent.

**Verified.** T/Walk.go, hears, still, correct and agree 127–164,315–360, 387–412,427–451 strip position during
carried steps, can preserve rotation, test claims after travel and resend the last run to the owner. Six ticks after
the last carried step a constrained claim can move the server body via T/Stride.toward 189–198. T/Prediction.place, mend
and tick 653–678,393–426 compare history (60 samples, constants 38–50), discount previous fixes or estimate
travel since the sample. Only horizontal error up to four blocks is repaired here. Each correction attempts 30%,
bounded by 0.04–0.15 blocks and remaining distance. Collision can discard part. The correction never replays inputs.

**Derived · R10.** Two entries can target the same node with different steps (move/Graph.WayIn and problem
109–119,584–596). move/Run.step 240–249 uses pass, steering, entry or node step. With opposite 0.5-block lateral
endpoints and yaw zero on clear ground the same local edge can be one block apart in world space. A thin target
can meet only one. Way alone need not change the local clip. A different mirror, clock or plan can change the
pose itself. move/Run.drawn, pose, world and edge 294–307,321–368 and C/pose/MovePoses.drawing 502–545 show why.
Only server contact counts.

**Verified · counterexample to blanket failure.** R/graph/passing_cut.json 2–16 has one way, one node and no
steer map. move/Graph.Pass 172–207 defaults left. T/Pass.find and around 53–123 try the preferred side adjusted
for mirror, then the other, else ordinary step. E/Engine.tick and after 211–250 broadcast a changed pass.
T/Prediction.agree 618–628 can replace the live route and recompute position. move/Run.Passed.same 61–72 compares
body and corners within 0.01 block. A route change need not change the node.

**Hypothesis · R10 divergence unproven.** An owner could step left or swing with the wrong hand while damage
lands right. First loss is Known and the match above. Shared runtime should compare the accepted branch before
agreeing. Feed told a matching action and node with only way changed, then only mirror, then speed. Repeat with a
renumbered action. Compare step, sampled pose and world edge before any smoothing. Use a different node as the
adoption control.

## Observer and late tracking

**Verified.** C/move/MoveReceiver.run and end 20–69 drop absent bodies and older actions while a newer run
exists. Unknown plans clear the view. T/RunClock.start 12–48 uses local now − age for a fresh run or error over
three ticks. Otherwise the same move/action/node keeps its start. A node change within the action uses the before
delta. Joined or consecutive same-move actions use the last end. New nodes absorb 25% of the error, at most half
a tick. An end at or above the visible action clears it.

**Verified.** For another player C/move/ClientRuns.go, faced and set 69–96, 130–138,156–171 use the entity
position and limited turn, applying a quarter of residual yaw and pitch per tick. move/Seen.follow, moved, stand,
now and at 49–57,93–143,160–164,204–216 keep ten ticks of history, cut trails on jumps and sample at last tick −
1 + partial. move/Stand.toward 39–44 interpolates feet, wrapped yaw and pitch. C/pose/MovePoses.tick, drawing and
there 175–227, 502–574,585–600 use the local clip or a hands fallback and sample the grip in world space.
clip/Playing.tick and same 68–106 replace corrected runs.

**Derived · stock facing gap.** Passing Cut faces its target over file ticks 4.5–20, overlapping contact 6.6–9.2.
T/Travel.move, faces, mark and turned 44–63,114–162 and T/Prediction.turned 451–461 use a target center.
C/move/ClientRuns.go 88 calls the overload passing null. During facing this keeps the previous angles even with a
moving target. T/Sync.stood 106–125 skips periodic player updates. The early route packet need not contain the
later turn. A straight fallback has no such face turn.

**Hypothesis · visible error unproven.** A spectator may see a cut away from the hit. First loss is the missing
mark in go. Shared runtime owns accepted facing updates. Presentation owns interpolation. Compare owner, server
and observer yaw and world tip each tick round a stationary husk, then with no target. Repeat joining halfway
through the turn. Compare at equal node age.

**Verified.** Creatures use T/Onlooker.told, follow, place, tick and drawnYaw 62–128,141–193. They integrate
authored travel from reported feet, retain 70% of position and angle error per tick and snap position errors over
two blocks. Entry turn can lag attack yaw. C/move/ClientRuns.stand 98–110 writes the visible body. T/Sync.stood
106–125 resends for drift over 0.05 blocks or on even ticks around authored turns with steps.

**Verified.** T/Sync.comes and late 178–196 defer tracked active runs until after engine work, recheck footing
and run and send current age with joined false. Flight phase follows node, age and far. Shows.register 32–51
sends weapon guard immediately. C/pose/PlayerPoses.seen 238–255 drops an unknown player. Legacy swings, rolls and
holds broadcast on change (Swings 310–321, 332–349 and Rolls.begin 249–258). Neither tracking hook snapshots
those.

**Hypothesis · late guard unproven.** A newcomer may miss raised guard if the action arrives before the body. The
first risk is immediate dispatch, then the receiver discard. Compare tracking a held guard with an active leap.
Record body, action and run arrival order and first visible pose.
G/MoveNetGameTest.whoComesLateSeesTheRunningMove 416–458 asserts body before vault and age ≥2, without testing
guard. Shared runtime owns a post-spawn snapshot.

## Dedicated server and disputed contact

**Verified.** E/Engine.start, tick and after 124–164,211–250 need plans, actor and world. T/Travel.move and gone
44–87 and T/Stride.go 98–122 turn step deltas into collision-resolved footing. move/Run.pose and edge 329–368
sample the track at clip offset + mapped tick, scale local edge Z by hand, mirror X and use the stand or throw
lock. move/Stand.world 15–32 maps left, up and forward to blocks with pitch limited around shoulder height and
yaw. H/Sweep.find, pieces and first 34–74,135–166,182–206 test moving boxes and eye visibility for ordinary
blows. E/Course.sweep 273–320 sorts by time then victim and records blow/victim before callbacks. E/Engine.Active
72–103 resolves the entity, calls strike and publishes contact.

**Derived.** This suffices for server timing, movement, eligibility, edges, hit order and outcomes without client
classes, meshes, limb solving or camera. The compact path cannot establish final rendered grip or foot agreement.
Missing clip fallback in MovePoses.drawing above is a counterexample.

**Verified.** The four-tick rule in `docs/combat-engine.md` 128–131 covers graph contact. T/Past.delay 106–114
rounds connection latency in ms / 50 and clamps to 0–4. T/Walk.go 127–135 samples before travel. T/Past.look,
target, back and moves 24–36,64–104,116–151 keep six samples for up to 32 nearest eligible living creatures in an
eight-block inflated box. Rewind needs continuous visible history without large jumps. Players and Immovable
targets use current movement. Missing history falls back to prior/current boxes, collapsing jumps over four
blocks. H/WorldField.near and clear 23–60 first query current entities with four blocks of padding. No blanket
world rewind.

**Verified.** For creature attacks, H/WorldField excludes server players. H/Late.swept, judge, meets and strike
64–94,99–172 retain original sweeps for living players within 128 blocks. They retest against current player
motion when age reaches each player's current delay. They check presence, eligibility and blow/victim history.
E/Engine.tick, stop and finish 198–223, 253–282 judge pending work before active moves, drop it on explicit stop
or abnormal finish and allow it past normal completion.

**Derived.** At stable 160 ms, a creature sweep ending on tick 100 is due on 103. A defender clear throughout
102–103 can escape. Stop the attacker on 101 and that pending sweep disappears. A player attacking another player
gets neither delay path. G/LateGameTest.Chopper, begin, sameLuck and herFirstCut 35–64,98–116,182–253 exercise
the ID `slop_bosses:aveline/first` at 4.5 blocks with a husk and delays 0, 2, 4.
move/creature/CreatureMoves.start and Creature 31–94 supply the action counter, entry and callbacks. Actual boss
choice, damage and final rendering remain unproven.

### Legacy heavy control

**Verified.** C/ClientSwings.swing, hit and answered 436–484,490–559 predict pose and step, send attack after
slot sync, then hits even on a miss. Swings.attackUnmeasured 215–321 rejects graph weapons, checks type, timer,
gear, number and stamina and spends on start. Legacy heavy requests carry no duration proof. A rejected pending
heavy clears timer and pose. After dispatch only limited timing correction remains. Observers reconstruct from
current equipment and action length (C/pose/PlayerPoses.seen 256–278).

**Verified.** Swings constants 71–93, hitsUnmeasured, arrived, tick, strike, canHit, pingTicks and flooded
374–429,511–546,668–705,723–752,777–788 share a 60-message budget per 20 ticks across attack, hits and hold. One
hit report can match current or previous live swing. Ping is rounded up in 50 ms units, capped at five. Window is
±min(3 + ping, 5) ticks. Landing can start one tick early. Step fit has push exceptions. Up to 16 different enemy
bodies count. Shape uses box inflation of 0.75 plus up to three blocks of motion allowance. Visibility, border
and additional aim for incidental targets still apply.

**Hypothesis · review §4.1 ultra routing unproven here.** A legacy heavy can appear to miss while hitting. First
loss is the shape and candidate report at ClientSwings.hit, with added server tolerance. Compare a thin target
inside the shape and outside the filmed blade against graph shoulder (R/graph/sword_heavy.json 2–15, active 3.2–5
at speed 1.6). Log actual route, IDs, raw and inflated intersections and damage. Repeat without a report. Shared
runtime owns server sampling. Authored performance owns calibrated steel.

## Consequences and proposed contract

**Verified · review §4.7 combo and repeated contact confirmed.** E/Phrase constructor, begins and over 18–59
count the first light route. E/PlayerMoves.Body.begins and finish 488–548 exclude borrowed actions.
move/Graph.Blow and problem 293–319,597–616 give distinct blow IDs and damage shares. H/Strike.firstAttack,
wearLater, damage and unprotected 95–130,145–175,220–239 gate repeats, weight wear and enchantments, bypass hurt
protection and add authored stagger per damaging mob blow. H/PlayerStrikes.Met, Impact and tick 101–114,313–328
merge reactions per victim/action/tick. They do not merge the underlying damage.

**Verified · review §4.7 multipart entity keys confirmed.** Contact uses entity ID.
M/../mixin/PlayerMixin.slop_combat$onlyOnceASwing 27–35 calls firstAttack. H/PlayerStrikes.body 292–294 maps
dragon parts to parent. E/PlayerMoves.Body.strike 460–477 does likewise for combos. E/Weaving.struck 283–287
passes the original victim to ability/Deeds.hit and apply 56–67,81–95, which needs a living target for victim
effects. Custom boss forwarding and duplicate payout are unproven.

**Hypothesis · review §4.7 reward changes proposed.** A short alternate finish may miss a reward when Phrase
reduces completion to count. Compare a two-click alternate finish with the normal three. Multiple small hits
could grant too much stagger because damage share does not scale that field. Compare one full blow with two
halves at unchanged stagger. A part may lose effects or split feedback when raw victim and damaged owner differ.
Sweep parent and part together versus parent alone. Log owner, part, wear, health, stagger, procs, stacks and
cues. Shared runtime should resolve owner before deduplication and preserve part. Combat policy owns finish
criteria and per-action budgets.

**Verified.** C/ClientImpacts.met and receive 96–112,149–174 and effect/Meetings.hurt, impact, unanswered, wait
and holds 19–27,78–142,180–194 associate contacts with impact by attacker, number, victim and blow order.
Unmatched contacts get a fallback. Late matches can suppress sparks. Owner hold is limited by action and blow.
The visual wait caps at 2.5 ticks.

**Hypothesis · review §5.7 proposed.** A repeated impact could replay a reaction because receive appends it even
when sparks are suppressed. Inject one contact then the same impact twice versus once. Count reactions separately
from sparks. Presentation should consume unique server events once.

**Hypothesis · review §5.7 proposed, shared runtime.** Version JoinCheck with any wire change. Assign one actor lifetime, ordered input
number and server equipment revision across attack, ability, guard, roll and swaps. Stamp receipt before
deferral. Track contiguous dispositions plus explicit skips. Reject stale callbacks by generation at dispatch.
Keep movement sampling bounded. Compare a compact key for graph revision, entry, way, steering, node occurrence,
clip offset, speed mapping, mirror, hand lengths, pass and lock. Send server start, phase, pause, accepted root
and facing, flight, guard and support anchors on tracking and correction. Delta updates need a known base. On
mismatch restore confirmed simulation immediately and replay only legal outstanding inputs once from bounded
history. On overflow request a fresh snapshot. Never replay payments. Presentation smooths free joints only and
rebuilds active steel immediately. Key cues by actor lifetime, generation, blow, owner, event type and
occurrence.

**Hypothesis · combat policy.** At server acceptance forced invalidation wins, then guard before unresolved
offense at equal time. End voluntary travel, pending hits, hold release and hand-back together. Keep paid costs,
resolved hits and outside impulses. Reject a late attempt to undo committed damage.

**Verified.** G/Line.hears 554–578 drives a predictor and records correction size.

**Hypothesis · R10 proposed dedicated replay.** Use G/PassGameTest.theSwordsPassingCutIsTheSameAtBothEnds 264–285
with the left wall from aWallOnTheLeftSendsItRight 348–358 visible initially only to the server. First let the
pass finish. On a fresh trial repeat the forced route. Then delay a follow-up with two ticks of Walk lead, accept guard before drain in the trial policy,
release guard and drain. Repeat with a same-item profile swap. Require the right route, matching world edges at
equal phase, no revived offense and one payment and cue per earned event. Include a tracker joining mid-pass and
one joining during guard. Run at 0, 80 and 160 ms round trips with a fixed two-tick burst, then 15 TPS. Log
input, receipt, due, execution, acknowledgment, rejection reason, generation, profile, branch, requested and
actual feet, yaw, grip, tip, victim, cost and cue on one timeline. Measure peak correction and ticks to
agreement. Use a second real client for remote pose evidence.
