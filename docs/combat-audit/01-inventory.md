# 1. What ships at fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099

**Ran** `git status -sb` showed `## issue-773...origin/main` alone before this document. `git rev-parse
HEAD` gave the commit above. This is the review's snapshot.

**Verified** covers source, data or a stated contract. **Derived** covers counts and consequences of those
rules. **Ran** records a command result. **Hypothesis** marks a possible symptom or proposed change.
Labels apply through their paragraph or table row, including its references. Review verdicts refer to the
supplied Slop Combat review. Stock means the checked-in main resources, default settings, Combat installed
and GeckoLib available to the client. There is no live game observation here.

**Derived · review §4.1 confirmed.** Sword and shield share solo sword contact. A second eligible sword
changes it to the old shape test. The ultra uses that test even alone. Aveline shares the sword's sweep
engine. Morwenna's beast and ordinary zombies each have their own contact rules. The switches below
explain why a pose alone cannot identify a hit.

## Scope and evidence key

**Verified.** Minecraft 1.21.1, Fabric Loader 0.20.1, Fabric API 0.116.19+1.21.1, Mojang names, Java 21.
Gradle 9.9.4 runs on JDK 25 with Loom 1.20.2. See `project-setup.md` Decisions 7–20,
`gradle/libs.versions.toml` versions 1–11, `gradle/wrapper/gradle-wrapper.properties` distributionUrl 4
and `README.md` 38.

Paths below expand from the repository root. Java references use file stems plus symbols. Append `.java`
to the stem. Resource references name the relevant fields or nodes.

| Prefix | Directory |
|---|---|
| C, W, B, A, M | `mods/combat`, `mods/weapons`, `mods/bosses`, `mods/armor`, `mods/mob-affixes` |
| J(module) | `<module>/src/main/java/io/github/virtuouz/slop/<package>` where the package is the module name without hyphens |
| K(module) | Same with `src/client` and a final `/client` |
| I, G, P | `J(C)/impl`, `J(C)/impl/move`, `K(C)/pose` |
| D(module), R(module) | `<module>/src/main/resources/data/<namespace>`, `<module>/src/main/resources/assets/<namespace>` |
| Namespaces C, W, B, A, M | `slop_combat`, `slop_weapons`, `slop_bosses`, `slop_armor`, `slop_mob_affixes` |
| D, U, V | `D(C)/slop_combat`, `D(W)/slop_combat`, `D(B)/slop_combat` |
| T | `testbed/src/client/java/io/github/virtuouz/slop/testbed` (no final client) |

**Verified · written contract.** Feature mods communicate through core. Combat owns player actions and
offers a creature driver. Weapons supplies items and stack rules. Bosses chooses strokes. See
`docs/combat-and-weapons.md` Modules 17–41, `J(core)/api/combat/MoveDriver` Engine/start 97–127,
`G/creature/CreatureMoves` register/start 26–45, `J(C)/SlopCombat` onInitialize 39–69 and
`J(W)/SlopWeapons` onInitialize 18–22. `docs/combat-engine.md` 1–53 freezes the form of graphs, time,
paths and blows. `docs/combat-moves.md` 1–5,22–23,78–85,326–355,527–558 scripts future work.
`docs/animation.md` 147–173 and `docs/combat-bar.md` 25–53 give art and measurement rules. The older
verdicts at 64–83 belong to their recorded build.

**Hypothesis · proposed.** Changing the frozen shape or requiring clips for old packs needs a design
decision. Keep old data readable with an explicit version and migration before removing any fallback. A
new clip layout needs a compatible reader. Version any change to synced fields on both ends. Preserve
saved one-handed components. See `I/clip/Clip` VERSION/read 36–39,105–119, `G/MoveData` register 34–39,
`I/dual/Dual` register 50–59.

## What the tools select

**Verified · compiled assets.** `C/art/README.md` 1–14 and `C/build.gradle` 32–40 separate compileClips
(main) from compileTestClips (gametest). Python sources `C/art/clips/sword.py` own 119,233–244 and
`passing_cut.py` own 73,140–151 write glTF. For each stem, `D/path/<stem>.json` tracks 1–4 holds main
alone. `R(C)/slop_combat/clip/<stem>.clip` supplies joints separately. **Derived.** Both binary headers
are SLCP v1. Each has 11 body and four own-view tracks (counted from the two tables using `I/clip/Clip`
BODY/OWN/write 29–39,65–99). Heavy reuses sword. A path and a clip need only share an ID to be looked up
separately.

**Derived · review §4.1 confirmed.** Counting tracked `mods/*/src/main/resources/data/*/slop_combat/` by
registry gives three Combat graphs, two paths, four movesets, one Weapons moveset, 40 Bosses graphs and 40
paths under aveline, zero dual files. The registry key is `dual`. Dual.of generates pair IDs separately
(134–145). See `I/data/CombatData` keys 32–40 and `G/MoveData` keys 24–26. The five movesets and three
player graphs are listed below.

**Verified · fixtures.** `C/src/test/resources/trace/graph/pair.json` ways 1–14 has perfect block, air and
roll branches. `C/src/gametest/resources/data/slop_combat_test/slop_combat/moveset/keys_missing.json`
moves 2–11 deliberately references a nonexistent heavy. Neither is a stock loadout. `testbed/build.gradle`
processResources 36–43 copies sword test resources into moves. `T/BossShots` 178–185 registers moves
always enabled in testbed and places as optional. `T/Trial` run 51–73,81–94 can override items and
abilities. Record trial state with films.

**Verified · review §8 confirmed.** `testbed/film/README.md` 76–119 separates captures and data.
`testbed/film/combat.py` data 180–195 and
`testbed/src/test/java/io/github/virtuouz/slop/testbed/MoveSamples.java` play 121–136 read Moveset and
AnimationSet and guess pairs. `testbed/film/combat.json` sword 3–14 supplies presses 0/10/23 and hits
7/17/35. That job skips graph selection.
`C/src/test/java/io/github/virtuouz/slop/combat/impl/clip/DrawingTest.java` all 58–97 takes the first
node's clip when available. Neither establishes full loadout coverage.

**Ran** `PYTHONDONTWRITEBYTECODE=1 python3 testbed/film/test_combat.py` (`testbed/film/test_combat.py`
PassingCut, Measures, Bar 46,60,149).

```text
................
----------------------------------------------------------------------
Ran 16 tests in 0.591s

OK
```

**Hypothesis · review §8 unproven.** A passing offline sword test can hide a broken return in play. The first
mismatch is MoveSamples.play choosing AnimationSet. Ultra actually uses that format. Compare the first node and
contact time of one iron sword tap in data and a live trace. Owner — presentation. Java tests, game,
multiplayer, films and the Node checker were not run. Review visual judgments and checker maxima remain
unproven here.

## Player selection, before rendering

**Verified.** `K(C)/ClientSwings` weapon/held 243–270 yields to normal handling without the attack
channel, during item use or for instant vanilla targets. `J(C)/api/Movesets` of/held 25–47 takes the item
override first. Otherwise `I/data/CombatData` choose 152–165 and `I/data/Assignments` ORDER/choose 18–60
skip unknown sets, rank named matches above attributes, then priority, exactness and lowest ID. A winning
`none` or no match yields vanilla. A missing assignment can expose a weaker match. An explicit bad override
goes straight to lookup.

**Verified.** `U/weapon/{sword,hammer,dagger,ultra_greatsword}.json` items/moveset 1–5 each names its
Weapons item at priority 10. The first three use Combat sets. Ultra uses Weapons. `D/weapon/swords.json`
1–5 maps the vanilla swords tag at −10. For unassigned damaging items,
`D/weapon/guess_{axe,dagger,sword}.json` attributes 1–7 can select axe (speed ≤1.2, damage ≥6), dagger
(speed ≥1.8) or sword. Tools and trident have explicit none entries (`D/weapon/tools.json` 1–9,
`trident.json` 1–5).

**Verified · review §4.1 confirmed.** `G/engine/Weapon` of/whole/move 22–45 takes a legal pair before the
main set. It requires a plan for light and every declared heavy. Omitting graph heavy (`J(C)/api/Moves`
CODEC 16–30) leaves a light-only graph. Declaring a broken heavy sends even light to swings. `G/MoveData`
plan/problems 46–108 and `G/Plan` of 20–80 check every node's path, duration and required tracks. Client
pose files never enter that check. `I/data/CombatData` register/problems/missing 39–44,53–109 warns at
startup. Weapon.of returns empty. `I/Swings` attackUnmeasured 215–260 rejects a second route
while graphs win. `K(C)/ClientSwings` tick 331–352 routes the key to MoveKeys or swing.

**Hypothesis · review §4.1 proposed.** A pack change can replace wrath with a broad arc. The switch happens at whole's
all-or-nothing result. Removing only the client clip keeps the sweep. Compare intact, broken heavy
reference and absent clip on one light tap. Log plan ID, warning and hit shape. Owner — shared runtime for
a visible selection reason.

### Sword, with either an empty hand or a shield

**Verified · review §§4.1–4.2 confirmed.** `D/moveset/sword.json` moves/ability 51–60 selects the
following data. Times are local ticks. Each blow uses main, blade points at local Z 0.20/0.55/0.90 and
radius 0.05. Only shoulder specifies stagger (15). `G/Graph` Blow 338–340 defaults it to zero.

| Verified graph and node | Active / end | Clip start | Next light |
|---|---|---|---|
| `D/graph/sword.json` wrath 2–14 | 3.2–5 / 8 | sword 0 | middle |
| same, middle 15–25 | 3.2–5 / 13 | sword 8 | high |
| same, high 26–38 | 7.2–9 / 19 | sword 21 | wrath |
| `D/graph/sword_heavy.json` shoulder 2–15 | 3.2–5 / 18.75 | sword 60 | none |
| `D/graph/passing_cut.json` pass 2–16 | 6.6–9.2 / 22 | passing_cut 0 | none |

**Verified.** `K(C)/MoveKeys` before 82–91 and `G/engine/PlayerMoves` input/press/counts/go/begin
189–238,258–329 gate input and try continuation before a fresh entry. Each graph has one unconditional
way. `G/Timing` of/strike 24–60,84–86 scales time piecewise around 20/(12.5 × speed). `G/engine/Engine`
start 124–140 and `G/engine/Course` tick/sweep 141–188,273–312 clip each blow to elapsed time, sort
contacts and record blow/victim IDs. `G/hit/Sweep` find/first 24–74,183–206 tests moving boxes and eye
clearance for melee. `G/engine/PlayerMoves` strike 460–475 delegates to `G/hit/PlayerStrikes` strikeUnmeasured 162–189.

**Verified.** Passing cut has its own woven ability with eight seconds cooldown
(`D/ability/passing_cut.json` 1–5, `I/ability/Ability` cooldownTicks 187–188). `I/ability/AbilityData`
ability/wrong/slots 69–73,98–143 prefers a base override, then the main item's set even in a pair. A
missing or linked ability graph empties its slot. `G/engine/Weaving` press/begun 75–118,205–236 checks
cooldown and starts via Wish. A broken ability alone leaves both ordinary plans eligible.

**Verified · review §4.6 confirmed.** ThirdPerson layers weapon, move and body action (`P/ThirdPerson`
pose/holdItem 70–108,532–558). `P/MovePoses` tick/pose/drawing 157–188,453–490,515–574 takes ClientRuns
through Playing, blends feet and solves torso and limbs. `I/clip/Drawing` body/onPath 46–95 uses the hand
track where available. A missing clip logs once on lookup. Invalid files log on load (`P/Clips` get/prepare
42–74). Incomplete required joints invalidate a clip (`I/clip/Clip` check 41–59). The base body then
carries path-driven hands. A missing optional hand track leaves that hand alone. Missing world samples
keep its current pose (`P/MovePoses` there 586–602).

**Verified.** `P/FirstPerson` render/weapons 54–143 gives OwnMoves first chance during normal weapon
rendering. `P/OwnMoves` render/usual 50–89,220–229 uses separate eye-space keys, then a path estimate,
then a resting hand if armed without a track. Scoping or use declines this override. `P/MovePoses`
holdItem 627–645 leaves a shield on the usual transform. OwnMoves declines an occupied untracked offhand.
Neither path contains an off track.

**Verified · review §4.3 confirmed.** A usable shield is excluded by `I/dual/Dual` of 99–109. Sword attack data
stays identical. Base sword guard has 120° and 60% reduction before armor and weapon modifiers (`I/Blocks`
weaponHit 316–348). `K(C)/ClientBlocks` raise 61–91, `I/Blocks` raise 134–158 and `I/Swings` swinging
431–438 gate weapon guard. `J(C)/mixin/BlockingMixin` noShieldDelay/notWhileRolling/shieldUp 58–80 removes
the server shield delay outside rolls. `I/Blocks` perfect 425–434 signals and can stagger mobs.
`G/engine/PlayerMoves` register/ask 53–57,148–155,336–344 records a 15-tick context. No shove, automatic
return or separate shield opener appears in these graphs.

**Derived · review §4.2 confirmed.** At speed 1.6 wrath opens at 8 − min(4, (8−5)/2) = 6.5. There are 1.5
ticks before end. `G/engine/Rules` OPEN/open/link 15–16,25–51 also allows later links. The server tests
three ticks ahead (PlayerMoves 51,225–238). **Hypothesis · unproven.** An impact tap may vanish first at
`I/AttackKey` press 54–80 after MoveKeys sets busy. Compare single taps at 5 and 7. Log unread and server
receipt. Owner — combat policy.

**Hypothesis · review §§4.3,4.6 unproven.** Guard can feel late or the shield may rise while pass still
hits. Weapon raise rejects a busy swing. Shield delay removal supplies no cancel there. A running body's
able check only asks canFight and grip (PlayerMoves 451–453, Swings 570–576). Compare use during pass at
tick 6 with and without shield and at rest. Log use, guard, next displacement and strike. Film the rim
against the support arm. Owners — combat policy for cancellation, authored performance for shield
clearance. Instant retaliation and shove remain proposed.

**Verified · review §4.8 confirmed.** Even graph mining consults the first legacy light shape.
`K(C)/ClientSwings` mines 286–300, `I/Targets` mines 89–95 and AttackKey press 54–80 let a block with no
qualifying enemy take the press, including during a hold. **Hypothesis · unproven.** A miss may cut grass.
First loss is the mining choice before dispatch. Compare the same hold over grass with and without an
enemy in the old arc. Log destroy start and move request. Owner — combat policy.

### Legacy attacks, including the sword fallback

**Verified.** `K(C)/ClientSwings` swing/hit 436–470,490–514 schedules one hit report with candidate IDs.
`I/Swings` hitsUnmeasured/strike/canHit 374–410,668–709,723–748 checks timing and movement, captures
server eyes and aim at report, then checks reach-adjusted shape, inflated box and visibility. Some targets
also require a direct ray. `I/Targets` reaching 30–34 applies interaction range. Step data only carries a
player if allowed and recently grounded (Swings 301–310, `I/Steps` may 44–54).

**Verified.** `I/SwingTimer` length/start/take 43–45,79–125 uses max(2, duration × 20 / max(speed, 0.01))
ticks and retains fractions. `J(C)/api/Attack` hitTick 175–179 floors fraction × length after applying any
positive hit_ticks cap, minimum one. The cap limits the scheduled hit tick.
**Verified · review §7 confirmed for base stagger.** Attack.CODEC 52–54 defaults to zero.
Swings.Blow 966–975 applies scaled stagger to mobs after damage. Bar behavior remains unproven.

**Derived · review §4.1 confirmed.** Below, each number pair is hit tick / total ticks from swing start.
Speeds are reference values from `D(W)/slop_weapons/weapon_type/` in each named JSON, attack_speed line 5.
Reach is in blocks before modifiers. These are scheduled offsets. Rolls on items can change speed and
reach (`J(W)/impl/Weapons` loadout/modifiers 392–418,543–570).

| Set and source for light and heavy | Light sequence | Heavy |
|---|---|---|
| Sword fallback 1.6, `D/moveset/sword.json` 2–50 | reach 3 at 100° twice, each 2/12.5, then 3.2 at 70° 2/15 | 3.2 at 130° 4/18.75 |
| Ultra 0.8, `U/moveset/ultra_greatsword.json` 2–62 | 3.5 at 210° twice 7/30 each, radius 3.4 circle 9/35, 3.8 at 42° height 4 10/37.5, 3.5 at 210° 9/32.5 | 4.6 × 1 line 7/45, stagger 22.5 |
| Hammer 0.8, `D/moveset/hammer.json` 2–44 | 3.2 at 140° then 60°, each 7/25 | 3.5 at 90° 9/40, stagger 22.5 |
| Dagger 2.0, `D/moveset/dagger.json` 2–66 | 2.5 at 70°,70°,90° then 2.8 × 0.5 line, all 2/10 | 3 × 0.6 line 3/14, stagger 9 |

**Verified · review §4.1 confirmed.** Ultra requests steps 0.5/0.5/0.5/0.6 then a two-block dash (forward default, back adds jump
0.24, or sideways). Heavy requests 1.5. Hammer already selects large size and long handle
(weapon_type/hammer.json 2–10). Neither hammer nor dagger specifies a step. Axe is also legacy
(`D/moveset/axe.json` 2–44). Zergit is a dagger exception for effects.
`D(W)/slop_weapons/named/zergit.json` 2–13 names Overrun. `U/ability/overrun.json` 1 and
`J(W)/impl/zergit/Zergit` register 91–105 tie it to a signal without a move graph.

**Derived · review §6 confirmed.** Ordinary greatsword has no registered melee item, assignment,
controller, clock, shape, pose or renderer of its own. Compare `J(W)/impl/WeaponItems` register 25–44, the
four U assignments and the five sets above. A great blade is the ultra's head
(weapon_type/ultra_greatsword.json 2–8). A dash on every ordinary greatsword cut remains proposed.

**Verified · both views.** `P/PlayerPoses` seen/swing/tick/shown 238–277,292–342, 462–486,697–731
reconstructs remote actions and runs hand poses alongside BodyMotion. A drawn body takes precedence.
`I/pose/BodyMotion` part 300–309 fits tracks to hit and length. `P/ThirdPerson` weapon/arms/holdWeapon
133–160,311–353,573–589 applies the skeleton or procedural frames. `P/FirstPerson` weapons 101–141 tries
drawn, procedural, then vanilla. Under `R(module)/slop_combat/animation/` the main set selects these
resources.

- **Verified.** W `ultra_greatsword.json` weight, hips, hold, drag and light 1–55,
  heavy 1131–1236. No pair section in 1–1236.
- **Verified.** C `hammer.json` light/heavy/pair 46,302,458–506,981 and
  `sword.json` 35,321,466–505,980. These include paired body motion.
- **Derived.** Dagger has no file in this three-file inventory. `I/pose/SwingPose`
  of/style 58–72,103–117 derives sweeps and thrusts from these shapes. Either an unknown shape without a hint or an explicit vanilla style leaves the ordinary swing.

**Verified · fallback.** `K(C)/ClientSettings` DEFAULT 17–29 enables drawn animations. `P/Animations`
of/apply 51–68,77–95 returns no set when disabled, absent or missing the requested pair section. Parse
errors log and drop that set. A long weapon gets BOTH only if still two-handed with empty offhand.
`I/pose/AnimationSet` Drawn.toward, light/read/pose 52–57,147–155,189–229,258–268 cycles short lists,
substitutes the first direction, inherits fight from ready, perfect from block, other/both lights from
light and heavy from last both. Missing required light rejects the set.

**Verified · attachment and reach, review §4.5 confirmed.** `K(W)/WeaponModel` edge/outline 37–46 supplies optional geometry. `P/ItemGrip`
edge/of 37–90 substitutes a fixed diagonal grip and length estimate without outline. Missing edge uses
sprite opacity when possible, else a diagonal. These estimates do not select server geometry.
`G/engine/Wish` of/length 52–94 subtracts creative bonus and scales each hand's longest tip. `G/Run` edge
356–367 scales local Z. MovePoses.holdItem translates and rotates the item.

**Hypothesis · review §4.5 unproven.** Steel may miss while damage lands. Legacy loses surface detail at
shape selection. Try a thin target in ultra's circle or beside hammer's shaft and compare the swept sword.
Graphs can diverge at Wish when reach changes without model length. **Derived** 0.90 + 0.18 gives 1.08
local Z. **Hypothesis.** Compare zero and +0.18 on the same model with a known grip, then remove its
outline. Overlay tip and contact. Owners — shared runtime for reach, presentation for grip calibration,
authored performance for the hammer head path.

### Pairs and Featherweight

**Verified · review §§4.1,6 confirmed.** `I/dual/Dual` of/held 99–131,177–184 requires two mapped stacks,
enabled inert offhand, no config veto and a favorable allow hook or enough grip for each remaining
two-hander. Grip starts at zero (70–79). `J(C)/api/Moveset` grip 76–78 defaults to one. Failure leaves
main selection. `D(W)/slop_weapons/effect/featherweight.json` one_handed 1–7 feeds `J(W)/impl/Weapons`
oneHanded 286–318 through SlopWeapons 21. It checks an active Combat service, intact noncasting stack and
eligible effect or compatible slotted gem. Movesets.held also honors Combat's one_handed component.

**Verified.** Weapons separately blocks offhand use for its two-hand kinds unless its own oneHanded
succeeds. See `J(W)/impl/TwoHanded` blocksOffHand/register 19–39, `J(W)/impl/data/Kinds` Kind 103–114 and
`D(W)/slop_weapons/handle_length/long.json` 1–3.
`testbed/src/gametest/java/io/github/virtuouz/slop/testbed/TwoHandedPairGameTest.java`
LIGHT/theEffectOrTheGemEachLetsAHammerPair 34,83–110 asserts hammer with sword in either order and two gem
hammers. This does not establish the two-ultra picture.

**Verified.** Dual.style 192–240 tries config, then matching dual files by exactness, priority and ID. A
missing configured file falls through. `I/dual/DualSettings` DEFAULT 25 has no pairs. `J(C)/api/DualStyle`
guess/at 108–139 drops graph moves. It uses main 0, off 0, main 1, off 1, both on main 2 (indices wrap),
then main's heavy if requested. Speed is the mean here (Dual.of 131–174). Heavy uses both hands.
`J(C)/api/DualWielding` hand/handStep 65–77 and Swings.strikeAll 619–656 split contributions across hands
using the same candidate list and attack shape.

**Derived.** Two daggers get four 70° attacks then one 90° attack, all 2/10. The solo light thrust
disappears. Two qualifying ultras get four 210° arcs then the circle, with the table's timing. Neither the
tall fourth cut nor dash survives. Both pairs use procedural poses. Two swords lose graph contact but keep
drawn pair poses. Hammer main also has a drawn pair. Reversing sword/dagger changes the available body set
because Animations.of looks up main alone.

**Hypothesis · review §§4.7,6 unproven.** A pair can feel like one weapon or keep its finisher after
losing eligibility. Check DualStyle.guess picking one Attack and Swings.holds 578–590 checking slot and item
types. PlayerMoves.Grip 84–103 also stores types. Compare two qualifying ultras with just one qualifying
at equip, then swap one for a plain ultra before hit five. Log hand IDs, current eligibility, damage and
chosen pose. Use a different item as the cancellation control. Owners — combat policy for eligibility,
shared runtime for revalidation, authored performance for independent paired contacts. Dedicated paired
cuts remain proposed.

**Hypothesis · unproven.** An ultra pair can lose its full-body wind-up at Animations.of even with both
effects active. Compare the returned set and arm frames for solo ultra, paired ultra and paired hammer.
Owner — authored performance.

**Verified · review §4.4 confirmed.** `G/engine/PlayerMoves` roll 414–421 clears links.
`K(C)/mixin/RollInputMixin` noSteering 20–31 suppresses jump during rolls and carried steps.
MovePoses.tick 209–227 raises walk blend in ordinary air. Aveline trim offers separate roll follow-up
travel (`D(A)/slop_armor/trim_pattern/aveline.json` rule 2–3, `J(A)/impl/trim/StepIn` register 41–57,
`J(core)/impl/combat/RollDashes` swing/tick 88–121,188–200). The dagger set has no damaging roll or
perfect-evade branch. **Hypothesis · unproven.** A jump may appear to cancel a cut. Compare takeoff during
carry and after release. Log jump flag, grounded state, live node and leg blend. First distinguish
suppressed input from a surviving node with changed legs. Owners — combat policy and presentation. A
damaging evade and reward dash remain proposed.

## AI routes

### Ordinary melee mob · untitled leather-tier zombie

**Verified.** `J(M)/mixin/MeleeAttackGoalMixin` useOwnMoves/cancelSwing 31–81 intercepts
checkAndPerformAttack. Own-move bosses take priority. Other species and tier NONE pass through. Leather
swings main on canPerformAttack, resets cooldown and stores target and game time +8 (gold +10, iron +12,
diamond and untitled higher looks +11). Only the exact tick with the same attackable target in melee range
and sight calls doHurtTarget. Stop clears it. There is no blade sweep. `M/art/scripts/zombie_anim.mjs`
attack 118,322 and `R(M)/animations/look/zombie/zombie_leather.animation.json` attack 1 give a 0.7 s clip.

**Verified.** `K(M)/SlopMobAffixesClient` onInitializeClient 39–42 gates GeckoLib. ClientSettings DEFAULT
26 enables tier looks. VisibleBosses.renderer 170–192 returns the ordinary renderer choice for an untitled
mob without an active nearby look. Under `K(M)/model/`, LookFiles.read 53–72 requires geometry.
BossModels.find 246–259 can borrow a toned boss model. LookFiles.spec 114–131 and
BossGeoModel.getAnimationResourceFallbacks 42–48 include lower looks and boss animation resources.
BossAnimations.registerControllers 77–83 and MobStates.pick/register/Swing.play 86–93,132–140,163–199
follow swing restarts, try an attack stand-in, then stop that layer. HeldLayer.at/getStackForBone 39–79
tries item bones then configured anchors on other bones. Without either, that layer supplies no stack.

### Boss selection and rendering

**Verified.** Under `J(B)/attack/`, FightFiles.FILES 46 and FightLayers.read 14–16,49–75 merge boss_fight
layers and keep earlier valid rules on parse failure. Attacks.choose 474–525 uses Choice.decide and can
retry failed starts. `K(B)/SlopBossesClient` onInitializeClient 75–93 registers
`K(B)/render/BossRenderers` register 16–28 with GeckoLib, otherwise no-op renderers and no join receiver.
Under `K(B)/render/`, BossFiles.of 28–56 substitutes a placeholder for missing required files.
BossAnimatable.body 254–315 tries a named animation then loop, idle or gait.

### Aveline · first

**Verified · review §3 confirmed.** `J(B)/entity/Bosses` 71–93 selects AvelineBehavior.
`D(B)/boss_fight/aveline.json` choice/first 4–47,65–111 offers a phase-one move at 0–7.5, weight 10 before
considerations. Under `J(B)/attack/`, MoveAttack.next 77–116 and MoveSettings.Way.to 225–241 aim and ask
MoveDriver at speed one. Entry takes at least six ticks, turns at up to 15° per tick and adjusts approach by up
to 1.6 toward distance 4.9. It overlaps the stroke (`G/Run` stepped/entersInTime 271–291).
`G/creature/CreatureMoves` start/strike 31–45,65–79 shares Engine, Course and Sweep with sword. For player
victims `G/engine/Engine` Active.swept 92–96 hands intervals to `G/hit/Late` swept/judge/meets
64–81,99–159. It waits for Past.delay per player and tests the saved sweep against the current player.

**Verified.** `V/graph/aveline/first.json` blade/stroke/cut 7–61,255–266 sweeps the main scythe edge at
12.2–15 of 19 ticks, radius 0.35. `V/path/aveline/first.json` 1 has main and stand. MoveAttack.strike/Doer
250–254,295–315 filters allies and bosses and applies the configured 20 × 1 before mitigation. Missing
plan with Combat installed fails start (Engine 124–140). Only absent Combat selects plain (MoveAttack
ENGINE 40, 92–116,354–394, MoveSettings.Plain.meets 283–290). Then fight_first plays for 19 ticks, testing
victim position in a horizontal 6-block 150° sector on tick 14.

**Verified.** `B/art/scripts/aveline_fight/bake.mjs` baked 81–110,126–136 outputs graph, path, clip and
scene. `check.mjs` 14–17,25–56 samples baked data. `R(B)/animations/entity/aveline.animation.json`
fight_first 1 and `R(B)/move/aveline/first.json` rows/step 1 feed BossModel.setCustomAnimations 132–162.
Under `K(B)/move/`, BossMoves.SHAPES/look/begin/pose/carriers 29–34,102–157,283–300, 349–355 needs stand
samples (`G/Seen` at 206–216) and the scythe bone chain to overlay GeckoLib. MoveScene.read 111–135
returns NONE on missing scene. A missing individual fight clip yields empty channels and default joints
(BossModel.moved 104–118, MoveClip.at 79–89, BossMoves.body 394–405).

**Hypothesis · unproven.** A hit may lack its tell. Plan.of validates blow tracks but does not require
stand for this cut. Remove stand alone and compare against removing main. Record pose entry and strike.
The latter should fail planning. Owner — shared runtime for validation, presentation for the missing
overlay.

### Morwenna's multipart beast · swipes

**Verified.** `J(B)/entity/Bosses` 135–172 binds BeastBehavior and head, scythes and body parts. `J(B)/entity/BossPart`
skipAttackInteraction 94–107 forwards player attacks to the boss (review §4.7 confirmed for forwarding
only). Outgoing strikes instead use `D(B)/boss_fight/morwenna_beast.json` swipes 48–70, weight 10 and
range 0–8. Under `J(B)/beast/`, BeastAttacks.register 35–48 also offers reach when stuck.
SwipesAttack.begin/swipe/lock/next/act 113–212 chooses one to three cuts, closes safely then freezes a
scaled 4.6-block arc, 130° for one blade or 170° for both, damage 22/25. A double cut ends the chain.
BeastAttack.BLOW/blow/cut 24,65–106 advances thirds over three ticks. Arc.touches 21–23,43–64 checks box
center horizontally and overlap from +0.2 to +3. Ground clearance and one Pass per cut gate hits
(`J(B)/attack/Pass` hits 16–35).

**Derived.** From `J(B)/attack/Attack` ticks 151–153 and BeastClips 14–41,83–97, single-blade hits start 18
ticks after first cue scheduling or 13 after follow scheduling. A double cut adds two ticks. Lock precedes
contact by nine. Next selection is four ticks after hit. **Verified.**
`R(B)/animations/entity/morwenna_beast.animation.json` 1 includes swipe_right and swipe_both_follow_left.
BeastClips.has checks the bundled file and borrows the right follow if the left variant is missing.
`K(B)/beast/SlashPainter` paint 31–45 draws the transmitted arc. BossMoves.SHAPES contains only Aveline.
