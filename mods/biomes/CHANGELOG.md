# Unreleased

- Biomes from data pack files: a biome names its ground, growth, mood and life, and parts can be
  shared, laid over each other and changed in single points.
- What grows is put into one order for all biomes, so the game never stops with "Feature order cycle
  found" because of them.
- A file with a mistake is left out and named in the log. `/slop_biomes check` lists the same.
- Trees, plants, rocks, pools and small pieces from files: trunk, crown, roots and what hangs from
  them can be mixed, in any block. A biome says how close they stand, in groves or rows, on slopes, by
  water or beside each other.
- They are always whole: never cut at the edge of a chunk, over a hole or in a building.
- `/slop_biomes grow <thing> [seed]` puts one where you stand.
- An example pack with two biomes and a world type for each, switched off.
- The ground of a biome: top, layers below, rock, cliffs, shores, the bottom of lakes, the Nether's
  ceiling and the underside of the End's islands, each with depths or bands, and other ground from a
  height up.
- Patches in the ground by share and size, as spots or veins, with sharp or frayed edges, and pools
  level with the sea.
- Where our land meets another, the grounds reach into each other instead of ending in a line.
- Sand and gravel of our ground never hang over holes, and caves go through any block of it.
- `/slop_biomes check` names blocks that can't be ground, and warns about ground that hurts and rock
  that takes ores away.
- Biomes have a place in ordinary worlds: the part `location` says in which dimensions, instead of
  which of the game's biomes, and how much of that land or, for rare ones, one in how many blocks.
- At least 60 % of every kind of land stays the game's, however many biomes there are. Rare ones have
  a part of their own. Rivers, oceans, beaches, caves and the middle of the End stay.
- Trees and ores in the game's own biomes are where they would be without the mod.
- `/slop_biomes check` warns about biomes that take only parts of the End's islands.
- `/slop_biomes map` draws a dimension as a picture and lists the shares.
- The log says when a world's map changed because biomes or settings did.
- The settings `enabled`, `common`, `left_out`, `at_most`, `rare_at_most` and `dimensions`, read when
  the server starts.
