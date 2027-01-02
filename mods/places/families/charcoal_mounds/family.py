"""The Charcoal Burners' Clearing: two mounds that smoke, and a third that somebody has opened."""

import math
import random

import yards
from poi_kit import Family, Model

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

r, m = random.Random(2), Model()


def mound(cx, cz, wide, opened=False):
    """A dome of earth over stacked logs, with a smoking hole on top."""
    high = wide + 1
    for x in range(-wide - 1, wide + 2):
        for z in range(-wide - 1, wide + 2):
            for y in range(1, high + 1):
                d = math.sqrt(x * x + z * z + (y * 0.95) ** 2)
                if d > wide + 0.45:
                    continue
                if opened and z > 0 and x > -2 and z + x * 0.5 > 0.5 and y < high:
                    continue
                shell = d > wide - 0.9
                block = ("podzol" if (x * 3 + y * 5 + z) % 4 else "coarse_dirt") if shell else ("coal_block" if (x + y * 2 + z) % 3 else "stripped_dark_oak_wood[axis=y]")
                m.put(cx + x, y, cz + z, block)
    for a, b in ((0, 0),):
        m.put(cx + a, high, cz + b, "campfire[lit=true]").put(cx + a, high - 1, cz + b, "hay_block[axis=y]")


mound(0, 0, 4)
mound(12, -2, 3)
mound(6, 9, 4, opened=True)
# What the third one burned.
m.put(7, 1, 10, "bone_block[axis=x]").put(8, 1, 11, "skeleton_skull[rotation=5]").put(6, 1, 11, "bone_block[axis=z]").put(8, 2, 10, "coal_block").put(8, 1, 10, "coal_block")
m.put(9, 1, 13, "oak_fence").put(9, 2, 13, "oak_trapdoor[facing=south,half=bottom,open=true]").put(6, 1, 13, "barrel[facing=up]")
# A hut of poles, just high enough to lie in.
for z in range(4):
    for y, x in ((1, -8), (2, -7), (3, -6)):
        m.put(x, y, 6 + z, "spruce_stairs[facing=east]").put(-10 - x, y, 6 + z, "spruce_stairs[facing=west]") if y < 3 else m.put(x + 1, y, 6 + z, "spruce_slab[type=bottom]")
m.put(-5, 1, 6, "brown_bed[facing=north,part=head]").put(-5, 1, 7, "brown_bed[facing=north,part=foot]").put(-4, 1, 10, "campfire[lit=true]").put(-5, 1, 11, "stripped_oak_log[axis=x]")
m.add(yards.wood_pile(5, "oak"), 0, 1, 15)
# Everything for a stone's throw is cut down.
for x, z in ((-5, -4), (-7, 1), (5, -6), (16, 4), (14, 11), (-2, 11), (11, 15), (-6, 15)):
    m.put(x, 1, z, "dark_oak_log[axis=y]")
for x in range(-8, 18):
    for z in range(-6, 18):
        near = min(math.hypot(x, z), math.hypot(x - 12, z + 2), math.hypot(x - 6, z - 9))
        if near < 6.5 + r.random():
            m.put(x, 0, z, "podzol" if r.random() < 0.25 else "coarse_dirt")
f.scene("charcoal_mounds", m.drawing(), f.land("woodland"))
