# Unreleased

- Repeated hits can knock players and ordinary creatures down. Roll through
  the fall or spend stamina to stand early. Boss hits build up to 90%. Named
  attacks can knock a player down once every twelve seconds.
  Excess points throw the body up to six blocks. Players and mobs can go over ledges by
  default. The hammer’s second main hit now throws a fresh zombie two blocks.
  Set `knock_points` separately from boss stagger. Players, zombies and skeletons
  carry their joint movement into falls, rolls and the return to standing.

- Servers can opt into earlier push and pull updates with
  `early_mob_movement` in `slop_combat.json`.

- Let the offline chain and six-view recorder follow links with numeric
  entry ticks, including fractional pickups in the hammer trial.
- Match the offline Blender hammer rig to the playable shoulder and boot
  pivots. Rehearse a lift with a sliding main grip and a low sweep, and
  measure how older Actions move when rebound.

- Add an offline Blender hammer rig with editable poses, a rear camera
  demonstration and contact checks for the hands, boots and drum.
- Fix the offline Blender sword study so the waist and wrist controls
  move the fighter. Compare the render with the packed preview and
  measure blade roll, hands and feet at every quarter tick.

- Give trial pairs separate leg timing and a sideways airborne route. The
  offline chain now carries body and joint velocity across links.

- Bake a two-handed hammer Action from Blender into the offline sketch
  preview and locate the largest pose, grip and drum differences by frame.

- Rehearse a backward spring, diagonal step, low skid and shoulder roll
  with the diamond sword in the optional BossShots rolls pack.

- Pose a player with movable shoulders, boots and linked cloth on the
  developer film stand. Stock clips stay unchanged.
- Keep the drawn evade when a roll interrupts a cut between server ticks.
  The spring, step, skid or roll blends from the cut as travel begins.
- Launch a vault with velocity, gravity and optional midair pushes. The
  hammer trial follows the arc down to the landing. Interrupt a carried
  leap and the fighter keeps moving, slides and gets up. Update both sides
  to `engine_28` for the release velocity.

- Compare a packed chain with a local film in the offline kit. Fit the
  camera to floor marks and export grip and tip tracks with pixel errors.
- Compare a recorded take with a reference shot offline using paired films,
  frame sheets and per-shot scores.
- Film trial clips and links in six views at full and quarter speed, with
  clip ticks, a grid, a target and a block ruler.
- Hold attack to gather momentum while walking and turning in the optional
  hammer trial. Let go for one of three blows. Charge nodes can loop as
  long as the key stays down. The player sees the spin and release locally.
- Land attack leaps safely. Losing two hearts in midair knocks you out of
  the move. Pack authors can give plunges and vaults up to four times
  their normal damage and a stronger landing cue based on the fall.
- After a perfect weapon block, hold the deflection before cutting back.
  The automatic counter takes seven ticks and hits from tick 3 to 4.
  Shield shoves still take five ticks.
- Let client packs pin a weapon at impact while the body carries through.
  Keep the second fist on a shared grip through spring-assisted links.
- Let version 2 attacks choose an opener by block clearance and recoil when
  the weapon strikes a solid surface. Try the optional mace rehearsal under
  a roof, beside a wall and on uneven or submerged ground.
- Draw both arms from a move’s body and grip tracks when first-person keys
  are absent. Try the wide vault in the optional mace rehearsal.
  Set `wrist_degrees` for separate hand drawings (default 28).
- Ease late move updates through the swing in both views. Keep the hands
  and weapon together when a linked attack changes time.
- Compare sketch marks and motion charts with filmed client paths and server hits.
  Account for link entries and strike height. Leave impact to the author.
- Let version 2 blows sweep the weapon’s boxes with separate damage for each
  face and the haft. A downward strike can also hit nearby enemies at ground contact.
- Let trial moves take hits at the drawn pelvis, chest and head. Try the
  dagger dash or fire over the prone fighter in the mace recovery pack.
  Movement collision and stock moves stay the same.
- With the combat camera on, big moves like the trial hammer vault raise
  the rear view or widen first person. Set a move’s camera to `off` to opt out.
- Expose optional waist and wrist joints in sword sketch exchange and measure
  grip and tip differences through deep bends. Add a headless Blender trial.
- Document the animation needs of axes, maces, polearms, bows, staffs and
  mixed pairs. Existing moves and timings stay unchanged.
- Plant a toe, heel, shared grip or hammer head in a version 2 drawing.
  A new plant can take over on the exact release key.
  Try the turning sweep and pole study. The preview measures head clearance
  outside blows. Stock weapons keep their drawings and paths.

- Begin a drawn attack in midair, land and leap again in the same swing,
  or let gravity finish the descent. The optional mace trial shows a
  three-block drop and two arcs with separate landing cues.

- Draw several blows in one clip. Give each pass a contact mark, a share
  of the damage, a sound and an effect. The preview highlights each pass
  and the film stand records all of them from one press.
- Ease attack lift keys, hold height and optionally cross edges. Allow longer
  clips, larger steps and faster turns. Try the separate flight sketch on a mace.

- Carry body and weapon motion across linked clips in both views. Let the
  incoming clip’s `blend_end` marker extend or shorten the transition.

- Steer a perfect dodge beside a target and link out of the response.
  Hold left or right during the trial dagger roll and tap during the spin.
  Release both directions to pass on the nearer side of the enemy.
  Stock daggers keep their straight seven-block pass.

- Let version 2 moves choose a low idle or follow-up from the fighter’s posture.
  Lower Combat targets while kneeling or prone and remember incoming hits by
  posture. Try both recoveries in the optional mace rehearsal.

- Let version 2 moves choose an entry and vary playback by weapon or body
  momentum. Try the optional hammer table for a full lift, a carried drop
  and a fresh wind-up after a pause.

- Let sketch moves finish on the floor or in the air. Show pose, timing and
  clearance notes beside pictures while keeping packed file checks.
- Let client packs add head, free arm, torso and weapon follow-through to
  individual move clips. Stock weapons keep their existing motion.
- Add an optional waist rotation to move clips and the sketch kit. The chest
  can arch or twist independently while the fists keep the baked grip.
- Choose a camera per move in the optional combat camera settings. Try a
  raised rear view, a temporary shoulder view or a wider first-person view.
- Let a drawn weapon slide through both fists and the off hand release and
  return. Show the closest haft and head clearances in the sketch sheet.
  The grip study uses optional packs and leaves shipped moves alone.
- Let a clip bend and turn either wrist in third person. Try the sword and
  two-handed haft studies in the sketch kit.
- Draw a hammer head path and speed curve in the offline combat kit.
  Compare the solved body and head speed with twelve poses on film.
- Rehearse whole-body turns around a grip, the hips or the feet in both views.
  Choose the short arc or draw multiple revolutions. Stock moves stay the same.
- Chart packed weapon and hip motion across sketch links with `art/motion.py`.
- Draft editable move marks from a finished clip or chain with the offline
  [marks command](art/marks.md). Stock attacks keep their timings.
- Export a sword sketch as an animated glTF fighter and preview an edited take in the combat kit.
- Rehearse the ultra greatsword with optional version 2 packs. Compare the original
  side finishes with earlier cuts, try the aerial, landing, crouch and jump attacks,
  and measure both hands through the turn. The trial now cuts from the heel
  and includes four-distance rehearsal scripts. The shipped weapon stays on its existing moveset.

- Open the sword arm through contact in the sketch. Compare loose and firm
  off-hand poses during the sprint, rising draw and third standing cut.

- Let the sketch sword’s empty arm sway at rest and swing with each step.
  Set all three amplitudes in the stance with `empty_swing`.

- Give the sketch sword its own empty-hand stance. Keep the free elbow's
  drawn bend through cuts and returns, and leave an occupied hand free to
  hold its item. Fix the reported duration of moves with arm exceptions.
- Interpolate haft rotations through vertical and respect interchangeable
  hammer faces on export and pickup. Add offline chain films with three
  angles, slow playback and head trails. Shipped weapons are unchanged.
- Let attack steps lift the player and carry sprint speed into the first tick.
  Report landings and keep the drawn legs during released spans. Try the
  vault, launcher and finisher in the hammer rehearsal.
- Queue the newest tap or hold up to six ticks before an attack window opens.
  Set `buffer` on the moveset, graph or profile node. Keep the fractional exit time and let
  a profile link enter at a tick or named mark. Try matched links on the sketch mace.
- Document the limits behind the trial attacks, guards and rolls. No moves changed.

- Rehearse movement attacks with two daggers in the optional sketch packs.
  Give the blades separate paths and split each move’s hit credit among its
  cuts. Spin once with both arms out after a perfect dodge.

- Let animators cue Core effect files at a hand, weapon, feet, blade contact or flight landing. Stock moves keep their existing effects. Requires Core 0.99.0.
- Rehearse the sprint vault with a rising player step, the jumping wheel
  and early links on the sketch mace. Include step height in the preview
  floor check.

- Add two carry angles and a grip comparison to the large hammer rehearsal.
  Keep the head rolled in first person and the second fist on the shortened
  handle. The study uses optional sketch packs only.

- Let animators cue Core effect files at a hand, weapon, feet, blade contact or flight landing. Stock moves keep their existing effects.
- Report weapon contacts with blocks and leap landings to observers and the
  combat recorder. Set maximum impact in a moveset, graph node or kit move.
  This adds no visible effect. Update both sides to `engine_25`.

- Import the animator’s roll kit in an optional film pack. Support early
  attack exits, held cuts, flight gaps and separate recovery and cooldown.
  Compare paid rolls with the base on F3 and warn above 25% timing or
  distance difference.

- Version 2 profiles can give a weapon directional rolls with their own steps,
  body turns, costs, protection, strokes and attack exits. An optional air roll
  shares the air action limit. The standard tumble and dual dagger response
  stay in place. Update clients and server together for `engine_24`.
- Add quarter-circle side cuts, an airborne flip and a crouching heavy to
  the sword rehearsal. Let tables start the standing light partway into
  its wind-up on release. Let fast version 2 turns set a shorter blend
  with the `blend_end` cosmetic marker.

- Rehearse the sword's four-tap jump, landing and crouch chain with the
  optional sketch packs. Keep tucked legs in the air and blend linked hands
  before contact in version 2. The stock sword stays unchanged.
- Show the full chain in the drawing review. Flag tips below the floor
  and measure hip travel separately from foot lift.

- Preview a bent block player and the trial sword in colour and silhouette. Generate
  movement openers and returns from one table. Add spin, flip, corkscrew, lunge,
  drag and low sweep helpers for drawing moves.

- Version 2 trials count up to 16 bodies across an action. A blow through several
  parts of one boss pays once. Split hit costs and effects in profiles and earn a
  full combo by hitting the named steps in order. Requires Slop Core 0.97.0.

- Roll through enemies with two daggers to cut them. Dodge a blow to dash through
  them on exit. Aim with your look. The chime, flash and motion are placeholders.
  Any style can opt in through its version 2 roll and perfect dodge responses.
  Update both sides to `engine_24` for matching roll prediction.

- Let weapons bind guard clips for an empty off hand and a shield, including
  walking feet, recoil by damage stopped and separate reply clips. Try the iron
  sword packs for five- and seven-tick replies. Stock timing and poses stay
  the same. Update clients and servers together for Combat engine 24.
- Feed live move decisions, strikes, damage, perfect-dodge grants and expiry, and interruptions to the optional recorder. Requires Core 0.98.0. Combat uses `engine_20`.
- Sword cuts wait in wind-up for the server’s choice. Late confirmations no
  longer rewind matching steps. Both views receive the paid roll’s protection
  in server ticks. A delayed request no longer ages the local dodge cue.
  This changed Combat protocol to `engine_21`.
- Item assignments can give a legacy weapon its own calibrated held length while borrowing another weapon’s swings.

- Packs can draw weapon carries by movement and off hand, including stride loops,
  breathing and guard poses in both views. Stock drawings stay as they were.
  The version 2 stance binding changes the synced profile format. Update server
  and players together for Combat protocol `engine_24`.

- Combat protocol `engine_19` adds live steering to version 2 exits. Update
  server and players together. Trial profiles can catch a landing, branch by
  fall height or slide, limit air actions, hang briefly on hit, preserve sprint
  and scale crouch steps. Up to 256 nodes can share named combo steps.
  Stock weapons keep their attacks and timings.

- Weapon blocks soften knockback and drop the full hurt flash. Shields hold
  firm. Shield shoves stay low and show sparks over interrupted enemies.

- Perfect weapon guards automatically counter. Perfect shields shove nearby
  enemies and briefly interrupt ordinary mobs. Each raise earns one reply.
  Named bosses require an eligible damage type. Reply animations are placeholders.

- Version 2 trials count up to 16 bodies across an action. A blow through several
  parts of one boss pays once. Split hit costs and effects in profiles and earn a
  full combo by hitting the named steps in order. Requires Slop Core 0.97.0.

- Turn the sword edge into the cut in third person, including Passing Cut.
  Timing, reach and hits stay the same.
- Version 2 trials count up to 16 bodies across an action. A blow through several
  parts of one boss pays once. Split hit costs and effects in profiles and earn a
  full combo by hitting the named steps in order. Requires Slop Core 0.97.0.
- Raise a weapon or shield immediately during attacks, abilities and rolls, even in the air.
  Guard ends roll protection, travel and pending hits. Paid costs and the old recovery
  deadline stay. Bind Guard to block in front of a door, or keep using Use.
- Include the reason for refused commands in the server reply.
- Add quarter-circle side cuts, an airborne flip and a crouching heavy to
  the sword rehearsal. Let tables start the standing light partway into
  its wind-up on release. Let fast version 2 turns set a shorter blend
  with the `blend_end` cosmetic marker.

- Rehearse the sword's four-tap jump, landing and crouch chain with the
  optional sketch packs. Keep tucked legs in the air and blend linked hands
  before contact in version 2. The stock sword stays unchanged.
- Show the full chain in the drawing review. Flag tips below the floor
  and measure hip travel separately from foot lift.

- Preview a bent block player and the trial sword in colour and silhouette. Generate
  movement openers and returns from one table. Add spin, flip, corkscrew, lunge,
  drag and low sweep helpers for drawing moves.

- In version 2 trials, a wall stops a stroke even at the grip. Noncolliding
  plants are spared. Live and delayed contacts resolve together across actors.
  Stock weapons keep their existing hits.
- Export and check optional support data for version 2 drawings. Existing clips and paths stay unchanged.
- Add an opt-in, bounded developer trace for server and client events. Requires Slop Core 0.95.0.
- Report the first hostile hit avoided by a paid roll to its owner as `perfect_dodge`.
  Guard ends the chance to earn it but keeps an earned dodge until its original expiry.
- Sketch sword moves and movement variants from named poses. Check both views
  offline or rehearse a trial in the film stand. No changes to stock attacks.

- Third-person version 2 trials hold the loaded toe or heel through a shortened
  step and keep the weapon in the corrected grip.
- Combat protocol `engine_19` adds live steering to version 2 exits. Update
  server and players together. Trial profiles can catch a landing, branch by
  fall height or slide, limit air actions, hang briefly on hit, preserve sprint
  and scale crouch steps. Up to 256 nodes can share named combo steps.
  Stock weapons keep their attacks and timings.

- Raise a weapon or shield immediately during attacks, abilities and rolls, even in the air.
  Guard ends roll protection, travel and pending hits. Paid costs and the old recovery
  deadline stay. Bind Guard to block in front of a door, or keep using Use.
- Include the reason for refused commands in the server reply.
- Version 2 trials can choose an opener by movement. Both openers and returns can
  read a forward hop, sneak and lack of directional input. Keep vertical speed when
  starting a step in the air. Existing files retain their graph ways.
- Raise a weapon or shield immediately during attacks, abilities and rolls, even in the air.
  Guard ends roll protection, travel, hit hangs, landing windows, slides and pending hits. Paid costs and the old recovery
  deadline stay. Bind Guard to block in front of a door, or keep using Use.
- Include the reason for refused commands in the server reply.

- Version 2 trials allow a ground jump during a cut and use the cut's own step for
  post-roll trim. Requires Core 0.96.0. Shipped weapons keep their movement rules.
- Version 2 profiles bind each hand to a calibrated length. Sweeps and spacing
  use the same grip-relative points. Creative range adds nothing to a blade.
  Ordinary swings keep their version 1 timing.

- Version 2 trials keep the first attack press and its direction, check the hold on the server
  and choose the next cut from the conditions at the exit. A settled tap can leave
  before the old node ends, including partway through a tick. A roll in a window keeps the
  combo position. A woven ability returns it once on normal completion.
- Define version 2 move profiles, check bundles and refuse incomplete styles by name. Add shared trace records.
  Spend the remaining part of a tick on the next step and discard blocked distance.
  Stock moves and legacy fallback to swings stay unchanged.
- Let packs draw a move separately in first person, with an optional shield pose. Stock moves look the same.
- Add an opt-in, bounded developer trace for server and client events. Requires Slop Core 0.95.0.
- Check version 2 move bundles and refuse incomplete styles by name. Legacy packs keep their fallback to swings.
- Keep the first attack press and its direction during a version 2 move in the input trial.
  A tap on impact can now lead to one return. Stock weapons keep their original timing.

- In version 2 trials, start the next step in the remaining part of the tick. A blocked
  step loses the distance it could not cover. Stock graphs keep their existing timing.

- Correct the step, striking hand and speed when the server chose a different way into the
  same cut. Other players follow Passing Cut's turn and see a weapon block already held when
  they come into view.

- Export and check optional support data for version 2 drawings. Existing clips and paths stay unchanged.
- Update the server and all players together for Combat protocol `engine_24`. Older clients
  see the required protocol at join. Track input decisions in order. Correct the step,
  striking hand and speed even within the same cut. Send full move state to new observers,
  including Passing Cut's turn and a weapon block already held on arrival.
- Export and check optional support data for version 2 drawings. Build the exit test fixture
  from its drawing. Stock clips, paths and controls stay unchanged.

- Two Featherweight ultra greatswords use the paired hammer motion. Each weapon checks its own reach and shape on shared blows. Replacing either weapon with one that no longer qualifies cancels pending hits and returns you to the main hand’s combo.
- Light attacks build stagger, especially combo finishers. Hammers build the most.
  A move with many hits has a limit per enemy. A locked bar shows stripes.
- Keep light and heavy attacks with Slop Weapons melee weapons even when the crosshair moves onto a block.

- Clarify target lock, Passing Cut and the message for missing mods.

- Show the number and any rebound key for each ability on item tooltips. All nine slots can be used, including spells and gem skills.

- The camera keeps its lock while Passing Cut turns your view and eases back to the target afterwards.

- Lock onto individual boss parts. Hold a movement key with M to switch in that direction on screen.
  Losing a part picks another visible target or shows a message. Needs Slop Core 0.89.0.
- **Passing Cut, the sword's ability:** the player glides past the enemy ahead with a cut and ends behind them, turned
  to their back, and the combo goes on with the blow that would have come next. 22 ticks, 3.5 swings of damage, 8
  seconds of cooldown, on the first ability slot of everything that fights with the sword's moveset. It passes the first
  enemy within 2.5 blocks that is at most 1.5 wide, on the left or else on the right, and only where there is room
  beside and behind it: never through walls, off ledges, into water or lava, or through anybody. Otherwise it is a cut
  with a step straight on. It can follow another ability without a gap. Raised from 1.7 to 3.5 swings after
  [measuring sustained damage](../../docs/combat-moves/abilities.md).
- The feet follow the glide through the turn. When a new move arrives between pictures, the hand
  and sword stay with the body until the next pose starts.
- Moves can go past somebody and turn to them: `pass` and `face` in a node of a move's graph. The server finds the way
  and tells the player's game, which reckons the same and is put right if it saw the enemy elsewhere. The turn is the
  same on both sides and no wider or longer than the file says. The view turns with it, a part with every picture, and
  the mouse counts on top; `turn_look` in `slop_combat_client.json` turns that off. Server and players need the same
  version of the mod.
- A step no longer ends in lava: lava on the floor counts as a ledge, for moves and for the steps of swings. Steps
  elsewhere are as before.
- Weapon abilities use rebindable keys 1, 2 and 3 while the main hand has the matching ability.
  The held weapon lists its abilities. Signs by the hotbar show their keys, cooldowns and any active swap lock.
  Change their size or hide them in the client settings.

- The engine tells other mods when a light combo ends, and a metal can allow a second roll right after the first.
  It protects half as long, and the rest after it is that of both. Wraithsteel does this with Slop Metals. Server and players need the
  same version. Needs Slop Core 0.71.0.
- Draw a longbow with feet wide and the string by the ear, and push the bow away from it. Needs Slop
  Core 0.70.0.

- Show the short bow at full thickness. Carry it in the opposite hand and
  draw the string with the main hand. Lower a shield or torch to take the grip.

- Brace the short bow, draw to the cheek and release. Holding past full draw costs
  stamina. Roll to cancel, keep holding use to draw again on exit. A perfect
  release adds 10 stagger on the first hit.
- Keep the forearms apart as the archer draws the string to the cheek.
- Aim the arrow at the crosshair as the bow rises. Other players see the arrow
  follow the archer’s look, including when aiming straight up or down.
- Groundwork for weapon abilities: an ability is a data file with a sort (woven into a combo, a finisher, or alone), a
  cooldown, a move and what it does; a state is a data file too. A woven one begins as the current blow ends and hands
  the combo back where it left it. Chain ready abilities straight out of a combo, even across weapons.
  Each cooldown runs while the weapon is put away and survives death and leaving. Servers can set
  `lock_abilities_on_swap` to `true` to restore the wait for other kinds of weapon (`ability_swap_lock`, 3 seconds). Needs Slop Core
  0.68.0, and server and players need the same version of the mod.
- **Swords fight with a drawn combo:** a wrath cut, a middle cut and a high cut, and a heavy cut from
  the shoulder. This goes for vanilla's swords, other mods' swords, Slop Weapons' sword and any item
  with attack damage that nothing else names. Body, arm and blade follow one path, and the blade
  hurts whom it passes instead of everyone in an arc.
  - As strong as before: three taps take 40 ticks and do 3.2 swings' damage, as the three swings did.
    The cuts do 0.75, 0.95 and 1.5 of a swing instead of 0.95, 0.95 and 1.3, in 8, 13 and 19 ticks
    instead of 12.5, 12.5 and 15. The heavy cut still costs 20 stamina, does 1.7, fills 15 of a
    stagger bar and lasts 18.75 ticks.
  - Shorter reach: the first cut reaches an enemy 2.5 blocks away from middle to middle, after its
    step, where the swing reached 3.3. Cuts step 0.6 to 0.9 blocks toward the enemy.
  - A cut lands 4 ticks after the tap (the last one 8), where a swing hit after 2. A heavy cut lands
    4 ticks after it begins, as before.
  - Effects, gems and spells that count hits get 3.2 hits a phrase instead of 3. A sword wears by 2.7
    a phrase instead of 3. Nothing sweeps, as before.
  - Two swords, or a sword with another weapon, swing as before.
- Fixed: a very long movement could make the server stand still. After an attack's step, the
  server looked at the ground every 0.05 blocks between the player and the place their game
  named. A player who mounted a horse, boat or minecart during a step named a place near the
  middle of the world, as riders' games do, and a tampered game could name any. Such places are
  no longer followed: no step and no word about one counts beyond 16 blocks, and a rider's word
  is left to the game. Steps within that are cut at edges exactly as before.
- Other mods can bend the limbs of their own bodies as players' do, through the core's `Limbs`. Needs Slop Core 0.58.0.
  Players move as before.
- A swinging weapon leaves a trail along its edge, with more strokes the rarer it is. Named weapons
  can have a painted one. Resource packs choose the styles. A weapon without a rarity leaves the
  common trail, a crafted one at most the rare one.
- A hit that does damage throws sparks, holds the striker's pose for a moment, nudges their view and
  bends the enemy. Each player can turn each of these down or off in
  `config/slop_combat_client.json`. Old files keep working. Needs Slop Core 0.48.0.
- An optional combat camera. Turn on `combat_camera` in `config/slop_combat_client.json`
  for a view over the shoulder. In that view or in first person, Z follows an enemy or
  lets go and M picks another. Flick the mouse to break the lock. Smaller movements
  ease back. The view lifts for close fights and draws back for giants.
- Enemies that only flinch, stagger or duck keep their feet on the ground. They are pushed as far as
  before. Strong level and rising hits still lift, and so do Knockback and sprinting. The legs of a
  struck enemy no longer fly apart.
- Whoever an attack made of moves strikes turns red, cries out and falls dead when the blade is seen to
  arrive, not a moment before.
- The Legendary trail shines a little stronger. A resource pack's ordinary trail may be up to 0.7 opaque.
- The groundwork for new attacks: moves as files, with blade paths that the server follows. No weapon uses
  them yet, and fights are as before. Server and players need the same version. Needs Slop Core 0.47.0.
- Such a move can be drawn as a clip, which resource packs can replace. Body, weapon and the own hands
  follow the path that the server strikes along, from any pose into the move and out of it. Without a
  clip the usual body follows it. The game's attack indicator fills until the next move may begin.
- Moves gained these rules with Slop Core 0.50.0.
  - Their blows hurt with the weapon of the hand that strikes. What a whole attack does once, such as pushing,
    wearing the weapon or setting fire, several small blows do once together.
  - A heavy blow can break off what an ordinary creature is doing, never a boss. New setting
    `stagger.interrupt_seconds` (0.5).
  - Each moment of a blow shows on the enemy as a swing's hit does, along the way the blade really goes.
- Such moves leave the same trails by rarity as swings, along the exact way of the blade, and a thrust a
  thin streak off its point. Their hits spark where the blade met the enemy. The settings are the same.
- An enemy that is hit again while it still recoils bends on from there instead of jumping back first.
- More groundwork for them: a move's step runs on the server and at once in the player's own game, stops at
  ledges, walls and before others, and a difference is walked off instead of jumping. A leap never lands in
  somebody. Players with a slow connection strike creatures where they saw them, up to 0.2 seconds back, but
  never bosses or other players.
  A step ends so far from whoever stands ahead that the blade has room, big or small. A move's file can say
  how far.
- Creatures can go from one of these moves into the next without a gap, and players see their body where the server
  has it, also in a leap. Needs Slop Core 0.59.0.
- A creature's blow with these moves is judged for each player by their own line, up to 200 ms: who got out of the way
  in time on their screen isn't hit any more.
- Movesets and pairs can name such moves for a tap and for holding, with the new optional field `moves`.
  Files without it work as before.

- A drawn pose can drag a blade over the ground. Its back follows the steps behind the player.
  Needs Slop Core 0.39.0.

- Movements of the whole body: other mods can say that a player crawls, kneels beside somebody or is
  pulled up, and Slop Combat draws it from files that resource packs can replace, also for the own
  hands. Slop Downed uses it. `drawn_animations` turns it off. Needs Slop Core 0.36.0.
- With Slop Titles the stagger bar of a boss lies inside its styled boss bar.
- An attack can carry the player over the ground, as part of the swing, and the movement keys can
  direct it: ahead, back or to a side, each with its own distance, hop, shape, timing and look. It
  can be a dash, in which the legs don't walk. A direction held at the click still counts if the keys
  are let go before the attack begins.
- A drawn attack can turn the whole body about itself, and hold back the walking of the legs. The
  own view doesn't turn with it.
- A moveset can reward a light combo in which every attack hits an enemy with a little more damage,
  which adds up and quickly runs out. Small fields below the crosshair show it.
- In your own view a heavy weapon goes over the arm on its way into a block, instead of
  whipping the arm around.
- Steps and rewards are for data packs. None of the engine's own weapons does either yet, and without
  the new fields a moveset works as before.
- Tells other mods who is in a roll, on the server and in the player's own game. Needs Slop Core 0.30.0.
- Whoever is down, with Slop Downed, neither swings, blocks nor rolls.
- A weapon's tooltip can say how much its block stops and costs, for Slop Weapons.
- Other mods hear when a roll is over (`CombatSignals.ROLL_END`).
- Whoever is held, such as in a possession or in Coffin Sleep of Slop Armor, neither swings, blocks
  nor rolls.
- A weapon may block better by what it is made of, as those of bone from Slop Weapons do. A pair takes
  the average of both. New settings `block.max_reduction` (0.8) and `block.min_cost_factor` (0.5) limit
  what armor and weapon do together. Needs Slop Core 0.20.0.
- The weight of armor from Slop Armor changes what rolls and blocks cost. Needs Slop Core 0.10.0.
- Weapons with a moveset now swing: a click with a sword, an axe or another such weapon plays the next
  attack of the combo, and it hits every enemy in its shape at the hit moment. Damage per second is
  what the weapon shows. Enchantments, armor, critical hits and sprint knockback work as before,
  and vanilla's sweep is replaced by the shape.
- Clicks during a swing or a roll do nothing and never disturb the animation. They count again in the
  last 0.2 seconds, so clicking in rhythm plays the whole combo.
- Swings, held attacks, blocks and rolls turn into each other without a jump, and the game's own arm
  swing no longer shows underneath.
- Resource packs can draw how a kind of weapon moves, with the whole body: a stance, bending elbows,
  knees and waist, feet that don't slide, and the arm in the own view. Armor, second skin layer, cape
  and elytra follow. `drawn_animations` in `config/slop_combat_client.json`
  turns it off.
- Swords, pairs of swords and hammers have drawn animations: a light stance, a guard that lasts 5
  seconds after a fight, and their own cuts, blows, steps and block. All other weapons move as before.
- A hammer is really held with both hands, one apart from the other, however you stand, run, strike,
  block or roll. Made one-handed, it is swung with one, and two of them fight as a pair.
- In your own view a sword stands upright where the game shows it, now with the arm that holds it. It
  tips over to strike, points outward as it passes, and comes back up. The heavier a weapon is, the
  further it lags behind when you turn. The fist stays closed around the grip: the whole arm turns
  with the weapon instead of letting it tip forward, and comes in from its own side. It moves only as
  much as the weapon needs, also when you roll or block out of a swing.
- The first blow with a weapon doesn't make the picture stop: its attacks are worked out in the
  background as you take it into your hand.
- With drawn animations a combo is one flowing movement. The follow-through of one strike is the
  wind-up of the next, hips go ahead of the weapon, and the hand turns it over while it is led
  around. If you stop, the swing runs out into the stance.
- The side that strikes leads in every swing, and wrists and elbows only move as they can.
- Your weapon bites for a moment when it hits something.
- Others see you draw back for a heavy attack.
- Each player's hits count on their own, so two players on one boss both do full damage.
- A light attack hits 0.1 to 0.15 seconds after letting go of the key, a heavy one 0.15 to 0.45
  seconds after the hold. The weight is in the wind-up and the way back: the strike itself is fast
  with every weapon.
- A hammer's light attack is wound up first and hits after 0.35 seconds, 0.15 later than before. Its
  damage per second is the same.
- You walk slower while swinging.
- Heavy attacks: hold the attack key for 0.3 seconds. They cost 20 stamina, and are refused without
  it. Light attacks cost nothing, and with these weapons now swing when you let go of the key.
- Stamina, shown as a small bar below the crosshair while it isn't full. It is kept by the server.
  Its values and the heavy attack's cost are in `config/slop_combat.json`.
- Heavy attacks count towards stagger, and effects that wait for a heavy hit work.
- Poses for swings, the heavy attack's wind-up, rolls and blocks, in first and third person, also
  for other players. They are made from each attack's numbers, and an attack's `pose` can tune them.
- Blocking: hold the use key with a weapon. It prevents 60% from the front, and a block raised just
  before the hit takes no damage and staggers the attacker. It costs stamina, and with too little
  the guard breaks. Whatever else a right click does, and what the off hand holds, comes first.
- Shields block from the moment they are raised, can block perfectly, and cost half the stamina.
- Effects that wait for a block or a perfect block work.
- A swing takes only enemies along: monsters, attacking mobs and other players. Villagers, animals,
  golems and calm neutral mobs are hit only when you aim at them.
- A swing costs the weapon durability once, however many it hits.
- A click at a block in reach still mines, unless an enemy is in the way.
- The server checks every swing and hit: timing, the held weapon, reach and line of sight.
- A player without the mod gets a message about what to install when joining a server that has it.
- Movesets for swords, axes, daggers and hammers, and which items use them, are data pack files.
  Vanilla and other mods' weapons get one by their tags or their attack attributes.
- Rolling, on the R key: 25 stamina, 3.5 blocks in 0.4 seconds, faster than a sprint, in the
  direction you move, backward when standing still. No damage, knockback or effects in the first 0.3
  seconds, whatever the attack; only the void and `/kill` get through. A roll calls off a swing
  until just before its hit.
- A roll ends a block, and holding the button through it gives no perfect block.
- Stagger bars: heavy attacks and perfect blocks fill them, and they grow with the group. The Wither,
  the Warden and the Elder Guardian stop for 3 seconds with a full one and take more damage. Other
  mods can give their mobs one. The bar is drawn under the boss bar.
- A weapon in each hand: the light combo alternates the hands, the heavy attack uses both, each
  weapon hits with its own numbers, and a pair does 15% more damage over time and blocks 40%.
  Two-handed weapons need the grip attribute or the `one_handed` component. Pairs can be set in data
  packs and in the config.
