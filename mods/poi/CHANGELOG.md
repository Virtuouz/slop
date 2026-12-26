# Unreleased

- The base of the POI engine: data pack files for places, purposes, rooms, styles and histories,
  settings in `config/slop_poi.json` and the room map: entrance, main route, side
  branches, loops, hidden doors and locks, in the shapes of a line, a hub or a net.
- Rooms get their places on the map by placement rules.
- The layout step: floors up, down or both, stairwells, rooms within their sizes, doors, corridors
  and an outer shape above ground. New conditions about a room's floor, area, height, outer wall and
  being the largest.
- The walk step: a player walks every plan block by block before it is used. Furniture in the way is
  taken out, and a plan that still doesn't work is drawn again.
- Places are built in the world, chunk by chunk, from a plan saved with the world. `/locate` finds
  them, and the settings `enabled`, `distance` and `left_out` work. The mod ships no places yet.
- Review commands for operators: `/slop_poi place` puts one place in the world and `/slop_poi grid`
  25 variations side by side. `explain` says why a room is where it is, or why a seed gives no plan,
  and `check` tries every file with many seeds. `gradlew :mods:poi:poiPictures` draws room maps and
  floor plans without the game.
- `/slop_poi locate <structure>` finds the same places as `/locate` without stopping the server.
- Places for certain `biomes` are found many times faster, as a spot in the wrong biome is turned
  down before its land is looked at. So is a crypt with a way up where the land is under water.
- `/locate structure` stops after 5 seconds if it looks for one of our places, and names
  `/slop_poi locate`.
- Below a ceiling, as in the Nether, 16 positions near a spot are tried instead of 4, so a seed gets
  about twice as many places there. With several kinds of place for the Nether, a spot that had one
  can now have another. In the other dimensions every seed keeps its places.
