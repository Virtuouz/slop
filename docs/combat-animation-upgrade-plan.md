# Combat and animation upgrade plan

**Keep the graph and the server sweep. Replace the way a fighter hands control to the next action.** Prove it on one sword return. A player who taps as the blade lands should see the body catch it ready to come back. If they block instead, the old blade must lose its power that instant.

Three changes buy the most.

1. **Give every press an answer.** Combat policy separates when to listen, when to leave and which pose comes next. One server action owns the promise, its cost and its cancellation.
2. **Make contact follow the visible weapon from the feet that actually moved.** The runtime resolves one step, including the moment a wall stops it. Artists supply the cutting edge, hammer head or shield face. Check the final item on a second client.
3. **Author the whole exchange.** Draw the floor, weight transfer, weapon and next catch together. Export them together. Measure the shipped move from key to frame. Give first person its own performance.

SLOP already has fractional clocks, adaptive sweeps against moving boxes, server decisions, separate eye tracks and a boss who uses the player's contact engine. Preserve the ultra's quick release, drag and flowing grip changes even though its hit test must go. Postpone catalog conversion, damage tuning, a general skeleton on the server, a new editor, global hit pause and spectacle. Fun comes first. A flattering false hit would spoil that test.

## 1. Current system and evidence

Base [fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099](https://github.com/Virtuouz/slop/tree/fa0d14a5a06f20dc77d3a5d50056b9ee7cbf8099), branch `issue-791`. The only initial difference was the ten untracked audit documents. Their #772 and worktree labels describe their own assignments. The review used this exact game revision. **No intervening fix is evidenced.** #783–790 are parallel assignments, with no completion assumed.

Minecraft 1.21.1, Fabric Loader 0.20.1, API 0.116.19+1.21.1, Mojang names, Java 21, Gradle 9.9.4 on JDK 25, Loom 1.20.2. Assume stock main data and assets, default settings, Combat installed, matching clients with GeckoLib for boss pictures. Installed playtest packs are unknown. Core carries APIs. Combat executes, Weapons supplies stacks, Bosses and Mob Affixes choose actions. Armor, Titles and Magic matter at the boundaries below. Testbed's enabled moves pack, optional places, trial overrides and game-test golden hoes are separate controls. Record pack order and clear trials before calling a take stock.

[Project decisions](../project-setup.md#decisions), [module boundaries](combat-and-weapons.md#2-modules) and [the frozen rules](combat-engine.md#rules) govern changes. [Move scripts](combat-moves.md) describe ambitions. A graph file proves data exists. A compiled path and SLCP v1 clip prove export. Only selection proves which is used. None proves visible quality. In this section mechanisms are source findings, times and distances are derived unless marked otherwise. Symptoms are reports or risks. Sections 3–6 propose work.

### What a player equips

See [01-inventory.md](combat-audit/01-inventory.md), “Player selection, before rendering”, “AI routes” and “What the tools select”. Stack override precedes assignments. Named matches beat guesses. `Weapon.of` selects an eligible pair before solo. `whole` needs light and every **declared** heavy plan. A bad heavy can send even light to swings. Omitting heavy permits a graph light alone. A bad client clip leaves server contact intact and can leave just path hands over a base pose.

| Stock route | Controller, time and contact | Picture and escape route |
|---|---|---|
| Solo sword or lowered shield | `PlayerMoves`, sword light, shoulder heavy, Passing Cut ability. Three graphs, two paths. `Course` sweeps main. | Two compiled body clips plus own view. Shield excluded by `Dual.of`, rides ordinary support transform. Missing ability loses that slot separately. |
| Ultra | Weapons' `ultra_greatsword`, `Swings` and `SwingTimer`. Five lights, arcs and circle. Heavy line. | Authored `AnimationSet` targets, `BodyMotion` and `Skeleton`, separate view keys. Disabled or missing drawings fall back to computed poses. |
| Hammer, dagger, axe | Combat legacy sets. At speed .8 hammer heavy checks a 90° sector at 9 of 40 ticks. Dagger at 2 uses arcs then a thrust, lights at 2 of 10. Axe uses arcs. | Hammer has body targets. Dagger and axe use `SwingPose` and procedural arms. Unknown style can reach vanilla. |
| Ordinary greatsword | No stock registration in `WeaponItems.register`, assignment or moveset. | No live dash or drawing to tune. The great blade part belongs to ultra. |
| Pairs | No stock `dual/` profiles. Config then matching data then `DualStyle.guess`. Main, off, main, off, both. One legacy shape/list per swing, even with two swords. | Main sword or hammer has pair art. Ultra lacks it, dagger lacks a set. Failed qualification leaves main alone. |
| Leather-tier untitled zombie | Mob Affixes `MeleeAttackGoalMixin` schedules a same-target range and sight test at +8. Stop clears it. | Swing-driven tier attack via GeckoLib. Missing looks can borrow lower clips or return to ordinary rendering. Untouched species use vanilla. |
| Aveline | 40 graph/path pairs. AI via core `MoveDriver`. See below. | `BossMoves` over GeckoLib needs stand and scythe chain. Missing stand can lose the overlay while main still plans. Without Combat, plain sector. |
| Morwenna beast | `SwipesAttack` locks one or both blades, 130°/170° arc over three ticks, one Pass per cut. | Beast clips and painted arc, right follow can substitute. Separate incoming boss parts. No Aveline overlay. |

### Three swings that decide the design

**Sword.** [02-trace-sword.md](combat-audit/02-trace-sword.md), B–G, and [08-input-guard-jump.md](combat-audit/08-input-guard-jump.md), “Wrath at 1.6 attacks/s”. From release at zero, speed 1.6 gives `20/(12.5 × 1.6) = 1`. Client `Presses` sends down and release with saved direction. A funded hold uses six polls including down. `Inbox` → `PlayerMoves.go` → `Wish` → `Run.begin` selects wrath even from sprint or air. Taps settled at 7 and 18 give starts 0/8/21, danger [3.2,5), [11.2,13), [28.2,30), end 40. Steps request .7/.6/.9 blocks. The first turn permits 20° per game tick until local 3. A miss still links but breaks hit credit.

`Rules.open` gives 8 − min(4, (8−5)/2) = 6.5. The 75 ms before end is only part of the opportunity. A settled light through 18 inclusive can enter middle at clip 8. **08 gives the precise client boundary.** `MoveKeys.before` sets the gate but `ClientSwings.attackKey` passes ticks **plus one**. Completed age 5 tests 6 and loses the click in `AttackKey.press`. Age 6 tests 7 and can pass. Injecting at server age 5 works because `counts` looks three ticks ahead. Widening server grace alone cannot help. At speed 2 the opening is 5.2 and end 6.4. `Course.tick` spends .6 of tick 7 in middle while `Engine.tick` has already moved once for wrath. `Travel.since` catches up next tick by design. This differs from banking a denied step.

`Stride` supplies actual feet. `Run.edge` transforms grip-local points through the track, mirror, shoulder pitch and yaw. `Sweep` → `PlayerStrikes` → `Strike` reserves attempts before damage. Positive living loss including absorption drives HIT. Three successful lights from empty wear credit give .75 + .95 + 1, two wear calls. Roll at phrase 9 can stop middle before contact, keeping wrath. `Sync` sends run/contact/end. The observer's `RunClock`, `Seen`, `Playing` and `MovePoses` rebuild from local clips. A broken pose can fade four ticks after the blow has ended.

**Ultra thrust.** [03-trace-heavy.md](combat-audit/03-trace-heavy.md), “Three clocks to preserve”, “The one hit check” and “Defense and actual interruptions”. At .8, hold polls 1–6 give start 6. `AttackMessage` asks for heavy. Server charges 20, duration 1.8 × 20/.8 = 45. Cap 7 beats .45 × 45. At local 7 the client sends candidate IDs even if empty. `Swings.hitsUnmeasured` checks timing and arrival, saves server eyes and aim, then `canHit` tests a 4.6 × 1 line before modifiers against inflated boxes with visibility. The server decides, but an omitted candidate cannot win. The step axis was fixed earlier. A wall can deny all 1.5 blocks. Full occlusion means no damage, no refund. Legal roll at 4 cancels an unanswered thrust. Test an early answered report separately. Observers start `ActionMessage` poses on receipt with no late swing snapshot. **The descending cut is light four.** Using heavy for its baseline would compare different moves.

**Aveline.** [04-trace-aveline.md](combat-audit/04-trace-aveline.md), “One phase-one exchange” through “The observer’s picture”. `Choice` can select `first` within 7.5. It needn't open. `MoveAttack.next` commits bearing at selection, approaches by clamp(horizontal distance − 4.9, ±1.6), blends entry for 6–12 ticks. `CreatureMoves` starts `stroke` at speed 1. Main scythe sweeps [12.2,15) of 19. On level ground at yaw zero the audit's point at 13.25 is about (.221,1.866,4.901) blocks, within .35 of the example box. This is overlap only. `Late` retests players at judgment. `Doer` offers base 20 before mitigation. Escape to Z 12 by tick 12 leaves the lane empty. Forced exposure at 13 drops pending work. Normal finish can retain delayed hits. A full bar alone can wait until after the attack. Trackers reconstruct entry through `Onlooker`, stand, scene and `fight_first`. `MoveAttack.next` confirms plain tick 14, six blocks and 150° **only with Combat absent**. A failed installed driver returns false.

### What the review got right and where to qualify it

| Review claim | Verdict at this revision and decisive check |
|---|---|
| §§4.1–4.4, 4.8 routing, input, guard, jump, mining | Confirmed mechanisms. `ClientBlocks.raise` and `Blocks.raise` reject swinging. `BlockingMixin` removes shield delay without clearing a run. `Body.able` omits item use. Simultaneous protection and damage remain unproven. `RollInputMixin` clears jump during carry. Universal swing cancellation is unproven. 08 “Roll into attack” corrects the review's trim citation. Armor's `slop_armor/trim_pattern/aveline.json` supplies 3–7 blocks. Bosses' file is a template. |
| §§4.5–4.6 false reach and arms alone | [06-contact-reach.md](combat-audit/06-contact-reach.md), “Sword graph from accepted input to contact”, and [07-motion-pose.md](combat-audit/07-motion-pose.md), “What actually moves” and “Failure probes”. Confirmed scaling in `Wish.length` and `Run.edge`, no equivalent stretch in `MovePoses.holdItem`. Confirmed 11 body tracks. Middle bakes .6 blocks under right support 2.9–24.9, giving 10.24 model pixels mismatch at zero travel **before** solve. Final drift and ghost hits unproven. |
| §4.7 wrong branch, parts and rewards | [05-network.md](combat-audit/05-network.md), “What confirmation actually corrects” and “Observer and late tracking”. `Prediction.told` can retain local Ask on equal names. `agree` already repairs a changed non-null pass. A persistent wrong pass is unproven. `ClientRuns.go` lacks the face target and `Sync.stood` skips player updates. Test yaw independently. 06 “One victim per intended blow” is right to qualify duplicate damage. `BossPart.skipAttackInteraction` reenters attack and `Strike.firstAttack` can stop repeats. Raw part IDs still affect caps and rewards. |
| §6 broken pairs | [10-pairs-weapons.md](combat-audit/10-pairs-weapons.md), “Two Featherweight weapons”. Two working effects or compatible slotted gems can pass `Weapons.oneHanded` and `Dual.of`. A broken stack loses the exception. Grip can still qualify it. Missing style is confirmed, universal equip failure unproven. Owner direction supersedes tentative counter, dagger and greatsword proposals. |
| §8 green sampler | [09-measuring.md](combat-audit/09-measuring.md), “What a pass proves”. `MoveSamples.play` chooses legacy lights and synthesizes hurt. Live scripts use actual keys. `combat_measure.blows` merges within three ticks on target zero and truncates extras. `DrawingTest.all` selects the **first clip**, then tests multiple nodes with it. A new pose source alone cannot validate action selection. See [the film stand](../testbed/film/README.md#the-stand-for-combat-moves). |

### Every playtest comment

Line numbers follow the December 30 notes. The middle column is the owner's wording. Repair numbers identify responsibility. Their results are pending.

| Line | Comment | Finding → answer |
|---|---|---|
| 3 | weapons don't have weight | Ultra has hip lead, dagger has procedural arms. A1, U1–U4, F. |
| 4 | momentum attacks | Step, roll and trim can compete. M1–M2, R06–07. |
| 5 | fun first balance later | No preference follows from damage totals. Blind gate F before tuning. |
| 6 | block needs to be instant and override current ability | Busy gate and separate shield use. G1–G2, R03. |
| 7 | boss pathing doesn't account for blocks or getting over blocks. Players can cheese Aveline by pillering or blocking her in with blocks. If fought in a more natural setting she gets stuck in recessed water pools. Fix this mob boss wide. Boss stagger bar doesn't seem to fill up with attacks. | Distance can stop chase without reach. Zero light gain and phase locks can hide progress. #784 and #783, B1, R09. |
| 8 | sigl based casting but from a gameplay point of view the difficulty fo the patterns is too high. | Outside the ten melee audits. Magic trace Rules checks mean and worst distance. #787. |
| 9 | melee weapons should not hit grass or be able to mine as to keep them fully combat focused. | First legacy shape decides even on sword. #785, X2. |
| 10 | The wand basic spell does too much damange by default. | Outside the melee audits. MagicConfig.Bolt defaults to 4 per .6 s. Actual shot unknown. #786. |
| 11 | For black and in terms of damage reduction a shield. | Read as a mitigation comparison. Sword base 60% in 120°, shield stops eligible frontal hits. Keep both as controls, G2. |
| 12 | Perfect blocks release a fast quick attack as the reward ontop of the damage mitigation. | Signal alone launches nothing. G2, A2, R04. |
| 13 | Jumping shouldn't cancel the weapon animation, lets interweave jumping animations to work mid combos. | Carry suppresses jump, ordinary air can mix out feet. M2, A1, R02. |
| 14 | Reach should not be longer than the weapon can swing. | Arc and scaled edge both risk overshoot. C1–C2, R05. |
| 15 | For the great sword dash stepping on every swing. | No ordinary item. Add one separately, W1–W2. |
| 16 | feather weight dual wiedling should work. | Both stacks must qualify at default grip. #789, R08. |
| 17 | Custom animations for two featherweight greatswords. | Guess loses graph and dedicated motion. W3, R08. |
| 18 | Rolling and attacking is an example of it "almost working" | Late tap can wait until roll end but loses old link. M2, A1, R07. |
| 19 | Ultra greatsword is an example of the closest of what I am looking for in terms of. | Authored legacy motion. Preserve #788 before U1–U4. Owner veto at F. |
| 20 | What a player sees in first person does not have to match what happens in third person. Each one should be catered to each perspective, no need to force the same animations per weapon. Each should be good on its own. Players should feasibly be able to attack and be animated, in terms of capabilities, like the aveline boss. I don't mean to copy her fighting, but just interms of combat fidelity. | Separate eye tracks exist. Player lacks exported support intervals. P1–P3, A1–A3, B1. |
| 21 | Monster hunter daggers should be what we expect to be capable within our combat engine. For a dual dagger role it instead works like the monster hunter role. Notice how the roll does damange A perfect perfect should execute an offensive dash. | Post-roll entry cannot damage during roll. Dagger pair needs evade dispatch. K1–K2, R07. |
| 23 | Hammers should be like the monster hunter hammers. Hammers are now these large hammers, no longer small hammers. Hammers should have high stagger. | Already large, factor 1.35. Arc cannot identify head. H1–H2 and #783. |
| 25 | Sword and shield combat. Perfect parries cause a shield pushback attack. | No automatic shove. Off blow requires pair today. G2, A2, R04. |
| 27 | Solo sword attack animations should be like the same with or without shield. | Same graph, no shield clearance guarantee. A1–A2, S. |
| 29 | Jumps should allowed as part of the combat system. In short, movement becomes a core of combat changing attacks and animations all flowing together. | Link reuses Ask. Choose with current footing at yield. I2, M2, R02. |
| 31 | Something that monster hunter does very well is heavy weapons are slow, but still manage to feel fast. The core of it is how well everythign chains. | Thrust checks at 7 of 45. Keep prompt load and brief release. U1–U4. |
| 33 | Epic fight does natural full body attack animations. Our current engine seems to fake this and focuses primarly on arms. Our own bosses, Aveline, look correct for combat and now it is time to expand it to players. | Sword keys already include legs. Compare baked vs final feet and grip with Aveline. #790, P1–P2, B1. |

Two parallel checks follow review §7. #786 should identify item, ornament, spell, charge and projectile first. Compare armor, range, mana, cooldown, interrupts and time to defeat one target with sword, bolt and successful sigil. Reduce only the identified base attack. #787 should replay ordered correct, shaky, reversed and incomplete strokes at tolerance 1 and 1.25, moving and under pressure. Measure first success, time, rejection reason and false accepts per sign. Simplify confused shapes before relaxing all signs. Both can start now because neither depends on a new combat clock.

## 2. Gap matrix

The engineering comparison uses the supplied Epic Fight research §§1–8 only. Its seconds are authored time. Its sword and greatsword examples both have .10 s of danger despite very different recovery. Monster Hunter: World supplies the feel test of positioning mass, committing and leaving openings. No inference about its internals. Severity describes play impact. Confidence concerns the mechanism. R = shared runtime, C = combat policy, A = authored performance, P = presentation.

| Capability and reference | SLOP evidence → visible consequence to test | Severity / confidence | Owner, change and pass test |
|---|---|---|---|
| Timed permission independent of blend | 02 B, short pre-end gate → silence on impact | High / high | C save one tap. R01 returns once. |
| Immediate defense through commitment | 08 Guard, separate gates → refusal or overlap | Critical / high for refusal | C + R cancel by generation. R03–04 show cover and one reply. |
| Whole-body transitions and selective masks | 07 What a join keeps, pose offset without velocity → stale arm or floating sole | High / medium | A + P catch with supported weight. R02/06 survive breaks. |
| Motion during joins, deliberate heavy turn | 02 C, 03 What carries the body, different movement and aim clocks → late surge or flick | High / high for clocks | R split steps, C lock aim. X1 produces a punishable miss. |
| Joint-linked collision | 06 Can one path serve both? Compact path already avoids rig traversal. Adaptive relative advance improves on a fixed sample count. Legacy arc admits empty space. | Critical / high | R + A calibrated sweep. R05 shows both inclusion and rejection. |
| Several blows, one intended payout | 06 One victim per intended blow, per-entity attempts → parts may crowd out owners | High / high for keys | R reserve owner, C share effects. R09 matches ledger. |
| Same action under AI and input | 04 One phase-one exchange already shares engine. Beast and zombies vary. Range alone can strand a boss. | High / medium | C engagement check. B1 and X3 show fair escape. |
| Conditional style and pairs | 10 Which profile, which attack, which picture? → two swords lose their graph | High / high | C select ordered style, A two paths. R08 loses only pending contacts. |
| Multiplayer reconstruction | 05 Ordering and correction, node match and separate queues → stale attack risk | Critical / medium | R reconcile the full decision. R10 converges after rejection. |
| Creator preview and validation | 09 What a pass proves, wrong sampler → false approval | High / high | R validate loaded profiles. P show final steel. Change only middle and see both trace and film change. |
| Independent feedback and view | 07 Where the camera separates, own keys exist, untracked offhand declines → shield may obscure aim | Medium / medium | P + A frame both. F preserves outcome with all accents off. |

## 3. Target and alternatives

**Adopt review §§5.1–5.2 with a focused replacement.** Simply adding earlier links and more clips is cheap and pack-safe. It still leaves `Walk.waits`, guard, pending legacy reports and trim on different schedules. Replace their voluntary action arbitration and the whole-tick movement handoff. Keep `Graph`, `Plan`, `Timing`, `Run`, `Course`, `Sweep`, damage hooks, vanilla collision and the core driver. The cost is a versioned contract, coordinated client/server update and replay migration. Stage per profile. A full engine rewrite would discard the sword/Aveline control without solving missing choreography.

```mermaid
flowchart TD
  Input[Player keys and equipment] --> Policy[Combat policy]
  AI[Boss choice or mob goal] --> Driver[Core MoveDriver]
  Driver --> Order
  Policy --> Order[Server ordered requests and interrupts]
  Art[Room performance and calibrated item] --> Bake[Validated revision]
  Bake --> Plan[Graph path and surfaces]
  Plan --> Course[Run and Course by actor and visit]
  Order --> Course
  Course --> Motion[Travel through vanilla collision]
  Motion --> Sweep[Accepted segments and swept surfaces]
  Sweep --> Results[Defense damage reaction and rewards]
  Results --> Order
  Results --> Sync[Confirmed state and event IDs]
  Motion --> Sync
  Sync --> View[Owner prediction and observer playback]
  Bake --> Clips[Body eye and support tracks]
  Clips --> View
  View --> Film[Final grip sole steel and cues]
  Sync --> Film
```

### One decision at a time

Physical state owns feet, facing, velocity, support and impulses. Action state owns commands, phase, costs, legal exits and hit history. Presentation owns interpolation, joints, camera and cues. The following order is normative for the trial.

1. **Receive (R).** Bind the connection to actor and life. Sequence down/up, hold, guard, roll, steering, aim and ability slot together. Associate server-observed swaps with the same queue before deferring movement. Stamp receipt, generation and equipment revision. AI submits actor, move ID, entry bearing, approach, target hint and callback via core. Check rate, finite inputs, permissions, cooldowns, real hands and hold duration server-side. Never accept a client target list for a converted move or backdate a guard.
2. **Choose (C).** Death, unload, dimension change, disarm, forced stagger or break first. Then eligible guard, evade, granted response, ability or attack, ordinary movement. Stable sequence within priority. Held guard isn't a new raise. A legal woven request explicitly supersedes the buffered tap, preserves its predecessor only on normal completion and spends cooldown on entry. Finishers end the phrase. An alone ability requires idle. An already committed instant effect stands.
3. **Advance (R).** Pin actor life, generation, action, node visit, graph revision, chosen way, steering, hand profiles, speed map and start. Split [start,end) at accepted commands, launch, turn limits, active edges, landings, obstruction, yield and end. Run remaining time in the successor including its travel. Limit to eight transitions per tick initially, reject zero-time loops at load and stop with a diagnostic on overflow. Snapshot speed per node, renew at yield. Ordinary wear and temporary speed changes don't restart a cut. A changed item, relevant roll, grip eligibility, shield or broken state invalidates future work even in the same slot.
4. **Move and meet (R).** For each slice plan displacement against the same world snapshot. Find the earliest stopping or contact event, advance to it and apply the accepted segment. Recompute remaining motion after interruption. Use collision queries for previews, commit via vanilla movement once per accepted segment. Never replay step sounds, fall damage or block callbacks for previews. Check predicted versus actual endpoints before damage. On disagreement discard speculative contacts and resweep actual movement. Process actors in stable ID order. Don't advance anyone through a future stagger first.
5. **Resolve (R + C).** Sort by due time, original contact time, solid before victim at equality, actor, visit, blow order, owner and part ID. Accepted defense already applies to unresolved ties. Recheck eligibility after every result. Earlier interruption wins, including stable-order ties. Reject simultaneous trade snapshots for now because nested vanilla hurt can kill or disarm the next actor. Keep boss phase exceptions. Use the existing bounded four-tick creature history for eligible player attacks, current PvP, delayed creature-to-player judgment. Log missing history, teleports and box changes. No extra box inflation. Preserve original obstruction and reject a newly blocked line too.
6. **Commit (R).** Reserve (life, action, visit, blow or explicit shared group, victim owner) before callbacks and before counting toward 16 distinct owners. Keep first part, time, normal and point. A stopped, blocked or immune attempt cannot retry. Resolve through normal armor, shield, immunity and authorized hurt-pause rules. Emit reason, damage/absorption loss, stagger, interrupt, reaction, impulse and cue IDs. Deduplicate nested owner forwarding. A later independent blow gets a new key. Persist only committed costs and effects across cancellation.

**Combat policy for payoffs, review §4.7 adopted.** Charge a heavy or evade once at start even on a miss. Keep ordinary sword wear fractions. For paired flurries explicitly split damage, stagger, push, exhaustion, proc credit and resource gain by blow. Cap each budget per owner per action, wear per striking hand independent of victim count, shared rewards once per phrase. Keep HitShare for effects. Merge display reactions separately. A .5/.25/.25 trial gives at most one total budget even if all land. Mark valid milestones and finishers by ID. Miss, swap, guard, timeout or illegal branch resets credit. A loop, borrowed ability or short path cannot pay a full phrase by node count. Preserve ultra's five successful lights reward. Log balance warnings while testing feel.

### Requests, footing and defense

Adopt review §5.3's distinct **ask / yield / entry**. Retain the first valid attack and direction, record later clicks as ignored. Only that press may upgrade to heavy. Open the wrath return at 3.2 through 8, keep the settled late link through 18. Dispatch at 8 or later. A hold still undecided at 8 can settle late. Require a fresh press after expiry. Start a heavy from a marked loaded catch when funded and due, initially at 8 or later. Reject an automatic early cut at 5 because it deletes the catch. First matching exclusive rule wins. Latch damage, blocked, wall and perfect events when resolved. Determine whiff after the last attempt. Read rising, falling, landed, sprint, support, accepted travel and held controls at exit. Provide a default or explicit refusal. Keep separate gameplay and cosmetic markers.

**Adopt §5.4.** Use differences of cumulative curves rotated by permitted facing. Carry only positive projected incoming speed above the part already in the curve, capped by the profile's remaining travel and stopping room. Consume that allowance once. Negative projection needs a heel brake before reversal. Backpedaling alone gives no reverse dash. Clamp sprint and potion gains. Combine trim as a bounded alternative distance on the same step, never a second velocity writer. Record actual path segments, fractions and slide after vanilla collision, target spacing and ledge checks. Discard denied components immediately. Keep gravity, platform travel and outside impulses once. Bound air steering. Separate wading from swimming. Ordinary takeoff, ceiling and landing preserve time and spent blows. Release the sole, tuck, then land with a sink based on vertical speed. Only explicit launch nodes can issue an extra impulse. Failed plunge or lost floor gives a harmless fall without ground effects.

**Adopt §5.6 with an offense lock.** Route a remappable guard bind before interaction. Keep Use for doors and ordinary shield use. Both guard sources enter the same transition. Predict cover locally on down. On server acceptance stop the swing, ability or roll, including protection, remaining voluntary motion, old hold until button-up, buffered input, deferred callbacks, counted links, legacy waiting IDs, rewards pending dispatch, dash and hand-back. Advance generation. Allow fresh movement and defense immediately. Keep paid stamina, cooldown, resolved results and outside impulse. Delay ordinary renewed offense until the old recovery deadline to prevent guard speeding up heavy chains. Compare a two-tick lock after lowering as the faster alternative. Both defend instantly.

Keep directional checks, piercing and bypass exceptions. Pay eligible ordinary costs once per source blow. Weapon stamina failure breaks guard. Shield retains its distinct costs and durability. Hold cannot clear break. Keep inclusive fresh perfect ages 0–5 weapon, 0–7 shield, rearm ten ticks from lowering. Resolve simultaneous incoming protection as a group. First qualifying perfect grants one automatic response per raise. Spend the existing 15 mob stagger once for that reward, none again on the reply. Trial a short rising edge or, with shield, only an outward face push. Start after the protected group, danger [1,2), end 5. No passive cover during release. A fresh legal guard can interrupt. Resume held guard without rearming. Allow a miss, no ranged free hit, no recursion, no forced displacement of immovable bosses. Invalidation clears the grant.

**Disputed hit, R03.** Start woven pass at phrase tick 8. Its 160-tick cooldown is spent. Contact spans phrase 14.6–17.2. Place outgoing and frontal incoming touches at 16, pass age 8.

| Accepted guard time | Result on this server |
|---|---|
| 15.99 | Stop there. Catch from the current blade side, brake foot down, cover on first protected frame. Neither the remaining step nor the outward hit survives. Judge incoming against guard. |
| 16 before resolution | Same. Protection precedes tied offense. A perfect can launch only the new response. |
| 16.01 after commit | Keep both resolved outcomes and distance. Cancel remaining step to pass age 10.5, later victims and return to middle. |
| Old boss sweep due at 17 | For a slice ending at 14 with 150 ms delay, test saved steel against current player motion at 17. Guard at 16 can still protect. A completed judgment is final. |

Fractional commands here are replay probes. Live receipt uses the next uncommitted server boundary. Record receipt and execution separately.

### Geometry, replication and packs

**Keep a rigid path for rigid weapons.** Review §4.5 is right about visible reach. Change its preferred remedy. [The existing length decision](combat-moves.md#the-rhythms) favors longer weapons over extra steps. Preserve rolled values on disk. Map them to visible length about the grip within proven model limits. Cap unmatched excess and explain effective length in the tooltip. Recompute spacing from that same geometry. No extra lunge for static models. Inset damage segments so thickness including numerical allowance fits the visible striking surface. Use swept head and shield face sections, separate harmless shaft for solids. Test both coverage of intended metal and containment of damage. Use entity boxes or named part volumes, never promise pixel-accurate victim skins.

Broad-phase by swept bounds, split at track and speed keys. Compare earliest moving surface and grip-to-edge obstruction against block collision shapes, including corners and ceilings. Keep eye clearance as an additional restriction. Noncolliding grass neither stops nor breaks. Deflect into a short catch on first solid and end that stroke. Defer slide variants until a second use. Test rotation between samples, blocked grip and tip-only occlusion. No hit past a solid. Mark independent spell threats separately.

A gameplay skeleton can sample parent chains like the research benchmark. It adds server pose and blend cost and still needs calibration. Try a hybrid only when a deforming claw or measured grip correction cannot follow a rigid path. Bake only the necessary joint transforms and verify against final poses. Never maintain a second hand-drawn damage path. Server classes read compact transforms and metadata only.

**Adopt §5.7.** Replace `engine_16` with a new negotiated capability for changed packets. Reject incompatible peers with required revision. Send the pinned identity plus acknowledged contiguous input and explicit skips, terminal disposition per queued command, server phase/start, entry and clip offset, mirror, lengths, pass corners, facing, lock/flight, guard, anchors, accepted feet and cancellation reason. Update on change and drift, including player face turns. Use deltas only from a known base. After spawn send a complete current snapshot, including hold, roll and guard. No retroactive cues. Keep 64 recent commands initially. On mismatch restore confirmed simulation immediately, replay only still-valid outstanding inputs once without payments, request full state on overflow. Smooth free joints only. Key audiovisual events by action identity, blow, owner, kind and occurrence. Drop stale ends and duplicate reactions.

**Creator example.** Follow [07, “Adding a weapon today”](combat-audit/07-motion-pose.md) and [Drawing moves](../mods/combat/art/README.md). A module with a registered `forge:falchion` can start with `data/forge/slop_combat/weapon/falchion.json` using today's fields.

```json
{"items":"forge:falchion","moveset":"slop_combat:sword","priority":10}
```

1. To change stance, switch that moveset to `forge:falchion`. Supply `moveset/falchion.json`, guard, grip and `moves.light` pointing to `forge:return`. Reuse compatible heavy by ID. Keep required legacy lights for today's codec. Key ready, fight, sprint and guard under `assets/forge/slop_combat/animation/falchion.json`. A proposed versioned profile binds stance, rig, calibrated item and required graphs. No new Java weapon switch.
2. Draw `clips/forge/return.gltf`. Compile with `:mods:combat:compileClips`. Today outputs land in Combat. Package generated `path/return.json` and client `clip/return.clip` under the same namespace in the contributing module. Add `graph/return.json` with ways, node, clip, step, turn, unique blow, track, edge and links. A proposed companion record per graph adds ask interval, yield, entry marker, support, conditions and budgets. Preserve SLCP v1. Reuse nodes by graph ID, override by a new ID for incompatible rigs.
3. For twins supply `dual/twins.json` with ordered main/off item selectors, light entries and dedicated moves. Bake both blade tracks and name separate blows. Config beats data, then specificity, priority and ID. Require the selected style to name a valid graph. A grip-qualified pair uses the same style as Featherweight because geometry is the same.
4. For a boss-only falchion return, register a stroke via its fight file and driver, with its own approach, phase and callback. For Aveline use `first.mjs`, `first_moves.mjs`, `first_plan.mjs`, sheet bake and `boss_fight/aveline.json`. Export stand and scene too. A hypothetical obtainable scythe keeps the high-right pass, low-left catch and rising answer. Refit both grips and rebake for shorter player limbs. Give it early steering, no AI approach, player stamina, item damage and longer whiff. No loot change assumed. Morwenna's two body scythes share event and owner rules, never a player's shaft clip.

**Validation and rollback.** Stage a complete revision in effective pack order. Check all reachable nodes, durations including rest, hand and stand tracks, rig, sockets, calibration, clip hashes, transition coverage, finite limits, plant feasibility, unique blows, buffer exits and live entry bridges. Fail unreachable rules, unbounded cycles and missing declared assets. CI checks both packs. Client validates local art against the manifest without deciding gameplay. Log pack, item pair, selected style, graph/node, file, field, expected revision and reason. On reload keep the last valid bundle or explicitly disable the failed new profile at first load. For registries loaded at world start require restart. Switch only after validation and client agreement, cancel old work at a boundary. Keep prior readers, saved components and settings. Unversioned packs get a logged compatibility route. Never silently substitute an arc for a converted profile. Roll back matched server, client and pack together. Keep feature modules independent through core.

## 4. Animation direction

**Aim at a dark fantasy fighter, not a fencing manual.** The engine rows in §3 and §5 stand. Their purpose is not to replay each weapon's current clips. Each weapon gets a play style of its own down to its animations, and the feet choose the attack. A hop may power a cut. A blade may pull its fighter across the floor. Nothing here has to be possible for a person. It has to be readable, heavy and worth picking the weapon up for.

**"Cool" is these eight tests.** Judge every cell of the tables below on a pose sheet and again in Fm, effects off. One failure rejects the move.

| Test | A move passes when | Reject when |
|---|---|---|
| C1 Strike silhouette | At the first live tick, filled black from the rear three-quarter camera at eight blocks, the weapon and at least one limb stand clear of the torso and the weapon kind can be named. | Weapon overlaps the body. Two weapons' sheets for the same cell get confused in a shuffled set. |
| C2 Exaggeration | The load takes the hands behind the body's midline or above the head. Chest turns at least 60° from load to end on a light, 90° on a heavy or finisher. Hips rise or sink at least 3 px of 16. The weapon carries on a quarter of its arc past the target. | Arms swing under a still trunk. The cut stops at the target. |
| C3 The body travels | With any movement key held the root moves at least 0.5 block and both feet leave their marks. Without input the fighter may plant. | A held direction produces the planted version. |
| C4 Air | Every weapon has at least one cell that leaves the floor by its own force, and each aerial holds a clear apex pose for 2 ticks. | An aerial is the ground clip with dangling legs. |
| C5 Spins and inversions | Used where the identity below grants them. A full turn takes at most 8 ticks at speed 1 and the strike lands in its last quarter. The own view never rolls and never turns with the body. | A spin delays the answer to a press. A turn the identity forbids. A camera that follows it. |
| C6 Speed contrast | The load lasts at least twice the live span. The tip's fastest phase is at least three times its slowest. One beat of near stillness, 2 ticks or more, sits at the load or the end, never both. | Even-speed arcs. A strike slowed to show it off. |
| C7 Reads in blocks | The pose works with straight arms, closed fists and a head that cannot tilt far, from behind at play distance. The own view is drawn for itself: the weapon leaves the frame to load and re-enters to strike, crosshair clear at contact. | The idea depends on fingers, a bent spine or a camera the player doesn't have. |
| C8 Chains | The end pose is the load of at least two other cells of the same weapon. Nothing returns to the ready stance inside a phrase. | A neutral reset between two attacks. |

**What stays.** Long wind-up, fast strike, and heavy weapons that feel fast because every end is the next beginning. One follow-through is the next load. Hits come from the visible weapon and reach never exceeds it, so range comes from the feet. A grounded foot is anchored where it stands. The own view is authored apart from the body. Players get the fidelity of our bosses. The threat survives with every effect removed. The blocky arm and the [player arm rules](animation.md#players-a-fist-never-opens-an-elbow-stays-home) stand. The review's five visual lessons remain tests: predict the next side from the catch, recover from a roll onto the driving foot, let a hammer head trail the hands, give each passing blade its own lane, remove all effects without losing the threat. The three move studies below remain valid. They are the **Still** column of their weapons.

**What is dropped.** Historical fencing as the source of moves. Keep it as a library for Still cells only. Planted feet as a virtue. Force that must come from the ground. One step per blow as a ceiling. Refusing spins, flips and air because a fighter would not do them. Sober recoveries of equal length. The idea that a rebuilt weapon owes its old move list anything, except the ultra greatsword, whose timing and character are a contract.

### Movement is the input

**Rows count, columns steer.** One attack input and one heavy input, `light` and `heavy` in the contract (today a tap and a hold of the same key. A separate heavy key changes nothing here). Each press plays the next combo step. The fighter's movement at dispatch chooses which version of that step. No other keys, no sequences to memorise. An aerial or a crouch cut counts as a step like any other, so a phrase can change context on every press.

| Context | True when | Means on every weapon |
|---|---|---|
| Still | No movement key held, on the ground. | The planted version. Largest arc, no travel beyond the weapon's own step. The only standing attack. |
| Forward | Forward held, not sprinting. | Advancing version with a utility dash. Closes distance, commits. |
| Back | Back held. | Retreating cut that makes space. The body leaves first, the weapon covers the exit. |
| Side | Left or right held. Mirrored art. | Stepping off the line into the flank. The cut travels across the body's path. |
| Sprint | Sprinting on the ground. | The momentum entry. The run pays for the cut and the fighter passes or brakes through it. |
| Rising | Airborne by own jump or own launch, moving up. | The hop aerial. Quick, level or upward, keeps horizontal speed. |
| Falling | Airborne, moving down. | The descending aerial. Weapon and body come down together and the move changes on landing. |
| Landed | Within 4 game ticks after touchdown. | The catch. Knees take the landing and uncoil into the next cut. Speed from the hop is kept. |
| Crouch | Sneak held on the ground. | Low sweep on light, launcher on heavy. Hits low, ducks high, can send the fighter up. |
| After roll | The `roll` response window. | Rises from the roll on the driving foot. Low to high. |

When several are true take the first of: After roll, Rising, Falling, Landed, Crouch, Sprint, Back, Side, Forward, Still. Diagonals take Back before Side before Forward.

**Rules.**

1. **Every step answers every direction.** A cell is one of three kinds. *Authored*: its own move. *Carried*: the Still strike of that step with feet, lean and travel re-aimed by the authoring kit (#856) into the held direction, at the weapon's dash length. *Falls back to*: plays the named cell unchanged. Forward, Back and Side are never fallbacks to Still, so a held key always moves the body (C3).
2. **Utility dash.** A step's dash covers 0.5 to 1.5 blocks in at most 6 game ticks, finishes before the live span opens and never turns the facing. Each weapon states its length. Signature movement (the ultra's fifth, the dagger dash, sprint passes) may reach 3 blocks. Nothing goes farther. Dashes stop at walls and at ledges while crouched. No dash homes.
3. **Hop or fall.** A hop is air begun by the fighter's own jump or a move's launch, less than 1.5 blocks below takeoff. It offers Rising, then Falling, then Landed. Air entered any other way (a ledge, a knock) offers Falling only. Three blocks or more below the last support turns a Falling cell into its plunge: the pose holds until the floor, then strikes. Fall damage is untouched. One aerial per airtime, plus the landing it leads into. Rising is also the habit vanilla players have from bunny hopping, Falling the one they have from jump crits.
4. **Crouch.** Outside a move sneaking is as slow as vanilla. Inside a crouch cell the body travels by the cell's own dash at full speed, so crouching mid-combo costs no tempo. Sneak pressed within 4 ticks of sprinting is a slide: the crouch cell keeps the run's speed for up to 1.5 blocks. The hurt box is vanilla's sneaking box and no lower. A crouch heavy may launch its fighter into Rising.
5. **Chains.** The step counter runs on through every context and wraps after the finisher. A cell without art of its own for a later step falls back up its column to step 1, so a context always has an answer. A press saved in the air dispatches on the context true at dispatch, so a press made late in a fall becomes the Landed catch. The owner's chain on the sword: sprint-jump, press on the way up (step 1 Rising, level spin cut), land and press (step 2, falls back to Landed 1, uncoiling rising cut), hold sneak and press (step 3 Crouch, floor-wide sweep that ends coiled), jump and press (step 1 Rising again, or hold for the heavy). Four presses, four contexts, no ready stance in between.
6. **Learning without a manual.** The grammar is one sentence: *what your feet are doing is what the cut does*. It means the same on every weapon. The ready stance previews the cell: the weapon sinks when sneaking, trails when sprinting, lifts in the air. Vanilla habits already land on cells. No cell needs timing tighter than the ordinary exit window. Nothing is ever refused for a wrong context, a fallback plays. A weapon's first ◆ cells are the ones a new player finds by accident.

**Needed from the engine.** Exits already sample `rising`, `falling`, `landed`, `sprint`, `forward`, `back`, `left`, `right`, `moved`, `stopped`, `roll` and `perfect_dodge`. #855 adds openers by context and a crouch condition, #856 the variants. Beyond those:

1. **Own jump and drop.** Conditions `hop` (air begun by the actor's jump or a `flight` launch, less than 1.5 blocks below takeoff) and `plunge` (at least 3 blocks below the last support). Today `rising`, `falling` and `air` cannot tell a jump from a ledge or a knock.
2. **Landing as an event.** An `auto` exit with `when: landed` that fires at touchdown instead of at `yield_at`, for a node entered from an ordinary jump. Today only a `flight` node has `land` and `to`. With it, a node span that holds its last pose until that exit fires, bounded by the 400-tick limit.
3. **A defined `landed`.** True for 4 game ticks after touchdown (trial value in the profile rules), remembering whether the air was a hop and whether sprint was held through it. A press saved in the air must be eligible for the Landed exit.
4. **Air budget.** A per-actor count of aerial actions since last support, usable as a condition and reset on `supported`. One optional bounded hang per airtime: a node field that caps fall speed for at most n node ticks. `Motion` has no vertical term outside `flight`.
5. **Keys, not travel, for direction.** Pin `forward`, `back`, `left`, `right` to the held keys relative to the look at dispatch (walking into a wall still counts) and `moved`, `stopped` to actual travel. The contract says "actual travel and controls" for the whole list.
6. **Sprint that survives.** Starting a move must not clear sprint. `sprint` is true if sprinting at dispatch or within the 4 ticks before it. A `slide` condition: sneak pressed within 4 ticks of sprint.
7. **Crouch inside a phrase.** #855's crouch condition on every exit, not only openers. During a crouch node travel comes from the node's `carry`, not sneak speed, and that carry respects vanilla's sneak edge guard.
8. **Directional variants from one source.** #856 must re-aim root travel and lean to forward, back, left and right while keeping the strike surface fixed to the facing, and emit them as distinct exit targets with matching timing.
9. **One milestone per step.** Variants of the same combo step in any node or graph share a milestone name. T2 demands unique milestones today, so a movement-chosen version would reset the phrase and the ultra's stacking reward.
10. **Room for the variants.** Ten contexts times five steps and a heavy exceeds 64 nodes in one graph. Either variants of a node do not count against the limit, or the step counter and milestones carry across the graphs a binding requires.
11. **Stance by context.** `Binding.stance` as a map over the same conditions (sneak, sprint, air), pose only, no gameplay. It is the teaching device of rule 6.

### Weapon identities

Each weapon owns a plane of motion and a way of moving its fighter. Two weapons may never share both. ◆ marks the first playable slice of that weapon. *carried* and *falls back to* are defined in rule 1. "falls back to: Still 1" names column and step. The sheets in [combat-moves.md](combat-moves.md) describe today's moves and yield to these tables weapon by weapon at promotion. An unmarked authored cell is direction for later PRs under the same art row. Dash lengths are trial values.

#### Sword, with and without shield

**Fantasy:** the complete killer, never where the last cut ended. Everything is available and nothing is extreme. **Rhythm:** quick, quick, long. Restarts from any context without a seam. **Trick:** the orbit. Every Side cut steps a quarter circle around whatever the fighter looks at, so the sword fights in rings around an enemy. Dash 0.8. **Air and crouch:** one level spin on the way up, an edge that lands with the boots, a floor-wide sweep and a heavy that draws the fighter into the air. **Never:** head over heels, a dragging blade, or two cuts from the same planted feet while a key is held. Diagonal lines only. Level rings belong to the greatsword.

The steel is the same with and without a shield. The shield arm trails as a counterweight in every cell and comes forward only to guard. A perfect block answers by itself: the rim punches out behind one driving stride, the target is shoved back and the sword is already loaded for step 1.

| | Still | Forward | Back | Side | Sprint | Rising | Falling | Landed | Crouch | After roll |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | ◆ Diagonal from the right shoulder, hips snap, blade ends low left. | ◆ Skipping lunge, rear leg straight behind, same diagonal lands with the lead foot. | ◆ Back-skip while the tip flicks up under the chin. | ◆ Quarter orbit, blade trailing across the flank it passes. | Passing cut: run through, blade held level behind the hip. | ◆ Knees tucked, one level spin, blade a flat disc around the body. | Blade high behind the head, drops with the body, edge lands with the boots. | ◆ Deep knee takes the landing, body uncoils into a rising cut. | ◆ Free hand on the floor, shin-high sweep through a half circle. | Up off the outside foot, cut climbs from knees to shoulder. |
| 2 | ◆ Waist-high back cut left to right, chest thrown open. | carried | carried | Orbit continues, back cut delivered over the leading shoulder. | falls back to: Forward 2 | falls back to: Rising 1, mirrored | falls back to: Falling 1 | falls back to: Landed 1 | Rises out of the crouch, upward slash from knee to sky. | falls back to: After roll 1 |
| 3 | ◆ Up on the toes, long overhead, blade buries to knee height. | Leaping overhead: both feet leave, land with the edge. | Overhead falls while the feet slide back out of reach. | carried | falls back to: Forward 3 | ◆ Overhead begun at the top of the hop, blade hung behind the head. | falls back to: Falling 1 | falls back to: Landed 1 | ◆ Full-circle floor sweep on one knee, ends coiled to spring. | falls back to: After roll 1 |
| Heavy | Blade loaded behind the back, released as one long lunging cut. | Running thrust, body a straight line behind the point. | falls back to: Still | falls back to: Still | falls back to: Forward | falls back to: Falling | Point-down plunge, lands kneeling, wrenches free. | falls back to: Still | ◆ Skyward draw: upward cut that lifts the fighter into a hop. | falls back to: Still |

#### Ultra greatsword

**Fantasy:** an executioner hauling a slab too heavy to carry. It is thrown, and the fighter follows it. **Rhythm:** a slow count of four that answers every press at once with a lift, then the directed fifth. **Trick:** the drag. The point rests on the ground between cuts and the blade leads the body. The last blow is a movement the player directs. **Air and crouch:** the one weapon that goes head over heels, in the heavy's front flip. In the air the fighter hangs from the blade, never the reverse. **Never:** light, upright at rest, twirled in the hand, or quick little steps. Never a floating ring. That is the greatsword.

Every cell marked *Preserved* is today's move under the preservation contract in §5: comparison beats, durations and requested advances unchanged. Apply C1–C8 to them only through the blind A/B there. The held thrust keeps its place after the fourth light. Everything else in the table is added around them.

| | Still | Forward | Back | Side | Sprint | Rising | Falling | Landed | Crouch | After roll |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | ◆ Preserved. Dragged blade torn off the ground into a flat sweep. | falls back to: Still 1 (already advances 0.5) | carried | carried | ◆ Preserved. Blade ploughs behind the run, the wide brake swings it past. | ◆ Point stays planted, fighter vaults over the pommel and tears it after. | ◆ Preserved. Wound up in the air, lands and unwinds slantwise. | Knees deep from the landing, blade hauled off the floor into the sweep. | ◆ Flat of the blade skims the floor in a wide ankle-height drag. | ◆ Preserved. Roll leaves the blade behind, stand and let it follow. |
| 2 | ◆ Preserved. Level return, body leaning far away from the blade. | falls back to: Still 2 | carried | carried | falls back to: Still 2 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Landed 1 | falls back to: Crouch 1 | falls back to: After roll 1 |
| 3 | ◆ Preserved. Whirlwind, whole body turns under the level blade. | falls back to: Still 3 | carried | carried | falls back to: Still 3 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Landed 1 | falls back to: Still 3 | falls back to: After roll 1 |
| 4 | ◆ Preserved. Overhead from full stretch into a deep crouch. | falls back to: Still 4 | carried | carried | falls back to: Still 4 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Landed 1 | falls back to: Still 4 | falls back to: After roll 1 |
| 5 | ◆ Preserved. Dash cut: two blocks leaning, blade cuts low as the feet stop. | falls back to: Still 5 | ◆ Preserved. The directed finish thrown backward as a short hop. | ◆ Preserved. The directed finish taken two blocks to the side. | falls back to: Still 5 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Landed 1 | falls back to: Still 5 | falls back to: After roll 1 |
| Heavy | ◆ Preserved. Front flip slam: body goes over the hilt, feet land, then the blade. | falls back to: Still (already travels 2.6) | falls back to: Still | falls back to: Still | falls back to: Still | falls back to: Still | falls back to: Falling 1 | falls back to: Still | Shoulder under the flat, heaves the slab upward as a launcher. | falls back to: Still |

#### Greatsword

**Fantasy:** a grand waltz with a partner heavier than the dancer. The blade never stops and never comes back the way it went. **Rhythm:** legato rings, one long silence while the blade goes round overhead. **Trick:** a dash-step on every swing, the heavy included. With no key held it goes along the look. A held key redirects it, so the fighter changes ground with each blow and never fights from the same tile twice. Dash 1.2. At touching range it brakes into a pivot. **Air and crouch:** the ring carries on overhead through a hop with the body hung under it like a bell. Crouched, the fighter ducks beneath their own blade. **Never:** dragging, touching the ground, a halt, or going head over heels. Level and tilted rings only.

| | Still | Forward | Back | Side | Sprint | Rising | Falling | Landed | Crouch | After roll |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | ◆ Dash-step along the look, cut rises from low right to the brow. | ◆ Longer glide, rising cut arrives with the lead foot. | ◆ Glides back, rising cut sweeps the ground just left. | ◆ Glides across the line, cut rises along the flank. | Blade streams behind, first braking step throws it forward and up. | ◆ Ring passes overhead once, body hanging beneath like a bell. | Blade falls over the shoulder, feet are down before the edge. | falls back to: Still 2 | Ducks under the ring as it drops to knee height. | Up off the outside foot into a wide low ring. |
| 2 | ◆ Step to the other side, ringed back cut level through. | carried | carried | carried | falls back to: Forward 2 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Still 3 | falls back to: Crouch 1 | falls back to: After roll 1 |
| 3 | ◆ Full ring at chest height, hips a quarter turn ahead. | carried | Ring thrown wide while the feet withdraw two short steps. | Travelling ring: a full turn that moves a block sideways. | falls back to: Forward 3 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Still 3 | falls back to: Crouch 1 | falls back to: After roll 1 |
| 4 | Point swings into line, thrust over the crossed arms. | Thrust rides the dash, arrives at full stretch. | carried | carried | falls back to: Forward 4 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Still 4 | falls back to: Still 4 | falls back to: After roll 1 |
| Heavy | Pommel at the shoulder, then a vertical release behind a long dash. | carried | carried | carried | falls back to: Forward | Vertical ring begun in the hop, cut lands with the feet. | falls back to: Rising | falls back to: Still | Rising vertical ring from the knee that lifts the fighter. | falls back to: Still |

#### Twin greatswords

**Fantasy:** a threshing machine with a person for an axle. Two blades too long to pass near the body, so they orbit at arm's length on opposite sides. **Rhythm:** overlapping. One blade is always cutting while the other loads, so the gaps are half as long as a single greatsword's and nothing lands together until the scissors. **Trick:** the counter-turn. The blades pull in opposite directions and a held key lets one win: the body turns half a circle per blow and drifts that way. Dash 0.9. **Air and crouch:** in a hop the body lies level between the blades like a propeller's hub. Crouched, both points stab the ground behind and fling the fighter forward. **Never:** a scaled dagger clip, a blade near the chest, both blades on one line before the finisher, or the waltz's single silence.

| | Still | Forward | Back | Side | Sprint | Rising | Falling | Landed | Crouch | After roll |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | ◆ Low outside cut from one blade while the other climbs high. | ◆ Half turn forward, low blade leads, high blade follows round. | carried | ◆ Counter-turn: the near blade wins and drags the body sideways. | Both blades trail wide like wings, then clap forward at knee height. | ◆ Body level between the blades, one full propeller turn. | Both blades overhead, crossed, driven down either side of the landing. | falls back to: Still 2 | Both points stab behind, arms fling the fighter forward and low. | falls back to: Still 1 |
| 2 | ◆ Exchange: the high blade falls, the low one rises outside it. | carried | Exchange made while backing, blades crossing in front as a fence. | carried | falls back to: Forward 2 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Still 3 | falls back to: Crouch 1 | falls back to: Still 2 |
| 3 | ◆ Staggered scissors: blades close from both sides a beat apart. | Scissors closed at the end of a lunging stride. | carried | carried | falls back to: Forward 3 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Still 3 | falls back to: Still 3 | falls back to: Still 3 |
| Heavy | Both arms flung wide, two full turns, blades at different heights. | The two turns travel two blocks along the look. | falls back to: Still | carried | falls back to: Forward | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Still | falls back to: Crouch 1 | falls back to: Still |

Two eligible ultras take this table with their own calibration, a slower clock and the outside exchange only. Their follow-up stays in W3.

#### Dual daggers

**Fantasy:** the thing that was in front of you and is now behind you. A predator that lives inside the other fighter's reach. **Rhythm:** bursts of three with the pauses made by movement, never by recovery. **Trick:** the roll is an attack. It goes low past the target with a lead cut and a trailing cut, and a perfect dodge releases an airborne dash along the held direction. Dash 1.0. **Air and crouch:** the most airborne weapon. It may corkscrew and go head over heels. Crouched it runs on three points with one blade on the floor. **Never:** standing square in front and trading, an arc wider than the shoulders, both blades on one lane, or a heavy landing.

| | Still | Forward | Back | Side | Sprint | Rising | Falling | Landed | Crouch | After roll |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | ◆ Lead hook across the throat line, rear blade cocked at the ear. | ◆ Darts in under the lead hook, shoulder almost touching. | ◆ Springs back, both blades crossing in front as it leaves. | ◆ Slips past the shoulder, lead blade dragged along the ribs. | Low run, both blades trailing, opens them through the pass. | ◆ Corkscrew: body turns on its long axis, blades cut in turn. | ◆ Head-first dive, blades together, tucks and lands in a roll. | falls back to: After roll 1 | Three-point scuttle, one blade on the floor, hamstring cut. | ◆ Out of the tuck facing back, reverse stab behind the hip. |
| 2 | ◆ Trailing cross from the other hand, hips already leaving. | carried | carried | Second slip continues round to the back. | falls back to: Forward 2 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: After roll 1 | falls back to: Crouch 1 | Low chase: two skimming steps and a rising hook. |
| 3 | ◆ Both blades punch in, then rip apart outward. | Leaps onto the target's line, both blades driven down. | Backflip off the double cut, lands a block and a half away. | carried | falls back to: Forward 3 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: After roll 1 | Springs from the crouch, twin upward rip that leaves the floor. | falls back to: After roll 1 |
| Roll | ◆ Low lateral tuck past the target, lead cut then trailing cut. | ◆ Tuck straight through the lane, cuts left and right of it. | Tuck away, one blade flicked back along the floor. | falls back to: Still | falls back to: Forward | falls back to: Falling 1 | falls back to: Falling 1 | falls back to: Still | falls back to: Still | falls back to: Still |
| Perfect dodge | ◆ Airborne dash along the look, body level, blades leading like horns. | ◆ The same dash, a block longer. | Dash thrown backward, blades crossed toward the threat. | Dash across the lane, one blade trailing through it. | falls back to: Forward | falls back to: Still | falls back to: Still | falls back to: Still | falls back to: Still | falls back to: Still |
| Heavy | Both blades reversed, hammered down together from a short jump. | carried | falls back to: Back 3 | carried | falls back to: Forward | Spinning rise, blades out, a turn and a half, cuts on the last half. | falls back to: Falling 1 | falls back to: Still | falls back to: Crouch 3 | falls back to: Still |

Protection, damage and token rules of the roll and the dash stay as trialled in the table under "Weapon trials" below. The dash follows the held key and never homes.

#### Solo dagger

**Fantasy:** the knife in the alley. One point, one free hand, and patience. **Rhythm:** stop and start. A long stillness, a single exact stab, stillness again. **Trick:** the free hand. It posts on the floor, braces the pommel and pushes off the target, and Forward steps in until the shoulders touch. Dash 1.2 forward, 0.6 otherwise. **Air and crouch:** one plunging point with both hands on the pommel. Crouched it waits coiled with the free hand down. **Never:** a flurry, a roll that cuts, a wide slash, or a second blade's rhythm. Point first, always. Whatever the pair does in threes this does once.

| | Still | Forward | Back | Side | Sprint | Rising | Falling | Landed | Crouch | After roll |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | ◆ Short outside slash at the wrist line, body barely moves. | ◆ Step in to touching, stab under the ribs, free hand on the shoulder. | ◆ Free hand shoves off, the knife flicks as the body leaves. | ◆ Slip to the flank, stab delivered backhand behind the elbow. | Runs past the hip and hooks the point in behind. | Free hand reaches up, the knife hand punches straight overhead. | ◆ Both hands on the pommel, whole body behind the falling point. | Lands on the free hand, sweeps the point across the ankles. | ◆ Coiled on the free hand, springs out along the floor point first. | falls back to: Crouch 1 |
| 2 | ◆ Tight return over the forearm, elbow tucked. | carried | carried | carried | falls back to: Forward 2 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Landed 1 | falls back to: Crouch 1 | falls back to: Crouch 1 |
| 3 | ◆ Straight thrust from the hip, free hand thrown back. | Thrust driven two steps deep, shoulder behind it. | carried | carried | falls back to: Forward 3 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Landed 1 | falls back to: Crouch 1 | falls back to: Crouch 1 |
| Heavy | Free hand braces the pommel, both arms drive the point home. | carried | falls back to: Still | falls back to: Still | falls back to: Forward | falls back to: Falling 1 | falls back to: Falling 1 | falls back to: Still | Rising stab from the floor that carries the fighter upright. | falls back to: Still |

#### Hammer

**Fantasy:** the head has the will. Two and a half blocks of weapon with a 1.75-block head, and the fighter is the smaller object on the end of it. **Rhythm:** a pendulum. A long moving gather, a moment hung at the top, then the crash. **Trick:** the head trails the hands and throws the fighter. The gather is carried while walking or sliding, and after a hit on the ground the fighter vaults over the planted head into the air. Dash 0.6, the vault 1.5. **Air and crouch:** in the air the body turns around the head, never the head around the body. The crouch is the scoop, the rising launcher. **Never:** a head that leads the hands, a hammer held still aloft, quick alternating blows, or a level ring. Vertical planes only. The haft never hurts.

| | Still | Forward | Back | Side | Sprint | Rising | Falling | Landed | Crouch | After roll |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | ◆ Scoop: head dragged off the floor behind, swung up under the chin. | ◆ Two dragging strides, scoop rises at the end of them. | Head heaved up between as the feet go back. | Step across, scoop rises along the vacated line. | Head bounces along behind the run, the brake swings it up. | Hands go up first, the head follows late through the hop. | ◆ Overhead drop: body folds around the head, all of it lands at once. | ◆ Head planted, fighter vaults over it and hauls it after. | ◆ Deep squat, scoop from behind the heels that lifts both feet. | Roll ends under the haft, shoulder heaves the head up. |
| 2 | ◆ Overhead drop from the top of the scoop, knees to the floor. | carried | carried | carried | falls back to: Forward 2 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Landed 1 | falls back to: Crouch 1 | falls back to: After roll 1 |
| 3 | ◆ Head rebounds off the ground, second drop from higher. | Rebound carries the fighter a stride, drop lands ahead. | carried | carried | falls back to: Forward 3 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Landed 1 | falls back to: Crouch 1 | falls back to: After roll 1 |
| Heavy | Low moving gather, head behind the knee, released as a tall drop. | The gather slides forward, released at the end of the slide. | carried | carried | falls back to: Forward | Forward somersault around the head, drop lands under it. | falls back to: Rising | falls back to: Still | falls back to: Crouch 1 | falls back to: Still |

On a miss the head buries and the fighter rebounds sideways around it. On a hit the catch is short. Ground effects need a landing. High stagger sits on the head alone.

#### Axe

**Fantasy:** the butcher at the block. The axe bites, stays in, and is torn out. **Rhythm:** uneven pairs, ONE and, a chop and its rip on a single press. **Trick:** the bite moves the fighter. While the head is in, a held key decides the rip: Forward hauls the fighter past the target, Back tears out with a step away, Side swings the body round the stuck head like a gate on a hinge. Dash 0.6, the haul 1.0. **Air and crouch:** a falling chop with both feet off the floor. Crouched, the beard hooks an ankle and pulls. **Never:** a clean line that flows through, a spin, a thrust, or a blow that does not stop in something. Where the sword passes, the axe stays.

| | Still | Forward | Back | Side | Sprint | Rising | Falling | Landed | Crouch | After roll |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | ◆ Falling chop with a stamp, head stays in, torn back to the hip. | ◆ Chop, then the fighter hauls past on the buried head. | ◆ Chop, then rips free with the whole weight stepping away. | ◆ Chop, then swings round the stuck head a quarter circle. | Running chop that drags the fighter to a stop on its bite. | Chop thrown upward under the jaw, feet leave after it. | ◆ Both hands, both feet off the floor, chop lands before the boots. | Stamp of the landing drives the chop down with it. | ◆ Beard hooks low behind the ankle and wrenches backward. | Rises chopping upward from the knee, beard first. |
| 2 | ◆ Cross chop from the other shoulder, shorter, no bite. | carried | carried | carried | falls back to: Forward 2 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Landed 1 | falls back to: Crouch 1 | falls back to: After roll 1 |
| 3 | ◆ Buried chop from full height, then the long rip free. | falls back to: Forward 1 | falls back to: Back 1 | falls back to: Side 1 | falls back to: Forward 1 | falls back to: Rising 1 | falls back to: Falling 1 | falls back to: Landed 1 | falls back to: Crouch 1 | falls back to: After roll 1 |
| Heavy | Hand slides to the end of the haft, one enormous felling blow. | carried | falls back to: Still | carried | falls back to: Forward | falls back to: Falling 1 | falls back to: Falling 1 | falls back to: Still | falls back to: Crouch 1 | falls back to: Still |

A bite needs something to stop in. On a miss the head swings through and the rip becomes a short recovery. The fighter is never held by air.

#### Mixed pairs

**Fantasy:** a fighter with two different thoughts. **Rhythm:** the main hand keeps its own weapon's count and the off hand speaks in the rests. **Trick:** the off hand never copies. It fills the main hand's recovery with its own weapon's shortest cell, and movement decides which hand opens: Forward and Sprint lead with the main hand, Back and Side with the off hand. **Air and crouch:** the main weapon's cells, with the off hand added on the landing. **Never:** mirrored hands, two identical arcs, or a pair that looks like a twin set of either weapon.

The main hand uses its own table above. The off hand adds the rows below, shown for sword with an off-hand dagger, the reference pair. Each approved combination gets its own calibration and replaces only these rows.

| | Still | Forward | Back | Side | Sprint | Rising | Falling | Landed | Crouch | After roll |
|---|---|---|---|---|---|---|---|---|---|---|
| Off 1, after main 1 | ◆ Dagger stabs through the gap the sword's diagonal just left. | carried | ◆ Opens instead: dagger flicks out as the body leaves. | ◆ Opens instead: dagger slips in along the orbit. | falls back to: Forward | falls back to: Landed | falls back to: Landed | ◆ Sword takes the landing cut, dagger follows under it. | Dagger posts point down on the floor as the sword sweeps. | falls back to: Still |
| Off 2, after main 2 | Dagger hooks back across while the sword climbs to high. | carried | carried | carried | falls back to: Forward | falls back to: Landed, off 1 | falls back to: Landed, off 1 | falls back to: Landed, off 1 | falls back to: Crouch, off 1 | falls back to: Still |
| Exchange, after main 3 | ◆ Sword falls, dagger rises inside it, hands cross and part. | carried | carried | carried | falls back to: Forward | falls back to: Still | falls back to: Still | falls back to: Still | falls back to: Still | falls back to: Still |

### Three move studies

For each study define the danger first. Directions are the right-handed attacker's. Times below pair local ticks with ms at 20 TPS. All staging and new choices are proposals. **D** marks derived stock timing or distance retained for comparison. No film measurements.

#### Sword, middle from the left

Threat is a waist-high left-to-right slice across the forward lane with the outer edge. Step out past the left heel after lock or retreat beyond the tip. Right foot bears the return, left catches it. Last steering just before 3. Punish the exposed left side after 5. Guard any time. Tap for high, hold for a loaded shoulder or weave pass.

| Ticks / ms at 1.6 | Action and performance |
|---|---|
| −4.8 to 0 / −240 to 0 | Save one tap from wrath 3.2. Yield at wrath 8, enter clip 8 D. Blade stays left. Late pickup from rest needs a short nonlive bridge. |
| 0–1 / 0–50 | Press response already visible in the tightened catch. Drive right sole into floor, hips start right. Shield stays outside left knee. |
| 1–3 / 50–150 | Chest follows, elbow clears rim, left heel lands. .6 forward and 20°/tick ceiling D. Lock at 3. |
| 3–5 / 150–250 | Wrist turns the edge through a quick flat pass. Live 3.2–5 / 160–250 D. Shield and solo share identical steel. |
| 5–9 / 250–450 | Brake on left thigh. Listen for high from 5. Let the point rise outside right shoulder. |
| 9–13 / 450–650 | Old open 9 D. Finish gathering into high at 13 D or settle. Roll may leave after current commitment. |

Hit sinks the left knee. Miss turns farther into a high pickup. Block folds elbow early. Wall stops steel and turns point down. Denied step replants left nearer, with right heel releasing if required. Guard folds the sword across the current side or raises the rim while the free shoulder brakes. A1 owns legs and blade, A2 the shield, A3 a short eye-level return with the crosshair clear. F adds a dry swish on acceleration and a distinct rim knock only on contact. Preview the rim from in front as well as behind.

#### Ultra greatsword, fourth light down the seam

Threat is a narrow descending strip from high right to just left of the lead boot. Both shoulders beside that strip are safe after lock. The broad face and hilt do no damage. Drive off the rear foot, plant the opposite heel just before the edge arrives. Lock at 6. A sidestep buys the long lift after 11. Guard anytime. Save a tap for the directional fifth or hold to brace into the thrust.

| Ticks / ms at .8 | Action and performance |
|---|---|
| Before 0, then 0–2 / 0–100 | Save the tap in the spin's catch. Immediately lift the pommel on down. Support hand slides away from guard as the rear knee folds. |
| 2–6 / 100–300 | Shift under the mass, hips start at 4, chest at 5.5 / 275. Turn at most 10°/tick until 6. |
| 5–9 / 250–450 | Start .6-block step D, finish by 13 / 650. Plant at 8.5 / 425. Pull pommel back to accelerate the tip. |
| 9–11 / 450–550 | Live on the falling edge. Old check 10 / 500 D. Start accepting fifth at 9, preserve chosen direction. |
| 11–22 / 550–1100 | Let the shoulder follow the falling tip, then move the rear foot under the catch. No tracking. |
| 22–37.5 / 1100–1875 | Carry low across the body, gather the selected finish. Yield at 37.5 D into its loaded side. No neutral reset. |

Hit compresses the leading leg, miss carries low into a longer lift. Block redirects the point outside the knee. Wall arrests the shaft, releasing the rear heel. Short footing sinks the hips under the handle. Guard turns the strong part across the threat while the point continues harmlessly. U3 owns the cut and an eye view where the pommel drops below aim. F places a low air rush before 10 and a short hard strike only on confirmed metal. Preview beside a post, then repeat after a full spin.

#### Aveline, checked first into a low invitation

Threat is the descending scythe arc down her right-to-left diagonal. Stay outside the hook's swept tip or leave the lane behind her passing right foot. Lock bearing on selection. Her visible turn is a tell. She must finish low enough for a player to punish the empty lane before an answer. No guard input for this AI. Player may guard throughout. AI can answer, reposition or yield to kneel only after the opening.

| Ticks / ms at driver speed 1 | Action and performance |
|---|---|
| 0–6 / 0–300 | Accept legal AI request at 0. Take up to ±1.6 approach D, high right guard. Entry may extend to 12 / 600 D. Test zero turn first. |
| 6–10 / 300–500 | Load back leg. Hips leave the low point at 9 / 450. Head keeps the old lane. |
| 10–12.2 / 500–610 | Chest overtakes hips. Let the lower fist pivot the shaft. Air cue at 11.6 / 580 D. |
| 12.2–15 / 610–750 | Live D. Right plant at 14 / 700, about 1.34 forward D plus approach. Cut only with marked scythe metal. |
| 15–19 / 750–950 | Left foot catches at 18.6 / 930 D. Finish about 1.73 forward D. Hold the low invitation through 19. |
| 19–23 / 950–1150 | On clean miss add four ticks of exposed recovery before a new choice. On hit allow a rising answer from 19 if legal. |

A hit lets the hook curl inward. A block opens the lower hand's angle for a wider catch. Solid contact checks the hook outside the wall. Denied approach shortens the passing plant. Forced exposure releases the attack into kneel. B1 authors the trial apart from stock, including the low hold and shaft scrape marker. F plays scrape only on solid contact. Film with a player who punishes and one who waits. The idle player must be able to point out the same opening.

### One source and two views

Adopt §5.5's room-space workflow. Change its first-person deferral. Draft the eye shot beside each approved silhouette because grips and occlusion can disqualify a cut early. Keep equal clip duration initially. Change hand arcs, apparent size and recoil freely. Share intent, dangerous beat, cancel and outcome. Never use eye geometry for damage.

* **A** blocks poses against a floor and target. Put pelvis, planted toe or heel, release, shaft sockets, slide intervals, cutting surfaces and turns on the same timeline. Mark exit side, height, velocity and support. Match compatible catches directly. Draw a short bridge for mismatched feet or a reversal. Use [player arm rules](animation.md#players-a-fist-never-opens-an-elbow-stays-home).
* **R** extends `bake.py` and `ClipCompiler` to emit cumulative travel, support and markers alongside existing glTF → clip/path. Eliminate the duplicate `sword.py` and graph step constants. Bake at quarter ticks. Verify Java interpolation every eighth tick and at boundaries. Use 16 model pixels per file unit for source hips and .9375/16 blocks per model pixel in the world. Test `Rig.fist` against `Drawing.place` before compensating in art. Mirror once. +X left, +Y up, +Z forward from feet, blade −Z in the drawing becomes +Z in the path. Aveline has a different scale and hierarchy. Her inverse step track isn't a planted sole.
* **P** samples accepted feet and phase, anchors each loaded foot to its support, fits pelvis, trunk and bounded aim, locks the single weapon and both sockets, then solves limbs with stable elbow directions. Release on missing floor. Replant before overextension. Capture outgoing position and velocity, decay offsets on free joints only. Reject impossible grip lengths at bake. Keep crouch, rider lower-body mask, slim arms, armor copies and handedness in preview. Compare final item after every correction.
* **P** previews rear three-quarter, side, defender, observer and own view at speed, then steps frames. Scrub the exact trace with sole, socket, accepted root, hurt box and sweep overlays. Restore sound, then trails from the resolved samples, then optional flash and shake. Trial a single half-tick cosmetic accent on a confirmed heavy catch after active time. Drop it on another live window, correction or defense. No simulation pause, stacked crowd freeze, delayed input or repeated cue. Reject any effect that hides a live hit.

### Weapon trials and limits of reuse

The trial decisions below stand. Where a row names moves, the tables under "Weapon identities" now say what they look like and which contexts choose them.

| Review §6 | Decision and reason |
|---|---|
| Sword | Adopt sprinting pass, air return, low roll exit, landing catch, hold conversion, rising reply and shove. Share the same main performance. A support overlay isolates rim clearance. Keep stock wrath → middle → high as control. |
| Greatsword and ultra | Adopt advancing dash on **every ordinary greatsword swing**, heavy included. At touching range brake into a pivot or clear lateral step. Alternate low pass and high return. Hold into vertical release. Keep ultra's own four advances, directional fifth and thrust. Its distances are requested steps. Film actual displacement. |
| Featherweight | Adopt separate equip and art tests. Two ordinary greatswords get low outside cut against high load, exchange and staggered scissors, never a scaled dagger clip. Test eligible ultras too. No effect-only selector since qualification already grants handling. |
| Dual dagger | Adopt low lateral roll with lead and trailing cuts, pursuit, reversal or empty exit. Trial protection ages 0–6, damage [3,4) and [6,7), perfect [1,3) of eight ticks. Detect the first otherwise damaging hostile contact before roll immunity. Exclude allies, environment, unrelated immunity, lingering repeats and empty rolls. Spend one token at exit on a directed edge dash. No homing, extra immunity or recursive reward. Defer counterfactual near-miss simulation because it could reward a blow that never threatened. |
| Hammer | Adopt low mobile charge, rising scoop, planted drop, short hit catch and lateral miss rebound. Ground effects require landing. Keep haft harmless. Put high stagger on head only. Try a finite steerable gather first. Defer indefinite hold-to-release until a second weapon needs it. |

**What one engine buys.** Ultra uses one physical edge, two linked sockets, a slow clock, early lock, long brake and heavy recovery. Daggers use two independent short tracks, separate blows and shares, lateral steer, protected tuck, fast exits and an evade grant. Both use the same clock mapping, collision, deduplication, events, correction and asset checks. New code is needed for conditional exits, one movement owner, socket constraints, protected roll dispatch, verified interception, shield contact without a pair, and owner-aware results. New art supplies weight. AI still needs navigation and phase decisions. A projectile uses a timed spawn. A deforming monster may need more transforms. None of these justifies a separate engine per weapon.

## 5. Roadmap

### How to divide the work

One row is one reviewable PR unless explicitly split into successive PRs. The animation estimates include the own view and move-specific catch variants. S = 1–2, M = 3–5, L = 6–10 focused person-days, estimates before owner review. Every row owns only its named files and symbols, its new same-name tests and its local documentation. **All other files are off limits**, especially another row's resources, shared registries and generated bundles. Java stems denote the files in the audit path keys. New stems and resource IDs are proposed. R/C/A/P are the owners in §2. Shared contract edits go through T1. Sequence changes to the same file by the dependencies below. Each integration owner wires the listed finished components. No feature imports another feature.

* **Day one, up to 20 lanes.** Reserve eight for #783–790. Start the twelve independent rows E1–E6 and V1–V6 below on fixtures, test-only files and isolated drafts. No common harness edits in those twelve except E1's new file. Start fewer if film or review capacity is full. Serialize game captures. E1 is the first new engineering PR. #788 and #790 already own preservation and sampler repair.
* **Critical path to playable evidence.** E1 + #788 + #790 → T1 → N1 → I1 → I2 → C1 → C2 → G1 → G2 → A2 → S → U1 → U2 → U3 → B1 → K2 → F. Join the parallel motion, art, validation and networking branches at S and K2. No stock ultra edit before archived controls. U4 and catalog rollout wait for F.
* **Rollback convention for every row.** Test-only rows delete their fixture or draft. Runtime rows stage behind the proposed profile version with old readers and controls intact. Disable the trial and revert matched protocol peers together. Art rows switch one test profile back to its prior complete revision. Publish only at the gates below. Never rewrite saved items. Existing repair owners keep their files through handoff. Rebase later work on their results.

**Film key.** Fm means real-game rear three-quarter, side, own view and second-client defender at normal speed, then quarter speed with a contact sheet. Effects off first. Include hit, clean miss and named failure. Mark test-pack overrides. A draft picture is a pose sheet for early choice, followed by Fm at integration. “None” still requires a trace or test when listed.

| Running repair and owner | Exclusive boundary until handoff | Needs / size estimate | Required handoff evidence and owner view |
|---|---|---|---|
| #783 R/P | `StaggerBars.add/view`, `SlopTitlesSupport.stagger`, `Bars.second`. Leave weapon values alone. | independent L | R09 open/locked/weak traced to pixels. Picture. |
| #784 C | `Boss.move`, `Surroundings`, capability responses. Leave stroke clips alone. | independent L per capability | X3, film failed route and legal recovery. |
| #785 C | `ClientSwings.mines`, `AttackKey` mining, server destroy gate. Leave link timing alone. | independent M | X2 in survival and creative. Film grass then pick. |
| #786 C | Magic `MagicConfig.Bolt` and identified shot data only. | independent S | Same-target comparison in §1. None. |
| #787 C | Magic trace `Judge`, `Rules`, sigil shapes. Leave damage alone. | independent M | §1 confusion and success table. Picture of altered signs. |
| #788 P | Baseline shot scripts and archived takes. No sampler or tuning changes. | independent M | Fm for all five ultra lights, four fifth directions, thrust, sword ± shield, roll, hammer, pair and Aveline. |
| #789 C | `Weapons.oneHanded`, `Dual.of`, `TwoHandedPairGameTest`. No new profile art. | independent M | R08 effect/gem matrix, both orders and OFF event. Film. |
| #790 R | `MoveSamples.play`, `combat.py data`, graph jobs. Leave live recorder alone. | independent L | Change middle alone. Require changed graph samples and unchanged legacy control. None. |

These are proposed integration boundaries. Verify each handoff against the merged repair. For each repair retain pre-change settings and a comparison fixture. Revert its own change on regression.

| Day-one PR | Owns and excludes | Needs / size | Test and owner view |
|---|---|---|---|
| E1 R | Combat test `WrathTapTest`, real `AttackKey` → `Presses` plus `Rules` control. No production change. | none M | R01 exposes age 5 loss and 6 success. None. |
| E2 R | Testbed game test `LoadedProfilesGameTest`, enumeration only. No sampler. | none M | Compare real stack, broken heavy, omitted heavy, missing path and ability. None. |
| E3 R | Combat travel game test `BranchReplayGameTest`, sibling to `PassGameTest`. No packet edit. | none M | R10 same-node step and pass controls. None. |
| E4 R | Combat test `SurfaceSweepTest`, box and solid fixtures. No `Sweep` edits. | none M | R05 signed gaps and corner order. None. |
| E5 R | Testbed `PartCreditGameTest` with real boss parts. Leave bar code to #783. | none M | R09 parent vs proxies, ledger. None. |
| E6 P | New `testbed/film/contact_rows.py` and isolated tests. No changes to `combat_measure`. | none S | Preserve 5/7/7 and second victim, fail missing rows. None. |
| V1 A | `art/test/return_study.py` sword middle and air catch. No stock sword. | none M | Three plant lengths, mirrored. Side/rear sheet. |
| V2 A | `art/test/guard_study.py` sword catch, rim shove. No main cut edits. | none M | Guard at pass 6/8/10. Front and rear sheet. |
| V3 A | `art/test/ultra_study.py` fourth light, two grips. No legacy targets. | none M | Side sheet of spin exit, lock, drop, catch against #788 when available. |
| V4 A | `art/test/tuck_study.py` dagger roll and dash. No protection changes. | none M | Opponent-side sheet shows separate blade lanes. |
| V5 A | `art/test/head_study.py` large hammer scoop/drop. No size registry. | none M | Side and low roof sheet distinguishes head from haft. |
| V6 A | `art/test/eye_study.py` sword middle and shield brace in eye space. No body keys. | none S | Own-view sheet with aim and elbow limits. |

### Runtime and measurement PRs

| PR | Owned files and symbols, scope and exclusions | Waits / size | Test, observable exit and owner view |
|---|---|---|---|
| T1 R | `combat-engine.md`, new `Profile` codec and trace schema. Version companion records for rules 1,2,4–7,9,11,13. No default change. | E1, #788, #790, D1 M | Old graph round-trip and invalid v2 fixtures. None. |
| T2 R | `MoveData.plan`, `Plan.of`, `Weapon.whole`, `Clips.prepare`, `DrawingTest.all`. Bind bundle, diagnose fallback. No new clips. | T1, E2, #789 L | Remove only middle clip, stand, socket or pair heavy. Refuse new revision by name. None. |
| T3 R/P | `Trace`, new `CombatTrace` server recorder and film overlay, `contact_rows` integration. No sampler changes. | T1, E6, #790 L | Join R01/R05 owner and remote by ID including misses. Picture of discrepancy. |
| N1 R | `JoinCheck`, `Messages.register`, move packet codecs, `Inbox.read/act`, `Sync`. Sequence, revision, snapshots and terminal replies. No policy. | T1, E3 L | R10 queue 11 then 12, no decreasing ack, reject old peer. None. |
| N2 R | `Prediction.told/agree/place`, `MoveReceiver`, `ClientRuns.go`, `Onlooker`, `RunClock`. No pose blending. | N1 L | R10 right path, yaw and late guard converge. Remote film. |
| I1 C | `AttackKey.press`, `MoveKeys.before`, `Presses.tick`, `OwnMove.send`, `PlayerMoves.counts/go`. Keep one press. No guard edits. | N1, #785 M | R01 red case turns into one return. No lost hold or repeats. None. |
| I2 C | `Rules.link/roll`, `Run.linked`, `PlayerMoves.begin`, `Weaving`, `Prediction.follow`. Evaluate exit context, expiry and explicit hold. No movement writer. | I1, N2, T2 L | R01/R02, flurry R07, woven hand-back once. None. |
| M1 R | `Engine.tick`, `Course.tick/follow`, `Travel.move/since`, `Footing`, `Stride.go`, `Walk.go`. Split accepted paths. Leave input alone. | T1, N1 L | Speed 2 gives .6 tick of middle movement in tick 7. R06 no debt. None. |
| M2 R/C | Core `RollDashes` offer via new core motion hook, `RollInputMixin`, `Rolls.begin`, `ClientRolls.step`, `Prediction.travel`. One jump/roll/trim budget. Keep Armor's data. | M1, I2 L | R02/R07 with and without Armor or Combat, one impulse. Film. |
| C1 R | Weapons `Sizes`, `WeaponModels`, length tooltip, Combat `ItemGrip`, `Wish.length`, `Run.edge`, `Distance`. Calibrate via shared data. Preserve rolls. | T2, I2, D3 L | R05 shortest/longest models and creative. Picture of edge overlay. |
| C2 R | `Sweep.find/first`, `WorldField`, `Late.judge`, `Course.sweep`, `Engine.after`. Solid cutoff and cross-actor order. No damage tuning. | E4, M1, C1 L | R05 corner and thin crossing, R03 delayed tie. None. |
| C3 R/C | Core part-owner hook, `BossPart` adapter, `PlayerStrikes`, `Strike`, `Deeds`, `Phrase`, `PlayerMoves.Body.strike`. No UI. | E5, C2, M2, #783 L | R09, two-hit shortcut and loop never multiply payouts. None. |
| G1 C/R | `ClientBlocks.raise`, `Blocks.raise`, `BlockingMixin`, `PlayerMoves.State`, `Swings.leave`, `Weaving.ended`, `Rolls` cancellation. Cover graph and legacy. No rewards. | I2, M2, C2, D2 L | R03 including early legacy report, guard first, no orphan dash. Film. |
| G2 C | `Blocks.perfect`, `PlayerMoves.ask`, `PlayerStrikes` shield dispatch, new response profiles. No pair masquerade. | G1, C3 M | R04 exactly one grant, correct surface and costs. Film with A2. |
| P1 R | `art/bake.py`, `ClipCompiler`, `Rig.fist`, generated support sidecar and validator. Keep v1 bytes stable. | T1, V1 L | Byte comparison, hip round-trip, impossible grip rejected. None. |
| P2 P | `Playing.joined`, `Drawing.place`, `Stance.solve`, `MovePoses.pose/holdItem`, `ThirdPerson`. Anchor and solve sockets. No authority changes. | P1, M1, C1 L | R06 soles, wrist and item after correction. Fm sword. |
| P3 P | `OwnMoves.render`, `FirstPerson.weapons`, `OwnHold`. Separate eye curves and shield override. No world transforms. | V6, P1 M | A3 in both hands, no aim obstruction outside limits. Own film. |
| Q R | Testbed stress `FakeClient.fight`, `Stress.end`. Count accepted graph loads, no timing shortcuts. | N1, T3 M | Duel and crowd below, report refusals by route. None. |

T3 owns logging infrastructure. Each subsequent file owner emits its own fields. Keep the recorder off by default and expose a read-only event sink through core for cross-module observation. T3 supplies adapters in testbed for core events and a bounded recorder in Combat. Use no shipped dependency on testbed. For core API additions publish additive defaults first, bump core and consuming minimum versions together. Keep the previous callback for absent consumers. C3 follows M2 for shared version files. G1 and C3 may proceed together. Keep their changes to PlayerMoves in separate commits and merge C3 first. T1 specifies the interfaces before those edits.


### Performance and integration PRs

Each art ID owns its own source stem, glTF, generated path, clip and marker data in the contributing namespace. Use Combat's `art/test` and game-test packs for drafts. The owner reviews sheets before full animation. Every film includes an early pose draft and final in-game approval. Keep stock assignments untouched until explicit promotion. Separate own keys by source file and let the body owner bake the combined output. Fm applies to every move in a row. An art row delivers its ◆ cells of §4 first and is judged by C1–C8 there. Its remaining authored cells follow as further PRs under the same ID, and the size estimate covers the ◆ cells. Reuse the film fixture with a separate manifest per ID. Each row excludes runtime changes unless named.

| PR | Owned stem or symbol and move | Waits / size | Proof and owner view |
|---|---|---|---|
| A1 A | `return`, the ◆ cells of the sword table in §4: Still 1–3, Forward, Back and Side 1, Rising 1 and 3, Landed 1, Crouch 1 and 3, crouch heavy. Then sprint entry and low roll exit. Include late pickup. | V1, P1, I2 L | Fm at age 5 and late, jump, short wall. Same primary cut both loads. |
| A2 A | `rim`, trailing shield arm for every sword cell A1 delivers, weapon catch and rising reply, shield brace and the shove of §4. | V2, A1, G2 L | Fm plus front rim at R03–04, wall and immovable target. |
| A3 A | `eye_return`, own view of A1's ◆ cells per C5 and C7, eye pickup, shoulder conversion, pass cancel and shove. S assembles final bakes after A1 and A2 hand off their sources. | V6, P3 M | Fm with own view large, crosshair and wrist plot. |
| S C | Final sword bake and trial `graph/sword_trial`, `sword_heavy_trial`, `passing_cut_trial` and moveset. Integrate art and effects-off stand. No ultra. | A1–A3, T2–T3, P2, N2, M2, #785 L | Five-second exchange in §6. R01–06, R10, X1–2 dedicated. Fm. |
| U1 A | `ultra_open`, ultra light one into two, trailing pickup and opposite catches. Preserved cells of the ultra table in §4, plus Rising 1 and Crouch 1 as additions. | S, V3, #788 L | Fm against original from three blocks and touching. Blind preference. |
| U2 A | `ultra_turn`, third light, lifting heel through spin. Carried Back and Side versions of steps 1–3. | U1 M | Fm high angle plus side, rotation and sole plots. |
| U3 A | `ultra_down`, fourth light, short plant and blocked shaft catches. Landed 1 out of the preserved falling cleave. | U2 L | Fm §4, R06 and X1, clean miss punish. |
| B1 A/C | Bosses `checked_first.mjs`, isolated fight layer and generated trial assets for Aveline first → answer. No global sheet overwrite. | U3, #783–784 M | Fm at 0° and 180° entry, whiff, interrupt, X3. |
| K1 R/C | `Rolls.protects`, `RollPlayerMixin`, new `EvadeGrant`, `PlayerMoves.roll`. Start dagger action during roll. No trim writer. | G2, M2, C3, D4 L | R07 empty/hostile/three blows, one token. None. |
| K2 A | `dagger_pass`, the ◆ cells of the dual dagger table in §4: Still 1–3, Forward, Back and Side 1, corkscrew, dive, both rolls, reversal and the airborne dash. Then low chase and empty exit. Trial `dual/daggers`. | V4, K1, B1 L | Fm from opponent side, glancing hands, low doorway, R07–10. |
| F P | `ClientImpacts`, `Meetings`, `MoveTrails`, trial sound and accent data, blind comparison manifest. No action clock edits. | S, U3, B1, K2, Q M | All replays, owner A/B and cost gate. Fm with cues restored one at a time. |
| U4 A | `ultra_finish` forward/back/left/right fifth, then `ultra_point` thrust in a second PR. Include eye and guard catches. Crouch heavy of the ultra table last. | F, then finish L + L | Fm each against #788, slope, wall, backward hop and hold. Repeat blind gate. |
| W1 C/A | Weapons `WeaponItems.register`, new `greatsword` kind, head, tags, original model and assignment in trial pack. Ready stance per the greatsword identity in §4. Leave ultra item alone. | F, T2 M | Reload and old-world test, size and grip picture. |
| W2 A | `great_steps`, the ◆ cells of the greatsword table in §4: Still 1–3, Forward, Back and Side 1, Rising 1. Then vertical heavy. Dash on every swing, redirected by the held key. | W1 L | Fm three blocks, touching, wall behind victim. Each requests dash, brake reads in place. |
| W3 A | `twin_greatswords` graph and dual file, the ◆ cells of the twin table in §4: low/high exchange, scissors, counter-turn and propeller. Separate `twin_ultras` calibration and heavier outside exchange in follow-up. | W2, K2, #789, U4 for ultras L each | Fm front plus overhead, mirrored narrow left/right targets, R08 swap mid-finish. |
| H1 A | `hammer_lift`, large hammer moving gather and the scoop cells of the hammer table in §4 (Still, Forward and Crouch 1) with low carry. Own head calibration. | V5, F L | Fm silhouette at rest and sprint. R05 head versus haft. |
| H2 A/C | `hammer_drop`, the drop cells of the hammer table in §4 (Still 2–3, Falling 1), the vault of Landed 1, hit catch, miss rebound, head-only stagger data. | H1, #783 L | Fm roof, floor miss and two parts, R09 bar. |
| L1 A | `dagger_solo`, the ◆ cells of the solo dagger table in §4: outside slash, short return and thrust, step-in, shove-off, slip, plunge and coiled spring. Then heavy point. | F, K2 L | Fm walking vs standing, thin moving box and mirrored grip. |
| L2 A | `axe_stamp`, the ◆ cells of the axe table in §4 with the three directed rips, then `pair_exchange`, the ◆ off-hand rows of the mixed pair table, and separate mixed pair calibrations per approved combination. | F, C3 L per profile | Fm both hand orders, roll exit and R05/R08. No retirement on missing art. |
| L3 C | One promotion PR per accepted profile. Own its stock `weapon/`, `moveset/`, `dual/`, graph references and corresponding selection tests. No shared codec removal. | Gates below M each | Loaded profile suite, no fallback, old saves and settings, full Fm comparison. |

**Conversion order and stop rules.** Review delivery 0–2 adopted with T1 and real trace first. Keep the current clips until the input replay passes. Change 3–4 by proving one ultra chain through four, an actual boss exchange and the dagger pair **before** spending on the full catalog. They expose shaft grip, delayed defense and independent hands early. Keep boss work parallel. Change 5 by moving eye drafts and #786–787 experiments forward. Leave broad balance and effects polish until after preference.

**Which slice proves the direction.** The sword's, in A1. It is the weapon the owner filmed the jump with, it is first on the critical path, and its ◆ cells are exactly their chain: hop aerial, landing cut, crouch sweep, jump attack, with a direction on every step. If that chain does not feel better than stock in the five-minute test, change the grammar before any other weapon is drawn. The ultra follows as the control: additions around preserved moves must not cost it the blind A/B. The dual daggers in K2 are the ceiling test for C4 and C5, the corkscrew, the dive and the airborne dash. Then solo dagger, hammer, greatsword, twins, axe and pairs, each checked against the "never" line of the weapons before it. The dependency order of the rows does not change.

Promote sword first after F, including shoulder and pass. Then solo ultra after U4, dual dagger after K2 and F, solo dagger after L1, hammer after H2, ordinary greatsword and twins after W2–W3, axe and remaining pairs last. Trials can overlap. Each needs its own guard, jump, contact, eye, late-join, cost and owner gate before switching. Include a short weapon-specific perfect reply in every eligible profile. Reuse A2 only when the sockets and edge match. An incomplete trial stays out of stock. Retire the corresponding legacy **selection** only when each reachable hand order has a calibrated replacement or a named compatibility route. Keep the legacy reader, settings and old-pack fixtures. Remove guessed stock pairs last. Retire `HitsMessage` only after no supported route needs it and a separate protocol sunset. Until then legacy arcs remain a known reach gap. Do not claim universal reach compliance.

Leave normal mob goals and bespoke beast AI intact. A later R/C PR per adapter may replace the leather zombie's +8 test or a beast swipe after F and X3. Own only `MeleeAttackGoalMixin.useOwnMoves` interception or `SwipesAttack.act` respectively, M each, no renderer rewrite. Require Fm of zombie main-hand strike or beast single and double swipes against the old tells, part and wall tests, standalone fallbacks and a measured crowd budget. For standalone boss melee first restrict `MoveAttack.plain` to tested visible bounds with solid checks (B2 R, L after B1, X3 Fm, no Combat dependency). Preserve the independent path until equivalent compact geometry works through core. Roll back each adapter independently.

**Ultra preservation contract.** Archive raw input, actual speed, full tempo, wrist, grip slide, drag, hip lead, eye framing and target distance before touching it. Start with requested .5/.5/.5/.6 then 2 in four directions, back hop .24, thrust 1.5. At .8 retain comparison beats 7/7/9/10/9 and thrust 7, with durations 30/30/35/37.5/32.5 and 45. These are offsets per stroke. Preserve response during hold and the transition from one catch to the next. A/B one changed stroke at a time. Require the owner to rate weight, responsiveness and chaining at least as good in blind film and play. A worse stroke blocks promotion even if geometry improves. Keep its old control and revise timing, grip or visible length. Never restore invisible range to win.

## 6. First playable milestone

**S is the first playable cut. F is the decision to expand.** Keep stock and trial packs side by side in separate runs. Play wrath, tap during impact, jump into middle and land short at a wall. Weave pass, accept guard mid-crossing against a frontal hit, shove and start the next cut. Repeat without shield for the quick reply. Fit the exchange in about five seconds. Then dodge ultra four, punish its miss, face Aveline, and try to break the same rules with two daggers. Never wait for an entire catalog to judge the first return.

### Reproduction and evidence

Offline checks at the pinned revision, from repository root.

| Command | Result and limit |
|---|---|
| `PYTHONDONTWRITEBYTECODE=1 python3 testbed/film/test_combat.py` | Exit 0, 16 tests. Schedule, script and measurement math only. |
| `node mods/bosses/art/scripts/aveline_fight/check.mjs` | Exit 0, 40 summaries. First .014 blocks, row and cross .046, quarrel hand 3.56 model units. Hand residual is printed only. Bake comparison does not test final joins or reverse containment. |

No Gradle, Java, game, rendered frames, multiplayer, performance or human trials for this plan. The earlier review's wrapper certificate failure is historical. Lab, probe and five videos aren't in the supplied evidence set. The review's desk calculations and observations are leads. The combat bar's 22 px ultra slide and 5.1 px hammer miss belong to c06c8326.

**Future verification commands**, through the repository helper, one order at a time. Use a clean disposable tree, fresh settings and output folders. No Epic Fight at any stage, including development, testing, asset tools or optional integrations. No imported code, formats, rigs, motion or art.

1. Run Gradle tasks `:mods:combat:test :testbed:test`, then `:mods:combat:runGameTest :testbed:runGameTest`. Include each affected module's own tests. Run `clean build` for the release candidate. Check standalone Combat, Weapons, Bosses and combined jars. Keep old fixture assertions. Change stock expectations for `SwordGameTest.aGuardAndACutExcludeEachOther`, movement-context starts, legacy block exclusion and `AttackKeyTest` early/mining cases only where the new owner rule applies. Pair a failing-before test with each change.
2. Start `:testbed:prodServer` with finished jars. Verify boot without client classes. Join matching clients A and B, then a late observer. Record loaded packs, settings, attributes, route and revisions. For trial runs package the test data and matching client assets as explicit external packs. Production jars do not supply game-test resources. A attacks, B defends or films. Restart, rejoin and repeat with saved gear. Reject a mismatched peer and broken trial pack with a named reason. Run the new recorder as a test instrument alongside production jars. Repeat a smoke pass without instrumentation.
3. [Film stand](../testbed/film/README.md#the-stand-for-combat-moves) and `:testbed:runBossShots` supply integrated controls. Use `trial none`, then explicit trial manifests. Run `:testbed:moveSamples -Pjobs=<job-file>` for matched offline jobs after #790. Use the JSON object with a `jobs` array and per-job `out` path written by `combat.py data`. Match actual graph IDs, branch and times to server rows. Never use the default slow capture as a latency measurement. Run `:testbed:stressServer` only after Q proves real graph starts.

Use flat stone, survival at origin relative to fixture, facing +Z, level aim, iron sword speed 1.6, full stamina, no bonuses, stationary husk two blocks ahead. Reset health, stamina, timers, inputs and target between takes. Repeat each event with real controls and a separate precise server fixture. Pin seed 772. Archive commit, packs, stack components, script, camera, FPS/TPS and network schedule.

T3's bounded developer trace must join key sample, input number, receipt/due/dispatch times, result or refusal, profile revision, action/visit, local phase and clip, requested and accepted XYZ/yaw, footing, support, sockets, edge, target history, solid and victim time, hand/blow, owner/part, defense, HP and stagger before/after, cost, event ID, observer frame and correction. Keep misses, blocked attempts and unexpected extras. No deduplication by frame proximity. Overlay at equal action phase. If a row cannot be joined the run is inconclusive.

### Replay card

Adopt all ten review replays in continuous integration. The last column states why each stays or changes. Automate deterministic server assertions and keep separate client films for visible claims. See [09, “Ten cases and ten replays”](combat-audit/09-measuring.md) for existing fixture symbols.

| ID | Setup and action | Required result and decisive trace |
|---|---|---|
| R01 changed | One extra tap at completed ages 4,5,6,7,18,19. Probe rule times 3.2, 6.5, 8 and 18 ±.01. Also hold, double click and change speed. | Separate key and server clocks because callbacks look ahead. Old 5 drops, direct server 5 can wait. New 5 → one middle at 8, beyond 18 fresh wrath. Show down/up, ignored, upgraded, expired or superseded and clip entry. |
| R02 adopted | Save return at 5, jump before 8, land midway. Also jump at 2 vs 4, under two blocks of headroom and off ledge. | Separate suppressed key from airborne pose. Log raw/filtered jump, Y velocity, footing at yield and weights. One impulse, uninterrupted blow IDs, legal ground or air pickup, no ceiling relaunch or second cost. |
| R03 changed | Use §3 pass tie, then startup, charged hold, recovery, roll and delayed Aveline. Hold then release attack. Try shield, weapon and door. | Include legacy waiting report because guard must stop both routes. Log guard time, canceled generations, cooldown, travel and both hits. No stale return, mining or rollback. |
| R04 adopted | Three frontal hits on one raise, weapon ages 5/6, shield 7/8. Hold through reward. Re-raise after 9 then 10. Add rear, piercing, exhausted, ranged, wall and immovable targets. | Distinguish mitigation from reward. One grant, one surface, no loop, duplicate stagger, wall push or fresh window on held return. Record raise, source, break and costs. |
| R05 changed | Ultra light one, thin hostile at radius 3.4 bearing 100° outside measured steel, then inside. Fixed-root wrath at 4, .02 cube centered at (−.277,.894,1.638), +0 vs +.18. Add moving crossing, mirror, ±85° aim, reach extremes, corner blocking shaft only, then full wall. | Distinguish stat stretch from travel. Old local .90 → 1.08. New hit requires calibrated crossing before solid. Log nearest metal, box, radius, history, first solid and outcome. A full visible crossing must resolve. |
| R06 adopted | Limit middle to .6/.3/0 by wall then approaching target. Remove obstacle next tick. Repeat with ultra two-hand step at same fractions. | Shows whether planned compensation survived. Plot both soles, lift, pelvis, socket gaps and accepted segments. No debt, repeated hit or detached hand. Deliberate replant allowed. |
| R07 changed | Flurry windows 2–3,4–5,6–7,8–9. Roll at 1. Tap during and after. Then dual dagger roll with no tap, empty, one or three hostile hits plus lingering hazard, trim on/off, doorway and ledge. | Old roll can wait to 9. New releases at 3, drops later blows. Distinguish saved exit from roll damage. Log protected source, blade IDs, movement writers and grant. One payment, at most one dash, none on empty. |
| R08 changed | Use eligible ultras now, ordinary twins once registered. Effect only, gem only, mixed, one eligible, broken, gem removal, grip control. Same-ID plain swap before final blow vs ordinary wear. | Isolate qualification before art. Log both effective profiles, style, OFF hit and wear recipient. Cancel only invalid future work. Valid wear continues. |
| R09 changed | Hammer haft, roof, head across two parts then two bosses. Repeat independent .5/.25/.25 blows, one hand missing. Solo Aveline, second contributor, phase change, nine seconds idle and fill from 235 during first. | Trace owner, part, procs, wear, stagger, viewer and pixels. One per intended owner/blow. At 250 open solo, light sword 0, shoulder 15 → 11/182 → 9/148 px, hammer 22.5 → 17 → 14 px. Decay 3/s after 8 s. Separate locked, full, deferred and weak. Distinguishes no gain from unreadable UI. |
| R10 changed | Predict left pass, server-only left wall forces right. Also opposite .5 lateral entries to same node, mirror and speed mismatch. Defer input 11, deliver 12, guard then lower or swap before drain. Join mid-turn and mid-guard. | Pass correction exists, so test ordinary branch identity separately. Log ack, rejected input, phase, yaw, root, tip and event count. Correct on snapshot, no resurrection, repeated cost, cue or permanent divergence. |
| X1 | Move a thin target across shoulder at 1 vs 3, ultra four at 4 vs 7. Aim after it. Choose displacement inside early rotation only. | Early hit, late miss. Log cutoff, closest gap, active end, next offense and successful punish before recovery. Guard stays available. |
| X2 | Miss over grass, flowers, crop, stone and chest, with and without hostile. Hold from sky, swap mid-hold, then fresh pick press. Test creative and survival. | Combat-only melee always consumes attack, cancels prior destroy progress and refuses server start/finish. No block change. Explicit utility tools mine on fresh press. Preserve use and projectile redirects. |
| X3 | Natural choice then forced first at 4.9. Step to Z 12 before 12. Repeat against pillar, enclosure and pool. Expose at 13 vs fill bar. | Log path result, active mover, elevation, reach, phase, delay and first punish. No canceled Late hit. Recover or disengage legally. |

**Boss repair detail, adopt review §7 with no destructive escape.** #784 shares detection across mobile bosses and tests grounded, swimming, flying and rooted policies separately. Check ready move, vertical lane, line, ceiling and full approach before stopping chase. Score reachable flanks, heights and dry banks by cost, clearance, hazards, sight, exit and failed attempts. Budget and cache queries. Invalidate on block edits. Navigation yields while a driver moves. Track remaining path, actual rise, fluid depth and time since legal threat. Pause stuck time during deliberate holds. Try angle, step, bank, validated leap or ranged line, then telegraphed safe reposition with recovery, retarget or reset home. No blind teleport damage or block deletion. Test 1/2/3/5-block pillars, slit, narrow door, stair, overhang, sealed cell, shallow and deep pits ± exit and wall added mid-path with one and two players. Provisional 20/60/100 nonprogress ticks to name failure, change tactic, then attack legally, reposition or disengage.

#783 should compare styled and fallback bars including the two-pixel-high strip. Check connected hurt contributors (+50% each extra up to four), boss UUID and contrast before changing values. Show first gain and distinguish locked from empty. After diagnosis trial small finisher gain and high head-only gain within the action budget. Keep Aveline's phase-based kneel.

### Measurement and rejection

Use [combat-bar.md, “The bar”](combat-bar.md#the-bar) as a style diagnostic. One player model pixel is .05859375 block. A tick is 50 ms at 20 TPS and about 66.7 ms at 15. Keep raw frames alongside .1-tick resampling. A three-sample stride measures .3 tick independently of display FPS. Do not score absent crossings, airborne feet or missing gathers as zero error.

| Measure | Initial gate, provisional until baseline except correctness |
|---|---|
| Response and recovery | Timestamp raw down → first visible load (aim within one client tick plus one frame), release/hold → first active → first contact → damage, and last active → first legal guard, roll and renewed offense. Report ticks and wall ms separately. |
| Weight | Heavy gather ≥10 ticks including prior catch or hold, above half peak root-relative tip speed ≤3.5, rest ≤3 between hits, hip lead 1–5, chest .5–4. Score opener separately. Explain fast counters and thrusts. |
| Contact and joins | Zero unsupported damage or lost valid outcomes. Report signed surface gap and timing. Historical −1.5 to +1 tick and ≤2 px are visual flags only. Plot frame position/velocity jumps, both grip errors (try ≤1 px), turn and travel residuals. |
| Support and view | Drift relative to loaded support ≤1 px at contact and ≤3 per plant. Track lift and intended pivot separately. Repeat stairs and moving supports. Own wrist 28° design, 30° film warning, outside 45°. Inspect elbow side and crosshair occupancy outside strike ≤1.5 ticks. |
| Network | Zero duplicate outcomes. Report peak correction in blocks and degrees, phase error, time to agreement, missed frames and stale cues. Require exact simulation identity on first valid snapshot. Test late tracking separately. |

Run all cases loopback at 60 FPS, 20 TPS, native speeds. For R01/03/05/06/10 change one variable at a time. Sword .8/1.6/2/2.4 attacks per second, heavy .8/1.6, 30/144 FPS, 15 TPS, 80 ms round trip with ±10 ms one-way jitter. Finish at 30 FPS, 15 TPS, 160 ms ±20 and a two-tick burst. Preserve transport order. Use measured rates. At sword .8 the 1.8 active ticks stretch to 3, leaving 13 for the other 6.2 file ticks. Use `Timing.of` throughout.

Compare stock and candidate duel, then eight attackers, four multipart bosses and 24 mobs with synchronized and staggered starts. Same hardware, packs, camera, view distance and seed. Warm 30 seconds, three runs of 60 seconds each. Count accepted starts by route before comparing. Report median/p95/p99 frame, pose, tick and combat ms, allocated bytes/tick, GC pauses, missed ticks, candidate boxes, subdivisions, narrow tests, solid/path queries, packets and bytes per direction per second and per confirmed blow. Reject unexplained regressions before expanding. Cull cosmetics first. Never skip authoritative contacts to buy frames.

### Decisions for the owner

The owner approved all four defaults on 2026-12-30.

| ID | Recommended default | Cost to change later |
|---|---|---|
| D1 | Approve the focused change to the frozen contract, companion data and coordinated protocol rollout. Existing graph remains the foundation. | High after packs ship. Changing the boundary again requires another reader, packet migration and replay baselines. |
| D2 | Keep ordinary offense locked until the canceled move's old end, except the perfect reward. Let guard end a roll immediately. | Low now. Later, retime catches and repeat every exploit and feel trial. Defense stays instant either way. |
| D3 | Preserve reach rolls as visible length within calibrated limits. Cap excess on static items. | High once models ship. A different stat benefit requires tooltips, gear comparison and spacing retests. |
| D4 | Count an intercepted hostile blow for perfect dodge. A clean positional escape alone earns no dash. | Medium. Counting near misses later needs a second trajectory, extra queries and new fairness tests. |

### Tomorrow's assignments and a test that could change the plan

**Engineer, E1 — expose the missing wrath tap.** Add only `mods/combat/src/test/java/io/github/virtuouz/slop/combat/impl/move/engine/WrathTapTest.java`. Load the shipped graph and path. Use a fresh key per age, no mining, one down/up. Exercise the callback's upcoming-tick comparison and real `Presses.tick`. Record packet kinds, direction, open, expiry and `Rules.link` destination beside direct rule probes. Assert today's missing pair of messages at completed age 5 and one pair at 6. Include a speed-2 fractional start and a shield-equivalent profile. Run `:mods:combat:test --tests '*WrathTapTest'`. I1 adds the positive retained case. Don't widen the link or touch #790. The first real-client trace must agree with the reproduction before changing policy.

**Animator, V1 — make middle answer wrath.** In `mods/combat/art/test/return_study.py` block the same sword tip and timing at clip 8, 10.8, 12 and 13. Draw the right heel anchor, left catch and a tucked alternative at full, half and denied travel. Show rear and side sheets now. Film with and without shield in S. Reject any version that needs the blade to drift to save the feet.

**Five-minute blind test.** Randomize stock and trial labels. Spend a minute each on impact tap, jumping return into a wall, guard through pass, ultra sidestep and Aveline punish. Repeat the failing beat with daggers and the remote observer. Ask which side threatens, when the game heard the next press, which foot took the weight, why the miss happened and when it was safe to answer. Reveal traces last. If age 5 already sends a valid tap, move E1 downstream to receipt and selection. If taps survive but the chain still feels late, revise the catch and yield before adding branches. If corrected rigid steel cannot stay attached, test a minimal joint chain before more ports. If the ultra loses the blind comparison, stop its rollout. A green replay cannot overrule that result.
