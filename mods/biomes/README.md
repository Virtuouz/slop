# Slop Biomes

Biomes put together from files, for Minecraft 1.21.1 with Fabric. Only the server needs it.
Players can install it for extra fog, darker skies and light that pulses. It needs Fabric API
and nothing else, no Slop core and none of the other Slop mods.

It turns the files of data packs into biomes of the game, which commands, tags and other mods know
like any other, and gives them a part of the land in the Overworld, the Nether, the End and other
dimensions. Seven ordinary lands and one rare forest appear in the Overworld by default, and two
lands in the Nether. The two [examples](#trying-it-out) still need their data pack switched on.

## In the Overworld

- [Rustwood](src/main/resources/data/slop_biomes/slop_biomes/biome/rustwood.json) asks for 16% of
  forest and taiga. Tall oaks stay rust red. Look for mushrooms under the ferns, fallen logs,
  foxes and wolves. The clearings leave room for a house.
- [Sleepers' Heath](src/main/resources/data/slop_biomes/slop_biomes/biome/sleepers_heath.json)
  takes 24% of plains and windswept hills. From a hill, look across the dull violet grass
  and drifts of alliums and white flowers. Patches of moss follow the long backs of stone.
  Sheep, horses and plains villages share the open ground. Bring wood. The low leaf cushions
  have no trunks, though a village can bring its own trees.
- [Thawline](src/main/resources/data/slop_biomes/slop_biomes/biome/thawline.json) asks for 33%
  of snowy plains and 3% of taiga. Snow lingers on the red grass between clear pools, moss
  cushions and stone. Look for sweet berries, rabbits, foxes, goats and taiga villages.
  Bring saplings if you want to build away from a village.
- [Blackwater Fen](src/main/resources/data/slop_biomes/slop_biomes/biome/blackwater_fen.json)
  asks for 33% of swamp and 14% of taiga. Follow the muddy banks between the dark pools for
  sugar cane, clay and frogs. Spruce stumps offer little shelter from bogged and slimes.
- [Straight Orchard](src/main/resources/data/slop_biomes/slop_biomes/biome/straight_orchard.json)
  takes 6.7% of plains and forest. Look down the straight lanes between old oaks for broken
  walls, berry bushes, pumpkins and bees. Plains villages can start here.
- [Greybeard Wood](src/main/resources/data/slop_biomes/slop_biomes/biome/greybeard_wood.json)
  takes 33% of dark forest and old growth pine and spruce taiga. Long vines hang from dark
  oaks above mossy stones and ferns. The optional client draws the mist closer.
- [Barrel Plain](src/main/resources/data/slop_biomes/slop_biomes/biome/barrel_plain.json)
  takes 33% of savanna. Horses and armadillos roam the yellow grass between hollow acacias.
  Look for a way into the trunk between the roots. Savanna villages can start here.
- [The Wingwood](src/main/resources/data/slop_biomes/slop_biomes/biome/wingwood.json) is rare: one
  candidate per 10,200 by 10,200 blocks, instead of plains, forests and taiga. Its trees are up to 46
  blocks high and carry the wings of a butterfly, with eyes that glow at night. They stand in a dry
  bowl 28 blocks deep. On three maps, the next basin center was 6,919 blocks away on
  average in a straight line. In six generated basins a path search reached the rim
  on all eight sides. A trunk can burn, but the wings don't, so fire has no way
  from tree to tree but the grass.
  With [Slop Blocks](../blocks/README.md) on the server and every client, six glowing plants
  grow in dense beds, on cherry bark and under the wings. Look for a Coiltongue above a carpet
  of Lidwort, Broodreed and Stillwing. The dark gaps still fit monsters.

Rustwood and Sleepers' Heath aim at 4% each of land excluding oceans and rivers.
Thawline aims at 3% and the other four at 2.5% each. The one-third limit per source
comes first. Rustwood, Thawline and Blackwater Fen together ask for 33% of taiga.
Sleepers' Heath and Straight Orchard ask for 30.7% of plains, and Rustwood and Straight
Orchard ask for 22.7% of forest. Greybeard Wood and Barrel Plain usually have less because
their source biomes are scarce and each takes at most a third by default. A small map can differ
quite a bit. These are the game's blocks and biome colors. You can see them without a client mod.
Leaves carried home take the color of their new biome.

With commands enabled, use `/slop_biomes nearest slop_biomes:thawline` and click the teleport link.
Use `blackwater_fen`, `rustwood`, `sleepers_heath`, `straight_orchard`, `greybeard_wood`,
`barrel_plain` or `wingwood` in place of `thawline` for the others.
Existing chunks keep their biomes.

## In the Nether

- [Red Steppe](src/main/resources/data/slop_biomes/slop_biomes/biome/red_steppe.json) takes
  17.5% of Nether wastes and crimson forest, about 10% of the Nether. Look across the open
  ground for hoglin herds and fallen crimson stems. With client effects on, the fog
  is thinner here than in crimson forest. Watch for ghasts.
- [Lamplight Grove](src/main/resources/data/slop_biomes/slop_biomes/biome/lamplight_grove.json)
  takes 10.4% of the same two lands, about 6% of the Nether. Shroomlights hang under red
  crowns on bent mushroom stems. Look for mushrooms and room for a base. Piglins live here.
  Ghasts can fly in from next door but don't spawn here.

In the Nether, try `/slop_biomes nearest slop_biomes:red_steppe` or
`/slop_biomes nearest slop_biomes:lamplight_grove`. Both share
[growth/red_ground](src/main/resources/data/slop_biomes/slop_biomes/growth/red_ground.json),
which adds gold and quartz to the Nether part and leaves out its patches of fire.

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

**On the player's side**, `config/slop_biomes_client.json` is read when the game starts.
Set `"enabled": false` to turn off all three extra effects. The default is `true`. An active
Iris shader pack turns them off too. "Hide Lightning Flashes" turns off the pulse alone.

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
| `shape` | Trial height offset in the normal Overworld | The game's hills and valleys |
| `growth` | Trees, plants, ores, caves | Bare land without ores or caves |
| `mood` | Weather, colors, particles, sounds | As in plains |
| `life` | Which mobs appear | As in plains, Nether wastes or End highlands |
| `places` | How often places stand there, which kinds and in which styles | The place files decide |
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
ground. Bedrock always stays, and so do all other biomes. The dimension keeps its sea level.

### `shape`

One landform in each place of a rare land, such as a basin, a crater, a plateau or a short canyon:

```json
"shape": {
  "profile": [
    { "at": 0, "height": -28 },
    { "at": 55, "height": -28 },
    { "at": 127, "height": 0 }
  ],
  "terraces": 7
}
```

- `profile` goes from the middle outward. `at` is the distance in blocks, up to 200, and `height` the
  blocks above or below the land around, up to 48. It begins at 0 and ends at height 0. Between two
  points the land rises evenly.
- `terraces` is how high each terrace is. Half of it is a slope and half a level step. 0 for none.
- `stretch` makes it 1 to 4 times longer than wide. It turns to where it fits.

A crater has a point with a positive height before the last one. A plateau has only positive heights.
A canyon is narrow, with a high `stretch`.

- It needs `every` in `location`, as only a rare land has a middle, and works only in the normal
  Overworld. Single Biome, Large Biomes, Amplified, the Nether and the End keep their heights.
- It lies wholly in its land, 32 blocks from all other land and from rivers and shores. Where there is
  less room it gets narrower, down to three quarters. Where that doesn't fit either, the place stays
  the game's. So give it a large `size` and much land in `instead_of`.
- It stays dry, also below sea level. Water and lava that would stand in it or right beside it
  become solid ground, and the game puts no springs or lava lakes there. Caves and mineshafts may
  open into it. Pools from your own `things` stay.
- In five runs on a busy machine, chunks in a basin took 6 % less to 4 % more processor time than the
  same land without it, and 5 % less to 8 % more time on the clock. Whether it stays under 5 % on a
  quiet machine isn't measured. Chunks more than 48 blocks away keep the game's own terrain functions.
- Changing it doesn't move blocks already made. The log warns of a possible seam on restart.

### `growth`

| Field | |
|---|---|
| `features` | `"<placed feature>": "<step>"`, of the game or of a data pack |
| `caves` | `"<carver>": true`, such as `minecraft:cave`. `false` takes one out |
| `things` | Trees, plants and rocks of our own. [See below](#things-in-a-biome) |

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

#### Things in a biome

In `growth.things`, name each [thing](#thing) by its file id and say where it can grow.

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
| `apart` | `8` | Average spacing in blocks, from 2 to 256 |
| `share` | `1` | Fraction of spots to try, from 0 to 1 |
| `groves` | off | Restrict growth to patches. `share` defaults to 0.5 of the land and `size` to 40 blocks across |
| `rows` | off | Straight rows spaced `between` blocks apart (default 8). Within a row use `apart` |
| `slope` | 0 to 3 | Rise from lowest to highest ground within two blocks. Use `{ "min": 3, "max": 12 }` for slopes |
| `height` | any | Allowed height of the foot, in blocks |
| `water` | dry land | `within` limits distance to water or lava. `depth` allows a foot that many blocks under the surface |
| `beside` | off | Only near a spot for the named thing in this biome. `within` counts from the edge of its room. Cannot be combined with `rows` |
| `room` | by shape | Radius in blocks to reserve, up to 16. Zero ignores spacing from other kinds |

For gaps in a dense wood, lower `share`. For more space between all the trees, raise `apart`.
The average number of attempts per chunk is `256 / apart² × share × groves.share`. In rows use
`apart × between` in the denominator. Omit the grove factor if you leave out `groves`.

Larger things reserve room first. A reserved spot can still fail the terrain checks, so a fern
may grow beside a spot where the boulder never appeared. Growth thins near biome borders.
The foot decides which biome a tree belongs to. Branches can reach into the next one.

### `thing`

A file under `data/<namespace>/slop_biomes/thing/<name>.json` can define a part or a whole thing.
To stand on its own it needs one body. Choose a tree (`trunk`, `crown` or both), a `rock`, a `pool`,
a `patch` of plants or a hand-built `piece`. Add `roots`, `hanging`, `cover` or a `ring` where they fit.

This oak uses three of the [built-in parts](src/main/resources/data/slop_biomes/slop_biomes/thing).

```json
{
  "base": ["slop_biomes:trunk/crooked", "slop_biomes:crown/flat", "slop_biomes:roots/flare"],
  "trunk": { "block": "minecraft:dark_oak_log", "width": 2 },
  "crown": { "block": "minecraft:dark_oak_leaves" }
}
```

For dimensions and counts, give a number or a range such as `{ "min": 3, "max": 6 }`.
Each tree draws its own value. Fractions like `lean` and `share` take a single number from 0 to 1.
Give a block id with optional properties, or weights such as
`{ "minecraft:stone": 3, "minecraft:andesite": 1 }`. The blocks form patches. The fluid in a
pool takes a single id.

| Part | Field | Default | What it means |
|---|---|---|---|
| `trunk` | `shape` | `straight` | `straight`, `crooked`, `fallen` or `stump` |
| | `block` | oak log | |
| | `height` | 6 to 9 | Of a fallen one its length. At most 48 |
| | `width` | `1` | Blocks across, at most 13 |
| | `lean` | `0.3` | How crooked it is, or how far it leans |
| | `taper` | `0.35` | How much thinner it is at the top |
| | `hollow` | `false` | From a width of 5 one can go in |
| `crown` | `shape` | `round` | `round`, `flat`, `ragged` like a spruce, `bare` or `wings` (below). Without a trunk it is a bush or a cushion on the ground |
| | `block` | oak leaves | Any block. Wool and moss work too |
| | `size` | 3 to 4 | From its middle to its edge |
| | `full` | `0.8` | How closed it is. The rest are gaps |
| | `from` | `0.5` | How far up the trunk it begins |
| | `layers` | off | Without a trunk, follow the ground with at most this many layers of leaves, 1 to 16 |
| `roots` | `shape` | `flare` | `flare` into the ground, `stilts` that carry the trunk, or `legs` that rise to a knee like an insect's |
| | `block` | the trunk's | |
| | `length`, `count` | 2 to 4, 3 to 5 | |
| `hanging` | `block` | vine | What hangs down |
| | `tip` | the same | Its lowest block, such as a lantern |
| | `length`, `share` | 2 to 6, `0.15` | How long, and at how many of the places that it could hang from. It stops three blocks above the ground |
| | `from` | `crown` | `crown`, `wood` or `rock` |
| | `cocoon` | off | A cocoon at the end, with `block`, `band`, `length` (3 to 5), `open` (`0.35`), how many have a slit, and `inside`, what shows in it |
| `ring` | `block`, `edge` | podzol, the same | Other ground around a thing. The edge is two blocks wide and thinned out |
| | `size` | 3 to 5 | From the middle to the edge |
| | `plant`, `share` | none, `0.1` | What grows on it, and on how much of it |
| `cover` | `block`, `share` | moss carpet, `0.4` | What lies on it, in patches |
| | `instead` | `false` | It takes the place of the top blocks and doesn't lie on them |
| `rock` | `shape` | `boulder` | `boulder`, `ridge`, `spike`, `arch` or `fan` like a coral |
| | `block`, `size` | stone, 2 to 4 | From the middle to the side |
| | `height`, `width` | 8 to 14, 2 to 3 | Not of a boulder. `width` is how thick an arch, fan or ridge is |
| | `sunk` | `0.3` | How much of a boulder is in the ground |
| | `gap` | `0` | How much of an arch is missing at the top. With `count` these are ribs |
| | `count`, `apart` | `1`, 4 to 5 | Spikes in a group, or arches behind each other |
| | `lobes` | one dome | The rounded parts of a ridge, described below |
| | `angle` | 0 to 360 | Direction of a ridge in degrees, east at 0, south at 90 |
| | `slab` | off | Slab block or mix for rounding the flanks of a ridge. The cover skips half steps |
| `pool` | `block` | water | What is in it |
| | `size`, `depth` | 3 to 6, 1 to 2 | |
| | `bed`, `bank` | clay, the land | Its floor and its edge |
| `patch` | `block`, `size`, `share` | short grass, 2 to 5, `0.5` | Plants, or anything flat |
| | `breadth` | 1 | Width as a fraction of the length, 0.05 to 1 |
| | `angle` | 0 to 360 | Direction of a narrow patch, as for a ridge |
| | `center` | same as `block` | A different block or mix if a plant grows at the middle |
| `piece` | `key`, `layers` | | What each sign stands for, and the layers from the lowest up, each a list of rows. A blank changes nothing |
| | `worn` | `0` | How far it has crumbled, from the top down. Its foot is always left |
| | `follow` | `false` | Each column stands on its own ground, as an old wall does |

For a **ridge**, `size` is half the length. Picture a line from −1 to 1 with the foot at 0.
Arrange up to twelve overlapping domes along it. Each needs an `along` position and a `radius`
along the line. Both ends of the dome must fall within the line. Each dome can also have a
`width` and a `height`, fractions of the whole ridge's width and height. These three sizes
range from 0.05 to 1. The latter two default to 1. The highest dome at each point gives the
surface. The rock fills down to the local ground.

To curve the ridge, give a dome a sideways offset, `side`, from −2 to 2 in half widths.
It defaults to 0. Each ridge gets one random factor between −1 and 1 for all its offsets,
so some ridges lie almost straight and some bend either way. See the
[Heath's ridges](src/main/resources/data/slop_biomes/slop_biomes/thing/turf_boulder.json).
Both ridges and narrow patches take an `angle` or range between −360 and 360.
A patch with `"size": 10, "breadth": 0.2, "angle": 0` runs roughly twenty blocks east to west
and four across.

**Wings** are a crown like a butterfly: a body along the top of the trunk, two feelers and four wings
with an eye on each. `size` is the length of the longer pair and `block` the skin of all four. The
rest is in `wings`:

| Field | Default | What it means |
|---|---|---|
| `lift` | 0.3 to 1.3 | How many blocks they rise for each block outward |
| `vein`, `border`, `rim` | purple terracotta, magenta and purple concrete | Lines from the root, and the two outer bands |
| `pupil`, `iris`, `glow` | black and lime concrete, verdant froglight | The eye |
| `shut`, `blind` | `0`, `0` | How many of the eyes are half shut, and how many are blind |
| `dull` | white terracotta | In a blind eye instead of `iris` and `glow` |
| `band`, `tip` | purple terracotta, magenta concrete | Bands across the body, and the ends of the feelers |

All parts of a winged tree are large or small together. Without a trunk one wing lies on the ground.
It bridges steps of up to five blocks, so one can walk up over it. None of these default blocks burn,
but leaves and wool as the skin do.

A hanging `minecraft:bee_nest` starts with two bees. Give it a short length, room to fly out
and flowers nearby. See the [orchard oak](src/main/resources/data/slop_biomes/slop_biomes/thing/fruit_oak.json).

The mod turns logs and waterlogs blocks where possible. For leaves that decay after felling,
use logs for both the trunk and roots. Bushes and trees with other trunk materials keep their leaves.

**Optional plants.** A file in `data/<namespace>/slop_biomes/with_blocks/<name>.json`
lists the block ids it needs under `requires`. If the game knows them all, the other fields
replace whole fields of the matching `thing` before its children inherit them. Otherwise
the ordinary file stays as it was. For example, a tree can have

```json
{
  "requires": ["slop_blocks:mothshelf"],
  "sides": { "block": "slop_blocks:mothshelf", "share": 0.06 }
}
```

`sides` tries the horizontal faces of trunks and roots, `underside` the bottom faces.
Each face gets a chance of `share` (default 0.05). With `"group": 4`, all faces pointing the
same way in each four-block cube of the grid share that roll on one tree. The group size
ranges from 1 (the default) to 16. The plant must be able to live there.
Attachments stay in the same chunk as their support. See the
[Wingwood files](src/main/resources/data/slop_biomes/slop_biomes/with_blocks).
When that biome is present, new land can have Slop Blocks plants. Without Slop Blocks
the flowers stay the game's. Installing custom blocks requires them on every client.

Under a ceiling, each spot chooses a floor in a space at least four blocks high. Trees can
shorten to fit. For trunks with a reach of up to 16 blocks, the chunk also checks the whole
shape against the recorded roof and fluid surface in each column. Where a branch would go
through the roof or a vine dip into lava, the tree stays out. The `grow` command can make
this check for larger trees too, since the nearby chunks are already there.

A thing can reach up to 32 blocks to each side. `/slop_biomes check` reports larger shapes.
During generation the mod checks for unsupported feet and nearby structures. For very large
shapes it estimates the ground beyond the central chunk, which can miss ravines.

Try `/slop_biomes grow slop_biomes_example:grey_oak 42` with the example pack enabled.
**Use an empty area.** The command writes blocks directly and can change a build.
After editing the file, use `/reload` and try the same seed on similar ground.

`/slop_biomes check` warns above an **estimated** 2,500 blocks per chunk and names the biggest
contributor. It samples 12 shapes of each kind on flat ground and uses the spacing and shares
above. Terrain, crowding and the cost of looking up heights all affect actual [speed](#speed).

### `mood`

These fields go into the game's own biome and reach players without the mod. The game blends
sky and fog at borders. Its "Biome Blend" setting decides how far it mixes the colors of grass,
leaves and water.

| Field | Default | |
|---|---|---|
| `temperature` | `0.8` | -2 to 2. Below 0.15 it snows. Also colors sky, grass and leaves if they have no color |
| `downfall` | `0.4` | 0 to 1. Colors grass and leaves |
| `precipitation` | `true` | Whether it rains or snows at all |
| `sky`, `grass`, `leaves` | by temperature | Colors, such as `#7d8791` |
| `fog`, `water`, `water_fog` | as in plains | |
| `particles` | none | `{ "type": "minecraft:white_ash", "chance": 0.01 }`, with the particle's options if it has any |
| `sounds` | | `loop`, `mood` (now and then in the dark, by default the cave sounds), `extra` (`{ "sound", "chance" }`) and `music` |

For a full example see [the mood of Grey Wood](src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes/mood/grey.json).
The sounds are sound event ids. The chance of an extra sound is per tick. The game chooses when to
start the music, so entering the biome needn't interrupt a piece already playing.

**Optional additions** go under `mood.client`. Grey Moor builds on Grey Wood and puts a top on its fog.
Here are all four fields together, inside `mood`:

```json
{
  "client": { "fog": 0.75, "fog_top": 90, "darken": 0.45, "pulse": 0.7 }
}
```

| Field | Default | What it does |
|---|---|---|
| `fog` | `0` | −1 to 1. Negative values push the fog back. At −1 it starts 40 % of the way through the usual fog and ends at 90 % of view distance if that is farther. At 1, fog starts at a tenth of its usual distance and hides the land at 45 % of its usual distance |
| `fog_top` | none | Height of the camera at which the extra fog is gone. It thins over the last 16 blocks below this. Without a top it reaches every height |
| `darken` | `0` | How much of the sky color to take away, from 0 to 1 |
| `pulse` | `0` | 0 to 1. At 1 the daylight dims by up to 12 % and returns over eight seconds. Packs can't speed it up |

These changes fade in and out as the camera crosses a border. Fog in water, lava and powder snow
and the fog of Blindness and Darkness keep their usual distances. Light changes only in the picture,
so it has no effect on what grows or spawns.

### `life`

A biome without a mob list gets the game's mobs of **plains**, **Nether wastes** or **End
highlands**. The level decides at the spawn site, so the same biome can have different inhabitants
in different dimensions. A dimension using the game's Nether or End type gets that list too.
Other dimensions follow the Overworld.

```json
{
  "mobs": {},
  "day": {
    "minecraft:sheep": { "weight": 3, "group": { "min": 2, "max": 3 }, "limit": 6 },
    "minecraft:cow": { "weight": 1 }
  },
  "night": { "minecraft:skeleton": { "group": { "min": 2 } } },
  "nether": { "minecraft:ghast": { "cost": { "budget": 0.12, "charge": 0.7 } } },
  "end": { "minecraft:enderman": { "weight": 10 } },
  "animals": 0.1,
  "elites": 0.5,
  "families": { "minecraft:skeleton": 4 },
  "boss": "slop_bosses:bula"
}
```

- Each of `day`, `night`, `nether` and `end` is a **complete list**. A missing list uses `mobs`,
  which works everywhere as before. If that is missing too, the dimension decides. An empty
  object means none. Write `"life": { "mobs": {} }` to keep a land empty.
- Night follows the game's sky darkness, even underground. The Nether and End use their own
  lists around the clock. In other lands with fixed time the day list applies. Mobs already there
  stay when the list changes. Structures with their own lists keep them.
- `animals` (0 to 0.99, usually 0.1) is the chance to try a group of animals in a new chunk.
  The game draws again after each group. The list at generation time applies.

| Per mob | Default | What it does |
|---|---|---|
| `weight` | 10 | 0 to 10000. Among its kind, such as monsters or animals. Here three out of four daytime groups are sheep. Zero skips the entry. Use `null` to remove it from a shared list |
| `group` | 1 to 4 | `min` and `max` from 1 to 64 inclusive. How many the game tries to place |
| `limit` | none | 1 to 10000. Stop natural spawns of this type when this many are alive in the target chunk, at any height. In new chunks it counts animals placed during generation. Mobs may still walk in |
| `cost` | none | The game's density limit, as for ghasts in soul sand valleys. Nearby mobs with a `charge` use up the `budget` sooner the nearer they are. Both numbers must be nonnegative |

Light, ground, space, mob caps and each creature's own rules still apply. A failed attempt can
leave a smaller group. Spawners, eggs and commands draw from none of these lists.

**With Mob Affixes**, `elites` multiplies the chance of getting any tier. `families` multiplies
it again for individual entity ids. Both factors default to 1 and take 0 to 100. Here a mob that
usually has a 28% chance gets 14%, and a skeleton gets 56%. The chance stops at 100%.
The proportions between tiers and the rules for unlocking them stay the same.

**With Slop Bosses**, `boss` is an entity id. Bula gives a possible arrival site in a biome
that names him three times the weight. He can still appear elsewhere. Naming him never summons
him or changes how often he comes. A fixed event such as Celophane's landing has no site to pick.
Both integrations are optional. Without the other mods these fields have no effect.

### `places`

With [Slop POI](../poi/README.md#biome-preferences) and Slop Core 0.43.0 or newer,
a biome can choose among the places in your data packs. Both mods can run alone.
Neither includes the core, so install it if no other mod brings it.

```json
{
  "chance": 0.5,
  "kinds": { "mine:crypt": 3, "mine:tower": 1 },
  "styles": { "mine:basalt": 4, "mine:timber": 0 }
}
```

- `chance` is the share of viable starts to keep, from 0 to 1. The default is 1.
  Here half pass on average. Terrain and planning can still rule a place out.
- `kinds` lists the ids of `poi` files. An empty or missing map leaves all in play.
  Otherwise only listed places with positive weights qualify. Divide each weight by
  that place's `rarity`. At equal rarity the crypt here gets three times the tower's
  weight if they share a kind of site.
- `styles` multiplies each place's own weights. Missing factors are 1. Here basalt
  gets four times its usual weight and timber drops out. A style the place lacks
  can't be added this way. If all its weights become zero it keeps its original choices.
- Both maps take numbers from 0 to 100. Use full ids. A missing place or style needs
  no matching mod to load the biome.

The structure tag and the place's `site.biomes` still apply. With these preferences
the strip by the walls takes `ground.top` at floor height, including `above`. To get
only that effect write `"places": { "chance": 1 }`. An absent or empty part and the
old lists such as `{ "mine:crypt": true }` change nothing.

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
| `shares` | none | Override `share` for individual biome ids explicitly set to `true` in `instead_of`. For example, `"shares": { "minecraft:taiga": 0.03 }` asks for 3% of taiga while other sources use `share`. The usual settings and limits apply to both |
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
is wrong; after `/reload` it sees changed files. **The world only takes them over with the next
start**: the game fixes its biomes when it loads, and neither `/reload` nor the mod can change them in
a running world. `/slop_biomes reload` only says so, and the log does after every `/reload`.

## Commands

All are for operators.

| Command | |
|---|---|
| `/slop_biomes list` | Every biome from files: whether new land of this world gets it and if not why, in which dimensions, how much or how rare, and in place of which of the game's biomes |
| `/slop_biomes here` | The biome you stand in, the one the game had chosen there without us, and the file and data pack it comes from. It also says if the map of today has another one there, as in land made before a file changed |
| `/slop_biomes nearest <biome> [within]` | Where the nearest land of one of ours is, with a place to click that teleports there. It looks 16384 blocks around you, or as far as you say, up to 65536, on a thread of its own, so the world runs on. No land is made for it. For the game's biomes use `/locate biome` |
| `/slop_biomes map [blocks]` | The dimension as a picture, see [below](#the-map) |
| `/slop_biomes check` | What is wrong with the files |
| `/slop_biomes grow <thing> [seed]` | Put one [thing](#thing) on the ground here. Leave out the seed to try a new shape |

`here` and `nearest` answer for the dimension you are in; for another one use
`/execute in minecraft:the_nether run slop_biomes ...`.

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

**A world of one biome.** This shows the blocks and growth. The height trial needs an ordinary world.

- In the game: create a world, select the pack under More > Data Packs, then choose "Example: Grey
  Wood" or "Example: Grey Moor" as world type. For any other biome choose "Single Biome", then
  Customize.
- On a new server, in `server.properties`:
  `initial-enabled-packs=vanilla,fabric,slop_biomes:example` and
  `level-type=slop_biomes_example:grey_wood`.

**Over land that is there.** `/fillbiome ~-30 ~-10 ~-30 ~30 ~10 ~30 slop_biomes_example:grey_wood`
shows sky, colors, particles and mobs. Ground and growth are made together with the land, so they
don't change.

## A new biome, from nothing

This is Rust Heath, a dry heath in place of some plains and savannas, as `mine:rust_heath`. Steps 1 to
4 were followed in the game to write this.

**1. A data pack.** In a world's folder make `datapacks/my_biomes`, with the file `pack.mcmeta`:

```json
{ "pack": { "pack_format": 48, "description": "My biomes" } }
```

**2. The biome**, in `datapacks/my_biomes/data/mine/slop_biomes/biome/rust_heath.json`. `mine` and
`rust_heath` are the two halves of its id.

```json
{
  "ground": {
    "top": "minecraft:coarse_dirt",
    "below": "minecraft:dirt",
    "cliff": "minecraft:terracotta",
    "patches": { "minecraft:red_sand": { "share": 0.25, "size": 16, "edge": "frayed" } }
  },
  "growth": {
    "base": "slop_biomes:overworld",
    "features": {
      "minecraft:patch_dead_bush_badlands": "vegetal_decoration",
      "minecraft:forest_rock": "local_modifications"
    }
  },
  "mood": { "sky": "#a08a7a", "fog": "#b59c86", "grass": "#8a6a3a", "precipitation": false },
  "life": "slop_biomes:overworld_night",
  "location": {
    "minecraft:overworld": {
      "instead_of": { "minecraft:plains": true, "minecraft:savanna": true },
      "share": 0.15
    }
  }
}
```

`growth` builds on the mod's own `slop_biomes:overworld`, which brings caves, ores and springs.

**3. Its tags**, so that the game counts it to the Overworld, in
`datapacks/my_biomes/data/minecraft/tags/worldgen/biome/is_overworld.json`:

```json
{ "values": [{ "id": "mine:rust_heath", "required": false }] }
```

**4. Start the world** again (or the server: its world folder is `world`). Then, as an operator:

```
/slop_biomes check                      "1 of 1 biomes from files can be used", or what is wrong
/slop_biomes list                       mine:rust_heath: used
/slop_biomes nearest mine:rust_heath    where it is, with [Teleport] to click
/slop_biomes here                       once there: it, the game's choice, and your file
```

Click `[Teleport]`, and you stand in it. In a world you had before, only land that nobody has visited
gets it, so go far enough. `/slop_biomes map` shows how much land it got.

**5. Change and look again.** After a change to the files, `/slop_biomes check` says at once if they are
right, and the world takes them over when it is started again. Land that was made stays as it was.

## Judging a biome

**Pictures.** In this project, one command opens a new world, finds the biome, draws the map around it
and takes four pictures from the real game, in the middle, across the border, from above and at night:

```sh
./gradlew :testbed:runBossShots -Pbiome=slop_biomes_example:grey_wood
```

For a biome of your own pack, put the pack's folder into `testbed/run/shots/datapacks/` and add
`-Ppacks=file/my_biomes`. The pictures are in `testbed/run/shots/screenshots`, named after the biome:
`rust_heath_map.png`, `rust_heath_middle.png` and so on. The world's seed is always 1, so the same
files give the same spots, and pictures from before and after a change can be laid side by side. It
needs a screen, or Xvfb. In a longer script for the picture tool the step is `biome <id>`, and
`packs <ids>` switches packs on.

To compare Grey Wood at the same spots, run without a shader pack. These are the steps for
`BossShots` and `BiomeShots`. The switch only changes the running client. The integrated server
keeps the example pack and the game still draws the ordinary biome in both sets.

```sh
./gradlew :testbed:runBossShots -Pshots='5 biome_client off;10 biome slop_biomes_example:grey_wood plain;15 biome_client on;20 biome slop_biomes_example:grey_wood extra'
```

The script waits for each set to finish. Compare `plain_border.png` with `extra_border.png`
and `plain_middle.png` with `extra_middle.png` in `testbed/run/shots/screenshots/`.

**A landform.** Grey Moor lies in a basin. This finds one in a fresh normal world with seed 1:

```sh
./gradlew :testbed:runBossShots -Pshots='10 biome slop_biomes_example:grey_moor basin'
./gradlew :mods:biomes:runBiomeTimes -PshapeTimes
```

The second one times the same land with and without its landform, and counts over many seeds how far
the nearest one is and whether water runs in. It writes `mods/biomes/build/run/times/shape_times.txt`.
Times differ a lot on a busy machine, so run it several times. With `-Pbiome=<id>` it only takes the
time.

**Shared land.** The game tests check all seven everyday lands on seeds 1, 382 and 418.
They also compare the Wingwood basins alone and among the seven. Use
`./gradlew :mods:biomes:runGameTest -PwideBiomeSurvey` to double the width of that
comparison from 192 to 384 points at 256-block intervals. Looking for a basin in each
square takes time. The wide test checks that the Wingwood takes 0.8% to 1.2% of dry land
on each seed. All seven ordinary lands still had over 1% each on every map. The ordinary
climate survey always uses 384 points per side.

**Time for a whole biome.** How long a chunk takes with and without each biome, for all of them or for one:

```sh
./gradlew :mods:biomes:runBiomeTimes
./gradlew :mods:biomes:runBiomeTimes -Pbiome=slop_biomes_example:grey_wood
```

It starts a server with the biomes of the examples and the tests, and every dimension a second time
under an id that no biome names: the same seed makes the same land there, without ours. In up to six
lands of each biome it makes 8 x 8 chunks on both sides and writes the table to
`mods/biomes/build/run/times/biome_times.txt`. It is run by hand and fails nothing. To time a biome of
your own, put it into the test data for the run.

**Don't trust small differences.** These runs were made before the ground got its shares and patches, so
the numbers only show how far runs differ. Three runs on a computer that was busy with other builds, as
milliseconds on the clock for a chunk, with the biome and without it. Runs 2 and 3 were equal; run 1
still kept the chunks of earlier squares in memory, which the game ran out of when it stopped.

| | Run 1 | Run 2 | Run 3 |
|---|---|---|---|
| Grey Wood | 65 / 66 | 133 / 118 | 123 / 114 |
| Grey Moor | 71 / 73 | 112 / 109 | 113 / 122 |
| Ash | 27 / 29 | 48 / 51 | 87 / 102 |

Between the two equal runs the same number moved by up to 1.8 times (Ash, 48 and 87), and run 1 was
three times as fast as run 3 there. Processor time wasn't much steadier. Within one run, with and without
were 15 % apart at most, in both directions for Grey Wood and Grey Moor. So
these three cost nothing that such a computer can show. Compare the two columns of one run only, on a
computer that does nothing else, and run it twice.

### Checking the Wingwood

Run `./gradlew :mods:biomes:runBiomeTimes -PwingwoodSurvey` to include Slop Blocks for this
survey alone. Read `mods/biomes/build/run/times/biome_times.txt`. With the seven ordinary
Overworld biomes, the Wingwood covered 1.07%, 1.15% and 1.16% of dry land on seeds 1,
382 and 418. The survey takes 384 by 384 points at 256-block intervals, excluding oceans
and rivers from the denominator. All 323 basin sites within reach of 60,000 blocks matched
the sites with the Wingwood alone. For each of the 139 centers within 40,000 blocks the
survey measures the distance to the nearest other center.

With seed 380, the central 96 by 96 squares of six basins held 6,916 plant blocks across all
six species. From starts near the middle the search reached all eight sectors of the rim in
each basin. It requires two blocks of headroom and allows one block up and up to three down.

Of 274,423 reachable positions inside those rims, 164,352 (59.9%) had zero block light and passed
the game's zombie placement check. That measures possible sites. Sky light, random rolls and
the number of monsters already nearby still matter.

The same run timed decoration in two fixed biomes at matching coordinates, using the method
below. Cherry grove ran first. Its five rounds took 4.12, 3.74, 2.91, 2.38 and 2.62 ms per chunk.
The Wingwood took 11.07, 16.80, 2.92, 1.85 and 1.89. Both medians were 2.9 ms per chunk.
The wide spread makes a speed ranking unreliable. This excludes shaping the basin.

For the border and overhead views at night too, use the picture step
`biome slop_biomes:wingwood wingwood night_views`.

## Speed

We timed the `FEATURES` step after the terrain and its neighbors were ready. That includes
the game's own decoration. Each result is the median wall time per chunk over five rounds
of 100 chunks, with one chunk worker.

| Land | ms per chunk |
|---|---:|
| Bare land, two dimensions | 0.4 to 0.6 |
| Minecraft forest | 4.8 |
| Minecraft dark forest | 6.5 |
| Rust Wood (dense test forest) | 4.6 |
| Grey Wood (sparse test forest) | 4.6 |
| Giants before the leaf change | 11.8 |
| Giants after the leaf change, two runs | 6.4 and 5.7 |

The original run shared a busy computer with other work. During the two new giants runs,
the computer averaged 44% and 47% CPU use, including warm-up. The new runs timed giants
alone. Other code changed too, so the difference can't tell us how much skipping ground
lookups under leaves saved.

Both forests took the same time at different densities. The block warning is a guide.
These measurements don't establish a threshold for slow generation.

To repeat the giants measurement, run

```sh
./gradlew :mods:biomes:runBiomeTimes -Pbiome=giants
```

This test biome has no location. The timer gives it a dimension of its own, skips two warm-up
rounds and writes the rounds, median and separate block estimates to
`mods/biomes/build/run/times/biome_times.txt`.

## Players without the mod

They can join and see the sky, colors, particles and sounds of each biome, as the server sends all
of that at login, in full. The mod adds nothing to any list that the game compares with the player's.
The client receives extra settings through `slop_biomes:atmosphere_v2`. Older clients
using `slop_biomes:atmosphere` skip additions for biomes with negative fog. Without the mod or
a translation pack the player also gets only the biome's id as its name.

## First visits

`io.github.virtuouz.slop.biomes.api.BiomeEvents.FIRST_VISIT` is a Fabric event on the server.
It gives listeners the `ServerPlayer` and the `Holder<Biome>`, including its id and tags. The first
tick standing in a loaded biome counts, including at login and in the game's biomes. Each id counts
once per player across the dimensions of a save. The record stays with the player through death
and restarts. Visits before the server installed Slop Biomes are unknown.

A mod can keep its listener in a separate class loaded only when Fabric reports
`isModLoaded("slop_biomes")`. In that class, for example:

```java
BiomeEvents.FIRST_VISIT.register((player, biome) -> {
    ResourceLocation id = biome.unwrapKey().orElseThrow().location();
    // The listener can use the id, biome tags and the player's current position here.
});
```

The signal itself shows nothing. Slop Titles still notices biomes on the player's side, waits as
long as its trigger says and checks its own history. There is no second card. A server listener
such as Slop Events can act without Titles or a mod on the player's side.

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
- `OwnBiome` hangs on the game's `Biome` and holds the ground, the height offset, `places`, `location` and `mood.client`.
  `SlopBiomes.placeable` lists those that new land may get.
- `AtmosphereMessage` sends the additions at login. `BiomesClient` samples the camera's biome once
  per client tick and `Blend` eases the effects over time. Rendering uses the values already found.
- `layer/Layer` answers for each 4 x 4 x 4 blocks whether one of ours takes the place of the game's
  choice. `Areas` cuts the dimension into irregular areas, each of which draws a number. `Shares` says
  for each kind of land who has which number. A rare biome has places instead: one area in each square
  of its own grid, the first of 64 tries that is mostly land it may have. Everything follows from seed
  and position, and what is remembered only saves time, so threads share it without locks.
- `Layers` hangs the layer on the climate of a level, which everyone who asks for a biome has to bring
  along. So structures, commands and chunks all get the same answer.
- `GrowthNumbers` numbers what grows in the game's biomes as if ours weren't there and ours after that.
  Otherwise trees and ores in the game's own biomes would stand elsewhere than without the mod.
- `Landforms` finds the place of each landform while `Layer` looks for the place of its rare land, and
  says for each column how far the land moves. `Terrain` adds that to the depth input of the seeded
  router's final density, only for chunks near a landform. The `NoiseChunk` constructor serves both
  advance structure queries and real chunks. The climate and saved noise settings stay as they are.
  Unrecognized depth graphs or cell sizes get no landforms. `AquiferMixin` keeps water out.
  `ShapeClimate` keeps its lookups out of the game's per-thread tie breaker.
- `GroundRule` lays the ground over the dimension's own rules while a chunk is made, also over those
  that other mods add. The dimension's settings aren't changed, so nothing of it is saved with a
  world. `GroundLayer` chooses the blocks, `GroundNoise` says where patches and waves are.
- A chunk is made before its neighbors, so the ground can't ask what is beside it. That is why pools
  lie level with the sea, and why the sides of islands and the Nether's walls are `rock`, the whole
  inside, and not only what shows.
- `LifeMaker` builds the lists once. `SpawnTables` keeps them on the biome's spawn settings. The
  chunk generator uses the same entries for drawing and checking a group. The natural spawner
  also looks up density costs and animals for new chunks there. `CoreLife` shares preferences
  when another mod brings Slop Core 0.37.0 or newer.
- `GrowthOrder` is the one order for all growth.
- `growth/Grower` runs before the game's vegetation. The new shapes take no feature numbers.
  `Spots` picks candidates from the seed, `shape/` draws them, `Palette` chooses block states
  and `Writer` settles overlaps.
- `BareLand` records heights after carving so neighbors can see the same ground regardless of
  generation order. Only unfinished chunks save it.
- A chunk can write one chunk beyond its borders. It handles things with a reach of up to 16
  blocks alone. For larger shapes, nine chunks share the work. They use the middle chunk's
  recorded terrain and `HeightGuess` beyond it. If an old middle chunk lacks that record, they
  skip the large shape. Changing packs or removing the mod while chunks are unfinished can
  still leave a partial shape at the edge of explored land.
- A new part of the format gets a record with a codec in `data/` and a line in `PartKind`.

`./gradlew :mods:biomes:test :mods:biomes:runGameTest` runs the tests without the core.
`:testbed:runGameTest` counts the same [residents](src/gametest/resources/data/slop_biomes_test/slop_biomes/life/residents.json)
with Mob Affixes. For a share *p* in *n* independent draws, the expected count is *np* and
the variance is *np(1 − p)*. The tests allow five standard deviations either way and fix the seeds.
For elites, *n* is the count of that family.
