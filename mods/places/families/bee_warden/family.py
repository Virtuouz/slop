"""The Bee Warden's House: a straw hive as tall as a house, beds of flowers in stripes, and honey in rooms meant for people."""

import math

import illagers
import yards
from illagers import BEAM, CANDLE, CASK, CHEST, CRATE, POST, TOP
from poi_kit import Family, Model, bed, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
HIVE, COMB, HONEY = "beehive[facing=south,honey_level=5]", "honeycomb_block", "honey_block"
# The press stands full. It was last turned a good while ago, and the floor sticks.
f.piece("honey_press", "middle",
        v({"o": POST, "B": BEAM, "h": HONEY, "s": "smooth_stone", "p": "oak_fence", "t": "oak_planks", "k": "cauldron", "y": "yellow_carpet"}, ["oso", "yky"], ["oho", "..."], ["oto", "..."], ["BpB", "..."]),
        v({"h": HONEY, "s": "smooth_stone", "t": "oak_planks"}, ["s"], ["h"], ["t"]), keep=True)
f.piece("comb_wall", "wall",
        v({"c": COMB, "h": HONEY, "b": "bee_nest[facing=south,honey_level=5]", "o": POST}, ["occhco"], ["ochcco"], ["occbco"], ["ccc..c"]),
        v({"c": COMB, "h": HONEY}, ["ch"], ["cc"]), count=(1, 2))
f.piece("jars", "wall",
        v({"t": TOP, "d": CASK, "p": "decorated_pot[facing=south]", "u": "flower_pot", "x": CHEST}, ["dtxtd"], [".p.p."]),
        v({"x": CHEST, "d": CASK}, ["xd"]), fill=[filled("barrel", "kitchen", most=2)])
f.room("honey_room", "service", ((5, 7), (6, 8)), ["honey_press", "comb_wall", "jars", "lamp"], height=(5, 6), needs=["honey_press"], inside={"theme": "slop_poi:kitchen"})
# Veils by the door, and boots for nobody.
f.piece("veils", "wall",
        v({"o": POST, "B": BEAM, "w": "white_wall_banner[facing=south]", "b": HIVE, "t": TOP, "s": "smoker[facing=south,lit=false]"}, ["o.sbo"], ["owtwo"], ["BBBBB"]),
        v({"b": HIVE}, ["b"]))
f.room("veil_hall", "entrance", (5, 6), ["veils", "slop_poi:drying_herbs", "lamp"])
# They came in through the window and built where it was soft.
f.piece("bed_comb", "wall",
        v({"h": "yellow_bed[facing=north,part=head,occupied=false]", "f": "yellow_bed[facing=north,part=foot,occupied=false]", "c": COMB, "y": HONEY, "n": "bee_nest[facing=south,honey_level=5]", "x": CHEST},
          ["chcx", "cf.."], ["cn..", "c..."], ["cc..", "...."]),
        v({"c": COMB, "h": "yellow_bed[facing=north,part=head,occupied=false]", "f": "yellow_bed[facing=north,part=foot,occupied=false]"}, ["hc", "f."]), keep=True)
f.piece("warden_desk", "wall", v({"t": TOP, "c": chair("north"), "u": "flower_pot", "l": "lectern[facing=south]", "s": "bookshelf"}, ["stl", ".c."], ["su.", "..."]), v({"s": "bookshelf"}, ["s"]))
f.room("warden_bed", "living", (4, 6), ["bed_comb", "warden_desk", "lamp"], needs=["bed_comb"], inside={"theme": "slop_poi:study"})
f.room("wax_store", "storage", (4, 5), ["slop_poi:stacked_stores", "slop_poi:candle_stand", "lamp"], inside={"theme": "slop_poi:storeroom"})


def skep():
    """A hive of straw rope, coil on coil, with a dark hole that somebody could crawl into."""
    m = Model()
    rings = [4.6, 4.8, 4.8, 4.6, 4.4, 4.0, 3.4, 2.6, 1.6]
    for y, r in enumerate(rings):
        for x in range(-5, 6):
            for z in range(-5, 6):
                d = math.hypot(x, z)
                if d <= r and (d > r - 1.2 or y == len(rings) - 1 or d > rings[y + 1] - 0.4):
                    along = "x" if abs(z) > abs(x) else "z"
                    m.put(x, y, z, "stripped_birch_wood[axis=y]" if y % 3 == 2 else f"hay_block[axis={along}]")
    for x in (-1, 0, 1):
        for y in (0, 1, 2):
            if abs(x) + y < 3:
                m.put(x, y, 4, None).put(x, y, 5, None)
    m.box(-2, 0, -2, 2, 0, 2, COMB).box(-1, 1, -3, 1, 3, -3, COMB).put(0, 1, -2, HONEY).put(0, 1, 0, "guard south minecraft:bee")
    m.put(0, 9, 0, "hay_block[axis=y]").put(0, 10, 0, "oak_fence").put(-2, 1, 1, "bee_nest[facing=south,honey_level=5]")
    return m


def flowers(rows, along=9):
    m = Model()
    for i, kind in enumerate(rows):
        m.box(0, 0, i * 2, along, 0, i * 2, kind)
    return m


def hives(n=4):
    m = Model()
    for i in range(n):
        m.put(i * 2, 0, 0, "oak_fence").put(i * 2, 1, 0, HIVE).put(i * 2, 2, 0, "oak_slab[type=bottom]")
    return m.put(3, 0, 2, "guard south minecraft:bee").put(5, 0, 2, "guard south minecraft:bee")


around = {
    "fence": {"out": 9, "column": ["minecraft:birch_fence"], "post": ["minecraft:birch_log[axis=y]", "minecraft:birch_slab[type=bottom]"], "every": 4, "gaps": 0.1, "sides": ["front", "left", "right"]},
    "things": [
        f.thing("skep", skep(), **{"from": "right", "out": between(2, 3), "along": between(-2, 2)}),
        f.thing("hives", hives(), **{"from": "left", "out": between(2, 3), "along": between(-5, 0)}),
        f.thing("flowers", flowers(["dandelion", "poppy", "cornflower"]), **{"from": "front", "out": between(3), "along": between(-9, -6), "drape": True}),
        f.thing("flowers_2", flowers(["oxeye_daisy", "allium", "dandelion"]), **{"from": "front", "out": between(3), "along": between(6, 9), "drape": True}),
        f.thing("flowers_3", flowers(["cornflower", "dandelion", "allium", "poppy"], 12), **{"from": "back", "out": between(3, 4), "along": between(-4, 4), "drape": True}),
        f.thing("tree", *[yards.tree(s, "cherry", 6, crown=3.0) for s in (41, 42)], **{"from": "back", "out": between(11, 13), "along": between(-8, 8)}),
        f.thing("wood", yards.wood_pile(4, "birch"), **{"from": "left", "out": between(2), "along": between(3, 5), "turn": 1}),
    ]}
f.style("bee_cottage", {
    "wall": of("birch_planks"), "base": of("cobblestone"), "trim": of("stripped_oak_log"), "floor": of("oak_planks"),
    "roof": of("oak_planks"), "roof_stair": of("oak_stairs"), "roof_slab": of("oak_slab"), "support": of("stripped_oak_log"), "accent": of("honeycomb_block"),
    "wall_stair": of("cobblestone_stairs"), "rail": of("birch_fence"), "foundation": of("cobblestone"), "path": of("dirt_path"), "window": of("yellow_stained_glass_pane"),
    "shutter": of("birch_trapdoor"), "chimney": of("bricks"), "light": of("lantern"), "wood": of("oak_planks"), "stone": of("stone_bricks"), "cloth": of("yellow_wool")},
    roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:shutter"}],
    outside={"walls": {"base": 1, "support": "slop_poi:timber", "spacing": 3, "cornice": "slop_poi:none"}, "roof": {"belfry": False}, "around": around})
alone = f.history("left_to_bees", [], ["slop_poi:themes/storeroom"])
f.house("bee_cottage", ["veil_hall", "honey_room", "warden_bed"], ["wax_store"], histories=[alone], land="open_land", wide=(17, 23), high=(11, 20), route=(3, 3), count=(3, 4))
