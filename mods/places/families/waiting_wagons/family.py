"""The Waiting Wagons: five covered wagons in a ring, a cold fire, and a gap where the sixth stood."""

import math

from poi_kit import Family, Model, filled  # noqa: F401

family = f = Family(FOLDER)  # noqa: F821, build.py sets it


def wagon(cover="white_wool", burned=False):
    """Six long, its tail open to the south. Four wheels, a bed and a cover on hoops."""
    m = Model().box(0, 1, 0, 2, 1, 5, "spruce_planks")
    for z in (1, 4):
        for x, side in ((-1, "west"), (3, "east")):
            m.put(x, 0, z, f"dark_oak_trapdoor[facing={side},half=bottom,open=true]").put(x, 1, z, f"dark_oak_trapdoor[facing={side},half=bottom,open=true]")
        m.put(1, 0, z, "stripped_spruce_log[axis=x]")
    m.put(1, 0, -1, "spruce_fence").put(1, 1, -1, "spruce_slab[type=top]").put(1, 0, -2, "spruce_slab[type=bottom]")
    for z in range(6):
        for x in (0, 2):
            m.put(x, 2, z, "spruce_trapdoor[facing=" + ("east" if x == 0 else "west") + ",half=bottom,open=true]" if burned else cover)
        if not burned:
            m.put(0, 3, z, cover).put(2, 3, z, cover).put(1, 4, z, cover)
    if burned:
        for z in (0, 3, 5):
            m.box(0, 2, z, 0, 3, z, "dark_oak_fence").box(2, 2, z, 2, 3 if z else 2, z, "dark_oak_fence")
        return m.put(1, 1, 2, None).put(0, 1, 3, "coal_block").put(1, 1, 3, "coal_block").put(2, 1, 4, None)
    m.box(1, 2, 0, 1, 3, 0, cover)
    return m.put(0, 2, 5, cover).put(1, 2, 5, None).put(1, 2, 3, None)


loads = [[(1, 2, 1, "barrel[facing=up]"), (1, 2, 2, "chest[facing=south]")], [(1, 2, 1, "red_bed[facing=north,part=head]"), (1, 2, 2, "red_bed[facing=north,part=foot]")],
         [], [(1, 2, 1, "hay_block[axis=z]"), (1, 2, 2, "barrel[facing=south]"), (1, 3, 1, "hay_block[axis=z]")], [(1, 2, 1, "loom[facing=south]"), (1, 2, 2, "white_wool")]]
m = Model()
for i, load in enumerate(loads):
    w = wagon(burned=i == 2, cover="white_wool" if i != 4 else "light_gray_wool")
    for x, y, z, block in load:
        w.put(x, y, z, block)
    for _ in range(i // 1 % 4 if i < 4 else 0):
        w = w.turned()
    at = [(-1, 1, -14), (14, 1, -2), (2, 1, 14), (-14, 1, 2), (-11, 1, -14)][i]
    m.add(w, *at)
# The fire is out, the soup stands, six bowls.
m.put(0, 1, 0, "campfire[lit=false]").put(0, 1, 1, "cauldron")
for i in range(6):
    a = i * math.pi / 3
    x, z = round(math.cos(a) * 3.4), round(math.sin(a) * 3.4)
    m.put(x, 1, z, "stripped_spruce_log[axis=" + ("z" if abs(x) > 2 else "x") + "]")
    m.put(round(math.cos(a) * 2.2), 1, round(math.sin(a) * 2.2), "flower_pot")
for x in range(-7, 8):
    for z in range(-7, 8):
        if math.hypot(x, z) < 4.4 and (x * 3 + z * 5) % 4:
            m.put(x, 0, z, "coarse_dirt")
# The ruts of the sixth, out through the gap in the east.
for i in range(13):
    m.put(6 + i, 0, 8 + i // 3, "dirt_path").put(6 + i, 0, 11 + i // 3, "dirt_path")
f.scene("waiting_wagons", m.drawing(), f.land("open_land"), max_slope=2)
