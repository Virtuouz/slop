"""The Red Forge: two chimneys that never go out, lava in a trough, and a mark on every blade."""

import illagers
import yards
from illagers import BEAM, CASK, CHEST, CRATE, GUARD, POST, SHAFT, TOP
from poi_kit import Family, Model, between, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
# Iron in the cauldrons, fire below the hood, and the water to quench it a step away. The bellows lie on their side.
f.piece("crucible", "wall",
        v({"b": "stone_bricks", "L": "lava_cauldron", "f": "blast_furnace[facing=south,lit=true]", "s": "stone_brick_stairs[facing=north,half=top]", "k": "water_cauldron[level=3]",
           "c": SHAFT, "w": "stripped_oak_log[axis=z]", "g": "gray_wool"},
          ["bfLLLfb", ".....gw"], ["bb...bb", "......."], ["bbbbbbb", ".sssss."], [".bbbbb.", "......."]),
        v({"b": "stone_bricks", "L": "lava_cauldron", "f": "blast_furnace[facing=south,lit=true]", "s": "stone_brick_stairs[facing=north,half=top]"},
          ["bLLfb", "....."], ["b..bb", "....."], ["bbbbb", ".sss."]), keep=True)
f.piece("anvils", "middle",
        v({"a": "anvil[facing=east]", "k": "water_cauldron[level=3]", "l": "stripped_oak_log[axis=y]", "g": "grindstone[face=floor,facing=south]", "i": "iron_bars", "m": "magma_block"},
          ["a.m", "...", "k.a"]),
        v({"a": "anvil[facing=east]", "k": "water_cauldron[level=3]"}, ["ak"]))
f.piece("casting_bed", "middle", v({"m": "magma_block", "b": "polished_blackstone_slab[type=bottom]", "i": "iron_bars"}, ["bbbb", "bmmb", "bbbb"]), v({"m": "magma_block"}, ["m"]))
f.piece("finished_blades", "wall",
        v({"o": POST, "r": SHAFT, "a": "lightning_rod[facing=up]", "B": BEAM, "x": CHEST, "s": "smithing_table"}, ["orxrso"], ["oa.a.o"], ["BBBBBB"]),
        v({"x": CHEST, "s": "smithing_table"}, ["xs"]))
f.room("forge_floor", "service", ((9, 11), (9, 12)), ["crucible", "anvils", "finished_blades", "casting_bed", "slop_poi:buckets", "lamp"], height=(6, 7), needs=["crucible", "anvils"], max_doors=4,
       inside={"guards": between(2, 3), "theme": "slop_poi:workshop", "mobs": [{"id": "minecraft:vindicator"}]})
# Where the axes are handed out, over a counter.
f.piece("counter", "wall",
        v({"t": TOP, "o": POST, "B": BEAM, "G": GUARD, "a": "iron_trapdoor[facing=south,half=bottom,open=false]", "d": CASK, "l": "lantern"},
          ["..G.d", "ottto"], ["....l", "oaa.o"], [".....", "oBBBo"]),
        v({"t": TOP, "d": CASK}, ["td"]), fill=[filled("barrel", "armory", most=1)])
f.room("front_shop", "entrance", ((7, 9), (6, 8)), ["counter", "slop_poi:crates", "slop_poi:waiting_bench", "lamp"], inside={"guards": between(1)})
f.piece("coal_heap", "corner",
        v({"c": "coal_block", "p": "black_carpet", "s": "oak_trapdoor[facing=south,half=bottom,open=false]"}, ["cccc", "ccc.", "cc.p", "c..."], ["cc..", "c...", "....", "...."], ["c...", "....", "....", "...."]),
        v({"c": "coal_block"}, ["cc", "c."], ["c.", ".."]), count=(1, 2))
f.piece("ore_carts", "wall",
        v({"o": "raw_iron_block", "r": "rail[shape=east_west]", "d": CRATE, "w": "stripped_oak_log[axis=x]"}, ["odod", "rrrr"], [".o..", "...."]),
        v({"o": "raw_iron_block"}, ["o"]), fill=[filled("barrel", "workshop", most=1)])
f.room("coal_store", "storage", (5, 7), ["coal_heap", "ore_carts", "lamp"], inside={"guards": between(0, 1), "theme": "slop_poi:workshop"})
illagers.armory(f, size=(5, 7), vault=True, prefers=[{"behind_lock": True, "weight": 8}])
illagers.guardroom(f, name="smiths_bunks", size=(5, 7))


def chimney(high, seed):
    """Square and wide at the foot, drawn in twice, with iron bands and fire at the top."""
    m = Model()
    for y in range(high):
        r = 2 if y < high // 2 else 1
        for x in range(-r, r + 1):
            for z in range(-r, r + 1):
                if max(abs(x), abs(z)) == r:
                    band = y in (high // 4, high // 2 - 1, high - 3)
                    m.put(x, y, z, "polished_blackstone" if band or y == 0 else "bricks")
    for x in range(-2, 3):
        for z in range(-2, 3):
            if max(abs(x), abs(z)) == 2 and abs(x) + abs(z) < 4:
                m.put(x, high, z, "blackstone_slab[type=bottom]")
            elif max(abs(x), abs(z)) == 1:
                m.put(x, high, z, "polished_blackstone")
    m.put(0, high - 2, 0, "hay_block[axis=y]").put(0, high - 1, 0, "campfire[lit=true]")
    # The fire door.
    return m.box(-1, 0, 2, 1, 2, 2, "polished_blackstone").put(0, 0, 2, "blast_furnace[facing=south,lit=true]").put(0, 1, 2, "iron_bars").put(0, 0, 3, "coal_block" if seed % 2 else "barrel[facing=up]")


def slag():
    m = Model()
    for x in range(7):
        for z in range(6):
            for y in range(3 - (abs(x - 3) + abs(z - 2)) // 2):
                m.put(x, y, z, "magma_block" if (x, y, z) == (3, 2, 2) else "blackstone" if (x + z * 2 + y) % 4 else "coal_block")
    return m


around = {
    "road": {"out": 9, "width": 3, "length": 26, "worn": 0.1, "blocks": [{"id": "minecraft:coarse_dirt", "weight": 2}, {"id": "minecraft:dirt_path", "weight": 2}]},
    "things": [
        f.thing("chimney_left", chimney(17, 1), **{"from": "left", "out": between(2), "along": between(-3, 0)}),
        f.thing("chimney_right", chimney(14, 2), **{"from": "left", "out": between(2), "along": between(5, 6)}),
        f.thing("slag", slag(), **{"from": "back", "out": between(3, 5), "along": between(-6, 6)}),
        f.thing("slag_2", slag(), **{"from": "left", "out": between(9, 11), "along": between(-4, 4)}),
        f.thing("coal_cart", yards.cart([(0, 1, "coal_block"), (1, 1, "coal_block"), (2, 2, "coal_block")]), **{"from": "front", "out": between(2, 3), "along": between(5, 8)}),
        f.thing("log_pile", yards.wood_pile(6, "dark_oak"), **{"from": "right", "out": between(2, 3), "along": between(-4, 4)}),
        f.thing("test_post", yards.dummies(2), **{"from": "front", "out": between(3, 4), "along": between(-9, -6)}),
        f.thing("stump", Model().put(0, 0, 0, yards.log("dark_oak")), **{"from": "right", "out": between(7, 12), "along": between(-9, 9), "drape": True}),
        f.thing("stump_2", Model().put(0, 0, 0, yards.log("dark_oak")), **{"from": "back", "out": between(9, 13), "along": between(-9, 9), "drape": True}),
    ]}
f.style("forge_brick", {
    "wall": of("bricks"), "base": of("blackstone"), "trim": of("polished_blackstone"), "floor": of("blackstone"),
    "roof": of("deepslate_tiles"), "roof_stair": of("deepslate_tile_stairs"), "roof_slab": of("deepslate_tile_slab"), "support": of("polished_blackstone_bricks"),
    "accent": of("polished_blackstone_bricks"), "wall_stair": of("blackstone_stairs"), "rail": of("blackstone_wall"), "foundation": of("blackstone"),
    "path": of(("coarse_dirt", 2), ("dirt_path", 1)), "window": of("iron_bars"), "chimney": of("bricks"), "light": of("lantern"), "wood": of("dark_oak_planks"),
    "stone": of("polished_blackstone_bricks"), "cloth": of("gray_wool")},
    doors={}, roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:grate"}],
    outside={"walls": {"base": 2, "support": "slop_poi:pilaster", "spacing": 4, "cornice": "slop_poi:corbels"}, "roof": {"belfry": False}, "around": around})
f.house("forge_brick", ["front_shop", "forge_floor", "coal_store", "armory", "smiths_bunks"], ["slop_poi:storeroom", "slop_poi:mess_hall"], land="dry_land",
        wide=(25, 33), high=(13, 26), route=(3, 4), branches=(1, 2), loops=(0, 1), locks=(1, 1), count=(5, 6), max_mobs=12,
        rules=[{"rooms": [f.id("forge_floor")], "requires": [{"main_route": True}]}], key=illagers.key("Forge Key", "Still warm.", guard=3, frame=2, chest=1))
