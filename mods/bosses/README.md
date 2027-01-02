# Slop Bosses

With Slop Combat, [warned attacks](../combat/bosses.md) can knock a player down.
After one follow-up, the boss changes targets or waits for them to stand.

Six bosses with stories of their own: Aveline, Morwenna, Celophane, Ondine, Frater 474 and Bula. **In
preparation.** Bula comes into the world by himself, Celophane after the first dragon. Morwenna and
[her last form](#the-eclipses-beast) have separate fights, and only a command brings her last form.
Commands and eggs can summon every boss.

For Fabric on Minecraft 1.21.1. The server and every player need it, with Fabric API, and every
player needs [GeckoLib](https://modrinth.com/mod/geckolib) too. The server doesn't. A player
without the mod or GeckoLib is told what to install when joining. No other Slop mod is needed, and
the Slop core is included.

## Commands

For operators.

| Command | What it does |
| --- | --- |
| `/slop_bosses spawn <boss> [position]` | Summons one, facing you |
| `/slop_bosses weak` | Starts the weak state of the nearest boss |
| `/slop_bosses play <animation> [loop]` | Has its model play an animation; with `true`, over and over |
| `/slop_bosses look <name>` | Another of its looks, or `usual` |
| `/slop_bosses stage <number>` | Its model's stage |
| `/slop_bosses hide <bone>`, `show <bone>` | Stops or starts drawing a bone |
| `/slop_bosses prop <look>` | Puts a further model in its arena for half a minute |
| `/slop_bosses field place <field> [position] [seconds]` | Places a [force field](#force-fields), such as `slop_bosses:doom` |
| `/slop_bosses field end` | Ends the force fields of this dimension |
| `/slop_bosses followers` | Lists its followers; `defeat` and `revive` with a number |
| `/slop_bosses called` | What it has [called](#called-creatures) into its fight; with `end`, sends all of it away |
| `/slop_bosses lives <file>` | Gives the nearest boss the [lives](#lives-and-forms) of a file, from the first on. `slop_bosses:trial` is made for the placeholder |
| `/slop_bosses giant <move>` | [The giant](#the-giant-beside-the-island) beside the End's island |
| `/slop_bosses move <name>` | Starts one of its moves: `dance`, `teleport` or `revive` for Morwenna |

The boss `placeholder` is a plain figure for trying these out. `morwenna_beast` is Morwenna's last form, with
[a fight of her own](#the-eclipses-beast). Only `/slop_bosses spawn` brings it.

`/slop_bosses scene` plays [scenes](SCENES.md), timelines for entrances and other big moments.
[Slop Core](../../core/README.md#scenes) runs them. Slop Bosses supplies the command and
steps such as sky breaks, beams and boss animations. Existing files and saved scenes keep their IDs.
`/slop_bosses sky` breaks [the sky](SKY.md) like glass.
Slop Core 0.51.0 shares the cloud fade with scene backgrounds. Cracks and pieces
draw in front of a background, and each scene can end independently.

`/slop_bosses beam` fires [great beams](BEAMS.md).

### When the way is blocked

A walking boss can step up a block and look for another place to strike from. Aveline can bring
the scythe down on a pillar. A wall can still stop a blow after she raises the blade. In a pool,
watch the bank. Sparks mark where the boss means to land. There are 12 ticks of warning and
10 ticks to get away after it lands. Building on that spot can stop the jump.

The Beast keeps her own gait and Bula can change angle in the air. Celophane stays rooted.

If a wall you put up cuts off the fight, watch for fire on the blocks. At the sound of the anvil
you have one second (20 ticks) to step back. The boss smashes an opening, even in obsidian.
Anyone within two blocks of the flying pieces risks 6 damage before armor and a shove.
The blocks drop as items if block drops are on.

Set `break_out` to false in `config/slop_bosses.json` to turn this off. It defaults to true
and needs `mobGriefing`. Only full blocks placed by players during the fight count. Each boss
remembers up to 512 positions within its calm range of home, dropping the oldest first. Replacing a
block or unloading its chunk clears its permission. The record lives in memory and is lost on
reset, death, unload or server restart. Block entities, unbreakable blocks, wither-immune blocks
and blocks in the `slop_bosses:protected` tag are safe.

If there is no way to fight, a mobile boss can turn to another fighter or end the fight in dark smoke.
It resets as when everyone leaves, with at least five seconds to heal and head home before it can be
hurt or notice anyone again.

### Aveline

A knight in pale ceremonial armor, with a burned banner for a cape and a broken circlet. She starts
upright with the scythe planted beside her. In stage 1 she balances on one point, in stage 2 the grown
arm pulls her sideways, and in stage 3 she hangs in the rising heat with her empty armor around her.
When the ash takes her arm, the white armor on that side breaks off and falls. In the last change what
is left of it leaves her and drifts, and the cape stands up behind her as a sail. She dies as herself, in
her plain coat.

With her second and third phase she changes to the next stage, for 3.5 and 4.5 seconds. Meanwhile
nothing hurts her and she does nothing else; dust, wind and light reach the players around her, without
harm. If she kneels at that moment she stands up first. A blow that skips a stage shows both changes, one
after the other. After a restart in the middle of a change she is in the new stage.
Her death takes 7.7 seconds. She falls to her knees and holds herself up by the planted scythe. Her armor
falls first, piece by piece, and lies still; then the claw falls to ash, her grip slides down the shaft,
and she tips over with it. `Crumble` then takes
the drawn faces away from her feet to her head, and her own ash rises there.
`AvelineScenes` has the sounds, the dust, the sparks and the ash to her clips, and `AvelineMoments` the
moments and places. `art/scripts/aveline_particles.mjs` draws the sparks and the ash.
Try `/slop_bosses stage 2`, then `/slop_bosses weak` to see her struggle to stand.
Her hitboxes for head, body and claw go along with what she does, tick by tick. In stage 3 she hangs so
high that her own box ends below her face. Their places are in `assets/slop_bosses/boxes/aveline.json`,
which `AvelineBoxesTest` makes from the model: after a change of a clip, run it twice and commit the file.
In stage 2 the claw swings far while she walks. Its box is then where the claw is on average.

**Her fight.** Moves of the combat engine, in `data/slop_bosses/boss_fight/aveline.json`: twelve in her first
stage, fourteen in her second, fourteen in her last.
- Every blow is the scythe where it really is. Its path, her body and the light come from one source,
  `art/scripts/aveline_fight`. `node mods/bosses/art/scripts/aveline.mjs` bakes them, and
  `aveline_fight/check.mjs` measures picture against path.
- One move runs into the next without a gap. Only after `verdict`, `leap` and `long_leap` the blade is stuck in the
  ground for a second: that is the time to hit her.
- One of three moves in a row is a wide one, two of three against three or more players: `measure`, `waltz`, `parting`
  and `fullmoon`. `turns_high` and `turns_low` go to a different player with each stroke.
- In her second stage the claw hits too, along a path of its own, and so do the furrows of `raked`. The hook in
  `phrase` and `harvest` hauls people in: over the floor, not through walls or over edges, and never who is down.
- Whoever hits the claw while the scythe is stuck in `split`, `anchor` or `harvest` keeps every attack of the sort `claw`
  away for seven seconds. `own_first`, `own_answer` and `own_measure` only come then.
- In her last stage she flies, and most of the time the scythe does too, without a hand on it. In the engine's eyes that is the
  same: the scythe's path, only far from her. Her clip has it at the same place. `art/scripts/aveline_fight/third_*.mjs`
  makes these moves. Whoever has no bow gets to her in `hang` and `plunge`, when the scythe is stuck and she is low;
  `AvelineBoxesTest` checks that a sword reaches. Against one player `pendulum` comes, against more `bows`, whose second swing is closer in.
- Without Slop Combat the same file gives her plain hits.

To see one: `/slop_bosses spawn aveline`, then `/slop_bosses move waltz`. For the later stages, `/slop_bosses stage 2` or `stage 3` comes first.

Her dash and turning cut are animation studies.

From the repository root, `node mods/bosses/art/scripts/aveline_check.mjs` checks foot plants,
both grips on the charge, ground clearance and joins. `ONLY=idle,walk` checks these kinds alone. It starts each change of gait at
16 points in the previous cycle. During the four ticks of a blend, the client raises her
hips and scythe together if straightening a knee would drive a point through the floor.
To regenerate the clips and preview sheets, run
`OUT=build/aveline/ node mods/bosses/art/scripts/aveline_sheet.mjs`.

## Celophane's arrival

When the first Ender Dragon of a world dies, the End grows quiet, its sky breaks, and her face looks
through the hole until it has found you. Then, still behind the sky, her face opens along its crack.
A [great beam](BEAMS.md) gathers in it for 10 seconds, falls through the hole and sweeps the island
from west to east, 64 blocks wide. **It kills, and it takes everything players built on the End's
main island with it, chests included** (contents drop). Only when it is over does she come down,
north of the exit portal, onto the empty island. Then the fight begins (still to come).

**How to live through it.** The ground it will strike is marked from the start, with a gold border.
It is most of the island, but her light falls slanting from the north, out of the hole: every
obsidian tower throws a long shadow to the south, a strip without marking, and whoever stands in one
is safe. So is the ground beyond the border, toward the northern and southern rim. From everywhere
one of them can be reached on foot in the time of the warning. A wall of obsidian of your own shelters
too, and goes when the beam is over.

- A world whose dragon had already died when the mod was installed never gets this visit by itself,
  and no later dragon brings it. A [shard of the sky](#calling-her-back) lies there instead.
- All of the island is cleared, also what stands where nobody is: its chunks are loaded while her
  scene plays.
- While nobody is on the island, the scene waits. It goes on after a restart; a beam charges anew.
  A beam that struck down everyone there has had its turn: whoever comes back finds her coming down.
- A dragon that is being summoned or lives holds her beam back. She watches it from behind the hole.
- To switch it off: `celophane_after_first_dragon` in `config/slop_bosses_arrival.json`. A first
  dragon that dies while it is off stays without a visit. It doesn't hold back the shard, which then
  lies on the island for whoever wants her to come.
- What the reset removes follows [its settings](#arena-reset); with `mode` `off` she comes and
  clears nothing.
- `/slop_bosses scene stop` calls it off for good, before the beam or after.

The scenes are `slop_bosses:celophane_entrance`, and `slop_bosses:celophane_return` for later visits:
as slow as the first, but she comes down before she strikes, and fires from her place with a beam of
20 blocks (`slop_bosses:celophane`; the one out of the sky is `slop_bosses:celophane_sky`). The towers
shelter from that one too, on the side away from her. Played by command the scenes clear nothing, and
leave a Celophane behind. For developers: `CelophaneArrival.call(end)` summons her again.

### Calling her back

A **shard of the sky** (`slop_bosses:sky_shard`) is the only way to call her again. Use it on the
bedrock of the exit portal. Everyone on the island is then warned what will be lost and that her light
kills. Use it a second time within 10 seconds, and it flies back to the sky, which breaks. Holding the
button down is one use. After a restart it asks anew.

- **Where it comes from.** One lies south of the exit portal after her first visit, and she leaves one
  when she is defeated, whatever the size of the group. In a world whose dragon had died before the
  mod was there, one lies there as soon as someone comes to the island. She then comes as she does the
  first time, with the beam out of the sky.
- **After a lost fight.** When nobody who fought her is left for as long as `calm_seconds` in
  `config/slop_bosses.json`, she rises and is gone, and the shard that called her lies by the portal
  again. So does it if an operator stops her scene.
- **It is refused,** with the reason, anywhere else, while a dragon lives or is being summoned, while
  she is coming or there, while the island is being cleared, and for a day of the game (20 minutes)
  after she was defeated: `celophane_pause_days` in `config/slop_bosses_arrival.json`. A lost fight
  needs no pause.
- **It can't get lost.** It doesn't burn, blow up or despawn, can't be put into shulker boxes or
  bundles, and one that falls out of the world lies by the exit portal again. An operator can `/give`
  another.

What calls whom is a file, `data/<namespace>/slop_calling/<name>.json`, here
[`celophane.json`](src/main/resources/data/slop_bosses/slop_calling/celophane.json): the boss, the
item, the blocks that answer to it, where it lies when it comes back, the scene, another for the first
visit, the seconds to confirm, and how far off players are warned. A further boss needs an item of the
class `CallingItem` and a `Callee`, which says what stands in the way and what will be lost.

## Spawn eggs

The creative tab "Slop Bosses" has an egg for each boss but the placeholder. It summons the boss as
the command does, turned towards you, if there is room for its own box (its further hitboxes aren't
counted); otherwise you keep the egg. Mob spawners and dispensers don't take these eggs, and there is
no way to get one in survival. The middle button on a boss picks its egg. An egg is a creative tool
like the command, so it never asks a [gate](#the-order-of-our-world).

## Armor trims

Aveline, Morwenna, Celophane, Ondine, Frater 474 and Bula each have an armor trim, with a smithing template
`slop_bosses:<boss>_armor_trim_smithing_template`. They work as the game's own trims do, in any material, but
part of each keeps the boss's own colors. A template, six diamonds and a netherite ingot make two.

On their own they are only a look. With Slop Armor each does something; its README has the numbers.

One in four of a boss's [loot bags](#configuration) holds its template. For a look, there are the creative tab and
`/give @s slop_bosses:morwenna_armor_trim_smithing_template`. The pictures are written by
`node mods/bosses/art/scripts/trims.mjs`, and `trims_sheet.mjs` beside it shows them on armor.

## The order of our world

[Gates](../../core/README.md#gates) say which boss opens what. Today only [scenes](SCENES.md) ask
them. [Celophane](#celophanes-arrival) follows the dragon and [Bula](#bula) wanders freely.
`/slop_bosses spawn` and the [spawn eggs](#spawn-eggs) are creative tools and never ask a gate.

| Boss | Comes after | Hint |
| --- | --- | --- |
| Aveline | Three great horrors | The throne stays empty until three great horrors lie dead |
| Ondine | Three great horrors | Her dream holds until three great nightmares lie dead |
| Morwenna | Aveline and Ondine, both | The black sun waits for the ash and the dream to die |
| Celophane | The first death of the Ender Dragon, whatever was skipped before | No star will fall while the dragon still flies |

A **great horror** is a Netherite or Nether Star boss of Slop Mob Affixes. Three of different
families count: the Charnel Titan, the Marrow King, the Bloodfire Behemoth, the Crimson Matriarch,
the Rift Colossus, the Blight Matron and the Crimson Pontiff are the seven. Killing one of them again
adds nothing. Without Slop Mob Affixes, Aveline and Ondine are open from the start. The Ender Dragon,
the Nether, the End and Frater 474 have no gate.

**A world that was already played.** Bosses that fell before the world kept count aren't known,
apart from the dragon. Fight them again, or as an operator open a gate for good:

```
/slop gates open slop_bosses:spawn/aveline
/slop gates open slop_bosses:spawn/ondine
/slop gates open slop_bosses:spawn/morwenna
```

`/slop gates reset <gate>` undoes it. `"gates": false` in `config/slop_core.json` switches all gates
off.

**Fewer than three titles.** If the config of Slop Mob Affixes leaves fewer than three of those
bosses (their titles switched off, or their mobs excluded), Aveline and Ondine can't be earned. The
log warns at the server's start. Switch titles on again, open the two gates as above, or replace them
in a data pack. The same helps if the config never lets Netherite bosses spawn, which is not noticed.

**For pack makers.** The gates are `data/slop_bosses/slop_gate/spawn/<boss>.json`; a data pack
replaces them, with their number and hint. Aveline and Ondine each have their own copy of the list.

## Black hole

A drawing of one, for fights to come: a black sphere, a thin ring round it and a turning disk whose
far side shows bent over the sphere. It pulls and hurts nobody, is not saved, and needs no shader.

| Command | What it does |
| --- | --- |
| `/slop_bosses hole open <position> [settings]` | Opens one, its disk turned towards you |
| `/slop_bosses hole close` | Lets all of them collapse |

The usual one is Doom's: violet with dust of lavender and white, gold sparks and a gold lip on the
disk like her jewelry, its sphere 6 blocks in radius.

Settings are written like `{preset:"doom_plain",speed:2.0f,seconds:15}`. `preset` is the look to start
from: `doom`, `doom_plain` (without the gold) or
`orange`. The rest changes it: `radius` of the sphere in blocks, `disk` (its reach in radii), `tilt`
and `heading` of the disk in degrees, `speed`, the colors `hot`, `mid` and `cool`, `lift` (how bright
the faintest parts of the disk are), the dust's `dust_far` and `dust_mid`, `accent` and
`accent_amount` (the gold, from 0 to 1), `dust` (how many streaks), `reach` (how far out they start),
`open_ticks`, `close_ticks`, and `seconds` until it collapses by itself. The glow at the end is
weaker with the game's "Hide Lightning Flashes".

For developers, in `hole`: `BlackHoles.open(level, at, HoleLook.DOOM, ticks)` gives a `BlackHole` to
move or `collapse()`, and `HoleLook.aimedAt(viewer, lean, roll)` turns the disk for whoever should
see it from its side. A disk seen from straight below or above looks like a plain ring.

`/slop_bosses possess <player>` tries [possession](POSSESSION.md): a player's body fights for the
caster.

## A fight

- It arrives for 2.5 seconds, in which it can't be hurt.
- A player who comes within 32 blocks in its sight, or hurts it, is in the fight. It turns to
  whoever did the most damage lately.
- At 66% and 33% of its health a new phase starts (Celophane: 66% and 30%). She takes 4.5 seconds for
  it, in which she doesn't attack. If she is in her weak state she stays in her bow.
- In a weak state it stands still, its bar turns white and it takes half as much damage again.
- Bosses flash red at about half the usual strength when hit, so their markings stay visible.
- After a hit there is the game's pause of half a second, but each player has it for themselves, so
  nobody's blow blocks another's. A player's weapons, shots and pets share one.
- Each further player who has hurt it adds 50% health, up to four.
- It drops one set of loot for whoever takes it. Everyone who took part, which is who hurt it or its
  followers or was hurt by them, also gets a [loot bag](../../core/README.md#loot-bags) of their own.
- It never despawns. When nobody is left for 30 seconds it heals and goes back to its place.
- A restart or an unloaded chunk changes nothing: the fight goes on where it was.

Arrivals and deaths reach under a boss's feet and count on the ground to hide that. The command
summons it wherever it is told and says so if the ground isn't solid all round; at a ledge the
hidden parts show, and over lava they show in it, while the boss itself falls or wades as any mob
does (none burns up that the game treats as fire proof: Morwenna and Celophane).

Celophane stays in her place. She can't be moved, turns slowly, and has further hitboxes on her
body, head and hands. Aim at the palms, even when she raises a hand or bows.
The server reads the bones that carry each palm from her model and clips (`HandRig`).
`HandBoxesTest` checks both hands in all three looks. The optional camera in Slop Combat can follow
each of these separately once she can be hurt. This works for every boss with extra hitboxes.

While somebody is in the fight, nothing throws them into the air or takes them through walls, such as an
armor trim of Slop Armor. Rolls, ender pearls and chorus fruit work as always. It ends with the fight, and
for whoever dies, leaves `calm_range`, the world or the game. In code this is a rule of the core's
`MayMove`.

## The eclipse's beast

**Morwenna, Eclipsed** (`morwenna_beast`) has a demon's jaw and scythes at the ends of her arms.
She strides on tiptoe, each knee lifting the torn front of her burning gown. One point drags.
Black fire trails from her back. Her halo opens just before a scythe lands. Both are effects
from [resource packs](../../docs/effects.md), `slop_bosses:morwenna_flames` and
`slop_bosses:morwenna_halo`. The chest carries them when the model lacks separate anchors.

Watch for a blade rising beside her head. She runs in, stops dead, goes round you and comes again.

Which attack comes when, and every number, is in
`data/slop_bosses/boss_fight/morwenna_beast.json` ([how](#attacks)). `/slop_bosses move <attack>` starts
one now. No order is fixed, but none stays away for long.

- `swipes`: one to three in a row, with one scythe or both. She closes in while she raises it. For the
  last 0.45 seconds she neither moves nor turns, and the edge of what she will reach (4.6 blocks, before
  her) lies on the ground. The blow leaves a slash in the air there. It hurts only for its first 3 ticks.
- `pool`: she dives into a pool, two to four times in a row. It hunts one player, slightly faster than a
  sprint: a burning thread runs to them, and a small eclipse is over their head. Then it lies still for
  about a second and shows what comes. `uppercut`: a circle fills around it, with fire on all sides.
  `swipe`: one side of it fills. `dash`: it closes, and a portal opens 7.5 blocks beside them, with the
  lane she will fly down. Each of the three comes as often as the others.
- `volley`: she rises at a distance, with a ring of gold around her, and throws orbs all around, and one
  at each player outside. The answer is to run to her: nobody in the ring is hurt. Outside, every
  splash is marked, and whatever is solid stops an orb. Then she is weak for 6 seconds.
- `reach` is a single dive out of its turn, if she has had no way to her prey for 1.5 seconds.

With several players each dive and each attack goes to another one: whoever she has hunted least, and
nobody who is down while others stand. How she moves between her attacks is under `boss` in that file.
She comes up only where there is ground under her and room for all of her, never in lava, deep water
or a wall. A dash ends before a wall or a drop. If the server stops while she is under the ground, she
rises where she dived.

Her head, body and scythes can each be hit. The server uses `boxes/morwenna_beast.json` for their
positions, sampled every tick of an attack and averaged over each gait.

From the repository root, `node mods/bosses/art/scripts/morwenna_beast.mjs` checks the steps and the
veil, then writes the model, textures, clips and Blockbench file. Run `:mods:bosses:test` afterwards.
If the table changed, `BoxesTest` updates it and fails once. Run it again and include the new table.
[Film the result](../../testbed/film/README.md#morwenna-eclipsed) from the front and side.

## Bula

Bula, twenty blocks tall, hovers six blocks over the land and drifts across it, through trees and
hills. Where he hovers, a sword doesn't reach him. In his weak state he comes down and bows, the
globe, his feet and his lower hands on the ground. He comes into the
Overworld by himself, at random and very rarely: once a minute it is drawn, with a chance that makes
one in 25 for each hour somebody plays there. He appears at least 72 blocks from a player, never
while another Bula is loaded, in peaceful, or with `doMobSpawning` off. After a day of the game he
wanders off, once nobody fights him or is within 160 blocks.

With [Slop Biomes](../biomes/README.md#life), each of the eight places he tries that is in
loaded, ticking land inside the border has weight three if its biome names `slop_bosses:bula`
and one otherwise. If none names him he takes the first usable place as usual. The chance to
come stays the same, and any biome will do. This leaves Celophane's fixed landing, summons and
boss slots alone.

**His instruments.** What he carries is dull while he is at rest: the eye, the staff's spiral, the
moon, the sun, the horses, the skulls, the flowers, the stars and the raised hands. Each can wake by
itself; its color and light come back over about a second, and go again more slowly. While one is
awake it is a little larger and breathes, and the rest of him goes darker. His fight (#231) wakes
each one for its attack.

**His attacks.** Which comes when, and every number, is in
`data/slop_bosses/boss_fight/bula.json` ([how](#attacks)). `/slop_bosses move <attack>` starts one now.

- `gaze` (eye): a look, drawn out from his eye to the ground, stands beside its prey for 2 seconds,
  then hunts it for 6, faster than a sprint but slow to turn. Running through it is free, staying in
  it hurts more and more. Solid blocks and fallen stars stop it, leaves don't.
- `vortex` (staff): a spiral on the ground, 1.5 seconds later a pull from 13 blocks, and after 2.5
  more a burst within 6.5 blocks, strongest in the middle.
- `severance` (moon): a pale line, then the crescent flies along it. It hangs at the far end while a
  new line is shown, and comes back.
- `judgment` (sun): three knee-high rings of fire, to be jumped.
- `cavalcade` (horses): five lanes of mist, then horses. Between the lanes it is safe.
- `procession` (skulls): two for each player. One stops and glows before it dives. A single blow or
  arrow breaks it, and goes through to him.
- `garden` (flowers): they feel whoever comes within 1.3 blocks, close, bite and hold.
  Blows cut them down, and go through to him.
- `firmament` (stars): nine marks, nine stars. They stay stuck for 10 seconds and block the gaze.
  Blows against one go through to him, and four break it.
- `hand` (hands): he kneels, and the hand comes down on its shadow, with a ring of dust to be
  jumped. It lies there for 5 seconds. What hits it hits him, and 8 % of his health in one slam
  makes him weak. If everyone is close to him, he sweeps the ground before him instead,
  but never twice in a row.
- `binding`, from the second phase: a ring around each player. Whoever is still in it can't walk for
  1.5 seconds, or 3 if they are alone. It doesn't hurt.
- `possession`, from the second phase and never for one alone: the strings show whom he is after. If
  nothing solid is between them and the cross after 2.2 seconds, their body [fights for
  him](POSSESSION.md).

Between two attacks he sinks to 2.5 blocks, where a sword reaches his cloud. His health grows by
50 % for each player after the first, whatever `group` says for the other bosses. These numbers are
under `boss` in his file.

While he hovers, arrows, tridents, potions and spells glance off his crust, with sparks and a dull
sound, and are worth half (`shot_worth`). While he kneels or is weak they
are worth all of it, and sound different.

At 66 and 33 % of his health he cries out and falls weak. From then on attacks come in pairs, at most
two at once. In the last phase his surface breaks first. The hand comes at the latest after two
others, so that swords get their turn.

**His two states.** He wanders half worn: the red of his robe has gone dark and its hems hang in
tatters, his gold is dull but for the edges, white has turned to ivory, and his own light shows about
the globe and in a few cracks. In `peel` his surface breaks from the globe outward and flakes away over nine
seconds, until the light inside shows through the holes. It goes on after a restart, and heals when
he gives up a fight.

For operators, at the nearest Bula:

| Command | What it does |
|---|---|
| `/slop_bosses bula peel` | Plays the change from the first state to the second |
| `/slop_bosses bula peel <share> [seconds]` | Sets how far it has gone, 0 to 1, at once or over a time |
| `/slop_bosses bula wake\|sleep <instrument>` | One instrument, or `all` |
| `/slop_bosses look pristine` | As he was before he fell; he never looks so by himself |

From code: `Bula.wake(boss, Instrument.MOON)`, `sleep`, `sleepAll`, and `peel` on his behavior.

## Doom

Celophane's attack (#178). From her last phase on, at 30 % health, she raises both hands and holds a
black hole open about 30 blocks above the ground, on the side of the arena away from her. It has no
time limit.

- A star on one of her rings goes out, light runs to one point in the sky, and after 3 seconds the
  hole opens.
- It pulls (see [Force fields](#force-fields), `slop_bosses:doom`). Whoever comes within 8 blocks to
  the side is lifted, and only an ender pearl frees them. The center kills.
  What the dead carried falls straight down from the middle of the hole, onto the ground under it,
  so that none of it is thrown off the island or into the exit portal.
- Five ranged hits bring one hand down: arrows, bolts, tridents and thrown things, however strong.
  The arrows of one shot count once, blades don't count.
- A hit shows on her: the hand gives way and comes back, and her face turns to it.
- One hand down: the pull is a third weaker and the disk turns unevenly. Both down: the hole
  collapses and she falls into her weak state. After a pause of 60 seconds she casts it again.
- Every 12 seconds she also fires her face beam (`slop_bosses:doom`), never at someone in the grasp.
  A hand that falls meanwhile doesn't close her face.
- While she casts, a full stagger bar doesn't bring her down.

It also ends when she dies or gives up the fight. It isn't kept across a restart as it was: she gives
the warning again, and her hands are as they were.

Its numbers are in [her file](#celophanes-file). The health it starts at is her last `phase_health`.

For operators, at the nearest Celophane: `/slop_bosses doom start|stop|left|right|beam`. `left` and
`right` hit that hand once. `start` ends her lightning; `/slop_bosses move doom` waits for free hands.

## Morwenna

**Two concept previews.** After summoning her, try `/slop_bosses look bride` or
`/slop_bosses look refusal`, then `/slop_bosses play walk true`. The Bride has embroidered
eclipses around her hem. Both wear a garnet pin at the back of the crown. The Refusal
keeps the raised train. The effect
`slop_bosses:black_sun` follows the empty `eclipse` bone and cracks in the Refusal.
The black sun needs Slop Core 0.83.0. It turns with her. Seen edge-on it is three tenths as thick as it is wide.
Only idle and walk are posed. Return to `/slop_bosses look usual` for her fight.
See [the models and move list](art/drafts/morwenna/a/README.md).

She is slow and solemn and never walks after anyone.

**The dance of the flame pillars.** With her target within 24 blocks she lifts her arms, then waves one
hand after the other, one wave every 0.8 seconds for about 10 seconds, turning a little so that one of
the players is on the side of the waving hand. Each wave marks a circle for every player in the fight,
in turn at their place and where they are heading, and one beat later a pillar of black flame with a
red-orange rim stands there. Whoever stands right beside another shares a circle. Below a third of her
health the beat quickens toward the end, and each wave calls a second pillar near each player; with
several players only where a way between the pillars stays free. The pillars hurt and set on fire but
leave the blocks alone; fire resistance takes most of the harm and not all. A weak state or her death
breaks the dance off.

**The rings of fire.** A last wave of both hands ends the dance, and she stands spent for a moment.
Meanwhile rings of black flame spread from her, a little faster than a player sprints: each is 4 blocks
wide and right outside the last, and one burns every 0.65 seconds, up to 24 blocks away. Each lies on
the ground between two bright borders for 1.4 seconds and turns black from the inside until it burns,
for 0.2 seconds. Then its ground is safe, and the way out is **inward**, over what has just burnt: up to
the border, wait, and across. The warning is a lead, though: whoever sprints straight out within a
quarter of a second is caught only from within 3 blocks of her, and from farther out gets past the last
ring just ahead of it. Within 4 blocks of her none of them burns. They follow the land up and down 3
blocks, go on behind walls and over holes, and hit up to 5 blocks over the ground. Each hits once, and
spares whoever the one before it has hit. They stay when she leaves through her pool, and go out when
she falls weak or dies.

**Into the pool.** When players stay within 7 blocks of her for 4 seconds, or take much of her
health from there, she sinks into her pool and rises from a second one 10 to 16 blocks from the
nearest player, in sight and in her arena. She can be hit while she sinks and while she rises, not in
between. The pool she left holds and drowns whoever stands in it for 4 seconds, and shrinks. Below a
third of her health, further pools open with the true one: she is the one that comes up with her sun.
She looks for flat, dry ground 9 blocks wide; failing that, 7 wide with one block of difference, then
5 wide with two, where her pool is drawn smaller. Never over lava or a drop. With nowhere to go she
stays and sends out the same rings, but the first one burns the ground at her feet: step out of it, and
in again before the next.

**The three nuns.** They kneel at the foot of her gown and are creatures of their own: a few good
hits fell one, her light goes out and her cloak stays. No drops and no experience. Only one casts at
a time, and none while Morwenna dances. Each stays at her place as if she were fixed to Morwenna: she
turns with her, sinks into the pool and rises with her, and nothing pushes her away. In front of a
wall she comes closer. A small bar over her head shows her health, and goes with the hud (F1).

| Nun | Spell | Against it |
| --- | --- | --- |
| of the Ember | a slow ball of fire at one player | step aside, or a shield |
| of the Chain | a circle on the ground, out of which drowned hands reach and slow whoever is in it | leave the circle |
| of the Veil | a thread of light to Morwenna that halves what she suffers | step into the thread, or fell the nun |

A nun who has lain for 10 seconds is raised: Morwenna draws her cloak up for 3 seconds, and enough
damage breaks it off. The nun comes back with half her health. No more often than every 25 seconds;
below a third of her health all the fallen at once. A cloak stays at its place beside her too, also
through the pool, and waits while she turns to raise it. They die with her.

**Changing her numbers.** They are in `data/slop_bosses/boss_fight/morwenna.json`, for the engine under
[Attacks](#attacks). A server's owner changes them in `config/slop_bosses/fights/morwenna.json`, with
only what is different, and a data pack in a file of the same name as ours:

```json
{"attacks": {"dance": {"settings": {"pillar": {"damage": 4}}}}, "boss": {"close_seconds": 6}}
```

| In the file | |
| --- | --- |
| `attacks.dance` | The dance. `range` is how near her target is; `phases.1.pause_seconds` is the pause after it, `first_pause_seconds` the one after her arrival |
| `attacks.teleport` | Into the pool. `cooldown_seconds` counts from when she begins to sink |
| `attacks.answer` | The rings when she can't leave, with `rings` of their own. It shares the rest of `teleport` |
| `rings` of both | `start` (from her to the first; 0 burns her feet too), `width`, `reach`, `height`, `warn_seconds` that each is marked before it burns, `beat_seconds` from one to the next, `burn_seconds`, `damage`, `fire_seconds`, `fire_resistant_share`. `width` divided by `beat_seconds` is how fast they travel: a player walks 4.3 blocks a second and sprints 5.6 |
| `attacks.revive` | Raising the fallen. When is in `boss.nuns.revive_delay_seconds` |
| `boss` | `close_range`, `close_seconds` and `close_damage_share`: what makes her leave. `nuns`: their spells |

`/slop_bosses attacks show dance` lists each number with the file it is from; `boss` instead of
`dance` shows the last row's.

These numbers were in `config/slop_bosses.json` under `morwenna` before. **What was changed there still
counts**, over data packs and under `config/slop_bosses/fights/morwenna.json`. A number that is still as
it came doesn't. The pillar's `damage`, `fire_seconds` and `fire_resistant_share` count for the rings
too; `ring_radius`, `ring_pillars` and `answer_radius` have no meaning any more. New configs don't have
that part any more, and it can be deleted once nothing in it is needed.

The nuns' health and turns, and how long raising takes, stay in `config/slop_bosses.json` under
`followers`: `morwenna`, `nun_ember`, `nun_chain` and `nun_veil`.

## Lightning

Celophane's quick attack (#184), between the large ones. Only the bolts are quick: she conducts them, and
her hand takes its time (#278). It gathers low before her for 1.8 seconds. Then a ring shows on the
ground, the hand is carried up, palm up, with a light at the fingertip, and 0.8 seconds later, as the
finger opens towards the ring, a bolt strikes there. A few steps are enough to get out.

- One strike every 4 seconds at first, with the hand on your side; straight ahead of her they take
  turns. From her second phase on she conducts three in a row with both hands, each aimed where the
  player is heading: go on as you are and you are hit. One hand keeps the beat, the other calls each
  strike with a lift, the last one the widest.
- Afterwards her hands float on and sink home (2 to 4 seconds). With pauses too short for that a single
  hand goes round for the next lift.
- With several players she takes turns, and no one ever has two rings waiting for them.
- 9 damage, less with armor. It isn't the game's lightning: no fire, no block changes, rods don't
  draw it.
- It comes from the sky, so a block over your head keeps it off.
- Never during [Doom](#doom), her arrival or her weak state. In her last phase Doom waits until her
  hands are home.

For operators, at the nearest Celophane: `/slop_bosses lightning <position> [strikes]`. Other bosses can
call the same bolts (package `bolt`).

## Fists out of the Wound

Celophane's fists (#403). She reaches into a Wound beside her, a golden tear into another time, as into a
sleeve. Over a player another one tears open, and her fist comes down out of it.

- **The ring on the ground is exactly what is struck.** It shows 1.2 seconds before, with the first flash
  of the Wound, and shuts like a countdown. Walking out at once is enough from anywhere in it; who
  sprints has 0.3 seconds to notice.
- Three fists for one player and one more for each further one, 12 at most, 0.7 seconds apart, on each
  player in turn. They are aimed halfway to where a runner is heading.
- Rings never touch: at least 1.5 blocks of free ground lie between two. A test works out for many such
  rows that nobody is ever shut in (`WoundSpotsTest`).
- 40 damage, less with armor. Shields don't help.
- Then the fist is stuck in the ground for 2 seconds. What hits it hurts her, and after 4 hits it goes home.
  As it lets go, the ring's scar burns away: nothing falls there any more.
- What has begun strikes also through a change of phase. If she dies, fists that have not struck go home.

**Uppercuts.** Below the first mark of her health (66 %) the volley ends with two of them:

- As the last fist strikes, a Wound opens flat in the ground under a player, and 0.7 seconds later the
  next one, under the same player or another. Each ring shuts in 1.7 seconds. Walking out at once is enough, and who
  sprints has 0.3 seconds to notice. The tests count the volley before it and that both lie close together.
- 48 damage, less with armor, and it throws up by about 7 blocks. Shields don't help.
- Her other arm goes into the ground after the first, and **both are stuck for 7 seconds**: the fists hang limp and
  open, dark, and dust falls from them. Blades and arrows on them hurt her as on her own hands. They
  don't go sooner, however often they are hit, but the more they are hit (12 at most) the lower they
  hang and the faster they are pulled down in the end, up to 2.5 times as fast.
- 1.3 seconds before they go they wake: the light comes back, the fingers shut and the fist trembles.
- They don't cast Doom. That is only for the two hands she [raises herself](#doom). At a change of phase
  she lets go of them and is free; those that are out stay for their time.

`/slop_bosses move fists` starts it, and `/slop_bosses wound <name> [<place> [<yaw> [<skin> [<size>
[<seconds>]]]]]` only shows a Wound, which hurts nobody.

One more attack is ready but **switched off** (`"off": true`), as it belongs to a part of her fight that
isn't there yet. Operators can look at it:

| | |
| --- | --- |
| `/slop_bosses move barrage` | Fists out of the sky for 17 seconds, to a waltz: on one a large ring on the player, on two and three smaller ones to its left and right. Each ring shows a whole bar before it is struck. Toward her or away from her is always free. It always ends with the uppercuts |

### A Wound for another boss

A Wound is a file in `data/<namespace>/slop_wound/`: [ours](src/main/resources/data/slop_bosses/slop_wound).
Lengths are in blocks.

| In the file | |
| --- | --- |
| `length`, `width`, `lean` | Of the tear, wide open; `lean` in degrees to its side |
| `flat` | It lies in the ground, and the fist comes up |
| `height`, `behind` | Where its middle hangs over the struck place and behind it; with `flat`, how high the fist goes |
| `echoes` | How many broken outlines stand beside it |
| `times` | `warn_seconds` from the first sign to the blow, `back_seconds` for the fist's way home, `close_seconds` for the tear |
| `ring` | `radius` is what is struck, 0 for none; `curtain` is the height of the light on it, `light` how far it shines |
| `fist` | `size` against her own hand, 0 for none; `opens` for one whose strength leaves it once it has struck: it hangs there limp, and wakes before it goes |
| `colors` | `edge`, `light`, `rim`, `echo`, `cloud`, `deep` |

A `Blow` says how a fist strikes: with `throwsUp` it throws people up, and after `wornAfter` hits it goes home
`hurries` times as fast. The light of a blow comes from the fist's real way through `BossTrails`, in the style
`slop_bosses:wound_fist` (`assets/slop_bosses/slop_combat/trail/style`); without Slop Combat there is none.

An attack extends `WoundAttack`, looks for a place with `room`, and calls `strike`. `landed` is called when
the fist has struck, `hit` when somebody hits it, `wentHome` when it lets go. `Wounds.skinOf` takes the skin that goes with the
boss's form. The skins of the fist are
`porcelain`, `night` and `galaxy`; the model and its pictures are made by `art/scripts/celophane_fist.mjs`.

## Celophane's file

Every number of [Doom](#doom), her [lightning](#lightning) and her [fists](#fists-out-of-the-wound) is in
[`celophane.json`](src/main/resources/data/slop_bosses/boss_fight/celophane.json), for the engine of
[Attacks](#attacks). A server's owner changes them in `config/slop_bosses/fights/celophane.json`, with only
what is different, and a data pack in a file of the same name as ours:

```json
{"attacks": {"doom": {"settings": {"hits_per_hand": 8}}, "lightning": {"settings": {"damage": 6}}}}
```

| In the file | |
| --- | --- |
| `attacks.doom` | `cooldown_seconds` is the time from one Doom to the next. In `settings`: `hits_per_hand`; `hits_from`, `ranged` or `all` for blades too; `one_hand_strength`, what is left of the pull with one hand down; `warning_seconds`; `kills_after_seconds`, how long after the hole opened everyone in the fight dies, 0 for never; `height` of the hole; its `distance` from the island's middle |
| `attacks.face_beam` | The beam during Doom. `first_after_seconds` counts from the opening of the hole, `cooldown_seconds` from beam to beam. `beam` is a file in `slop_beam`, `spares` how far it stays from someone in the grasp |
| `attacks.lightning` | `strikes` in a row, `gap_seconds` between them at least, `lead` (1 aims where a runner will be), `warning_seconds`, `width`, `damage` |
| `attacks.fists` | `fists` for one player, `fists_per_player` more for each further one, `most_fists`; `gap_seconds` from ring to ring; `damage`; `stays_seconds` in the ground; `lets_go_after` hits, 0 for never; `apart`, free ground between two rings; `lead`; `skins` by her form, `usual` for all others; `wound` and `sleeve`, files in `slop_wound`; `uppercuts`, see below. Under `phases` they get two from the second phase on |
| `uppercuts` in it | `fists`, how many, 0 for none; `damage`; `throws_up`, in blocks; `gap_seconds` from ring to ring; `stays_seconds`; `worn_after` hits and `hurries`, how much faster it goes then; `apart`, `lead` and `wound` as for the fists |
| `attacks.barrage` | `bars` of three beats, `beat_seconds`; `large` and `small`, the sizes; `players_at_once`; and as for the fists, `uppercuts` too |
| `phases` | `pause_seconds` from her last strike to the next ring, and from the second phase on three `strikes` |
| `first_pause_seconds` | The same after her arrival and after each weak state |

`"off": true` in an attack switches it off.

These numbers were in `config/slop_bosses.json` under `doom` and `lightning` before. **What was changed
there still counts**, over data packs and under `config/slop_bosses/fights/celophane.json`. A number that is
still as it came doesn't. New configs don't have these parts any more.

## The giant beside the island

Celophane's last form (#402): head, shoulders and two arms, about 16 times her size, beside the End's
island, with a disc of stars under it. Her fight doesn't lead there yet, so only operators see her. All
commands mean the nearest one:

| `/slop_bosses giant …` | |
| --- | --- |
| `rise` | Her head appears first. She grips the rim and pulls herself up. **Call it at the middle of the island** with `execute in minecraft:the_end positioned 0 64 0 run …` |
| `rest` | At rest at once. Her chest rises and falls, her fingers stir on the rim and her gaze follows a player |
| `raise east`, `raise west` | She turns to that side, lifts a fist, holds it high and lets it down without striking |
| `slam east`, `slam west` | After the same lift her fist falls on that side. Her shoulders and head recoil. It breaks nothing |
| `shatter` | Both arms rise and hang over the island. Then both fists fall at once, in the east and in the west, and **both sides break away under them**. Only [the middle](#the-island-that-breaks) is left |
| `sweep east`, `sweep west` | She reaches across that side and drags her fingers from the far rim toward her |
| `hurt` | She draws back a shoulder and winces. A blow in progress still lands on its mark |
| `weak` | She catches herself on one forearm and bows her head, breathing hard |
| `death` | She opens both arms, then sinks away from the island |
| `away` | Gone at once |

- **Everyone in the End sees her**, whatever their view distance, behind towers and ground as she should be,
  and without fog.
- **Before `shatter` you have 18 seconds.** The marks of both fists and of both sides that will go are on the
  ground all that time. From the farthest rim one gets to the middle if one runs. Only
  from some ledges in the cliffs below the rim one has to climb first. The blow and its shock don't reach the
  middle. If she dies, is removed or does something else before the fists land, nothing breaks.
- **Once the sides are gone** she lays her fingers on both edges of the middle, where swords reach them. `slam`
  and `sweep` don't work until the island is whole, as they would only strike the void.
- **With the default timings of the other blows you have 6.3 seconds (126 ticks)** from the mark appearing until the fist
  lands or the sweep begins. The mark stays through the 44 ticks of the sweep.
  Night sky with a golden border kills or hurts badly. Jump to avoid the violet shock around the fist.
  It reaches only those on the ground. Even
  from its worst place one gets out of the golden border at a walk, without sprinting, as long as no gap in the
  island is in the way.
- Her hands, wrists and forearms can be hit, and all count as her. Nobody can stand in them or is carried off:
  they push aside, toward the middle of the island, and leave alone who has no room there.
- Only `shatter` breaks blocks. Her arms pass beside or above the towers.
- What she drops lies on the ground of the middle, about 14 blocks from the exit portal, though her health hangs
  over it.

Her numbers are in [`celophane.json`](src/main/resources/data/slop_bosses/giant/celophane.json), which a data pack
can replace: under `moves` how many ticks each part of a move takes, then the `damage` of `fist`, `shock` and
`sweep`, how hard they `throw`, and how far around the fist the shock can `reach`. A shorter `hold` leaves less
time to walk out.

**If she looks wrong with another mod's renderer**, `simple_giant` in `config/slop_bosses_client.json` draws her in a
plain way. The game switches to it by itself if hers fails.

For developers: `GiantEvents.RAISED` tells when a fist goes up, on which side, where its middle will land and in
how many ticks, and `GiantEvents.STRUCK` when it has landed, for `shatter` once for each side.
`GiantBehavior.start(boss, move, side)` starts a move, and `GiantBehavior.shatter(boss)` the one that breaks the
island. Its fists wait in the air if the disk needs longer than the warning, so they and the ground always go in
the same tick.
Server and game work out the same body from the same few numbers (`GiantMoves`), so hitboxes are where she is seen.
At rest the server picks the living player nearest the middle within 224 blocks, skipping spectators.
Everyone sees her turn toward that player over 50 ticks. Her rings and hair drift behind her turns.
The model comes from `art/scripts/celophane_giant.mjs`.

With the default timings, `GiantMoveGameTest` checks the change in velocity between ticks, including
changes of direction. The limits are 2.5 blocks per tick squared for each arm joint and the knuckles,
and 3.5 for the head. During the 12 ticks of the fall and at impact the striking elbow, wrist and
knuckles can reach 10. The elbow bends from 10 to 145 degrees from straight and the wrist up to 60.

[The BossShots script](art/giant.shots) films every move from outside and through a player's eyes on
the island, including both east and west for each move with a side. Run it from the repository root
with the default timings.

```sh
./gradlew :testbed:runBossShots -Pshots="@$PWD/mods/bosses/art/giant.shots"
```

The 24 clips are PNG sequences under `testbed/run/shots/film/`, with names ending in `_outside`
and `_eyes`. Play them at 60 frames per second. The script slows the game to five ticks a second
for capture. Each tick gives three frames.

## Arena reset

Clears an area of what players built, a little in each tick. **It deletes for good.** By itself
only [Celophane's arrival](#celophanes-arrival) starts it.

Its commands need permission level 3, which command blocks don't have.

| Command | What it does |
| --- | --- |
| `/slop_bosses reset preview <area> [recorded\|everything]` | Counts what would go, and changes nothing |
| `/slop_bosses reset confirm` | Does it, within a minute of your own preview |
| `/slop_bosses reset status`, `cancel` | How far it is, or stops it. What is gone stays gone |

- `everything` removes placed blocks and all else that doesn't belong to the area; `recorded` only
  what a player, or a dispenser, was seen placing. Slop Core 0.42.0 keeps the
  [record](../../core/README.md#blocks-players-placed) even before Slop Bosses is installed.
  Earlier marks from Slop Bosses still count. The area's list of entities goes in both.
- Blocks leave nothing. Contents of containers, armor stands and item frames drop, a share in each
  tick; shulker boxes drop with their contents. Items already lying around stay, as do holes.
- Only chunks that are loaded when it starts are touched, and none is loaded for it. It goes on
  after a restart. It waits for covered chunks that unload, and gives them up after players have
  been in the dimension for a minute without them.
- Mobs stay, also ones a player built. So does the second half of a door, bed or double chest that
  reaches out of the area, together with the first.

`config/slop_bosses_reset.json`: `mode` (`everything`, `recorded` or `off`, which also halts a
running reset), `always_stays` (block ids and `#tags`; the dragon egg and operators' blocks),
`millis_per_tick` (3) and `max_stacks_per_tick` (32). A mistake in it, also a setting that doesn't
exist, refuses a new reset.

An area is `data/<namespace>/arena_reset/<name>.json`; `slop_bosses:end_island` is the End's main
island. All of its settings are needed, and a file with a mistake is refused:

| Setting | Meaning |
| --- | --- |
| `dimension`, `center`, `radius`, `min_y`, `max_y` | An upright cylinder. `center` is `[x, z]` |
| `belongs` | Lists of `blocks` (ids, `#tags`), each with an optional `where`. A block that was seen being placed goes all the same |
| `removes_entities` | Which entities go |
| `belonging_entities` | An `entity` that stays, with an optional `where` |

`where` is `{"type": "slop_bosses:box", "from": [x, y, z], "to": [x, y, z]}` or
`{"type": "slop_bosses:end_towers"}`, the towers of the world's seed. `ArenaPlaces` takes more
types, `ArenaReset` starts a reset from code along a `Sweep`, and `PlacedBlocks.isPlaced` answers
whether a player placed a block.

## The island that breaks

For Celophane's last phase: the eastern and the western side of the End's main island break away at the same moment, under
[both fists of the giant](#the-giant-beside-the-island), and all of it grows back after the fight. **Her fight doesn't
lead there yet**, only `/slop_bosses giant shatter` does. These commands break one side by itself. They need
permission level 3.

| Command | What it does |
| --- | --- |
| `/slop_bosses island preview <part>` | Marks the ground and counts what would go. Changes nothing |
| `/slop_bosses island break <part> [seconds]` | Warns, then breaks it off. After so many seconds (120) it grows back |
| `/slop_bosses island restore` | Lets everything grow back now |
| `/slop_bosses island status` | What is broken, how far it is, the longest tick, and what waits for a missing mod |
| `/slop_bosses island give_up <part>` | Says which blocks nobody knows any more. With `confirm` everything but those comes back, for good |

The parts are `slop_bosses:end_west` and `slop_bosses:end_east`. What stays is a strip from north to
south, about 46 blocks wide, with the exit portal in its middle.

- **The warning** is on the ground for 18 seconds: hatched where it will go, a border of light where the
  safe ground begins, and cracks that run out from where the blow will fall. From the farthest rim there
  is time to run. Whoever stays falls into the void, and so do items on the ground and wild creatures.
  Tamed animals, villagers and whatever has a name tag are moved to the ground that stays.
  So is a Shard of the Sky, and the End lays no new one down until the island is whole again.
- **The wave** runs outward from the whole line that the blow strikes, as long as her arm. The ground comes
  apart in slabs of all sizes: near the blow they are thrown up, elsewhere they tip into the gap, and they turn,
  snap and tumble into the void, with dust and single blocks coming loose. The rim goes last. This is only
  drawn, by each player's game from the ground it has, and a slab begins to fall when its real blocks go. At
  most 700 pieces fall at once, fewer with the game's particle setting: half with fewer particles, a quarter
  with the least. Far away the slabs are thicker, so there are fewer.
- **The End's towers** stay up until it has passed them. Then each topples outward, snaps in two and sinks into the void as a
  whole. That is only drawn too: its blocks are gone, so it hurts nobody. Players far away don't see it. When the
  island grows back, the towers grow out of the ground again, with their cages and crystals at the end.
- **It comes back as it was at the blow**, block by block, with towers, crystals, gateways, full chests, item
  frames, armor stands and carts. What somebody mines or takes before the wave gets there is theirs and doesn't
  come back. All of it is written to `slop_bosses_broken` in the dimension's `data` folder before the first
  block goes. These files are only deleted once the saved world has been read again and lacks nothing, so
  not while saving is off.
- **If a mod is missing** when it grows back, the chunks with its blocks stay as they are and the log names
  them. They come back when the server starts with that mod again. If it is gone for good, an operator can
  give up on those blocks: their places stay empty, and a copy of the files is kept. Any other single thing that can't be put back
  is written to `slop_bosses_kept` beside that folder. If a file can't be read at all, the log says so and it
  is kept.
- **It grows back by itself** ten seconds after the last sign of a fight, whether it was won, lost or
  Celophane was removed. After a restart it waits a minute for players to come back into the fight.
- What players built there meanwhile goes as with an [arena reset](#arena-reset), by its `mode` as it was when
  the part broke. What it held is laid down on the ground that stays. With `mode` `off` nothing of theirs is
  deleted: what is in the way drops there too.
- Whoever stands where the ground comes back is lifted on top of it. Whoever logs in where the ground is
  missing starts on the ground that stays, and nobody logs in buried.
- The work is spread out by `millis_per_tick` of the arena reset, and the waves wait for it if it takes longer
  than their speed allows. Chunks are loaded for it.
- It won't break while a dragon lives or is being summoned, while Celophane is arriving, or during an arena
  reset. No reset starts before it is whole again.

While Celophane's fight goes on, **the exit portal lets nobody through**, and a line above the hotbar says why.
That includes the time between two of her lives, when she isn't there. It opens once the fight is won, lost
or called off, and nothing of its own is remembered, so it can't stay shut. Meanwhile, and while part of the island is missing, no dragon
can be summoned: its towers would be raised over nothing. Crystals can't be placed on the portal.

A part is `data/<namespace>/arena_break/<name>.json`. All of its settings are needed:

| Setting | Meaning |
| --- | --- |
| `area` | The `arena_reset` area it is in, for the dimension and for what belongs there |
| `center`, `radius`, `min_y`, `max_y` | An upright cylinder, as in that area |
| `toward`, `from` | The direction `[x, z]` the part lies in, and how far from the center it begins |
| `middle` | Around the center, never broken |
| `ragged`, `seed` | How far the edge wanders to both sides, and another number for another edge |
| `blow` | How far from the center the blow falls, if the fight doesn't say where |
| `blow_length` | How long the line is that it strikes, across `toward`. 0 for a point |
| `warning_seconds` | How long players are warned |
| `break_blocks_per_second`, `restore_blocks_per_second` | How fast the waves run |
| `spares` | Boxes `from`, `to` that stay, such as the platform on which players arrive |

From code: `IslandBreaks.breakOff(level, blows, false)` warns of several parts that go in the same tick or not at
all, when `JointBreak.strike()` says so. `IslandBreaks.breakOff(level, part, blow, true)` warns and breaks one by itself; `true` lets what players
built on it during the fight go for good. It stays broken while a fight given to `IslandBreaks.keptBy`
goes on, and for Celophane that is `CelophaneBattle.goesOn`, also between two of her lives.

## Configuration

`config/slop_bosses.json` is written on the first start, and `/slop reload` reads it again. Under
`group` are the rules for several players and for giving up. Under `bosses` each boss has its own:

| Setting | Meaning |
| --- | --- |
| `health` | For one player. Above the game's limit of 1024 each point counts for more |
| `armor`, `scale` | As named. The scale is of the model and every hitbox |
| `arrival_seconds` | How long it arrives |
| `phase_health` | The shares of health at which a new phase starts |
| `weak_seconds`, `weak_damage_multiplier` | How long the weak state lasts, and what hits are worth in it |
| `weak_min_gap_seconds` | No weak state from stagger sooner than this after the last one |
| `stagger_bar` | Points to fill it, with Slop Combat; 0 for none |
| `death_seconds` | How long its death is shown. It is defeated from the start of it |
| `xp` | Experience it leaves |
| `weapon_score` | How good the weapon from Slop Weapons is that it may drop, if installed, as a [gear score](../../core/README.md#the-gear-score) from the least to the most; `[0, 0]` for none |
| `bar_range`, `aggro_range`, `calm_range` | How near to see its bar, to be noticed, and to stay in the fight |

While a player is in a boss's fight, they can switch between the active entries of a
[choice row](../../core/README.md#choosing-during-a-fight), but cannot change their order.
This uses the same check as the one that stops leaps out of the fight.

Changes to health, armor and scale apply to bosses summoned afterwards. The drops are the loot
tables `slop_bosses:entities/<boss>`, and what the bags hold is in `slop_bosses:bags/<boss>`. A data
pack can replace both. The bag's name and color are in `data/slop_bosses/slop_loot_bag/<boss>.json`.
`weapon_drop_percent` (40) says how often a boss drops its weapon; how often a bag has one is
`gear` in that file. With Slop Vigils each bag also holds a campfire.

What one player alone gets on average, with Slop Weapons:

| | Before | The boss drops | In the bag | Now |
| --- | --- | --- | --- | --- |
| Netherite scrap | 3 | 1.5 | 1.5 | 3 |
| Diamonds | 6 | 3 | 3 | 6 |
| Enchanted golden apple | 1 | 0.8 | 0.2 | 1 |
| Weapon | 1 | 0.4 | 0.6 | 1 |
| Netherite ingot | 0 | 0 | 0.05 | 0.05 |
| Its smithing template | 0 | 0 | 0.25 | 0.25 |
| Bula: enchanted book | 1 | 0.5 | 0.5 | 1 |
| Bula: bottles o' enchanting | 12 | 6 | 6 | 12 |
| Frater 474 instead: diamonds | 3 | 1.5 | 1.5 | 3 |
| Frater 474 instead: golden apple | 1 | 0.6 | 0.4 | 1 |
| Frater 474 instead: weapon | 1 | 0.4 | 0.6 | 1 |
| Frater 474 instead: netherite scrap | 0 | 0 | 0.05 | 0.05 |

Under `bula` is how he comes into the world: `hours_between` (0 for never), `nearest` and
`days_he_stays`.

Under `followers` each boss with followers has `attackers` (how many attack at once),
`attack_pause_seconds`, `revive_seconds`, `revive_break_share` (the share of its health that
breaks reviving off), `revive_pause_seconds`, `stay_behind_seconds` and `stuck_seconds`, and each
follower kind has `count`, `health`, `health_per_player` (percent), `revive_health` (a share) and
`return_seconds`.

`config/slop_bosses_client.json` is each player's: `camera_shake`, `view_turning` and
[`simple_giant`](#the-giant-beside-the-island).

How far away a boss is seen is limited by the server's view and entity distance.

## For developers

`BossPart` reports its boss through Core 0.97.0's `EnemyHitboxes.owner`. Combat
version 2 profiles count the first part hit toward that body. The attack still
passes through the part, so a protected hand can stop it.

A boss is plugged in like this:

1. **Model files** in `assets/slop_bosses`: `geo/entity/<name>.geo.json`,
   `animations/entity/<name>.animation.json`, `textures/entity/<name>.png` and, for glowing pixels,
   `<name>_glowmask.png`. While one is missing the placeholder is drawn.
2. **Its line in `entity/Bosses`:** size, hitboxes (`PartSpec`), bar color, how much room the model
   takes, and its `Look`s. A look names the files and says how the model is meant: drawn larger or
   smaller, bones that only some stages show, the speeds its walk and run were made for, or the
   viewer's own skin with an overlay (see `Look`).
3. **Its fight:** a subclass of `BossBehavior` named in that line. It is told of the arrival,
   phases, stagger, the weak state, giving up, saving and loading. It drives the boss with
   `play`, `loop`, `setGait` (such as hover and fly), `vanish` and `comeBack` (gone for a moment:
   not drawn and not to be hit), `jumpTo` (elsewhere at once, without gliding there, as to sink
   here and rise there), `expose`, `setStage`, `hideBone`,
   `setBarName`, `movePart`, `shake`, `addProp` and `fight().picks(...)`. A boss that is weak or
   dies on the ground has to land first: override `staggered` for that. `Footing.firm` says
   whether a place will do for an arrival.

**Props** are further models in the arena, made with `addProp` from one of the kind's looks: a hand,
a pool, a copy of the boss. They are only seen, have no hitbox and are not saved. Each plays what it
is told, at once or after a delay, and stays a second and a half after its boss has died.

Bones whose names start with `extra_` (such as damage) are left out until `hideBone(name, false)`.

**A model that changes over time** has a file `wear/<model>.json`, as Bula's does: it says for every
box in which state and at which moment it is drawn, how a flake flies off, and which boxes wake with
which instrument. `Boss.setWear` moves it between its states. `bula_worn.mjs` in `art/scripts`
writes the model, its textures and this file. How worn he is is one number in it, `WORN`: 0 is
pristine, 1 is ash through and through; it stands at .5. `node bula_worn.mjs .7 bula_worn_70` writes another
level under another name, for comparing; the peeling state and the awake colors follow by themselves.

Models are drawn as cut-outs, apart from a viewer's skin. Animations are picked by name: `idle`, `walk`, `run`, `spawn` (or `arrival`), `hurt`, `weak`,
`phase` and `death`, each as `<name>_<stage>` where the model has that. `weak_start` plays once
before the weak loop and `weak_end` after it, for a second, if the model has them. While weak it
flinches with `weak_hurt`, or with `hurt` if that moves no bone the weak pose holds. A change of
stage is an animation `change_<n>_<m>` the fight plays: the bones of both stages show meanwhile.
A kind's `WeakPose` moves and resizes hitboxes while it is weak, such as to a face that comes
down, says how long `weak_start` and `weak_end` take, and can keep the head from turning. With
`withHeight` the boss's own box is lower while it kneels; it gets up only into free room.

### Attacks

A boss's attacks run on a shared engine (`bosses.attack`). What an attack does is code. Which ones a
boss has, when each comes, and every number is in `data/slop_bosses/boss_fight/<boss>.json`.

**A new boss** returns true from `hasFightFile()` in its `BossBehavior`, registers its kinds, and
has a file. While it moves by itself it asks `boss.attacks().still()` and `turns()`. What its attacks'
`when` asks, such as how long someone has been close, it counts in `beforeChoice`; `waits` is called in
each tick in which no attack has hold of it.

```java
AttackKinds.register(
        new AttackKind<>(SlopBosses.id("bula/vortex"), Settings.CODEC, VortexAttack::new)
                .reserves(AttackKind.BODY, "staff")
                .hurtsWith(DAMAGE));
```

**An attack** is a class that extends `Attack`, one object each time it is used. In `begin()` it says
what happens when, counted back from the tick in which it hits:

```java
cue(80).warned(50).clip(CLIP).mark(this::spiral).hit(this::burst);
at(116, this::finish);
```

- The clip starts so that its own moment falls on the hit. How long a clip is and where its moment
  is come from `assets/slop_bosses/clips/<model>.json`, which the model's script writes.
- `letGo()` gives the boss free for the next attack while something of this one is still there.
  `finish()` ends it.
- More cues can be added at any time, also a second warning in the middle of the strike.
  `loop(clip, from, to)` holds a pose for as long as the settings say.
- Whatever it changes needs its way back: `own(undo)`, `summon(entity, at)`, `show(...)`. They are
  undone if the boss falls weak, changes its phase, dies, leaves or gives up.
- `show(kind, at, ticks, shape)` lets players see something. Its kind is a name, and in the players'
  games `AttackEffectRenderer.register(kind, painter)` draws it with a `Paint`. With
  `.hittable(width, height, then)` it can be struck. `stage(n)` tells its painter that something
  happened to it, and `breakUp(n, ticks)` that it is broken.
- `Terrain` finds the land, `Track` follows it along a straight way, and `Pass` remembers whom a wave
  has hit.
- `AttackKind.survives` says what an attack goes on through; `Attack.survives` can say no at certain
  moments. `overlaps()` lets it begin again while something of its last one is still there.
  `followsItself()` lets it begin out of what its last one still holds, such as a hand on its way down.
- `leadsIn(ticks)` is for one whose first sign comes that long after it begins: the pause is counted to the
  sign. The draw is then made that early, for all attacks, and one without a lead waits for the rest.
- `open()` lets the attacks begin that the file has `during` this one, such as a beam while the hands hold a
  hole open. They may use what it has of the boss, and end with it.
- `Targets` are parts of the body that have to be brought down, each with hits of its own. It says which part
  a shot or a blow counts for, the arrows of one shot once.
- `isOccupied` of the `BossBehavior` says that the boss is at something else, such as a cry: the pause stands
  still and nothing is drawn.
- `breakOff()` ends it at once, and `reviveEnded` tells it how raising followers went.
- `hurt` takes a damage type of the attack's own, with its own death message.

**The file:**

```json
{
  "first_pause_seconds": 2,
  "phases": {
    "1": {"pause_seconds": 2.5},
    "2": {"pause_seconds": 2, "at_once": 2, "attacks": {"gaze": {"settings": {"seconds": 8}}}}
  },
  "attacks": {
    "gaze": {"weight": 10, "settings": {"damage": 10}},
    "vortex": {"weight": 5, "from_phase": 2, "never_with": ["gaze"]}
  }
}
```

A phase changes what it names from there on. `first_pause_seconds` pass whenever the boss notices
someone after nobody was there. With `"steady_pauses": true` pauses and cooldowns run on whatever
happens, also while the boss is weak or nobody is there; the first pause then begins with its arrival and
doesn't hold back attacks with `first`. With `"first_pause_from": "ready"` instead of `"target"`, the
first pause begins when the boss has arrived, again after each weak state and after a restart, and doesn't
hold back attacks with `first` either; cooldowns still only run while it fights. An attack has:

| Setting | |
|---|---|
| `weight` | Its chance against the others. 0: only by command, in a pair, when due or at a landmark |
| `kind` | The code, `slop_bosses:<boss>/<name>` if left out |
| `from_phase`, `to_phase` | From 1, or `"last"` |
| `range`, `players` | `[least, most]`: blocks to the target, players in the fight |
| `aim` | `main`, `farthest`, `other` or `all` |
| `others_between` | How many others come before it does again, 1 if left out. Gives way if nothing else is left |
| `at_latest_after` | After so many others it is due, and nothing begins before it |
| `considers` | What speaks for it in a situation, see below |
| `grows_to` | How many times its weight counts by the time it is due. It grows evenly while it waits |
| `cooldown_seconds`, `first_after_seconds` | From its end; from the start of the phase |
| `cooldown_from` | `start`: the cooldown runs from its start instead |
| `cooldown_with` | Another attack whose cooldown it shares: after either of them, both rest |
| `retry_seconds` | When it is asked again after it found no way to begin, 5 if left out. 0 is the next tick |
| `first` | Goes before all others and doesn't wait for the pause, as soon as its code wants to |
| `alone`, `never_with` | What it isn't used beside |
| `never_after` | What it never follows directly, whatever else is left |
| `sorts` | What it is, such as `["wide"]`, for the `rules` of the choice |
| `pause_seconds` | The pause after it, instead of the phase's |
| `during` | An attack that this one belongs to: it comes only while that one is open for it, and ends with it. Needs `first`, and an `at_once` of 2 or more. `first_after_seconds` counts from the opening |
| `off` | `true`: never by itself, only by command |
| `settings` | Its own numbers |

**Choosing by the situation.** `considers` multiplies the weight of an attack by what the boss sees when it
chooses. Each entry measures one thing:

```json
"vortex": {"weight": 10, "considers": {
  "together": {"radius": 5, "from": 1, "to": 4, "weight": [0.5, 3]},
  "healing": {"from": 0, "to": 1, "weight": [1, 2]}
}}
```

With one player by themselves it counts half, with four or more close together three times, and evenly in
between; if somebody heals, twice that. If `from` and `to` are the same it is a step: the second weight from
there on. An entry is named after its measure, or names one with `measure`, so that one can be used twice.
What can't be measured changes nothing. A pair takes the mean of its two attacks (their factors multiplied,
and the square root of that).

| Measure | |
|---|---|
| `distance`, `angle` | To the target in blocks; how far it is from straight ahead, 0 to 180 degrees |
| `health` | The target's, from 0 to 1 |
| `players` | How many stand |
| `near` | How many are within `radius` (6) of the boss |
| `together` | How many the largest group has: within `radius` (6) of one of them |
| `weakest` | The least health, from 0 to 1 |
| `hiding` | How many are behind something solid |
| `healing` | How many ate, drank or were healed by 4 or more at once in the last `seconds` (3) |
| `shooting` | How many drew a bow or hit it with a projectile in the last `seconds` (3) |
| `down` | How many lie on the ground, with Slop Downed. They count in none of the others but `distance`, `angle` and `health`, if the boss has nobody else to turn to |
| `own_health` | The boss's, from 0 to 1 |
| `followers_lost` | How many of its followers are dead or away |
| `crowded` | The share of those who stand that is within `radius` (3) of the boss |
| `spread` | How many degrees round the boss those within `radius` (9) take up, 0 for one alone |
| `after` | 1 if the last attack was one of `attacks`, else 0 |
| `space` | How open it is within `reach` (12, at most 32) blocks: 1 without a wall, 0 walled in |

`choice` holds for the whole file:

| Setting | |
|---|---|
| `must_come_after` | As `at_latest_after`, for every attack with a weight that doesn't have its own (0 there: never). Only others that came while its phase and the number of players allowed it count. It has to be more than the number of attacks in a phase, and twice as many is good: when several are due they come in a fixed order, the longest wait first |
| `grows_to` | The same for all of these |
| `best_share` | How likely the best attack is at most where the situation has a say, 0.75 if left out. One that is likelier by its weight alone stays so |
| `never_twice` | `true`: every attack is in its own `never_after` |
| `rules` | How often attacks of a `sort` come: `{"wide": {"sort": "wide", "at_least": 1, "of": 3, "players": [1, 2]}}`. Passed over while none of the sort is possible. If two rules press at once and can't both be met, the first in the file counts |
| `nobody_alone_seconds` | The next attack is for whoever no attack was meant for in so long, if one can reach them. If none reaches the boss's target either, it is for the nearest one that it can reach |

`"kneels": "after_attack"` beside `choice` lets the boss end its attack before a full stagger bar brings it
down. Nothing new begins then.

So the best attack is likely and never certain, each comes in time, and the same one never twice in a row
unless nothing else is left. A weight of 0 at one end rules it out there, until it is due.

**Moves of the combat engine.** `slop_bosses:move` runs one or more moves from `slop_combat/graph`, its
`strokes`, each from the moment at which the last one ends. The next attack does the same if there is no
pause. Per stroke:

| Setting | |
|---|---|
| `move` | The move's file |
| `aim` | `target`, `farthest`, or `neglected`: whoever was left alone longest, but not the one of the stroke before. Settled as the stroke begins |
| `way` | How it gets into the stroke: `ticks` at least, `turn_most` and `turn_speed` in degrees, and up to `forward` or `back` blocks to stand at `distance`. It doesn't begin if they stand further round, or if a blow would come before it is there |
| `advance` | Forward travel of this stroke after the entry, in blocks. The boss checks room for that distance. Defaults to 0 |
| `up` | How far above the boss’s feet the target can stand, in blocks at normal scale. Defaults to 1.25 |
| `stands` | How many degrees it stands turned at the end against the way its blows went, clockwise from above |
| `stuck_from`, `stuck_to` | While its weapon is stuck, in ticks of the stroke, attacks `during` this one can come |
| `threatens` | Whoever is within so many blocks at a blow doesn't count as left alone |
| `plain` | Without Slop Combat: `clip`, `ticks`, the ticks of its `hits`, `reach` and `degrees` |

`damage` is that of a blow with the factor 1 in the move's file.

**Moments of the fight.** `landmarks` begin something at a share of the boss's health:

```json
"landmarks": {
  "creeps": {"at": 0.6, "attack": "portal", "every_seconds": 45, "until": 0.33},
  "sky": {"at": 0.66, "calls": "scene", "settings": {"scene": "my_pack:sky", "hold_seconds": 8}}
}
```

- It waits until nothing has hold of the boss and somebody is there, and then goes before everything else,
  whatever its attack's phase, range, cooldown and the pause say. Attacks that may not be beside it end first.
- One blow past several skips none: they come one after another, the one with the most health first. A
  blow that kills ends the fight.
- Each comes once, also after a restart or if the boss heals, until it gives up the fight. With
  `every_seconds` it comes again, counted from its start, while the health is between `at` and `until`.
- If a new phase breaks its attack off, it comes again. A weak state ends it for good, unless its kind is
  `steadfast()` or survives that.
- `attack` names one of the file, usually with weight 0. `calls` names what is registered in code; `scene`
  and [`form`](#lives-and-forms) are ours. While `hold_seconds` of a scene pass, the boss begins no attack
  but those with `first`.

**Phases anywhere.** With `"starts_at": 0.6` in each phase from the second on, the file says at which share of
health they begin, and `phase_health` of the config is ignored. There can be up to 20.

**More of both**, while the mod starts:

```java
Measures.register(new Measure<>(id, CODEC, (around, settings) -> around.standing().size()));
LandmarkCalls.register(new LandmarkCall<>(id, CODEC, (attacks, settings) -> change(attacks.boss())));
```

A measure's settings stand beside `from`, `to` and `weight`. It is only asked when the boss chooses, about
attacks that are possible. A call returns false if there was no way to, and is asked again 5 seconds later.

`pairs` name two attacks that are used together: `{"first": "gaze", "then": "vortex", "gap_seconds":
0.5, "weight": 3}`. The second begins when the first lets go. `difficulty` holds changes for `easy`
and `hard`, in the same form.

A boss can have numbers of its own too, under `"boss": {…}`. Its code registers a codec for them with
`BossNumbers.register(id, codec)` and reads them with `boss.attacks().numbers(Numbers.class)`.

**Changing it.** A data pack with a file of the same name only needs what it changes. The server
owner's `config/slop_bosses/fights/<boss>.json` lies over all of them. `"replace": true` starts from
nothing. A file with a mistake is left out whole, and operators are told in the game which and why.

**Trying it out**, at the nearest boss, for operators:

| Command | |
|---|---|
| `/slop_bosses move <attack>` | Starts one now, also with nobody in the fight. `stop` breaks all off |
| `/slop_bosses attacks` | What could come now with what weight and why, what keeps the others back, and the landmarks. For a mobile boss it also shows why it stopped and what it is trying |
| `/slop_bosses attacks why` | Why the last one was chosen, how likely it was, and how the others stood |
| `/slop_bosses attacks show <attack>` | Its settings, each with the file it comes from. `boss` shows the boss's own |

In tests, `boss.attacks().setRules(FightFiles.with(id, json))` gives one boss other settings, and
`setChance` takes the chance out.

**Moving a boss here** whose numbers were in a config: `FightFiles.carryOver` lays what owners changed there
over the packs' files.

### Lives and forms

A boss may have more than one life, and change into other forms during each. The order is in
`data/<namespace>/boss_lives/<boss>.json`; a boss without that file has one life. The placeholder's is
[`trial.json`](src/main/resources/data/slop_bosses/boss_lives/trial.json), to try with
`/slop_bosses spawn placeholder` and `/slop_bosses lives slop_bosses:trial`:

```json
{
  "lives": [
    {"fight": "slop_bosses:trial_forms", "xp": 100, "scene": "slop_bosses:trial_next_life"},
    {
      "name": "entity.slop_bosses.placeholder.second",
      "health": 0.4,
      "form": "grown",
      "xp": 50,
      "scene": "slop_bosses:trial_next_life"
    },
    {"boss": "slop_bosses:aveline"}
  ]
}
```

| Setting of a life | |
|---|---|
| `boss` | Which boss it is in this life; the one the file is named after if left out |
| `name` | The translation key of its name on the boss bar; that boss's own if left out |
| `health` | How many times the `health` in that boss's settings, 1 if left out |
| `fight` | The file of its [attacks](#attacks), such as `slop_bosses:morwenna_refusal`; that boss's own if left out |
| `form` | The form it begins this life in, the usual one if left out |
| `followers` | `false` if it is without that boss's [followers](#followers) in this life |
| `xp` | What it leaves at the end of this life; the boss's `xp` if left out |
| `scene` | The [scene](SCENES.md) between this life and the next. Without one the next begins once its death has been shown |

**A form** is another body of the same boss: model, hitboxes, size and movement. It is a `BossForm` on the
boss's line in `entity/Bosses`, added with `withForms`, and its model is one of the kind's `looks`. Health,
bar, target and fight stay. It changes at a [landmark](#attacks) of its attacks:

```json
"landmarks": {
  "grown": {"at": 0.66, "calls": "form", "settings": {"form": "grown", "fight": "my_pack:grown"}}
}
```

With `fight` it has the attacks of another file from then on, and landmarks still to come must stand in that
one too. What came or rests stays so under the same name. In code it is `boss.changeForm(form, fight)`, with
`null` to keep the attacks. A file with landmarks needs no attacks. The model changes at once, so hide the
moment: with an animation, a scene, or `vanish`. Phases count on through all forms of a life.

**The end of a life** looks and sounds to players like the real one: the death, no bar, the experience.
Weapons and armor do what they do on a kill (`CombatSignals.FELLED`). Other mods hear of no death, so there
is no loot, bag, fact, gate or advancement. Those come at the end of the last life, for the boss the fight
**began** with. `boss.began()` is that one.

The bar shows only the life that is going on: its name, its health, and in `phaseHealth()` its phases, from
`starts_at` in its attacks or from the config. A name of its own also lets Slop Titles give a life another
bar and a card.

**Between two lives** there is no boss in the world, only the fallen body. `BetweenLives` keeps the fight and
saves it with the level: who took part, the group's size, the way home. The scene begins with the last blow, where the
body fell. Its step `slop_bosses:next_life` brings the next body, which nothing hurts until the scene is over.

- Nobody of the fight there for `calm_seconds`, between two lives or in a later one: the first life
  is back at its home.
- `/kill` and the void end a fight for good in any life, with loot for those who took part, as ever.
  `/kill` on the falling body and `/slop_bosses scene stop` call the next life off, without loot.
- If the scene can't play, breaks or ends too early, the next life begins without it. Give it
  `"if_busy": "replace"`.
- What it [called](#called-creatures) goes with the end of a life. What has `stays_in_next_life` stands still until
  the next body is there and then belongs to it, but players can see by it that more is to come.
- The group's size is counted anew when a life begins, from those of the fight who are there. During a life it
  only grows.
- `BetweenLives.of(level).isPaused("celophane")` tells whether her fight is between two lives, for what must
  not think it is over. Players shouldn't notice.

**For a behavior.** A fight has several bodies, so know it by `boss.fightId()` and never by the UUID of one.
`lifeEnded` comes at the end of every life: stop what attacks there. `died` comes only when the fight is won.
`startsOver` comes when it was lost between two lives or in a later one, and answers whether the first life
returns: Celophane, called with a shard, leaves instead. `calledOff` comes when a command ended it between two
lives. The last three go to the boss the fight began with, whatever the last body is.

### Pillars

A ground attack for any boss: `Pillars.call(boss, place, spec)` marks a circle on the ground under
the place and raises a pillar after the spec's warning. A `PillarSpec` has its size, times, damage
and fire, and a `look`: the textures `textures/effect/<look>_ring.png`, `_fill`, `_core`, `_flame`
and `_tip`, and the damage type `slop_bosses:<look>`, which needs its death message.

### Followers

Followers are creatures of a boss: with their own health, hitbox and attacks, no boss bar, no
drops and no experience. They arrive with it, share its fight and targets, and nothing of one side
hurts the other. A defeated one is either *down*, its remains lying until the boss revives it, or
*away*, coming back by itself. When the boss dies they fall with it; when it gives up all are back
and whole. They never despawn, can't be leashed or carried off, and one that falls out of the world,
into lava or stays blocked too long is put beside the boss. The boss saves them, so a restart
brings back exactly those it had.

The placeholder boss has two for trying this out: a guard that stays down and a shade that comes
back. `/slop_bosses followers` lists those of the nearest boss, and `followers defeat <number>` and
`followers revive <number>` do that at once.

To add a follower kind:

1. **Its line in `follower/FollowerKinds`:** name, boss, size, `DEAD` or `AWAY`, how long it takes
   to fall and to rise, how near it stays, its `Look`s and its places beside the boss. One that is
   `fixed` never leaves its place: it turns and jumps with the boss, and `followers().sink(down, up)` takes it
   down with a boss that sinks away. With `bar` players see its health over its head,
   and one that is `firstLifeOnly` isn't there in a later [life](#lives-and-forms) of the boss.
2. **Its numbers** in `follower/FollowerConfig`: a `FollowerSettings` field, and a `TroopSettings`
   field if it is the boss's first. In the file they are under `followers`.
3. **What it does:** a subclass of `FollowerBehavior`. Ask `takeTurn` before an attack, so that
   only so many attack at once.
4. **Its type in the core's tag** `data/slop_core/tags/entity_type/called.json`, so that Mob Affixes
   and others leave it out.
5. Its name in the language file, and its model files. The animations are a boss's; `death` plays
   when it goes down, `revive` when it is revived (from the last pose of `death`; without one,
   `spawn`) and `spawn` when it comes back from being away.

The boss's `BossBehavior` drives them with `boss.followers()`: `revive` or `reviveAll` (with
`reviveEnded` telling how it went) and `hold` for a great attack.

A kind with `farewellTicks` plays `farewell` when its health runs out, before `death`. It is
defeated from the start of it: the drops are out and nothing hurts it.

A kind `withOwnDeath()` goes without the puff of smoke at the end of its death.

### Called creatures

Creatures that come in waves, out of a portal that players can destroy or out of the ground. They
are easily killed and dangerous if left alone. Unlike followers they have no place beside the boss,
nobody revives them, and nothing of them is saved: they are gone when the boss dies, gives up, is
unloaded or the server restarts. No code is needed for any of it.

**The attack.** Any boss's fight file can have one of the kind `slop_bosses:call`:

```json
"portal": {
  "kind": "slop_bosses:call",
  "weight": 10,
  "settings": {
    "animation": "phase",
    "cast_seconds": 1.5,
    "creatures": {"slop_bosses:placeholder_creep": 3, "slop_bosses:placeholder_leech": 1},
    "from": "portal",
    "warn_seconds": 2,
    "nearest": 6,
    "farthest": 12,
    "portal": {"health": 60, "health_per_player": 50, "width": 2.4, "height": 3,
      "rim": "#ff6a1e", "takes_them_along": true},
    "waves": {"count": 0, "seconds": 5, "per_player": 50, "per_wave": 25,
      "at_once": 14, "at_once_per_player": 6},
    "most_sources": 1,
    "rest_seconds": 20,
    "stays_in_next_life": false
  }
}
```

- The attack is only the calling and is over after `cast_seconds`. The portal stands and sends waves
  without it, while the boss does other things.
- `creatures` says how many of each come in the first wave for one player. `per_player` and
  `per_wave` are percent of that more, for each further player and each further wave.
- `from` is `portal`, `ground` (around the boss) or `around_players`. What comes out of the ground
  shows a ring there for `warn_seconds` first. `nearest` and `farthest` are from the boss, or from the player.
- `waves.count` 0 means as long as the portal stands, so without a portal it needs a number.
- `at_once` limits this call. One boss never has more than 30 alive, whatever its file says. What
  has no room doesn't come later either.
- `takes_them_along`: destroying the portal ends its creatures too.
- The boss calls again `rest_seconds` after the last portal or wave is over.
- `width` and `height` are at most 4 for portals and creatures, as the game doesn't find larger ones by their
  sides.

**The creature** is `data/<namespace>/boss_creature/<name>.json`. All of its first level is needed:

```json
{
  "health": 6,
  "width": 0.7,
  "height": 0.8,
  "rim": "#ff6a1e",
  "gives_up_seconds": 40,
  "moves": {"type": "slop_bosses:walk", "speed": 0.28},
  "does": {"type": "slop_bosses:hit", "damage": 4, "reach": 0.8, "warn_seconds": 0.5, "every_seconds": 1.5}
}
```

It is gone after `gives_up_seconds` without having done anything to anyone (0: never). Its name is
`creature.<namespace>.<name>` in the language file.

| `moves` | Its numbers |
| --- | --- |
| `slop_bosses:walk` | `speed`, as the game's attribute (a zombie has 0.23) |
| `slop_bosses:hop` | `length` of a leap in blocks, `pause_seconds` on the ground |
| `slop_bosses:fly_low` | `speed` in blocks a second |

| `does` | What | Its numbers |
| --- | --- | --- |
| `slop_bosses:hit` | One blow after another | `damage`, `reach`, `warn_seconds`, `every_seconds` |
| `slop_bosses:burst` | Swells and bursts, once. No block breaks | `damage`, `radius`, `nearer` (when it starts), `fuse_seconds` |
| `slop_bosses:latch` | Clings to a player, wounds and slows them, more so the more hold on. A blow or a leap away gets rid of it | `damage`, `every_seconds`, `hold_seconds`, `rest_seconds`, `most` on one player |

A mod adds others with `Moves.register` and `Acts.register`.

They go for players who stand before those who are down, and spread evenly over them. They and
their boss don't hurt each other. They drop nothing, and no kill is counted: `die` never runs, so
that nothing that waits for kills can be farmed with them. Other mods recognise them with the core's
`Called.is(entity)`; Mob Affixes never makes them elites.

From code: `boss.followers().called()` has `creatures()`, `portals()`, `end()` and `nextLife()`,
which a boss with several [lives](#lives-and-forms) calls at the end of each.

The placeholder boss has three such attacks for trying this out: `/slop_bosses move portal`,
`ambush` and `rising`. All of it is drawn by `client/called` as plain dark figures until there
are models.

What never stops, whatever the body does, goes into an animation named `always`: Celophane's rings
turn in it. How our bosses should move, and how to film a move, is in
[docs/animation.md](../../docs/animation.md).

A hurt animation must not switch lights off and on, as fast weapons would make them flicker. The
mod keeps the glow from turning red with each hit. Animations blend in over 4 ticks and `hurt`
at once; `Look.blendTicks` has the value for each. A clip waits while it blends in, so its blow
lands that much later. A model with an empty bone `smooth_joins`, as
Celophane's, has each animation bent into the next instead ([how](../../docs/animation.md#how-the-game-joins-clips)),
and flinches to the end of `hurt`. A bone called `look` or `head_look`
that no animation moves turns toward the target. Sound keyframes make a footstep.

A box with a negative width is turned inside out. Light is drawn without the backs of faces, so a
slightly larger box of that kind that glows all over is a burning outline: `outline` in
`morwenna_beast.mjs`.

`.withEgg(shell, spots)` on its line in `entity/Bosses` puts a spawn egg of those colors in the
creative tab. It needs no files.

A new boss also needs a field in `BossConfig.Numbers`, its name in the language file and in the tag
`c:bosses`, a loot table, and a bag: `slop_loot_bag/<boss>.json`, its loot table and its look.

### What trails behind

`assets/slop_bosses/trails/<model>.json` names the hair, cloth and loose parts of a model that come after
its animations. The game of each player calculates it in the world for the picture, on top of the pose, at
60 steps a second whatever the frame rate. The server and the hits know nothing of it. See
[`aveline.json`](src/main/resources/assets/slop_bosses/trails/aveline.json); lengths are in blocks.

| Key | Meaning |
|---|---|
| `still` | Animations that begin so are shown as made, such as a fall that has to end on the ground. It hands over within 0.3 seconds. |
| `body` | Lines between two bones that nothing may come nearer to than `radius`, unless the animation does: the limbs, and what a warning is read from. Loose parts are drawn in to the first. |
| `chains` | Hair and cloth. `bones` lists the chains, each bone the parent of the next. `first` and `last` are the degrees by which the first and last joint may bend off the animation. |
| `floating` | Parts that hang on nothing. `reach` is how far off their place they get, `tilt` how many degrees they turn, `gather` how much a dash draws them in. |
| `swing` | `quick`: 10 is a heavy plate, 20 a flake. `damping`: at 1 nothing swings past, at 0.4 clearly. `air`: how much the way it is carried holds it back. |
| `stages` | The stages in which a group is to be seen. |

It begins anew after a teleport and when the boss was out of sight, and fades out between 96 and 112 blocks.
`trailing` in `config/slop_bosses_client.json` switches it off.

## Force fields

Places that pull, push or lift. Nothing in a normal world places one yet; only the command does.

The one that ships, `slop_bosses:doom`, is meant to hang 30 blocks above the ground:

| Zone | Where | What it does |
| --- | --- | --- |
| Pull | Up to 64 blocks to the side | Drags toward it. Walking against it is slow, sprinting is better |
| Grasp | Within 8 blocks to the side, at any height | Takes the ground away and draws up in a spiral. Only an ender pearl frees |
| Center | Within 3 blocks of it | Kills, through totems and rolls |

Behind obsidian, seen from the center, it has 40% of its strength.

| What | In a pull | When the ground is gone |
| --- | --- | --- |
| Elytra | Flies as usual, and drifts | Stops gliding |
| Wind charges, explosions, knockback | Throw as usual | No effect |
| Riding | Thrown off, and can't mount | The same |
| Levitation, slow falling | As usual, and drifts | No effect |
| Knockback resistance | Doesn't weaken a field | The same |
| Chorus fruit | As usual | Moves, but still held, unless the field says it frees |
| Ender pearl | As usual, and isn't pulled | Frees, if the field says so. No pearl is given |
| Slop Combat's roll | As usual, and drifts | Does nothing, unless the field says a dash frees. It protects from no center |
| Creative, spectator | Not touched | Not touched |

Fields add up, to at most 0.6 blocks a tick. They end with their time, their owner or the server,
and are not saved. Whoever had no ground when a field ends, or lets them go any way but a
teleport, or when they leave the game or the server stops, gets Slow Falling for 10 seconds.
Items aren't pulled, unless the field lists them.

`view_turning` in `config/slop_bosses_client.json` switches off that the view turns with the
spiral. The force stays.

### A field of your own

A data pack adds `data/<namespace>/force_field/<name>.json`. See
[`doom.json`](src/main/resources/data/slop_bosses/force_field/doom.json). A file with
a mistake is left out whole, and the log says why.

| Setting | Meaning |
| --- | --- |
| `duration_ticks` | How long it lasts |
| `zones` | Innermost first. The first one a place is in counts there |
| `affects` | Entity types and `#tags` of them; players if left out |
| `escapes` | What frees a held player: `by` `ender_pearl`, `chorus_fruit`, `dash`, `damage` (to the field's owner, `needs` so much) or `time` (held `needs` ticks), and for `free_ticks` after it nothing takes them again |
| `cover` | `blocks` of a tag between a place and the center leave `strength` of the field |

A zone has a `radius`, a `shape` (`sphere`, or `column` to measure sideways only), a `strength`
curve of `distance` and `speed` in blocks a tick, a `swirl` around the center, `control` (how much
of their own movement someone keeps; 0 takes the ground away), `flat` (only sideways), a
`direction` to carry along instead of toward the center, such as wind, and `kills` (a damage type).

A boss places one like this, in `io.github.virtuouz.slop.bosses.field`:

```java
ForceField doom =
        ForceFields.start(level, center, FieldTypes.get(id).orElseThrow(), boss, 300);
doom.holdsAnyone(); // hold back attacks
doom.setStrength(0.5); // carries half as far; where it kills stays
doom.end();
```

Other dashes than Slop Combat's roll call `ForceFields.dash(player)`.

A player's own game moves them, from what the server announces (`FieldMotion`). The server counts
how far they fall behind that, allowing for what walking, sprinting and jumping can undo, and moves
them there once it is more than 2 blocks. So a game that ignores a field gets no farther than the
best play without that could.

## Hit reactions

With Slop Combat a hit bends a follower's model. It moves the bones that the core's `MobRecoil`
knows by name: `head`, `top`, `torso`, `chest`, `abdomen`, `hips` and the arms. A model without
them stays as it is. Bosses keep their stagger.
