# Contact and reach · #772 · fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099

**Hypothesis · proposed decision for §4 question 1.** Keep one authored rigid weapon path. Bake the damaging
surface with the item. Move both from the accepted feet. Stop awarding invisible length. Resolve solid terrain
before spending a hit. A target must meet the swinging steel or head. A separate spell needs its own visible
threat.

**Evidence key.** V = verified in this tree. D = derived from the cited inputs. R = ran. H = hypothesis,
including proposed changes and experiments. Labels cover the following paragraph or table. Review numbers
refer to Slop Combat Review. Distances are blocks. An outer limit on a damage test is **not a measured gap to
a rendered item**.

Paths use these roots. Java references give file, symbol and lines. Add `.java` to class names.

- J = `java/io/github/virtuouz/slop`. C = `mods/combat/src/main/J/combat`.
  Bare classes are under `C/impl`. M = `C/impl/move`, E = `M/engine`, Ht = `M/hit`, T = `M/travel`.
- L = `mods/combat/src/client/J/combat/client`. W = `mods/weapons/src/main/J/weapons/impl`.
  B = `mods/bosses/src/main/J/bosses`.
- Datasets below use `mods/<module>/src/main/resources/data/slop_<module>`.
  D = combat's `slop_combat` subfolder, U = weapons' `slop_combat`, Wd = weapons' `slop_weapons`,
  Bd = bosses' data root. JSON names omit `.json`.

## §2 · Which swing gets the click

**V · review 4.1 confirmed.** `C/api/Movesets.of,held:26–47` checks overrides and assignment.
`data/Assignments.choose,match:18–61` prefers named items or tags over guesses.
`D/weapon/{swords,axes}.moveset:2–4` select sword and axe. `tools:2–8` and `trident:2–4` opt out pickaxes,
shovels, hoes and trident. `guess_{axe,dagger,sword}:2–6` cover remaining eligible attack stats (axe ≤1.2
speed and ≥6 damage, dagger ≥1.8 speed, sword catchall).
`U/weapon/{sword,dagger,hammer,ultra_greatsword}.moveset:2–4` bind the four Slop melee items.
`Wd/named/gravemaker:2–9` is a long-handle hammer. `Wd/named/zergit:2–10` is a short-grip dagger. Its
`U/ability/overrun:1` declares no blade move.

**V.** `E/Weapon.of,whole:25–44` resolves a pair first. It needs the light and any declared heavy plan. The
sword names both graphs and a separate ability (`D/moveset/sword:51–59`, `D/ability/passing_cut:2–4`). The
shield's use animation excludes it from the pair (`dual/Dual.of:99–131`). A missing required plan leaves
legacy swings available. `Swings.attackUnmeasured:215–242` rejects legacy requests while a graph weapon
resolves. The stock movesets below contain no separate ordinary greatsword.

**V · review 4.8 confirmed.** `L/ClientSwings.register,weapon,attackKey,mines:169–172,243–270,285–300` handles
pre-attack. Unsupported server, spectator, busy/use/guard and redirectable projectile cases can return control
to the game. For a ready weapon, even a graph sword, a BLOCK pick asks about **the usual first light shape**.
`Targets.mines,in,enemy,sweptUp:51–95,123–142` requires no visible eligible enemy in that shape to allow
mining. Enemy parts and aggressive mobs can prevent mining. Another player can be swept up but fails the enemy
predicate.

**V.** `L/MoveKeys.before:82–93` sets the busy gate. `AttackKey.press,tick:54–80,96–111` consumes busy
presses, leaves a mining hold with the game and can change a pending heavy into mining. Release otherwise
requests light. Default hold is six ticks (D, 0.3 × 20, `CombatConfig.DEFAULT,holdTicks:44–52,129–130`).
`L/ClientSwings.tick:310–351` forgets pending attacks on slot/item change. `E/Presses.tick,leave:22–60` can
already have sent PRESS before mining takes over. Leave clears the local latch without sending RELEASE or
HOLD. `E/PlayerMoves.input,press,tick:189–215,361–368` needs a follow-up for the sword.
`C/mixin/ServerGamePacketListenerMixin.slop_combat$weaponsAttackThroughTheEngine:17–31` and
`VanillaAttacks.refused:19–45` gate entity attacks, leaving block destruction outside this check.

**H · combat policy and shared runtime, proposed.** Grass breaks or stone cracks instead of a cut. The first
loss is routing by block pick and an unrelated arc before intent settles. Control with sky, then put a hostile
inside the 3 × 100° arc and repeat. Also try a player alone. Log pick, key state, PRESS/HOLD/RELEASE, destroy
start/continue/stop and block state. Give melee a combat-only policy for tap, hold, repeat, miss and release.
Resolve it before the early exits that can leak mining. Abort existing destroy progress on equip on both
sides. Reject server destroy start and completion while equipped. Preserve projectile redirects. Test grass,
crop, stone and chest in survival and creative, then swap to a pick and mine normally. Propose an explicit
tool exception for axes only if approved. Keep the old mixed case in
`mods/combat/src/test/J/combat/impl/AttackKeyTest.miningStaysTheGamesUnlessASwingIsRunning:298–308`. This
changes the rule in `docs/combat-and-weapons.md:353`.

## Every stock player damage shape at risk

**V · review 4.1 and 4.5 confirmed for geometry.** Lights appear in combo order. A = horizontal
reach / full degrees, height 3 unless given. L = length / full width. C = radius / height. Last number in
parentheses is the hit tick cap. Sources are `light[].shape, heavy.shape, hit_ticks` at the lines shown.

| Moveset | Lights | Heavy |
|---|---|---|
| D/moveset/axe 4–39 | A3/90 (3), A3/70 (3) | A3.2/60 (7) |
| D/moveset/dagger 4–61 | A2.5/70 (2), A2.5/70 (2), A2.5/90 (2), L2.8/0.5 (2) | L3/0.6 (3) |
| D/moveset/hammer 4–39 | A3.2/140 (7), A3.2/60 (7) | A3.5/90 (9) |
| U/moveset/ultra_greatsword 4–60 | A3.5/210 (7) twice, C3.4/2 (9), A3.8/42 height 4 (10), A3.5/210 (9) | L4.6/1 (7) |
| D/moveset/sword 4–50, fallback or pair | A3/100 (2) twice, A3.2/70 (2) | A3.2/130 (4) |

**V.** Ultra steps request 0.5, 0.5, 0.5, 0.6, then 2 forward/back/left/right (back jumps 0.24). All four
finishes inherit one arc. Heavy requests 1.5 (`U/moveset/ultra_greatsword:11–59`,
`C/api/Attack.toward:135–161`). `C/api/Arc.hits,longer:28–35,44–76,108–109` keeps horizontal radius while the
band slope follows negative pitch up to tan 60°. `C/api/Circle.hits,longer:23–34,43–62` ignores pitch.
`C/api/Line.hits,longer:37–56` checks nearest 3D distance then clips the look against a box inflated by half width.
Width does not add that much to length.

**V · review 4.1 confirmed for generic pairs.** No stock `dual/` file (`data/CombatData.DUALS:35`).
`dual/Dual.style:192–240`, `C/api/DualStyle.guess,at:117–139` and `C/api/DualWielding.Pair.hand:65–68` give
every legal combination the same fallback. Use main light 1, off 1, main 2, off 2, then both with main 3 (wrap
to 1 for axe/hammer). Heavy uses both with main heavy. Thus even paired swords use the legacy row.
`Swings.strikeAll,strike:619–678` reuses the IDs and shape but swaps attributes for offhand.
`C/api/Hand.share:26–29` splits BOTH into halves for stagger. Heavy damage has its own factor.

### Range added to the table

**V.** `W/Weapons.PLAYER_REACH,loadout,modifiers:60,392–419,543–570` adds
`Δ = (3 + sum of part reach) × rolled reach − 3` for intact melee. `W/RolledItems.reach:67–79` adds
`3 × (roll − 1)` to other rolled items. `Wd/weapon_type/{sword,dagger,hammer,ultra_greatsword}:2–8`,
`W/data/Kinds.parts:139–153` and `Wd/part/{short_grip,short_haft,long_grip,long_handle}.length,reach:2–5` give
short weapons 0 or +0.25 and long weapons 0 or +0.5.
`Wd/found_base/{chest,fishing,mob,trade,strong_mob,boss}:4` supply the intervals below.

**D.** Add the indicated number to **every** applicable legacy radius, reach or length. These are input
endpoints without other attributes. They do not imply every drop combination occurs.

| Base | No bonus part | Sword/dagger long grip | Hammer/ultra long handle |
|---|---:|---:|---:|
| ×1 | 0 | .25 | .50 |
| Chest, fishing, mob, trade ×.98–1.03 | −.06 to .09 | .185–.3475 | .43–.605 |
| Strong mob ×1–1.04 | 0–.12 | .25–.38 | .50–.64 |
| Boss ×1.02–1.06 | .06–.18 | .315–.445 | .57–.71 |

**V.** `Targets.reaching:25–34` uses actual entity interaction range minus 3 with a 0.5 floor on resulting
range. It makes no creative deduction. Display size is independent. `W/Sizes.wanted,factor:35–59`,
`mods/weapons/src/client/J/weapons/client/WeaponModels.of:118–155`, `Wd/size/{large,great}:1` and the types
above give hammer ×1.35, Gravemaker ×1.451, ultra ×2.685 before further size overrides. These are scale
factors, not blade lengths.

### Legacy resolution and the heavy trace

**V.** `SwingTimer.length:43–45`, `C/api/Attack.hitTick:175–179` floor the earlier of hit fraction × duration
in ticks and the cap, minimum one. `Swings.attackUnmeasured:244–303` charges heavy at start.
`L/ClientSwings.hit:490–515` samples once, sends the aimed ID first, then nearby visible swept targets by
distance, even an empty result on miss. `net/HitsMessage.MOST:19` caps IDs at 64.
`Swings.hitsUnmeasured,arrived,tick:374–428,539–540` checks identity, timing, prior answer and step. It stores
server eyes and look on receipt. An early list can wait until one tick before impact.

**V.** `Swings:71–90,668–708,723–752` (strike, canHit, pingTicks) allows ±min(5,3+p) ticks where p is
ceil(latency ms / 50), capped at 5. The server inflates each target box on every axis by
`.75 + min(3, displacement since xOld/yOld/zOld × p)`. Non-swept targets also need a look ray against their
box +0.3. `Targets.visible:97–121` accepts eyes inside or a clear ray to nearest, center or near top.

**D.** At speed 0.8 ultra heavy lasts 45 ticks and checks at 7. With long handle and ×1.06 it tests 5.31 from
eyes. On axis a stationary enemy face just inside 6.06 can pass the server shape test, or just inside 9.06 at maximum inflation.
Those last two require an ID already supplied. The ordinary area query still stops at 5.31. A rejected step
loses the hit and keeps the cost. At 60° a plain 3-block arc can center its band 5.196 vertically from eye
height at its rim. A 210° arc admits a narrow target 15° behind the shoulder line on either side.

**H · review 4.5 live phantom hits unproven.** A husk reddens beyond the tip or behind the swing. The first
loss is selecting an eye shape without any weapon transform. A longer visible ultra may reach a centered
dummy. That does not validate the whole sector. Authored performance should supply the edge or hammer faces.
Shared runtime should replay a thin target at radius 3.4, bearing 100° in ultra light 1 and a control on the
steel. Compare nearest rendered metal at hit time and over the full stroke. For the separate latency risk,
move the target sideways between list and validation at p=0 and 5. Log ID source, old/current boxes, inflation
and verdict. Replace inflation with bounded history only after checking ordinary moving hits. Combat policy
owns the history limit.

**H · pair risk.** A short offhand may hurt at the main weapon's distance or miss a target outside the main
attribute query. The first loss is one shared shape/list for two weapons. Contrast equal swords with long
ultra plus dagger where legal. Put one thin target by each hand, then reverse the stacks. Log each ID list and
each hand's damage. Authored performance owns two tracks. Combat policy must specify whether the finish earns
one blow or two.

## Sword graph from accepted input to contact

**V · review 4.2 and 4.5 confirmed for these timings and length.**
`E/PlayerMoves.go,begin,ask:258–288,291–344` tries continuation and otherwise calls `E/Wish.of,length:52–94`.
`E/Weaving.begun:205–230` also calls Wish. It subtracts the creative modifier and 3, using swapped attributes
for a paired offhand. The scale is (longest local Z on that side anywhere in the plan + excess) / longest Z,
or 1 for a nonpositive tip. `M/Ask.Ask,length:40–49` clamps to 0.1–4. `M/Plan.side:102–107` takes the thrown hand, off
track or main by default. `M/Run.edge:356–367` multiplies **all** local Z values. A +.18 sword moves the start
as well as the tip (D, .20/.55/.90 → .24/.66/1.08). A +.445 sword ends at 1.345.

**V/D.** First columns are authored ticks and steps from `D/graph/<file>.nodes,edges`. Speed 1.6 gives factor
1 at clock 12.5 (`M/Timing.of,strike:24–60,84–86`). Z columns are derived peak forward coordinates relative to
stationary feet, yaw and pitch zero, before thickness. S = sword, H = sword_heavy, P = passing_cut. Path lines
are `D/path/sword.tracks.main` except P uses `D/path/passing_cut.tracks.main`.

| Node | Graph lines | Active local + clip offset | Step Z | Path lines | Z base | Z +.18 | Z +.445 |
|---|---|---|---:|---|---:|---:|---:|
| wrath | S 2–14 | 3.2–5 + 0 | .7 | 16–25 | 1.469 | 1.643 | 1.900 |
| middle | S 4–24 | 3.2–5 + 8 | .6 | 48–57 | 1.226 | 1.394 | 1.644 |
| high | S 4–35 | 7.2–9 + 21 | .9 | 114–123 | 1.565 | 1.739 | 1.999 |
| shoulder | H 2–14 | 3.2–5 + 60 | .9 | 238–247 | 1.550 | 1.724 | 1.981 |
| pass | P 2–15 | 6.6–9.2 + 0 | 3.2 | 30–41 | 1.271 | 1.445 | 1.700 |

**D.** Reproduce at .0001 tick spacing, including start and excluding end. Interpolate grip linearly and
normalized quaternion by shortest spherical interpolation. Maximize `grip.z + scaledZ × (1 − 2(qx² + qy²))`
over the segment endpoints (`M/Track.Key.turn,Pose.point,at:58–71,142–150`). Rounded samples, not continuous
bounds. Pass's 2.5 picks a body to pass (`T/Pass.find:53–75`). It is separate from the blade. For a fully
accepted straight wrath step, +.18 puts the centerline at 2.343 from start vs 2.169 plain. At half and zero
travel the extended figures are 1.993 and 1.643.

**D · disputed hit.** At wrath 4 (`D/path/sword:20`) the tip goes from (−.291,.853,1.463) to
(−.277,.894,1.638) with +.18. Center a stationary .02 cube at the latter point. Even the nominal peak plus
.065625 misses its near face at 1.628. The extended edge intersects it. H repeat in clear space with a fixed
root and an eligible enemy. If the final metal misses, reject the hit. Repeat just inside the nominal edge. At
speed 1.6 a light link can open at 6.5 and enter middle at 8, making its first active time 11.2 (D,
`E/Rules.open,link:16,25–51`). Stop at 7 and require no second contact.

**V.** `E/Engine.register,tick,after:50–54,211–242` moves before sweeping on the server.
`T/Stride.go,keep:98–115,133–146`, `T/Distance.of,reach,part:14–82` can shorten a step. Default spacing uses
70% of the shortest sampled forward reach, including scale, without pitch. Middle and pass specify .9. A
resolved pass skips keep. Therefore changing reach can change the step too (D).
`T/Travel.move,turned:44–63,144–178` takes the resulting position. Turn limits use the previous local tick.
Ordinary sword yaw and pitch each get 20° per permitted tick through the window ending at 3 (high 7, pass 4).
Pass also has a face phase that retains pitch.

**V.** `M/Footing.at:9–13`, `M/Stand.world,toward:15–44`, `M/Run.pose,world:321–354` interpolate feet, wrapped
yaw and pitch. Transform grip-local points into body space (+X left, +Y up, +Z forward), reflect body X for
left main, pitch about shoulder height 1.23, then yaw and translate. Default tilt limit 45°, high and shoulder
40° (`M/Graph.SHOULDERS,Node.CODEC,CODEC:41,439–441,558–559` and graph lines above). D control at +80° pitch,
zero yaw, a point one forward at shoulder height ends at Y .523, Z .707 for wrath and Y .587, Z .766 for high.
Mirroring flips X alone.

**V.** `E/Course.tick,sweep:142–185,255–320` intersects each active interval with the elapsed tick and
roll/end cutoff. `Ht/Sweep.pieces,first,fastest,closest:135–165,182–263` splits at timing and track keys. It
bounds motion, finds nearest polyline-to-box distance and advances by clearance divided by a relative speed
bound. It accepts radius **plus** 1/64. D sword clearance .05 + .015625 = .065625. This is an acceptance margin even
at rest. `Ht/Sweep.find:34–74` takes the first touch per candidate, projects onto the box and checks a ray
from eyes there. A blocked first touch is discarded for that call.

**V.** `Ht/WorldField.near,clear:23–64` queries four extra blocks for moving candidates.
`Ht/PlayerStrikes.aims,looksAt:51,134–146` requires swept eligibility or an attackable look target and checks
the border. Here .3 box inflation and +.75 range qualify aim only.
`T/Past.target,back,moves,delay,look:25–36,64–150` can rewind visible living non-player, non-Immovable targets
up to four ticks (rounded latency / 50), nearest 32 within an 8-block expansion. Otherwise it translates
today's box back by previous motion unless over 4. `M/Target.at,shift:13–21` slides the first box by center
displacement between endpoints.

**H · shared runtime and combat policy.** A sidestepping mob appears hit in empty air. First distinguish
intentional rewind from a bad edge. Past selects a different time. A player is a control. Cross the same thin
box laterally at 0 and 200 ms, then teleport over 4. Log history index, both boxes and contact time. Require
intersection at the declared time. A changing pose can also change box size. Compare a crouch against a rigid
translation before deciding whether to interpolate extents.

## Aveline's alternate routes

**V · review 4.1 confirmed, 40 graph files.** `B/attack/MoveAttack.ENGINE,next:40,77–116` uses the driver when
combat is installed. A failed start returns false.
`M/creature/CreatureMoves.start,Creature.strike:31–45,64–79` sets lengths to 1 and uses mob handedness. For
first, cut sweeps local 12.2–15 at zero tilt (`Bd/slop_combat/graph/aveline/first:7–60,255–265`,
`Bd/slop_combat/path/aveline/first.tracks.main:1`). `Ht/WorldField.near:23–44` excludes server players for creatures.
`E/Engine.Active.swept, finish:91–95,253–264` and `Ht/Late.swept,judge,meets,strike:64–80,99–176` keep those
sweeps for players within 128, wait for their delay, retest current motion against saved footing, recheck
ability and spend blow/player once. Abnormal finish drops pending work.
`B/attack/MoveAttack.pastOthers,ended,Doer:250–331` keeps the boss's own damage pause. Its once groups
suppress sibling blows after success, e.g. both legs (`Bd/boss_fight/aveline:1397–1402`) or pass and body
(2773–2778).

**V.** Without combat, `B/attack/MoveAttack.plain,act,sweep:354–394` uses scheduled hits (first at 14), a boss
box expanded vertically by 1 and horizontal sectors to victim positions
(`B/attack/MoveSettings.Plain.meets:283–289`, `B/attack/Attack.victims:316–325`). No steel or terrain test in
that selection. Each row cites `Bd/slop_combat/graph/aveline/<move>.nodes.stroke.blows` and one corresponding
`Bd/boss_fight/aveline` stroke's `plain` reach/full degrees. S scythe blade and W whole scythe radius .35, T
butt .12, B body .4, L leg and C claw .25, F furrow .27 (separate threat). Add .015625 for graph acceptance
only. See `mods/bosses/art/scripts/aveline_fight/bake.mjs:27–44,115–136` (EDGES, LIMBS, baked).

| Move | Blow and surface | Graph lines | Plain | Fight lines |
|---|---|---|---|---|
| anchor | right_leg L, left_leg L | 791–811 | 5/360 | 1384–1415 |
| answer | cut S | 238–247 | 5.5/150 | 157–175 |
| bows | far_bow W, near_bow W | 592–612 | 10.5/235 | 2914–2934 |
| cross | cross S, body B | 446–466 | 9.9/150 | 2790–2815 |
| dragged | low S, wide S | 640–660 | 7/360 | 1637–1656 |
| fall | fall W | 568–577 | 14/30 | 2401–2419 |
| first | cut S | 256–265 | 6/150 | 88–106 |
| fullmoon | circle S | 280–289 | 6/360 | 673–691 |
| halo | ring S, claw C | 377–397 | 8.0/360 | 2974–2992 |
| halo_again | ring S, claw_again C | 455–475 | 8.0/360 | 2996–3015 |
| hang | fall W, torn S | 1083–1103 | 14/30 | 2646–2667 |
| harvest | hook S, blow S | 742–762 | 6/150 | 2011–2045 |
| hook | lands S, hook S | 670–690 | 13.9/40 | 2457–2475 |
| leap | verdict S | 574–583 | 8/40 | 1077–1097 |
| leash | drag B, bend W | 968–988 | 9/60 | 1232–1258 |
| long_leap | verdict S | 598–607 | 10/40 | 1156–1176 |
| measure | left S, right S, held S | 520–551 | 7/270 | 436–456 |
| minds_claw | claw C | 522–531 | 5/60 | 1929–1950 |
| minds_cut | cut S | 190–199 | 6/150 | 1907–1925 |
| moon | circle S | 322–331 | 5/360 | 360–378 |
| own_answer | cut S | 238–247 | 5.5/150 | 2167–2185 |
| own_first | cut S | 256–265 | 6/150 | 2097–2115 |
| own_measure | left S, right S, held S | 520–551 | 7/270 | 2238–2258 |
| parting | pass W | 430–439 | 6/120 | 600–618 |
| pass | pass S, body B | 416–436 | 10.5/150 | 2762–2786 |
| pendulum | far_bow W, near_bow W | 592–612 | 10.5/235 | 2851–2870 |
| phrase | hook S, claw C, cut S, wrong_hand C | 786–828 | 5/150 | 1470–1501 |
| plunge | plunge S | 244–253 | 11.1/40 | 2702–2722 |
| quarrel | blade_before S, claw_behind C, blade_behind S, claw_before C | 390–432 | 5.5/360 | 1720–1749 |
| raked | claw C, rake C, furrow_1 F, furrow_2 F, furrow_3 F, furrow_4 F, furrow_5 F | 467–542 | 9/130 | 1810–1840 |
| reap | pull S | 322–331 | 5.5/200 | 299–317 |
| ring | first S, second S | 934–954 | 7.7/360 | 2515–2534 |
| row | row S, again S | 610–630 | 10.9/150 | 2287–2306 |
| shaft | butt T | 161–170 | 5/40 | 230–248 |
| shears | shears S, across S | 622–642 | 13.9/120 | 2583–2602 |
| split | split S, tear S | 862–882 | 7/50 | 1314–1340 |
| throw | out S, back S | 460–480 | 13.9/50 | 2344–2363 |
| verdict | verdict S | 568–577 | 6/40 | 998–1018 |
| waltz | low S, wide S | 472–492 | 6/360 | 518–537 |
| wrong | cut S, wrong_hand C | 365–385 | 6/150 | 1557–1576 |

**H · review 4.5 terrain risk confirmed in selection, live damage unproven.** A horizontal cut can cross a
corner even with a clear eye ray. The first loss is testing sight at a point instead of the swept surface.
Plain Aveline can even select through a full wall. Control with open ground and a wall covering the eye ray.
Then leave the eye ray clear and place a corner in the incoming edge. Repeat with first in both installations.
Log earliest solid and victim times. Shared runtime should sweep against block collision shapes in the same
pieces, including the shaft from grip to edge. Combat policy should give ties to solids and end that stroke
there. Presentation should show a stopped weapon. For standalone bosses use the same compact geometry through
core or restrict the fallback to a tested smaller volume with obstruction checks. Preserve independent
loading.

**V.** Aveline’s `throw` uses main without a throw declaration (graph 56–485). `M/Plan.flies:96–99`,
`E/Course.release,sweep:211–226,262–280` and `Ht/Sweep.find,stopped,free:59–118` bypass sight for locked
throws and check four grip chords per interval. Unlocked throws preflight grip and edge rays at release or
stay held. H test a post grazing only the tip vs blocking the grip. Shared runtime owns swept width here too.

## One victim per intended blow

**V · review 4.7 confirmed with limits.** `M/Graph.problem:597–616` rejects repeated blow IDs.
`E/Course.tick,follow,sweep:31,142–207,273–320` sorts by time then victim ID within the sweep. It records
blow/ID before calling strike, even on refusal, and caps distinct IDs at 16. A link resets these sets and
increments action. Landing continues the action (`M/Run.linked,landed:164–179`).
`E/Engine.Active.strike,victim:84–103` resolves the entity and `T/Sync.met:127–140` sends contact with
node-relative time, victim, point and hurt flag.

**V.** `Ht/PlayerStrikes.State,strikeUnmeasured,body:64–113,162–229,292–294` checks attackability and weapon,
refreshes attributes, sets attack strength to 10000 and runs Player.attack under hand, HitShare and OneBlow
context. `C/mixin/PlayerMixin.slop_combat$onlyOnceASwing,slop_combat$damageOfTheAttack:27–55` checks
firstAttack at entry. `Ht/Strike.firstAttack,damage,unprotected:95–104,145–175,220–238` deduplicates by
action's blow and body ID, maps dragon parts to parent and temporarily clears hurt protection. A successful
call with health plus absorption loss signals HIT and adds declared mob stagger. Contact alone cannot prove
that. `E/PlayerMoves.Body.begins:510–524` spends heavy stamina at start (default 20), even on a miss.

**V.** `M/Graph.Blow.share:314–320` equals damage factor. `Ht/Worth.atOnce,add,of:14–33`,
`Ht/Strike.once,enchants,wearLater:106–131`, `C/mixin/PlayerMixin.slop_combat$push,$enchant,$tire:106–141` and
`Ht/PlayerStrikes.tick:313–329` cap each share at one for push and exhaustion, accumulate enchants per victim
starting immediately and wear per side once per qualifying blow, deferred to end or action change. Impacts
merge per victim/action/tick. Legacy creates a Blow per striking hand. It suppresses repeated bodies within
that hand, allows the other hand, tracks later cooldown by UUID and wears once per hand
(`Swings:619–707,758–760,890–978`, strikeAll, body, Blow.firstAttack, wear, damage).

**V/D · review 4.7 forwarding confirmed, duplicate boss health loss unproven.**
`B/entity/BossPart.hurt,skipAttackInteraction:23,84–106` forwards player attack to the boss.
`B/entity/Boss.struck:1455–1471` scopes the part name. Reentry encounters the same firstAttack set. Two parts
normally spend two candidate IDs but only one owner attack. Yet `E/PlayerMoves.Body.strike:461–477` unwraps
only dragon for Combos.hits. `E/Weaving.struck:283–287` passes the original part to
`ability/Deeds.hit,apply:55–68,81–94`, which skips a nonliving victim for target effects. Passing cut declares
no such effect. A missing stock ability proc is unproven.

**H · shared runtime and combat policy.** A part can crowd out a sixteenth enemy or miss combo credit. Owner
identity arrives too late at attack reentry. Replay parent plus two parts vs parent alone, then two named
blows, both hands and a perfect block. Log candidate, part, owner, attempt, loss, stagger, proc, wear, impact
and combo separately. Reserve (attacker, action, intended blow, owner) before the cap and callbacks. Keep
first part/time/point. Spend blocked attempts too. Group simultaneous surfaces explicitly. Give independent
blows separate IDs. Test four quarter blows against one full hit. Equal wear can hide four stagger awards.
Budget stagger separately if totals diverge.

## Can one path serve both?

**V · review 4.5–4.6 confirmed for transforms, visual mismatch unproven.**
`M/net/RunMessage.of,run:144–146,164–169` carries lengths and mirror. `M/Seen.at:206–216` uses Run.world.
`L/pose/MovePoses.drawing,there,holdItem:512–573,586–602,619–645` samples grip and unit axes on normal-scale
runs with history. It turns and translates the item around its model grip. `L/pose/ItemGrip.of:61–90` uses
outline or diagonal. No matching Wish stretch there. `L/pose/MovePoses.pose:464–489` still blends and solves
after sampling. `pose/Stance.mended:157–180` can offset fist and weapon.
`clip/Playing.joined,into:217–245,254–260` aims to finish entry before contact.

**H · proposed.** A reach roll can buy damage without buying metal at Wish.length. A late blend can shift the
active hand after `MovePoses.there`. Compare identical parts at ×1 and ×1.06, then a clean start vs a late correction. A
bigger model can instead miss where it visibly cuts. Keep the compact path for rigid items. Authored
performance should bake grip, support socket and inset cutting segments or hammer faces from one source.
Require radius plus tolerance to fit the visible surface. Remove stat stretch for converted profiles. Prefer
visible equipment length over automatic travel (review 4.5 travel proposed, see `docs/combat-moves.md:34`).
Preserve saved rolls. Combat policy needs an approved mapping before conversion.

**H · proposed alternative.** A gameplay skeleton can follow changing limb chains but adds server pose and
blend work and still needs item calibration. Prefer a hybrid only for deforming claws or changing grips that
fail the rigid test. Bake just their required transforms. Shared runtime owns phase, accepted root, pitch,
mirror and any correction moving live steel. Presentation fits free joints around locked sockets. First person
can reframe. Validate graph, item, path and clip as one revision at reload. Keep old packs explicit and roll
back the whole revision. A same-item swap can retain stale reach (`E/PlayerMoves.Grip.holds,Body.able:85–103,450–453`,
`M/Run.linked:164–167`, `Swings.holds:578–590`). Swap long to short in place vs another slot before contact.
Shared runtime should compare accepted and current profiles. Invalidate changed geometry, ignoring ordinary wear.

**H · exit test.** Replay the table at normal and double speed on a dedicated server. Capture final
third-person metal on owner and observer with effects off at matching phase. Repeat mirrored, slim, shield,
±80° pitch and 100/50/0% step. Log grip, both ends, nearest surface and signed gap at first contact. Require
zero accepted hits outside steel or after a solid. If a live socket cannot stay attached through correction,
test the hybrid before rollout.

**V · review measurement limits confirmed.**
`mods/combat/src/test/J/combat/impl/clip/DrawingTest.through,fistsAndWeaponsAreWhereTheRunHasThem:144–205`
compares mirrored poses and a 16-pixel probe. `testbed/src/test/J/testbed/MoveSamples.play:121–137` reads
legacy lights. `mods/bosses/art/scripts/aveline_fight/check.mjs:25–56` checks sampled pose and metal corners
against edges. The reverse containment test is missing. Review maxima unproven here.

**V.** `mods/combat/src/gametest/J/combat/test/StrikeGameTest` uses a husk with HitPauses in
`aBossWithAPauseForEachPlayerTakesEveryBlow:550–565` and husks in
`eachMomentOfABlowShowsOnceOnEachVictim:601–615`. Neither setup proves BossPart behavior.

**R.** `python3 testbed/film/test_combat.py` exited 0 with bytecode writes disabled.

```text
................
----------------------------------------------------------------------
Ran 16 tests in 0.670s

OK
```
