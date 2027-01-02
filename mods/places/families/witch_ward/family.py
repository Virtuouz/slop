"""The Kind House: a kettle as big as a cart, a crooked purple roof, and a ward where the straps are on the outside of the beds."""

import math

import illagers
import yards
from illagers import BEAM, CANDLE, CANDLES, CAPTIVE, CASK, CHEST, POST, TOP
from poi_kit import Family, Model, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
SICK = {"h": "purple_bed[facing=north,part=head,occupied=false]", "f": "purple_bed[facing=north,part=foot,occupied=false]", "t": TOP, "b": "brewing_stand[has_bottle_0=true,has_bottle_1=true]",
        "p": "potted_red_mushroom", "c": CANDLE, "w": "magenta_wall_banner[facing=south]"}
f.piece("ward_beds", "wall",
        v(SICK, ["hthth", "f.f.f"], [".b.p.", "....."], ["w...w", "....."]), v(SICK, ["hth", "f.f"], [".b.", "..."]), v(SICK, ["ht", "f."], [".p", ".."]), count=(1, 2))
# The one who wanted to go home. The chain goes over the blanket.
f.piece("strapped_bed", "wall",
        v({**SICK, "G": "captive south minecraft:villager", "x": "iron_bars", "y": "chain[axis=x]", "H": illagers.HATCH, "s": "stone_brick_slab[type=top]", "l": "lectern[facing=south]"},
          ["xhxx.", "xfGxl", "xxHx."], ["xyxx.", "x..x.", "xxxx."], ["ssss.", "ssss.", "ssss."]),
        v({"G": CAPTIVE, "x": "iron_bars", "H": illagers.HATCH, "s": "stone_brick_slab[type=top]"}, ["xxx", "xGx", "xHx"], ["xxx", "x.x", "xxx"], ["sss", "sss", "sss"]), keep=True)
f.room("ward", "service", ((8, 10), (8, 11)), ["strapped_bed", "ward_beds", "slop_poi:buckets", "lamp"], needs=["strapped_bed", "ward_beds"], max_doors=4,
       inside={"guards": between(2, 3), "theme": "slop_poi:study", "captives": [{"id": "minecraft:villager"}]})
f.piece("welcome", "wall",
        v({"t": TOP, "u": "potted_red_tulip", "r": "bell[attachment=floor,facing=south]", "s": "stripped_birch_log[axis=y]", "h": "hanging_roots", "B": BEAM, "d": CASK}, ["dttt"], [".ur."], ["h.hh"], ["BBBB"]),
        v({"t": TOP, "u": "potted_red_tulip"}, ["t"], ["u"]), fill=[filled("barrel", "storeroom", most=1)])
f.room("parlour", "entrance", (5, 7), ["welcome", "slop_poi:waiting_bench", "slop_poi:drying_herbs", "lamp"])
# What they give, and what they take for it.
f.piece("dispensary", "wall",
        v({"s": "bookshelf", "t": TOP, "b": "brewing_stand[has_bottle_0=true,has_bottle_2=true]", "k": "cauldron", "x": CHEST, "p": "decorated_pot[facing=south]", "w": "red_wool", "B": BEAM, "m": "potted_brown_mushroom"},
          ["ttxkts"], ["bm..bs"], ["p.pp.s"], ["BBBBBB"]),
        v({"t": TOP, "b": "brewing_stand[has_bottle_0=true,has_bottle_2=true]", "x": CHEST}, ["tx"], ["b."]))
f.piece("leeches", "middle",
        v({"k": "water_cauldron[level=3]", "t": TOP, "r": "red_carpet", "l": "lantern"}, ["tkt", "kkk"], ["l.r", "..."]), v({"k": "water_cauldron[level=3]"}, ["k"]))
f.room("dispensary_room", "service", (5, 7), ["dispensary", "leeches", "slop_poi:drying_herbs", "lamp"], inside={"guards": between(1, 2), "theme": "slop_poi:study"})
f.piece("four_cots", "wall", v({"h": "purple_bed[facing=north,part=head,occupied=false]", "f": "purple_bed[facing=north,part=foot,occupied=false]", "x": CHEST, "c": CANDLE, "t": TOP}, ["hxth", "f..f"], ["..c.", "...."]), v({"x": CHEST}, ["x"]))
f.room("healers_room", "living", (4, 6), ["four_cots", "slop_poi:wardrobe", "lamp"], inside={"guards": between(0, 1), "theme": "slop_poi:storeroom"})
# Below are the ones who got better. Rows of boots, and jars.
f.piece("jars", "wall",
        v({"g": "slime_block", "r": "red_stained_glass", "p": "purple_stained_glass", "t": TOP, "o": POST, "s": "soul_lantern", "B": BEAM, "k": "skeleton_skull[rotation=8]"},
          ["ottto"], ["orgpo"], ["ottto"], ["ok.so"]), v({"r": "red_stained_glass", "t": TOP}, ["tt"], ["r."]), count=(1, 2))
illagers.war_chest(f, "cured")
f.room("recovery", "treasure", (5, 7), ["cured", "jars", "slop_poi:buckets", "lamp"], needs=["cured"], requires=[{"floor": {"max": -1}}], inside={"guards": between(1, 2), "theme": "slop_poi:study"})


def kettle():
    """Nine blocks across on three legs, over a fire, full of something green that glows."""
    m = Model()
    rings = [(3, 2.6), (4, 3.8), (5, 4.4), (6, 4.5), (7, 4.1), (8, 4.6)]
    for y, r in rings:
        for x in range(-5, 6):
            for z in range(-5, 6):
                d = math.hypot(x, z)
                if d <= r and (d > r - 1.1 or y == 3):
                    m.put(x, y, z, "blackstone" if y == 8 else "black_concrete")
                elif d <= r and y == 7:
                    m.put(x, y, z, "slime_block" if (x * 3 + z * 5) % 7 else "verdant_froglight[axis=y]")
    for x, z in ((3, 2), (-3, 2), (0, -4)):
        m.box(x, 0, z, x, 4, z, "polished_blackstone_wall").put(x, 0, z, "polished_blackstone")
    m.put(0, 0, 0, "hay_block[axis=y]").put(0, 1, 0, "campfire[lit=true]").put(1, 0, 0, yards.log("oak", "x")).put(-1, 0, 0, yards.log("oak", "x")).put(0, 0, 1, yards.log("oak", "z")).put(0, 0, -1, yards.log("oak", "z"))
    # The ladle, as long as an oar.
    for i in range(6):
        m.put(1 + i // 2, 8 + i, 0, "stripped_birch_log[axis=y]")
    return m


def toadstool(high, wide):
    m = Model().box(0, 0, 0, 0, high, 0, "mushroom_stem")
    for x in range(-wide, wide + 1):
        for z in range(-wide, wide + 1):
            if abs(x) + abs(z) < 2 * wide:
                edge = max(abs(x), abs(z)) == wide
                m.put(x, high + (0 if edge else 1), z, "red_mushroom_block")
    return m


around = {
    "fence": {"out": 8, "column": ["minecraft:warped_fence"], "post": ["minecraft:crimson_stem[axis=y]", "minecraft:purple_candle[candles=3,lit=true]"], "every": 4, "gaps": 0.2},
    "things": [
        f.thing("kettle", kettle(), **{"from": "front", "out": between(2, 3), "along": between(-9, -7)}),
        f.thing("toadstool", toadstool(6, 3), **{"from": "right", "out": between(3, 5), "along": between(-4, 2)}),
        f.thing("toadstool_2", toadstool(4, 2), **{"from": "left", "out": between(3, 5), "along": between(-4, 5)}),
        f.thing("simples", yards.plot(8, 6, seed=5, crops=("beetroots[age=3]", "red_mushroom", "sweet_berry_bush[age=2]")), **{"from": "front", "out": between(3), "along": between(7, 9), "drape": True}),
        f.thing("stretcher", Model().box(0, 0, 0, 0, 0, 2, "white_wool").put(0, 0, -1, "oak_fence").put(0, 0, 3, "oak_fence"), **{"from": "front", "out": between(3, 5), "along": between(3, 5)}),
        f.thing("patients", Model().box(0, 0, 0, 6, 0, 1, "podzol").put(1, 1, 0, "oak_sign[rotation=0]").put(5, 1, 0, "oak_sign[rotation=0]"), **{"from": "back", "out": between(3, 5), "along": between(-6, 6), "drape": True}),
        f.thing("tree", *[yards.dead_tree(s, 10) for s in (23, 24)], **{"from": "back", "out": between(9, 12), "along": between(-8, 8)}),
    ]}
f.style("kind_house", {
    "wall": of("mud_bricks"), "base": of("mossy_cobblestone"), "trim": of("stripped_dark_oak_log"), "floor": of("dark_oak_planks"),
    "roof": of("crimson_planks"), "roof_stair": of("crimson_stairs"), "roof_slab": of("crimson_slab"), "support": of("stripped_dark_oak_log"), "accent": of("crimson_planks"),
    "wall_stair": of("mossy_cobblestone_stairs"), "rail": of("mossy_cobblestone_wall"), "foundation": of("mossy_cobblestone"), "path": of(("podzol", 1), ("coarse_dirt", 2)),
    "window": of("purple_stained_glass_pane"), "shutter": of("dark_oak_trapdoor"), "chimney": of("mossy_cobblestone"), "light": of("soul_lantern"), "wood": of("dark_oak_planks"),
    "stone": of("mossy_stone_bricks"), "cloth": of("purple_wool")},
    doors={}, roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:lancet"}],
    outside={"walls": {"base": 2, "support": "slop_poi:timber", "spacing": 3, "cornice": "slop_poi:none"}, "sod": True,
             "roof": {"pitch": 3, "belfry": False, "turrets": True}, "around": around})
healers = f.history("open_ward", ["witch"], ["slop_poi:themes/study"])
f.house("kind_house", ["parlour", "ward", "dispensary_room", "healers_room", "recovery"], ["slop_poi:storeroom"], histories=[healers], land="woodland",
        wide=(21, 29), high=(16, 28), route=(3, 4), branches=(1, 2), down=(1, 1), locks=(1, 1), count=(5, 6), max_mobs=8,
        rules=[{"rooms": [f.id("ward")], "requires": [{"main_route": True}]}], key=illagers.key("Matron's Key", "For your own good.", guard=3, captive=1, chest=1))
