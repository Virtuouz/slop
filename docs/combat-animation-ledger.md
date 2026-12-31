# Where the trial moves got their limits

Audit for #952 at `e3ed573e6`. **Start with the dual dagger dodge into the next hook.**
In the rendered pass the fighter gets low, stands up facing back, then crouches
again to hit. There are two independent reasons to look there. The drawing
closes both hands back to ready and the response cannot branch. Lengthening
the spin alone would leave both intact.

This is a record of the old decisions. None of the numbers below sets a target
for a new performance. Draw the whole phrase, including the miss and the way
out, then derive the contact and input windows. Keep the controls for comparison.

## Reading the evidence

- **O · owner requirement** quotes the owner. A preference for a weapon's feel
  does not freeze its keys.
- **T · verified technical limit** means a specific check or transform in the
  audited code, including constraints peculiar to one tool. Verification here
  is by source inspection unless a measurement is named.
- **P · design preference** includes previous briefs, comparison contracts,
  diagnostic thresholds and author-selected keys. The tables of drawings are
  P throughout unless marked otherwise.
- **A · assumption** identifies an inference to challenge. It has no authority.

Paths below start at [Combat art](../mods/combat/art/README.md) or Combat's
`impl` Java package. See the [upgrade plan §4 and §6](combat-animation-upgrade-plan.md)
for the old direction and [Combat guide](../mods/combat/README.md) for playback.
The ultra trial is absent here. Its separate **#904** snapshot is Combat art
at `2b89b0f3c`, including the third redraw. Its measurements below are kept
separate from this checkout. No stock data or traces changed.

### Rendered frame index

These are samples of existing game captures, not a new game run. Review
artifacts are in `build/review` with the handoff. Read each 1280×720 sheet
left to right, four rows of four, numbered 1–16. To locate the same pictures
in a take, seek to the start in seconds then use FFmpeg
`fps=RATE,scale=320:180,tile=4x4` for one output frame. Times are film time,
including slow sections. They are not simulation ticks.

| Sheet | Capture | Start / samples per second | What I can see |
|---|---|---|---|
| sword.jpg | #885 sword-slice-3 | 0 / .4 | 4–5 compare a wide empty arm with a very close one. At 12 the edge clears to the side but at 11 the bodies swallow it. Earlier arm study, not proof of the latest arm. |
| chain.jpg | same | 18 / 3 | 3–6 the blade disappears against the body on the way down. 9–10 the low sweep draws a clear line, 13–16 the tuck picks up from low. Preserve that contrast. |
| fight.jpg | #918 sword-fight | 0 / .5 | 6 exposes a wide airborne edge. At 7 the close bodies hide it. 12–14 the side chain ends with the opponent well off axis. |
| off.jpg | #918 sword-off | 0 / .5 | At 4 the firm arm hangs lower than loose, while 13 shows nearly the same counter-swing. The run differences are subtle from behind. |
| slab.jpg | #904 round 3 trial, 1.5 spacing, lights side | 0 / 1.6 | 8–10 the high steel and deep drop read well. 11–12 the long weapon points into the camera and looks stubby. 15–16 the point returns to the floor. |
| flip.jpg | same, flip3 side | 0 / 2.75 | 10–12 the fighter folds over the hilt and is down again in the next sample. Hard to separate feet and blade at 11. This sampling cannot resolve wrist slip. |
| knives.jpg | #911 daggers | 0 / .2 | 6–7 the bodies hide one knife. The low spread at 8 and headlong dive at 10 are distinct. The older dash comparison at 13–14 predates the new reply. |
| pass.jpg | #911 pinwheel | .5 / 10 | 1–4 upright pickup then a wide fan, camera cuts near contact. 6–10 turn and stand, 11–13 bend into a fresh hook. The intervening stop reads more strongly than the fan. |
| guard.jpg | #919 guard-side-slow | 0 / .42 | Trial is on the right of each pair. At 5–7 the trailing sword is clear, the shield almost edge-on. 14 shows the broken guard hanging low. |
| reply.jpg | same | 17 / 3 | 1–5 the counter is already up as the target recoils. 10–13 the longer version leaves a more legible check before it rises. |
| rolls.jpg | #906 rolls-overview | 0 / .33 | 6 shows the split legs but little sense of a supporting hand. 9 and 12 are compact tumbles. 15 shows the high, open inversion before the attack. |
| pair.jpg | same | 19 / 4 | 5–6 the two legs overlap in profile, the near blade disappears against the floor. By 7 the figure is upright again. |

These angles establish silhouettes and order. They cannot identify the cutting
face, prove a hit, isolate interpolation or measure world-space travel.

## Shared ledger

**O** “fun first balance later”, “Reach should not be longer than the weapon
can swing.” “Jumping shouldn't cancel the weapon animation, lets interweave
jumping animations to work mid combos.” “The only time the player should be
standing still when attacking is if they are literally not providing movement
input”. “Each one should be catered to each perspective” applies to first and
third person. “There is nothing forcing players to low heights for their attacks.”
No tick count, forced carry, maximum leap or key count follows from these.

| Class and origin | Constraint and consequence |
|---|---|
| P · plan C1–C4 | First live silhouette at eight blocks with weapon and limb clear. Load behind or above, chest 60° light or 90° heavy/finish, hips 3 px, quarter arc past contact. Direction travels at least .5 block with both feet displaced. One self-launch per family, two ticks at apex. These minima can force gratuitous turns and pauses. |
| P · C5–C8 | One turn within eight ticks, last-quarter hit, level independent camera. Load twice live, speed ratio 3, one still beat ≥2 ticks at one end. Read with closed fists and clear aim. End must load two choices without ready inside a phrase. A fast parry and an interrupted catch are counterexamples to a universal count. |
| P · plan movement rules, #855/#856/#875 | After roll, rising, falling, landed, crouch, sprint, back, side, forward, still in order. Utility .5–1.5 blocks in ≤6 ticks before live, fixed facing, signature ≤3. Hop within 1.5 below launch, plunge after 3 below support, one aerial plus landing, four-tick landing and sprint memories, slide ≤1.5, crouch box. These were proposed inputs and balance rules. The 5.5 dagger pass alone disproves a universal three-block ceiling. |
| P · §6, prep S and U | Response within one client tick plus a frame. Heavy gather ≥10, above half speed ≤3.5, rest ≤3, hip lead 1–5 and chest .5–4. Contact flags −1.5/+1 tick and 2 px. Support drift 1 px at contact, 3 per plant. Own wrist 28° target, 30° warning, 45° outer, aim occupancy ≤1.5 ticks. Preserve visible reach and valid hits independently of these heuristics. |
| T · kit/__init__.py, Move.poses and draw | At least three ordered quarter-tick keys from zero, node ≤400 ticks. Live strictly inside, leave from live end through last key. Variants edit existing ticks. Identical endpoint poses by default, with weapon equivalence or explicit open exception. No general requirement to stand. A linked exit can skip the entire final settle. |
| T · kit/table.py, export.fragments | Table dash .5–1.5, no stationary directional fallback. Carry borrows still, drops earlier plants, adds 6° longitudinal lean or 8° bank. Dash defaults to last six load ticks or less, explicit over wins. Default 12.5 swing clock, link opens at live end, yields at leave, late allowance rounded up from remainder and capped at 40. Pair damage budget scales with total length / 12.5. Changing recovery can change balance. |
| T · draw, rotation | Ordinary step and orbit have zero Y and identity root rotation. Explicit travel can supply Y. Orbit adds visual yaw then subtracts it after danger. Turns require free feet and tuck. Spin/flip finish at live midpoint in min(midpoint, 8) ticks and reject openings before 270°. Barrel, level and dive bypass that check, tip 78° or 112° for dive, rise within four ticks after danger. Pinwheel has its own clock. |
| T · draw, grip, SupportBake.checkGrip | Main fold 0–149°. Loaded leg horizontal reach above 11.2 px fails, otherwise hips can be lowered to fit 11.6. Solver searches elbow planes −110° through 60° in 2° steps against a 26° wrist target. Java checks fist to socket within one model pixel including eighth ticks. Body interpolation allows 1 px and 2°. Loaded points allow 1 px height and 3 px drift except sliding. These are bake tolerances. |
| P · review.py and art guide | Flags floor below zero, aim through fist or steel near aim for more than one tick outside danger, load/live and speed ratios, stillness below 12% peak, 60° chest, 3 px hips, edge error ≥30°, grip strain ≥8°, kink ≥40° per quarter tick (65° dagger, extra 90/min(midpoint,8) for turns). These differ from the plan. Flags invite inspection. They do not establish weight or veto a pose. |
| A · reading the gates literally | Every movement needs a complete turn, two planted feet, a closed ending or exactly one pause. The open guards and early links already show other choices. There is no evidence every author tuned every key to every bar. |

### What turns an edge

**T** In `bake.edges` the desired axial roll follows the change of blade
direction, modulo 180° because either edge cuts. It holds the previous goal
at very low speed (.02), weights faster motion quadratically and smooths it.
Then `kit.draw` adds a separate correction eased from live end to clip end,
plus explicit pose turn for the main hand. Quiet guards skip the main edge
solve. A swing's `via` is a direction on an arc, not a request to roll a wrist.

The **Δ** columns below measure that *additional* correction, rounded degrees.
I recorded each returned roll function during Python `kit.draw` and evaluated
`(roll(0) - roll(end) + 180) % 360 - 180` for each named source version.
A large value can cancel rotation already present. It is **A** to infer a
visible twirl from it, especially if a link leaves early. Check both surfaces
in continuous playback before adding compensating keys.

## Sword

**P** #885 and #918, prep S and `trial/sword/slice.py`. The old control's
8/13/19 light ticks, 18.75 held and 22 pass, and prep's 3.2/8/10 wrath
open/yield/late study are comparison points. The trial uses the clocks below.
Each file starts and ends at rest. Times are **live / leave / end** in clip
ticks. Travel is requested blocks, heights are local keyed hip pixels including
swing overshoot, before plant adjustment. Zero travel does not include the
player's jump. Via is heading/elevation in degrees before mirroring.

| File | Clock | Travel | Hips | Via | Δ |
|---|---|---|---|---|---:|
| one | 5.5–7.5 / 10 / 18 | .2 or skip .8 | 6.7–11.6 | 5/20 | 55 |
| two | 4.5–6.5 / 9 / 16 | .15 | 7–10.7 | 0/6 | −50 |
| three | 8.75–10.5 / 13.5 / 22 | .25 | 6.3–12 | 40/76 | 102 |
| back | 4.5–6 / 8.5 / 14 | −.6 | 7.4–11.9 | 80/−30 | 56 |
| side | 5–7 / 9.5 / 16 | radius 1, 90° | 7.4–11 | 90/0 | −91 |
| hop | 3.5–5 / 6.75 / 12 | 0 | 10–13.5 | 0/0 | 72 |
| drop | 3.5–5.25 / 7.5 / 14 | 0 | 6.2–14 | 55/70 | 93 |
| landing | 4–5.5 / 7.75 / 14 | .25 | 4.8–11.7 | 0/16 | 60 |
| low | 4.5–6.5 / 9 / 16 | 0 | 5.2–10 | 0/−8 | 89 |
| circle | 5–6.5 / 8.5 / 18 | 0 | 4.2–10 | 10/−4 | 94 |
| draw | 6–8 / 11 / 20 | .2 | 4.8–14.9 | 50/10 | 41 |
| flip | 5.5–7 / 9.5 / 16 | 0 | 6.2–13 | 60/70 | 99 |

- **P** Standing release enters at 2, leaving 3.5 clip ticks to first live.
  Press time is separate. Links use the full load. Hop, landing and orbit
  shorten entry blend to 1.25. Hop reverses the sweep to pick up on its own
  side, row two mirrors it. Circle holds the same coil from 8 to 10.5 even
  though leave is 8.5. The flip wraps the free arm at .25–6.25.
- **P** Rows two and three carry forward/back .8, row two also carries side.
  Sprint borrows forward, after-roll borrows landing, third rising borrows
  drop. Ground heavies all borrow draw, airborne heavies flip. **A** A
  single rising draw can express every ground direction, or lifted boots
  alone make it a launch. The .2 step has no vertical travel.
- **O** “Let's find a happy medium” for the off hand. **P** #918's balance
  experiment and the earlier tucked arm differ. Here `off_hand_faults`
  expects 10–35° bend, ≥2 px down, ≤6.5 out or 9.5 from 1.5 before live
  to 3 after, except declared spans. **A** Pinning the arm improves the turn merely by satisfying the check. Judge its delayed counterweight across the link.

### Later shoulder study

**O** The #918 follow-up records “cuts come from the shoulder with the arm
extended” and “elbow-only cuts are wrong.” It also records a preference for
the original arm movement with revised articulation. **P** In the separate
`08f877e31` study, loose keeps the shoulder swing with 10–25° elbow bend.
Firm alters sprint, draw and third load. Balance remains the table default.
The study trails steel behind the extended hand, cuts back-step retreat
to .5 and reroutes that flick via −18/0. It also extends the flip exception
to 7.25. The table above measures the base, not this comparison. Check
near reach on both sides before crediting the new arm with better contact.

## Ultra greatsword

**O** “For the great sword dash stepping on every swing.” “Ultra greatsword
is an example of the closest of what I am looking for in terms of.” **P**
The stricter preservation contract (prep U1–U4, #904 brief) asks for exact
starts, hits, damage and travel plus blind comparison of weight, response
and flow. Treat this as a control lane, separate from the later close-range
redraw. The plan's 2.6-block heavy flip proposal is not the control thrust.

| Control at .8 speed, from prep preservation contract | Duration / check | Step / window |
|---|---|---|
| 1 sweep, 2 return each | 30 / 7 | .5 / 1–9 |
| 3 whirlwind | 35 / 9 | .5 / 4–14 |
| 4 overhead | 37.5 / 10 | .6 / 5–13 |
| 5 forward, back, left, right | 32.5 / 9 | 2 / 4–9, back adds .24 height |
| Held thrust, six-tick hold | 45 / 7 | 1.5 / 3–11 |

These are prior arithmetic, not new game measurements. The opener checks at
7 from drag despite the 30 total. A long recovery cannot supply that first
load. In #904 `trial/ultra/moves.py` the fourth gains .5 at leave and fifth
loses .5 to preserve integer dispatch. Trial side finishes check at 5 instead
of 9 to keep the target ahead. Preserve mode uses 9. Back and side on 1–4
redirect the original step. Heavy stays thrust in every column.

| Added cell in ADDED and LIVE | Live / check / length | What fixes the silhouette |
|---|---|---|
| Vault 1 | 6–8.75 / 8 / 19 | Leave 12. Blade heading 168→12 at 66–70° elevation, then 0/−8. Hips +2 to −7 relative, keys 1.3 and 2 lie low. |
| Landing haul 1–4 | 5.75–7.75 / 7 / 28 | .5 step over .3–1.1 in stroke phase. Haul 2 duplicates the vault catch. Blade 10/82→170/60 passes overhead. |
| Crouch skim 1 | 5–7.25 / 7 / 29 | .6 over same phases. Hips down 9.4 px, blade skims at −4 to −6°, heading 138 through 8 to −96. |
| Flip 2–4 | 8.5–10.75 / 10 / 31 | Full turn around fist at 1.5–8.25, feet tucked 8 and 7 px. Blade comes up on previous side via ±90/72 then ±16/58. |

- **P** Rising and falling share the same air art. `coulter.hop` rehearses a
  jump already two ticks old, initial .42, subtract .08 and multiply .98
  each tick, touchdown expected ten ticks later. Added air strokes request
  zero forward speed from that helper and set carry 2 in the pack. **A**
  That one trajectory fits late falls, a higher vault or a collision.
- **P** `animation` reuses last(row) at phase 2 where missing, and copies
  the prior catch at −.95/−.7 to bypass a rest pickup. Flip 3 drops the
  −.86 hold and brings the side key to −.74 instead of −.66 because of
  the earlier grip failure (#904 brief). **T** One-pixel socket check above.
  **A** All flips must accelerate there. Test a different grip path first.
- **P** Round three pulls hands in at phases −.01 to 1.16. Lights 1/2/5
  and skim retain 15% of reach past 4 px and give 2 px at hips. Light 4,
  vault and flip retain 22% past 6.5 and give 1.2. Light 3 and haul escape
  that edit. The trial moves the start of the edge to the blade heel
  (`coulter.py`, 36 px grip to tip, calibration fixed at 2.19). A close miss need not imply a bad pose.
- **T** #904 `kit/drawn.py` bounds step distance to .5 per step tick,
  lifts penetrating added weapon poses by rotating blade, edge and grips
  about the fist, and derives stock live from half-peak tip speed around
  the check. Wrapped stock starts live at check minus .75 in `cells`.
  **P** Close mode redistributes stationary-root recovery of at least four
  ticks after live+1 by tip speed plus .15. Scene tail allows three waiting
  and eleven standing ticks. **A** Every pause is dead time. A deliberate
  struggle to free the blade could be the strongest beat.

## Dual daggers

**O** “Notice how the roll does damange A perfect perfect should execute an
offensive dash.” “For the dagger dash I would like an angled corkscrew dash
that is a single spin arms open, blades fanned out.” **P** #911 and its
follow-up, prep K1/K2, `trial/daggers`. The early plan's low tuck with
separate cuts, the optional roll wheels and this table's borrowed roll are
different trials. Prep K2 proposed off at 3–4 and main at 6–7 over
eight ticks, protection ages 0–6, perfect 1–3 with one automatic grant.
Those are historical values, not the wheel windows below.

M is main, O in this table means off hand. Δ is main/off in source order.
Mirroring exchanges the hands. Hips use local px as above.

| File | Danger by hand | Leave / end | Step in blocks | Hips | Δ |
|---|---|---|---|---|---|
| one | O 3–4.25 | 6 / 12 | .25 | 6.1–10.8 | 86/−69 |
| two | M 3–4.25 | 6 / 12 | −.15 or ±1 | 6.5–11 | −106/21 |
| three | M 5–6, O 5.25–6.25, both 7–8.25 | 11 / 18 | .4 or ±1 | 5.8–11.8 | 99/−66 |
| forward | O 2.75–4, M 3.75–4.75 | 6.5 / 12 | 1 | 6–9.6 | 55/−48 |
| back | O 2.5–3.75, M 3.75–4.75 | 6.5 / 12 | −1 | 7–10.8 | −138/−46 |
| side | M 4–5.25, O 5.75–6.75 | 8 / 14 | radius 1.3, 120° | 6.6–9.6 | 79/−11 |
| hop | M 3.25–4.25, O 4.5–5.5 | 7 / 12 | 0 | 9.6–13 | −2/−84 |
| dive | O 3.25–4.5, M 3.5–4.75 | 7 / 12 | 0 | 9–13 | 179/99 |
| landing | M 3–4.25 | 6 / 12 | .25 | 4.6–11.8 | −58/120 |
| low | M 3.5–4.75 | 6.5 / 12 | .8 | 4.8–9.6 | −89/−6 |
| reversal | M 3.25–4 | 6 / 12 | −.2 | 5.4–9.6 | −20/0 |
| heavy | O 8.75–9.75, M 9.5–10.5 | 14 / 22 | .3, forward 1, back/side .8 | 5–15 | −125/−156 |
| lunge | O .25–4, M 3.75–6 | 8 / 12 | 2 study, 3 sprint | 5.6–13 | −1/−7 |
| dash | both 1.25–5 | 6 / 12 | 5.5, side studies ±1.2 and 5.4 ahead | 5.6–9.6 | −64/10 |

- **P** Standing hook from ready has just three ticks before live. The
  rear hand reaches the ear at 4.5 and stays to 6.5. The link can use it
  at 6. Back opens earlier still. Sprint lunge starts live a quarter tick
  in, before its 1.25 blend marker. **A** A held sprint guarantees a
  loaded arm. Compare an interrupted run with a full chase.
- **P** Later rows reuse first-row sides, low, landing, dive, reversal and
  sprint. Second hop mirrors first. The leap and backflip proposed for
  the finisher became step variants. Only heavy has the long rise to 15,
  both feet free through the strike in directional versions. No step Y
  launches that rise. Blend end defaults to 1.5, hop/dive/landing/lunge
  use 1.25, dash 1, heavy omits it.
- **T** `kit/twin.phrase` samples three tracks at quarter ticks and
  substitutes the first pose for the last. From .5 before each danger to
  its end it rejects slide above 48° or four times strain above 48, for
  either hand. **P** Guard resets to rear 150/−40 and lead −6/52.
  Hook and cross turn through −70/8 and 30/34, back scissors through
  −30/6 and 40/34, slip winds 168/4 through 90/2 to 16/0. Reversal
  keeps the point back at 176→178. Heavy pin and drive use −80/−12
  and 84/−74. The finisher punches along 0/±6 and opens to 120/78 and
  −70/−72. The dive aligns the second spike via 90/40. None requires
  picking a preferred edge.
- **P** Pinwheel blades trail the arms by about 46°, main via 100/−24
  at 1.75 then 110/0 at 6. The body tips 74° and completes one turn by
  live end+1. The former 2/3-block lunge yielded to the fan. The 7-block
  stock comparison does not set either drawing's length.
- **T** `daggers.py` binds only heavy roll still, borrows pass and face,
  and retains the stock roll's eight ticks of a twelve-tick drawing.
  `kit/table.compile_table` clears response exits. `move/Plan` requires
  a milestone and a single node without flight or exits for perfect dodge.
  Thus the stated leave at 6 cannot feed the next hook. **A** More speed
  would fix the pause in pass.jpg. Try the loaded catch into a real exit.

## Guard clips

**O** “block needs to be instant and override current ability” and “Perfect
blocks release a fast quick attack as the reward ontop of the damage
mitigation.” Instant cover concerns protection. **A** The entire body must
snap to its final height at that instant. #896, #912, #919 and prep G2
separate the response from the picture.

| P · trial/guard files, both sets unless named | Clock, placement and facing |
|---|---|
| raise / release | Open, both soles anchored. Cover pose 1.5, overshoot 3, settle 5. Sword −96/50 through −88/66 to ward −90/62. Plate from side −10/70/90 to 0/84/0, trailing sword 158/−24. Both release through 38/74 at 2 to idle 34/66 at 4. |
| hold / walk | Hold loops 40, quiet beat 19–21. Hips sword 8.9–9.5, shield 8.5–9.1. Walk 10 at .108 or 12 at .043 blocks/tick. Feet sized for full cycles, sketch root uses 9.5 or 11.5 ticks. These are reference paces. |
| recoil_light / recoil_heavy | Light 6, beat 1–2, no step. Heavy 10, beat 1.25–2. Sword −128/78 to −84/52 at 4 and rises at 7, drawn retreat .35 over .25–4. Plate 96° elevation, hips 7.3 at 3, surge at 6, boots fixed. Combat guide uses 6 points prevented as split and only actual knockback for displacement. |
| perfect | Six, holds 1–4. Sword drops to coil −100/4 then −102/2. Plate snaps −24/52/0 then −20/60/0. Both return to guard if unanswered. Quiet live marks a beat, not a strike. |
| sword_broken | Open, 20. Blade flung 128/−8 at 1.5, folds to 40/−4 at 6, sags through 13 then stands. Hips 6.6 low, drawn retreat .5 over .5–7, arm exception 1–14. No matching shield break drawing. |
| sword_counter and held | Swing from .5 to 2.25 via −10/16, brake .75, ends high 96/34 then ward at 5. Step .55 over 0–3. Held adds two after coil, step 2–5. Δ 99° / 108°. |
| shield_shove and held | Gather .5, drive through plate −6/76/0, sword to 152/28, then back to wall. Step .55 over 0–2.5 or 2–4.5. Quiet disables edge roll even though the plate hits. |

**T** `move/engine/GuardReply` accepts only origin entry, five ticks with
one blow at 1–2 or seven at 3–4, correct hand and edge/face, no weapon
interrupt, speed clock, flight, throw, exit, milestone or stagger budget.
The older comments saying only five fit are stale. The faster one fails
the plan's load ratio. Neither the .55 stride nor that ratio is checked
there. The shove's comment about reaching .55 by tick two differs from
its Motion. **A** The old framing assumes a deflection starts from rest or must return to ward
even when the player releases. Preserve the quick reply by taking energy
from the hit. Let the shoulder arrive after the cover.

## Rolls

**O** “A dagger as the primary weapon should make the roll be a one handed
cart wheel.” “We don't have to strictly force these new animated rolls to fit
the same execution window of an existing role as to make them more natural,
but they shouldn't extremely different in terms of timing.”

**P** #906/#907, prep roll file and `art/rolls`. Base comparison 8 ticks,
3.5 blocks, protection 0–6, cost 25, rest 8. All drawings keep cost 25.
I ran `python3 -B roll.py check rolls/NAME.py` in Combat art for all three.
Travel and peak hip height are offline results, not accepted player motion.

| Drawing | Ticks / protection / rest / leave | Travel in blocks and hip peak in px | Contact and blade choices |
|---|---|---|---|
| dagger | 9 / 1–6 / 5 / 7 | Left 3.74, right 3.80, forward 3.63 peak 28. Back 3.83 peak 27. | Air 2–6, hop 14.5 px with .95 velocity retention, back 13 and .8. Quarter turn for forward/back. Brush 3.5–4.75, right uses armed hand. Blade trails the spoke, optional over 3–5.5, right up 4.5–6.5, back none. |
| daggers | 8 / 1–5 / 5 / 6 | Both sides 3.51, peak 31. | Re-times solo wheel, releases 1.75–5.75, hop 17 and .8 retention. Two spokes, no brush. Optional lead 2.5–4.5 and off 2.5–5 start together. May start in air. |
| sword | 8 / 0–6 / 7 / 6 | Forward 3.55, left 3.85, right 3.17 peak 19. Back 3.33 peak 20. | Forward hand 2–2.5 then body 2.5–5.5. Blade axle 88/6, swings to 150/14 at 6, 90/30 at 7 then ready. Side yaw ±90 in 0–2.5 and out 5.5–8. Back reverses the drawing. No stroke. |

- **T** `kit/roll.py` requires support at both ends. Its flight uses a
  parabolic offset. **P** Its report asks for matching stance modulo
  whole turns, time and travel within 25%, heading error <10°, hips ≤8 px
  from route, ≤100° per tick, outline ≥28 px, fist strain ≤8°, main tip
  above floor and ≥1 block per stroke. Lowest corner must exceed −1 px,
  touchdown within 1.5, plant drift ≤2.5 and height ≤2. A planted hand
  needs shoulder within 15° of vertical at least once and ≤55° throughout,
  elbow ≤40°. A brush only needs to stay above −.5 px. No proximity test.
- **Measured** Solo hand nearest 6.7 px above floor during the declared
  brush, back 5.3. **A** The arm/head proportions force a hop without
  hand support. That explanation in `dagger.WHY` has no impossibility
  proof. Try a banked shoulder and a later leg split. **P** The dual
  wheel assumes occupied hands cannot support. Revisit how it relates to
  the main-hand request before promoting it.
- **Measured flags** Solo right shin −1.8 px at 7.125 and tip −.3 at
  2.75. Pair blade corners −2 both sides at 2.25 and right version main
  tip −1. Sword left shin −1.1 at .75 forward and both sides, −1.2 at
  2 backward. Nine flags. Model boxes and a flat floor do not prove
  rendered intersections.
- **T** `move/Dodge` takes 2–40 ticks, ordered air spans within duration,
  protection within duration, recovery 0–200, cooldown −1–200. Drawn
  turns cannot also have a turn track. The separate track's 64 keys
  and ±1440° limits do not restrict baked turns. `Plan` warns outside
  the quarter band. A dodge uses step, no flight/pass or nested roll,
  air start needs an air allowance and exits must fit the paid clock
  with zero late time. **P** `roll_pack.py` uses air limit 1, zero
  carry/trim/turn/brake, optional .7 shared stroke budget and borrowed
  exits. Its wheel is separate from the automatic damaging roll in #911.
  **A** A clean ending must reproduce ready even when a saved attack
  wants to start from inversion.

## Redraw order

Ranked by the strength of the visible interruption and how many moves reuse
it. These are recommendations for new trials. None changes the controls.

1. **Dual daggers.** First carry the low roll through one open fan and
   directly into the hook (pass 6–13). Give the response an exit to test
   alongside the current stop. Then separate the slip's two knives and
   let the orbit keep its facing. Finally compare a fresh sprint lunge
   with a carried one and watch the dive's near-half-turn recovery.
2. **Rolls.** First show a solo supporting hand under the passing shoulder.
   Then separate the paired cuts and clear the low knife. Last, let the
   sword's driving foot lead the next cut before the axle returns. Compare
   with and without input, including the reversed tumble.
3. **Sword.** First join hop, landing, low circle and next takeoff with
   a readable outside blade. Next give ground heavies their own direction
   and rise. Then compare overhead and side exits with the blade allowed
   to finish on either edge, the shoulder driving and the free arm trailing.
4. **Guard.** First carry the deflection into counter and the moving rim
   into shove at both accepted timings. Then let broken guard recover
   around the viewer and fit recoil feet to actual retreat. Last vary the
   pickup from sprint and crouch while keeping instant protection.
5. **Ultra greatsword.** First give flip 3 and the vault independent
   takeoff, grip and landing paths. Then compare the side fifth and the
   compressed close sweeps at hugging and long range. Last revisit the
   redistributed recovery against the untouched drag. Keep the strong
   overhead drop and the step on every swing.
