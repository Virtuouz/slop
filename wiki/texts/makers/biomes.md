title: Biomes in a data pack
state: work
label: mod:biomes

A biome is a short list of parts: its ground, its growth, its mood, its life and its location. Each part is a file that many biomes can share. The game gets an ordinary biome out of it, so its commands, tags and other mods know it.

### A biome
`data/<pack>/slop_biomes/biome/<name>.json` names the parts. Growth has two here, and the second is laid over the first.

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/biome/grey_wood.json}}

### A part
`ground/<name>.json` says what the land is made of. The other parts have folders of their own: `growth`, `mood` and `life`.

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/ground/grey.json}}

### What the ground can say
Leave out what you don't need, and the land keeps what its dimension usually has there.

- `top` is the block you walk on, `below` what lies under it, and `rock` the inside: the walls of the Nether and the sides of the End's islands. Several blocks in `rock` become bands.
- `underside` is the Nether's ceiling and the bottom of the End's islands.
- `cliff`, `shore` and `under_water` are for steep land, for land level with the sea and for the bottom of lakes.
- `patches` strew other blocks: how much of the land (`share`), how large (`size`), as `spots` or `veins`, with a `sharp` or a `frayed` edge. Water makes pools, but only level with the sea.
- `above` changes the ground from a height up, such as snow on hilltops.

Sand and gravel never hang over a hole, as the lowest block becomes solid. Ores only grow in stone and its like, so `/slop_biomes check` warns if your rock takes them away.

### Another biome from the same parts
Write `base` and only what is different. `null` takes something out: this moor has no trees and no creepers.

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/biome/grey_moor.json}}

### Trees, plants and rocks
`thing/<name>.json` is one tree, rock, pool, patch of plants or small wall. It is put together from shapes the mod brings: a trunk, a crown, roots and what hangs down. This is a whole tree, and no two of it are alike:

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/thing/grey_oak.json}}

In the growth of a biome, `things` says how they stand: `apart` is how close the places are and `share` how many of them are taken. They can also stand in groves or rows, only on slopes, by water, or beside another thing.

`/slop_biomes grow <thing>` puts one where you stand. After a change, `/reload` is enough.

### Where it is
`location` has an entry for each dimension. `instead_of` names the game's biomes whose place it may take. Then there are two kinds:

- An ordinary biome has a `share`: 0.1 is a tenth of that land.
- A rare one has `every`: with 5000 there is one in each square of 5000 blocks. The moor above is such a one.

`size` is `small`, `medium` or `large`. Rivers, oceans, beaches and caves stay unless you name them.

In the End name `end_highlands`, `end_midlands` and `end_barrens` together, as every island has all three. With `small_end_islands` as well, the space between the islands belongs to your land too.

### Trying it out
- `/slop_biomes map` draws where your biomes are, without making any land.
- `/slop_biomes check` lists every mistake, with the file and the field.
- `/fillbiome` puts a biome over land that is there already. That shows its sky, colors and mobs, but not its ground and growth, as those are made with the land.
- For all of it, make a world of nothing else: choose the world type "Single Biome", then "Customize".

Files are read when the world starts. A biome with a mistake is left out, and the log says which field is wrong. Every field is in the README of the mod.
