"""Things that stand around houses, for any family. Each drawing has its front to the south, away from the house.

Oak, stone bricks, red wool and lanterns take the style's wood, stone, cloth and light; everything else stays as drawn.
"""

import math
import random

from poi_kit import Model

ROAD = [("dirt_path", 6), ("coarse_dirt", 2), ("rooted_dirt", 1)]


def log(wood, axis="y"):
    return f"{wood}_log[axis={axis}]"


def leaves(wood):
    return f"{wood}_leaves[persistent=true]"


def tree(seed, wood="oak", high=7, crown=3.2, lean=1, thick=False, leaf=None):
    """A grown tree with a root flare, a bent stem and a crown of a few uneven clumps, never a ball on a stick."""
    r, m = random.Random(seed), Model()
    x = z = 0.0
    dx, dz = r.uniform(-1, 1) * lean / high, r.uniform(-1, 1) * lean / high
    stem = []
    for y in range(-1, high):
        cx, cz = round(x), round(z)
        for ox, oz in ((0, 0), (1, 0), (0, 1), (1, 1)) if thick else ((0, 0),):
            m.put(cx + ox, max(y, 0), cz + oz, log(wood))
        stem.append((cx, y, cz))
        x, z = x + dx, z + dz
    for ox, oz in r.sample([(1, 0), (-1, 0), (0, 1), (0, -1)], 2):
        m.put(ox * (2 if thick and ox > 0 else 1), 0, oz * (2 if thick and oz > 0 else 1), f"{wood}_wood[axis=y]")
    tips = [stem[-1]]
    for i in range(3 if high > 5 else 2):
        a = (i + r.uniform(0, 0.6)) * 2 * math.pi / 3
        at = stem[int(len(stem) * r.uniform(0.55, 0.8))]
        bx, by, bz = at
        for step in range(1, round(crown) + 1):
            bx, bz = round(at[0] + math.cos(a) * step), round(at[2] + math.sin(a) * step)
            by = at[1] + step // 2
            m.put(bx, max(by, 1), bz, log(wood, "x" if abs(math.cos(a)) > 0.7 else "z"))
        tips.append((bx, by, bz))
    for n, (tx, ty, tz) in enumerate(tips):
        size = crown * (0.85 if n == 0 else 0.65)
        for px in range(-4, 5):
            for py in range(-2, 4):
                for pz in range(-4, 5):
                    d = math.sqrt(px * px + (py * 1.45) ** 2 + pz * pz)
                    at = (tx + px, ty + py, tz + pz)
                    if d <= size - r.random() * 0.9 and at not in m.cells and at[1] >= 2:
                        m.put(*at, leaves(leaf or wood))
    return m


def fruit_tree(seed, wood="oak", high=3):
    """Small, pruned and round: one trunk, a full crown that one can walk under."""
    m = Model().box(0, 0, 0, 0, high + 1, 0, log(wood))
    for x in range(-2, 3):
        for z in range(-2, 3):
            for y, wide in ((high, 2.3), (high + 1, 2.3), (high + 2, 1.5)):
                # A few leaves are missing, so that no two crowns are alike.
                if math.hypot(x, z) <= wide and (x, z) != (0, 0) or y == high + 2 and (x, z) == (0, 0):
                    if abs(x) + abs(z) < 3 or (x * 5 + z * 3 + y + seed * 7) % 4:
                        m.put(x, y, z, leaves(wood))
    return m


def spruce(seed, high=13):
    """Tall and narrow, with rows of branches that get shorter, and bare below."""
    r, m = random.Random(seed), Model()
    m.box(0, 0, 0, 0, high - 2, 0, log("spruce"))
    wide = 3
    for y in range(3, high + 1):
        size = max(0, wide * (high - y) / (high - 3)) + (0.6 if (high - y) % 3 == 0 else -0.5)
        for x in range(-4, 5):
            for z in range(-4, 5):
                if (x or z or y > high - 2) and math.hypot(x, z) <= size + r.random() * 0.4:
                    m.put(x, y, z, leaves("spruce"))
    return m.put(0, high, 0, leaves("spruce"))


def dead_tree(seed, high=8, wood="dark_oak"):
    """Bare, and bent by one wind."""
    r, m = random.Random(seed), Model()
    way = r.choice([(1, 0), (0, 1), (-1, 0)])
    x = z = 0
    for y in range(high):
        if y in (high // 2, high - 2):
            x, z = x + way[0], z + way[1]
            m.put(x, y - 1, z, log(wood))
        m.put(x, y, z, log(wood))
        if y > 2:
            side = [way, (way[1], -way[0]), (-way[0], -way[1]), (-way[1], way[0])][(y + seed) % 4]
            reach = r.randint(2, 4)
            for step in range(1, reach + 1):
                m.put(x + side[0] * step, y + step // 2, z + side[1] * step,
                      log(wood, "x" if side[0] else "z") if step < 2 else f"{wood}_fence")
                if step % 2 == 0:
                    # Where it climbs, something has to carry the next piece.
                    m.put(x + side[0] * step, y + step // 2 - 1, z + side[1] * step, f"{wood}_fence")
    return m


def cart(load=None, broken=False):
    """Two wheels, a bed of boards and two shafts that lie on the ground before it. Long side from back to front."""
    m = Model()
    for z in (1, 2):
        for x in (0, 1, 2):
            m.put(x, 1, z, "spruce_slab[type=bottom]")
    m.box(0, 1, 0, 2, 1, 0, "spruce_slab[type=bottom]")
    for z, x, side in ((1, -1, "west"), (1, 3, "east")):
        if broken and x == 3:
            m.put(4, 0, 2, "dark_oak_trapdoor[facing=north,half=bottom,open=false]")
            continue
        m.put(x, 0, z, f"dark_oak_trapdoor[facing={side},half=bottom,open=true]")
        m.put(x, 1, z, f"dark_oak_trapdoor[facing={side},half=bottom,open=true]")
    m.put(1, 0, 1, "stripped_spruce_log[axis=x]")
    if not broken:
        m.put(1, 0, 3, "spruce_fence")
    for x in (0, 2):
        m.put(x, 1, 3, "spruce_trapdoor[facing=south,half=bottom,open=false]")
    for x, z, block in load or ():
        m.put(x, 2, z, block)
    return m


def wood_pile(long=4, wood="oak"):
    """Split logs under a lean-to of slabs, used from one end."""
    m = Model()
    for x in range(long):
        high = 3 if x < long - 1 else 1
        m.box(x, 0, 0, x, high - 1, 0, log(wood, "z"))
    m.box(-1, 0, 0, -1, 3, 0, "oak_fence").box(long, 0, 0, long, 3, 0, "oak_fence")
    m.box(-1, 4, 0, long, 4, 0, "oak_slab[type=bottom]").box(-1, 3, 1, long, 3, 1, "oak_slab[type=top]")
    return m.put(long + 1, 0, 1, f"stripped_{wood}_log[axis=y]")


def plot(wide=6, deep=5, seed=1, crops=("wheat[age=7]", "carrots[age=5]", "beetroots[age=3]")):
    """Beds in rows with one barrel of water, and a gap where somebody steps in. Drape it."""
    r, m = random.Random(seed), Model()
    for x in range(wide):
        for z in range(deep):
            if x in (0, wide - 1) or z in (0, deep - 1):
                if not (z == deep - 1 and x == wide // 2):
                    m.put(x, 1, z, "oak_fence" if (x + z) % 2 == 0 or r.random() < 0.8 else None)
            elif x % 2:
                m.put(x, 0, z, "farmland[moisture=7]")
                if r.random() < 0.85:
                    m.put(x, 1, z, crops[x // 2 % len(crops)])
            else:
                m.put(x, 0, z, "coarse_dirt")
    return m


def lamp_post(high=4, arm=True):
    m = Model().put(0, 0, 0, "stone_brick_wall").box(0, 1, 0, 0, high - 1, 0, "oak_fence")
    if arm:
        m.put(0, high, 0, "stripped_oak_log[axis=z]").put(0, high, 1, "oak_fence")
        return m.put(0, high - 1, 1, "lantern[hanging=true]")
    return m.put(0, high, 0, "lantern")


def milestone():
    return Model().put(0, 0, 0, "mossy_cobblestone").put(0, 1, 0, "chiseled_stone_bricks").put(0, 2, 0, "stone_brick_slab[type=bottom]")


def trough(rail=5):
    """Water for animals, and the rail they are tied to. None is there."""
    m = Model()
    for x in (0, rail):
        m.box(x, 0, 0, x, 1, 0, "stripped_oak_log[axis=y]")
    m.box(1, 1, 0, rail - 1, 1, 0, "oak_fence[east=true,west=true]")
    for x in (1, 2, 3):
        m.put(x, 0, 1, "water_cauldron[level=2]" if x != 2 else "water_cauldron[level=3]")
    return m.put(rail, 0, 1, "hay_block[axis=x]")


def rick():
    """A stack of hay under its own thatch."""
    m = Model().box(-1, 0, -1, 1, 1, 1, "hay_block[axis=y]").box(0, 2, 0, 0, 3, 0, "hay_block[axis=y]")
    for x, z in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        m.put(x, 2, z, "hay_block[axis=y]")
    return m.put(0, 4, 0, "oak_fence").put(2, 0, 1, "hay_block[axis=x]")


def well():
    m = Model()
    for x in range(-1, 2):
        for z in range(-1, 2):
            m.put(x, 0, z, "water_cauldron[level=3]" if x == z == 0 else "cobblestone_wall" if x and z else "cobblestone")
    for x in (-1, 1):
        m.box(x, 1, 0, x, 2, 0, "oak_fence")
    m.box(-1, 3, -1, 1, 3, -1, "oak_stairs[facing=south]").box(-1, 3, 1, 1, 3, 1, "oak_stairs[facing=north]")
    m.box(-1, 3, 0, 1, 3, 0, "oak_slab[type=top]")
    return m.put(0, 2, 0, "chain[axis=y]")


def palisade(wood="spruce", high=3):
    """The column and post of a fence of stakes. A post stands taller and has a point."""
    stake = f"minecraft:{log(wood)}"
    return {"column": [stake] * high, "post": [stake] * (high + 1) + [f"minecraft:{wood}_fence"]}


def watch_tower(wood="spruce", dark="dark_oak", high=9, who="minecraft:pillager"):
    """Four legs on stone feet, braces, a ladder inside, a platform with a rail, and a fire basket over the roof."""
    m = Model()
    for x in (0, 4):
        for z in (0, 4):
            m.put(x, 0, z, "cobbled_deepslate").box(x, 1, z, x, high + 3, z, log(wood))
    for y in (4, 8):
        for i in (1, 2, 3):
            for a, b, axis in ((i, 0, "x"), (i, 4, "x"), (0, i, "z"), (4, i, "z")):
                m.put(a, y, b, log(wood, axis))
    for side in (0, 4):  # braces, like a cross on each side
        for i, y in ((1, 1), (2, 2), (3, 3)):
            m.put(i, y, side, f"{wood}_stairs[facing=east,half=bottom]")
            m.put(side, y + 4, i, f"{wood}_stairs[facing=south,half=bottom]")
    m.box(0, high, 0, 4, high, 4, f"{wood}_planks").put(2, high, 1, None)
    m.box(-1, high, 0, -1, high, 4, f"{wood}_slab[type=top]").box(5, high, 0, 5, high, 4, f"{wood}_slab[type=top]")
    m.box(0, high, -1, 4, high, -1, f"{wood}_slab[type=top]").box(0, high, 5, 4, high, 5, f"{wood}_slab[type=top]")
    for y in range(high + 1):
        m.put(2, y, 0, log(wood) if y not in (4, 8) else log(wood, "x")).put(2, y, 1, "ladder[facing=south]")
    for i in (1, 2, 3):
        for a, b in ((i, 0), (i, 4), (0, i), (4, i)):
            m.put(a, high + 1, b, f"{dark}_fence" if (a, b) != (2, 0) else f"{wood}_fence")
    for n, y in enumerate((high + 4, high + 5, high + 6)):
        for x in range(-1 + n, 6 - n):
            for z in range(-1 + n, 6 - n):
                rim = x in (-1 + n, 5 - n) or z in (-1 + n, 5 - n)
                if rim:
                    side = "south" if z == -1 + n else "north" if z == 5 - n else "east" if x == -1 + n else "west"
                    m.put(x, y, z, f"{dark}_stairs[facing={side}]")
                elif n == 2:
                    m.put(x, y, z, f"{dark}_planks")
    m.put(2, high + 3, 2, "bell[attachment=ceiling]").put(2, high + 4, 2, f"{dark}_planks")
    if who:
        m.put(2, high + 1, 3, f"guard south {who}")
    return m.put(2, high + 7, 2, "cobbled_deepslate_wall").put(2, high + 8, 2, "campfire[lit=true]")


def dummies(n=3):
    """Straw men to hit, one of them long since headless."""
    m = Model()
    for i in range(n):
        m.put(i * 2, 0, 0, "oak_fence").put(i * 2, 1, 0, "hay_block[axis=y]")
        if i != 1:
            m.put(i * 2, 2, 0, "carved_pumpkin[facing=south]")
    return m.put(n * 2, 0, 0, "oak_log[axis=y]").put(n * 2, 1, 0, "target")


def cage(who="minecraft:villager"):
    """A cage that stands in the open, where everybody who comes up the path has to see it."""
    m = Model().box(0, 0, 0, 2, 0, 2, "cobbled_deepslate_slab[type=bottom]")
    for x in range(3):
        for z in range(3):
            if x == 1 and z == 1:
                continue
            for y in (1, 2):
                m.put(x, y, z, "iron_bars")
    m.box(0, 3, 0, 2, 3, 2, "dark_oak_slab[type=bottom]")
    return m.put(1, 1, 1, f"captive south {who}" if who else "skeleton_skull[rotation=3]")


def banner_pole(high=6, color="black", lamp=False):
    m = Model().put(0, high - 1, 0, "dark_oak_fence")
    if lamp:
        m.put(0, 2, 1, "dark_oak_fence").put(0, 1, 1, "lantern[hanging=true]")
    return m.box(0, 0, 0, 0, high, 0, "dark_oak_fence").put(0, high, 0, "dark_oak_log[axis=x]").put(
        0, high, 1, f"{color}_wall_banner[facing=south]")


def cook_fire():
    """Logs to sit on around a fire with a pot."""
    m = Model().put(2, 0, 2, "campfire[lit=true]").box(0, 0, 1, 0, 0, 3, "stripped_spruce_log[axis=z]")
    m.box(1, 0, 0, 3, 0, 0, "stripped_spruce_log[axis=x]").put(4, 0, 2, "barrel[facing=up]").put(4, 0, 3, "cauldron")
    return m
