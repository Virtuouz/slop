# 2 · Ultra greatsword and hammer
Base commit `fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099` · Part of #772

**Hypothesis · preserve this contrast in pace.** The ultra lets the player see a load during the
press, moves the body into a three-tick release, then takes a long time to settle. Its first cut
already points into the return. The heavy is a thrust. The big descending cut is light four.
Preserve both and the grip changes between cuts. The owner's preference doesn't tell us which
stroke or which cue sold the weight.

**Evidence key.** V = verified in this tree. D = derived from the cited inputs. H = hypothesis,
including proposed experiments. V/D marks verified rules with calculated examples. Labels cover
the paragraph or table. Review verdicts refer to the supplied Slop review. No live measurements.

Paths below omit `.java`. A symbol after a filename names a member.
- A, I and M prefix `mods/combat/src/main/java/io/github/virtuouz/slop/combat/`
  followed by `api/`, `impl/` and `mixin/` respectively. P means `I/pose/`.
- C = `mods/combat/src/client/java/io/github/virtuouz/slop/combat/client/`.
  R means `C/pose/`.
- W = `mods/weapons/src/main/java/io/github/virtuouz/slop/weapons/impl/`.
  B = `mods/bosses/src/main/java/io/github/virtuouz/slop/bosses/`.
- WD = `mods/weapons/src/main/resources/data/slop_weapons/`.
  U = `WD/slop_combat/moveset/ultra_greatsword.json`.
  Hm = `mods/combat/src/main/resources/data/slop_combat/slop_combat/moveset/hammer.json`.
- UA = `mods/weapons/src/main/resources/assets/slop_weapons/slop_combat/animation/ultra_greatsword.json`.
  HA = `mods/combat/src/main/resources/assets/slop_combat/slop_combat/animation/hammer.json`.

## Which swing starts

**V · §4.1 confirmed.** Take a single intact weapon, empty offhand, stock assignments and drawn
animations. `WD/slop_combat/weapon/{ultra_greatsword,hammer}.json` 1–5 each assign the
corresponding item at priority 10. Ultra uses namespace slop_weapons, hammer slop_combat.
A/Movesets.of, held 30–50 consult overrides and stack handedness. I/data/CombatData.choose
152–165 checks assignments. I/move/engine/Weapon.of, whole 25–45 prefer a pair, then require
moves and all referenced plans. U 1–63 and Hm 1–44 have no moves. Both select Swings even with
the graph engine installed. A missing referenced plan would also fall back. No graph node,
Course, Walk, Wish, Sweep or graph Strike owns these two actions. The design in
`docs/combat-moves.md` 1–5 is a proposal.

**V.** C/ClientSwings.register, weapon, held, attackKey 169–178,244–270,285–300 take the
pre-attack callback if the channel and player allow it. Item use, raised weapon guard and
immediate vanilla targets are exits. C/MoveKeys.before 82–93 can close input for a live graph
run. With none, I/AttackKey.press, tick, steering 54–126 and C/ClientSwings.tick 302–355 do the
work. Release before the threshold asks for light. A second click while undecided settles the
first tap. A held press asks for heavy on the threshold tick, without waiting for release. A
screen aborts the hold. Direction uses current movement or the click sample if now neutral.

**V.** C/ClientSwings.hold, show 372–416, I/clip/Readying.of 25–32 and R/PlayerPoses.hold
560–587 start local preparation while intent is pending. P/BodyMotion.PRESS, hold, time
20–24,208–244,395–412 start with the light load. After two elapsed ticks an affordable heavy can
take over. Holding tends toward key −0.25. I/net/HoldMessage.AFTER 19 and C/ClientSwings.seen
419–433 delay telling others until held count >4. They reconstruct with four ticks elapsed,
light index zero and neutral keys. I/Swings.hold 332–359 validates and relays the pose. Its
attack gate 215–255 requires no prior hold or measured hold duration.

**V.** C/ClientSwings.swing 436–484 checks stamina locally, starts a timer, stores Pending,
poses the body, starts predicted travel and sends the carried slot before AttackMessage(number,
kind, steering). Vanilla arm swing starts now for light, at the hit for heavy (490–501).
I/net/Messages 47–70 dispatches separate roll, attack, hits, hold and block requests on the
server thread. I/Swings.State, Swing 104–174 keep per-player current and previous swings.
attackUnmeasured 215–325, canFight 570–576 and flooded 777–788 check rate, increasing accepted
attack number, life, control, use, block, roll, enabled gear, route, kind and both clocks.
I/move/engine/PlayerMoves.free 400–404 excludes a live run and swap lock.

**V.** After equipment refresh the server reads attack speed, chooses its own step and saves
length, attack, slot, item, level and integer start. Heavy spends 20 once at acceptance, even on
a later miss. Creative bypasses payment. Light skips it. Both scale movement speed by 0.6 and emit
SWING. Normal slowdown ends at or after start + length. I/Swings 225–320,539–545,763–775,
I/Staminas.spend 48–61, I/CombatConfig.DEFAULT, holdTicks 44–57,129–130, U 2–3, Hm 2–3.

## Three clocks to preserve

**V.** I/SwingTimer.length, free, start, startHeavy, take 43–59,79–125 use L = max(2, duration ×
20 / max(speed, .01)). A/Attack.hitTick 175–179 gives T = max(1, floor(min(hit_at × L, positive
hit_ticks cap))) here. C/ClientSwings 343–353,451–470,490–514 and I/AttackKey.busy 133–135 open
requests at start + L − min(4, (L − T)/2). Dispatch waits for the timer and roll. Speed changes
after start don't retime this attack. A correction can.

**D.** At effective speed 0.8, nominal 20 ticks/s, fresh clocks, no correction. Both types list
0.8 (`WD/slop_weapons/weapon_type/{ultra_greatsword,hammer}.json` 1–9,1–11). Parts and item rolls can
change it (W/Weapons.base, loadout, modifiers 383–417,543–569). Zero is swing start on each
side. Ask is the first integer tick for another press. Free is the fractional timer end. Travel
uses zero-based movement calls [first,end), from I/StepMotion.Window.of 30–45. Shapes are base
values before reach. Rows use U.light/heavy 4–60 and Hm.heavy 28–39.

| Swing | Strike start → T | Ask | Free | Step in blocks | Shape | Damage factor |
|---|---:|---:|---:|---|---|---:|
| Ultra light 1 and 2 | 4 → 7 | 26 | 30 | .5 [1,9) | 210° arc 3.5 | 1.2 |
| Light 3 | 6 → 9 | 31 | 35 | .5 [4,14) | circle 3.4 high 2 | 1.4 |
| Light 4 | 7 → 10 | 34 | 37.5 | .6 [5,13) | 42° arc 3.8 high 4 | 1.5 |
| Light 5 | 6 → 9 | 29 | 32.5 | 2 [4,9) | 210° arc 3.5 | 1.3 |
| Ultra heavy | 4 → 7 | 41 | 45 | 1.5 [3,11) | line 4.6 wide 1 | 2 |
| Hammer heavy | 6 → 9 | 36 | 40 | none | 90° arc 3.5 | 1.8 |

**D.** The default .3 s hold counts six key ticks including the click tick (heldSince = now −
1). If first counted at tick 1, start is 6. Local hit requests are at 13 and 15. From start the
ultra takes 350 ms to T and 1,900 ms more to end. Hammer takes 450 ms and 1,550 ms. Ultra's
uncapped .45 × 45 would be 20.25 ticks. Even at 1.6 speed it hits at 7 with L = 22.5. The cap
protects the quick release. Network delay is additional.

**V/D.** I/SwingTimer 21–33,56–64,89–97,115–145 and A/Moveset.CODEC 73–75 carry the fractional
deadline if at most three ticks late. Server tolerance is one early (I/Swings 74,247–270). Thus
light four starting at 0 can yield locally at 38. Five then ends on the timer at 70, while its
own start + L is 70.5. No half tick runs through a successor's contact simulation. Combo index
wraps and remains eligible through freeAt + 25 here. Heavy resets it. A miss can break reward
eligibility without resetting nextStep (I/Swings.combo 551–566, I/Combos.hits, over 44–60).

## What carries the body

**V · §4.1 confirmed for requested distances.** A/Attack.choose, toward 124–162,
A/Choices.choose 122–126 and A/Step.toward 56–72 default the thrust and first four cuts forward.
Five prefers lateral over longitudinal input, defaults forward and adds a .24-block hop only
backward (U 43–49). Sprint and jump select no special swing. C/ClientSteps.begin, move, step
16–28,42–75,93–159 fix the step axis from start yaw. Air >2 ticks or I/Steps.may 44–55 can deny
the step. The server records origin and direction with a separate four-tick recent-ground test
(I/Swings 301–305, I/Rolls 43–44,293–297).

**V.** C/mixin/StepMovementMixin 13–26 replaces travel input with zero while the step drives
horizontal velocity. Vertical velocity survives except for the authored hop.
I/StepMotion.Window, at, covered 30–45,59–104 map step keys 0/1/2 to start/hit/end, round
endpoints, budget at least three ticks and at most .5 blocks/tick on average subject to time
left. Prior velocity fades quadratically. Walking returns after 40%. Initial projections reduce
the push. C/ClientRolls.slowness 247–260 removes sprint and swing modifiers from distance
scaling. Liquid multiplies motion by .6. Ledge trimming depends on steering and sneak. Bodies
shorten travel (I/Steps.stayUp, stopBeforeOthers 67–105,153–209).

**D · stopped thrust.** From rest, dry level floor, no keys or modifiers, assume one travel call
per tick. Raise the wall after dispatch so mining cannot take the press.
By T four of eight pushes have run. The cumulative fraction p²(6−8p+3p²) at .5 is
.6875. That requests 1.03125 blocks by contact. A flush high wall denying all four leaves only
.46875 of scheduled push if removed then. No distance debt enters the next call. A wall kept
throughout leaves zero advance. With the victim fully hidden, visibility fails and the player
recovers in place. The timer, hand targets and hit request still run. I/Swings.arrived 418–429
checks a corridor at report time unless pushed, hurt or without a step. I/Steps.fits 257–262
ignores height, clamps projection to the step and allows 1 + .3 × elapsed allowance ×
max(1,speed/.1) laterally. Standing at origin passes. There is no accepted distance in
I/net/SwingReply 19–21.

**V · §4.4 confirmed.** A separate roll bonus can write velocity. In
`mods/armor/src/main/java/io/github/virtuouz/slop/armor/impl/trim/StepIn.java` register 41–57
offers a stride. In
`core/src/main/java/io/github/virtuouz/slop/core/impl/combat/RollDashes.java` WINDOW, register,
swing, tick 29,60–71,88–120,188–201 the first SWING consumes the opportunity through 20 ticks
after roll end. A dash from the ground toward a target writes delta motion and hurtMarked, then
zero. I/Swings.tick 525 records pushes. Hammer has no intrinsic step even though this other
writer can move it.

## What the player draws

**V · §4.6 confirmed.** R/Animations 32–39,51–68,77–96 loads client JSON by moveset ID.
C/ClientSettings.DEFAULT 17–29 enables it. This route skips the glTF clip and blade bake
described in `mods/combat/art/README.md` 1–6. P/AnimationSet.read, Drawn.toward
52–57,185–222,258–290 inherit ready → fight → track rest. Missing heavy uses the last both-hands
light. A missing direction uses the first available. Disabled, invalid or absent sets and
missing pair art can expose computed hand poses (R/PlayerPoses.swing, shown 462–488,697–731,
R/ThirdPerson.arms 311–348). P/SwingPose.of, style 58–115 infer thrust for line and overhead for
heavy 90° arc.

**V.** P/Channel 5–49,67–75 defines model pixels toward main hand, up from floor and forward.
Hips are offsets. Turn is hips/chest in degrees. Blade is aside/elevation. View hands use blocks
from eyes. P/Track 6–20 and P/Strike.tick 9–45 map −1/0/1/2 to press, release of the loaded
weapon, hit and end. Key 0 lands at max(0,T−3), distinct from step key 0. P/Flow.add 131–147
skips exactly −1. P/BodyMotion.Planned.flow, part 84–105,300–309 supply fight stance, hand,
index, way, T and L. A file's −1 drawing alone cannot set the first pose.

**V · ultra landmarks, before interpolation and constraints.**
- UA.weight, ready, fight, sprint 2–36,1219–1227 give weight .8 and trail the
  blade behind at 165/−29 ready and 149/−28 in fight. Both ask for drag 1.
  R/ThirdPerson.whole, drag 205–288 can fit the outline to ground collision.
  UA.heavy 1131–1162 explicitly turns drag off and asks for hold [.14,−.03,1]
  at −.2. Hold gives the two grip fractions along the weapon and the support weight.
  The support hand closes as the torso coils to 36/66.
- UA.heavy 1163–1205 at 0 → 1 takes the front foot from [−2.8,1,6] to
  [−2.8,0,10.6], hips from [.7,−3,−2.6] to [0,−4.4,5], turns 36/68 to −4/−18,
  leans forward 24° and sends the fist from [8.6,17,−5.6] to [1.8,17.4,14.6].
  Blade 38/8 straightens to 0/−2. At 1.3 the fist is still 14 forward.
  It withdraws to 8 by 2. The eye view at hit asks for [ .2,−.25,1.08 ] and −12/12.
- UA.light 37–109,132–190 opens the support hand, draws farther back at .1
  (170/8), plants at 1 (4/−2), lifts the rear foot and ends at −168/38.
  Two gathers from −165/32. At 285–326 the grip closes into three. Spin goes
  63° → 300° → 360° at 0,1,1.55 (342–421). Four drops the fist from 29.6
  to 11.2 high, then 9.1 (474–521). Five has separate forward, back, left and
  right tracks (573,711,849,987). R/PlayerPoses.State.dash, walks 197–215
  suppress walking for the dash and ease it back.

**V · hammer.** HA.weight, ready 2–12 use 1 and [.17,−.2,1]. HA.heavy 302–435 raises the fist to
27.7 with blade −23/138 at 0. At .6 it is still 26.6 high. At 1 it drops to 10.2 with blade
0/−42, hips down 5.2 and forward 5.6, lean 33°, front foot 11.6 forward. At 1.12 it sinks to
8.6, rebounds to 9.1 then sinks again. View blade at 1 is −16/14. This gives a foot plant and
head drop even without a step command.

**V/D.** P/Flow 46–106,151–173,187–208 builds cubic curves across adjacent attacks (P/Curve
3–40). P/Way.timed, now, ways, lay 64–113,173–234 retime body and eye tracks separately by
angular travel. They accelerate toward T and slow beyond it. The catch starts from a nominal T +
3.2 here. Intermediate timing can move. For a last attack Way.now leaves its last boundary
unchanged. At weight .8 the sampler reads hips and hip turn 1.62 ticks ahead, feet 1.36, chest
turn 1.18, lean .88, hands .26 and blade zero. Hammer leads hips by 1.8. These offsets explain
why copying the hit key alone loses the load.

**V.** P/BodyMotion.swing, even, time, at, change 26–36,225–231,324–412,482–495,581–594 join an
expected next attack through end + 1, carry clock position and rate, and converge by the strike.
A held continuation can extend end by three. Otherwise the body blends back over 11 ticks. Three
old and new samples feed P/Leftover.Fading.of 40–51 for offset, speed and curvature. The timer
can still allow a later combo index after the continuous join has gone.

**V.** R/PlayerPoses.tick, body 313–377,798–822 feed actual body-relative deltas, ground, sprint
and crouch to P/Gait.tick 130–184. Body, legs and grasp fade separately by .25 per tick.
Climbing fades legs. Using an item fades the body. A torch changes BOTH to ONE. A valid pair
uses PAIR. A/Movesets.held 39–47 can also remove two-handed status. P/Forearm.keepHold 22,59–70
floors a released grasp at .01 when rest has grip. R/PlayerPoses.swing 292–309 mirrors the
visual choice for lefties after resolving the attack.

**V.** C/mixin/PlayerModelMixin 55–68 calls R/ThirdPerson.pose, weapon, whole
70–112,133–165,205–255. The legacy body precedes any MovePoses or Bodies overlay. P/Skeleton.of,
foot 61–112,139–234,394–422 blend gait and landing into pelvis, waist, legs and airborne feet.
Head-relative yaw follows aim, pitch is clamped to ±1.4 radians then scaled by aim × .8. Ground
clearance can lift the blade. P/Shaft.of, reach 23–50 clamp hand spacing to 4.4–9 pixels. Six
passes pull the main fist toward a reachable support grip and can tilt the blade to the fists.
C/mixin/ModelPartMixin 17–51 copies bends for armor and skin layers.

**V.** R/ItemGrip.of 61–91 reads the displayed model outline or a diagonal.
C/mixin/ItemInHandLayerMixin 53–72 and R/ThirdPerson.holdWeapon, drawnItem 560–581,622–681
rotate and offset the item from the solved fist, then sample for a trail. R/FirstPerson.drawn
218–256 uses OwnView, its own length cap and both arms. Neither final transform enters Swings.

## The one hit check

**V · §§4.1, 4.5 confirmed for geometry.** C/ClientSwings.hit 490–515 sends HitsMessage even on
a whiff. Aimed ID first, then nearest eligible visible boxes, unique up to 64
(I/net/HitsMessage.MOST 19). I/Targets.attackable, sweptUp, enemy, in 36–87,124–142 query around
the player by range + 4. Players, proxies and enemies can be swept in subject to team, vehicle
and pet checks. Other targets need the server aim ray to clip their box inflated by .3.

**V.** I/Swings.hitsUnmeasured, tick, canHit, pingTicks 74–90,374–411,520–541, 723–752 match
current or previous number once while valid. With p = ceil(latency ms / 50) clamped to 0–5,
accept reports within ±min(3+p,5) ticks of T. Mark answered before checking arrival. Save server
eyes, yaw and pitch on receipt. Resolve immediately from T−1 onward, otherwise queue until T−1.
Check world border, attackability and current box. Inflate for shape by .75 + min(3, last-tick
displacement × p). No rewind, continuous crossing test or server search for omitted IDs. The
push axis stays fixed while hit aim can turn right up to receipt. I/Targets.visible 97–121
accepts eyes inside or a clear collider ray to nearest point, center or near top. It ignores
fluids.

**V/D.** I/Targets.reaching 25–34 adds interaction range minus 3 with a .5 minimum range. With
only the +.5 long handle and neutral roll, U heavy reaches 5.1 and Hm heavy 4.0 from the eyes.
See `WD/slop_weapons/part/long_handle.json` 2–7 and W/Weapons 400–417,565–569. Third-person
factors are independently 2.685 and 1.35 with default sizes (weapon types above,
`WD/slop_weapons/size/large.json` 1, W/Sizes.wanted, factor 35–59 and
`mods/weapons/src/client/java/io/github/virtuouz/slop/weapons/client/WeaponModels.java` of,
build 118–155,212–230). These factors are dimensionless.

**V.** A/Line.hits 37–46 checks nearest 3D box distance then clips the look segment against a
box inflated another .5. A/Arc.CODEC, hits 28–76 tests a horizontal sector and a three-block eye
band by default, tilted with pitch limited to 60°. Hammer tests ±45° all at once, including
beside the haft. Ultra lights one and two cover ±105° simultaneously despite opposing sweeps.
A/Circle.hits 25–52 takes the entire cylinder on three regardless of spin phase. Neither attack
checks a hand, edge, moving head or solid along the weapon path.

**D · §8 sampler limitation confirmed.** `testbed/film/combat.json` hammer and ultra 73–91
supply outside lengths 20 and 36. In
`testbed/src/test/java/io/github/virtuouz/slop/testbed/MoveSamples.java` Keys.body, play,
samples 88–96,121–157 select still gait, lights, usual way and heavy=false. For scale only,
substitute the ultra heavy hit key into the stand's grip-to-tip formula (38,221–222,268–275,
P/Gait.PIXELS 11, P/Weapon.pointing 46–49). Before leads, gait or arm solving, forward tip ≈
(14.6 + 36 × .86 × cos 2°) / (16/.9375) = 2.67 blocks from feet. A thin eye-height box 4.8 ahead
passes the 5.1 line. This illustrates the disagreement in inputs. **H · unproven** actual mesh
gap and phantom damage.

**V · §3 comparison confirmed in source.** Under `mods/bosses/art/scripts/aveline_fight/`,
`actor.mjs` actor/solve 60–92 fits the body and scythe in shared space. `bake.mjs` baked
81–103,115–119 samples the posed weapon matrix, grips and damaging edges. `check.mjs`
main/along 27–47 compares shipped tracks to clip corners and measures hand error.
The player sampler above cannot make that comparison against a live server shape.

**H · proposed.** Authored performance should mark the sharpened length and hammer head
on each calibrated model. Shared runtime should export the corresponding compact transforms
and active times for server sweeps. Presentation should compare them with the final held item
after grip, aim and blend. Log maximum gap and tick per view. Keep first person independently
staged. Reject a conversion that needs the client mesh to decide damage.

## What lands and what the observer sees

**V.** I/Swings.land, strikeAll, strike, body 71,600–708,758–760 refresh gear, apply active
stack factor and visit IDs in supplied order up to 16 distinct bodies. Attack strength is forced
full for Player.attack. M/PlayerMixin 27–75, 94–100 suppresses extra sweep and wraps damage and
wear. I/Swings.Blow 885–978 deduplicates attacks and living damage per hand. Dragon parts map to
parent. B/entity/BossPart.skipAttackInteraction 94–107 forwards a nested attack on the boss. Two
proxies can spend two list places, but the second nested attack on the same boss fails
firstAttack. The first part can matter.

**V/D.** Blow.damage, unprotected 935–993 multiply incoming attack amount before the original
hurt path, clear invulnerableTime and restore it on failure if still zero. Armor still goes
through that hurt path. Success records a victim lock until now + L − T − 2 (36 more ticks for
ultra heavy, 29 for hammer). Positive health plus absorption loss emits HIT per victim and
offers 22.5 stagger per mob for either heavy. Lights default to zero (A/Attack.CODEC 52–54).
W/SpellTicks.register 36–61 feeds existing matching runes and remembers hits. Wear waits for the
first deferred victim and runs once after the group (I/Swings 706–708,906–927,
W/MeleeWeapon.postHurtEnemy 21–29 requests one point). No victim means no such wear, HIT, impact
or refund. I/Stacks.Run.hit, add, factor 16–50 and I/Swings 289–300,600–613 credit all five
successful enemy steps once, even across victims. U.full_combo 62 adds 4% up to five, refreshed
for 12 seconds. Heavy can benefit but never earns it. Hm has no such reward.

**V/D · §7 confirmed conditionally.** I/StaggerBars.register, add, size 110–120, 214–248 require
a live supported mob outside stun and exposure. Size counts online hurt participants.
I/StaggerSettings 32–33,65–68 adds 50% per extra up to four.
B/config/BossConfig.Numbers.DEFAULT, big 67–82,142–147 and B/config/BossSettings.staggerBar
24–34, B/entity/Boss.stagger 202–214 give fighting solo Aveline 250, zero during arrival,
change, weakness or departure. One eligible hammer heavy supplies 9%, twelve fill from zero
without decay. Full sets a flag. **H · unproven** whether the owner's bar failed or the target
was ineligible.

**V/D.** I/Swings.aim, push 176–196,844–851 and I/Impacts.Aim, reaction, force, grounded, send
25–30,56–104,125–156 use inferred style. Level thrust has zero tilt, hammer chops at 78°. Power
clamps loss/21 + .24 for heavy to [.12,1]. At ten lost on a living ordinary mob with zero
resistance and no exemptions this selects THROW versus DUCK. Steady, immovable and tagged
staggerable targets can show NONE. M/FootingMixin.slop_combat$keepFooting 22–25 routes standing reactions to a grounded
slide. ImpactMessage goes per damaged living victim to attacker and victim trackers.
C/ClientImpacts.receive, front 149–190 approximates sparks on the near side. C/ClientSwings
178–193, R/PlayerPoses.bite 490–497 and P/BodyMotion 40–42, 425–430,497–509 give the owner's
first matching standalone impact shake and a cosmetic stop (.58 light, 1.05 heavy at full
setting), caught up by four ticks.

**V.** C/ClientSwings.answered 517–569 ignores obsolete numbers for correction. No carry stops
the step. Pending refusal cancels the pose and opens input, resetting the timer for heavy.
Acceptance corrects step, deadline, hitDue, key and pose. Only a changed light index rebuilds
travel. After sending hits, a timely accepted reply can still correct the timer, leaving the
picture alone.

**V · §4.7 same-node risk unproven here.** These swings use an index and direction. I/Swings 309–325,
I/net/ActionMessage 24–31,63–70 send trackers entity, kind, step, length, way and zero roll
vector. R/PlayerPoses.seen, swing, of 223–279,462–482,678–694 resolve current visible equipment,
guess usual next light and start at receipt using client ticks plus partial frame. No start
stamp, attack number or resolved root travels in that broadcast. I/Shows.register 32–39 resends
weapon guard on tracking. I/move/travel/Sync.comes, late 179–194 resends graph runs. Neither
replays a legacy swing. P/BodyMotion.Blow.is 75–80 ignores way for joining, but correct 433–449
compares way too. The owner's reply omits it. C/ClientSwings.after 115–119 predicts the next
light with local keys.

## Defense and actual interruptions

**V · §4.3 confirmed.** Try weapon guard at ultra tick 4 or hammer tick 6.
C/mixin/MinecraftMixin 20–24 reaches guard only after other uses pass. C/ClientBlocks.raise
61–91 and C/ClientSwings.swinging 163–167 suppress the request while busy. Even a request
reaching I/Blocks.raise 134–158 fails I/Swings.swinging 432–439 until the last tick of the
timer. Offense continues. A free raise predicts guard and sends BlockMessage.
R/PlayerPoses.guard 648–674 and P/BodyMotion.block 458–470 blend over 2.5 ticks or five for an
own-view heavy crossing (P/BodyMotion 26–29). M/BlockingMixin 58–80 separately removes server shield delay outside
rolls. I/Swings.stillSwinging 570–598 does not check item use.

**V/D.** Against a defending player, M/BlockingMixin 32–55, I/Blocks.hit, weaponHit, perfect
276–385,401–435, I/Blocks.raised 200–209, I/BlockSettings.DEFAULT 21–36 and I/BlockRules 9–75
give either weapon 120° horizontal cover, 60% base reduction before armor. With neutral factors
and full share, cost is min(40,5 + prevented). Insufficient stamina breaks guard for 20 ticks
and leaves full damage. Normal shield drains up to available stamina at half base cost before
armor weight adjustment. Fresh perfect through age 5 weapon or 7 shield, rearm 10, stops the
hit. Feedback includes sound, sparks and PERFECT_BLOCK. The 15 stagger targets a mob attacker
only. Same-source feedback is gated for 10 ticks on legacy blows (I/Blocks 58,401–417). The
graph's 15-tick context (I/move/engine/PlayerMoves 53–57,150–154,336–344) supplies no automatic
legacy counter.

**V/D · roll instead at tick 4.** C/ClientSwings.mayRoll, roll, early 197–227, C/ClientRolls
151–186,198–224 and R/PlayerPoses.roll 623–634 clear early pending work, step and input and
replace the pose. I/Rolls 167–196,218–235 and I/Swings.committed, cancelForRoll 480–503 cancel
an unanswered swing ≥2 ticks before T on a legal paid roll. At T−1 an unanswered swing blocks
roll. After a hit, rolling removes slow but leaves the deadline. No heavy refund. An answered
early report can still be waiting when a roll begins.

**V.** I/ability/AbilityData.slots 117–152 checks base and stack slots. Neither moveset names a
base ability. If granted, I/move/engine/Weaving.press, go, start 75–118,127–179 can execute a
moveless effect immediately. A move waits for freeAt and rechecks grip and eligibility before
I/Swings.leave 448–460 clears both swings. I/move/engine/PlayerMoves.tick 369–374 retries
pending abilities.

## Where to test first

**H · proposed tests and ownership.** Verdicts distinguish verified branches from unproven
visible consequences. References use the symbols above unless expanded here.

| Symptom and review verdict | First loss | Counterexample and smallest discriminator | Fix owner |
|---|---|---|---|
| Ultra hits behind a shoulder or far beyond the tip. Hammer pays head stagger on a haft graze. §4.5 geometry confirmed, specific hits unproven | U/Hm shape replaces surface before Targets.in | Compare thin hostile boxes 100° and 110° off yaw at radius 3 on light one. Compare 4.8 ahead on thrust and 35° off center on hammer. Record final item edge/head, boxes, IDs, damage and stagger at T with trails off. Repeat mirrored. Compare a centered hammer hit with a haft-only pass. | Shared runtime and authored performance |
| Steel clears a corner on screen too late, or misses a crossing. §4.5 unproven | Targets.visible tests eye rays. ClientSwings.hit samples once | Full wall should exclude a hidden victim. Expose only its top behind a low wall. Move it across the blade between T−1 and T, then hold it still. Compare rays, both boxes and first solid along the steel. | Shared runtime |
| Late flick redirects the blow after the step commits. §5 proposed steering limit | Swings.hitsUnmeasured samples fresh aim | Turn 90° at T−1 versus no turn. Log step axis, server look and solved tip. Repeat looking steeply down. | Combat policy |
| Wall stops feet but body lunges or slides. §4.6 unproven | ClientSteps.move advances without resolved progress. Gait sees deltas but Skeleton.foot has no authored world plant | Allow full, half and zero push. Remove wall at T. Compare remaining push, both world soles, pelvis and grip error. Repeat after roll with StepIn on/off to isolate the second writer. | Shared runtime and authored performance |
| Jump does nothing. §4.4 suppression confirmed, universal cancel unproven | C/mixin/RollInputMixin.slop_combat$noSteering 20–31 clears jumping during carry | Tap jump on thrust travel call 4 versus hammer and before step. Log input, takeoff, air blend and pending number through landing. | Combat policy |
| Tap vanishes or hold mines grass. §§4.2,4.8 confirmed branches | AttackKey.press drops early presses or changes an undecided hold to MINE. ClientSwings.mines uses first light and I/Targets.mines 89–95 checks for enemies | Tap at 40 versus 41 on ultra heavy. Hold over air then aim at grass before tick six with and without a monster in light range. Log press state, block progress and AttackMessage. Repeat with a tool. | Combat policy |
| Guard leaves attack live. §4.3 weapon refusal confirmed, shield overlap unproven | Use tail then ClientBlocks.raise rejects. Shield use bypasses this gate | Compare free guard with T−1, T and T+1, then offhand shield. Log request order, incoming damage, travel, old hit and cost. Proposed accepted guard cuts future offense and travel immediately, keeps spent stamina and committed damage. Test an authored catch on each side. Automatic counter remains proposed. | Combat policy, shared runtime and authored performance |
| Roll shows before a delayed blow. Unproven | Swings.committed treats answered as done while waiting can persist | Deliver valid IDs at T−3 then legal roll at T−2. Compare unanswered early cancel. Inspect waiting and damage at T−1. | Shared runtime |
| Weapon changes reach mid-thrust. §4.7 identity check confirmed, visible result unproven | I/Swings.holds 578–598 checks slot and item. C/ClientSwings.tick 310–324 clears keys and step on item or slot change. I/Swings.tick 525–537 invalidates waiting work on mismatch | Swap slots versus replace same item in place with different reach at tick 3. Log accepted speed, refreshed damage and range, wear recipient and pending IDs. | Shared runtime |
| Feet and hit disagree after correction. Unproven | ClientSwings.answered only rebuilds a carried step on light-index change | Predict .8 then accept 1.6 on the same thrust. Compare window [3,11) with [3,9). Delay reply past T and compare refusal with acceptance. | Shared runtime |
| Observer sees a different pickup or no thrust. §4.7 risk unproven | ActionMessage lacks phase and equipment revision. PlayerPoses.seen guesses next direction | Compare continuous observer with tracking begun at T−1. Hold left on four, go right on five. Log way, receipt, render time, root and edge on both clients. | Shared runtime and presentation |
| Hammer stagger looks inert. §7 symptom unproven | First distinguish Blow.lost from StaggerBars.add eligibility | Compare one damaging heavy in open phase to a light and a phase change. Trace owner UUID, loss, points, capacity, pool and displayed fill. Two parts should pay once. | Combat policy if gain rejected, presentation if only display differs |

**H · §6 proposed preservation test.** Archive all five cuts, four finishes and both heavies at
recorded speed before conversion. Compare side, rear, own view and observer at normal speed then
frame by frame. Hide trails, sparks, shake and stop. Ask which side comes next and when a miss
is punishable. Restore stop alone. If only effects restore the preference, the timing hypothesis
needs revision.
