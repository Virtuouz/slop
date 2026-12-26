# Slop Biomes

Biomes put together from files, for Minecraft 1.21.1 with Fabric. It is server side: players don't
need it. It needs Fabric API and nothing else, no Slop core and none of the other Slop mods.

It turns the files of data packs into biomes of the game, which commands, tags and other mods know
like any other, and gives them a part of the land in the Overworld, the Nether, the End and other
dimensions. **It has no biomes of its own yet**, only two examples, which are switched off.
[Trying it out](#trying-it-out) says how to see them.

## Settings

`config/slop_biomes.json`, read when the server starts. A running world never changes its map, so
`/reload` doesn't read it.

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true` | New land gets our biomes at all |
| `common` | `1` | How common they are, 0 to 10, as a factor on what each file says |
| `left_out` | `[]` | Ids of biomes that new land never gets |
| `at_most` | `0.4` | How much of each kind of land may be ours, all biomes together. The rest stays the game's |
| `rare_at_most` | `0.05` | How much of the land rare biomes may have. It is part of `at_most` and kept free for them |
| `dimensions` | `{}` | Other limits for single dimensions: `"minecraft:the_nether": { "at_most": 0.3, "rare_at_most": 0.05 }` |

They only decide what new land gets. A biome that is switched off stays known to the game, and land
that has it keeps it.

## A biome

`data/<namespace>/slop_biomes/biome/<name>.json`. It is a list of parts, and every part may be missing.

```json
{
  "ground": "slop_biomes_example:grey",
  "growth": ["slop_biomes:overworld", "slop_biomes_example:old_trees"],
  "mood": { "base": "slop_biomes_example:grey", "fog": "#6f7468" },
  "life": {
    "base": "slop_biomes:overworld_night",
    "mobs": { "minecraft:creeper": null, "minecraft:skeleton": { "weight": 200 } }
  },
  "location": {
    "minecraft:overworld": { "instead_of": { "#minecraft:is_forest": true }, "share": 0.1 }
  }
}
```

| Part | Decides | Without it |
|---|---|---|
| `ground` | The blocks of the land | What the dimension has |
| `growth` | Trees, plants, ores, caves | Bare land without ores or caves |
| `mood` | Weather, colors, particles, sounds | As in plains |
| `life` | Which mobs appear | None |
| `places` | Which places stand there. **Read, but without effect** until #385 | |
| `location` | Where in the world it is | Nowhere, but commands and dimensions can use it |

### Sharing parts

A part is written in one of three ways:

- **The id of a file.** `"ground": "a:grey"` is `data/a/slop_biomes/ground/grey.json`.
- **A list of ids**, each laid over the ones before it.
- **The fields themselves.** `base` is an id or a list of ids that they are laid over.

A part's file is written like the third, so files can build on files. Laying over goes field by field,
also inside objects: a single number or color can change and the rest stays. `null` takes something
out. Lists aren't mixed, a new one replaces the old one. That is why mobs, features and patches are
objects with ids as names.

Ids always have their namespace, `minecraft:` too.

The mod brings three parts to build on: `growth/overworld` (caves, ores, springs and everything else
that all ordinary land of the Overworld shares), `growth/nether` (the same for the Nether) and
`life/overworld_night` (the usual monsters, bats and glow squid).

### `ground`

Every field may be missing. What isn't there stays as the dimension has it, so a simple land is one
line: `"ground": { "top": "minecraft:podzol" }`. A rich one:

```json
{
  "top": "minecraft:grass_block",
  "below": { "minecraft:dirt": 3, "minecraft:clay": 1 },
  "rock": { "minecraft:tuff": 5, "minecraft:stone": 3, "minecraft:calcite": 1 },
  "under_water": "minecraft:mud",
  "shore": { "minecraft:moss_block": 1, "minecraft:mud": 2 },
  "patches": {
    "minecraft:water": { "share": 0.3, "size": 15 },
    "minecraft:coarse_dirt": { "share": 0.2, "size": 12, "edge": "frayed" }
  },
  "above": {
    "100": { "top": "minecraft:podzol" },
    "125": { "top": "minecraft:snow_block", "below": "minecraft:snow_block" }
  }
}
```

| Field | Overworld | Nether | End | Its blocks are counted |
|---|---|---|---|---|
| `top` | The top block | The floor | The islands' top | One block |
| `below` | Under it | Under it | Under it | From the top down |
| `rock` | The rock inside, above the sea | The rest, which walls show | The rest, which the islands' sides show | By height, again and again |
| `underside` | No effect | The ceiling | The islands' underside | From the lowest block up |
| `cliff` | Steep land, instead of `top` and `below` | No effect | The same at the islands' rims | By height, again and again |
| `under_water` | Under water, instead of both | Under lava | | From the top down |
| `shore` | Land level with the sea or a block higher, instead of both | The same at the lava | | From the top down |
| `patches` | Other blocks here and there | | | |
| `above` | What is different from a height up | | | |

**Blocks** are written as in commands. A state goes in brackets, `minecraft:basalt[axis=x]`, and what
isn't said has its usual value. `top` is one block. The others are

- a block, which is 3 thick: `"below": "minecraft:dirt"`,
- blocks with their thickness, in this order: `{ "minecraft:dirt": 3, "minecraft:clay": 1 }`,
- a list of those, if a block comes twice:
  `[{ "minecraft:dirt": 2, "minecraft:clay": 1 }, { "minecraft:dirt": 2 }]`.

If a file is laid over another, a block that both have keeps its place and gets the new thickness,
and a new one comes last. A list replaces everything. All together are at most 48 thick. The first
layer is up to 3 blocks thicker or thinner in places, like the game's own ground, and bands are a
little wavy.

**`patches`**, by block:

| Field | Default | |
|---|---|---|
| `share` | needed | How much of the land it gets, 0 to 1 |
| `size` | `12` | About how many blocks a patch is across, 1 to 200. With 1 single blocks are strewn about |
| `shape` | `spots` | Or `veins`, long thin lines. The larger `size` and `share`, the wider |
| `edge` | `sharp` | Or `frayed`, with loose blocks around the rim |
| `on` | `top` | Or `cliff`, `under_water`, `underside`, or a list of them |
| `depth` | `1` | How many blocks deep, 1 to 8 |

Where patches meet, the one written first wins. The others get more elsewhere, so **each has its
`share` of the whole land**, and together they can't have more than 1. A share holds on average over
some hundred blocks, not in every valley.

**`above`** has heights, and each may have all these fields but `above`. What it doesn't name stays as
it is lower down. `patches` replace all of those below; `"patches": {}` takes them away. The change
goes up and down by some blocks. In the Overworld 63 is the sea.

**What is taken care of:**

- Sand, gravel and concrete powder never hang over a hole. The lowest block becomes sandstone,
  concrete or what the dimension has there.
  The game's own gravel, which grows like an ore, still hangs, and so does ground under which a
  structure clears a room afterwards.
- Grass, mycelium and nylium are only used where there is air above, and the dimension's ground takes
  their place elsewhere. Under a layer of snow grass stays, and `minecraft:freeze_top_layer` makes it
  snowy by itself, so leave `snowy` out.
- Water, lava and powder snow only work as patches. **Pools lie level with the dimension's sea** and
  have its fluid, as in the game's swamps, so they never run out. Land that is higher gets no pools,
  the End none at all, and the `share` is that of the land at this height. A pool that a cave would
  drain becomes land.
- **Borders are never straight.** Within about ten blocks of another land its ground reaches into
  yours in bays, with what the game has there: sand from a desert, nylium from a forest. The other
  side doesn't change. At rivers, oceans and beaches your ground goes on to the border.
- Plants, leaves, slabs, chests and other things that aren't plain, full blocks can't be ground.
- Caves go through your blocks as through the game's.

`/slop_biomes check` names what was left out, and warns if magma and powder snow take more than 15 %
of the land.

**Ores** only grow in certain blocks. The game's are in stone, granite, diorite, andesite, tuff and
deepslate, and in the Nether quartz and gold in netherrack, ancient debris also in basalt and
blackstone. `rock` of anything else has none, and players would dig there for nothing. In the
Overworld that is only the rock above the sea. If more than half of the rock can't hold an ore that
the biome has in `growth`, `/slop_biomes check` names it.

**Animals** only appear on grass, with few exceptions, such as goats on stone, snow and gravel.
Monsters appear on any of these blocks but magma and ice. Trees need dirt, grass, podzol, moss or mud.

The floors of caves in the Overworld stay as they are. In the Nether and the End every floor gets the
ground. Bedrock always stays, and so do all other biomes. The dimension's sea, slopes and hills are the
game's too.

### `growth`

| Field | |
|---|---|
| `features` | `"<placed feature>": "<step>"`, of the game or of a data pack |
| `caves` | `"<carver>": true`, such as `minecraft:cave`. `false` takes one out |
| `things` | Trees, plants and rocks of our own. [See below](#things-trees-plants-and-rocks) |

Steps, in the order in which the game does them: `raw_generation`, `lakes`, `local_modifications`,
`underground_structures`, `surface_structures`, `strongholds`, `underground_ores`,
`underground_decoration`, `fluid_springs`, `vegetal_decoration`, `top_layer_modification`. Take the
one that the game's own biomes have the feature in. `minecraft:freeze_top_layer` makes snow and ice;
`slop_biomes:overworld` has it.

**The order within a step isn't yours to choose.** The game stops with "Feature order cycle found" if
one biome lists a before b and another b before a. The mod sorts the features of all its biomes into
one order, which fits every other biome in the game. If biomes of two other mods contradict each
other, the log names the features, and only if a biome of ours has both. One case is left: a mod that
adds a feature to all biomes in code, which one of our files lists as well. Leave it out of the file.

#### Things: trees, plants and rocks

`things` in `growth` says which trees, plants and rocks of our own stand in a land, and how.

```json
{
  "things": {
    "slop_biomes_example:grey_oak": { "apart": 13, "share": 0.9 },
    "slop_biomes_example:boulder": { "apart": 26, "slope": { "min": 0, "max": 5 } },
    "slop_biomes_example:fern": {
      "apart": 7,
      "beside": { "thing": "slop_biomes_example:boulder", "within": 5 }
    }
  }
}
```

| Field | Default | What it means |
|---|---|---|
| `apart` | `8` | Blocks from one place to the next, on average. Two of the same are never nearer than about half of it |
| `share` | `1` | How many of these places have one. The rest stay empty |
| `groves` | | They only stand in groves: `share` of the land, in pieces about `size` blocks across |
| `rows` | | They stand in straight rows, `between` blocks from each other. In a row it is `apart` |
| `slope` | `0` to `3` | How many blocks the land rises or falls within two blocks around it. `{ "min": 3, "max": 12 }` is only on slopes |
| `height` | | Between which heights |
| `water` | dry land | `within`: so near there has to be water. `depth`: so deep in it one may stand |
| `beside` | | Only next to another thing of the same land, `within` so many blocks of it |
| `room` | what it needs | Blocks around its middle that other things keep out of. 0 lets it stand anywhere |

`apart` is how close the places are, `share` how many of them are taken. The two are easy to confuse.
Seen from above, 128 blocks to each side, one `o` for each tree:

```
apart 16: close and even         | apart 16, share 0.4: gaps          | apart 25: as few, but even
---------------------------------+------------------------------------+---------------------------------
     o   o                o      |                                  |
             o   o   o        o  |                  o   o           |                        o
      o o          o             |       o                          |      o         o            o
 o            o      o  o   o    |               o      o           |           o         o
        o        o    o   o      |                           o      |  o
  o  o       o                   |   o  o                           |                              o
               o o               |                                  |
 o        o         o     o  o   |  o                           o   |         o          o           o
        o     o  o               |         o     o                  |   o                          o
                     o           |                      o           |
       o   o              o      |                           o      |           o      o
o            o  o     o     o    |                       o          |
  o   o   o       o              |   o         o     o              |
                     o    o  o   |                              o   |                 o
 o     o                      o  |  o     o                      o  |         o             o    o
          o o   o      o o       |           o o            o       |   o                o
```

A wood looks grown with a small `apart` and a `share` below 1, or with `groves`. It gets boring with a
large `apart` and nothing else. How many there are in a chunk is
`256 / apart² × share × groves.share`.

What needs more room chooses its place first, and the others keep out of it. Toward the edge of a land
everything gets sparser, over about ten blocks. A thing belongs to the land its foot stands in and may
reach into the next.

### `thing`

`data/<namespace>/slop_biomes/thing/<name>.json`. A thing has **one body**: a tree (`trunk`, `crown`
or both), a `rock`, a `pool`, a `patch` of plants or a `piece` built by hand. `roots`, `hanging` and
`cover` can be added. The mod has a file for each shape, to build on:

```json
{
  "base": ["slop_biomes:trunk/crooked", "slop_biomes:crown/flat", "slop_biomes:roots/flare"],
  "trunk": { "block": "minecraft:dark_oak_log", "width": 2 },
  "crown": { "block": "minecraft:dark_oak_leaves" }
}
```

That is a whole tree, and no two of them are alike. Every number can be a single one or
`{ "min": 3, "max": 6 }`, of which each thing takes its own. Every block can be one id, with its
properties if need be, or several with how often each is taken:
`{ "minecraft:stone": 3, "minecraft:andesite": 1 }`. They lie in patches, not strewn.

| Part | Field | Default | What it means |
|---|---|---|---|
| `trunk` | `shape` | `straight` | `straight`, `crooked`, `fallen` or `stump` |
| | `block` | oak log | |
| | `height` | 6 to 9 | Of a fallen one its length. At most 48 |
| | `width` | `1` | Blocks across, at most 13 |
| | `lean` | `0.3` | How crooked it is, or how far it leans |
| | `taper` | `0.35` | How much thinner it is at the top |
| | `hollow` | `false` | From a width of 5 one can go in |
| `crown` | `shape` | `round` | `round`, `flat`, `ragged` like a spruce, or `bare`. Without a trunk it is a bush or a cushion on the ground |
| | `block` | oak leaves | Any block. Wool and moss work too |
| | `size` | 3 to 4 | From its middle to its edge |
| | `full` | `0.8` | How closed it is. The rest are gaps |
| | `from` | `0.5` | How far up the trunk it begins |
| `roots` | `shape` | `flare` | `flare` into the ground, or `stilts` that carry the trunk |
| | `block` | the trunk's | |
| | `length`, `count` | 2 to 4, 3 to 5 | |
| `hanging` | `block` | vine | What hangs down |
| | `tip` | the same | Its lowest block, such as a lantern |
| | `length`, `share` | 2 to 6, `0.15` | How long, and at how many of the places that it could hang from. It stops three blocks above the ground |
| | `from` | `crown` | `crown`, `wood` or `rock` |
| `cover` | `block`, `share` | moss carpet, `0.4` | What lies on it, in patches |
| | `instead` | `false` | It takes the place of the top blocks and doesn't lie on them |
| `rock` | `shape` | `boulder` | `boulder`, `spike`, `arch` or `fan` like a coral |
| | `block`, `size` | stone, 2 to 4 | From the middle to the side |
| | `height`, `width` | 8 to 14, 2 to 3 | Not of a boulder. `width` is how thick an arch or a fan is |
| | `sunk` | `0.3` | How much of a boulder is in the ground |
| | `gap` | `0` | How much of an arch is missing at the top. With `count` these are ribs |
| | `count`, `apart` | `1`, 4 to 5 | Spikes in a group, or arches behind each other |
| `pool` | `block` | water | What is in it |
| | `size`, `depth` | 3 to 6, 1 to 2 | |
| | `bed`, `bank` | clay, the land | Its floor and its edge |
| `patch` | `block`, `size`, `share` | short grass, 2 to 5, `0.5` | Plants, or anything flat |
| `piece` | `key`, `layers` | | What each sign stands for, and the layers from the lowest up, each a list of rows. A blank changes nothing |
| | `worn` | `0` | How far it has crumbled, from the top down. Its foot is always left |
| | `follow` | `false` | Each column stands on its own ground, as an old wall does |

Which way a log lies, whether a block is in water and whether leaves fall is worked out for you. Leaves
of a tree with real logs fall when it is felled, as the game's do. With any other trunk they stay.

A thing reaches at most 32 blocks to each side, and `check` tells you if one doesn't. It is left out
as a whole where it would stand over a hole, reach into the empty of the End, or touch a building.

`/slop_biomes grow <thing> [seed]` puts one where you stand, as its file is after `/reload`, so you
don't need a new world for each try.

`check` also tells you when a land has more than LIMIT blocks of these things in a chunk, and which has
the most. See [Speed](#speed).

### `mood`

Everything here is the game's own and reaches players without the mod.

| Field | Default | |
|---|---|---|
| `temperature` | `0.8` | -2 to 2. Below 0.15 it snows. Also colors sky, grass and leaves if they have no color |
| `downfall` | `0.4` | 0 to 1. Colors grass and leaves |
| `precipitation` | `true` | Whether it rains or snows at all |
| `sky`, `grass`, `leaves` | by temperature | Colors, such as `#7d8791` |
| `fog`, `water`, `water_fog` | as in plains | |
| `particles` | none | `{ "type": "minecraft:white_ash", "chance": 0.01 }`, with the particle's options if it has any |
| `sounds` | | `loop`, `mood` (now and then in the dark, by default the cave sounds), `extra` (`{ "sound", "chance" }`) and `music` |

### `life`

| Field | Default | |
|---|---|---|
| `mobs` | `{}` | `"<mob>": { "weight": 10, "group": { "min": 1, "max": 4 }, "cost": { "budget", "charge" } }` |
| `animals` | `0.1` | The chance of a new chunk to have animals |

The weight counts among mobs of the same kind: monsters, animals, bats, fish. `cost` is optional and
keeps a mob rare, as ghasts are in soul sand valleys. Weight 0 or `null` takes a mob out.

### `location`

One entry for each dimension that the biome is in, by the dimension's id. An ordinary biome asks for a
share of the land, a rare one for a place in every so many blocks:

```json
{
  "minecraft:overworld": {
    "instead_of": { "minecraft:forest": true, "#minecraft:is_taiga": true },
    "share": 0.1
  },
  "minecraft:the_nether": {
    "instead_of": { "#minecraft:is_nether": true },
    "every": 2500,
    "size": "large",
    "from_middle": { "min": 400 }
  }
}
```

| Field | Default | |
|---|---|---|
| `instead_of` | needed | The biomes it may take the place of, by id or tag. `false` makes an exception |
| `share` | | For an ordinary biome: how much of that land it gets, 0 to 1. **Not of the whole world**; `/slop_biomes map` shows both |
| `every` | | For a rare biome, instead of `share`: one place in each square of so many blocks, 1000 to 100000 |
| `size` | `medium` | `small`, `medium` or `large`: areas about 250, 500 or 1000 blocks across, before the game's own borders cut them |
| `from_middle` | | `min` and `max` distance of an area's middle from 0, 0, in blocks |
| `temperature`, `moisture` | | `min` and `max` of the game's own noise, about -1 to 1. In the Overworld cold is below -0.45 and hot above 0.55 |
| `height` | | `min` and `max` height. Above and below it the game's biome stays. Made for caves; in the Nether it would put a ceiling of the game over a floor of yours |

**Rivers, oceans, beaches, caves and mushroom fields stay**, even if a tag such as `is_overworld`
contains them. A biome gets them by naming them alone: `minecraft:lush_caves` or
`#minecraft:is_river`. The list is the tag `slop_biomes:stays`. `minecraft:the_end` always stays, and
in the End everything within 1100 blocks of the middle.

**In the End** each island has highlands inside, midlands around them and barrens at the rim. Name all
three, or `minecraft:small_end_islands` alone. `/slop_biomes check` warns about the rest: with only the
highlands, two thirds of a land were specks under 100 blocks across. The small islands also stand for
the space between the large ones. A biome that names them too, or simply `#minecraft:is_end`, is one
land with one sky; without them it is many islands with the game's sky between.

**How to choose `every`.** With 5000 and `from_middle` 1500, the nearest place was 1100 to 6700 blocks
from the middle of the world in 100 worlds, mostly about 2300. The border can be nearer than
`from_middle`, which counts to the middle of the area. In a square that has little of the land the
biome needs, such as an ocean, there is no place, so name many biomes in `instead_of`. In the Nether
take half as much or less: one block there is eight in the Overworld, so 2500 blocks in the Nether are
a journey of 20000 above.

**Many rare biomes** share `rare_at_most`. A medium one every 5000 blocks takes up to 0.8 % of the
Overworld, oceans included, and three or four of them fill the usual 5 % of the land. A large one takes
four times as much. If they ask for more, some places stay the game's and the others don't move. The
log says how many. The way to the nearest one then grows with the root of the excess: with twice as
many about 1.4 times, with four times as many twice, and a square may have none. Raise `rare_at_most`
or `every`. The same happens to a rare biome that may only take a scarce kind of land, as no kind loses
more than a fifth to rare ones.

### Tags

Structures and some mobs look for a biome's tags. They are ordinary tag files, such as
`data/minecraft/tags/worldgen/biome/is_overworld.json`. **Write `required: false`**, or the tag breaks
for the whole game when the biome is gone:

```json
{ "values": [{ "id": "slop_biomes_example:grey_wood", "required": false }] }
```

A structure whose tag doesn't have the biome never begins in it. For the Overworld think of
`is_overworld` (strongholds), `has_structure/mineshaft`, `has_structure/trial_chambers`,
`has_structure/ruined_portal_standard`, and of `has_structure/village_plains` and its like, if villages
should begin there. A village that begins beside your land is never cut: it stands in it as well.

## Mistakes

A file with a mistake is left out, the log says which file and field, and the world starts. Misspelled
fields count as mistakes. If a part is broken, so is every biome that uses it.

A biome with a mistake still exists by name, empty, and new land never gets it. Otherwise land that
has it would turn into plains for good, and a structure or dimension that names it would keep the
world from starting.

A mob, block, feature, sound or particle that doesn't exist is only missing, and the biome stays:
taking a mod out shouldn't take biomes with it.

Files are read when the world starts. `/slop_biomes check` (operators) reads them again and lists what
is wrong; after `/reload` it sees changed files. The world only takes them over with the next start.

## The map

`/slop_biomes map` (operators) draws the dimension you are in as a picture, 8192 blocks around you, and
`/slop_biomes map 65536` any other size from 1024 to 131072. The file is in the folder `slop_biomes`
beside the world's. The game's biomes are dull and ours bright, and the chat lists ours with their
color, their share of the map and of their land, and how far the nearest is. For another dimension:
`/execute in minecraft:the_nether run slop_biomes map`. No land is made for it.

It shows what the seed says. Land that was made before a biome was added is different.

## Trying it out

The mod has a data pack "Slop Biomes: example" with two biomes, `slop_biomes_example:grey_wood` and
`slop_biomes_example:grey_moor`. It is switched off. Its files are
[here](src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes), to copy from.

**An ordinary world.** With the pack selected under More > Data Packs, a tenth of the forests and
taigas becomes Grey Wood, and Grey Moor is a rare find. `/locate biome slop_biomes_example:grey_moor`
finds it.

**A world of one biome.**

- In the game: create a world, select the pack under More > Data Packs, then choose "Example: Grey
  Wood" or "Example: Grey Moor" as world type. For any other biome choose "Single Biome", then
  Customize.
- On a new server, in `server.properties`:
  `initial-enabled-packs=vanilla,fabric,slop_biomes:example` and
  `level-type=slop_biomes_example:grey_wood`.

**Over land that is there.** `/fillbiome ~-30 ~-10 ~-30 ~30 ~10 ~30 slop_biomes_example:grey_wood`
shows sky, colors, particles and mobs. Ground and growth are made together with the land, so they
don't change.

## Players without the mod

They can join and see the sky, colors, particles and sounds of each biome, as the server sends all
of that at login, in full. The mod adds nothing to any list that the game compares with the player's.
What they don't get is the biome's name in words, only its id.

## Taking biomes out

Tried with a server and the finished jar, on Minecraft 1.21.1:

| What you take out | What happens |
|---|---|
| A biome from new land, by `enabled` or `left_out` | Nothing changes where it already is |
| A biome's data pack or the whole mod, and so also a single file | The world starts. **Land with the biome becomes plains as soon as it is loaded**, for good, also if the biome comes back. Its blocks stay. The log has a line "Recoverable errors when loading section" for each piece |
| Nothing, but a mistake gets into its file | Land with it keeps it, looking like plains until the file is mended |
| Pack or mod, and it comes back before anyone went there | Land that wasn't loaded in between still has it |
| The mod, from a world that is one single biome of ours | **The world doesn't start**: "Overworld settings missing". It isn't damaged, and starts again once mod and pack are back |

So to stop using a biome, use `left_out` and keep the file. When the mod was gone for one start, the
game has also switched the example pack off: `/datapack enable "slop_biomes:example"` and a restart
bring it back.

## When the map changes

The seed, the files and the settings make the map. Land that was made keeps its biomes. If a biome
comes, goes or changes, or a setting does, only land made afterwards follows the new map, and where it
meets the old one there can be a hard border. The log then has one line that says what changed.

- **A new biome** takes mostly land that was the game's. In a test with 16 others,
  98 % of their land stayed the same. Rare biomes only lose or gain places if together they go over
  `rare_at_most`, or if two want the same one.
- **What grows** gets a number in the game, which decides where it stands. Usually one new plant shifts
  the numbers of all others. The mod gives the game's own growth the numbers it has without us and ours
  the ones after that. So in the game's biomes new land gets the same trees and ores whether the mod is
  there or not, also after a biome is added and after the mod is taken out. Two things remain: beside
  our land crowns and caves reach over the border, and in **our own** lands a new biome can shift the
  growth of land that isn't made yet. Land that is made never changes.
- **A world that existed before the mod** is treated the same: nothing in it changes, new land gets
  our biomes. Its strongholds stay where they are, as the mod leaves the game's search for them alone.
- **`at_most` holds on average**, over tens of thousands of blocks. In a single valley more can be
  ours, and in another nothing.

Which worlds get our biomes: all dimensions whose biomes come from the game's `multi_noise` or
`the_end`, which covers ordinary, amplified and large-biomes worlds (areas and distances are four times
as large there) and most dimensions of data packs. Superflat worlds, worlds of a single biome,
checkerboards and mods with a kind of biome source of their own stay as they are.

## How it works

- `build/Joining` waits until the game has read all registries of a world and hasn't closed them yet.
  There `Assembler` reads the files, `Parts` lays them over each other, and `Maker` turns them into
  ordinary biomes. The files themselves are in no registry.
- `OwnBiome` hangs on the game's `Biome` and has what that can't hold: the ground, `places` and
  `location`. `SlopBiomes.placeable` lists those that new land may get.
- `layer/Layer` answers for each 4 x 4 x 4 blocks whether one of ours takes the place of the game's
  choice. `Areas` cuts the dimension into irregular areas, each of which draws a number. `Shares` says
  for each kind of land who has which number. A rare biome has places instead: one area in each square
  of its own grid, the first of 64 tries that is mostly land it may have. Everything follows from seed
  and position, and what is remembered only saves time, so threads share it without locks.
- `Layers` hangs the layer on the climate of a level, which everyone who asks for a biome has to bring
  along. So structures, commands and chunks all get the same answer.
- `GrowthNumbers` numbers what grows in the game's biomes as if ours weren't there and ours after that.
  Otherwise trees and ores in the game's own biomes would stand elsewhere than without the mod.
- `GroundRule` lays the ground over the dimension's own rules while a chunk is made, also over those
  that other mods add. The dimension's settings aren't changed, so nothing of it is saved with a
  world. `GroundLayer` chooses the blocks, `GroundNoise` says where patches and waves are.
- A chunk is made before its neighbors, so the ground can't ask what is beside it. That is why pools
  lie level with the sea, and why the sides of islands and the Nether's walls are `rock`, the whole
  inside, and not only what shows.
- `GrowthOrder` is the one order for all growth.
- `growth/Grower` lets things grow in a chunk, after lakes, ores and structures and before the game's
  own trees and grass. They are no features of the game, so nothing the game grows gets another number.
  `Spots` finds the places from the seed alone, `shape/` makes the blocks of a thing without knowing the
  game, `Palette` says which blocks these are, and `Writer` puts them into the world.
- Chunks may be made in any order. So nothing is decided by blocks that a neighbor may have written:
  `BareLand` notes the heights of a chunk before anything grows, and is saved with it while it is half
  made. Of two blocks for one place the same one always wins.
- A chunk may only write into its direct neighbors. A thing of up to 16 blocks to each side is written
  by the chunk it stands in. A larger one is written by nine chunks together, each its own part. All of
  them work it out alone, from what all of them can see: the noted land of the middle chunk, the
  dimension's noise around it (`HeightGuess`) and the structures near by.
  That the middle chunk has a note also says that none of the nine had grown before: the game only lets
  a chunk grow once the land of its neighbors is made. In a world that ran without this mod, or with a
  version that didn't know of things, a chunk left half made has no note. No large thing stands in it
  then, rather than half of one. The game never finishes a chunk before its neighbors have grown, so
  nobody writes into a finished one. One case remains: if the files change, or the mod is taken out,
  while chunks are half made, what stands at the edge of the explored land can stay a half.
- A new part of the format gets a record with a codec in `data/` and a line in `PartKind`.

`./gradlew :mods:biomes:test :mods:biomes:runGameTest` runs the tests.
