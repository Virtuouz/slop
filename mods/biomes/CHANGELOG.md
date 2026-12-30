# Unreleased

- Use “custom biomes” in biome checks and explain when file changes take effect.

- Look for the Wingwood in new Overworld terrain. Cherry trunks carry four wings with glowing
  eyes above a dry, terraced basin. Fallen wings form ramps on the slopes.
- The Wingwood can use the six plants of Slop Blocks when installed. Files in `with_blocks`
  can change patches and add plants to the bark and underside of a tree when their blocks exist.
  Flowers grow in dense beds with Coiltongue in the middle. Shelves and pods grow in groups.
  Their light overlaps, leaving dark ground for monsters between the beds.
  The basins are farther apart to keep the Wingwood near 1% of dry land.
- New Nether land can have Red Steppe, open ground with fallen stems and hoglin herds,
  or Lamplight Grove, a wood lit by shroomlights where piglins spawn and ghasts don't.
- With client effects on, you can see farther across Red Steppe than in crimson forest.
  Pack makers can use negative `mood.client.fog` down to -1 to thin the fog.
- Under a ceiling, trees with a reach of up to 16 blocks check the roof and fluid level
  across their whole shape, including hanging strands.

- Straight Orchard, Greybeard Wood and Barrel Plain grow in new Overworld terrain. Plains
  villages can start in the Orchard and savanna villages on the Plain. Hanging bee nests
  now start with two bees.

- Thawline and Blackwater Fen appear in new Overworld terrain. Look for taiga villages
  among the last snow and cold frogs by the dark pools.
- Ordinary biomes can set `shares` beside `share` to ask for less or more of a particular
  biome, as these two do where they share taiga with Rustwood.

- A rare land can have a `shape` in the normal Overworld: a basin, crater, plateau or short canyon,
  with terraces if you like. It stays dry below sea level. Grey Moor of the example pack lies in a
  basin of 28 blocks.
- `mood.particles` with a mistake are left out, as the log says, even if a part of them could be read.
- Optional `shape.raise` in the normal Overworld. The example pack tries higher ground in Grey
  Wood and lower ground in Grey Moor, fading back inside their borders. Use
  `runBiomeTimes -PshapeTimes` to compare the same lands with and without the change.
- New Overworld land can have Rustwood, an open autumn oak wood with fallen trunks, foxes
  and wolves, or Sleepers' Heath, a treeless heath with dull violet grass, mossy boulders,
  sheep, horses and plains villages. Both use the game's blocks and colors.
- Pack makers can join rounded rock shapes into a ridge, round the edges with slabs, grow
  long narrow patches of plants in a chosen direction and limit the depth of leaf cushions.

- The optional `places` part sets the chance, kinds and preferred styles of generated places.
  Slop POI can use the biome's ground at their edges through Slop Core 0.43.0 or newer.
- Players can install the mod for thicker or low fog, a darker sky and a slow pulse of daylight
  in biomes with `mood.client`. The effects fade across borders and stop with an active Iris shader
  pack or when disabled in `slop_biomes_client.json`. "Hide Lightning Flashes" stops the pulse.
- Grey Wood and Grey Moor show the extra effects and have ambient sounds. The game's biome colors,
  particles, sounds and music still reach everyone.
- A Fabric event, `BiomeEvents.FIRST_VISIT`, tells server mods when a player first enters a biome.
  Visits survive death and restarts.
- The picture tool accepts `biome_client off` and `biome_client on` for pictures of the same land.
- `life` has separate day, night, Nether and End lists and a per-mob chunk limit. Without a list
  the biome gets the usual mobs of its dimension. Use `"mobs": {}` for empty land.
- Biomes can favor elite families and boss arrival sites through Slop Core 0.37.0 when present.
  Biomes still runs on its own.
- Biomes from data pack files: a biome names its ground, growth, mood and life, and parts can be
  shared, laid over each other and changed in single points.
- What grows is put into one order for all biomes, so the game never stops with "Feature order cycle
  found" because of them.
- A file with a mistake is left out and named in the log. `/slop_biomes check` lists the same.
- Data packs can build trees, plants, rocks, pools and small pieces from shared parts.
  `growth.things` controls spacing, groves, rows and the ground each needs.
- `/slop_biomes grow <thing> [seed]` tries one in the world after `/reload`.
  `/slop_biomes check` reports missing parts and warns about dense growth.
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
- `/slop_biomes list`, `here` and `nearest <biome>`, the last with a place to click that teleports
  there. It searches beside the world, without making land.
- `/slop_biomes reload` says that biomes can't be reloaded while a world runs, and so does the log
  after `/reload`.
- For makers: pictures of a biome from fixed spots with the project's picture tool
  (`-Pbiome=<id>`), the time a chunk takes with and without each biome
  (`runBiomeTimes`), and a guide from nothing to standing in a new biome.
