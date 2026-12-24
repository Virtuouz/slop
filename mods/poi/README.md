# Slop POI

A generator for places (towers, crypts, outposts) that differ every time and still make sense, for
Minecraft 1.21.1 with Fabric. It is server side: players don't need it. It needs Fabric API and
nothing else, no Slop core and none of the other Slop mods.

**Nothing is generated in the world yet.** So far there are the data pack files, the settings and
the base of the planner.

## Settings

`config/slop_poi.json`, read when the server starts and on `/reload`.

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true` | Generate places at all |
| `distance` | `24` | Average distance between places, in chunks |
| `left_out` | `[]` | Ids of `poi` files that are never built |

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
| `site` | `{ "kind": ... }`: `slop_poi:surface`, `underground`, `nether` or `end` |
| `size` | Size of the whole place |
| `rarity` | 1 (default) is common; 4 is chosen a quarter as often |

### `purpose/<name>.json`: which rooms it needs

| Field | |
|---|---|
| `rooms.required` | `[{ "id": ..., "count": 1 }]` |
| `rooms.optional`, `rooms.rare` | Choices |
| `room_count` | Range of rooms |
| `route_length` | Range for the length of the main route |
| `branches`, `loops` | Ranges, none by default |

### `room/<name>.json`: one type of room

| Field | |
|---|---|
| `category` | Required: `entrance`, `passage`, `living`, `service`, `storage`, `defense`, `sacred`, `ceremonial`, `treasure`, `prison` or `secret` |
| `size` | Inside the walls; 3 to 7 wide and long and 3 to 5 high by default |
| `pieces` | Hand-built pieces for each style: `{ "<style>": ["<structure>"] }` |
| `count` | Fewest and most per place, either may be left out |
| `requires` | List of conditions that are never broken |
| `prefers` | List of conditions, each with a `weight` |
| `joins` | Purposes this room adds itself to: `[{ "purpose": ..., "as": "optional", "weight": 1, "count": 1 }]`, `as` being `required`, `optional` or `rare` |

The conditions in `requires` and `prefers` are only stored for now. The placement step will say
which exist.

`joins` lets a data pack add a room to a purpose without copying its file. Rooms can also be
grouped with tags, in `data/<namespace>/tags/slop_poi/room/<name>.json`.

### `style/<name>.json`: what it is built of

| Field | |
|---|---|
| `blocks` | Choices of blocks for each of `wall`, `base`, `trim`, `floor` and `roof`; more roles are allowed |
| `roof_shapes`, `window_shapes` | Choices of shape names |

### `history/<name>.json`: what happened since

| Field | |
|---|---|
| `damage` | Share of the building that is broken, 0 (default) to 1 |
| `light` | Share of its lights that still burn, 0 to 1 (default) |
| `mobs`, `loot` | Choices of mobs and loot tables, none by default |

## The planner

The package `planner` uses no Minecraft class, and a test keeps it so. A `Planner` is a list of
steps. It takes a `Recipe` (everything about one kind of place), a `Site` and a seed, and returns a
`Plan` or the reason why there is none. The same three give the same plan.

- A step names what it reads and writes (`Key`), and can touch nothing else.
- Each step gets its own random numbers from the seed, so changing one doesn't reshuffle the others.
- `replace` and `after` make a planner with another or an additional step.
- A step that fails makes the planner try again with new numbers, 8 times in all.
- `Plan.CODEC` saves and loads a plan, with a version number.

The only step so far chooses the style and history.
