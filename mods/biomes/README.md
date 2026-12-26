# Slop Biomes

Biomes put together from files, for Minecraft 1.21.1 with Fabric. It is server side: players don't
need it. It needs Fabric API and nothing else, no Slop core and none of the other Slop mods.

**The mod doesn't place biomes in ordinary worlds yet** (that is #379), so nothing new appears in a
world. It turns the files of data packs into biomes of the game, which commands, tags and other mods
know like any other. [Trying it out](#trying-it-out) says how to see them.

## Settings

`config/slop_biomes.json`, read when the server starts and on `/reload`.

| Setting | Default | What it does |
|---|---|---|
| `enabled` | `true` | New land gets our biomes at all |
| `common` | `1` | How common they are, 0 to 10, as a factor on what each file says |
| `left_out` | `[]` | Ids of biomes that new land never gets |

They only decide what new land gets, so until #379 they change nothing. A biome that is switched off
stays known to the game, and land that has it keeps it.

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
| `location` | Where in the world it is. **Read, but without effect** until #379 | |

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

Blocks are written as in commands, such as `minecraft:basalt[axis=y]`.

| Field | Default | |
|---|---|---|
| `top` | the dimension's | The top block |
| `below` | the dimension's | The blocks under it |
| `depth` | `3` | How many of those, 0 to 15 |
| `cliff` | none | Instead of both on steep land. Not in the Nether, whose ceiling hides the land |
| `under_water` | none | Instead of both under water, and under lava |
| `patches` | `{}` | Other blocks for the top: `"<block>": { "noise", "min", "max" }`. A block is used where the noise is between the two values. The first that fits wins |

`noise` is one of the game's, `minecraft:surface` by default. Its values are mostly between -1 and 1,
and near 0 most often.

In the Overworld the floors of caves stay as they are. In the Nether and the End every floor gets the
ground. Bedrock always stays. Other biomes aren't touched.

### `growth`

| Field | |
|---|---|
| `features` | `"<placed feature>": "<step>"`, of the game or of a data pack |
| `caves` | `"<carver>": true`, such as `minecraft:cave`. `false` takes one out |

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

Trees and rocks from parts of our own are #382. They will be a new field here.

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

### Tags

Structures and some mobs look for a biome's tags. They are ordinary tag files, such as
`data/minecraft/tags/worldgen/biome/is_overworld.json`. **Write `required: false`**, or the tag breaks
for the whole game when the biome is gone:

```json
{ "values": [{ "id": "slop_biomes_example:grey_wood", "required": false }] }
```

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

## Trying it out

The mod has a data pack "Slop Biomes: example" with two biomes, `slop_biomes_example:grey_wood` and
`slop_biomes_example:grey_moor`. It is switched off. Its files are
[here](src/main/resources/resourcepacks/example/data/slop_biomes_example/slop_biomes), to copy from.

**A world of one biome.** This shows everything.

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

## How it works

- `build/Joining` waits until the game has read all registries of a world and hasn't closed them yet.
  There `Assembler` reads the files, `Parts` lays them over each other, and `Maker` turns them into
  ordinary biomes. The files themselves are in no registry.
- `OwnBiome` hangs on the game's `Biome` and has what that can't hold: the ground, `places` and
  `location`. `SlopBiomes.placeable` lists those that new land may get; the layer of #379 starts there
  and multiplies by `settings().common()`.
- `GroundRule` lays the ground over the dimension's own rules while a chunk is made. The dimension's
  settings aren't changed, so nothing of it is saved with a world.
- `GrowthOrder` is the one order for all growth.
- A new part of the format gets a record with a codec in `data/` and a line in `PartKind`.

`./gradlew :mods:biomes:test :mods:biomes:runGameTest` runs the tests.
