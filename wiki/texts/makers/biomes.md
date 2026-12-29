title: Biomes in a data pack
state: work
label: mod:biomes

A biome is a short list of parts: its ground, its shape, its growth, its mood, its life, its places and its location. Each part is a file that many biomes can share. The game gets an ordinary biome out of it, so its commands, tags and other mods know it.

### A biome
`data/<pack>/slop_biomes/biome/<name>.json` names the parts. Growth has two here, and the second is laid over the first.

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/biome/grey_wood.json}}

### A part
`ground/<name>.json` says what the land is made of. The other parts have folders of their own: `shape`, `growth`, `mood`, `life`, `places` and `location`.

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/ground/grey.json}}

### What the ground can say
Leave out what you don't need, and the land keeps what its dimension usually has there.

- `top` is the block you walk on, `below` what lies under it, and `rock` the inside: the walls of the Nether and the sides of the End's islands. Several blocks in `rock` become bands.
- `underside` is the Nether's ceiling and the bottom of the End's islands.
- `cliff`, `shore` and `under_water` are for steep land, for land level with the sea and for the bottom of lakes.
- `patches` strew other blocks: how much of the land (`share`), how large (`size`), as `spots` or `veins`, with a `sharp` or a `frayed` edge. Water makes pools, but only level with the sea.
- `above` changes the ground from a height up, such as snow on hilltops.

Sand and gravel never hang over a hole, as the lowest block becomes solid. Ores only grow in stone and its like, so `/slop_biomes check` warns if your rock takes them away.

### Basins, craters, plateaus and canyons
A rare land can have a `shape`. Each of its places in the normal Overworld then gets one landform, wholly inside that land.

- `profile` lists heights from the middle outward. `at` is the distance and `height` the blocks above or below the land around. It begins at 0 and ends at height 0.
- `terraces` is how high each terrace is. Half of each is a slope to walk on, half a level step.
- `stretch` makes it up to four times longer than wide, for a canyon.

Grey Moor lies in a basin of 28 blocks. Its floor may be below sea level and stays dry. Where the land has little room, the landform gets up to a quarter narrower. Where even that doesn't fit, the place stays the game's, so a large `size` in `location` helps. Use a new world to see it.

### Sky, fog, light and sound
The `mood` of Grey Wood gives it grey skies, falling ash and sounds from a soul sand valley. The colors, particles, sounds and music belong to the game's biome, so everyone gets them.

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/mood/grey.json}}

The `client` part adds three effects for players who also install Slop Biomes. Each strength goes from 0 to 1 and starts at 0.

- Positive `fog` brings the fog closer. Negative values down to -1 push it farther away. Red Steppe uses -0.75. Set `fog_top` to a height, as in the moor below, to let players climb out of it. It thins over the last 16 blocks.
- `darken` takes away a share of the sky's brightness.
- `pulse` dims the daylight and brings it back over eight seconds. At full strength the dip is 12 %. This only changes the picture.

Server mods can listen for `BiomeEvents.FIRST_VISIT`. It gives the player and biome once per player and biome ID in a world. Slop Titles handles its own cards, so the signal adds no announcement.

### Another biome from the same parts
Write `base` and only what is different. `null` takes something out: this moor has no trees and no creepers.

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/biome/grey_moor.json}}

### Trees, plants and rocks
A file in `thing/<name>.json` can describe a tree, rock, pool, patch of plants or small piece built by hand. This oak combines a crooked trunk, a flat crown and flared roots.

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/thing/grey_oak.json}}

Under a ceiling, keep trees within a reach of 16 blocks from the trunk so the game can check the entire crown against the roof. A short tree may fit where a tall one would be left out. Lamplight Grove uses a crooked trunk, a round crown and hanging fruit.

{{example mods/biomes/src/main/resources/data/slop_biomes/slop_biomes/thing/lamp_tree.json}}

In `growth.things`, raise `apart` to spread trees out or lower `share` to leave gaps. You can also grow things in groves or rows, on slopes or near water. Here the ferns favor the same spots as the boulders.

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/growth/old_trees.json#things}}

Try `/slop_biomes grow slop_biomes_example:grey_oak 42` in an open area with the example pack enabled. After editing the file, `/reload` updates the command. Restart the world to use the changes in new chunks.

### Who lives there
In `life`, give a list called `mobs` for all times and dimensions. Each of `day`, `night`, `nether` and `end` replaces that list where it applies. An empty list keeps ordinary spawns out. With neither list the game uses the mobs of plains, Nether wastes or End highlands.

Here is the day list from a test. The two monsters can appear in sunlight. The usual rules about light and ground still apply.

{{example mods/biomes/src/gametest/resources/data/slop_biomes_test/slop_biomes/life/residents.json#day}}

- `weight` counts among mobs of the same kind. The game draws a group, then tries to place between `min` and `max` of them.
- `limit` stops more of that mob from appearing in the chunk. `cost` lets nearby mobs use up a budget as in soul sand valleys.
- `animals` is the chance to try a group of animals when the chunk is made.
- With Mob Affixes, `elites` multiplies the chance of a tier. `families` multiplies it again for the entity ids it lists.

{{example mods/biomes/src/gametest/resources/data/slop_biomes_test/slop_biomes/life/residents.json#families}}

The optional `boss` is an entity id. Set it to `slop_bosses:bula` and [Bula](/bosses/bula/) favors this land when choosing where to appear. He can still come elsewhere and the chance of a visit stays the same. These preferences need no other mod to load.

### Which places stand there
With [Slop POI](/mods/poi/) and Slop Core 0.43.0 or newer, a biome can choose among the [places in a pack](/makers/places/). This test land keeps about four out of five suitable starts. Its house has two styles and the land rules out timber.

{{example testbed/src/gametest/places/data/slop_places_test/slop_biomes/biome/frost.json#places}}

- `chance` goes from 0 to 1. Leave it out to keep every suitable start.
- A nonempty `kinds` lists the allowed place ids. Each weight is divided by that place's rarity.
- `styles` multiplies the weights in the place's file. A style left out keeps its weight. If none are left, the place uses its own list.
- Weights in both maps go from 0 to 100. The strip by the walls takes the biome's top block where the ground meets the floor.

Leave out `places` to keep the old choices and ground. Both mods still work alone.

### Where it is
`location` has an entry for each dimension. `instead_of` names the game's biomes whose place it may take. Then there are two kinds:

- An ordinary biome has a `share`: 0.1 is a tenth of that land.
- A rare one has `every`: with 5000 there is one in each square of 5000 blocks. The moor above is such a one.

`size` is `small`, `medium` or `large`. Rivers, oceans, beaches and caves stay unless you name them.

In the End name `end_highlands`, `end_midlands` and `end_barrens` together, as every island has all three. With `small_end_islands` as well, the space between the islands belongs to your land too.

### A first one, step by step
1. In a world's folder, make `datapacks/my_biomes` with a `pack.mcmeta` whose pack format is 48.
2. Write `data/mine/slop_biomes/biome/rust_heath.json` in it, such as the wood above with blocks, colors and places of your own.
3. Name it in the tag `data/minecraft/tags/worldgen/biome/is_overworld.json`, with `"required": false`.
4. Start the world again. `/slop_biomes check` lists mistakes.
5. `/slop_biomes nearest mine:rust_heath` finds it. Click "Teleport", and you stand in it. `/slop_biomes here` says which file it is from.

The README of the mod has every file of this example.

### Trying it out
- `/slop_biomes map` draws where your biomes are, without making any land.
- `/slop_biomes check` lists every mistake, with the file and the field.
- `/slop_biomes list` says which biomes the world gets, and why not the others.
- `/fillbiome` puts a biome over land that is there already. That shows its sky, colors and mobs, but not its ground, shape and growth, as those are made with the land.
- Choose "Single Biome", then "Customize" to see the ground and growth everywhere. To see its `shape`, use the normal world type.

Files are read when the world starts. A biome with a mistake is left out, and the log says which field is wrong. Every field is in the README of the mod.
