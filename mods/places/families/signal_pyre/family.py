"""The Unlit Pyre: crossed beams as high as a tower, oil below, a pyre on top, and no one who lit it."""

from poi_kit import Family, Model

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

m, HIGH = Model(), 14
# A crib of beams: each course lies across the one below, and gets narrower every five.
for y in range(1, HIGH):
    low = (y - 1) // 5
    a, b = low, 6 - low
    for i in range(a - 1, b + 2):
        for side in (a, b):
            if y % 2:
                m.put(i, y, side, "stripped_dark_oak_log[axis=x]" if y < 4 else "dark_oak_log[axis=x]")
            else:
                m.put(side, y, i, "dark_oak_log[axis=z]")
    if y % 2 == 0:
        m.box(a + 1, y, a + 1, b - 1, y, b - 1, lambda x, _, z: "hay_block[axis=x]" if (x + z + y) % 3 else None)
    for side in (a, b):
        for other in (a, b):
            m.put(side, y, other, "dark_oak_log[axis=y]")
m.box(0, HIGH, 0, 6, HIGH, 6, "dark_oak_planks").box(-1, HIGH, 0, -1, HIGH, 6, "dark_oak_slab[type=top]").box(7, HIGH, 0, 7, HIGH, 6, "dark_oak_slab[type=top]")
for i in range(7):
    for a, b in ((i, 0), (0, i), (6, i), (i, 6)):
        m.put(a, HIGH + 1, b, "dark_oak_fence")
# The ladder has a stem of its own in front, with a way through the rail.
m.box(3, 1, 7, 3, HIGH, 7, "stripped_dark_oak_log[axis=y]").box(3, 1, 8, 3, HIGH, 8, "ladder[facing=south]")
m.put(3, HIGH + 1, 6, None).put(3, HIGH, 7, "dark_oak_planks").put(2, HIGH, 7, "dark_oak_slab[type=top]").put(4, HIGH, 7, "dark_oak_slab[type=top]")
m.put(2, HIGH + 1, 7, "dark_oak_fence").put(4, HIGH + 1, 7, "dark_oak_fence")
# Ready to burn.
for y in range(3):
    for i in range(1 if y < 2 else 2, 4 if y < 2 else 3):
        for k in range(1 if y < 2 else 2, 4 if y < 2 else 3):
            if y < 2 or i == k == 2:
                m.put(i, HIGH + 1 + y, k, f"oak_log[axis={'x' if y % 2 else 'z'}]")
m.put(2, HIGH + 3, 2, "campfire[lit=false]")
# He sat with his back to the land he was to watch.
m.put(5, HIGH + 1, 3, "oak_stairs[facing=north,half=bottom]").put(5, HIGH + 1, 2, "barrel[facing=up]").put(5, HIGH + 2, 2, "bell[attachment=floor,facing=east]")
m.put(4, HIGH + 1, 5, "flower_pot")
# Oil at the foot, one jar tipped over, and the bed of somebody who wasn't meant to sleep.
for x, z in ((9, 1), (9, 2), (10, 2), (9, 4)):
    m.put(x, 1, z, "decorated_pot[facing=west]")
m.box(10, 0, 4, 11, 0, 5, "black_concrete_powder" if False else "coal_block").put(-3, 1, 4, "gray_bed[facing=north,part=foot]").put(-3, 1, 3, "gray_bed[facing=north,part=head]")
m.put(-3, 1, 5, "barrel[facing=up]").put(-3, 2, 5, "candle[lit=false]")
for x in range(-3, 11):
    for z in range(-2, 12):
        if (x, 0, z) not in m.cells and (x * 5 + z * 3) % 4 and (abs(x - 3) + abs(z - 5) < 9):
            m.put(x, 0, z, "coarse_dirt")
f.scene("signal_pyre", m.drawing(), f.land("high_land"))
