# Slop POI

A generator for places (towers, crypts, outposts) that differ every time and still make sense, for
Minecraft 1.21.1 with Fabric. It is server side: players don't need it. It needs Fabric API and
nothing else, no Slop core and none of the other Slop mods.

**The mod ships no places yet, so nothing new appears in a world.** A data pack with `poi` files
gets places generated: walls, floors, doorways and stairs, rooms with furniture, chests and mobs in
them, and for a style that says so, supports, windows and roofs. The mod ships 20
[room types](#furnished-rooms) and three [histories](#historynamejson-what-happened-since) for such packs to use.

## Settings

`config/slop_poi.json`, read when the server starts and on `/reload`.

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true` | Generate places at all |
| `distance` | `24` | Average distance between places, in chunks |
| `scene_distance` | `12` | The same for scenes: small things without rooms, met often |
| `landmark_distance` | `72` | The same for landmarks: large and rare |
| `left_out` | `[]` | Ids of `poi` files that are never built |

They only affect what is generated from then on. Many spots stay empty, because the land or the biome doesn't suit
anything. Changing a distance moves the spots of places that
don't exist yet.

## Data pack files

In `data/<namespace>/slop_poi/`. They are read when the world starts; `/reload` doesn't read them
again. A file with a mistake is left out, the log says which file and field, and the rest keeps
working. Misspelled fields count as mistakes. Small examples of every kind are in
[the test data](src/gametest/resources/data/slop_poi_test).

Ids in a file can name other mods' rooms, blocks, mobs and loot tables. A file naming a block, mob
or loot table that doesn't exist is left out, and so is a place or purpose that lacks something it
can't do without. A missing style, history, optional or rare room is only dropped from its list.

Lists of choices look like `[{ "id": "...", "weight": 3 }]`; the weight is 1 if left out. Ranges
look like `{ "min": 1, "max": 3 }`. A size is `width`, `length` and `height` ranges, in blocks.

### `poi/<name>.json`: one kind of place

| Field | |
|---|---|
| `purpose` | A purpose |
| `styles`, `histories` | Choices, at least one |
| `site` | Where it may stand, see below |
| `size` | Size of the whole place; no more than 48 wide and long is used, 160 with `parts` |
| `floors` | Storeys besides the entrance's: `{ "up": {min, max}, "down": {min, max} }`, 0 to 16. A half left out is none. Without `floors`: up to 8 up, none down |
| `rarity` | 1 (default) is common; 4 is chosen a quarter as often |
| `max_mobs` | Most mobs placed in one place, 12 by default |
| `key` | The [key](#keys-and-vaults) of its locked doors and vaults |
| `snug` | `true` lets rooms grow into the space of the house that none has, and draws a layout again that still walls some off. Off by default, so that older places keep their plans |
| `storey` | Blocks from every floor to the next, 4 to 12, for a place whose rooms may reach through several floors: a room higher than that takes the floors above it too. Such a place may be 127 wide and long; wider than 48 it is a landmark and only comes if a structure names it. Without it every floor is as high as its rooms, 7 at most |
| `galleries` | `true` makes the corridors of a place below the ground three blocks wide, with a lantern now and then, where the rock has room for it |
| `way_out` | `true` gives a place below the ground a ladder from a room near the goal up to the land. Its iron hatch has the lever below, so it is a way back and no way in |
| `parts` | A [`parts` file](#partsnamejson-a-large-place-of-several-buildings), for a large place of several buildings. `purpose` is then only a name and `floors` isn't read: every part has its own |

#### `site`

`{ "kind": "slop_poi:surface" }` and, all optional:

| Field | Default | |
|---|---|---|
| `biomes` | all | Ids, or tags with `#`, of the biome at the middle of the floor |
| `dimensions` | all | Ids of dimensions |
| `min_y`, `max_y` | none | Lowest and highest floor |
| `spawn_distance` | 0 | Fewest blocks from where the world spawns (`/setworldspawn` changes nothing) |
| `apart` | 0 | Fewest blocks from any other chunk where a place is tried, built there or not |
| `settings` | | What only this kind reads |

The kinds say what the land has to be like, not which dimension it is:

| Kind | Stands | Settings (default) |
|---|---|---|
| `slop_poi:surface` | on flat enough ground, not by a cliff, not in deep water or lava; never where the dimension has a ceiling | `max_slope` (3): most blocks between the highest and lowest ground. `max_water` (1). `apron` (0): how many blocks around the walls the land has to be as good as under them, and no other structure may stand under it |
| `slop_poi:underground` | in the rock, without fluid, its ground being the land above | `min_depth` (8), `max_depth` (32): rock above it. `max_open` (0.1): share that may already be cave. `max_fluid` (0): share that may be water or lava, which the walls then keep out. `shaft` (false): the land above the way in has to be dry on one side. `below` (0): how many blocks of the place's height lie under the floor one comes in on, so that cellars are in rock too and the way down stays short |
| `slop_poi:below_ceiling` | on solid ground above the sea, with room below the ceiling, as in the Nether | `max_slope` (4). `roof_margin` (8): distance to the highest block of the ceiling |
| `slop_poi:floating_island` | on an island over the void, with ground all around | `max_slope` (4). `margin` (4): island around it. `thickness` (3) |

Another mod adds a kind with `SiteKinds.register(id, kind)` while the game starts; `SiteKind` says
what it has to do.

`SiteFinder.find` looks for room near a chunk. It only asks the chunk generator, so no chunk is
loaded or made, and the same seed, chunk and poi give the same answer. It tries 4 positions and
sizes, 16 below a ceiling (`SiteKind.tries`), and looks at columns about every 4 blocks, at most
400 in all, so a narrow crack between them can be missed. Where none of the poi's `biomes` is above
or below the middle of a position, no column is asked for. A column of the Overworld costs a few milliseconds. Minecraft carves its caves later: what stands underground has to close
its own walls. A height here is what the noise makes, before grass, trees and lakes.

### `parts/<name>.json`: a large place of several buildings

A castle, a village behind a palisade, a monastery: buildings around a yard, each planned like a
place of its own, joined by doors, stairs and the yard into one place with one main route. Left,
right, front and back are as seen by someone who stands before the way in. The
[test castle and the village](src/test/resources/castle) use most of it.

| Field | Default | |
|---|---|---|
| `storey` | 6 | Blocks from floor to floor, 4 to 12, the same in every part so that floors meet |
| `yard` | | `room`: the type of room it counts as. `ground`: `level` (default) cuts and fills the land to one height, `slope` lets the yard follow the land and gives each part its own height. `margin` (4): fewest blocks between a part and the yard's edge |
| `wall` | none | Around the yard. `walk`: the type of room the way along its top counts as; without it nobody gets up there. `storey` (1): the storey its top is level with. `thick` (5), at least 3 with a walk. A walk needs a level yard |
| `parts` | | By name, see below. A part comes after those it names |
| `joins` | none | More ways between two parts: `{ "from", "to", "mark": "open" / "secret" / "shortcut", "chance": 1 }`. Left out where no spot for one is found |
| `rules` | none | Room rules held against the map of the whole place, as in a purpose |
| `land` | | `most_moved` (400000): blocks that may be cut away and filled in; where it would take more the place isn't built. `headroom` (8): free height over the buildings. `rim` (14, at most 20): about how far out the land is shaped |
| `entrance`, `goal` | | The part with the way in, and the one whose goal is the place's |

A part:

| Field | Default | |
|---|---|---|
| `purpose` | | Its rooms and their shape. Its entrance is where the way from the other parts comes in |
| `size` | | `width` and `length` ranges, walls included |
| `floors` | one | As in a `poi` file |
| `place` | | `at`: `corners` (one in each corner of the wall), `wall` (on the `side` `front`, `left`, `right` or `back`), `yard`, `scatter` (anywhere in the yard), or `beside`, `above` or `below` the part named by `of`. `across` and `deep`, 0 to 1, say where in the yard, or along the other part. `storey`: which storey of the other part it is entered from. `from`: the part it is entered from, if not that one |
| `count` | 1 | Range, for `scatter` only |
| `like` | | Another part whose size it takes, for wings that match |
| `top` | | The type of room its flat roof counts as. Stairs lead up there |
| `look` | its name | The `kind` of its volume, for a builder to tell parts apart |

What lies under the open sky (yard, wall walk, tops) is a spot on the map with a room type, so
placement rules count it. Such rooms need a large `size` and enough `max_doors`. They get no
furniture. A room higher than a storey, such as a nave with `"height": { "min": 10, "max": 11 }`,
takes several storeys, and nothing lies over it on those.

A place of parts can't come from the mod's own structures: a structure has to name it in `pois`, and
its structure set says how often it is tried. See [Large places](#large-places).

Put the structure into the tag `slop_core:shared_place` too
(`data/slop_core/tags/worldgen/structure/shared_place.json`, no core needed). With Slop Fortune all
who are anywhere inside, yard and wall walks included, then count as one group for loot and mobs.
How good the finds of a room's loot table are is said in
`data/<namespace>/slop_fortune/rooms/<name>.json`, as in our own
[`chests.json`](src/main/resources/data/slop_poi/slop_fortune/rooms/chests.json).

### `purpose/<name>.json`: which rooms it needs

| Field | |
|---|---|
| `shape` | A shape |
| `rooms.required` | `[{ "id": ..., "count": 1 }]` |
| `rooms.optional`, `rooms.rare` | Choices |
| `room_count` | Range of rooms, 2 to 128 |
| `route_length` | Range of rooms on the main route, entrance and goal included |
| `branches`, `loops` | Ranges of side branches and of extra connections, none by default |
| `rules` | More rules for this purpose's places: `[{ "rooms": [...], "requires": [...], "prefers": [...] }]`. They add to a room's own and can't weaken them |

A purpose whose counts no map of its shape can have is left out.

### `shape/<name>.json`: how the rooms hang together

The mod has `slop_poi:line` (a tower), `slop_poi:hub` (an outpost with wings) and `slop_poi:net` (a
crypt). A data pack can add more or replace them.

| Field | Default | |
|---|---|---|
| `branch_length` | required | Range of rooms in one side branch |
| `branch_from` | `route` | `route`: any room of the main route but the goal. `hubs`: only hubs. `anywhere`: also other branches, though never their end |
| `doors` | 3 | Most connections of a room that isn't a hub |
| `hubs`, `hub_doors` | none, 5 | Range of rooms on the main route that may have more, and how many. `hubs` branches get as many hubs as they need |
| `max_depth` | 16 | Most steps from the entrance to any room |
| `loop_kinds` | all 1 | Weights of `open` (a second way), `shortcut` (opens from the inside) and `secret` (a hidden way) |
| `locks`, `secrets` | none | Ranges of locked doors and of side branches behind a hidden door. Fewer if no more fit |

No room has more than one shortcut.

An open second way never makes the main route a detour. A locked door can't be walked around,
except by a hidden way, and its key is always to be had before it.

### `room/<name>.json`: one type of room

| Field | |
|---|---|
| `category` | Required: `entrance`, `passage`, `living`, `service`, `storage`, `defense`, `sacred`, `ceremonial`, `treasure`, `prison` or `secret` |
| `size` | Inside the walls; 3 to 7 wide and long and 3 to 5 high by default |
| `pieces` | [Pieces](#piecenamejson-a-piece-of-furniture) by style, or `slop_poi:any` for all others: `{ "slop_poi:any": ["<piece>"] }`, the most important first |
| `needs` | Those of its pieces without which the room makes no sense. If one doesn't fit, the place is drawn again. With `keep` on the piece too it is in every plan |
| `inside` | [Loot, mobs, carpet and boss](#inside-a-room) |
| `form` | How a room of at least 7 by 7 is cut out of its box: `box` (default), `round`, `eight_sided`, `cross`, `nave` (a high middle between two rows of pillars) or `cave`. Doors and stairs always stay open, and every part of the floor hangs together. Left and burned places keep boxes |
| `count` | Fewest and most per place, either may be left out |
| `max_doors` | Most connections its spot may have, 3 by default. A hall has more |
| `requires` | List of conditions that are never broken |
| `prefers` | List of conditions, each with a `weight` |
| `lifts` | Rules of the category that don't hold for this room, by name |
| `joins` | Purposes this room adds itself to: `[{ "purpose": ..., "as": "optional", "weight": 1, "count": 1 }]`, `as` being `required`, `optional` or `rare` |

`joins` lets a data pack add a room to a purpose without copying its file. Rooms can also be
grouped with tags, in `data/<namespace>/tags/slop_poi/room/<name>.json`.

### Placement rules

An entry of `requires` is an object of conditions, such as `{ "dead_end": true }`; all have to
hold. An entry of `prefers` also has a `weight`: a spot where it holds is chosen `1 + weight` times
as often as one where nothing is preferred. Rooms are named by id or `#` tag.

| Condition | The spot |
|---|---|
| `zone: ["core"]` | is in one of these zones |
| `depth: {min, max}` | is this deep, 0 to 1 |
| `rooms_from_entrance: {min, max}` | is this many steps from the entrance |
| `doors: {min, max}` | has this many connections |
| `main_route`, `end_of_main_route`, `dead_end`, `in_loop`, `behind_lock`, `hidden`: true or false | is so, or isn't |
| `passed_through`: true or false | is on every way to some other room, or to none |
| `way_to_public`: true or false | is on every way to some room of the public zone, or to none |
| `next_to`, `not_next_to`: rooms | is connected to one of these, or to none |
| `near: {rooms, max}` | is at most `max` steps from one of these |
| `after`: rooms | is further from the entrance than one of these |
| `reached_through`: rooms | can't be reached without passing one of these |
| `not_reached_through`: rooms | can be reached without passing any of these |

A misspelled condition or a wrong value is a mistake of that file. Code adds conditions with
`Conditions.register`.

These are about the room itself, which the layout makes:

| Condition | The room |
|---|---|
| `floor: {min, max}` | is on one of these storeys; 0 is the entrance's, below it is negative |
| `area: {min, max}` | has this much floor, in blocks |
| `height: {min, max}` | is this high inside |
| `outer_wall`: true or false | has a wall with the open air beyond, or none; never below ground |
| `top_floor`: true or false | is on the highest storey the place has, or isn't. `lowest_floor` the same for the lowest |
| `largest_room`: true or false | has as much floor as any other, or less |

Rooms are chosen before the layout exists, so these don't count while they are chosen. The layout
then draws floors and sizes that keep them, checks them once more at the end, and if it can't, the
planner draws another map. A purpose's `rules` can use them like any other.

Every category brings rules, so that a room with nothing but a category ends up somewhere sensible:

| Name, for `lifts` | Categories | What it says |
|---|---|---|
| `entrance_only` | entrance | only at the entrance |
| `not_at_entrance` | sacred, ceremonial, treasure, prison | never in the entrance zone |
| `not_a_way_to_public` | living, treasure, prison | nobody walks through it to reach a public room |
| `hidden_only` | secret | only in a hidden spot |

### How rooms are chosen

- The rooms in `rooms.required`, and those with a `count.min`, have to be there and are never hidden.
- The other spots are filled from `rooms.optional`, by weight.
- A rare room of weight 1 is in one place of ten (weight 3 in three), if it fits.
- After each room, the search looks at what is still possible everywhere and goes on where there is
  least choice. A dead end takes it back a step. It tries at most 2000 rooms per map and 8 maps,
  and then there is no place. A rule in `requires` is never dropped.
- A room that could never be placed in a purpose is found when the files load: rules that leave no
  zone, a neighbor the purpose doesn't have, more needed rooms than it allows. If it has to be
  there, the purpose is left out, else only the room.
- A spot gets no more doors than some room of the purpose allows. Give a place with hubs enough
  halls (`max_doors`) to stand on them.

`/slop_poi explain` says why a room stands where it does, see [Review commands](#review-commands).

### `piece/<name>.json`: a piece of furniture

| Field | |
|---|---|
| `at` | Required: `wall`, `corner`, `middle`, `ceiling` or `floor` (anywhere; what a player steps over may lie before a door). `outside` is for the land [around a house](#around-the-house) |
| `structures` | Required: structure files, the best one first; the first that fits is used |
| `count` | Fewest and most of it in a room, one by default. Large rooms get more of a piece that allows more than one; in a place with a `storey` only a few more, up to double `max` at about 150 square blocks, so that halls stay open |
| `light` | `true` for a piece that is only there for the light; it is missing where the room is dark |
| `keep` | `true` for a piece that is there whatever happened to the place, such as a clue. Nothing takes it out of the way either |
| `fill` | Which of its containers hold something, see [Filled containers](#filled-containers) |

To make one, build it in the game and save it with a structure block, no wider, longer or higher
than 11 blocks:

- Build it **with its back to the north**: a `wall` piece has the wall on its north side, a
  `corner` piece walls to the north and west. It is turned to the wall it ends up at.
- Air and structure voids are nothing. The floor under it is not part of it, so save from the
  first block above the floor.
- A **chest** on the lowest layer is filled with the room's loot, one block of free floor in front
  of it. A **campfire** on the lowest layer is a fireplace.
- Build with oak, stone bricks, red wool (and red carpet, banners, beds) and lanterns. The red is
  built brown, and a style swaps all of them for its own, see below. Everything else stays as built.
- Other block entities keep no contents unless `fill` names them. Entities are not saved.
- A **structure block in data mode** says where somebody stands. Its text is `guard` or `captive`, then, if you like, the side it
  looks to (`north`, `east`, `west`; the front is the default) and a mob: `guard east minecraft:vindicator`.
- With the text `key` it is where the place's [key](#keys-and-vaults) may hang, in a frame: an empty block before the wall.

A structure block saves to `<world>/generated/<namespace>/structures/<name>.nbt`, which works in
that world right away (after a restart). For a data pack, copy it to
`data/<namespace>/structure/<name>.nbt`. The mod's own pieces are written by
[`tools/pieces.py`](tools/pieces.py).

### Inside a room

The `inside` of a room file, all optional:

| Field | |
|---|---|
| `loot` | `[{ "id": "<loot table>", "min_depth": 0, "weight": 1 }]`. Of the tables allowed at the room's depth, those asking for the most are used. A room's first chest gets the best; further ones only what asks for less. The goal and hidden rooms count as depth 1. Without a table the history's `loot` is used, and without any, no chest is placed. How good its finds are with Slop Fortune is in `data/<namespace>/slop_fortune/rooms` |
| `guards` | How many mobs, `{ "min": 0, "max": 0 }` |
| `mobs` | `[{ "id": ..., "weight": 1, "dimensions": [...] }]`, instead of the history's mobs |
| `carpet` | A block laid from the door to the first piece |
| `clear` | How many blocks inside each door nothing stands on, 1 to 3; one by default. More lets a small room be seen before one is in it |
| `boss` | `{ "id": ..., "width": 3, "length": 3, "height": 4, "anywhere": false }`, up to 15 each way, see below |
| `theme` | A [loot theme](#filled-containers), instead of `loot` and `small` |
| `small` | The loot table of filled barrels that name none |
| `captives` | Who is held where a piece has a place for a captive, written as `mobs` |

Guards fill the posts of the room's pieces first, and every post is manned as long as `max_mobs` allows. They stay there, come
back after a fight and look where the post looks. The others walk about, never over the furniture. The entrance gets no mobs but
those at its posts. Deeper rooms get theirs first, up to the place's `max_mobs`.

The first place for a captive always has somebody, each further one more often than not, and none where the place was left or burned.
Guards never go for a captive, nor a captive for them; players are free to open the bars.

The [history](#historynamejson-what-happened-since) can change the guards and loot.

Ways to doors, chests and stairs always stay free, and nothing shuts off a part of the floor.

### Filled containers

A chest on the floor always has loot. Everything else that holds items, such as a barrel, is empty unless its piece says more:

`"fill": [{ "block": "minecraft:barrel", "theme": "slop_poi:kitchen", "chance": 0.5, "most": 2 }]`

`chance` is for each of them (1 by default), `most` for one piece. With `table` it is a loot table instead of a theme. With neither
it is what the room has: its `small`, else what its chests have near the entrance, else the history's. At most three barrels of a room are
filled, only such as can be opened from the floor, and none of them takes the place of the room's one good chest. For a chest
`fill` says what is in it instead of the room's loot.

A theme is a file `loot_theme/<name>.json`: `{ "table": "<for a chest>", "small": "<for a barrel>" }`. The mod has `kitchen`, `armory`,
`barracks`, `study`, `chapel`, `prison`, `storeroom`, `toll`, `stable` and `workshop`, written by
[`tools/loot_themes.py`](tools/loot_themes.py). A pack may bring more or replace any of them.

The loot function `slop_poi:fitting` asks another mod for gear: `from` is its loot function, `registry` where its types are and
`types` which of them fit. Types that don't exist are passed over, and without the mod there is nothing, so our tables name weapons of
Slop Weapons and work without it. A name without a type counts too if there is a plain item of that name.

### Trial spawners

A `minecraft:trial_spawner` in a piece needs a `fill` that names a file `trial/<name>.json`:
`"fill": [{ "block": "minecraft:trial_spawner", "trial": "mypack:crypt/restless" }]`.

| Field | |
|---|---|
| `mobs` | `[{ "id": "minecraft:skeleton", "weight": 2 }]`, drawn anew for each |
| `total`, `more` | How many for one player (6), and for each further one (2) |
| `at_once` | How many of them at the same time (2) |
| `rewards` | Loot tables with weights. Each player who fought gets one of them, once |
| `pause` | Minutes until it can be fought again (30) |

An unknown mob or table is an error when the pack is read, and so is a spawner with full blocks on all four sides: it only brings
mobs to where it can see. Nobody has to touch one, so it may stand on a dais. In a place
that was left or burned there is none.

For a key as the reward use the loot function `slop_poi:key` with `"place": "<poi>"` on any item: it becomes the key of that place.

### Keys and vaults

`"key": { "name": "Toll Key", "lore": "Paid in full.", "item": "minecraft:trial_key", "held": [{ "id": "slop_poi:guard", "weight": 2 }] }`

Only `name` is required. The map of a place says in which room the key is; `held` says how: `slop_poi:chest` (in any of its containers),
`guard` (who carries and always drops it), `captive` (a villager sells it for emeralds, and buys bread) or `frame`. All four are possible without
`held`, and where a room has no place for one of them it is another. Places of the same file share their key.

The key opens and shuts the place's locked doors as often as one likes. It also fits a `minecraft:vault` in a piece whose
`fill` names a table: each player gets that loot once, for one key. `slop_poi:themes/vault` is such a table. A place with a vault or a locked
door but without a key, or whose key can't be reached, gets no plan.

### Boss slots

A room with a `boss` that is the goal of a place keeps that much floor free, and with `anywhere` every room of its kind
does, so a large place may have several. A room that can never be that large is an error. If it is too small,
it gets ordinary guards (at least two) and no slot. Nothing is spawned when the world is made. When
a player (not a spectator, not on peaceful) comes within 24 blocks, the mod asks who has that id
(another mod, through the Slop core's `BossSlots`):

- The boss is filled in once. That is saved with the world, and written to disk as soon as the
  boss is there, so a crash at that moment loses the boss rather than bringing it twice.
- While the answer is "not now" (such as a closed gate), three guards of the history's mobs stand
  there, once, and it is asked again after 10 seconds or later.
- If nobody has the id, the answer is "no", or the provider keeps failing, the guards are all.

Without the Slop core, or a history without mobs, this is just guards or nothing. The mod needs
neither.

### Furnished rooms

`slop_poi:throne_room`, `great_hall`, `mess_hall`, `kitchen`, `pantry`, `storeroom`, `armory`,
`barracks`, `bedroom`, `guard_room`, `gate`, `antechamber`, `lookout`, `shrine`, `ossuary`,
`burial_chamber`, `crypt_well`, `prison`, `treasury` and `hidden_vault`. They have pieces, loot
and mobs, but no placement rules beyond their category's: a purpose adds those with its `rules`.

Their chests use tables of the mod's own, `slop_poi:chests/...`, which roll a vanilla chest once,
so that what other mods add to vanilla chests turns up too.

### `style/<name>.json`: what it is built of

| Field | |
|---|---|
| `blocks` | Choices of blocks for each of `wall`, `base`, `trim`, `floor` and `roof`; more roles are allowed. For furniture: `wood` (planks, swaps all oak), `stone` (bricks, swaps stone bricks, stairs, slabs and walls), `cloth` (wool, swaps the red) and `light` (swaps lanterns); the first block of each counts |
| `roof_shapes`, `window_shapes` | Choices of shape names |
| `outside` | Optional, see below. Without it a place is a plain shell |
| `doors` | What is built where the plan has a locked, hidden or one-way door. Without it all of them are open doorways |

With `doors` a locked door is an iron one (`door` names another) that opens to the key and has a button inside; a one-way door has a
lever on its inner side, and a hidden one is behind one of the `paintings`, each one wide and two high. Without `paintings` the wall goes on there,
of the role `hidden` if the style has it, and is to be broken through. Players who break blocks get in anywhere; that is fine.

Roof shapes are `slop_poi:steep` (a gable), `cone` (a spire, only on a volume that is close to
square, else a gable), `parapet` (flat, with battlements) and `ruined` (fallen in from the ridge).
Window shapes are `slop_poi:slit`, `lancet`, `shutter`, `grate` and `none`.

#### `outside`

Everything in it is optional.

| Field | Default | |
|---|---|---|
| `walls.base` | 1 | Courses of `base` blocks at the foot, 0 to 3 |
| `walls.plinth` | true | A step around the foot |
| `walls.support` | `slop_poi:buttress` | Or `pilaster`, `timber` (posts and beams in the wall) or `none` |
| `walls.spacing` | 4 | About how far apart the supports are, 3 to 8 |
| `walls.cornice` | `slop_poi:corbels` | Or `ledge` or `none` |
| `roof.pitch` | 1 | Blocks up for each block in, 1 to 3 |
| `roof.overhang` | 1 | 0 to 2 |
| `roof.tower` | `roof_shapes` | Choices of roof shapes for towers |
| `windows` | | A window shape by room category or room id. Other rooms pick from `window_shapes`; treasure and secret rooms have none, defense rooms slits and prisons grates |
| `roof.turrets` | false | Turrets with spires hung on the corners of the larger parts, not on all of them |
| `roof.crest` | false | Spikes along the ridges |
| `roof.belfry` | true | A bell tower on the front of a low, wide hall, where nothing else stands up |
| `features` | none | `[{ "id": ..., "chance": 0.1, "purposes": [] }]` with `slop_poi:leaning_spire`, `broken_bridge` or `gibbet`. A place has at most one |
| `sod` | false | Covers cellars that reach out from under the house with the land's top block. Without it their ceiling lies bare |
| `around` | nothing | The road, fence and things [around the house](#around-the-house) |

Besides the roles above the outside knows `roof_stair`, `roof_slab`, `support`, `accent`,
`foundation`, `path`, `wall_stair`, `path_stair`, `rail`, `window`, `shutter`, `glow` (a block behind the
slots of turrets and bell towers; without it they stay dark), `chimney`, `smoke`,
`chain` and `light`. Each has a default.

#### Around the house

`outside.around`, every part optional. What is chosen is saved with the place, and everything follows the land.

| Field | |
|---|---|
| `road` | `{ "out": 6, "width": 3, "length": 24, "worn": 0.2, "blocks": [...] }`: crosses the path from the door, so many blocks before the house, fades out at both ends; `worn` is the share that is gone |
| `fence` | `{ "out": 5, "column": [...], "post": [...], "every": 4, "gaps": 0.1, "sides": ["front", "left", "right", "back"] }`: blocks from the ground up, a post at each corner and beside the way in |
| `things` | `[{ "piece": ..., "from": "front", "out": {min, max}, "along": {min, max}, "chance": 1, "turn": 0, "sink": 0, "drape": false }]`. `from` is a side of the house or `road`, or `over` for what stands over the stair down to a place below the ground: its middle five by five and the way out to its front stay free; `along` counts from the middle, to the right as one looks out. `drape` lets each column lie on its own ground, else the land is levelled under it |

A thing is a piece with `"at": "outside"`, up to 32 blocks in each direction, its front to the south. All its blocks stay as they are, apart from
the style's wood, stone, cloth and light. Posts and `fill` work in it too; both have to name the mob and the loot, as there is no room
to ask. Things that find no free, level and dry spot are missing.

Two roofs that meet: the taller part's walls win, and a lower roof stops against them. A side
building's ridge runs towards the wall it leans on. A chimney rises above every furniture marker
`slop_poi:fireplace`, and some upper living and ceremonial rooms get a balcony.

Surface places and floating islands are drawn after trees and the like, with a strip of two blocks
cut clear around their walls. When a new chunk is first complete, leaves and vines are also taken
off the doorway and the path.

A hall of one storey gets a low roof, never higher than its wall. A tall narrow part has a skirt of
roof at every storey and a gallery around the highest.

### `history/<name>.json`: what happened since

Put one or more of these in a place's `histories`, for example
`[{ "id": "slop_poi:abandoned" }, { "id": "slop_poi:occupied", "weight": 2 }]`.

| History | What a player finds |
|---|---|
| `slop_poi:abandoned` | A leak near a high eave, missing furniture, webs and growth creeping up the walls. Cave spiders and mineshaft loot |
| `slop_poi:burned` | A black patch spreading up from a fireplace, or from a low wall if there is none. The roof has fallen in and rubble lies below. Skeletons and ruined portal loot |
| `slop_poi:occupied` | The roof intact, lights burning. Each room beyond the entrance tries to fit a chest and at least one guard. Where the room gives no choice of its own, pillagers and vindicators, and barracks loot |

To write another, start with [one of the files](src/main/resources/data/slop_poi/slop_poi/history).

| Field | |
|---|---|
| `kind` | `abandoned`, `burned` or `occupied`. Without it, old packs and saved places keep the old pattern of breaks and missing lights |
| `damage` | Severity from 0 (default, none) to 1. An occupied house ignores it |
| `light` | Share of lights that burn, 0 to 1 (default) |
| `mobs`, `loot` | Choices of mobs and loot tables, empty by default. In a damaged place a nonempty list replaces the room's own. Otherwise the room chooses first |

A damaged room keeps at most one ordinary guard. The boss slot, guards in place of a boss,
`max_mobs` and the clear entrance still apply. Snow settles in the cold, sand in a desert. In
the Nether the growth is nether wart, water cauldrons are empty and no water falls in. A place
under rock keeps its shell closed.

An abandoned house keeps its timber frame. In a mild climate, patches of plaster come off
between the posts, exposing cobblestone and coarse dirt. Stone grows mossiest at the foot of
the wall and below the leak. Each side gets at most one solid moss block in the masonry.
Vines and pairs of leaves hang against the wall below the eaves. In the cold, desert and
Nether the walls weather to snow and andesite, sandstone, or nether wart and basalt.

Where both ends still rest on the roof, one rafter can survive across the gap. It uses the
style's `support` beam and leaves the sky clear above every opening in the ceiling.

The named histories start with the intact slope even for the `ruined` shape. The original
furniture decides where windows and balconies fit. The plan saves the fire or leak's source,
the climate at the middle of the floor, the openings and what remains in the rooms. To find
what is still attached, the builder draws the whole house in memory once when preparing it.
It follows touching blocks from the ground and removes detached parts. Each chunk gets the
same changes even if it is built first or after a restart.

## In the world

Places are a normal structure type, `slop_poi:place`. The mod has one structure for each kind of
site, `slop_poi:surface`, `slop_poi:underground`, `slop_poi:below_ceiling` and
`slop_poi:floating_island`, all in the
structure set `slop_poi:places`. So `/locate structure slop_poi:surface` finds the nearest one.
Where they may stand is set by the biome tags `#slop_poi:has_place/<kind>`. A structure with no
`poi` file for its kind is never looked for, and costs nothing.

A data pack can add structures of its own, such as one for a single place in certain biomes, and
needs its own structure set for them:

```json
{
  "type": "slop_poi:place",
  "site": "slop_poi:surface",
  "pois": ["mypack:watchtower"],
  "biomes": "#minecraft:is_taiga",
  "step": "surface_structures",
  "terrain_adaptation": "beard_thin",
  "spawn_overrides": {}
}
```

The set's `placement` can be `{ "type": "slop_poi:spread", "salt": <number> }`, which takes the
distance from the settings, or any of the game's. With `"tier": "scene"` or `"landmark"` it takes the distance of those.

Something without rooms is a scene, a structure of its own type. Its pieces come from a `template_pool` as in the game's
`minecraft:jigsaw`, but the land under and around all of it is looked at first, at ten spots near the middle of the
chunk, and nothing is built where it would hang over water or a slope or stand in a hillside:

```json
{
  "type": "slop_poi:scene",
  "start_pool": "mypack:last_table",
  "size": 1, "max_slope": 3, "max_water": 0, "apron": 4,
  "biomes": "#mypack:open_land",
  "step": "surface_structures", "terrain_adaptation": "beard_thin", "spawn_overrides": {}
}
```

The whole plan is made when a structure starts and is saved with the world, together with a copy of
its style and history. Each chunk then builds its own part. A place that was started is finished
the same way even if its data pack has changed or gone. A saved plan that can't be read is left as
it is, with a line in the log. A place may reach 8 chunks from where it starts.

Out of the box they are looked for in the Overworld (`surface`, `underground`), the Nether
(`below_ceiling`) and the outer End (`floating_island`). A structure searches for a site only where
its biomes are at the middle of the chunk, and for 3 of its places at most.

Inside are the rooms, walls all around every room, corridor and flight of stairs, open doorways,
straight stairs, spirals of slabs and ladders, and one block or mob for each marker. Cellars and
places below ground are closed on every side, so no water or lava runs in.

Around it, every style gets:

- footing from the floor down into the land, with stilts over deep drops,
- a path from the door, one block up or down at a step, until it meets the land. It cuts through
  what is higher and gets walls and a roof where water or lava is near,
- for a place below ground whose site has `"shaft": true`, a way down: a lined shaft with a stair
  before the door, and a ruined head on the land above. Without `shaft` the door ends in the rock.

The land is measured once, when the place is planned, and saved with it. It is what the chunk
generator foretells, without caves, trees or other structures, so the path's end goes on as buried
steps. A place saved before this has none of it and is finished as it was started.

In the package `world`, two parts are meant to be replaced, both named in `PoiWorld`: the planner,
with `PoiWorld.use`, and the `Builder` that turns a plan into blocks. A builder only writes to a
`Canvas`, which can't be read, so the order of chunks can't matter.

### Large places

A place with `parts` is up to 160 blocks wide and long. The game only builds 8 chunks out from the
start, and the shaped land around the place counts too: the widest ones fit only right at the start.

- The search compares 9 positions up to 24 blocks from the middle and several heights at each. The
  first one with few blocks to move is taken, else the one with the fewest. Beyond `most_moved`, in
  the wrong biome, with a third of it in water or where another structure will stand, there is none.
  It looks at 400 columns at most, 12 to 17 blocks apart, so it knows the land only roughly.
- Other structures are worked out as the game would, without a chunk. Only those with a
  `random_spread` or `slop_poi:spread` placement are seen: strongholds, which lie in rings, are not.
  Of two places of parts that would touch, one gives way.
- The land is shaped to the place: hills are cut away down to the yard under the open sky, and in
  the Nether or below ground a cave with an uneven roof is opened. Low ground is filled, over a deep
  drop with a thick floor on pillars, in the End with an island. Outside the wall the ground goes
  over into the land in an uneven slope of about `rim` blocks, more against a high hillside. What
  is filled in matches the biome in the middle of the place: nylium, soul soil, basalt, sand,
  grass. Around what was opened, water and lava become rock.
- Shaping looks only at the block it changes and at what was measured when the place was planned, so
  chunks can come in any order.

Use the step `top_layer_modification` for such a structure: later than everything else, so that no
tree, spring or ore vein is put into it. `terrain_adaptation` does nothing for it.

A style can give blocks for the roles `rampart` (the wall), `battlement` and `yard`. Without them
they are the style's `wall` for the first two, and the land's own soil.

### Biome preferences

[Slop Biomes](../biomes/README.md#places) can supply a `places` part through Slop Core
0.43.0 or newer. Both mods run alone. Without the core, a provider or preferences,
POI uses the original draws and leaves the strip by the walls alone.

- Before the site search the biome at the middle of the start chunk at sea level
  gives the list of allowed `poi` ids and their weights. A weight of 3 with rarity 2
  counts as 1.5. This draw is among places of the same kind of site.
- The biome at the middle of the actual floor must also allow the place. This matters
  at borders and underground. The structure's biome tag and `site.biomes` still apply.
  One roll from the world seed and start chunk decides the biome's `chance`. A retry
  in the same chunk gets the same roll. The spacing grid doesn't move.
- The floor biome adjusts the recipe's style weights. The planner keeps the same history
  draw. The saved plan also keeps the biome's top block for flat or cut ground up to
  two blocks outside the walls. Paths and supports go over it. Falling blocks use
  a stable substitute where available. With no suitable block, the ground stays as it is.
- Searches use the same generator. To see biome choices use `/place structure slop_poi:surface`
  where it qualifies. The review commands below use the recipe's own choices.

To compare the same house in two flat test dimensions, run from the repository root
with a screen or Xvfb.

```sh
./gradlew :testbed:runBossShots -Pshots="@$PWD/testbed/film/places.shots"
```

Look in `testbed/run/shots/screenshots` for `places_rust.png`, `places_frost.png`
and their `_edge` and `_path` views. Both use seed 1 and chunk (0, 0). Rust
qualifies by id and Frost by tag. The [proposal for shaping land](../../docs/places-and-land.md)
covers a later step.

## Review commands

For operators. A place is planned on a flat site at the height of your feet, ahead of you, whatever
land is there, and built by the builder that world generation uses. Its seed decides everything,
the side of the way in too.

| Command | |
|---|---|
| `/slop_poi place <poi> [seed] [style] [history]` | One place. Without a seed its way in faces you, and the seed is shown |
| `/slop_poi grid <poi> [style] [history]` | 25 of them in five rows, their ways in facing you. Cellars are under the ground |
| `/slop_poi explain` | In a room: which it is, why it is there and which rules keep it from other spots |
| `/slop_poi explain <poi> <seed> [style] [history]` | The same for every room of a seed's plan, or what each attempt ran into if there is none |
| `/slop_poi check [plans]` | Every place with 200 seeds, or as many as said: broken files, rules that can't be met, rooms that never appear, places without a plan for more than one seed in ten |
| `/slop_poi confirm` | Builds over ground that looks built up |
| `/slop_poi sites` | For each kind of place, how many spots of the land made since the start would do, and why the others were turned down |
| `/slop_poi cancel` | Stops placing; what was built stays |

A place of parts shapes the land around it as in a generated world, and only that is cleared. It is
put where you ask, however many blocks that moves and whatever other structure is there.

A preview measures the land as the world does, so it has the same foundation, path and way down,
foretold by the generator: what was since built or dug isn't seen.

The space above the floor of each site is cleared first, hills and trees too. If anything there
looks built up, nothing is changed until `confirm`, which waits a minute. Built up means any block
that isn't air, a fluid or in the block tag `#slop_poi:natural`, any block that keeps data (chest,
sign, spawner) and leaves a player placed. A house of dirt or logs passes as natural, and mobs, item frames and other entities aren't looked at.

`explain` works in places the world generated and in those the commands put there. It reads the
rules from the files as they are now. `check` works on its own thread; long answers are cut in the
chat and complete in the server's log. A plan the world failed to make stood on real ground, so its
seed isn't that of `explain <poi> <seed>`, which plans on a flat site.

Placing goes on a chunk per tick, one job at a time. It stops if the player who asked leaves or the
server stops, and leaves what it built.

### Four pictures of one house

Create a fresh **default superflat** world named `History` with commands enabled, then close it.
From the repository root, for that world in the testbed, copy the picture recipe and the existing
timber style. The recipe uses the mod's own furnished rooms.

```sh
pack=testbed/run/saves/History/datapacks/history
mkdir -p "$pack/data/review/slop_poi/style"
cp -R mods/poi/src/test/resources/history/. "$pack/"
cp mods/poi/src/gametest/resources/outside/slop_poi/style/timber.json "$pack/data/review/slop_poi/style/"
```

Reopen the world. Run the commands in order, waiting for the placed message after each
`place`. In this disposable world only, use `/slop_poi confirm` if asked. Seed 16 faces north.

```text
/gamemode spectator
/difficulty normal
/gamerule doDaylightCycle false
/gamerule doMobSpawning false
/weather clear
/time set 11500
/tp @s 0.5 -60 0.5 0 0
/slop_poi place review:house 16 review:timber review:whole
/tp @s 64.5 -60 0.5 0 0
/slop_poi place review:house 16 review:timber slop_poi:abandoned
/tp @s 128.5 -60 0.5 0 0
/slop_poi place review:house 16 review:timber slop_poi:burned
/tp @s 192.5 -60 0.5 0 0
/slop_poi place review:house 16 review:timber slop_poi:occupied
```

Hide the HUD and take one picture after each teleport, in the same order. For the close view
of the burn, follow the blackened wall down to the cold hearth.

```text
/tp @s -12.5 -48 -4.5 -30 21
/tp @s 51.5 -48 -4.5 -30 21
/tp @s 115.5 -48 -4.5 -30 21
/tp @s 179.5 -48 -4.5 -30 21
```

## `/slop_poi locate`

`/locate structure` stands still the whole server while it searches. For one of our places it stops
after 5 seconds and names the command below; where that happens and what a search costs is in
[Performance](../../docs/performance.md#searching-for-a-place).

`/slop_poi locate <structure>` (operators) takes the same names and tags, goes through the same
chunks in the same order and answers the same way, but searches on another thread. It says at once
that it is searching, and gives up after the same 100 rings. A new search replaces the last one of
whoever asked, and it ends when they leave.

A chunk that was saved is read. For any other, the search does what generating it would do, and
keeps nothing: no chunk is made. It can differ from `/locate` where

- a chunk was made and not yet saved, and the settings were changed since;
- another mod changes how the game generates or looks for structures;
- a structure set places them in rings, as strongholds are, which it leaves out.

With the Slop core the search is one of its jobs, without it the mod uses a thread of its own.

## The planner

A place of parts is planned by one step in place of `map`, `rooms` and `layout`: `ComposeStep` lets
each part be planned by the usual steps, puts the parts together with the front to the south, joins
them and turns the whole. Everything after it works on the one merged plan. What a plan has besides
its buildings is in `Plan.grounds()`: the `open` spots with the height of feet in each column, the
`walls`, the `parts` with their names, boxes and spots of the map, and the `posts`: places to stand
at (`wall_walk`, `tower_top`, `gate`, `yard`) with the side they look to, for whoever puts guards
there.

The package `planner` uses no Minecraft class, and a test keeps it so. A `Planner` is a list of
steps. It takes a `Recipe` (everything about one kind of place), a `Site` and a seed, and returns a
`Plan` or the reason why there is none. The same three give the same plan.

- A step names what it reads and writes (`Key`), and can touch nothing else.
- Each step gets its own random numbers from the seed, so changing one doesn't reshuffle the others.
- `replace` and `after` make a planner with another or an additional step.
- A step that fails makes the planner try again with new numbers, 32 times in all. A step can name
  an earlier step to go back to first (`redoFrom`).
- `Plan.CODEC` saves and loads a plan, with a version number.

The steps so far:

- `theme` chooses the style and history.
- `map` draws the room map and works out the facts about each of its spots.
- `rooms` gives every spot a room.
- `layout` makes floors, stairs, rooms and doors of them.
- `furnish` fills the rooms: a marker for every block of furniture, chest and mob. A saved place
  so needs no piece files any more.
- `walk` checks that a player gets through, see [The walk](#the-walk).
- `history` damages the walked house and runs the walk again. Ceiling holes are openings and
  rubble on the floor counts as solid furniture. If the walk fails, the rubble comes out and
  the walk runs again. If it still fails, the planner tries again.

### Layout

`x` and `z` count from the site's corner, `y` from the floor block of the entrance's storey. Rooms
are boxes of air; walls, floors and ceilings are what is left between them.

- Above ground the place is one large part (a tower or a hall) and up to two side buildings: the
  `volumes`. Below ground, and in cellars, there is no outer shape.
- Stairs are reserved first. Flights that share a stairwell stand on top of each other. They are
  straight, spiral or a ladder; see `Stairs`.
- Rooms sit on a grid of two blocks, so that walls line up, and grow into what is left over.
- Every connection of the map is a door (with a corridor if the rooms share no wall) or a flight of
  stairs, with the map's mark, and there are no other openings but the way in (`Opening` of kind
  `doorway`), on the side the site's entrance faces.
- The search is limited. If a map doesn't fit, the reason names the spot and floor, and the planner
  draws another map.

`LayoutText.draw` shows a plan's floors as text. `:mods:poi:test -PlayoutPictures=<folder>` draws
pictures of a few sample places.

A place of very many rooms (48 or more) gets looser rules: corridors up to 24 blocks, no reward for packing rooms tightly, loops
only between rooms that are near each other on the map and fewer of them with each try, and 128 tries. 72 to 88 rooms on five
floors plan in about a second; see `docs/performance.md`.

### Pictures without the game

`./gradlew :mods:poi:poiPictures` draws the room map and floor plans of a few seeds of every place,
the rooms in the colors of their zones. It takes `-Pout=<folder>` (default
`mods/poi/build/poi-pictures`), `-Pdata=<data pack folder>` (default: three sample places),
`-Ppoi=<id>` and `-Pseeds=<how many>` (default 3). Without the game every block, mob and loot table
of a data pack is taken to exist, and only the mod's own steps, conditions and kinds of site are
known.

### Checking a pack without the game

```
./gradlew :mods:poi:poiCheck -Pdata=<data pack folder> -Pseeds=1000
```

reads the pack over the mod's own files, with furniture and with the blocks and mobs that exist, plans every place of the
pack and says how it went: plans and time, and for each room's furniture how often it was placed and was still there
after the history. `-Ppoi=<id>` takes one place, `-Pseed=<n>` one seed with all its attempts and what `explain` says,
`-Ppictures=<n>` draws the first plans: map, floors, and the built blocks from outside and cut open, in map colors without
light. Each finding is a line of JSON, also in `findings.jsonl` beside `numbers.json` in `-Pout` (default
`mods/poi/build/poi-check`). It ends with 0 if there is no error, 1 if there is, and 2 if the tool itself failed.

| Code | |
|---|---|
| `R-101` | A file names something that doesn't exist |
| `R-102` | A place can't be built at all |
| `R-103` | A piece or its structure can't be read |
| `R-104` | A file can't be read |
| `P-101` | Seeds without a plan, with the reason that came most often. An error above 1 in 10, else a warning |
| `D-101` | A clue of the brief is missing from some plans, and the step that lost it |
| `L-101` | Floor inside the house that belongs to no room and is walled off |
| `D-201` | Warning: the plan has hidden, locked or one way doors, and its style has no `doors`: they are built as open doorways |

What it can't see: the land, other mods' blocks, and whether a room looks like anything.

### Families of places from a source

A family is a folder with `brief.json` (what it is meant to be), `family.py` (its source), and the data pack `pack` with
`manifest.json` that `python3 tools/poi/build.py <name>` writes from it. `tools/poi/poi_kit.py` has one call for each kind of file,
`tools/poi/illagers.py` rooms that any family may use. The families are in
[Slop Places](../places/README.md). `poiCheck` holds a pack against the `brief.json` beside it. `testbed/film/atlas.py` takes pictures in the game.

| Code of the kit | |
|---|---|
| `K-201` | The brief has a newer `schema` than the kit knows |
| `K-202` | Two calls write the same file |
| `K-203` | A piece is larger than 11 blocks in a direction |
| `K-204` | A file of the pack was changed by hand. Move the change to the source, or delete the file |
| `K-205` | A scene of `size` 0 would build nothing and say nothing |
| `K-206` | A scene's biomes hold rivers, where it would stand on water |
| `K-208` | A style has gravel or sand, which falls into a cellar that the path crosses |
| `K-209` | A thing is closer to its house than 2 blocks, where nothing is ever put |
| `K-207` | `--check`: the pack isn't what the source gives |

### The walk

The walk step lets a player walk the finished plan block by block (`Walkthrough`), knowing it only
by its records. A plan is kept only if

- every room and the goal are reached from the way in without a fall that hurts, locked parts only
  after their key and shortcuts from their own side; a hidden way is never the only one to a room
  that the map reaches otherwise,
- no spot a player can get or fall into is one that can't be left, with or without finding the
  hidden ways,
- every chest can be reached and nothing stands on it or before it, mobs have room,
- no furniture is in or before a doorway or an end of stairs.

A player jumps one block up and falls up to 3 without harm. A chest and a piece of furniture are one
solid block each, but `slop_poi:fence` can't be jumped, and `slop_poi:water` and `slop_poi:lava` are
what they say. An `Opening` of kind `window` is shut, every other kind open. Damage that is not
written as an opening is not seen by the walk. The named histories cut through room ceilings
only where they are directly under the roof, away from stairwells. A spiral stair counts as climbable all round its post, since the
plan doesn't say how it winds.

If the walk fails, up to 3 pieces of furniture are taken out. If that doesn't help, the layout is
drawn again on the same map, then a new map. Chests, mobs and bosses are never taken out.
`-PwalkPlans=10000` walks that many plans of each sample recipe in the unit tests and prints how
many attempts they took and how long.

`./gradlew :mods:poi:test --tests '*HistoryTest.walksDamagedHouses' -PdamagePlans=10000`
walks 10,000 furnished houses in all, half burned, half abandoned, and prints the time.
The usual run checks 200. `WeatheringTest` also checks the drawn blocks, where the walls wear,
what supports the plants and rafters, and chunk order across a save and load.

### Facts about each spot

`SpotFacts`, measured from the entrance and never by floor: the zone, the depth from 0 at the
entrance to 1 at the goal, the fewest rooms from the entrance, the spots every way there passes
through, the neighbors, and whether it is on the main route, a dead end, part of a loop, behind a
lock or hidden. Shortcuts and hidden ways don't count as a way there, except the hidden way into a
spot that has no other.

The zones are `entrance`, `public` below a depth of 0.4, `core` and `private`. `core` is a depth of
0.7 or more on the main route, or one connection from the goal (shortcuts don't count). Every other
spot is `private`, also a deep one at the end of a side branch.

`MapText.draw` shows a map as text. `:mods:poi:test -Pmaps` prints one of each shape, and the
places of the sample recipes with their reasons:

```
0* entrance 0.00
`- 1* public 0.25
   |- [locked, key in 1] 2* private 0.50
   |  `- 3* core 0.75
   |     |- 4* core 1.00
   |     `- 5 private 1.00
   `- [hidden] 6 private 0.50
+ 5 - 0 [shortcut from 5]
```
