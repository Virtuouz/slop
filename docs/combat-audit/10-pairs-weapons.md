# #772 · Pairs and weapon trials

Source commit `fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099`

**Derived · question 4.5.** Yes for a grounded cut and a quick directional pair.
Both can use the same graph, movement and sweep. The first missing piece for two
eligible ultras is a pair profile. The first missing piece for a damaging dagger
roll is a way to start an attack from the evade itself. Changing grip solves neither.

**Hypothesis · review §6 unproven.** A player may call a pair broken because
it still looks like a generic swing. No inventory, server settings or live trace
identify which gate the playtest reached. A universal Featherweight failure
does not follow from this tree.

Labels cover the following paragraph or table. **Verified** means source or data.
**Derived** means a consequence under the stated conditions. **Hypothesis** includes
expected symptoms and proposed designs or experiments. Review verdicts refer to
§6 and the related routing, contact and defense claims in §§4 and 7.
No game result or visual measurement is implied.

Path prefixes expand recursively.

- `J` = `java/io/github/virtuouz/slop`
- `C` = `mods/combat/src/main/J/combat`, `I` = `C/impl`, `M` = `I/move`
- `P` = `mods/combat/src/client/J/combat/client/pose`
- `W` = `mods/weapons/src/main/J/weapons`, `K` = `core/src/main/J/core`
- `D` = `mods/combat/src/main/resources/data/slop_combat/slop_combat`
- `B` = `mods/weapons/src/main/resources/data/slop_weapons`
- `A` = `mods/combat/src/main/resources/assets/slop_combat/slop_combat/animation`
- `T` = `mods/combat/src/gametest/resources/data/slop_combat_test/slop_combat`

## 1. Two Featherweight weapons

### Can both fight?

**Verified · confirmed.** The stock melee registrations are sword, dagger, hammer
and ultra greatsword. There is no separate plain greatsword in this set.
See `W/impl/WeaponItems.java` register 25–46 and `B/tags/slop_weapons/weapon_type/any.json`
values 1–10. In `B/slop_combat/weapon/{sword,dagger,hammer,ultra_greatsword}.json`
items/moveset/priority 1–5 each, the first three map to their names in
`slop_combat`. The ultra maps to `slop_weapons:ultra_greatsword`. All use priority 10. Explicit matches work even without positive attack stats
(`I/data/Assignments.java` choose/match 31–60).

**Verified · confirmed.** The following decisions happen before animation.

1. **Roll versus use.** `W/impl/WeaponRoller.java` effectsFor 59–85 filters
   one-handed rolls by original two-handed status, casting, availability and type.
   `C/SlopCombat.java` onInitialize 42–48 supplies that status through
   `I/dual/Dual.java` twoHanded 90–97. Featherweight sets `one_handed` and names
   the any tag. Giant's Grip has weapon scope and one-handed behavior.
   See `B/slop_weapons/effect/featherweight.json` 1–7 and
   `B/slop_weapons/gem/giants_grip.json` 1–7. Both can apply to the ultra.
2. **Evaluate each stack.** `W/SlopWeapons.java` onInitialize 18–22 registers
   `W/impl/Weapons.java` oneHanded 286–318 via `K/api/combat/DualWield.java`
   oneHandedWhen/madeOneHanded 40–47. Empty, casting, broken or combat absent
   returns false. Broken means damage at least max on a damageable item
   (isBroken 125–128). An available rolled effect suffices. Otherwise inspect
   compatible gems only up to min(rarity slots, configured slots per weapon).
   See `W/impl/gem/Gems.java` kind/slots 53–76 and `K/api/gear/GearEffect.java`
   unable 29–47. This query does not consume a player-wide gem allowance.
3. **Check real hands.** `I/dual/Dual.java` of 99–129 reads selected inventory
   and offhand directly. Empty hands, usable offhand (use animation other than
   NONE), disabled offhand, missing moveset, item opt-out or ALLOW veto yield
   NONE. `C/api/Movesets.java` of/held 26–46 applies moveset and hand overrides.
   A true one-handed component or the rule above clears that stack's two-hand flag.
   `W/impl/TwoHanded.java` blocksOffHand/register 19–39 separately limits
   offhand use based on the main item. It does not choose the combat pair.
4. **Check remaining weight.** With DEFAULT permission, each still-two-handed
   moveset needs sufficient player grip. Either failure yields TOO_HEAVY.
   TRUE bypasses this last check. Grip starts at 0 and the omitted requirement
   defaults to 1 (`I/dual/Dual.java` grip 70–79, held 177–184,
   `C/api/Moveset.java` grip 76–78). `C/api/DualWielding.java` of 92–95
   exposes just the optional pair. The reason for an empty result is lost here.

**Derived · confirmed.** Assume stock settings, both modules, enabled melee items,
DEFAULT permission and zero grip unless specified. U means ultra. F and G mean a working
Featherweight roll or Giant's Grip in the first allowed socket.
`B/slop_combat/moveset/ultra_greatsword.json` two_handed 1–4 is true.

| Main / off | Dual.of | What the next ordinary attack selects |
| --- | --- | --- |
| Plain U / plain U, F U / plain U, plain U / F U | TOO_HEAVY | Main alone |
| F U / F U, G U / G U, F U / G U | Pair | Guessed legacy pair |
| F U / broken F U or U with its only G removed | TOO_HEAVY | Main alone |
| F U / sword or sword / F U | Pair | Guessed pair, animation depends on order |
| F U / shield | NONE | Main alone |
| Plain U / plain U with player grip 1 | Pair | Guessed pair |

**Derived · counterexample.** A broken item loses the Weapons exception.
It is not universally excluded by Dual. Sufficient grip still passes, as can a
naturally one-handed weapon. Removing G while F remains also leaves a pair.

**Verified · confirmed, limited precedent.**
`testbed/src/gametest/J/testbed/TwoHandedPairGameTest.java` weapon 41–60,
theEffectOrTheGemEachLetsAHammerPair 83–110 and takingTheGemOutEndsItWhileHeld
135–150 construct epic stacks, check hammer/sword both orders, two gem hammers
and gem replacement. They do not establish two ultra contacts or a rendered pose.

**Hypothesis · proposed isolation.** Combat policy owns eligibility.
On a dedicated server repeat the table with that fixture and one observer.
Log actual registry IDs, grip, slot limit, broken flag, each oneHanded result,
effective twoHanded, ALLOW and raw Dual.Result on server and local client.
For a silent offhand compare one F with two. If two valid rolls still give no
pair, stop at the first disagreeing gate. Do not lower the grip requirement.
If paired, press twice and check for an OFF strike before judging the picture.

### Which profile, which attack, which picture?

**Verified · confirmed.** `I/dual/Dual.java` style/match 192–248 tries a
config style or referenced file first. A missing reference falls through.
Config ties keep the first most specific match (`I/dual/Overrides.java` pair
199–212). Data matches ordered hands by summed item/tag/moveset scores 2/1/0,
then higher priority, then smaller resource ID by compareTo.
See `I/data/DualEntry.java` Side.match/CODEC 40–72. The synthetic pair ID
encodes the two items, not which style won. The woven set takes style.moves
and speed is average hand speed times style speed (`I/dual/Dual.java` of 131–174).

**Verified · confirmed.** `I/dual/DualSettings.java` DEFAULT 25 has no pair
overrides. No tracked stock file matches
`mods/*/src/main/resources/data/*/slop_combat/dual/*.json`.
The key is `dual` (`I/data/CombatData.java` DUALS 35, duals 112–117).
`T/dual/keys.json` main/off/light/heavy/moves 1–22 pairs golden hoes for tests.
`T/graph/keys.json` ways/one 2–34 demonstrates main at 2–4 and off at 8–10.

**Verified · confirmed.** Without a match, `C/api/DualStyle.java` constructors,
guess/at 106–139 yield main[0], off[0], main[1], off[1], both using main[2],
wrapping each list. Main supplies heavy and full combo. Heavy uses BOTH
(`C/api/DualWielding.java` Pair.hand 65–68). Guess omits moves.
`M/engine/Weapon.java` of/whole 25–45 picks pair before main, then requires
a plan for light and every named heavy. It never retries solo graphs for a pair.
`I/Swings.java` attackUnmeasured 222–242, strikeAll/strike 619–655, 677–699 use the
legacy pair if no graph wins. Both hands can strike from one attack shape
and candidate list, with hand-specific modifiers and offhand swap.

**Verified · confirmed.** `mods/combat/src/gametest/J/combat/test/SwordGameTest.java`
everySwordHasTheComboAndAPairStillSwings 267–298 expects the legacy route.

**Derived · first loss.** Even two graph swords revert to swings. Two ultras
get the main circle together on click five instead of the solo directional
finish. Neither grants independent blade arrival times. An unreadable style
can lose to guess. A readable style with a missing heavy plan loses even its
valid light graph but keeps its legacy attacks. `I/data/CombatData.java`
missing 87–110 already reports missing plans. Distinguish omitted heavy
(no graph heavy input) from a named missing plan (whole graph route lost).

**Verified · confirmed with qualification.** A legacy drawing is a separate
lookup. `P/Animations.java` of 51–68 needs drawings enabled and the **main**
moveset's animation set. For a pair it requires the nested pair section.
`I/pose/AnimationSet.java` read 210–222 returns null for that field if absent.
`A/hammer.json` pair 458, 506, 689, 870, 981 and `A/sword.json` pair 466,
505, 688, 869, 980 have it. In
`mods/weapons/src/main/resources/assets/slop_weapons/slop_combat/animation/ultra_greatsword.json`
ready/light/heavy 1–1236 there is no pair. There is no stock dagger set in A.
`P/PlayerPoses.java` tick 313–339, swing 462–482, shown 714–731 still allow computed
hand poses. `P/ThirdPerson.java` arms 311–353 turns shoulders and aims arms.

**Hypothesis · proposed experiment.** If two attacks register but the big
weapons lose their drawn body motion, reverse F ultra/sword. Expect the same
eligibility but a sword drawing only with sword leading. Log style source,
moves, plan errors, hand, Animations.of and actual clip on both clients.
Shared runtime owns route diagnostics. Authored performance owns coverage.
A nested ultra pair drawing alone would also affect ultra/dagger. It cannot
supply a unique two-ultra contact plan.

### Can the pair persist too long?

**Verified · confirmed gap.** `I/Swings.java` holds/stillSwinging 578–598
and `M/engine/PlayerMoves.java` Grip 84–104, Body.able 450–453 compare slot
and item types. Body.begins 509–517 saves the pair. `M/hit/PlayerStrikes.java`
strikeUnmeasured 162–180 checks for an empty striking hand on that pair.
A new press resolves Weapon again (PlayerMoves.press/go 205–215, 258–280).

**Hypothesis · unproven stale hit, proposed R08.** Replace the offhand F ultra
with the same ID plain just before the fifth hit, then repeat with a different
ID. Also remove the only gem between two graph blows in the future profile.
A fresh lookup can fail while the stored pair passes holds. Log eligibility,
action, pending contacts and damage. Shared runtime should revalidate both
hands' effective qualification and profile before pending work. Combat policy
should cancel invalid remaining blows and enter a legal catch. Keep committed
damage. Ordinary wear that leaves the profile valid must not cancel the attack.

## 2. What stays the same

**Verified · confirmed.** These are reusable graph capabilities. Legacy swings
use the separate shape route above.

| Stage | Evidence and boundary |
| --- | --- |
| Choose | `M/Graph.java` Input/From/If 46–78 and Link 210–224 allow situation-based starts, light/heavy links and a hurt condition. `M/Run.java` begin/steer/linked 118–167 take the first matching entry and prefer lateral keys. step 241–250 picks pass, steered, entry or default travel. Steering alone changes displacement, leaving the node and clip intact. |
| Time | `M/Timing.java` of 24–57 separates active and rest time as speed changes. `M/engine/Rules.java` open/link 25–51 tests a press separately from starting the successor at or after the end. `M/engine/Course.java` tick/follow 141–207 partitions a tick and clears hit history on a link. |
| Move | `M/Graph.java` Place/Turn 123–160 and Node 351–380 describe cumulative local steps (left, up, forward), turn limits, spacing and passes. `M/travel/Stride.java` go 98–121 requests movement, applies constraints, calls body.move and records shortfall. |
| Draw | `I/clip/ClipCompiler.java` compile 44–85 makes main/off paths from blade_r/blade_l and separates optional own view. `M/Plan.java` of 20–57 checks path, duration and blow tracks. `P/MovePoses.java` drawing 502–545 can still use just the hands if a client clip is missing. Track success alone cannot prove full-body coverage. |
| Hit | `M/Graph.java` Blow 293–348 names interval, track, edge, radius, damage, stagger, interrupt and cue. `M/engine/Course.java` sweep 255–315 clips each interval, orders contacts by time then victim and remembers blow/victim. `M/hit/Sweep.java` find/first 34–74, 182–204 tests a moving edge against moving boxes. |
| Pay | `M/engine/PlayerMoves.java` Body.begins 488–524 charges a heavy on start. `M/hit/Strike.java` once/enchants/wearLater/damage 106–130, 145–174 shares some secondary effects and wear. A damaging mob hit uses the blow's full stagger. `M/Graph.java` Blow.share 314–320 returns damage. |
| Report | `M/net/RunMessage.java` record 40–61 carries move, action, node, entry index, steering, speed, both lengths, mirror and feet. |

**Hypothesis · proposed common rules.** Keep that pipeline. Combat policy sets
cost, commitment, direction cutoff, defensive priority and allowed exits.
Shared runtime validates equipment and inputs, advances one clock and resolves
travel once. Guard on acceptance cancels pending voluntary work, including
unspent contacts, without undoing damage or paid costs. Tie awards to action,
blow and victim owner. Authored performance supplies load, plant, grip, edge,
braking and recovery. Presentation may frame first person separately and play
confirmed cues. Require the same contact results with effects off.

**Verified · confirmed risk boundaries.** `M/engine/Wish.java` of/length 54–94
and `M/Run.java` edge 356–367 scale local edge Z per hand. `P/MovePoses.java`
holdItem 619–645 places and rotates the held item. Sweep.find 59–62 checks
eye to contact for held weapons. Course.sweep 263–272 uses path stopping for
locked throws. `M/travel/Prediction.java` Known/told 53–70, 540–568, 609–627
can match on action and node or rebind by node while keeping predicted steering.
It separately corrects distance and passing.

**Hypothesis · unproven.** A longer invisible tip, a head through a ceiling
or a wrong-side pass would first diverge at length scaling, obstruction testing
or prediction matching respectively. Compare nominal versus bonus reach on
a thin target, clear versus low ceiling with clear eye line, and matching
versus forced opposite steering on the same node. Record resolved feet, rendered
tip and server contact on owner and observer. Shared runtime should calibrate
reach to visible geometry, stop held sweeps at earlier solid contact and compare
accepted entry and steering before preserving prediction. Retain old pack
behavior until each opt-in profile passes. Reject incomplete new profiles in
validation with file, node, track and missing clip. Keep legacy controls.

## 3. Two large blades with their own motion

**Derived · confirmed capability.** A specific two-ultra profile needs no new
pair selector. `C/api/DualStyle.java` LIGHT/FIELDS 52–88 requires 1–16 legacy
light strikes even with moves. `M/Plan.java` side 102–108 maps ordinary
`off` to the second hand. `P/MovePoses.java` pose 461–489 detects that track.
`M/hit/PlayerStrikes.java` strikeUnmeasured/ofPair 162–180, 204–216, 241–250
applies the pair bonus times striking hand speed divided by pair speed.
At equal speeds and style speed 1, two damage factors of 0.5 each become
0.575 each at default bonus 1.15. Two stagger values of 10 still request
20 if both damage the mob. Neither number is measured health or bar gain.

**Hypothesis · proposed data and authored performance.** Start with
`B/slop_combat/dual/twin_ultras.json`. Match `slop_weapons:ultra_greatsword`
on both sides by items. Include playable legacy light and heavy and point
moves.light and moves.heavy to dedicated graphs. Use the native glTF workflow
(`mods/combat/art/README.md` drawing 3–7, 22–27). Bake both paths and body clip
under matching IDs. Author an outside low cut while the second point rises
clear of the head. Exchange sides over a planted step. Finish with two named
blows on separate tracks a beat apart. Split damage and stagger deliberately.
Check a narrow target on each side and then center. Count zero, one or two
actual crossings, inspect both grips and reject blade intersections in both
handednesses. Reuse the profile pattern for a future plain pair with its own
calibration. Do not assume identical blade lengths.

**Derived · code boundary.** This matches any legal pair of those items,
including grip-only. Side.match has no effect predicate. Combat policy needs
a new stack condition only if the owner wants a distinct F-only technique.
Likewise, different displacement by key works today. Choosing a different
lead-hand clip by direction on the same press needs a branch selector.
Defer both extensions until the simpler trial fails.

## 4. Greatsword on every swing, ultra as control

**Verified · confirmed.** The advances in the review are authored distances.
`B/slop_combat/moveset/ultra_greatsword.json` light 4–51 has two 210° arcs,
a radius 3.4 circle and a tall 42° arc with steps of 0.5, 0.5, 0.5 and 0.6
blocks. Only the fifth offers four two-block dashes. Heavy 52–60 is a 4.6
line with a 1.5 step. `C/api/Step.java` CODEC 13–49 separates distance,
timing and dash posture. `docs/combat-moves.md` Greatsword 326–353 describes
a separate technique. `W/impl/PackItems.java` register 16–65 allows a mod
pack to declare items before data loads.

**Hypothesis · proposed.** Preserve solo ultra footage before conversion.
Confirm which sword the owner means before changing that baseline. For a new
plain one, supply item registration or pack metadata, straight head/long handle
kind, tag membership, model, weapon mapping, two-handed moveset and graphs.
Adding a moveset alone cannot register an item. The missing repeated dash starts
in attack data. The fifth light is the counterexample. A legacy step on each
swing needs only data and matching motion. For contact fidelity give every
graph node, including heavy, a short advancing curve and a braking plant.
Alternate a low pass and high return. Keep the heavy's turn window early,
one late fast main edge, a long catch and a heavy link to a vertical cut.

**Hypothesis · proposed test.** Start three blocks out, touching, then against
a wall. Log requested and accepted displacement for every stroke. Remove the
wall next tick. No stored lunge, hilt damage or sliding support foot should
follow. Combat policy chooses spacing. Authored performance supplies a short
pivot. Shared runtime needs a shortfall-driven exit if that pivot must replace
the ordinary catch automatically. A steer key alone cannot detect a wall.

## 5. Dual daggers

**Verified · confirmed.** `D/moveset/dagger.json` two_handed/light/heavy 1–66
has three arcs, a line and a heavy line. Two daggers take the guessed route.
`I/Rolls.java` begin 214–273 spends stamina, cancels swings and moves, lowers
guard, sets protection and broadcasts a roll. `M/engine/PlayerMoves.java`
roll 414–422 forgets keys and combo. counts/go/ask 224–239, 284–288, 336–344
can retain a late request but wait for roll end. AFTER_ROLL 53–54 is 10 ticks.
`I/Swings.java` attackUnmeasured 230–241 also excludes busy rolls.

**Derived · confirmed.** A graph `roll` entry like the hoe fixture means
**after**. A roll alone cannot select that cut. Another limit is commitment.
With real tick windows 2–3, 4–5, 6–7, 8–9, `M/engine/Rules.java` COMMITTED/roll
18–19, 79–92 walks a tick-1 request to 3, 5, 7, 9. That is eight ticks or
400 ms at 20 TPS. An earlier roll_until can refuse it. This is synthetic.

**Verified · confirmed.** `C/mixin/RollPlayerMixin.java` slop_combat$rollKeepsDamageOff
18–25 turns protection into immunity except for bypass sources.
`I/Rolls.java` protects 131–142 includes ability untouchability too.
`I/RollCurve.java` protects 31–37 includes the last protected tick.
None of these tests identifies a qualifying hostile blow.
`mods/armor/src/main/J/armor/impl/trim/StepIn.java` register 41–57 offers
distance. `K/impl/combat/RollDashes.java` register/swing/tick 60–71, 88–121,
188–200 listens for rolls and swings and writes velocity independently of
`M/travel/Walk.java` go 127–163. PlayerMoves.Body.begins 524 emits SWING.

**Hypothesis · proposed split.** Data and motion alone can supply a dagger
pair profile, short lateral steer curves, two brief named cuts, low exit and
a pursuing link. Push from the outside foot, tuck, cut past with the lead hand
and bring the other through as the foot lands. Keep an empty exit on release.
For damage during the roll, shared runtime must dispatch the pair action at
roll acceptance, before generic cancellation discards attack context. Give
it one stamina charge, one movement owner and separate protected and live
intervals. Combat policy should permit an exit after a committed blow and
cancel later blows. Guard ends protection and pending offense.

**Hypothesis · proposed perfect dodge.** Record the first otherwise valid
hostile contact inside a narrower window before immunity rejects it.
Require this roll's protection and a unique source blow. Exclude allies,
self, environmental damage, other immunity and empty space. Spend one grant
per evade at the first legal exit on a directed offensive dash with its own
edge. No renewed immunity, homing or recursive grant. Fold any eligible
trim distance into that same constrained step. Defer simulating an alternate
undodged path. An early clean sidestep earns no dash under this proposed rule.

**Hypothesis · unproven double motion, proposed R07.** Roll through a target
without pressing attack. Compare a late press, empty roll, one timed hostile
hit and three simultaneous hits plus lingering damage. Repeat with trim into
a doorway. Log source, immunity reason, roll ID, hand hits, cost, velocity
writers and grants. Expect intended blade hits even without a press, one
payment, at most one dash, no dash on empty and no delayed heavy after guard.

## 6. Large hammer

**Verified · confirmed values, small appearance unproven.**
`B/slop_weapons/weapon_type/hammer.json` handle/attack_speed/size 2–10 already
selects long, 0.8 and large. `B/slop_weapons/size/large.json` factor 1 is 1.35.
`D/moveset/hammer.json` light/heavy 2–39 still selects two 3.2 arcs and a
3.5 heavy arc. Lights omit stagger (default zero, `C/api/Attack.java` 52–54).
Heavy specifies 22.5 versus 15 for `D/graph/sword_heavy.json` shoulder 6–15.
`I/Swings.java` Blow.damage 935–975 adds scaled stagger on positive loss to
a mob. These are base contributions, not a guarantee of a visible boss reaction.

**Hypothesis · proposed.** Repeated lights can leave the bar still. Compare
one unmodified light and heavy on the same open mob bar, logging loss and
Stagger.add. Combat policy can raise either value in data now. Enlarging the
model alone leaves the arc unable to tell head from handle. Authored performance
should fit the head and long shaft together, carry low, scoop, plant and brake
an overhead release. Try a short thick main edge across the head with all
major stagger on that blow. Use a flight landing node for a ground-only hit
(`M/Graph.java` Flight 227–244, `M/engine/Rules.java` landing 102–111).
A moving steerable charge held until release or automatic miss rebound needs
new policy transitions beyond PlayerMoves.input/due 189–200, 241–245 and HURT.

**Verified · confirmed limitation.** `I/clip/Drawing.java` held/onPath 76–95
and `I/pose/Stance.java` solve 373–400 target fists independently. For parts,
`mods/bosses/src/main/J/bosses/entity/BossPart.java` skipAttackInteraction
94–107 forwards player.attack to the boss. `C/mixin/PlayerMixin.java`
slop_combat$onlyOnceASwing 27–35 rechecks `M/hit/Strike.java` firstAttack 95–104 by blow
and body ID. `M/hit/PlayerStrikes.java` body 292–294 special-cases dragon parts.

**Hypothesis · duplicate payout unproven.** Forwarding can already suppress a
second parent attack. Compare haft only, roof clip, two parts of one boss and
two bosses. Expect zero, zero, one and two head payouts respectively. Trace
part, owner, blow, proc and bar separately. For hammer and solo ultra compare
support-hand separation at full and stopped travel. Shared runtime should
derive the second fist from one shaft socket if it drifts. Add a richer swept
shape only if a calibrated edge fails the head or shield clearance trial.

## 7. Sword with a free hand or a shield

**Derived · confirmed route, visual equality unproven.** A shield uses BLOCK
(`I/Blocks.java` isShield 219–221), so Dual.of excludes it. At equal stats
the lowered shield and empty hand both select `D/moveset/sword.json` moves
55–60. `D/graph/sword.json` ways/nodes 2–38 gives wrath → middle → high,
active at 3.2–5, 3.2–5 and 7.2–9 local ticks. Both keep shoulder heavy and
the separate passing cut (`D/graph/passing_cut.json` pass 6–15).
`D/path/sword.json` tracks 2–309 contains only main. MovePoses.holdItem
629–633 leaves the shield on its usual transform. Raising it changes the
experiment. PlayerMoves.may 217–222 rejects item use or raised guard.

**Hypothesis · proposed.** Keep one main clip, timings and steps. Film both
hands mirrored with the shield lowered. Overlay the edge in body space and
inspect elbow/rim clearance. If paths agree but the shield clips, first adjust
the support arm in the shared drawing. Only distinct carry poses need a
shield-aware pose choice. Sprint and air entries and light/heavy links are
data. An airborne return selected at link time or a common windup that turns
into a hold needs new combat policy and transition code.

**Verified · confirmed gap.** `I/Blocks.java` shieldHit/perfect 293–306,
425–434 signals and can stagger. PlayerMoves.register/ask 151–155, 336–344
retains timing, not the shield identity. Sword has no perfect entry.
`I/Blocks.java` raise 134–150 and `I/Swings.java` swinging 431–438 can refuse
weapon guard during offense. A timestamp cannot launch a held shield shove.

**Hypothesis · proposed.** Combat policy grants one shove instead of a quick
cut on a perfect shield defense. Shared runtime must capture the defending
item, cancel unresolved offense, and allow a shield face contact outside pair
damage rules. A plain off blow is rejected by PlayerStrikes 169–172. Author
a short brace and extension. Compare ordinary and perfect blocks while holding
through two hits, then repeat against a wall and an immovable boss. Require
one visible shove only on perfect, no second stagger award, no forced wall
penetration and no old cut returning. Presentation follows the accepted contact.
