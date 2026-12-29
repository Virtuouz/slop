# Adding a block to Slop Blocks

For Fabric on Minecraft 1.21.1. Install Fabric API and Slop Blocks on the server and every client.
A small mod can be just a zip of files with the extension `.jar`. Put the following files at its
root, zip the contents, put the jar in `mods` on both sides and restart. No Java or Gradle needed.

## A stone cube

`fabric.mod.json`

```json
{
  "schemaVersion": 1,
  "id": "old_hill",
  "version": "1.0.0",
  "name": "Old Hill",
  "depends": { "slop_blocks": ">=0.1.0" },
  "custom": { "slop_blocks:blocks": ["slate"] }
}
```

Slop Blocks reads that list from each Fabric mod at common startup, before block and item
registration closes. The namespace is the mod id. Use lowercase letters, digits, underscores
and hyphens in the local name. Leave registration to Slop Blocks. It adds the matching item too.
Check the log for missing files or names already taken.

`slop_blocks/slate.json`

```json
{ "kind": "cube", "sound": "stone", "hardness": 1.5, "requires_tool": true }
```

- Draw your own opaque 16 by 16 picture in `assets/old_hill/textures/block/slate.png`.
- In `assets/old_hill/blockstates/slate.json` put
  `{"variants":{"":{"model":"old_hill:block/slate"}}}`.
- In `assets/old_hill/models/block/slate.json` put
  `{"parent":"minecraft:block/cube_all","textures":{"all":"old_hill:block/slate"}}`.
- In `assets/old_hill/models/item/slate.json` put `{"parent":"old_hill:block/slate"}`.
- In `assets/old_hill/lang/en_us.json` put `{"block.old_hill.slate":"Slate"}`.
- In `data/minecraft/tags/block/mineable/pickaxe.json` put `{"values":["old_hill:slate"]}`.
  With `requires_tool` a suitable tool must be able to harvest the block or it drops nothing.
- In `data/old_hill/loot_table/blocks/slate.json` put

```json
{
  "type": "minecraft:block",
  "pools": [{
    "rolls": 1,
    "entries": [{ "type": "minecraft:item", "name": "old_hill:slate" }],
    "conditions": [{ "condition": "minecraft:survives_explosion" }]
  }]
}
```

Try `/give @s old_hill:slate` and break a placed block with a pickaxe in Survival.
For crafting, add a normal recipe under `data/old_hill/recipe/`.

## A plant

See [the six examples](../mods/blocks/src/main/resources/slop_blocks) and
[their assets](../mods/blocks/src/main/resources/assets/slop_blocks).
Plants have no collision. Their selection box and their pictures are independent.

| Field | Meaning |
| --- | --- |
| `kind` | Required. `cube`, `floor`, `ceiling`, `wall` or `tall` |
| `support` | Required for plants. Block tag id without #, such as `minecraft:dirt` |
| `width`, `height` | Plant size in sixteenths, 1 to 16, default 14 and 16. Width is depth on walls. Height applies to each half of a tall plant |
| `sound` | `stone` (cube default), `grass` (plant default), `wood`, `roots` or `fungus` |
| `hardness` | Zero or more. Defaults to 1.5 for cubes and instant breaking for plants |
| `requires_tool` | Defaults to false |
| `light` | Real block light, integer 0 to 15, default 0 |
| `compost` | Chance from 0 to 1, default 0 |

Wall models face north with the support to the south. Give the blockstate all four horizontal
`facing` variants. For `tall`, give it `half=lower` and `half=upper` and drop only from the lower
half. For luminous details, use a cutout face with `"tintindex": 1` in a plant model. The Fabric
renderer gives those pixels full brightness independently of block light. Leave ordinary faces
untinted. Look at Stillwing for a wing and its matching mask.

## Changes and removal

A resource pack can replace names, models and textures. A data pack can change support tags,
mining tags, recipes, loot and world generation. Neither alone can register a new block or
item. By the time the game loads a world's packs those registries are frozen. Changing the
startup file needs a restart. A new behavior beyond these kinds needs code.

Keep ids and state properties stable. Back up the world before changing or removing mods.
Missing ids can leave air in chunks and empty slots in inventories. Packs that require them
can also prevent a world from loading. Stop before saving, put the original jars back and restore
the backup. Reinstalling a jar cannot bring back blocks already saved as air.
