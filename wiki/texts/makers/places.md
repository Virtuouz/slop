title: Places in a data pack
state: work
label: mod:poi

A place is not a building but a recipe: which rooms it needs, how they hang together, and what it is built of. [The engine](/places/) draws a new plan from it every time.

{{diagram planner}}

### A kind of place
`data/<pack>/slop_poi/poi/<name>.json` puts it together, and says what land it needs.

{{example mods/poi/src/gametest/resources/data/slop_poi_test/slop_poi/poi/watchtower.json}}

### What it is for
`purpose/<name>.json` names the rooms it must have and those it may have, and how many.

{{example mods/poi/src/gametest/resources/data/slop_poi_test/slop_poi/purpose/watchtower.json}}

### A room and its rules
`room/<name>.json` says where the room may be. `requires` is never broken, and `prefers` only makes a spot more likely. This is a treasury: nobody walks through it, it lies deep, and the guards come first.

{{example mods/poi/src/test/resources/samples/room/treasury.json}}

### What it looks like
`style/<name>.json` says what a place is built of, and its `outside` how: walls, roofs, windows, and now and then something odd. Without it a place is a plain shell. This one belongs to a tall timber house:

{{example mods/poi/src/gametest/resources/outside/slop_poi/style/timber.json#outside}}

### One plan of such a recipe
{{place keep}}

### Trying it out
- `/slop_poi grid` builds 25 of them side by side.
- `/slop_poi explain` says why the room around you is there.
- `/slop_poi check` finds rooms that never appear and rules that can't be met.

Files are read when the world starts. One with a mistake is left out, and the log says which field is wrong. The mod brings 20 rooms with furniture and chests, so a first place needs only a recipe. A guide for whole places is to come with the first finished ones.
