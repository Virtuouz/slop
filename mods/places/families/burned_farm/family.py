"""The Farm That Burned Twice: a chimney, rafters, and a cellar whose shelves end a step too early."""

import illagers
import yards
from illagers import BEAM, CANDLE, CASK, CHEST, CRATE, POST, TOP
from poi_kit import Family, Model, bed, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

f.piece("laid_table", "middle",
        v({"t": TOP, "e": chair("east"), "w": chair("west"), "x": "oak_stairs[facing=north,half=top]", "p": "heavy_weighted_pressure_plate[power=0]", "u": "flower_pot", "c": "candle[candles=2,lit=false]"},
          ["wte", "wt.", ".tx"], [".p.", ".c.", ".p."]),
        v({"t": TOP, "p": "heavy_weighted_pressure_plate[power=0]"}, ["tt"], ["pp"]), keep=True)
f.piece("cold_hearth", "wall",
        v({"b": "stone_bricks", "f": "campfire[facing=south,lit=false]", "s": "stone_brick_stairs[facing=north,half=top]", "k": "cauldron", "c": "coal_block"}, ["bfbkc"], ["b.b.."], ["bsb.."], [".b..."]),
        v({"f": "campfire[facing=south,lit=false]", "b": "stone_bricks"}, ["bfb"]), keep=True)
f.room("kitchen", "entrance", ((6, 8), (7, 9)), ["cold_hearth", "laid_table", "slop_poi:larder_shelf"], needs=["laid_table"], inside={"theme": "slop_poi:kitchen"})
f.piece("charred_bed", "wall", v({"h": "gray_bed[facing=north,part=head,occupied=false]", "f": "gray_bed[facing=north,part=foot,occupied=false]", "x": CHEST, "c": "black_carpet"}, ["hx", "fc"]), v({"c": "black_carpet"}, ["c"]))
f.room("sleeping_room", "living", (4, 6), ["charred_bed", "slop_poi:fallen_chair"], inside={"theme": "slop_poi:storeroom"})
# The shelves stand along one wall, and the floor before the last one is scratched in a half circle.
f.piece("false_shelves", "wall",
        v({"t": TOP, "o": POST, "d": CASK, "p": "decorated_pot[facing=south]", "m": "melon", "g": "gray_carpet", "B": BEAM}, ["oddto", "...gg"], ["op.po", "....."], ["BBBBB", "....."]),
        v({"d": CASK}, ["dd"]), fill=[filled("barrel", "kitchen", most=2)])
f.room("cellar", "storage", (5, 7), ["false_shelves", "slop_poi:stacked_stores", "slop_poi:toppled_barrel"], requires=[{"floor": {"max": -1}}], inside={"guards": between(1), "theme": "slop_poi:kitchen"})
# What the fire was to hide: a second life, packed to leave.
f.piece("packed_life", "wall",
        v({"x": CHEST, "c": CRATE, "g": "gold_block", "t": TOP, "m": "cartography_table", "k": CANDLE, "w": "brown_wool"}, ["cxtmw"], ["g.k.."]),
        v({"x": CHEST}, ["x"]), fill=[filled("barrel", "toll")], keep=True)
f.room("behind_the_wall", "secret", (3, 5), ["packed_life", "slop_poi:chest"], inside={"loot": [{"id": "slop_poi:chests/valuables"}]})


def chimney():
    """What a fire leaves standing."""
    m = Model()
    for y in range(11):
        wide = 2 if y < 4 else 1
        m.box(0, y, 0, wide, y, 1, "cobblestone" if y < 9 else "bricks")
    return m.put(1, 0, 1, None).put(1, 1, 1, None).put(1, 0, 2, "campfire[lit=false]").put(0, 10, 0, None).put(-1, 0, 1, "cobblestone").put(3, 0, 0, "cobblestone").put(4, 0, 2, "bricks")


def scarecrow():
    m = Model().box(0, 0, 0, 0, 1, 0, "oak_fence").put(0, 2, 0, "hay_block[axis=y]").put(0, 3, 0, "carved_pumpkin[facing=south]")
    return m.put(-1, 2, 0, "oak_fence[east=true,west=true]").put(1, 2, 0, "oak_fence[east=true,west=true]")


def frame():
    """The barn, or its ribs: five pairs of black posts, the last two fallen in."""
    m = Model()
    for i in range(5):
        z = i * 3
        high = (5, 5, 4, 2, 3)[i]
        m.box(0, 0, z, 0, high, z, "dark_oak_log[axis=y]").box(6, 0, z, 6, high - i % 2, z, "dark_oak_log[axis=y]")
        if i < 3:
            m.box(1, high + 1, z, 2, high + 1, z, "dark_oak_log[axis=x]").put(3, high + 2, z, "dark_oak_log[axis=x]").put(0, high + 1, z, "dark_oak_fence")
            if i != 1:
                m.box(4, high + 1, z, 5, high + 1, z, "dark_oak_log[axis=x]")
    m.box(3, 7, 0, 3, 7, 5, "dark_oak_log[axis=z]")
    for x, z in ((2, 10), (3, 9), (4, 8), (2, 4), (5, 12)):
        m.put(x, 0, z, "coal_block" if x % 2 else "dark_oak_log[axis=x]")
    return m


around = {
    "fence": {"out": 11, "column": ["minecraft:dark_oak_fence"], "post": ["minecraft:dark_oak_fence", "minecraft:dark_oak_fence"], "every": 4, "gaps": 0.45},
    "things": [
        f.thing("chimney", chimney(), **{"from": "right", "out": between(2, 3), "along": between(-3, 3)}),
        f.thing("barn", frame(), **{"from": "left", "out": between(3, 5), "along": between(-3, 3)}),
        f.thing("field", yards.plot(11, 9, seed=7, crops=("wheat[age=2]", "dead_bush", "wheat[age=1]")), **{"from": "front", "out": between(3, 4), "along": between(-12, -9), "drape": True}),
        f.thing("field_2", yards.plot(9, 7, seed=8, crops=("wheat[age=1]", "dead_bush")), **{"from": "front", "out": between(3, 4), "along": between(9, 11), "drape": True}),
        f.thing("scarecrow", scarecrow(), **{"from": "front", "out": between(1), "along": between(-8, -7), "drape": True}),
        f.thing("cart", yards.cart(broken=True), **{"from": "back", "out": between(2, 5), "along": between(-6, 6)}),
        f.thing("dead_tree", *[yards.dead_tree(s, 9) for s in (14, 15)], **{"from": "back", "out": between(8, 10), "along": between(-9, 9)}),
    ]}
f.style("burned_timber", {
    "wall": of("oak_planks"), "base": of("cobblestone"), "trim": of("dark_oak_log"), "floor": of("oak_planks"),
    "roof": of("dark_oak_planks"), "roof_stair": of("dark_oak_stairs"), "roof_slab": of("dark_oak_slab"), "support": of("dark_oak_log"), "accent": of("dark_oak_log"),
    "wall_stair": of("cobblestone_stairs"), "rail": of("oak_fence"), "foundation": of("cobblestone"), "path": of("coarse_dirt"), "window": of("glass_pane"), "shutter": of("oak_trapdoor"),
    "chimney": of("cobblestone"), "light": of("lantern"), "wood": of("oak_planks"), "stone": of("stone_bricks"), "cloth": of("gray_wool"), "hidden": of("cracked_stone_bricks")},
    doors={}, roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:shutter"}],
    outside={"walls": {"base": 2, "support": "slop_poi:timber", "spacing": 4, "cornice": "slop_poi:none"}, "sod": True, "roof": {"belfry": False}, "around": around})
f.house("burned_timber", ["kitchen", "sleeping_room", "cellar"], ["behind_the_wall", "slop_poi:pantry"], histories=["slop_poi:burned"], land="open_land", wide=(13, 21), high=(11, 22),
        route=(3, 3), down=(1, 1), secrets=(1, 1), count=(4, 5), rules=[{"rooms": [f.id("cellar")], "requires": [{"main_route": True}]}])
