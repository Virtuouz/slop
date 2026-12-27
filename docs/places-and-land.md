# When a place shapes the land

Proposal for a later issue. Today a place can choose a style and finish exposed ground
by its walls. Minecraft also smooths terrain for some structures. This proposal would
let a place ask for a change farther out, such as a hollow around a crypt.

## Keep the choice of site independent

The generator can answer biome queries before a structure starts. The place needs that
answer to choose a recipe and find a site. Asking the biome source to find nearby places
in turn would make both depend on an answer that doesn't exist yet.

In 1.21.1 the chunk steps in `ChunkPyramid` make structure starts and references before
writing the chunk's biomes, noise and surface. Keep the original biome map for site
selection, tags, spawns, maps and searches. Use a separate pass over confirmed starts
to change the shape or surface of new land.

## Proposed steps

1. A place file can request a radius, a height change and a falloff outside its footprint.
   Resolve them once after a plan succeeds. Save the footprint, floor, parameters, seed
   and format version with the start. Failed plans and old saves have no effect.
2. Include the reach in the start's reference box. Refuse effects beyond the eight chunks
   that `ChunkGenerator.createReferences` searches, measured from the start chunk.
   Never expand the pieces used by Minecraft's own terrain smoothing.
3. Through core, expose immutable descriptions from those references to the worker
   preparing a chunk. Read only starts the game has already made available. Never
   load a neighbor, look for a second site or depend on which chunk finished first.
4. Apply a bounded height change in the noise step, fading to zero at the rim. Keep the
   footprint and entrance clear. For overlapping effects use the strongest at each
   column, breaking ties by structure id and start coordinates. Let surface rules cover
   the result. Check water, caves and steep slopes before allowing a depression.
5. Save no changes to existing chunks. Missing providers or unknown versions leave
   the land alone. A change of biome identity would need its own design for consistency
   with commands, saved biomes and the site's original filters.

Compare a fixed region generated in opposite orders, on one and several workers, and
with a restart halfway through. Check overlapping starts, the eight-chunk limit, failed
plans, old worlds, removed packs, water leaks, access to the door and agreement with
`/locate`. Measure the extra cost with and without nearby starts.
