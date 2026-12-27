title: Fire that moves
state: done
issues: 400

No flame and no ember on our items, blocks and armor stands still. A resource pack can let its own move, too.

### An item
The file `assets/<pack>/moving/item/<name>.json` belongs to the model `models/item/<name>.json`:

{{example mods/armor/src/main/resources/assets/slop_armor/moving/item/gem_old_grudge.json}}

| Field | Meaning |
|---|---|
| `still` | The picture of what stands still |
| `loops` | One or two loops of pictures on top of it. Two of different length repeat only after a long while |
| `frames` | A texture as wide as `still`, with the pictures one under another |
| `millis` | How long each picture shows, in thousandths of a second |

- A pixel that isn't quite solid, with an alpha from 128 to 254, shines in the dark.
- `<texture>_depth.png` says how thick each pixel is: its gray divided by 32. Where pictures overlap, the thickest pixel is seen. Without that file all are as thick as the game's own items.
- It stands still while the game is paused. For players who turned on "Hide Lightning Flashes" it runs at half speed.

### A block
Flames on a block move with the game's own `.mcmeta` files. This file lets the faces with these textures shine in the dark:

{{example mods/armor/src/main/resources/assets/slop_armor/moving/block/armor_workbench.json}}

It lights nothing around it. The item of the block needs a file of its own in `moving/item`.
