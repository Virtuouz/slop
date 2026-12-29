# Slop Packs

For Minecraft 1.21.1 with Fabric. Six backpacks, worn in a place of their own beside armor or an
elytra. It needs Slop Core, which its jar brings along, and none of the other Slop mods. The server
and the players need it.

| Pack | Rows of 9 slots | Made from |
|---|---|---|
| The Satchel | 1 | leather and string |
| The Bedroll | 2 | the Satchel, copper and wool |
| The Bundle | 3 | the Bedroll, iron and chains |
| The Shrine | 4 | the Bundle and steel |
| The Shell | 5 | the Shrine, leather and two of the diamond level |
| The Coffin | 6 | the Shell, leather and two of the netherite level |

- **Making.** Each needs the empty pack before it. A full one is refused, and the crafting table says
  so. A name given on an anvil stays.
- **Opening.** Use the pack in your hand, or press **B** for the one you wear.
- **Wearing.** Sneak and use it, or press the button in its window. A pack that is already on your
  back comes into your hand.
- **Looks.** In the window you choose how your pack looks: full, small or hidden. Everybody sees what
  you chose. The slots stay the same.
- **Dying** treats it like the rest of your inventory: it drops with all that is in it, and stays on
  your back with `keepInventory`. With Slop Graves it goes into the grave, and
  from there back onto your back with all that is in it. If you wear another pack by then, it comes
  into your inventory.
- **Not in a pack:** other packs and shulker boxes. Packs don't fit into shulker boxes and bundles
  either.
- A pack that burns or is blown up spills what is in it. The Coffin doesn't burn.

## Materials

The recipes ask for item tags, so that all metals of a level work, also those of other mods. Datapacks
can add more to `slop_packs:materials/copper`, `iron`, `diamond` and `netherite`. Steel is
`c:ingots/steel`.

Without a mod that has steel, the Shrine is made from blocks of iron and coal, which
is what steel is made of.

`slop_packs:not_in_packs` is an item tag for more things that must not go into a pack.

## Settings

`config/slop_packs.json` on the server, read again by `/slop reload`.

| Setting | Default | What it does |
|---|---|---|
| `rows.leather` … `rows.netherite` | `1` … `6` | Rows of slots, from 1 to 6. After lowering them, you can empty the lost rows but cannot refill them, even with Shift-click |
| `small_percent` | `55` | How large a small pack is, next to a full one |

`config/slop_packs_client.json` in each player's own game.

| Setting | Default | What it does |
|---|---|---|
| `look` | `full` | How everybody sees your pack: `full`, `small` or `hidden`. The window sets it |
| `detail_blocks` | `24` | Farther away only the large parts of a pack are drawn |

The key is in the game's controls under Slop Packs.

## For developers

What a pack holds is the item component `slop_packs:contents`, a list of `slot` and `item`. Items of a
mod that is missing are kept as they are until it is back. A worn pack is saved with the player.

The models and pictures in `assets/slop_packs` are written by `art/scripts/export.mjs` from the
drawings in `art`. Change those, not the files. Resource packs can replace
`pack_models/<kind>.json` and `textures/entity/pack/<kind>.png`.
