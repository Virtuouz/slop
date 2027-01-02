"""The Bone Mill: a round mill of stone with four sails, and beside it the shed where they grind what the battles leave."""

import math

import illagers
import yards
from illagers import BEAM, CANDLE, CASK, CHEST, CRATE, GUARD, POST, SHAFT, TOP
from poi_kit import Family, Model, between, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
SACK = "white_wool"
# Two stones, one on the other, turned by the post that comes down from the roof. Bones go in above, meal comes out in front.
f.piece("millstones", "middle",
        v({"s": "smooth_stone_slab[type=double]", "m": "smooth_stone_slab[type=bottom]", "p": "stripped_oak_log[axis=y]", "h": "hopper[facing=down]",
           "b": "bone_block[axis=y]", "o": POST, "w": SACK, "f": "oak_fence", "k": "white_carpet", "B": BEAM},
          [".sss.", "ssssk", "ssssw", ".sssk", "..k.."], [".mmm.", ".mpm.", ".mmh.", ".....", "....."],
          [".....", "..p..", "...b.", ".....", "....."], [".....", "..p..", ".....", ".....", "....."]),
        v({"s": "smooth_stone_slab[type=double]", "m": "smooth_stone_slab[type=bottom]", "p": "stripped_oak_log[axis=y]", "b": "bone_block[axis=y]", "k": "white_carpet"},
          ["sss", "sss", "sss", ".k."], ["mmm", "mpm", "mbm", "..."], ["...", ".p.", "...", "..."]),
        v({"s": "smooth_stone_slab[type=double]", "p": "stripped_oak_log[axis=y]", "b": "bone_block[axis=y]"}, ["ss", "ss"], ["pb", ".."]), keep=True)
f.piece("bone_bin", "wall",
        v({"o": POST, "b": "bone_block[axis=x]", "c": "bone_block[axis=y]", "s": "skeleton_skull[rotation=0]", "t": "oak_trapdoor[facing=south,half=bottom,open=true]"},
          ["obcbo", ".ttt."], ["o.b.o", "....."], ["o.s.o", "....."]),
        v({"b": "bone_block[axis=x]", "s": "skeleton_skull[rotation=0]"}, ["bb"], ["s."]))
f.piece("meal_sacks", "wall",
        v({"w": SACK, "k": "white_carpet", "c": CHEST, "d": CASK}, ["wwcd", ".k.."], [".w..", "...."]),
        v({"w": SACK, "c": CHEST}, ["wc"]), fill=[filled("barrel", "storeroom", most=1)])
f.room("grinding_floor", "service", ((7, 9), (8, 10)), ["millstones", "bone_bin", "meal_sacks", "slop_poi:meat_hook", "lamp"], height=(5, 6), needs=["millstones"],
       inside={"guards": between(1, 2), "theme": "slop_poi:workshop"})
# The one who counts the carts, in the way in. A scale with a skull in it.
f.piece("tally_gate", "wall",
        v({"o": POST, "t": TOP, "B": BEAM, "c": CASK, "s": "skeleton_skull[rotation=8]", "l": "lantern", "G": GUARD, "a": "anvil[facing=east]"},
          ["..G.c", "ottto"], ["....l", "os.ao"], [".....", "oBBBo"]),
        v({"t": TOP, "c": CASK, "s": "skeleton_skull[rotation=8]"}, ["ct"], ["s."]), fill=[filled("barrel", "toll", most=1)])
f.room("yard_door", "entrance", ((8, 10), (7, 9)), ["tally_gate", "slop_poi:sacks", "lamp"], inside={"guards": between(1)})
# Below: what hasn't been ground. The pile is sorted by size, which is worse than if it weren't.
f.piece("sorted_bones", "wall",
        v({"b": "bone_block[axis=x]", "c": "bone_block[axis=y]", "o": "oak_fence", "s": "skeleton_skull[rotation=2]", "w": "wither_skeleton_skull[rotation=14]", "t": TOP},
          ["bboccos", "......."], ["b.oc.o.", "......."], ["..o..o.", "......."]),
        v({"b": "bone_block[axis=x]", "s": "skeleton_skull[rotation=2]"}, ["bbs"]), count=(1, 2))
f.piece("sorting_table", "middle",
        v({"t": TOP, "s": "skeleton_skull[rotation=5]", "c": CANDLE, "b": "bone_block[axis=x]", "x": CRATE}, ["ttt", "x.."], ["s.c", "b.."]),
        v({"t": TOP, "s": "skeleton_skull[rotation=5]"}, ["tt"], ["s."]), fill=[filled("barrel", "barracks")])
illagers.war_chest(f)
f.room("bone_cellar", "storage", (5, 7), ["sorting_table", "war_chest", "sorted_bones", "lamp"], needs=["war_chest"], requires=[{"floor": {"max": -1}}, {"end_of_main_route": True}],
       inside={"guards": between(1, 2), "theme": "slop_poi:storeroom"})
illagers.guardroom(f, name="millers_bunks", size=(5, 7))


def windmill():
    """Stone below, boards above, a cap of dark shingles, and sails of eleven blocks, one of them torn."""
    m, c = Model(), 4
    for y in range(13):
        r = 3.9 - y * 0.11
        for x in range(9):
            for z in range(9):
                d = math.hypot(x - c, z - c)
                if r - 1.05 < d <= r + 0.15:
                    block = "cobblestone" if y < 2 else "stone_bricks" if y < 7 else "stripped_spruce_log[axis=y]" if (x - c) * (z - c) == 0 or abs(x - c) == abs(z - c) else "spruce_planks"
                    m.put(x, y, z, block)
                elif d <= r and y in (7, 12):
                    m.put(x, y, z, "spruce_planks")
    for i, y in enumerate((13, 14, 15, 16)):
        r = 4.2 - i * 1.25
        for x in range(9):
            for z in range(9):
                if math.hypot(x - c, z - c) <= r:
                    m.put(x, y, z, "dark_oak_planks")
    # Eaves, a door, and small windows that go up around.
    m.box(4, 0, 7, 4, 1, 8, None).put(4, 2, 8, "stripped_spruce_log[axis=x]").put(4, 0, 9, "cobblestone_slab[type=bottom]")
    for x, y, z in ((1, 4, 4), (7, 6, 4), (4, 9, 1), (4, 5, 7)):
        m.put(x, y, z, "iron_bars")
    # The axle comes out in front and carries the sails.
    hub = (4, 10)
    m.box(4, 10, 6, 4, 10, 9, "stripped_dark_oak_log[axis=z]").put(4, 10, 10, "dark_oak_log[axis=z]")
    for n, (dx, dy) in enumerate(((1, 0), (0, 1), (-1, 0), (0, -1))):
        for i in range(1, 9):
            x, y = hub[0] + dx * i, hub[1] + dy * i
            m.put(x, y, 10, "dark_oak_fence" if dx == 0 else "dark_oak_fence[east=true,west=true]")
            if i > 2 and not (n == 1 and i in (5, 6)):
                for k in (1, 2):
                    # Always on the side it turns away from, so that it looks as if it turned.
                    m.put(x - dy * k, y + dx * k, 10, "white_wool" if k == 1 or i % 2 else "light_gray_wool")
    return m


around = {
    "road": {"out": 7, "width": 3, "length": 24, "worn": 0.2, "blocks": [{"id": f"minecraft:{b}", "weight": w} for b, w in yards.ROAD]},
    "things": [
        f.thing("windmill", windmill(), **{"from": "right", "out": between(2, 3), "along": between(-3, 3)}),
        f.thing("bone_cart", yards.cart([(0, 1, "bone_block[axis=x]"), (2, 1, "bone_block[axis=z]"), (1, 2, "skeleton_skull[rotation=3]")]), **{"from": "front", "out": between(2, 3), "along": between(-7, -4)}),
        f.thing("empty_cart", yards.cart(broken=True), **{"from": "left", "out": between(2, 4), "along": between(-4, 4)}),
        f.thing("green_field", yards.plot(9, 7, seed=4), **{"from": "back", "out": between(3, 5), "along": between(-4, 4), "drape": True}),
        f.thing("green_field_2", yards.plot(7, 6, seed=9), **{"from": "left", "out": between(8, 10), "along": between(-4, 4), "drape": True}),
        f.thing("lamp_post", yards.lamp_post(), **{"from": "road", "out": between(-3), "along": between(3), "drape": True}),
        f.thing("tree", *[yards.tree(s, "oak", 8) for s in (11, 12, 13)], **{"from": "back", "out": between(11, 14), "along": between(-9, 9)}),
    ]}
f.style("mill_stone", {
    "wall": of("spruce_planks"), "base": of("cobblestone"), "trim": of("stripped_spruce_log"), "floor": of("stone_bricks"),
    "roof": of("dark_oak_planks"), "roof_stair": of("dark_oak_stairs"), "roof_slab": of("dark_oak_slab"), "support": of("stripped_spruce_log"),
    "accent": of("dark_oak_log"), "wall_stair": of("cobblestone_stairs"), "rail": of("spruce_fence"), "foundation": of("cobblestone"),
    "path": of(("dirt_path", 3), ("coarse_dirt", 1)), "window": of("iron_bars"), "shutter": of("dark_oak_trapdoor"), "chimney": of("cobblestone"),
    "light": of("lantern"), "wood": of("spruce_planks"), "stone": of("stone_bricks"), "cloth": of("light_gray_wool")},
    doors={"paintings": []}, roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:shutter"}],
    outside={"walls": {"base": 2, "support": "slop_poi:timber", "spacing": 4, "cornice": "slop_poi:none"}, "sod": True,
             "roof": {"belfry": False}, "around": around})
f.house("mill_stone", ["yard_door", "grinding_floor", "millers_bunks", "bone_cellar"], ["slop_poi:storeroom", "slop_poi:ossuary"], land="open_land",
        wide=(17, 25), high=(14, 24), route=(3, 4), down=(1, 1), locks=(1, 1), count=(4, 5), key=illagers.key("Miller's Key", "It smells of marrow.", guard=3, chest=1, frame=1))
