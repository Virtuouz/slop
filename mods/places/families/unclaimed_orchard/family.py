"""The Orchard of Unclaimed Names: rows of graves, a tree at the head of each and what its owner carried at the foot."""

import yards
from poi_kit import Family, Model

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

m = Model()
# What was found on each of them. The last grave is for somebody who isn't there yet.
THINGS = ["decorated_pot[facing=south]", "bell[attachment=floor,facing=south]", "lantern", "flower_pot",
          "anvil[facing=east]", "cauldron", "candle[candles=2,lit=false]", "lectern[facing=south]",
          "skeleton_skull[rotation=7]", "jukebox", "carved_pumpkin[facing=south]", None]
for i, thing in enumerate(THINGS):
    x, z = 3 + (i % 4) * 5, 3 + (i // 4) * 7
    if thing:
        for (a, b, c), block in yards.tree(i + 3, "cherry" if i == 5 else "oak", high=3, crown=1.9, lean=0.4).cells.items():
            m.put(x + a, b + 1, z + c, block)
        m.box(x, 0, z + 1, x, 0, z + 3, "rooted_dirt").box(x, 1, z + 2, x, 1, z + 2, "moss_carpet").put(x, 1, z + 3, thing)
    else:
        # Open: mud at the bottom, the earth beside it, and a spade.
        m.box(x, 0, z + 1, x + 1, 0, z + 3, "mud")
        m.box(x - 1, 1, z + 1, x - 1, 1, z + 3, "coarse_dirt").put(x - 1, 2, z + 2, "coarse_dirt").put(x - 2, 1, z + 2, "coarse_dirt")
        m.put(x - 1, 2, z + 3, "oak_fence").put(x - 1, 3, z + 3, "oak_trapdoor[facing=south,half=bottom,open=true]")
        m.put(x, 1, z, "oak_sapling")
# The path between the rows, with a wall that is older than the trees.
for z in (8, 15):
    for x in range(1, 21):
        if (x * 7 + z) % 5:
            m.put(x, 0, z, "dirt_path")
for x in range(0, 22):
    if x not in (9, 10, 11, 12):
        m.put(x, 1, 23, "mossy_cobblestone_wall" if x % 3 else "cobblestone_wall")
    if (x * 5) % 7 > 1:
        m.put(x, 1, 0, "mossy_cobblestone_wall")
for x in range(9, 13):
    m.put(x, 0, 23, "dirt_path").put(x, 0, 22, "dirt_path")
for y in range(16, 23):
    m.put(10, 0, y, "dirt_path").put(11, 0, y, "dirt_path")
for x in (8, 13):
    m.box(x, 1, 23, x, 3, 23, "stripped_dark_oak_log[axis=y]").put(x, 4, 23, "lantern")
m.box(8, 4, 22, 13, 4, 22, "dark_oak_slab[type=bottom]").box(9, 3, 23, 12, 3, 23, "air")
for x, z in ((1, 8), (20, 8), (1, 15), (20, 15)):
    m.put(x, 1, z, "cobblestone_wall").put(x, 2, z, "lantern")
f.scene("unclaimed_orchard", m.drawing(), f.land("open_land"))
