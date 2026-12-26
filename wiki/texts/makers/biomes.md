title: Biomes in a data pack
state: work
label: mod:biomes

A biome is a short list of parts: its ground, its growth, its mood and its life. Each part is a file that many biomes can share. The game gets an ordinary biome out of it, so its commands, tags and other mods know it.

### A biome
`data/<pack>/slop_biomes/biome/<name>.json` names the parts. Growth has two here, and the second is laid over the first.

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/biome/grey_wood.json}}

### A part
`ground/<name>.json` says what the land is made of. The other parts have folders of their own: `growth`, `mood` and `life`.

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/ground/grey.json}}

### Another biome from the same parts
Write `base` and only what is different. `null` takes something out: this moor has no trees and no creepers.

{{example mods/biomes/src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/biome/grey_moor.json}}

### Trying it out
- `/slop_biomes check` lists every mistake, with the file and the field.
- `/fillbiome` puts a biome over land that is there already. That shows its sky, colors and mobs, but not its ground and growth, as those are made with the land.
- For all of it, make a world of nothing else: choose the world type "Single Biome", then "Customize".

Files are read when the world starts. A biome with a mistake is left out, and the log says which field is wrong. Every field is in the README of the mod.
