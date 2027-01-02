"""The Kennel: a red barn full of beasts that are taught to hate."""

import illagers
import yards
from illagers import BEAM, CASK, CHEST, CRATE, GUARD, POST, SHAFT, TOP
from poi_kit import Family, Model, between, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
BARS = "iron_bars[east=true,west=true]"
BEAST = "guard south minecraft:ravager"
# A stall of thick posts and bars, straw trodden flat, and the one in it looking out. The narrow one has been left: its bars are bent apart.
f.piece("pen", "wall",
        v({"o": "dark_oak_log[axis=y]", "i": BARS, "h": "hay_block[axis=x]", "B": "dark_oak_log[axis=x]", "R": BEAST, "k": "water_cauldron[level=1]", "c": SHAFT},
          ["oh..o", "o.R.o", "o...o", "oiiio"], ["oc..o", "o...o", "o...o", "oiiio"], ["oc..o", "o...o", "o...o", "oiiio"], ["oBBBo", "o...o", "o...o", "oBBBo"]),
        v({"o": "dark_oak_log[axis=y]", "i": BARS, "h": "hay_block[axis=x]", "B": "dark_oak_log[axis=x]", "c": SHAFT, "b": "bone_block[axis=x]"},
          ["ohb.o", "o...o", "oi..o"], ["oc..o", "o...o", "o..io"], ["oc..o", "o...o", "oi.io"], ["oBBBo", ".....", "oBBBo"]),
        v({"h": "hay_block[axis=x]", "b": "bone_block[axis=x]"}, ["hb"]), count=(2, 2), keep=True)
f.piece("goads", "wall",
        v({"o": POST, "r": SHAFT, "a": "lightning_rod[facing=up]", "s": "chain[axis=x]", "B": BEAM}, ["or.ro"], ["oa.ao"], ["BBBBB"]),
        v({"r": SHAFT, "a": "lightning_rod[facing=up]"}, ["r"], ["a"]))
f.room("pens", "prison", ((9, 11), (11, 13)), ["pen", "goads", "slop_poi:buckets", "lamp"], height=(5, 6), needs=["pen"], lifts=["not_a_way_to_public"],
       max_doors=4, inside={"guards": between(1), "theme": "slop_poi:stable"})
# The way in, wide enough for what goes out of it.
f.piece("saddle_rail", "wall",
        v({"o": POST, "b": "oak_fence[east=true,west=true]", "s": "brown_carpet", "c": CRATE, "h": "tripwire_hook[facing=south,attached=false]", "G": GUARD},
          ["o...o", ".G.c."], ["obbbo", "....."], [".sss.", "....."]),
        v({"b": "oak_fence", "s": "brown_carpet"}, ["b"], ["s"]))
f.room("gate", "entrance", ((7, 9), (5, 7)), ["saddle_rail", "slop_poi:barricade", "slop_poi:sacks", "lamp"], height=(5, 6), inside={"guards": between(1, 2)})
# Nothing here is for people.
f.piece("feed_rack", "wall",
        v({"B": BEAM, "c": SHAFT, "m": "red_wool", "b": "bone_block[axis=y]", "o": POST, "k": "cauldron", "t": TOP, "r": "red_carpet"},
          ["otkto", "..r.."], ["o...o", "....."], ["ombmo", "....."], ["ocBco", "....."]),
        v({"m": "nether_wart_block", "c": SHAFT, "k": "cauldron"}, ["k"], ["."], ["c"]))
f.piece("meat_block", "middle",
        v({"t": "stripped_oak_log[axis=y]", "r": "red_carpet", "b": "bone_block[axis=x]", "x": CHEST}, ["ttb", ".r."], ["r..", "..."]),
        v({"t": "stripped_oak_log[axis=y]", "r": "red_carpet"}, ["t"], ["r"]))
f.room("feed_room", "service", (5, 6), ["feed_rack", "meat_block", "slop_poi:stacked_stores", "lamp"], height=(5, 6), inside={"guards": between(0, 1), "theme": "slop_poi:stable"})
illagers.guardroom(f, name="handlers", size=(5, 7))
illagers.armory(f, name="tack_room", size=(5, 6), vault=True, prefers=[{"behind_lock": True, "weight": 8}])


def ring():
    """A ring of trunks where they are driven against the stake in the middle. One trunk is broken, outwards."""
    import math
    m = Model()
    for i in range(32):
        a = i * math.pi / 16
        x, z = round(math.cos(a) * 6.4), round(math.sin(a) * 6.4)
        if z > 5 and abs(x) < 2:
            continue
        broken = i in (20, 21)
        m.box(x, 0, z, x, 0 if broken else 3 if i % 2 else 4, z, "dark_oak_log[axis=y]")
    m.put(-6, 0, -6, "dark_oak_log[axis=x]").put(-7, 0, -6, "dark_oak_log[axis=x]")
    for x in (-2, 2):
        m.box(x, 0, 6, x, 5, 6, "stripped_dark_oak_log[axis=y]")
    m.box(-2, 6, 6, 2, 6, 6, "dark_oak_log[axis=x]").put(0, 5, 6, "chain[axis=y]").put(0, 4, 6, "skeleton_skull[rotation=0]")
    m.box(0, 0, 0, 0, 3, 0, "stripped_dark_oak_log[axis=y]").put(0, 4, 0, "carved_pumpkin[facing=south]").put(0, 1, 1, "chain[axis=z]").put(0, 0, 2, "chain[axis=z]")
    m.put(0, 2, -1, "red_wool").put(-3, 0, 2, "bone_block[axis=x]").put(3, 0, -3, "hay_block[axis=x]")
    return m


def hoist():
    """Eleven blocks of crane with half an ox on it. It keeps the meat where they can smell it and not reach it."""
    m = Model().box(-1, 0, -1, 1, 0, 1, "cobbled_deepslate").box(0, 1, 0, 0, 11, 0, yards.log("dark_oak"))
    m.box(-2, 10, 0, 6, 10, 0, yards.log("dark_oak", "x")).put(1, 9, 0, yards.log("dark_oak", "x")).put(2, 9, 0, "dark_oak_stairs[facing=west,half=top]").put(0, 12, 0, "lantern")
    m.put(-2, 9, 0, "chain[axis=y]").put(-2, 8, 0, "cobbled_deepslate")
    m.box(5, 7, 0, 5, 9, 0, "chain[axis=y]").box(4, 5, 0, 6, 6, 0, "red_wool").box(5, 4, 0, 5, 6, 0, "bone_block[axis=y]").put(4, 4, 0, "red_wool").put(6, 6, 0, "bone_block[axis=x]")
    return m


around = {
    "road": {"out": 8, "width": 3, "length": 26, "worn": 0.15, "blocks": [{"id": f"minecraft:{b}", "weight": w} for b, w in yards.ROAD]},
    "things": [
        f.thing("ring", ring(), **{"from": "right", "out": between(3, 4), "along": between(-3, 3)}),
        f.thing("hoist", hoist(), **{"from": "front", "out": between(2, 3), "along": between(10, 12)}),
        f.thing("trough", yards.trough(), **{"from": "front", "out": between(2, 3), "along": between(-8, -5)}),
        f.thing("rick", yards.rick(), **{"from": "left", "out": between(2, 4), "along": between(-6, 0)}),
        f.thing("rick_2", yards.rick(), **{"from": "left", "out": between(3, 5), "along": between(3, 8)}),
        f.thing("feed_cart", yards.cart([(0, 1, "red_wool"), (1, 1, "bone_block[axis=x]"), (2, 2, "red_wool")]), **{"from": "front", "out": between(2, 3), "along": between(5, 8)}),
        f.thing("banner_left", yards.banner_pole(7, lamp=True), **{"from": "road", "out": between(-4), "along": between(-4), "drape": True}),
        f.thing("dead_tree", *[yards.dead_tree(s) for s in (5, 6)], **{"from": "back", "out": between(8, 12), "along": between(-9, 9)}),
    ]}
f.style("red_barn", {
    "wall": of("mangrove_planks"), "base": of("cobbled_deepslate"), "trim": of("dark_oak_log"), "floor": of("packed_mud"),
    "roof": of("dark_oak_planks"), "roof_stair": of("dark_oak_stairs"), "roof_slab": of("dark_oak_slab"), "support": of("dark_oak_log"),
    "accent": of("birch_planks"), "wall_stair": of("cobbled_deepslate_stairs"), "rail": of("dark_oak_fence"), "foundation": of("cobbled_deepslate"),
    "path": of(("dirt_path", 2), ("coarse_dirt", 1)), "window": of("iron_bars"), "shutter": of("birch_trapdoor"), "chimney": of("cobbled_deepslate"),
    "light": of("lantern"), "wood": of("dark_oak_planks"), "stone": of("deepslate_bricks"), "cloth": of("red_wool")},
    doors={}, roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:shutter"}],
    outside={"walls": {"base": 1, "support": "slop_poi:timber", "spacing": 5, "cornice": "slop_poi:none"}, "roof": {"belfry": False, "overhang": 1}, "around": around})
f.house("red_barn", ["gate", "pens", "feed_room", "handlers", "tack_room"], ["slop_poi:storeroom"], land="open_land", wide=(25, 33), high=(12, 24), route=(3, 4),
        branches=(1, 2), locks=(1, 1), count=(5, 6), max_mobs=10, rules=[{"rooms": [f.id("pens")], "requires": [{"main_route": True}]}],
        key=illagers.key("Keeper's Key", "Bitten almost through.", guard=3, frame=1, chest=1))
