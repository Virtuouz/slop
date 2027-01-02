"""The Standing Jury: twelve stones and a chair. Eleven still stand."""

import math
import random

from poi_kit import Family, Model

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

r, m = random.Random(7), Model()
STONE = "deepslate"
for i in range(12):
    a = i * math.pi / 6
    x, z = round(math.sin(a) * 9), round(-math.cos(a) * 9)
    high = (5, 4, 6, 4, 5, 7, 0, 7, 5, 4, 6, 4)[i]
    along = abs(x) < abs(z)  # the broad side looks at the chair
    wide = (1, 0) if along else (0, 1)
    if not high:
        # Fallen outwards, in two parts, and the hole it stood in.
        m.box(x, 0, z, x + 1, 0, z, "mud")
        m.box(x, 1, z + 2, x + 1, 1, z + 6, "deepslate[axis=z]").put(x + 1, 1, z + 5, None).put(x, 1, z + 7, "deepslate[axis=z]")
        m.put(x + 1, 1, z + 7, "cobbled_deepslate_slab[type=bottom]").put(x, 2, z + 4, "moss_carpet")
        continue
    for k in (0, 1):
        m.box(x + wide[0] * k, 0, z + wide[1] * k, x + wide[0] * k, high - k * (i % 2), z + wide[1] * k, f"{STONE}[axis=y]")
    m.put(x + wide[0], high - (i % 2) + 1, z + wide[1], "cobbled_deepslate_slab[type=bottom]" if i % 3 else "moss_carpet")
    # A face: two dark eyes at one height, all looking at the chair.
    inward = {(True, True): "south", (True, False): "north", (False, True): "west", (False, False): "east"}[along, (x > 0) if not along else z < 0]
    dx, dz = {"south": (0, 1), "north": (0, -1), "west": (-1, 0), "east": (1, 0)}[inward]
    for k in (0, 1):
        m.put(x + wide[0] * k + dx, 3, z + wide[1] * k + dz, f"polished_blackstone_button[face=wall,facing={inward}]")
m.box(-2, 0, -2, 2, 0, 2, "polished_deepslate").box(-1, 1, -1, 1, 1, 1, "polished_deepslate_slab[type=bottom]")
m.put(0, 1, 0, "polished_deepslate").put(0, 2, 0, "deepslate_brick_stairs[facing=north,half=bottom]")
m.put(0, 2, -1, "deepslate_brick_wall").put(0, 3, -1, "deepslate_brick_wall").put(0, 1, -1, "polished_deepslate")
m.put(-1, 2, 0, "deepslate_brick_wall").put(1, 2, 0, "deepslate_brick_wall").put(-1, 1, 0, "polished_deepslate").put(1, 1, 0, "polished_deepslate")
m.put(0, 1, 2, "chain[axis=x]").put(1, 1, 2, "chain[axis=x]")
for x in range(-8, 9):
    for z in range(-8, 9):
        d = math.hypot(x, z)
        if (x, 0, z) not in m.cells and (4.2 < d < 6.2 and r.random() < 0.8 or abs(x) < 1 and 2 < z < 9 and r.random() < 0.8):
            m.put(x, 0, z, "coarse_dirt")
f.scene("standing_jury", m.drawing(), f.land("open_land"))
