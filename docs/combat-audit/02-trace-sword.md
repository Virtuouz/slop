# 2. Player sword combo, from attack key to observer

Source commit `fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099` · Part of #772

**Derived.** Keep the same primary cut. A lowered shield already selects the solo graph. The first lost
return can happen before a packet exists. The first disagreement about guard can happen before the server
even sees a weapon block request. See A, B and F below.

**Evidence key.** V = verified in source or data. D = derived from those rules. R = ran offline. H =
hypothesis, including proposed experiments and fix assignments. Each label covers the paragraph or table
that follows. Review verdicts refer to the supplied Slop Combat Review. “Confirmed” describes the cited
mechanism unless stated otherwise. No live or rendered evidence.

**Path key.** Append `.java` to Java file names before the line range. The symbol follows the file. All
short paths below expand from the repository root.

- `J` = `mods/combat/src/main/java/io/github/virtuouz/slop/combat`
- `I` = `J/impl`, `M` = `I/move`, `E` = `M/engine`, `T` = `M/travel`, `HIT` = `M/hit`
- `C` = `mods/combat/src/client/java/io/github/virtuouz/slop/combat/client`, `P` = `C/pose`
- `DTA` = `mods/combat/src/main/resources/data/slop_combat/slop_combat`
- `ART` = `mods/combat/art`
- `GT` = `mods/combat/src/gametest/java/io/github/virtuouz/slop/combat/test`
- `S` = `DTA/graph/sword.json`, `PM` = `E/PlayerMoves.java`, `MP` = `P/MovePoses.java`

## A. Control and selection

H · Control setup. Use a standing survival player, normal scale, right main arm, iron sword, speed 1.6,
interaction range 3, no overrides, no bonuses and open ground. Repeat with a BLOCK-use shield in the
offhand. Hold aim level. Assume matching packs and nominal 20 ticks/s.

V · Reference speed from `testbed/film/combat.json` sword 3–8.

V · Review §4.1 confirmed. `J/api/Movesets` of 26–36 tries the stack override first. `I/data/CombatData`
choose 152–165 and `I/data/Assignments` ORDER/choose/match 18–60 prefer item or tag matches over attribute
guesses. `DTA/weapon/swords.json` items 1–5 binds #minecraft:swords at priority −10.
`DTA/moveset/sword.json` two_handed, move_speed, block, moves and ability 1–4,51–60 select a one-handed
weapon, 0.6 movement, sword light, sword_heavy heavy and passing_cut.

V · `E/Weapon` of/whole/move 22–45 prefers a pair. `I/dual/Dual` of 99–115 rejects both an empty offhand
and any offhand with a use animation other than NONE. `I/Blocks` isShield 219–221 identifies BLOCK.
Neither control uses a pair. `GT/SwordGameTest` everySwordHasTheComboAndAPairStillSwings 267–299 expects a
real iron sword to get both graphs and two swords to use swings. This is an assertion.

V · `M/MoveData` register/plan 24–69 syncs graphs and paths and caches plans by registry. `M/Plan` of
20–57 checks path presence, duration through rest and blow tracks. Both declared plans must exist. If
either fails, `C/ClientSwings` held/tick/swing/hit 261–270,334–352,436–515 can still use the moveset's old
attacks and send AttackMessage then HitsMessage. The first old arc is 3 blocks, 100° and ×0.95
(`DTA/moveset/sword.json` light 4–15). `I/Swings` attackUnmeasured 215–242 refuses that attack when the
graph weapon exists. A missing client clip alone follows G instead.

## B. A tap, a hold and a lost return

V · Client game thread. `C/SlopCombatClient` onInitializeClient 39–55 registers ClientRuns before swings
and rolls, and binds MoveKeys to OwnMove.send. `C/ClientSwings` register/weapon/attackKey
169–178,244–259,285–300 handles the pre-attack callback. Spectator, busy hands, item use, weapon guard and
redirectable projectiles can bypass it. `C/ClientBlocks` register 34–45 consumes attack while up.
`I/VanillaAttacks` atOnce/refused 19–45 rejects ordinary vanilla entity attacks for moveset users via
`J/mixin/ServerGamePacketListenerMixin` weaponsAttackThroughTheEngine 15–30.

V · Review §4.8 confirmed. On a block pick, ClientSwings.mines still passes the first legacy light shape
to `I/Targets` reaching/enemy/mines/in 31–34,72–95,124–142. Mining is allowed when that shape contains no
visible qualifying enemy. `I/AttackKey` press 54–80 can even change a pending hold to MINE and return
false. A block under the cursor can therefore divert sword input before graph selection.

V · `I/AttackKey` press/tick/steering 54–80,96–125 records a heavy-capable click with heldSince = now − 1.
Release requests LIGHT. Holding through the threshold requests HEAVY. `I/CombatConfig` DEFAULT/holdTicks
44–52,129–131 and `I/Staminas` sync 70–80 supply 0.3 s and cost 20. D · That is six polls including the
press. V · `C/ClientSwings` keys/tick 219–221,302–352 samples forward and left and calls `C/MoveKeys` tick
96–98. `E/Presses` tick 22–55 freezes steering, sends PRESS once, then RELEASE or funded HOLD and clears
the key. A short tap can send both at client tick end.

V · `C/move/OwnMove` send/reads/show 54–70,122–144,285–299 syncs the carried slot, numbers each message
and predicts sword light on RELEASE or heavy on HOLD. `M/net/InputMessage` record/CODEC 16–51 carries
number, kind, direction code and ability slot, no target, timestamp or pose. The separate heavy tell after
four ticks uses `C/ClientSwings` hold/seen 372–404,419–434, `I/net/HoldMessage` AFTER 17–19 and `I/Swings`
hold 332–350. It can show preparation without starting a cut.

V · Review §4.2 confirmed, with a one-tick offset. `C/MoveKeys` before 82–92 sets openAt = ticks +
Rules.open(run) − ClientRuns.now(). ClientSwings.attackKey 285–294 tests **ticks + 1**. AttackKey.press
54–80 assigns NOTHING if early. For a fresh click this creates neither heldSince nor wanted. Keeping that
same button down does not make it a new click. `C/move/ClientRuns` register 46–55 advances the clock
before the end-tick input decision. `T/Prediction` press 161–186 tests open again.

D · Failed version. At predicted wrath age 5 on callback entry, the comparison is 6 < 6.5. Release
produces no second PRESS, no rejection and no remote middle. At age 6 the comparison is 7 ≥ 6.5. A new tap
can reach the server. A synthetic server PRESS at age 5 can also count. These are different experiments.
An integer client poll cannot directly sample 6.49 and 6.51 on an integer start.

## C. The server chooses and runs the phrase

V · Server game thread. `T/Sync` register 54–67 receives move input. `T/Inbox` read/act 39–87 checks
increasing numbers, 40 messages per 20-tick period, direction 0–8 and actor eligibility. Number/rate
failures return early. A failed act sends REFUSED with the answered number. `J/mixin/MovePacketMixin`
steps 17–29 and `T/Walk` waits/before/release/tick 215–232,242–313,415–425 can defer moves with movement
packets when lead is positive. Lead is capped at six ticks (Walk 45–50,167–181). Roll and block go
straight to separate handlers in `I/net/Messages` register 47–70.

V · PM State/register/input/press/counts 46–167,180–244 owns one press per UUID. Checks include canFight,
enabled item, no use or weapon block, no counted or wanted follow-up or queued ability and the roll
deadline. For a matching live weapon, now + 3 + epsilon must reach opening. RELEASE settles light. HOLD
waits until press tick + holdTicks − 1. PM settle/go/tick 246–289,346–375 checks grip, move and heavy
funds, retries wanted until open or free and transfers it to Course. `J/SlopCombat` onInitialize 53–69
registers PlayerMoves before Engine before PlayerStrikes at tick end (PM register 148–150, Engine.register
50–56, `HIT/PlayerStrikes` register 119–128). An input callback can also begin an action immediately.

V · PM begin/ask 291–344 tries retained links before a fresh entry, refreshes equipment and leaves legacy
swings. `E/Wish` of/from 41–75,96–124 builds Ask with move, speed, both length factors, mirror flag,
direction and contexts. Ground includes collision within 0.6 below. Sprint needs that ground test. Air
excludes fluids, climbing and flight. Recent roll and perfect block have 10 and 15 ticks respectively.
`M/Run` begin/linked 118–166 tries ways in order. S ways 2–4 always chooses wrath. Linking reuses plan and
Ask, increments action, sets way −1 and considers new steering. S nodes 6–35 have no directional variants.

V · `E/Engine` Active/start/tick 42–89,124–165,211–250 owns one Course per active UUID. Start captures
Stand, tells clients and emits NODE. PM Body.begins 481–525 records Doing by action, applies slow, spends
only for heavy and emits SWING. `M/Timing` of/strike/pieces 24–62,84–114 maps file to simulation ticks
with factor 20/(12.5 × speed). A slowed 1.8-tick strike caps at 3. Other intervals absorb the difference.
`M/Run` tick/time/end 253–265 converts in both directions. D · A linked node keeps the original speed even
if attributes changed.

D · Review §4.2 timing confirmed. Local times below are relative to each node. At 20 TPS each tick lasts
50 ms. Speed 1.6 gives scale 1. Active spans exclude their end. Open = end − min(4, (end − last active
end)/2). Sources are S nodes 6–35, `DTA/graph/sword_heavy.json` shoulder 2–14,
`DTA/graph/passing_cut.json` pass 2–15, `E/Rules` open/link 14–51 and `M/Graph` KEEP 38,562–563.

| Node | Clip start | Active | Open | End | Forward blocks requested | Damage factor | Light successor |
| --- | ---: | --- | ---: | ---: | ---: | ---: | --- |
| wrath | 0 | 3.2–5 | 6.5 | 8 | 0.7 | 0.75 | middle |
| middle | 8 | 3.2–5 | 9 | 13 | 0.6 | 0.95 | high |
| high | 21 | 7.2–9 | 15 | 19 | 0.9 | 1.5 | wrath |
| shoulder | 60 | 3.2–5 | 14.75 | 18.75 | 0.9 | 1.7 | none |
| pass | 0 in passing_cut | 6.6–9.2 | 18 | 22 | 3.2 before routing | 3.5 | none |

D · Successful version. Set zero at accepted RELEASE. Settle two more taps at server ticks 7 and 18. Wrath
sweeps [3.2,4) then [4,5). At 8, middle enters clip tick 8. Its active span is [11.2,13). High enters at
21 and strikes [28.2,30). Finish at 40 (2 s). No hit condition gates these links. The first pre-end
opening lasts 75 ms. A late light at 12 can still enter middle at clip tick 8. After 18 wrath expires.
Heavy has no light-to-heavy link. An unspent request can instead start fresh on DONE (PM over 550–583).
`GT/SwordGameTest` hammeringTheKeyPlaysThePhraseInItsRhythm 302–334 asserts starts 0/8/21/40 under
repeated input.

V · `E/Course` press/tick/follow 87–95,142–208 stores one counted press. It clips the interval at roll or
end, emits beats, sweeps, then follows. It clears spent IDs on link. The loop spends leftover time on the
new node with the same Footing. Engine.tick moves **once** before that loop. `T/Travel` wanted/gone/since
73–101 measures from run start when newer than tick − 2.

D · At speed 2, wrath ends at 6.4. Given an accepted link at 6, tick 7 can process 0.6 real ticks of
middle (0.75 file ticks). That tick's move was still wrath's. Tick 8 requests middle displacement from 6.4
through 8. The step catches up on the next movement call. This differs from retrying a step denied by
terrain.

## D. From intended step to a particular touch

V · `M/Run` step/stepped/drawn/place 241–251,271–319 interpolates cumulative local block offsets.
`T/Travel` move/gone/turned 44–101,144–179 rotates differences by prior yaw, then clamps requested yaw and
pitch separately using the previous tick's file time. S turn 10,21,32 allows 20° per simulation tick in
[0,3) or [0,7) for high. Outside it the action keeps facing. The camera can look elsewhere.

V · `T/Walk` go/carries/hears/agree 127–164,197–202,315–345,427–451 records history, yields carry on
recent hurt or pending teleport and checks client position claims. `T/Stride`
carries/go/keep/stop/slowness 61–80,98–122,133–178,252–266 trims flat step ends, removes sprint and swing
multipliers from its slowdown calculation, applies fall, spacing and ledge limits, then calls move(SELF).
It records a cut from actual displacement. `T/Distance` of/reach 24–60 uses middle's explicit 0.9 spacing
or 70% of sampled forward reach by default. No denied delta enters the next curve difference. Walk can
still reconcile a later client position separately.

V · `C/mixin/StepMovementMixin` move 14–25 cancels local travel when `C/move/OwnMove` travel 206–216
succeeds. `T/Prediction` carries/travel/mend/tick 343–375,393–445 uses Stride for the next tick, separates
walking, carried motion and collision-limited correction, and keeps vertical velocity. Server contact uses
actual endpoints. `M/Footing` at 9–13 and `M/Stand` toward 39–44 interpolate feet, wrapped yaw and pitch
across the tick.

V · S edges/blows 4,13,24,35 defines a radius 0.05 polyline at local weapon Z = 0.2, 0.55, 0.9. `M/Track`
Pose.point/at 68–73,142–151 interpolates grip and spherical rotation. `M/Run` pose/world/edge 330–368
samples clip offset plus file time, scales edge Z, transforms by the grip and reflects X for left main.
`M/Stand` world 23–32 pitches about shoulder height 1.23, rotates by yaw and adds feet. At yaw zero +X is
left, +Y up, +Z forward. Tilt caps are 45° for wrath/middle and 40° for high (`M/Graph` SHOULDERS/Node
41,439–441,559 and S 30).

V · `HIT/WorldField` near/clear 23–65 queries the swept box inflated by four. `HIT/PlayerStrikes`
aims/looksAt 134–146 accepts sweep targets or directly aimed attackables within the border. `I/Targets`
attackable/sweptUp 37–64 filters allies and pets on the sweep branch. `T/Past` target/back/delay/look
24–36,64–149 can rewind movable non-player living targets by round(latency ms/50), capped at four ticks,
with continuous visible history for up to 32 nearby creatures. Otherwise it uses previous-to-current
motion, suppressing jumps over four blocks. `M/Target` at/shift 13–21 translates the box by its center
shift.

V · Review §4.5 confirmed. `HIT/Sweep` find/pieces/first/closest 24–75,135–165, 182–229,239–264 splits at
timing and path keys. It advances by clearance divided by a relative speed bound and accepts within radius
plus 1/64 block. For the sword, the first touch needs a clear eye-to-nearest-box-point collider ray,
ignoring fluid. The grip checks in stopped/free 78–119 concern throws. No accepted touch means no strike.
`E/Course` sweep 255–321 sorts by time then victim ID within the course, limits distinct victims to 16 and
spends blow ID/victim ID **before** damage. A blocked attempt cannot retry that victim on the next slice.

## E. What a touch pays for

V · `E/Engine` Active.strike/victim 83–103 resolves the entity or part. PM Body.strike 460–478 calls
`HIT/PlayerStrikes` strikeUnmeasured 162–229. It checks hand and target, refreshes equipment, sets full
attack strength and calls player.attack inside HitShare and OneBlow(action, blow). `J/mixin/PlayerMixin`
onlyOnceASwing/damageOfTheAttack/noSweep 27–55,95–100 suppresses duplicate attacks and vanilla sword
splash. `HIT/Strike` damage/unprotected 145–179,224–239 scales incoming damage by blow × combo × pair,
temporarily clears hurt immunity and delegates hurt. Armor and defense stay in that call. Only positive
health plus absorption loss on successful living hurt records HIT and impact.

V · Review §§4.7,7 confirmed for the sword. `M/Graph` Blow 303–345 defaults stagger to zero and interrupts
to false. Light cuts inherit both. Shoulder adds 15 on damaging a mob. Explicit interrupt needs interrupts
and StaggerBars.interrupt before Engine.stop. `HIT/Cut` aim 26–64 estimates direction near contact over
±0.25 tick using authored step offsets. `I/Impacts` power/reaction/force 69–104 selects none for excluded
bodies, otherwise flinch, lift, stagger, duck or throw by force and tilt. A recoil called STAGGER does not
award bar points. `J/mixin/FootingMixin` keepFooting 14–26 and Strike.push 193–204 can convert lift to
slide via Impacts.grounded 125–129.

V · Graph.Blow.share 318–320 returns damage. `HIT/Worth` atOnce/add/of 14–33 caps each contribution at
one. Strike.firstAttack/once/enchants/wearLater 100–130 and PlayerStrikes.State/tick/wear 64–114,313–345
accumulate wear per side once per blow, flush at active end or action change and give enchant credit per
victim UUID, primed for the first hit. PlayerMixin 58–76,103–141 and `J/mixin/StrikePushMixin` push 14–32
route wear, effects, exhaustion and knockback. HIT and explicit stagger are per damaging victim. Impacts
merge per victim/action within a tick. Impacts.send 137–156 sends reaction, direction and force to the
attacker and victim trackers.

D · From empty wear credit, three successful cuts give 0.75 + 0.95 + 1 = 2.7, two wear calls with 0.7
left. A second victim adds no wear. A miss adds none. `GT/SwordGameTest`
hammeringTheKeyPlaysThePhraseInItsRhythm 325–342 expects two wear, zero light stagger and unchanged
stamina. `E/Phrase` constructor/begins/over 18–60 counts the first light route until repeat. PM
begins/finish 488–547 and `I/Combos` hits/over 44–60 need three consecutive qualifying hits for full
COMBO. A whiff breaks reward even though the next link works. No fullCombo field ships in
`DTA/moveset/sword.json` 1–60. Review §4.7 branch reward abuse remains unproven.

V · Review §4.7 multipart forwarding confirmed. Double damage remains unproven. PlayerStrikes.body 292–294
folds dragon parts into the parent.
`mods/bosses/src/main/java/io/github/virtuouz/slop/bosses/entity/BossPart.java` skipAttackInteraction
94–107 re-enters player.attack on the boss. PlayerMixin's firstAttack gate then records the boss ID too.
PM 471–475 normalizes only dragon parts for Combos.hits. `E/Weaving` struck 283–287 passes the original
victim to `I/ability/Deeds` apply 81–93, which requires a living target for victim effects.

## F. Interruptions and the two guards

V · Review §4.4 confirmed. `C/mixin/RollInputMixin` noSteering 20–31 clears jump during roll or carried
movement. Ordinary airtime sets walk target 1 in MP tick 196–227. PM Body.able 450–453 tests fight
eligibility and grip, not ground. `M/Graph` Input/From/If 46–78 distinguishes entry contexts from the sole
link condition HURT. An ordinary jump automatically ending every cut is unproven.

D · Interrupted version. Roll at middle age 1 (phrase tick 9). Its first blow is 2.2 ticks away. `E/Rules`
roll 80–93 permits immediate exit. At age 2 only 1.2 ticks remain before contact, so the roll waits
through age 5. `C/MoveKeys` mayRoll/rollWaits 64–74 and `C/ClientRolls` tick/start 151–224 retain the
click and send number and world XZ direction when allowed. With no steering it rolls backward.
`T/Prediction` roll/rollRefused 292–316 can restore an unexpired run if refused (ClientRolls.answered
262–276).

V · `I/Rolls` rollUnmeasured/moveOver/begin 167–258 validates number, vector, footing, rest and
commitment. If early it stores Waiting and schedules the cut-off. On begin it spends stamina, cancels
swings, lowers guard and broadcasts ROLL. PM roll/over 415–422,550–583 clears keys and retained combo.
Course.tick 142–166 sweeps up to rollAt before ROLLED. Engine.finish 253–268 sends End. D · The immediate
case preserves wrath damage but loses middle contact and high. A delayed roll can keep middle damage.

D · Base roll costs 25, travels up to the nominal 3.5 blocks over eight ticks and protects at elapsed 0
through 6 inclusive (`I/RollConfig` DEFAULT/ticks 16,42–52, Rolls.protects/of 132–151, `I/RollCurve`
protects 35–37). `C/ClientRolls` step 226–241 writes velocity. `P/PlayerPoses` seen/roll 238–255,623–634
starts the observer's tuck and `P/ThirdPerson` tumble 507–525 rotates the model. PM go 284–288 waits until
roll end. A tap can queue near the end (ClientSwings.roll 208–217 and AttackKey.busy 133–135). A new
post-roll tap starts wrath. The old return is gone.

V · Review §4.3 confirmed for weapon guard. `C/mixin/MinecraftMixin` block 13–24 tries guard at
startUseItem tail. `C/ClientBlocks` raise 61–92 refuses a live cut (`C/ClientSwings` swinging 164–167).
`I/Blocks` raise 134–158 checks `I/Swings` swinging 74,432–438. PM moving 386–394 allows server slack of
one tick for an unqueued ordinary finish. `GT/SwordGameTest` aGuardAndACutExcludeEachOther 665–673 expects
mutual refusal. A shield takes the item-use route. `C/mixin/MultiPlayerGameModeMixin` noShieldInARoll
16–22 gates rolls. `J/mixin/BlockingMixin` block/noShieldDelay/shieldUp 25–89 sets server delay to zero,
excludes rolls and records raises. PM may 217–222 excludes item use on start. Body.able and `I/Swings`
canFight 570–576 omit that check.

V · `I/Blocks` hit/shieldHit/weaponHit/stops/first/perfect 276–385,402–435 uses the vanilla shield
decision or the sword's frontal 120° and base 60% reduction. Weapon leak and stamina cost reflect gear.
Failure to pay breaks guard. Shield cost takes at most remaining stamina. Perfect stops bypass these
costs, signal PERFECT_BLOCK, play feedback and add 15 against a mob source. `I/BlockSettings` DEFAULT
21–36 and `I/BlockRules` fresh/perfect 9–21 give inclusive ages through 5 weapon or 7 shield ticks after a
fresh raise, rearm 10. PM register 151–155 remembers both. `I/Shows` register 33–51 sends PERFECT only for
weapon guard. PlayerPoses.seen 243–246 feeds `C/move/OwnMove` perfectBlock 170–174. S has no special
counter entry. H · Automatic retaliation or replacing a quick cut with a shove is proposed.

V · Review §4.2 woven return confirmed. `C/ability/AbilitySigns` register 42–54, OwnMove.ability 80–108
and `I/ability/AbilityData` slots/slot 117–153 select slot 1 by default. `DTA/ability/passing_cut.json`
1–5 is woven. `E/Weaving` press/start/begun 75–118,153–239 removes counted offense and checks grip, slots
and cooldown again. A queued pass starts at the old end. Engine.tick 225–234 resolves Pass before travel.
`T/Pass` find 43–83 tries both sides of a narrow foe. `T/Travel` turned 144–163 then permits target-facing
during the face window. Weaving.begins/ended/follows 266–273,297–325 and Deeds.begin 34–46 spend cooldown
on entry (8 s × 20 via `I/ability/Ability` cooldownTicks 187–188 and `I/ability/Cooldowns` spend 121–137).
Only DONE runs end effects. PM over 550–583 can link from the saved node retimed to ability end by
Rules.handedBack 61–76. ROLLED discards that return.

## G. What reaches the second player

V · `T/Sync` changed/stood/met/over/tell/late 88–195 sends owner and trackers a RunMessage on start and
changes, contact with relative time, world point and hurt flag, then EndMessage with reason. Player
footing updates the cache without periodic mob broadcasts. Start tracking queues a current run snapshot if
still active after moves. `M/net/RunMessage` record/of/run 40–62,129–185 carries entity, answered input,
action, graph, node, way, steering, age, timing inputs, lengths, mirror, Stand, entry and pass/throw
state. Receivers reconstruct from synced plans. No rig is sent.

V · Review §4.7 prediction and ordering mechanisms confirmed. `C/move/MoveReceiver` run/end/met 20–76
separates owner from observer. `T/Prediction` told/agree/adopt/place 540–705 matches action and node or
rebinds an answered prediction by node. It corrects pass route, lock, held and reach fraction specially.
Different actions can be adopted with delay estimate and horizontal correction. REFUSED clears matching
pending or unconfirmed work. Other matching non-DONE ends stop prediction. Hurt can set the predicted hit
bit (met 704–707). Prediction.goOn/follow 477–537 advances links locally. It never sends a damage decision
through InputMessage.

V · Remote **players** bypass Onlooker. MoveReceiver.run rejects older actions. `T/RunClock` start 14–47
uses local now minus age on first sight or drift over three ticks. For a consecutive known move it uses
prior end plus a quarter of error, capped at ±0.5 tick. `C/move/ClientRuns` go/faced/set/end
69–110,131–178 follows the remote entity's position and limited facing, decaying facing error by 0.75.
`M/Seen` moved/stand/at 93–143,206–217 interpolates history. End removes Seen. `C/ClientImpacts`
met/receive 96–112,149–176 schedules hurt feedback. Only the local attacker requests contact hold there.
`C/effect/MoveTrails` world 198–225 samples Seen separately. MP time/contact 282–309 delays picture time
only.

V · Source art. `ART/clips/sword.py` STEPS/FEET/pose/own 13–18,111–116,170–194, 211–244 compensates feet
against planned travel and deletes blade_l. `ART/bake.py` body/files_axes/bake 239–298 samples four times
per tick, converts model Y-down/Z-back to file Y-up/Z-forward and writes seconds for body and own.
`I/clip/Gltf` TICKS/keys 27,130–158 restores ticks. `I/clip/ClipCompiler` compile/blade/track/files
44–149,240–271 reads `ART/clips/slop_combat/sword.gltf`, derives fist from hips, chest, arm and elbow,
flips blade −Z to +Z and thins keys. Outputs are `DTA/path/sword.json` tracks.main 1–309 and
`mods/combat/src/main/resources/assets/slop_combat/slop_combat/clip/sword.clip`. Review §4.6 full-body
pipeline confirmed. By comparison `mods/bosses/art/scripts/aveline_fight/` actor.mjs actor/solve 60–110,
bake.mjs baked 81–103 and check.mjs grip loop 25–47 solve room targets, export step and grips together and
check the baked hand and scythe.

V · Client render thread. MP tick/time 175–227,282–285 feeds `I/clip/Playing` tick/find/joined/into
13–24,68–95,162–202,216–261. Sample at now − 1 + partial minus hold. D · Fresh wrath blends in over 2.7
ticks (3.2 − 0.5). V · Adjacent same-clip samples can continue without a new offset. Without a link, S
rest 9,20,31 uses clip 40–46. Broken playback fades over four ticks. Busy only forces a break once the run
is absent.

V · `C/mixin/PlayerRendererMixin` tumble/placed 18–47 and `P/Bodies` turn 300–305 lead to MP
TURN/turn/faced 65,337–394 with three-tick yaw smoothing. `C/mixin/PlayerModelMixin` pose/hand 55–74 and
`P/ThirdPerson` pose/layers 70–113,167–174 layer the move over the base and copy skin parts.
`C/mixin/ModelPartMixin` copy/draw 17–54 carries bends to copying parts including armor. `I/clip/Drawing`
place/body/onPath 20–95 maps blocks to model units at 0.9375/16 and mirrors. MP pose/drawing/there
419–490, 502–602 mixes walking feet, tilt, crouch and riding. Normal-scale world playback rebuilds hands
from Seen grip and two axes. `I/pose/Stance` mended/solve 157–181, 373–414 adjusts both hands, pelvis and
feet, turning chest then shifting hips to reach. Missing clips warn and use base body plus path hands
(`P/Clips` get/prepare 41–74).

V · `C/mixin/ItemInHandLayerMixin` blade 49–73 → ThirdPerson.holdItem 532–558 → MP holdItem 619–645 aligns
`P/ItemGrip` of/turn 61–99 to the fist and blade axes. No off track means the shield uses the usual item
transform on the posed arm. First person goes through `C/mixin/ItemInHandRendererMixin` pose 28–70,
`P/FirstPerson` weapons 90–108 and `P/OwnMoves` render 50–98. It can draw separate eye-space hands,
declining item use and a nonempty untracked offhand.

## H. What would separate the causes

R/D · Review §4.5 forward coordinates confirmed by an inline Python 3 calculation. Sample each active span
every 0.001 file tick including endpoints. Use Track.at and max(grip.z + localZ × length × (1 − 2(qx² +
qy²))) over S blade points. `E/Wish` of/length 58–94 removes creative range and divides extra reach by max
tip. With +0.18 the factor becomes 1.2. `DTA/path/sword.json` main 16–24,48–56,114–122, 238–246 gives
wrath 1.469 → 1.643, middle 1.226 → 1.394, high 1.565 → 1.739, shoulder 1.550 → 1.724 blocks. Zero pitch,
no travel, radius or victim.

V · A source of variation is
`mods/weapons/src/main/java/io/github/virtuouz/slop/weapons/impl/Weapons.java` loadout/modifiers
392–417,543–568 and `mods/weapons/src/main/resources/data/slop_weapons/slop_weapons/found_base/boss.json`
reach 4.

V · Review §4.4 confirmed.
`mods/armor/src/main/resources/data/slop_armor/slop_armor/trim_pattern/aveline.json` rule 3 and
`mods/armor/src/main/java/io/github/virtuouz/slop/armor/impl/trim/StepIn.java` register 41–57 offer a
post-roll stride. `core/src/main/java/io/github/virtuouz/slop/core/impl/combat/RollDashes.java`
register/swing/tick 60–71,88–121,188–200 can set velocity independently of Walk.

V · Review §4.7 equipment check confirmed. PM Grip.of/holds 85–103 stores selected slot and main item. It
only stores off item for pairs. PM Body.over 578–581 locks a stopped swap through the old end.
`C/ClientSwings` tick 310–324 stops prediction on slot or item change.

H · All fixes and experiments below are **proposed**. Visible failures remain **unproven**. Letters point
to verified mechanisms above. Use a dedicated server and two clients. Log callback age, input number,
receipt and execution ticks, action, node, clip time, requested and accepted feet, facing, edge, victim
and damage. Record the observer with effects off. Change one variable per repeat.

| Symptom | First loss and counterexample | Smallest discriminating experiment | Fix owner |
| --- | --- | --- | --- |
| Old arc replaces cut | A, whole drops light too if heavy plan fails. Missing picture alone leaves graph contact intact. | In a test pack point heavy at a missing path, then restore and omit only the client clip. Log move_input vs AttackMessage and pose source. | Shared runtime for load diagnostics |
| Silent return | B, AttackKey drops age 5. Server alone can retain it. | Compare ages 5 and 6 with direct PRESS/RELEASE at 5. Count packets and middle starts. | Combat policy, retain one tap |
| Sword mines grass | B, mines uses the old arc. An enemy inside changes the decision. | Hold over air then stone or grass, repeat beside a hostile and with a tool. Count block starts. | Combat policy, combat-only input |
| Jump seems to end a cut | F, jump cleared during carry. Later takeoff can instead replace feet. | Jump at wrath 1 and 5. Compare allowed jump, ground, walk weight and action ID. | Combat policy for takeoff, authored performance for air pose |
| Return steps late | C, Engine moves before follow. At 1.6 the join is integral. | Compare middle displacement at ticks 7 and 8 at speed 2 with its file curve. | Shared runtime, split travel at link |
| Foot slides at a wall | G, sword.py subtracts planned travel during right plant 2.9–24.9. Full travel cancels it. | Block 0%, 50%, 100% of middle. Log world sole and pelvis, then remove wall. D · Pre-solve mismatch at zero travel is 0.6 × 16/0.9375 = 10.24 units. | Shared runtime for anchors, authored performance for replant |
| Roll loses return or surges | F, roll clears continuation. H, trim writes velocity separately. Plain roll has no trim dash. | Roll at middle 1 vs 2, tap near exit with and without trim. Count damage, spend and each displacement. | Combat policy for exit, shared runtime for movement |
| Guard fails or shield and offense overlap | F, weapon raise refuses live moves. Body.able ignores shield use. Idle guard works. | Use at pass 6 and 8 with each loadout. Inject frontal damage. Log raise, protection, step, outgoing contact and hand-back. | Combat policy for priority, shared runtime for cancellation |
| Perfect gives no shove | F, perfect signal stores context but S has one opener. A mob can still gain stagger. | Compare fresh frontal hits at ages 5 and 6 with both guards. Count PERFECT, BLOCK, new actions and stagger. | Combat policy for reward, authored performance for shove |
| Shield crosses torso | G, free arm has no shield constraint. Empty hand needs no clearance. | Overlay main grip, edge and timing for both loads at 4, 8 and 12. Mirror and check shield corners against chest. | Authored performance for support arm, presentation for attachment |
| Old cut shows through roll | G, Playing can fade a broken move over the tuck (ThirdPerson.weapon 133–159). Clean links share clip time. | Log weight and final wrists for four ticks after ROLLED and compare a normal link. | Presentation |
| Damage beyond steel | D/H, edge scales but MP holdItem only rotates and translates. Plain range has no extension. | Keep model and root fixed. Place thin box at forward Z 1.58 at the extended tip’s X/Y near tick 4.084 for wrath. Compare rendered tip and contact at +0 and +0.18. | Shared runtime for calibration |
| Cut crosses corner | D, eye ray misses blade obstruction. A wall across sight rejects contact. | Keep eyes clear, intersect the blade with a corner, then block sight. Compare first solid and contact time. | Shared runtime |
| Old attack after defense | C, Walk delays input outside guard ordering. Zero lead runs directly. | Delay a tap, raise then release guard before queue drain. Log answered number and next NODE. | Shared runtime |
| Wrong speed or side persists | C/G, PM Grip 85–103 checks slot and item only. Prediction.agree trusts node identity. Changing slots stops the old cut. | Swap same item with altered speed before contact. Separately force same-node steering disagreement. Compare both Asks and remote Run using a test graph with two steer paths. Pass route itself has explicit correction (Prediction 618–627). | Shared runtime |
| Wrong combo credit on a future shortcut | E, Phrase counts the first route. The stock cycle matches it. | In a fixture link wrath straight to high alongside the normal first route. Check full COMBO after two hits. | Combat policy |
| Part hit loses reward | E, forwarded damage can retain a nonliving contact for Combos.hits. Direct boss hit supplies a living victim. | Touch part then parent in one blow. Count parent loss, HIT, contact IDs and COMBO.last. | Shared runtime |

V · Review §8 confirmed. `testbed/src/test/java/io/github/virtuouz/slop/testbed/MoveSamples.java` play
121–136 reads legacy light attacks and AnimationSet for the offline sword job. That output cannot
establish any of the observer results above.
