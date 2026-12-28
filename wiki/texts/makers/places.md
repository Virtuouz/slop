title: Places in a data pack
state: work
label: mod:poi

A place is not a building but a recipe: which rooms it needs, how they hang together, and what it is built of. [The engine](/places/) draws a new plan from it every time.

{{diagram planner}}

### A kind of place
`data/<pack>/slop_poi/poi/<name>.json` puts it together, and says what land it needs.

{{example mods/poi/src/gametest/resources/data/slop_poi_test/slop_poi/poi/watchtower.json}}

### Where a place can stand
In `site.biomes` write biome ids or tags beginning with `#`. This house can stand in Rust or any biome in the cold tag. Include each biome in the structure's own tag too, such as `#slop_poi:has_place/surface`.

{{example testbed/src/gametest/places/data/slop_places_test/slop_poi/poi/house.json#site}}

With Slop Core 0.43.0 or newer, [a biome](/makers/biomes/) can also limit the places and favor a style. The biome at the center of the start chunk at sea level gives the first choices. The biome at the middle of the floor must allow the place too. It sets the chance, favors styles and supplies the ground by the walls.

### What it is for
`purpose/<name>.json` names the rooms it must have and those it may have, and how many.

{{example mods/poi/src/gametest/resources/data/slop_poi_test/slop_poi/purpose/watchtower.json}}

### A room and its rules
`room/<name>.json` says where the room may be. `requires` is never broken, and `prefers` only makes a spot more likely. This is a treasury: nobody walks through it, it lies deep, and the guards come first.

{{example mods/poi/src/test/resources/samples/room/treasury.json}}

### What it looks like
`style/<name>.json` says what a place is built of, and its `outside` how: walls, roofs, windows, and now and then something odd. Without it a place is a plain shell. This one belongs to a tall timber house:

{{example mods/poi/src/gametest/resources/outside/slop_poi/style/timber.json#outside}}

### What happened to it
In `histories`, choose from `slop_poi:abandoned`, `slop_poi:burned` and `slop_poi:occupied`. The engine furnishes the house and walks it before it does any damage. Then it walks the damaged rooms again. A player must still be able to reach every room and get out.

{{example mods/poi/src/test/resources/history/data/review/slop_poi/poi/house.json#histories}}

Here `review:whole` is the undamaged house from the picture pack. To make your own history, give it a `history/<name>.json` file. Keep the `kind` and change the severity, lights, mobs or loot. In a damaged house the history's lists take precedence over the room's when present and nonempty. A file without `kind` keeps the old behavior.

In the timber style above, white terracotta, packed mud and mud bricks act as plaster. On an abandoned house the plaster wears away in patches between the posts. A log from the style's `support` blocks can span a gap in the roof if both ends have something to rest on.

{{example mods/poi/src/main/resources/data/slop_poi/slop_poi/history/burned.json}}

### A large place of several buildings
A `parts` file puts buildings around a yard: a castle, a monastery, a village behind a palisade. Every part has a purpose of its own and is planned like a small place. Doors, stairs and the yard join them, and a player walks the whole before it is used. The place's own file names it in `parts`. These are the gate, longhouse and houses of a test village:

{{example mods/poi/src/test/resources/castle/data/test_castle/slop_poi/parts/village.json#parts}}

`place` says where a part lies: in the corners of the wall, in one side of it, in the yard, or beside, above or below another part. With `ground` as `slope` the yard follows the land, and each house stands at its own height.

Room is made in the land for such a place. The engine compares nine positions and takes the one with the fewest blocks to move. Beyond the limit in `land.most_moved` nothing is built. The structure has to name the place in `pois`.

### One plan of such a recipe
{{place keep}}

### Trying it out
- `/slop_poi grid` builds 25 of them side by side.
- `/slop_poi explain` says why the room around you is there.
- `/slop_poi check` finds rooms that never appear and rules that can't be met.

Files are read when the world starts. One with a mistake is left out, and the log says which field is wrong. The mod brings 20 rooms with furniture and chests, so a first place needs only a recipe. A guide for whole places is to come with the first finished ones.
