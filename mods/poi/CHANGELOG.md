# Unreleased

- The base of the POI engine: data pack files for places, purposes, rooms, styles and histories,
  settings in `config/slop_poi.json` and the room map: entrance, main route, side
  branches, loops, hidden doors and locks, in the shapes of a line, a hub or a net.
- Rooms get their places on the map by placement rules.
- Places are built in the world, chunk by chunk, from a plan saved with the world. `/locate` finds
  them, and the settings `enabled`, `distance` and `left_out` work. The mod ships no places yet.
