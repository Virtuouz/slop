# What the next weapons need

**Start with the axe on a moving target.** The head stops, the fighter keeps
going, and the player can still choose how to pull free. A miss needs to
carry through the same approach without catching on air. That difference
tests something a planted hammer on a flat floor cannot show.

This is a source and data audit of Combat at `0e5c0343a`. The
[plan, §4–5](../combat-animation-upgrade-plan.md) supplies the current
identities and pair rules. The [move studies](../combat-moves.md) and
[links between blows](../combat-sources.md) fill gaps for proposed kinds.
I checked the [ledger](../combat-animation-ledger.md), [hammer audit](hammer-audit.md),
[pair audit](../combat-audit/10-pairs-weapons.md) and [stance notes](../combat-stances.md)
against the newer files. Scope ends at Combat's interfaces. No playtest or
measurement of the other modules is implied.

## How to read the limits

* **Owner requirement** — “the animation engine exists to enable creative
  expression; creative expression does not exist to accommodate the animation
  engine.” Follow the [directive](creative-constitution.md). Film the whole
  movement through its next catch or recovery, review it in third person and
  check the player's view. Derive gameplay marks after approval. “Reach
  should not be longer than the weapon can swing.” Keep stock controls intact.
* **Verified technical limit** — the **Current** paragraphs and file checks
  below describe this revision. A reader, default or solver can change.
* **Preference** — identities are documented design direction. The **Try**
  paragraphs and order are recommendations. Old choreography, review flags
  and balance studies are comparisons only.
* **Assumption** — each **Open** paragraph identifies an inference to test.
  None decides a new mechanic for the owner.

## What changed since the audits

Paths below start in [Combat](../../mods/combat/README.md). Python names
are in [art/kit](../../mods/combat/art/kit). Java move types are in
`impl/move` unless qualified.

| Current capability | Where it stops |
|---|---|
| Spine #943, wrists #944, grips #945 and turns #954 | `spine.py`, `Pose.wrist/off_wrist`, `hammer.Grips` and `turn.Attitude` allow separate trunk and hand rotations, slide, spread, release and deliberate winding. The old 26° wrist correction belongs to the automatic solve. A rigid turn about a grip supplies no moving victim to follow. |
| Momentum #955, states #958 and transitions #957 | `Momentum.at` samples body and one weapon over up to half a tick, using the **first** blow's edge midpoint when present. `Profile.Condition` and `engine/Rules.Facts` distinguish hurt, block, wall, whiff, direction and posture. The client can carry visible velocity into a link. None of those facts stores an attachment to a struck surface. |
| Marks #946, spans #964 | `marks.py` can inspect packed motion. `Move.poses` still requires one enclosing `live` interval. `Move.blows` and `Graph.Blow` already allow distinct intervals. `export.fragments` gives each the same blade edge and the corresponding hand's edge/blade sections. Generalize the selection and review each interval, including quiet gaps. |
| Flight #956, arcs #965 and anchors #966 | `Graph.Step.problem` requires a step for lift, zero ends and positive interior heights up to 32 blocks. Multiple peaks fit, an intermediate touchdown does not. Ordinary step points have a 32-block radius. Kit foot plants and `Graph.Flight` landing routes exist. Neither binds a head to a moving target. Test actual landing and obstruction, including #973. |

Row numbers identify related work, including work outside this snapshot.
Check the base before adding another solver. In particular, #974 addresses
visible impact pinning and #975 checks fast sweeps. A visible pin alone
cannot decide which contact authorizes a rip.

**Current export checks.** `Move.poses` accepts two increasing keys from
zero, with the end on a quarter tick at 1–400 ticks. `Track` checks 512 keys
and 170° between neighbors. `table.py` now reports a dash outside .5–1.5
blocks. The [review guides](../../mods/combat/art/gates.md) classify the old
load ratio, wrist, stillness and turn targets. Treat them as preferences or
assumptions as marked there. Open endings and longer recoveries are valid
creative choices.

**Current balance checks.** The sketch exporter starts with a 12.5 swing
clock and caps late allowance at 40 ticks. With a swing clock,
`Graph.unbalanced` reports node damage × swing / ticks outside .74–1.26
and multi-node phrase ratios outside .98–1.02. `MoveData.problem` excludes
ability moves from this diagnostic. `MoveGameTest.wrongFilesAreReportedByNameAndNeverStart`
checks the problem list. Keep this separate from malformed-file rejection
despite the older [promotion instructions](../combat-moves/README.md).
For version 2, budget and stroke shares also govern actual hit credit.

## Axe and polearms

### One-handed axe

**Identity** — Stamp and bite, then tear free on the same press. The head
leads in and the fighter leads out.

**Current.** `weapon/axes.json` maps the axes tag to `moveset/axe.json`.
There is no stock axe graph or axe animation set. The two lights and heavy
use these legacy settings. `api/Attack.hitTick` floors the smaller of
fraction × swing length and the positive tick cap, with a minimum of one.
Each cap limits when the hit occurs. It says nothing about contact duration.

| Swing | Arc and reach | Fraction and tick cap | Duration factor | Damage / stagger |
|---|---|---|---|---|
| First | 90°, 3 | .55, 3 | 1 | .95 / 6 |
| Second | 70°, 3 | .60, 3 | 1 | 1.05 / 12 |
| Heavy | 60°, 3.2 | .65, 7 | 1.6 | 1.85 / 18 |

**Current gap.** `Rules.Facts.automatic` can advance on a fresh landing.
Otherwise it returns the scheduled exit time. Contact facts alone do not
make it branch at the instant an edge catches. A fixed pivot in the drawing
can drift off the victim if either body moves.

**Try.** Use spine compression and a wrist locked into the bite, then
slide the grip and let the body turn around the head. Anchor the stamping
foot and the actual edge separately. Give chop and rip their own spans.
Use an automatic exit with current direction for forward haul, backward
tear or side pivot. Carry momentum through a whiff. Film falling flight
with the head arriving before the feet and the recovery crossing landing.
Use the second hand for the falling chop. Study the low hook separately.

**Open.** A damage fact may be too coarse to justify a bite. A wall can
also mean horizontal collision in `Rules.Facts.sample`. Test one selected
contact, its point relative to the moving target and release on separation,
death or interruption. Compare guard, wall, miss and two targets. Leave
enemy displacement undecided. Check the model for a beard before hooking
with it. The plan's .6 dash, 1.0 haul and eight-tick roll are preferences.

### Mace

**Identity** — A bell clapper. Wider, heavier blows with growing gaps and
a quicker rebound off a hit than through empty space.

**Current.** No dedicated Combat mace moveset. `weapon/guess_axe.json`
matches speed ≤1.2 and damage ≥6. `MovesetGameTest` expects the vanilla
mace to get the axe settings above. The disposable `kit/hammer.py` replaces
that item for a two-handed study. Its calibration proves nothing about
the proposed short mace.

**Try.** Let the spine counterbalance the head, the bent wrist trail a
high elbow and the body turn feed the behind-the-back crusher. Use a
single grip, adding support for the guard. Compare hurt and whiff states
with different outgoing momentum. Mark the head alone in each danger span.
Plant the bracing feet, use airborne entry and landing for a falling blow.

**Open.** Inspect the head before assuming all sides strike alike. The
hammer's half-turn equivalence cannot describe every radial surface.
Test rebound tangents at contact against the existing link sample before
asking for a separate impact velocity. No extra launch follows from weight.

### Spear

**Identity** — A small circle turns into a line twice from half withdrawal,
then a sweep brings the butt forward.

**Current.** A planned two-handed kind. No Combat spear profile.
`weapon/trident.json` explicitly selects `none`. The hammer grip solver in
`kit/hammer.py` uses a minimum spread of 4.3 pixels
when clamping the automatic slide. An authored moving grip can bypass
that clamp. Test where the study brings the fists together.

**Try.** Counter-rotate the wrists, feed the shaft through the front grip,
lean over the planted front foot and turn the hips through
the butt strike. Keep point momentum through the circle. Use separate
point, blade and butt sections on one shaft, two thrust spans, then sweep
and butt spans. Check the close blind spot and the point in the eye view.
For the descending entry, carry flight into the landed state across a ledge.

**Open.** Test a spear-specific grip range and a released guide hand.
The first edge's velocity may describe the wrong end after the sweep.
Compare both endpoints before choosing the sample for the next link.

### Battle axe and scythe

**Identity** — The battle axe leaves a silent ring between one cut and
three stamps. The scythe circles continuously from hand to hand into a far
reap and pull home.

**Current.** Both have proposed studies below. Neither has a stock Combat
profile. I found no separate generic polearm table.

**Try the battle axe** with a winding body turn, opposing spine twist,
sliding grips and a released hand for reach. Keep the wrist orientation
through the hook's return. Carry the ring into distinct edge and hook
spans, with braced feet and a hit or miss exit. Check the airborne stamp
against the landing arc. **Open.** Inspect whether the back can actually
hook before assigning it a striking section.

**Try the scythe** with a continuous trunk turn, wrist exchange, alternating
grip anchors and a moving root. Carry the blade through air and landing
states. Separate outward and inward spans on the curved edge. **Open.**
A support-hand release may leave the wrong fist in charge after a handover.
Test a change of controlling hand and trace the inner curve against the
shaft before assuming a straight segment covers it.

## Bows and staffs

### Bows

**Identity** — Short bows come ready quickly with the string at the cheek.
Long bows push out from a wide side stance, draw to the ear and tip after
release. [Limb shapes](../bows.md) change the shot.

**Current.** `client/pose/BowMotion.pose` reads stance, full draw and shake
from `DrawnBow`. `impl/pose/BowPose.at` sets rise to 8/13 ticks, gathers
over 5 and uses 6/11 for kick. It blends a fresh draw into the release.
[Drawing a bow](../../mods/combat/README.md#drawing-a-bow) documents the
20-block sight line, one stamina per tick past full draw, exhaustion and
roll cancellation. These are distinct from the limb study below.

**Try.** Anchor the bow grip and moving nock separately. Use spine and
shoulder turn against the drawing wrist, then let recoil carry into a new
draw. Preview raise, variable hold, shake, loose, cancel and redraw states
while walking and crossing a landing. Keep arrow flight separate from
fighter lift. Show release events, including Harp's successive arrows,
instead of sweeping a melee edge between them.

**Open.** The kit's rigid shared haft cannot represent a varying string
offset by itself. Compare the existing procedural solve with a bow preview
driven by the same use times and aim before proposing new clip channels.

### Staff

**Identity** — A two-handed caster holds one spell, charges with Use, aims
and releases. See the [staff wording](../terms.md) and
[ability contract](../combat-engine.md#abilities).

**Current.** No dedicated staff move or timing table in Combat. The
documented gates are the displayed charge and the spell cooldown shared
with the book. No value inferred from a wand's bolt or a melee clock.
The ability contract allows later slots without a base moveset.

**Try.** Brace the feet, twist the spine, let both wrists aim a shared
shaft and carry the release into recoil. Anchor the effect to the ornament.
Preview variable charge, ready, release, cancel and recovery states with
a distinct cast mark. Carry an airborne cast through landing if supported.
Let the spell own projectile flight and any separate damage spans.

**Open.** Check which charge, cancel and release events are available to
an observer and where the ornament socket sits. Combat's light/heavy
inputs alone do not describe release of Use. Obtain those answers through
the owning module before drawing a timed cast.

## Mixed pairs

### Sword and dagger, then other unequal pairs

**Identity** — The main hand keeps its own count. The off hand answers in
the rests and can open on a backward or side step.

**Current.** `impl/dual/Dual.of` checks both stacks, including breakage,
off-hand use, permission and normally grip for each remaining two-handed
weapon. Combat ships no `dual/` style here. Without an override or match,
`api/DualStyle.guess` alternates main, off, main, off, then both on the
main third shape, wrapping short lists. It supplies no graph.
`engine/Weapon.of` selects the pair first. The [pair settings](../../mods/combat/README.md#a-weapon-in-each-hand)
describe average speed, default 15% damage bonus and 40% block reduction.
The default grip attribute starts at zero. A two-handed moveset normally
needs one unless that stack counts as one-handed. Check both hands after
a swap. Ordered overrides precede data matches, then specificity, priority
and ID decide. A missing legacy graph can fall back to swings. Version 2
refuses an incomplete style.

**Try.** Let the spine and body turn follow the lead. Give each wrist,
grip, eye path and blow its own trajectory. Anchor the stepping foot,
let the dagger open inside the turn and answer on landing after the main
air arc. Test overlapping spans, crossing hands and missing with one blade.

**Open.** `Calibration` can resolve different hands but `export.fragments`
binds both to the same sketch kind for a pair. It also sets pair damage
to min(10, end / 12.5). Lengthening recovery alone can raise that budget.
Try two independent calibrations and explicit shares before tuning. Check
both orders and the dormant hand's clearance through every link.

### Two different two-handed weapons

**Identity** — The longer gather sets the count. Each blow loads the other
weapon. Main opens and closes. Start with ultra and hammer in both orders.

**Current.** The same eligibility gates apply. An ordered style can name
moves. The plan's §4 items 12–14 describe additional work to combine two
solo graphs with paired variants and authored exchanges. Named entries
and early yields already exist. A single momentum sample cannot express
both weapons' incoming velocities.

**Try.** Free both support grips, keep both tracks visible, turn the spine
between them and carry the load through the wrists. Test the head plant
and vault, airborne exchange, landing, staggered spans and swapped finish.
Build the shared step count, milestones, anchor/rider routing and mirrored
variants around filmed catches. Distinguish a weapon setting the count
from a point fixed to the ground.

**Open.** Hammer as anchor, the Still 2 load comparison, five custom moves
and the two-block finish are proposals. Recheck the roles from the approved
motion. Two of one kind belong to the twin studies. The intermediate
greatsword remains deferred.

## Old budgets to keep beside the films

**Preference.** These values come from [study JSON](../combat-moves/data),
outside runtime resources. Each file also scripts steps and entries.
The old hatchet repeats two bite pairs. The newer plan inserts a cross
chop without a bite. Follow the newer identity for the trial.

| File | Speed | Phrase ticks | Hit ticks | Total damage in swings |
|---|---:|---:|---|---:|
| hatchet | 1 | 40 | 4, 9, 22, 28 | 2 |
| mace | 1.2 | 55 | 5, 19, 36 | 3.3 |
| spear | 1.25 | 56 | 4, 10, 27, 34, 42 | 3.5 |
| battle_axe | 1 | 56 | 6, 27, 35, 43 | 2.8 |
| scythe | 1 | 84 | 6, 26, 39, 46, 64, 72 | 4.2 |
| pair_sword_dagger | 1.8 | 57.78 | 4, 13, 18, 34, 46, 48 | 5.98 |
| pair_heads | 1 | 100 | 6, 22, 38, 54, 80, 82 | 5.75 |

**Documented bow comparisons** from [Bows](../bows.md), unchecked against
item files. Iron full draw takes 16 ticks for Short, Lockjaw, Sickle and
Wishbone, 18 for Black Horn (12 after rolling), 25 for Longbow, 26 for
Ribcage, 28 for Spine, 32 for Harp and 38 for Gallows. Harp spaces four
arrows three ticks apart. The ten-second iron study compares 54–70 damage
held four ticks late and at most 96 perfect to 96 for a sword. These are
balance references. No equivalent staff numbers were established here.

## Proposed order

1. **Axe bite and release in an isolated trial.** Compare the same approach
   on hit, miss, guard and wall. Film all three directed exits on a moving
   target. Separate visual pinning from the decision to stay attached.
2. **Sword and dagger.** Prove two calibrations and independent contacts
   before combining two heavy tables. Repeat with hand order reversed.
3. **Ultra and hammer.** Use the approved solo loads to test the handover
   and vault. Check late input and an interrupted landing.
4. **Mace, spear, battle axe, then scythe** as their models become available.
   Prove rebound, changing striking ends, grip release and handover in turn.
5. **Bow, then staff** on a separate use-and-release path. Bow already
   supplies a moving string and aim control. Start the staff when its event
   contract is known. Neither needs to wait for the polearm art.
