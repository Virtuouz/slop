"""The Gallows Oak: a dead oak as tall as a house, three cages on its arms, and one of them down."""

import math
import random

import yards
from poi_kit import Family, Model

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

r, m = random.Random(4), Model()
BARK = "dark_oak_wood[axis=y]"
# A stem of three by three that leans a little and splits in two.
for y in range(1, 12):
    wide = 2 if y < 2 else 1
    for x in range(-wide, wide + 1):
        for z in range(-wide, wide + 1):
            if abs(x) + abs(z) <= wide + (1 if y < 8 else 0):
                m.put(x + y // 6, y, z, BARK)
for x, z in ((3, 0), (-3, 1), (1, 3), (-1, -3), (2, -2), (-2, 3)):
    m.put(x, 1, z, BARK)


def arm(x, y, z, dx, dz, long, rise):
    """A branch that gets thinner and ends in twigs; gives back where its tip is."""
    for i in range(long):
        cx, cy, cz = x + round(dx * i), y + round(rise * i), z + round(dz * i)
        m.put(cx, cy, cz, f"dark_oak_wood[axis={'x' if abs(dx) > abs(dz) else 'z'}]")
        if i < 2:
            m.put(cx, cy - 1, cz, BARK)
        if i > 2 and i % 3 == 0:
            m.put(cx + (1 if abs(dz) > 0.5 else 0), cy, cz + (1 if abs(dx) > 0.5 else 0), "dark_oak_fence")
            m.put(cx, cy + 1, cz, "dark_oak_fence")
    return cx, cy, cz


arms = [arm(2, 8, 0, 1, 0.2, 9, 0.12), arm(-1, 9, 0, -1, 0.35, 8, 0.15), arm(1, 9, 1, 0.3, 1, 8, 0.1),
        arm(1, 11, -1, 0.2, -1, 7, 0.45), arm(2, 12, 0, 0.7, 0.4, 5, 0.9), arm(0, 12, 0, -0.6, -0.5, 6, 0.8)]


def cage(x, top, z, drop, inside):
    m.box(x, top - drop, z, x, top - 1, z, "chain[axis=y]")
    y = top - drop - 1
    m.put(x, y, z, "dark_oak_slab[type=bottom]")
    for a, b, side in ((1, 0, "east"), (-1, 0, "west"), (0, 1, "south"), (0, -1, "north")):
        m.put(x + a, y - 1, z + b, f"iron_trapdoor[facing={side},half=bottom,open=true]")
        m.put(x + a, y - 2, z + b, f"iron_trapdoor[facing={side},half=bottom,open=true]")
    m.put(x, y - 2, z, inside).put(x, y - 3, z, "iron_trapdoor[facing=south,half=top,open=false]")


cage(arms[0][0] - 1, arms[0][1], arms[0][2], 2, "skeleton_skull[rotation=2]")
cage(arms[1][0] + 1, arms[1][1], arms[1][2], 1, "bone_block[axis=y]")
# The third chain ends in the air. Below it the cage has burst, and the grass is trodden in one direction.
x, y, z = arms[2]
m.box(x, y - 2, z - 1, x, y - 1, z - 1, "chain[axis=y]")
m.put(x, 1, z - 1, "iron_bars").put(x + 1, 1, z - 1, "iron_trapdoor[facing=east,half=bottom,open=false]")
m.put(x - 1, 1, z - 1, "iron_trapdoor[facing=west,half=bottom,open=false]").put(x, 1, z, "chain[axis=x]")
m.put(x + 1, 1, z, "dark_oak_slab[type=bottom]")
for i in range(8):
    m.put(x + (i * 2) // 3, 0, z + 1 + i, "coarse_dirt")
for a in range(-9, 10):
    for b in range(-8, 9):
        d = math.hypot(a, b * 1.1)
        if (a, 0, b) not in m.cells and d < 5.5 + r.random() * 2.5:
            m.put(a, 0, b, "rooted_dirt" if d < 3 else "coarse_dirt")
# A ladder for the hangman, and the stool.
m.box(0, 1, 2, 0, 8, 2, BARK).box(0, 1, 3, 0, 8, 3, "ladder[facing=south]")
m.put(4, 1, 4, "oak_stairs[facing=north,half=top]").put(5, 1, 3, "barrel[facing=up]").put(5, 2, 3, "candle[lit=false]")
f.scene("gallows_oak", m.drawing(), f.land("open_land"))
