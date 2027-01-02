# Unreleased

- Scenes: things without rooms (`slop_poi:scene`), only on level and dry land. Three distances in the settings, for scenes,
  places and landmarks. A site on the surface can ask for good land around its walls too (`apron`).

- A road, a fence and things around the house (`outside.around`): carts, trees, towers, whatever a piece `outside` is built of.
- Furniture can say where a guard or a captive stands. Guards keep to their posts, and the others no longer climb the furniture.
- Any container of a piece can hold loot (`fill`), by theme: a kitchen's barrel has food, an armory's chest gear. With Slop Weapons
  there are weapons that fit.
- A room can need a piece (`needs`), and a piece can outlast every history (`keep`). `/slop_poi sites` says why land was turned down.
- Locked, hidden and one-way doors are really shut, in styles with `doors`. A place can have a key (`key`), which lies in a chest, hangs in a
  frame, or is carried or sold by somebody, and opens its doors and its vault.
- Rooms can take the space of a house that none of them has (`snug`).
- Styles can have sod over cellars that reach out from under the house (`sod`). Places without all these stay as they were.

- Clarify structure search and construction messages.

- Large places made of parts, up to 160 blocks wide: a `parts` file puts several buildings around a
  yard, with a wall one can walk on, towers, gate, wings beside and floors above and below each
  other, joined into one place. A castle, a village behind a palisade, a monastery.
- Room is made for such places in the land: of 9 positions the one with the fewest blocks to move is
  taken, hills are cut and hollows filled with uneven edges, caves are opened in the Nether and below
  ground, water and lava are closed off. They keep clear of other structures.
- Rooms can be higher than a storey. New conditions `top_floor` and `lowest_floor`.
- A plan names posts on wall walks, tower tops, at the gate and in the yard, for guards.
- Everybody inside a large place counts together with Slop Fortune, in the yard and on the walls too.
- Places without parts stay as they were for every seed.
- With Slop Fortune, everybody inside one of our places counts together, and stores have poorer finds than treasuries
  and hoards.
- With Slop Core 0.43.0 or newer, biomes can thin out places, limit their kinds, favor styles
  and supply the ground by the walls. Without preferences the same seeds give the same places.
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
- Data packs can choose `slop_poi:abandoned`, `slop_poi:burned` and `slop_poi:occupied`.
  The same house can have a leaking roof, a burned-out hearth or guards and stores. The planner
  walks the damaged rooms again. Old histories and unfinished places keep their old look.
- Abandoned houses keep their timbers. Plaster flakes off, moss follows the rain down the
  masonry, and vines and leaves hang below the eaves. A rafter can still span a roof gap.
- Naming a style or history in a review command now keeps the furniture and mob limit.
