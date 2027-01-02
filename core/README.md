# Slop Core

The library the Slop mods share. The jar of every mod that uses it contains it. Alone it changes
nothing a player notices.

It has config files with `/slop reload`, the interfaces through which mods meet without knowing each
other (`api.combat`, `api.loot`, `api.poi`), [loot bags](#loot-bags), the world's memory (`api.memory`), jobs (`api.jobs`) and gates that
open once it remembers something (`api.gate`). And it has what all gear shares: rarity, effects,
gems, rolling and re-rolling (`api.gear`).

## Observing combat

Since 0.95.0, `api.combat.CombatEvents.observe(consumer)` returns an `AutoCloseable`.
Close it after the take. A consumer receives immutable `Observation` values synchronously
on the emitting thread. It cannot veto combat. Keep callbacks short and thread-safe.
Existing combat callbacks are unchanged.

Since 0.98.0, guard hot paths with `CombatEvents.observing()` before allocating
a callback. `CombatEvents.take()` identifies the interval from first subscription until
the last listener closes. Overlapping observers on both integrated threads share it.

Use `CombatEvents.emit(() -> ...)` with all sampling inside the supplier. Without a
subscriber the supplier never runs. Follow the [observation contract](../docs/combat-engine.md#observation-contract).
Kinds, views and hands are lower-case strings, resource names include their namespace,
and points and boxes contain only coordinates.

During a player hit, `HitShare.of(attacker)` gives its effect share and
`HitShare.resourceOf(attacker)` gives its resource share. The three-argument
`during` gives both the same value. Outside the hit each returns one.
`CombatEvents.observed()` lets a producer skip expensive snapshots when idle.

## Melee weapons

An item that implements `CombatOnly` tells Slop Combat to swing even when aimed at a block.
Slop Weapons also stops block breaking with these items on both sides.

## Drawn weapons

From 0.69.0, an item that implements `DrawnBow` supplies the full draw in ticks and the grip and
string positions on its picture. Slop Combat can then animate it and interrupt a draw.
From 0.70.0 the `Shape` also has a `Stance`: `SHORT` brings the string to the cheek, `LONG` stands wide
and pushes the bow out from a string held by the ear.

Make one server-side `Volley` per release, with the stack itself, and attach every arrow once its base damage
is set and before spawning it: the [traits](../docs/metals.md#traits-a-metal-that-changes-how-one-plays) of the shooter's metals change that damage.
Report health lost to `Volley.hit`. For a spell without arrow entities, call `volley.hit(shooter, target, damage)` on the same release for each target. The first damaging impact raises `CombatSignals.HIT`
even without Slop Combat. `Volley.flown(arrow, target)` is how far it came. During its callbacks use `Volley.weapon(player)` for the
weapon that fired. The live link ends when the shooter dies or leaves or the arrow
unloads. Vanilla saves the weapon and damage separately on the arrow.

## Choosing during a fight

Since 0.56.0, mods can share a short row of choices through `api.choice`. Register a
`Choices.Provider` with `Choices.register(id, provider)` at common startup. Until a mod does,
there are no keys or display. The first provider in ID order with a nonempty row wins.

- `row(player)` returns an optional `ChoiceRow(entries, active, selected)`. The server asks each
  tick and again on input. Answer only while the player has the right equipment. Keep this cheap.
- Give up to 16 entries in the player's order. Each `ChoiceEntry` has a unique, stable ID,
  a display stack with its name, an amount (-1 hides it), the game tick when its rest ends
  and the full rest in ticks (both zero for none). The stack is only a picture.
- The first `active` places are awake. Read `row.selected()` when using the choice. It falls back
  to the first awake entry if the old one is asleep or gone, and is empty if all sleep.
  A rest doesn't prevent selection. The provider checks whether the choice can be used.
- `save(player, row)` gets the new order and selection on the server. Write the IDs back to
  the item or player. The core saves nothing. [ChoiceShots](../testbed/src/main/java/io/github/virtuouz/slop/testbed/ChoiceShots.java)
  is a small example that remembers them for the film.

An item isn't the right picture for everything. On the client, `ChoiceLooks.register(id, look)` lets the
provider's mod draw its own icons, show the row in its own HUD, hold the keys back for a moment and
play a sound. `ChoiceLooks.row(id)` is the row as the player sees it. The spell book of
[Slop Magic](../mods/magic/README.md) does all of this.

**G** goes forward, **J** back. Hold **Left Alt** and scroll down or up for the same steps.
The gold frame moves at once. The server checks the ID against the awake entries and sends
the result, including corrections. Blue bars shrink as rests run out. **K** opens the order
screen, where each arrow exchanges two neighbors. All four keys can be changed in Controls.

`Choices.locked(player)` prevents any swap during Minecraft combat, for the same 300 ticks
after dealing damage to a living target, and while a rule registered with
`Choices.fightingWhen` holds. Slop Bosses uses the same check as for leaps. If your own
screen changes the order too, check the lock on the server before writing.

Weapons use keys 1 through 9 for the abilities present on the main-hand item.

## Shapes in the world

In `WorldRenderEvents.AFTER_ENTITIES`, a `client.look.Facets` takes the render context and draws
solid RGB faces at world positions. Use `shaft` for a taper or a point, or `join` successive
rectangular `Section`s to bend a shape and `cap` its ends. It subtracts the camera before rounding
to floats. Finish the shape before changing buffers. For a held item you can pass your own buffers,
pose and origin. Available from 0.54.0.

Call `texture(file, width, height)` with a PNG resource and its size in pixels. Give `face`,
`join` or `shaft` a `Facets.Patch(x, y, width, height)` from that sheet. A block normally takes
16 pixels. The face shade multiplies the painted color and transparent pixels leave holes.
Keep the upper left pixel white for solid marks. For a curved strip use `patch.slice(start, end)`
with the two fractions along its length, so the grain continues from one section to the next.

## Event actions

From 0.46.0 a mod can offer [Slop Events](../mods/events/README.md) an action through
`api.event.EventActions`. Only depend on the core. Register during startup.

```java
EventActions.register(id("spiders"), options -> () -> (context, resumed) -> {
    if (!resumed) context.wave(EntityType.SPIDER, 2);
});
```

The reader gets the action object without its `id`. Validate options there. Throwing
an exception disables only the event that asked. Return a supplier of fresh
`EventActions.Action` instances. On the server thread the engine calls these methods.

- `open(context, resumed)` starts the phase or restores it. Store progress in
  `context.data()`. The run UUID, level, origin and elapsed phase ticks belong to the context.
- `view(player, true)` shows current effects to each player, including late arrivals.
  Undo them on `view(player, false)`. Keep sky, light and bars temporary, keyed by run.
- `tick(context)` runs while the phase is active. Use [jobs](#jobs-heavy-work-beside-the-server-thread)
  for heavy calculations. Check that the action still owns the result before applying it.
- `close()` releases everything, including on server shutdown and after a partial start.

Use `context.wave(type, count)` for spawns. The engine caps and places them, remembers
survivors and discards them at the end. A mod can opt in a safe type with
`EventActions.offerMob(type)` after registration. It must work without spawn initialization
and tolerate rebuilding with its remaining health. No block damage, conversions, inventory,
additional spawns or chunk tickets. An action must never break or fill a container.

`Gates.exists(id)` distinguishes a loaded gate from an unknown one. `Scenes.present`
plays sound, title and sky steps alongside other scenes, without an independent save. The caller
owns the saved clock and stops the scene on cleanup.

From 0.51.0 `EventActions.offerLeader(id, provider)` lets a mod strengthen an event
creature. The provider gets the mob before addition to the level. Apply the same
changes on recall, without spawning anything else or giving another reward.
Return false to leave the mob untouched for the caller's fallback.
Use `EventActions.owned(mob)` at spawn to exclude temporary creatures from random rolls.

To react to an event, use `WorldEvents` (0.51.0). Without an engine nothing ever runs:

```java
if (WorldEvents.running(level, WorldEvents.BLOOD_MOON)) { ... } // anywhere in this dimension
if (WorldEvents.runningAt(level, WorldEvents.BLOOD_MOON, pos)) { ... } // where its sky shows
WorldEvents.STARTED.register((level, event, center, radius) -> { ... });
WorldEvents.ENDED.register((level, event, center, radius) -> { ... });
```

An event counts from its first phase, the warning included, and while it pauses. `ENDED` comes
however it ended. A restart in the middle tells neither, so ask `running` when you load.

### Last camp

Since 0.80.0, `api.event.LastCamp` connects two optional providers to events on the server thread.

- `lost(player)` returns an optional offer. Show its picture only. On use, call
  `claim(player, offer)` once. The provider checks the offer again and delivers to inventory.
  Slop Graves registers with `provideLosses`. Without a provider the answer is empty and claims fail.
- `look(player)` returns an optional block state and relative bed and chest positions for display.
  The foot direction runs from the pillow to the foot of the bed.
  Zero offsets mean unknown. Slop Vigils registers with `provideLooks`.

## Scenes

From 0.42.0 a mod can play a scene without Slop Bosses. Put it in
`data/<namespace>/slop_scene/<path>.json` and call `Scenes.play(level, id, origin)` on the
server thread. The core ships no scenes or scene command. See the
[file format and examples](../mods/bosses/SCENES.md).

- `api.scene` has the timeline, `SceneSteps.register`, `SceneConditions.register` and
  `SceneTriggers.register`. Use `SceneTriggers.fire` when a trigger happens.
- From 0.51.0, a step such as `{"at":0,"type":"slop_core:sky","sky":"watch:storm","stage":0,"ticks":400}`
  shows a background for up to 400 ticks. The optional `sunrise` flag tells a look
  to fade at dawn. On the client use `client.sky.SceneSkies.offer(id, look)` to supply
  drawing, fog, extra daylight and opacity on the scene clock. Missing looks are skipped.
  The core eases opacity and stage, so a sky never jumps, and keeps its fog out of caves.
  The lowest run UUID wins a tie. Sky breaks draw over the background. On stop
  or departure the remaining scenes take over. No sky is saved separately.
- From 0.61.0 `Scenes.presentEverywhere` shows presentation steps to everybody in the
  dimension, however far away, also to those who join or come back later.
- `client.scene.ClientScenes.present` registers what a player sees or hears. The server
  sends the scene and its clock to clients that can receive them.
- The core reads `slop_bosses:place_entity`, `sound`, `title`, `wait`, `player_near`,
  `entity_gone` and `dragon_fight_ended`, all with the same `slop_bosses:` prefix.
  The IDs and the per-dimension file `slop_bosses_scenes.dat` stay the same for old
  packs and running scenes. Steps supplied by a mod still need that mod.

## Stagger points

A player hit goes through `Stagger.add(victim, damageSource, points)` after damage
lands. Use the original source so the combat engine can recognize a guard and the
direction of the hit. When a force shield breaks, use
`Stagger.fill(victim, damageSource, excess)` once. The bar fills and only the
supplied excess sets the throw. This also works for a boss hit. Recovery
protection still applies. Mob hits keep the existing overload and `StaggerTarget` registry.
`Mobs.provideCombatTiers` supplies ordinary rank (one through four), miniboss status
and holds. With no provider the rank defaults to zero and both checks return false.

## Factions of mobs

From 0.76.0, ask `Factions.of(mob)` in `api.mob` for a side and `Factions.allowsLoot(mob)` after death for extra rewards.
Without [Slop Factions](../mods/factions/README.md) the answers are empty and true. A tier provider can pass a second
predicate to `Mobs.provideTiers` for `Mobs.hasOrdinaryTier`, excluding minibosses and mobs with a given name.

## Occupations of mobs

From 0.55.0 a place or a squad can give a mob an occupation, if [Slop Occupations](../mods/occupations/README.md) is there.

- `Occupations.give(mob, id)` (`api.mob`) gives it with its gear, before or after the mob enters the world. A new mob needs its
  `finalizeSpawn` first. It says whether the mob has it now, which is never the case without that mod.
- `Occupations.of(mob)` asks for it, and `Occupations.CHANGED` tells when a mob got, changed or lost one.
  From 0.78.0, `Occupations.active(mob)` checks whether the current occupation still has a file and is enabled.
- `Mobs.hasTier(mob)` says whether a mod gave it a tier, which `Mobs.provideTiers` tells the core. Nobody has both.
- From 0.74.0, `Occupations.lineup(mob)` asks once about a new mob before its tier roll. A provider can
  reserve the patrol captain, spread the rolls of its followers and supply the mob for a tier or equip the
  original with a trade. `placeShare` gives the fraction of untiered mobs that a place would equip. An empty answer keeps the two independent rolls.
- Whatever hands out gear by chance leaves out what `Gear.isSpecial(stack)` (`api.gear`): named weapons, and what is in the tag
  `slop_core:special` of items or of trim patterns. Put what only your boss gives there.
- `Mobs.earnsLoot(killer, mob)` says whether a kill still earns something special, or the player has farmed too many here. Ask as
  the mob dies.
- `Mobs.spawnReason(mob)` says how a mob came, until it is in the world. A mod that places mobs without the game's way
  of saying so calls `Mobs.spawnedBy(mob, reason)` before adding them.

## Blocks players placed

`api.placed.PlacedBlocks.isPlaced(level, pos)` checks a loaded chunk. It returns false
if the chunk is unloaded. Use `PlacedBlocks.set(chunk, pos, placed)` when moving blocks
in code. A mark stays through changes until the position becomes air. Pistons, falling
blocks and flowing fluids carry it along.

From 0.42.0 the core records placements in every dimension, including worlds without
Slop Bosses. It keeps the old attachments `slop:placed_blocks` and `slop:placed_falling`.
There is no scan each tick. A section with any marks uses 64 longs (512 bytes of bits)
plus array and map overhead. Removing its last mark frees the bitmap. A chunk with no
marks has no record.

### Measuring the record

```sh
./gradlew :core:runGameTest --rerun
grep 'MEASURED placed' core/build/run/gameTestPassed/logs/latest.log
```

`PlacedCostGameTest` compares a floor, one mark per section, a fixed random half and
full sections. It reports bitmap bytes, bytes allocated while setting marks (including
temporary objects), and the change in compressed chunk bytes with the game's default
compression, before region file padding. Times are medians in nanoseconds per batch
after warmup. Divide by the logged count for time per operation.

One run on a busy 16-CPU host (about 77% CPU in use) gave these sizes in bytes
for one chunk. The sparse, half and full cases span 16 sections.

| Workload | Marks | Bitmap | Allocated while setting | Extra compressed bytes |
|---|---:|---:|---:|---:|
| One floor | 256 | 512 | 1,016 | 57 |
| One mark per section | 16 | 8,192 | 9,416 | 160 |
| Half at random | 32,750 | 8,192 | 9,416 | 8,502 |
| Full | 65,536 | 8,192 | 9,416 | 160 |

In the same run, 64 sets, 64 lookups and 64 clears in an already marked section
took **8.6 µs per tick** at the median and **28.3 µs** at the 95th percentile over
100 server ticks after 20 warmup ticks. This times only the record operations.
The game's work to place blocks, update neighbors and save chunks is outside the timer.

For time per tick on a running server, use `/slop perf start`, build and break blocks,
then use `/slop perf report` and `/slop perf stop`. The `placed blocks` row for
`slop_core` in the [report](../docs/performance.md) covers setting and clearing marks.

## Life in a biome

`api.biome.BiomeLife` (0.37.0) answers two questions on the server thread. A biome mod can
call `BiomeLife.provide` with a `Provider` during startup. It receives the actual biome and an
entity id. The default when no mod answers, or the provider fails, is neutral.

- `BiomeLife.eliteFactor(level, pos, mobId)` gives a nonnegative multiplier, usually 1. Mob Affixes
  applies it to the chance of any tier before checking unlocks.
- `BiomeLife.prefers(level, pos, bossId)` says whether to favor a possible arrival site. A false
  answer still leaves the site available.

## Places in a biome

Since 0.43.0 a biome mod can register a provider at startup with `BiomePlaces.provide`
in `api.biome`. Structure and locate workers call `BiomePlaces.rules(biome, floorY)`
with the generator's biome and a block height. Read only immutable data attached to the
biome. Loading chunks here can stall generation.

`Rules` supplies a chance from 0 to 1, two maps keyed by full ids with weights from 0 to
100, and an optional stable top block. A nonempty `kinds` map lists eligible places.
`styles` multiplies their own style weights. A missing or failing provider returns
`Rules.NONE`, with chance 1, empty maps and no block.
[Slop POI](../mods/poi/README.md#biome-preferences) uses the same answers for planning and searches.

## A lighter hit

Boss renderers use `BossFlash.overlay` on the client for a lighter red flash on a hit. It selects one
spare pixel in the game's overlay texture. Ordinary mobs use the original red.

## Boss slots

A generated place (Slop POI) can keep room for a boss and name it by ID. The mod with that boss
registers a provider while the game starts, and neither mod depends on the other:

```java
BossSlots.register(
        ResourceLocation.fromNamespaceAndPath("slop_bosses", "morwenna"),
        slot -> {
            if (!Gates.check(slot.level().getServer(), gate).open()) {
                return BossSlots.Answer.NOT_NOW;
            }
            // spawn at slot.pos(), facing slot.facing(), and make it persistent
            return BossSlots.Answer.FILLED;
        });
```

The provider is asked on the server thread when a player is near. `FILLED` means never again;
`NOT_NOW` means later; `DECLINED` means never. A provider that throws is logged once per slot and
asked again with growing pauses. Gates and telling players a hint are the provider's part.

## Jobs: heavy work beside the server thread

A job has three steps: **copy** what is needed on the server thread, **calculate** on one of the
core's own threads without touching the world, and **apply** the result on the server thread.

```java
Jobs.job(MOD_ID, "paths")
        .key(mob.getUUID())                   // a newer job with this key replaces the older
        .wanted(Wanted.alive(mob))            // also loaded(level, chunk) and online(player)
        .copy(() -> new Around(...))          // a record that implements Snapshot
        .calculate((around, cancel) -> ...)
        .apply(result -> ...)
        .submit(server);                      // false if it wasn't taken
```

- A result that is no longer wanted is dropped, and so is everything when the server stops, which
  doesn't wait for the threads.
- Results of one mod and name are applied in the order the jobs were submitted. In which tick
  depends on the machine.
- One or two threads at low priority, and at most 256 waiting jobs, 64 of one mod. Mods take turns.
- An error is logged with the mod and the job's name and ends only that job.
- `/slop perf report` shows each job's numbers waiting, running, done, dropped, refused and failed,
  and its time as the part `job: <name>`.
- In a development environment a level, chunk or entity in the snapshot or among the lambda's
  captured values is refused. `Jobs` says what that check can't see.

Work that must stay on the server thread, such as changing blocks, is not for jobs.

### Finding a structure

The game's own search for structures stops the server, for minutes in the worst case.
`StructureSearch` runs as short jobs beside it, and gives the nearest one:

```java
StructureSearch.near(level, pos, 2000)        // blocks, not counting the height
        .only(structure -> structure.is(MY_TAG))
        .except(visited)                      // chunks in which structures begin
        .start(MOD_ID, player.getUUID(), Wanted.online(player),
                found -> ..., () -> ...);     // the nearest or nothing, or it broke off
```

It reads what saved chunks have, and asks the world generator about the others without making any.
A place counts from the chunk it begins in. In land that was saved before a structure was added, it
isn't found, as it isn't there.

## Unique items

Since 0.75.0, [unique recipes](../docs/uniques.md) can name bosses, events,
occupations, chest tables and villager professions. Use `api.unique.Uniques`
for a gear mod's own recipes. Weapons enables the shared durable item recipe at
`data/<namespace>/slop_weapons/unique/<path>.json`. A source can set
`exclusive` to a shared resource ID to keep two prizes out of the same bag.
No unique is bundled with Core.

## Loot bags

A bag that belongs to one player and is opened with a right-click. One call hands it over:

```java
var moon = ResourceLocation.parse("slop_events:blood_moon");
LootBags.victory(server, playerUuid, moon, moon);
```

It goes into the inventory, or to the feet if that is full, for that player alone. Whoever is dead or
not there gets it once they are back; until then it is saved with the world. `false` means that no data
pack has this kind, and `LootBags.exists` asks for that.

A kind is a file, `data/<namespace>/slop_loot_bag/<path>.json`:

```json
{
  "loot_table": "slop_events:bags/blood_moon",
  "name": { "translate": "item.slop_events.loot_bag.blood_moon", "fallback": "Blood Moon Spoils" },
  "color": "#C8323C",
  "gear": { "chance": 0.6, "score": [170, 265] }
}
```

- For a successful event use `LootBags.victory(server, playerUuid, bagId, eventId)`.
  The bag remembers which event earned it, even while waiting for a player.
  Use `LootBags.give(server, playerUuid, bagId)` for a boss bag.
- The content is drawn from `loot_table` when the bag is opened, with the opener's luck. Bags of one kind
  from the same event stack and can be given away. Use the table type `minecraft:gift`.
- The look is the model `assets/<namespace>/models/item/loot_bag/<path>.json`, or that of another ID in
  `look`. Without a model it is a plain sack. `core/art/bags.mjs` draws ours.
- `gear` sends a `LootRequest` this often, next to the loot table, for gear as good as a boss gives. Unlike `slop_weapons:weapon` in the
  table it needs no mod to be there; without one it gives nothing.
- The bag is a trial key with data on it and not an item of its own, as players without the mods could
  not join a server with one. They see a key with the bag's name, and can open it all the same.

## Looks that move

No flame, ember or smoke on an item, a block or armor stands still. What moves is data, in
`assets/<namespace>/moving/<model>.json`, beside the model in `models/<model>.json`. A broken file is
logged and leaves the model as it was.

**An item** has a picture of what stands still and one or two loops:

```json
{
  "still": "slop_armor:item/gem_old_grudge",
  "loops": [{ "frames": "slop_armor:item/gem_old_grudge_moving", "millis": 180 }]
}
```

- `frames` is a texture as wide as `still`, with the frames one under another, any size up to 64 pixels.
  Two loops of different length repeat only after a long while.
- **Glow**: a pixel with an alpha from 128 to 254 is as bright at night as by day. Ours use 250.
- **Thickness**: `<texture>_depth.png` beside a texture, if there is one. Its gray divided by 32 is how many
  pixels thick the item is there, from 1 to 7. In pictures smaller than 32 pixels it counts in 32nds of the
  item. Without the file a pixel is 2 thick, like the game's own items.
- All layers are laid into one picture before it becomes a model, and **the thickest pixel counts**, of the
  same thickness the last loop. So draw a fire thinner than the basket that holds it. Two models one in
  the other would flicker.

**A block** is built into the world, so its flames move by the game's own `.mcmeta` files. The file here only
says which faces shine in the dark: `{ "shines": ["slop_armor:block/armor_workbench_flame"] }`. They may have
holes. An item with the block's model needs a file of its own.

`core/art/moving.mjs` draws embers that breathe (`embers`) and small flames (`flame`), and stops if an ember
would blink. `bags.mjs` shows how it is used.

In Java, for looks that are put together in the game (`core.client.look`):

```java
var picture = new MovingPicture(basket, List.of(new Loop(first, 70), new Loop(second, 90)));
Skin skin = Skin.tinted(whiteSprite);                 // the item's color provider returns the tint index
var quads = new MovingQuads(picture, skin, List.of(skin, skin));
// in BakedModel.getQuads, for the side null:
return quads.at(LookClock.millis());
```

- `LookClock` is the time for everything that moves by itself. It is the game's, so it stands still while the
  game is paused, and runs at half speed with the game's setting "Hide Lightning Flashes".
- `Breath` is how coal glows, for tints: in quickly, out slowly, and no two breaths alike.
- `PixelMesh` makes the model of a picture. `MovingQuads` makes what stands still once and each moment when it is
  first seen, and forgets the moments after 20 seconds without anybody looking.

## Effects

```java
Effects.draw(level, particle, new Shape.Arc(center, radius, 0, Math.PI * 2, 48)); // decoration
Effects.warn(level, particle, new Shape.Line(from, to, 0.5));                     // warns of an attack
```

The shapes are `Dot`, `Fling`, `Cloud`, `Line` and `Arc`. Everything drawn in a tick goes to each
player as one message at its end, and their game draws the dots. Players see what is within 32
blocks, and warnings within 64.

A player whose game lacks the core gets at most `vanilla_effect_packets` particle packets a tick
(16, in the settings file and screen). Decoration is left out first. Warnings are thinned evenly
along their whole shape and are never left out, even if that takes more packets than the setting.

## Effects from files

For an event the client already knows about, call
`Fx.play(world, id, point, yaw, once, strength, surface, values)` on the client thread.
Use the reported block state or null for `surface` and a map of initial float
values for the file's curves. This overload sends no packet.
A missing file, zero strength or a full set of 64 local slots returns null.
A one-shot follows the file's life. With indefinite hold it releases one tick
after the entrance. For an attachment pass false, update the returned handle
with `move(point, yaw)` and call `stop()` when done. Local pictures share the
usual detail and range limits even if a file is marked as a warning.

A resource pack can hang an effect made of rings and fire on a bone, a mob or a place.
A resource pack can hang an effect made of rings, fire and bursts on a bone, a mob or a place.
Try `/slop effect play slop_core:burst at ~ ~ ~` on stone or wood in third person.
The example mixes two sizes of chips and dust. Bursts share the ground effects call below.
Yaw turns the throw and the file sets its tilt. Use `ground` to start at the sampled floor.
Since 0.83.0, set `depth` on a filled ring and its fire fan to give the body thickness and keep fire around its outline.
`Fx.attach(mob, id)` and `Fx.play(level, id, place, yaw, ticks)` in `api.fx` give a handle to set
its strength and values and to end it softly or at once. The root of a plume follows a moving
bone. Its tip follows late and swings a little past the stopping point. Since 0.90.0, `slop_core:fire`
leaves heat behind wherever a point or a line has been. Its sparks and smoke can linger while
fresh fire rises from the stopped source. A pack sets the colors from hot to cold and the width of a square pixel in blocks.
The client draws the effect and it never hurts. See [docs/effects.md](../docs/effects.md) for the format, budget
and how to add a kind of layer. Try one with `/slop effect play <id> on <entity>`.

For [ground effects](../docs/effects.md#ground-effects), use `Fx.play(level, id, place, yaw, ticks, strength, surface)`
with a block state at the contact. A `disc`, travelling `ring` or `mark` follows the floor and
clips at edges. Draw a new mark with strokes and points in the file. The floor itself stays intact.

Since 0.86.0, operators can [measure fire](../docs/effects.md#measuring-fire-on-your-machine)
with `/slop effect stress`. The scenes play only on that client, at all three levels of Particles,
with an empty scene for each. In 0.90.0 the run takes about six minutes and includes free fire
on 1, 8 and 64 moving holders, then free fire and plumes together. It lifts the window’s frame limit and VSync for the run and
reapplies your options when it ends. The result appears in chat and in `effects-<time>.csv` in the game
folder. Use `/slop effect stress stop` to quit early.

## The world's memory

Mods send **signals** about what happened. Data files say which signal is remembered as which
**fact**. A fact has a count, and the game time in ticks of the first and the last time. One that
nobody recorded has a count of 0: asking for it never fails.

Each fact exists for the whole world, which is what progress goes by, and each player has a record
of their own with what they took part in. Both are saved with the world, on the overworld, so they
are the same in every dimension. Facts stay when the mod that made them is removed.

### Sending a signal

On the server thread:

```java
Signals.send(
        server,
        new Signal(
                ResourceLocation.fromNamespaceAndPath("slop_events", "event_ended"),
                Map.of("event", "slop_events:blood_moon", "outcome", "survived"),
                players)); // who took part, online or not
```

Then add a file that says what to remember, here
`data/slop_events/slop_fact/survived.json`:

```json
{
  "signal": "slop_events:event_ended",
  "where": { "outcome": "survived" },
  "facts": ["slop_events:survived/{event.path}"]
}
```

| Field | Meaning |
|---|---|
| `signal` | Which signal |
| `where` | Values it must have. Left out, every one matches |
| `facts` | The facts to record. `{name}` is the signal's value of that name; `{name.namespace}` and `{name.path}` are the two halves of an ID |
| `to` | `both` (the default), `world` or `players` |

A signal records each fact once, however many files name it. A data pack replaces a file by having
one at the same path; `"facts": []` switches it off. A broken file is named in the log and left out.

A mod may also record facts from code:

```java
Facts.world(server).record(id);          // once more
Facts.player(server, uuid).set(id, 3);   // or clear(id)
Fact fact = Facts.world(server).get(id); // happened(), count(), first(), last()
```

`Signals.SENT` tells listeners about every signal, after its facts are recorded.

### What is sent now

`slop_core:boss_died`, with the values `source` and `boss` (the entity type):

| Sent by | `source` | Facts |
|---|---|---|
| The core, for the Ender Dragon. Also `first`: `true` or `false` | `minecraft` | `minecraft:slain/ender_dragon` |
| Slop Bosses | `slop_bosses` | `slop_bosses:slain/<boss>` |
| Mob Affixes, for minibosses. Also `rank`: `netherite` or `nether_star`, and for a titled one `titled`: `true` and `title` | `slop_mob_affixes` | `slop_mob_affixes:slain/<namespace>/<mob>`, `.../<mob>/<rank>`, and `slop_mob_affixes:slain_title/<title>` |

Everyone in a boss's fight takes part, also those who are dead or gone when it falls, and so does
whoever landed the last hit. A boss or miniboss that dies with no player in its fight counts for
nobody. For the dragon it is everyone who hurt it and everyone at the island when it dies.

If a world's dragon was slain before the core kept count, the world gets the fact when the server
starts. Nobody's own record does, as the game doesn't say who fought.

### Commands for facts

For operators:

| Command | What it does |
|---|---|
| `/slop facts list` | The world's facts |
| `/slop facts set <fact> [count]` | Sets how often it happened, 1 if not given |
| `/slop facts clear <fact>` | Forgets it |
| `/slop facts player <players> list\|set\|clear ...` | The same for players' own records, also of those who are offline |

The dragon's fact comes back at the next start if the game still knows the dragon was slain.

## Gates

A gate keeps something closed until its conditions hold. It is a data file,
`data/<namespace>/slop_gate/<path>.json`:

```json
{
  "opens_when": {
    "at_least": 3,
    "of": [
      { "fact": "slop_mob_affixes:slain_title/gravelord" },
      { "fact": "slop_mob_affixes:slain_title/hexmother" },
      { "fact": "slop_mob_affixes:slain_title/void_herald" },
      { "fact": "slop_mob_affixes:slain_title/silk_tyrant" }
    ]
  },
  "hint": "Three of the dark's own still stand"
}
```

The `hint` is what a player sees above the hotbar when they try too early. It is a text component,
so it can be translated and coloured. The core has no gate of its own; Slop Bosses comes with
[those for its bosses](../mods/bosses/README.md#the-order-of-our-world).

Code asks one question, on the server thread. It only looks facts up, so it can be asked for every
spawn attempt:

```java
Gates.Answer answer = Gates.check(server, gateId, playerUuid); // the player is optional
if (!answer.open()) {
    Gates.tell(player, answer);
}
```

Whatever brings an entity into the world asks `Gates.spawnGate(type)`, which is
`<namespace>:spawn/<path>`, so a gate for Slop Bosses' Morwenna is
`data/slop_bosses/slop_gate/spawn/morwenna.json`.

### Conditions

| Condition | Holds if |
|---|---|
| `{ "fact": "a:b" }` | It happened. With `"at_least": 3`, three times. With `"whose": "player"`, it is in the record of the player who is trying, not the world's |
| `{ "all": [ ... ] }` | Every one holds |
| `{ "any": [ ... ] }` | One of them holds |
| `{ "not": { ... } }` | It doesn't |
| `{ "at_least": 2, "of": [ ... ] }` | That many of them hold |

Code can use them in its own data files: `Condition.CODEC`, then `test(server, player)`.

### What is never closed

- A gate nobody defined is open.
- A broken gate file leaves its gate **open**, is named in the log and in `/slop gates list`. A
  mistake would otherwise lock a world, with nothing in the game to show why. A field that isn't
  known counts as broken, so that a typo doesn't go unnoticed.
- A condition that waits for a missing mod is left out: `all` and `any` go by the others, and
  `"at_least": 3` is met with all that are left, if they are fewer than three. A gate with nothing
  left is open. Our own mods are recognised by the fact's namespace (`slop_...`). For another mod's
  facts, say so: `{ "fact": "other:thing", "needs": "other" }`. What has already happened stays
  true without the mod.

A data pack must not ask for something that can no longer happen for another reason, such as a
miniboss that the config has switched off. `/slop gates open` helps then. A mod can say what its
config has switched off with `Gates.neverHappens(fact -> ...)`: a gate that can't open for that
reason is named in one warning when the server starts.

`"gates": false` in `config/slop_core.json` switches every gate off, also one held closed by command:
all are open and nobody sees a hint. Facts are still recorded. `/slop reload` applies it.

### Commands for gates

| Command | What it does |
|---|---|
| `/slop gates list` | Every gate, whether it is open, and the broken files |
| `/slop gates open <gate>` | Holds it open, whatever its conditions say |
| `/slop gates close <gate>` | Holds it closed |
| `/slop gates reset <gate>` | Lets its conditions decide again |
| `/slop gates show <gate> [players]` | Shows them the hint as they would see it now |

## Gear

What weapons, armor and jewelry share: rarities, rolled effects, gems in slots, rolling and
re-rolling, their loot function and tooltip lines, and [benches](#benches). The core does nothing with any of it until a mod
registers a kind of gear or a pack supplies a [unique item](#unique-items).

### Adding a kind of gear

1. Register your own synced data pack registries of effects and gems, with
   `Loaded.codec(EffectData.CODEC)` and `Loaded.codec(GemData.CODEC)` (rarities the same way with
   `Rarity`), and your own item components for what was rolled.
2. Implement `GearMod` and pass it to `Gear.register(id, mod)` while the mod starts:

   | Method | What it tells the core |
   |---|---|
   | `effects()`, `gems()` | Your registries |
   | `worn(player)` | The `GearPiece`s the player holds or wears: slot, effects, gems, gem slots |
   | `gemOf(stack)` | The gem an item is, if it is one of your gem items |
   | `weaponGemLimit()` | Only for weapons: the most gems at work, from your config |
   | `nameColor(stack)` | The color of the name, such as the rarity's |
   | `reroll()` | What a new roll at the anvil does |

3. Ship `data/slop_weapons/damage_type/effect.json`, the same file in every gear mod. If you use
   them, also the entity tags `slop_weapons:bloodless` and `slop_weapons:bosses`.
4. Roll with `GearRolls` and keep the `RolledEffect`s. For chests, register a loot function with
   `GearLoot.register` and answer the core's `LootRequests`.
5. Add the lines to your tooltips with `GearTooltip`. For your own lines, use
   `TooltipLines.title(lines, Kind.ABILITY, title)` followed by
   `TooltipLines.detail(lines, Kind.ABILITY, description)` in the same callback.
   Kind is `TooltipLines.Kind`. Use `Kind.FLAVOR` for a story that comes from gear data.
   Since Core 0.84.0, a renderer can register through the client entrypoint `slop_core:gear_tooltips`
   (a `Runnable`). Call `TooltipLines.groupWith` there to take over grouping and wrapping.
   Without a renderer, Core wraps long lines and shows every detail.

For items that are vanilla's or another mod's, there is more:

- Everything found has a `GearSource`: a chest, fishing, a trade, a mob, a strong mob, a boss, or
  crafted. It decides how often something rolls, and a mod may let it decide how good a find is
  (`Range` helps with that). A `LootRequest` and the loot functions (`"source"`, else a killed mob or a
  chest) carry it too. Strong mobs are the entity tag `slop_core:strong_mobs` and whatever a mod
  names with `GearSource.strongMobs`, but never what a boss has called (`Called`).
- `GearMod.draw()` gives a `GearDraw`, which the core asks once for every item that comes out of a
  chest, a fishing rod, a trade, a crafting grid or a mob. `GearChances` is a set of settings for it.
- `StoredRoll` keeps the roll in the item's custom data and `GearMod.hasRoll` protects it: a grid
  repair or the grindstone then refuses to lose it.
- Since Slop Core 0.73.0, `Gear.registerUpgrades` gives a mod a type of recipe for the smithing table that changes the metal of a piece, by `GearMod.material` and
  `withMaterial`, and [nothing else](../docs/metals.md#upgrades-three-lines).
- `GearMod.score` says how good a piece is, for [loot](#the-gear-score). `GearCommands` has what the
  commands for it share.
- `LootRequests.addTo` adds items to what other mods ask for, such as a boss's reward.
- `SyncedSettings` (`api.config`) sends the settings that tooltips need to players.
- A held item model can implement `BladeModel` (`api.combat`). Its optional outline gives the grip
  from the center of the picture, the length from there to the tip, and points along the back of
  the blade, all in widths of the picture. Slop Combat uses them to rest the blade on the ground.
  Its optional `edge()` gives two points on the striking side in the same units, the blade's material
  family and its drawing's form (1 through 5).
  `BladeModel.Edge.of` reads a square picture with its tip at the upper right. Give it the grip in
  pixels from the top left and a test for a filled pixel, in row order.
- `GearMod.identity` tells the IDs of a piece's rarity and name and whether it was crafted, also for
  gear rolled on another mod's item. `Gear.identity(stack)` asks all gear mods and returns
  `GearMod.Identity.PLAIN` if none knows the piece. Slop Combat chooses trails by it.
- `MobRecoil.of(mob, partialTick)` on the client gives the current response to a hit, or null.
  Add `turn(boneName)` when present for this draw only. The angles are in radians for GeckoLib.
- `Limbs.bend(limb, joint, angle)` on the client bends an elbow or knee of a model shaped like a player, and `Limbs.follow`
  goes where the bend takes a hand. Without Slop Combat nothing bends, so a pose has to look right with straight limbs too.
  Put a shared model back with an angle of 0 after each mob.
- A boss renderer can call `BossTrails.draw` on the client with a style ID, move age and contact
  time in ticks, a function returning the world positions of the edge at a fractional tick and
  the buffers. Slop Combat draws it when present. Without a renderer the call does nothing.
- `ArmorWeight.provide` (`api.combat`) tells the combat engine what a player's armor changes about
  rolls, stamina, blocks and knockback. Without the engine nobody asks.
- `WeaponGuard.provide` (`api.combat`) does the same for what a single weapon changes about blocks.
  `WeaponGuard.block` asks the engine what a block then stops and costs, for a tooltip.
- `Held.is(player)` (`api.combat`) says that a player doesn't move their own body, as in a
  possession. Don't set off an effect of moving then. `Held.when` adds a rule; Slop Combat then lets
  them neither swing, block nor roll.
- `MoveDriver.start(mob, id, speed, doer)` (`api.combat`) lets a boss or a creature do a move of the
  combat engine. The engine times it and says whom its blades met; the damage is yours. It is false
  without the engine: then do your own attack.
- `MoveView.of(entity)` (`api.combat`) is that move in a player's game: when its blows and its throw come,
  and where a blade is and was, for a thrown weapon and its trail.
- `HitShare.of(attacker)` (`api.combat`) says how much the hit being done counts, where a whole swing is
  1. Scale by it what a hit sets off, or weapons with many small blows get stronger.
  Effects do so already: one that counts hits, or rests afterwards, waits for a whole swing's worth, a chance
  shrinks, and everything else acts each time with `EffectContext.share()`. An action of yours multiplies by
  that whatever adds up: damage, healing, seconds. `EffectContext.damage()` has it in already.
- `OneBlow.now()` (`api.combat`) is the same for all hits of one blow, which may meet its victims over
  several ticks, and null if the engine doesn't say.
- `CombatSignals.INTERRUPTED`: a heavy blow broke off what an ordinary creature was doing. The engine stops
  its goals; stop there whatever else your creature began. It never comes for a boss.
- `HitPauses` (`api.combat`) is for bosses: pass every hit on one through `hurt`, and each player has
  the half second after a hit for themselves. For one player alone nothing changes.

`GearGameTest` and `TestGear` in the core's tests are a small mod of this kind.

- `EnemyHitboxes.register` identifies extra enemy hitboxes for swings and the camera.
  Register a part-to-body function with `EnemyHitboxes.registerOwner` to count multiple
  hitboxes together. Return null for unrelated entities. `EnemyHitboxes.owner` defaults
  to the entity itself and recognizes dragon parts. Attack the original part so its
  protection and forwarding still apply.
  Use `EnemyHitboxes.preventLockWhen` for times when the client can see a part but it cannot
  take damage. `canLock` checks those rules independently of hit detection.
- `Downed.is(player)` (`api.combat`) says that a player lies on the ground, bleeding out, as Slop
  Downed brings them. They are `Held` too, so whoever asks for that needs nothing more. It works on
  the server and in players' games. Whoever chooses one of several players passes them through
  `Downed.standingFirst`: those who are down are left out as long as somebody stands.
- `BossFights.includes(player)` and `BossFights.reaches(level, place)` (`api.combat`) say whether somebody is in a
  boss's fight, and whether one goes on around a place. The core tells of the dragon and the wither. If your mod has
  bosses, tell of their fights with `BossFights.from`.
- `InCombat.within(player, ticks)` (`api.combat`) says whether a player struck or was struck that lately.
- `BodyMoves.when(id, rank, rule)` (`api.body`) says what a player's whole body does, such as
  crawling hurt, for a mod that draws it. Slop Combat does. If several rules have an answer, the
  highest rank wins, and among equal ones the ID that comes first in the alphabet. Only for looks,
  and only in players' games.
  `Downed.neverInsteadOf` keeps a death a death, and `Downed.when` is for a mod that brings players down.
- `WithoutSwing.is(source)` (`api.combat`) says that no swing dealt this damage. A combat engine makes swings
  stronger, so a boss that is tougher against them leaves the rest alone: arrows, tridents, fireballs and
  every other projectile. For damage of your own, such as a spell's, add its damage type to the tag
  `slop_core:without_swing`: `data/slop_core/tags/damage_type/without_swing.json` with
  `{ "values": ["mymod:spell"] }`.
- `Called.is(entity)` (`api.combat`) says that a monster is only part of a boss's fight: called into it, or
  standing at the boss's side. Leave it out when you hand something out for monsters or make them
  stronger. A mod puts its own into the tag `slop_core:called` of entity types.

### The gear score

One number says how good a piece is as a whole, so that loot can ask for a range of it. Players never
see it, not even in advanced tooltips: they learn from the numbers of many finds what a good one looks
like. All of it is in `GearScore` (`api.gear.score`), so every kind of gear stands on one scale:

```
score = 100 x strength x reach^0.5 x durability^0.1 x block^0.1 x (1 + 0.015 x armor it gives)
        + 3 for each effect + 4 for each gem
```

Strength is what the piece does against a crafted one of iron: damage and speed, or how well armor
protects, with what the material takes from it. Enchantments and the rarity itself don't count.

| Piece | Score |
|---|---|
| Crafted copper, iron, diamond, netherite | 92, 100, 117, 133 |
| Diamond sword from a wither skeleton, with two effects | about 149 |
| The best netherite sword a chest can hold, without effects | about 165 |
| The best netherite sword of a boss, with three effects and two gems | about 258 |

| Asked for by | Score |
|---|---|
| Chests, fishing, trades and mobs that say nothing | 85 to 165 |
| Strong mobs that say nothing | 100 to 190 |
| Bosses that say nothing | 145 to 265 |
| Iron and Diamond mobs of Mob Affixes | 85 to 130, 115 to 165 |
| Netherite and Nether Star bosses | 145 to 210, 170 to 265 |

They overlap on purpose. A file gives a range as `"score": [170, 265]`. A roller picks what can have such
a score with what its source rolls, and the closest if nothing can.

- `GearMod.score(stack, registries)` answers for a mod's own pieces, and `Gear.score` asks all mods.
- Slop Weapons answers for other mods' weapons by their damage and speed. What shoots and has neither, such
  as a bow, counts as iron, as that is about what it does in a second.
- `/slopweapons score` and `/sloparmor score` tell operators the score of the piece in their hand.
- `"tiers": [4, 5]` in older loot tables and bags is still read, as the scores those steps gave.

### What gear is worth

`GearWorth` (`api.gear.score`) judges any weapon or armor on this scale, also vanilla's and other mods', without
any mod of ours that has gear: the mod's own answer if `Gear.score` has one, else the item's damage or armor.

- `GearWorth.of(stack, registries)` is one piece without its enchantments. With `GearWorth.Enchantments` as a
  third value they add the points it names.
- `GearWorth.set(items, registries)` is the best set that a list of items makes: 40% the best weapon, 60% the best
  piece for each armor slot. An empty slot counts 40. The longer form takes weapons and armor apart, with `Rules`
  of your own.
- `GearWorth.diamondSet(registries)` is vanilla's diamond set by the same rules, the mark for "as good as
  diamond". It is a little below 117, as a diamond sword is.

### Finds and mobs that follow the players

`Fortune` (`api.fortune`) lets one mod decide how good finds are and how strong mobs, such as
[Slop Fortune](../mods/fortune/README.md). Without one, everything is as it is by itself.

- `Fortune.provide(provider)` is for that mod. For a chest and its like (tables of the kinds `chest`, `vault` and
  `archaeology`) it is asked once, with the place, the opener and the table, and then about each item. A loot
  function of a gear mod gets the score from it too, within what the file asks for.
- Whoever has tiers of mobs asks `Fortune.tiers(level, mob)` as a mob appears and multiplies its chances with the
  answer, by the tier's name. It is empty if nobody knows how the mob came. `Fortune.provideDice` lets commands
  try the dice.
- `Gear.roll` gives an item its roll for sure, where `Gear.draw` goes by the chances. A `GearDraw` implements `roll`
  for that.
- `SharedPlace.at(level, pos)` is the place around a spot whose visitors belong together, however large. It is a
  structure of the tag `slop_core:shared_place`. A mod adds its own with a file and needs neither the core nor
  anything else.

### Slots

An effect or gem file says in `slots` where it can be: `weapon`, `head`, `chest`, `legs`, `feet`,
`ring`, `necklace`, `trinket`. Without it, it is for weapons. Elsewhere it sleeps. An ID is looked
up across the registries of all gear mods, so one gem file serves every piece it names, and a gem
needs only one gem item.

Since 0.88.0, `Gear.activeGem(player, stack, id)` checks whether a gem on that exact equipped stack is awake, including slot limits and duplicate rules.

From 0.77.0, `weapon` in gem files means melee. Add `ranged` for bows and `magic` for casting items. For example,
`"slots": ["weapon", "ranged"]` fits a sword or bow. Override `GearPiece.gemSlot()` to select the
same kind as the bench. The regular `slot()` still decides effects and the shared weapon gem limit.

### Several pieces

All pieces act at once. The same effect on several pieces acts once: the strongest counts in full,
every other one half, up to the effect's `maximum`. The same gem works once. Gems on weapons are
limited by `active_gems` in `config/slop_weapons.json`, those on worn gear by `armor_gems` (2) in
`config/slop_core.json`.

### What a gem hears

`GemBehavior` is asked while its gem is at work: `attacked` (every attack, also a miss or a shot),
`hit`, `damaged`, `friendDamaged` (a friend is about to lose health) and `skill`. Overriding `skill` on a weapon gem gives it a numbered ability while awake in the main hand.
A gem with `sneakSkill` requires sneaking. Armor keeps its own key for worn gems. Friends are
in one team, or both in none and haven't hurt each other for a minute.

### Free effects

An effect file without `price` and `share` is a **free** effect: a passive or a spell that comes with
something else, such as an armor trim. It is never rolled and costs nothing. Whoever reports it in a
`GearPiece` also says how strong it is, in `GearEffect.strength`.

**Of a free effect only the strongest counts.** On several pieces, or on two weapons, it doesn't add
up as rolled effects do. Two that should add up need two IDs. Its `cooldown` belongs to the player and
not to the piece, as with every effect: putting on another piece doesn't end it.

`price` and `share` are left out together. One without the other is a mistake, which the log names.

### Actions around the player

`slop_armor:around` (`radius`, `actions`) runs its actions on every enemy near the player, and
`slop_armor:shove` (`amount`) throws a target away from them. They came from Slop Armor and keep their
names. In code, `Foes.near` finds the same enemies. For data of your own that holds parts of effects,
use `Triggers.codec()`, `Conditions.codec()` and `Actions.codec()`.

### Moving a player

Whoever throws a player into the air or takes them through a wall asks first:

```java
if (MayMove.ask(new MayMove.Request(player, MY_ID, Optional.of(target)))) { ... }
```

If the answer is no, the player reads why, at most once a second. A mod that has a reason to say no
registers a rule while it starts:

```java
MayMove.rule(MY_ID, request -> inMyArena(request.player()) ? Optional.of(WHY) : Optional.empty());
```

`by` says what wants to move them and `to` where to, if that is known, so a rule can allow some and
refuse others. A rule that fails counts as a no. Whoever is `Held` is never moved. Walking, rolling,
ender pearls and chorus fruit don't ask. With Slop Bosses, nobody in the fight of a boss may be moved.

For mobs it is `Immovable.is(mob)`: bosses and whatever belongs to a boss's fight are never thrown, pulled or
held. Name your own in the tag `slop_core:immovable` of entity types. `Effects.hold` asks by itself and slows
them instead.

### One jump, one use

Several things may want to make more of a jump: a leap, a step through a rift. They don't listen for
jumps themselves but register here while their mod starts:

```java
Jumps.use(MY_ID, 100, player -> ready(player) ? () -> leap(player) : null);
```

For every jump from the ground they are asked in the order of the number, lower ones first, and the first
that answers with something has the jump. The others don't hear of it and spend nothing. What a player has
to prepare goes first: Slop Armor's Flow has 0, and what any jump while sneaking sets off should have 100.
Whoever isn't worn, rests, or is refused by `MayMove` answers `null` and leaves the jump to the next.

The answer runs at the end of the tick. Before that the game still checks the player's movement and would
put them back.

### The blow after a roll

Several things may want to carry a player to their target when they strike right after a roll. They share
one place, too, and offer how many blocks:

```java
RollStrikes.offer(MY_ID, (player, heavy) -> wears(player) && rested(player) ? 5 : 0);
```

With the first swing within a second after a roll, all are asked, and the player goes once, as far as the best
offer reaches. Only that one hears `taken`, where it begins its rest; the others spend nothing. The target is
whoever the player looks at and may harm, or a hitbox known to `EnemyHitboxes`. The player's own game does the
running, so walls stop it. It doesn't ask `MayMove`, as it goes no further than rolls do and protects from nothing.

A combat engine has to tell of `CombatSignals.ROLL`, `ROLL_END` and `SWING` for that. `ROLL_END` comes once for
each roll, also for one that death broke off.

Since 0.96.0 an engine that moves the player itself can call
`RollMotion.route(player, handler)` just after firing `ROLL`. The handler gets the distance
to travel after Core has picked the best offer, checked the target and left the usual gap.
Return `TAKEN` to move the player yourself and pay that offer once, `DECLINED` to skip
both movement and payment, or `DEFAULT` for the usual dash. Without a handler Core uses
`DEFAULT`. The first swing consumes the opportunity even if nothing is in reach.

### Benches

At a bench players change their gear: a new blade, another gem. The core has the slots, the screen,
the rules for gems and all the checks, but no block of its own. Every bench shows what every mod can
do with the item in it, so with Slop Weapons and Slop Armor installed, either bench takes both.

A mod registers **tabs**, each one thing that can be changed, and, if it wants, a bench:

```java
Benches.register(id("lining"), new LiningTab());          // implements BenchTab

public static final MenuType<BenchMenu> MENU = Benches.menu();                // register it
public static final Block BLOCK = new BenchBlock(properties, shape, () -> MENU, title); // and this
BenchScreen.register(MENU, id("textures/gui/bench.png"));  // in the player's game
```

- For gems extend `GemTab`: say which gems the item has, how many slots, and how they are written.
  From 0.78.0, `Benches.fillGems` uses the same tabs for loot. Pass a chance from 0 to 1 per empty slot
  and a score limit. It picks fitting gems by loot weight without repeats and returns the resulting stack.
- A tab lists its rows and answers `offer(view, row)`: a changed copy of the item with what it takes
  from the material slot and the part slot, and what breaks; or the reason why not. The screen asks
  for its preview and the server when the button is pressed, so both get the same answer. Go by
  `view.client()` to choose between your own settings and those the server sent.
- `changes()` names every item component and every key in the custom data that an offer may change.
  A tab that turns one item into another, such as a hammer into a mace, says so in `makes(item,
  other)`; everything stored on the item still has to come along (`ItemStack.transmuteCopy`).
  An offer that changes more, makes any other item, costs more than there is or fails is refused, and
  the log names the tab once.
- The player's game sends only the tab, the row and what it showed as breaking. The server works the
  offer out again from what lies in the slots, and does nothing if something else would break.
- Each player has slots of their own. Everything goes back into the inventory, or to the ground if
  it is full, when the screen closes, the bench is gone, the player leaves or the server stops.
  Whoever dies drops it.

What an item keeps (each of these is a test, for weapons and for armor):

| | New blade or handle | New gem in a weapon | New gem in armor | New lining |
|---|---|---|---|---|
| Strength, rarity, effects | stays | stays | stays | stays |
| Blade, handle | the chosen one is new, the old one breaks | stays | | |
| Kind of weapon | follows blade and handle: a scythe with a short handle is a sickle | stays | | |
| Shell, lining | | | stay | the lining is new, the old one is lost; the shell stays |
| Gems | stay | that slot's is new, the old one breaks | that slot's is new, the old one breaks | stay |
| Damage, speed, reach, what effects do | worked out again | stays | stays | stays |
| Enchantments, trim, name, lore | stay | stay | stay | stay |
| Size in the hand | stays | stays | | |
| Damage taken, repair cost, unbreakable | stays | stays | stays | stays |
| What other mods put on it | stays | stays | stays | stays |
| Costs | 4 of the material for the new part | the gem | the gem | what the lining is made of |

### Names that start with `slop_weapons`

Triggers, conditions, actions, prices, gem behaviors, data folders and translation keys keep the
`slop_weapons` prefix, so that saved items and data packs stay as they are. The prefix is history:
the core accepts them without Slop Weapons. See `Triggers`, `Conditions`, `Actions` and `Prices` in
`api.gear.effect`, and `GemBehaviors` in `api.gear.gem`.
