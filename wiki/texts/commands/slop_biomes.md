title: Slop Biomes

For those who make [biomes](/makers/biomes/).

- `slop_biomes list`: Every biome from files, whether this world gets it and if not why, how much land it asks for, and in place of which of the game's biomes.
- `slop_biomes here`: The biome you stand in, the one the game had chosen there without us, and the file and data pack it comes from.
- `slop_biomes nearest`: Where the nearest land of one of our biomes is, with a place to click that takes you there. Name the biome after it, such as `slop_biomes nearest mine:rust_heath`. It looks 16384 blocks around you, and a number after the biome looks more or less far, up to 65536.
- `slop_biomes reload`: Only says that biomes can't be reloaded while a world runs. Start it again to take over changed files.
- `slop_biomes check`: Reads the files of all data packs again and lists what is wrong with them. After `/reload` it sees your latest changes.
- `slop_biomes grow`: Grows one thing here and can replace blocks. Try `slop_biomes grow slop_biomes_example:grey_oak` with the example pack enabled. Add a seed to repeat a shape on similar ground. Use `/reload` after editing its file.
- `slop_biomes map`: Draws the dimension you are in as a picture and says where the file is. Our biomes are bright and the game's dull. The chat lists how much land each of ours has and how far away the nearest is. It shows 8192 blocks across; a number after it, such as `slop_biomes map 65536`, shows more or less.
