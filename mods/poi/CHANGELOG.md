# Unreleased

- The base of the POI engine: data pack files for places, purposes, rooms, styles and histories,
  settings in `config/slop_poi.json` and the room map: entrance, main route, side
  branches, loops, hidden doors and locks, in the shapes of a line, a hub or a net.
- Rooms get their places on the map by placement rules. Nothing is generated in the world yet.
- The layout step: floors up, down or both, stairwells, rooms within their sizes, doors, corridors
  and an outer shape above ground. New conditions about a room's floor, area, height, outer wall and
  being the largest.
