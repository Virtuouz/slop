# Unreleased

- Accept player stagger points, let a force shield fill the bar with explicit excess and let mob mods report combat tiers and holds.

- In 0.100.0, add `slop_core:sparks`: a shower of glowing sparks that stays where it was shed,
  the same for every viewer. It is the first kind taken over from the film stand
  ([plan](../docs/effects/promotion.md)).
- In 0.99.0, play cosmetic effects at moving client points with the shared detail budget, initial values and contact material.
- Add one-shot `slop_core:burst` layers for tumbling chips and dust. They use the same
  impact direction, strength, surface and ground sampler as ground effects.
- Add ground attachments, discs, travelling rings and temporary floor marks drawn from strokes.
  `Fx.play` can send the impact strength and surface with the direction in one message.

- In 0.98.0, expose combat observer presence and the current take UUID. Include input context, exit choices and roll protection in observations.
- In 0.97.0, add optional hitbox owners, separate resource shares in `HitShare`
  and an observer check for combat diagnostics.

- In 0.96.0, let a combat engine take the winning post-roll stride through `RollMotion`. Existing `RollStrikes` offers and the default dash still work.
- In 0.95.0, add optional synchronous combat observations through `CombatEvents.observe`.

- In 0.94.0, add `CombatOnly` for melee items that reserve the attack key for fighting.

- In 0.93.0, clarify option controls, particle limits and gear effects. Gem tooltips now use sockets and mark inactive gems.

- In 0.92.0, let a release without arrow entities report its first damaging hit through Volley.
- In 0.91.0, share numbered ability keys between Combat and standalone Weapons. Adapt legacy item skills and let a key fire one effect by ID.

- In 0.90.0 the new `slop_core:fire` layer leaves heat, sparks and smoke along a moving path. Packs choose the colors, the pixel size in blocks and how fast it rises and cools. Existing plumes still follow their holder. `/slop effect stress` now measures free fire alone and alongside plumes.
- New in 0.89.0, `EnemyHitboxes.preventLockWhen` lets a boss keep invulnerable parts out of camera targeting.
- In 0.88.0, let unique sources share an optional `exclusive` group for rewards that can't appear together in a bag.

- Add `Gear.activeGem` so a kill can check the gem on the exact weapon that dealt it.
- New in 0.86.0, operators can measure the effects engine with `/slop effect stress`. It reports frame times, CPU time and uploads on their own machine with the window uncapped and VSync off. It leaves saved options alone and flags a possible driver cap.
- Core 0.84.0 lets gear mark titles, descriptions and flavor text through `TooltipLines`.
- New in 0.83.0, rings and fire fans accept optional `depth` for a rounded body and its burning rim.

- New in 0.81.0: effects from files (`api.fx`, on the client `client.fx`). An effect is a file in a resource pack, built
  from layers, hung on a mob's bone, a mob or a place; the server says which plays and how strong, a player's game
  draws it (`Fx.attach`, `Fx.once`, `Fx.play`). First layers: `ring` and `flame_sheet`; both can follow late and swing over
  (`lag`, `sway`). Plumes curl back and shed sparks within the edges of their texture.
  Try one with `/slop effect`. See `docs/effects.md`.
- In 0.80.0, `LastCamp` in `api.event` lets a mod offer a lost stack for its owner to
  reclaim once, or describe the look of a campfire.

- New in 0.78.0, loot can fill empty gem slots through `Benches.fillGems` using registered workbench tabs. `Occupations.active` checks whether a mob still acts on its occupation.

- New in 0.77.0, gem files can name `ranged` and `magic`. Gear can choose a gem slot separately from its effect slot.

- New in 0.76.0, `api.mob.Factions` shares sides and loot decisions. Tier providers can distinguish ordinary titles from given names and bosses.
- New in 0.75.0, add shared unique recipes and sources in `api.unique`. Keep the event that earned a bag through delivery and saving.

- New in 0.74.0, `Occupations.lineup` lets mods choose who holds a tier and who takes a trade at spawn, including the share a place would equip.
- New in 0.73.0: `Gear.registerUpgrades` gives a mod recipes that upgrade gear at the smithing table whose material is data.
  `GearMod.material` and `withMaterial` make the change.
- New in 0.72.0: with a metal's trait, shots of a `Volley` follow the same rules as blows, and armor may have texts of
  its own.
- New in 0.71.0:
  - Metals can change how one plays: traits are files in `data/<pack>/slop_core/trait`, described in
    `docs/metals.md`. `GearMod.metals` says which of them an item is made of.
  - `CombatSignals.COMBO` tells of the end of each light combo, full or broken.
  - `RollChange` (`api.combat`) says how a player's gear changes their rolls.
- New in 0.70.0: `DrawnBow.Shape` names how the archer stands, short or long, and `shape` takes the
  registries. `Volley.flown` says how far an arrow came. The action `slop_weapons:slow` takes
  `quiet`, for a slow without snow.
- New in 0.69.0: `DrawnBow` gives the combat engine the draw time and string position.
  `Volley` shares one hit and one weapon copy across all arrows from a release.
- New in 0.68.0, for weapon abilities, all in `api.combat`:
  - `Abilities` lets a mod say which abilities an item has beyond the one of its kind of weapon, and which that one is
    for an item without a moveset.
  - `CombatStates` gives a body a state from a data file, counts it and takes it away. Without Slop Combat nobody has any.
  - `CombatSignals.ABILITY` fires on the server when a player's ability begins.
- A server that stops no longer hangs at "Saving worlds" with a busy processor and nothing saved. It could happen, with
  or without mods, if a chunk that was about to be unloaded was needed again just before. No chunk is saved or
  unloaded differently for it.
- New in 0.67.0: `Gear.isSpecial` says whether an item is one of a kind, by its name or the item and trim tags
  `slop_core:special`. `Mobs.earnsLoot` asks the mod that limits farms, and `Fortune.Finds.around` says what score finds are
  around. What a mob with an occupation carries has its roll from the start and isn't drawn as it falls.
- New in 0.58.0, `Limbs` on the client bends elbows and knees of models shaped like a player, with the armor on them, if a
  mod can do it. Slop Combat can. Without one limbs stay straight.
- New in 0.55.0, `Occupations` (`api.mob`) gives a mob an occupation such as a guard, asks for it and tells of changes.
  `Mobs` says whether a mob has a tier, and how a new one came into the world. Without a mod that knows occupations or
  tiers nobody has any. `Mobs.spawnedBy` says it for mobs that a mod places itself.
- New in 0.61.0:
  - `Scenes.presentEverywhere` shows a sky, title or sound to everybody in a dimension.
  - `WorldEvents.runningAt` answers for the whole Overworld during a Blood Moon.
- New in 0.59.0: with `MoveDriver.Entry` a creature turns and steps out of one move into the next, and a move
  that is started in `Doer.over` begins without a gap. `MoveView.Shown.passage` tells its picture how far it got.
- New in 0.60.0, for whatever may not help a player out of a fight:
  - `BossFights` (`api.combat`) says who is in a boss's fight and whether one goes on around a place. The core tells
    of the dragon and the wither, and mods tell of their own bosses.
  - `InCombat` (`api.combat`) says how long ago a player exchanged a blow.
- New in 0.56.0, `api.choice` lets mods share a row of choices, controls and an order screen.
  Players can switch during a fight. The spell book of Slop Magic is the first. Only outside fights can they change which entries are awake.

- New in 0.54.0, `client.look.Facets` draws shaded faces and tapering sections in world or model space.
  Use a solid color or a patch of a pixel texture, including cutouts.

- New in 0.53.0: `GearWorth` (`api.gear.score`) says what a weapon, a piece of armor or a whole set is worth,
  ours, vanilla's and other mods', with or without enchantments. It was Slop Fortune's.
- New in 0.51.0:
  - Scenes can show a temporary sky by ID, with fog and outdoor light. It fades in and out within
    four seconds when a scene starts or stops, and a skipped phase doesn't make it jump.
  - Mods can offer swarm leaders through `EventActions`.
  - `WorldEvents` (`api.event`) says whether a world event such as the Blood Moon runs in a
    dimension or at a place, and tells when one starts and ends.
- New in 0.50.0:
  - Effects go by `HitShare`: small blows set off together what one whole swing does. An action of another mod
    multiplies what adds up by the new `EffectContext.share()`. For whole swings nothing changes.
  - `OneBlow` (`api.combat`) says which hits belong to one blow, and `CombatSignals.INTERRUPTED` that a heavy
    blow broke off what a creature was doing.
- New in 0.49.0, `Fortune` (`api.fortune`) lets a mod decide how good finds and how strong mobs are, `SharedPlace`
  and the structure tag `slop_core:shared_place` say which places' visitors belong together, and `Gear.draw`,
  `Gear.roll` and `Gear.isRolled` roll found gear. Without such a mod nothing changes.
- In 0.48.0 a held model can also give the striking edge of its picture to Slop Combat through
  `BladeModel.edge()`. Models that only give the outline still work. `GearMod.identity` tells a
  piece's rarity, its name if it has one and whether it was crafted. Client renderers can ask
  `BossTrails` for a sweep of any style, and read how a struck mob gives way with `MobRecoil.of`.
- New in 0.47.0: `MoveDriver` (`api.combat`) lets a boss or a creature do a move of the combat engine by its ID, `MoveView`
  shows it in players' games, and
  `HitShare` says how much a hit counts for effects. Nothing uses either yet.

- In 0.46.0, mods can offer phase actions and safe creatures through `EventActions`, check
  for a loaded gate with `Gates.exists` and play temporary scenes with `Scenes.present`.

- New in 0.43.0, `api.biome.BiomePlaces` shares place chances, weights and the top block of a
  biome with the workers that plan and locate structures.

- In 0.42.0, mods can play scenes (`api.scene`) and check which blocks players placed
  (`api.placed`) without Slop Bosses. Both read the saves made by Slop Bosses.

- New in 0.41.0: `BossFlash` on the client gives boss renderers a half-strength red flash on hits.
- New in 0.40.0:
  - `Immovable` (`api.combat`) and the tag `slop_core:immovable`: the one place that says which creatures no gem,
    effect or spell of a player throws, pulls or holds: bosses, and what belongs to a boss's fight. The actions
    `pin` and `shove` ask it, so called creatures and a boss's followers are now slowed instead of pinned, and
    not shoved.
  - `Effects.hold`, `Effects.areFriends`, and `Effects.damage` with a kind of damage of one's own
    (`api.gear.effect`), for spells.
- New in 0.39.0, a held model can tell Slop Combat where its grip and the back of its blade are
  through `BladeModel` in `api.combat`.

- New in 0.37.0, `api.biome.BiomeLife` lets mods ask a biome about elite chances and preferred
  boss arrival sites. Without a provider both answers leave the game unchanged.
- `BodyMoves` (`api.body`): a mod says what a player's whole body does, such as crawling hurt or being
  held, and a mod that draws it asks. Several rules may answer: the highest rank wins, and the ID
  decides a tie. This is 0.36.0.
- Looks that move (`assets/<namespace>/moving`, `core.client.look`): items with loops of frames and pixels that
  shine in the dark, blocks with faces that shine, and one clock for all of it (`LookClock`), which stands still
  while the game is paused. The model of a picture (`PixelMesh`, `api.look.Picture`) moved here from Slop Weapons.
  This is 0.35.0.
- New in 0.34.0:
  - `GearScore` and `ScoreRange` (`api.gear.score`): one hidden number for how good a piece of gear is, which loot
    asks for. `GearMod.score` answers for a mod's pieces. `Tiers` and `TierRange` are gone, and a `LootRequest`
    has an optional score in place of two tiers.
  - Loot functions and loot bags take `"score": [170, 265]`, or nothing for what is usual at the source. `tiers`
    is still read.
  - `GearCommands`: what the commands for gear share.
  - `GearTooltip.rarity` in place of `tier`: no tooltip names a tier.
  - `WithoutSwing` (`api.combat`) and the damage type tag `slop_core:without_swing`: damage that no swing dealt.
    All projectiles are in it, and a mod adds its own.
- `CombatSignals.FELLED` (`api.combat`): an enemy fell as if dead but will be back, as a boss between two
  of its lives. Effects on a kill go off then too; loot and records don't. This is 0.31.0.
- New in 0.30.0:
  - `Rolling` (`api.combat`): who is in a roll just now, for mods that work without the combat engine.
  - `GearSource` knows strong mobs (`STRONG_MOB`; tag `slop_core:strong_mobs` and
    `GearSource.strongMobs`), and `GearSource.of` says as what a mob's loot counts. A `LootRequest` and the
    loot functions carry the source. They roll as often as other mobs' items.
    What a boss has called into its fight (`Called`) is never one.
  - `Range` (`api.gear.score`): something rolled between two numbers.
  - `WeaponGuard.block`: how much of a hit a block with a weapon stops and what it costs, as the engine says.
  - `RollStrikes` (`api.combat`): one place for everything that carries a player into the blow after a roll, so that
    two of them are one step, the longer one.
  - `CombatSignals.ROLL_END`: a roll is over.
  - `HitPauses` (`api.combat`): each player's own pause after a hit on one entity, so that in a group
    nobody's blow blocks another's. A player's weapons, shots and pets share one. For bosses.
  - `Rarity` has a `form` from 1 to 5, which drawing gear of this rarity shows. Without it in the file it
    is one more than effects and gem slots together. `Rarity.form` looks it up for a piece.
- `Called` (`api.combat`) and the tag `slop_core:called`: creatures that only exist as part of a boss's
  fight. Whoever rewards or strengthens monsters leaves them out. This is 0.29.0.
- Loot bags (`LootBags.give`, `api.loot`): a mod hands a player a bag that they open by hand. Kinds are
  data files (`slop_loot_bag`), the content is drawn at the opening, and bags for the dead and the absent
  are saved with the world. A kind may ask for gear, which gives nothing where no mod has any. This is 0.28.0.
- `Downed` (`api.combat`): whether a player lies on the ground, bleeding out. Mods say so and ask, and
  can choose those who stand first. Whoever is down is held, and their gems, effects and jumps do nothing.
- `StructureSearch` (`api.world`): the nearest structure, without stopping the server.
- For gems: `attacked` (every attack, also a miss or a shot), `friendDamaged` (a friend of the owner
  is about to lose health) and `sneakSkill` (the skill key only while sneaking, and then for that gem
  alone). Combat engines tell of each swing with `CombatSignals.SWING`.
- The server's `armor_gems` reaches players, so their game shows the right gems as asleep.
- `Jumps` (`api.combat`): one place for everything that makes more of a player's jump, so that two of
  them never share one.
- `WeaponGuard` (`api.combat`): a mod about weapons says how much better or worse a weapon blocks, a
  combat engine does it.
- `ConfigReload`: mods hear of `/slop reload`, for settings that aren't in a config file of the core.
- A bench tab may turn an item into another one (`BenchTab.makes`). The core still refuses an offer
  that loses anything stored on the item.
- The bench's button and text show everything that will happen as their tooltip, and no tooltip of the
  list lies on that text any more. This goes for armor too.
- `MaterialFamily`: metal, bone and arcane, the same for weapons and armor.
- Effects without `price` and `share` (free effects), for passives and spells that come with
  something else. Of the same one on several pieces only the strongest counts. `Triggers.codec()` and
  `Conditions.codec()` let mods use triggers and conditions in their own data.
- `MayMove` (`api.combat`): whether a player may be thrown or taken through a wall just now. Mods
  register rules; Slop Bosses says no during a fight.
- The actions `slop_armor:around` and `slop_armor:shove`, and `Foes`, moved here from Slop Armor under
  their old names.
- Benches (`api.gear.bench`): the shared part of a workbench for gear, moved here from Slop Weapons:
  slots, screen, gem rules and the server's checks. Mods register what can be changed about their
  items, and benches of their own look; every bench takes the gear of all mods. On its own this adds
  nothing to the game.
- Boss slots: generated places name the boss they keep room for, and the mod that has it
  registers a provider (`api.poi.BossSlots`).
- The weight of a player's armor (`ArmorWeight`): a mod about armor says what it changes, a combat
  engine does it.
- For gear mods: the places where vanilla items get their one roll (chests, fishing, trades,
  crafting, mobs), rolls stored in an item's custom data, settings sent to players, and a way to add
  items to other mods' loot requests moved here from Slop Weapons or are new. Mods can say that
  something else holds a player's body. On its own this adds nothing to the game.
- Mods can have shapes of particles drawn (lines, rings, arcs, clouds): one message a tick for each
  player instead of a packet for every dot, with a smaller share for players without the core. New
  setting `vanilla_effect_packets`.
- Jobs: mods can do heavy calculation beside the server thread and apply the result on it.
  `/slop perf report` shows them.
- Rarity, effects, gems, rolling and re-rolling, their loot function and tooltip lines moved here
  from Slop Weapons, so that other gear can use them. Effects and gems say which slots they are for,
  an effect on a second piece counts half, and gems on worn gear have their own limit,
  `armor_gems`. On its own this adds nothing to the game.
- The world remembers what happened: mods send signals, data files in `data/<namespace>/slop_fact`
  make facts of them, for the world and for each player who took part. Mods can read and set facts
  from code, and operators with `/slop facts`. The Ender Dragon's death is remembered, also in worlds
  where it was slain before. On its own this changes nothing a player notices.
- Gates: data files in `data/<namespace>/slop_gate` keep something closed until facts hold, with a
  hint for the player. Operators hold them open or closed with `/slop gates`. The core has none of its own. `"gates": false` in its
  config switches all of them off.
