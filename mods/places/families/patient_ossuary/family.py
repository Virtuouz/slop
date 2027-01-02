"""The Patient Ossuary: a mausoleum on the land, and under it two floors of people put in order."""

import math

import illagers
import yards
from illagers import CANDLE, CANDLES, CHEST, TOP
from poi_kit import Family, Model, between, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
B, BX = "bone_block[axis=y]", "bone_block[axis=x]"
# From the longest to the shortest. The bay at the end is swept, and has its sign already.
f.piece("sorted_bays", "wall",
        v({"b": B, "x": BX, "p": "stone_brick_wall", "s": "stone_brick_slab[type=top]", "k": "skeleton_skull[rotation=0]", "g": "oak_wall_sign[facing=south]", "c": CANDLE},
          ["pbxpxp."], ["pbxpkp."], ["pbkpgp."], ["sssssss"]),
        v({"b": B, "x": BX, "p": "stone_brick_wall", "k": "skeleton_skull[rotation=0]"}, ["bxp"], ["bkp"], ["k.."]), keep=True)
f.piece("bone_pillar", "middle", v({"b": B, "k": "skeleton_skull[rotation=0]", "r": "stone_brick_slab[type=bottom]"}, ["rrr", "rbr", "rrr"], ["...", ".b.", "..."], ["...", ".b.", "..."], ["...", ".k.", "..."]),
        v({"b": B, "k": "skeleton_skull[rotation=3]"}, ["b"], ["k"]), count=(1, 2))
f.piece("sorting_table", "middle",
        v({"t": "smooth_stone_slab[type=top]", "x": BX, "k": "skeleton_skull[rotation=10]", "c": CANDLE, "h": "bone_block[axis=z]"}, ["tttt"], ["k.c."]), v({"t": "smooth_stone_slab[type=top]", "k": "skeleton_skull[rotation=10]"}, ["t"], ["k"]))
f.room("sorting_hall", "sacred", ((8, 10), (9, 12)), ["sorted_bays", "bone_pillar", "sorting_table", "lamp"], height=(4, 5), needs=["sorted_bays"], max_doors=4, lifts=["not_at_entrance"],
       requires=[{"floor": {"max": -1}}], inside={"guards": between(2, 3), "theme": "slop_poi:chapel"})
f.piece("founder", "middle",
        v({"a": "polished_andesite", "s": "smooth_stone_slab[type=bottom]", "c": CANDLE}, ["aaa", "aaa"], ["sss", "ssc"]), v({"s": "smooth_stone", "c": CANDLE}, ["ss"], ["c."]))
f.room("mausoleum", "entrance", ((7, 9), (7, 9)), ["founder", "slop_poi:urns", "slop_poi:candle_stand", "lamp"], height=(5, 6))
f.piece("niches", "wall",
        v({"s": "stone_brick_slab[type=top]", "a": "stone_bricks", "x": BX, "k": "skeleton_skull[rotation=8]", "c": CANDLE}, ["axkxa"], ["sssss"], ["axc.a"], ["sssss"]), v({"x": BX}, ["xx"]), count=(2, 3))
f.room("gallery", "sacred", ((4, 5), (8, 11)), ["niches", "slop_poi:urns", "lamp"], lifts=["not_at_entrance"], requires=[{"floor": {"max": -1}}], inside={"guards": between(1, 2), "theme": "slop_poi:chapel"})
illagers.war_chest(f, "reliquary")
f.piece("abbot", "wall", v({"b": B, "q": "quartz_stairs[facing=north]", "g": "gold_block", "k": "wither_skeleton_skull[rotation=0]", "c": CANDLES}, ["bqb"], ["bkb"], ["bgb"], ["cbc"]), v({"b": B, "k": "skeleton_skull[rotation=0]"}, ["b"], ["k"]))
f.room("abbots_cell", "treasure", (6, 8), ["reliquary", "abbot", "slop_poi:candle_stand", "lamp"], needs=["reliquary"], requires=[{"end_of_main_route": True}, {"floor": {"max": -1}}],
       inside={"guards": between(2, 3), "theme": "slop_poi:chapel"})


def skull_pillar(high=3):
    return Model().put(0, 0, 0, "chiseled_stone_bricks").box(0, 1, 0, 0, high - 1, 0, "bone_block[axis=y]").put(0, high, 0, "chiseled_stone_bricks").put(0, high + 1, 0, "skeleton_skull[rotation=0]")


def dome():
    """Ribs of bone that meet over a stone hand."""
    m = Model()
    for i in range(8):
        a = math.tau * i / 8
        for k in range(13):
            t = math.pi / 2 * k / 12
            m.put(round(4.4 * math.cos(t) * math.cos(a)), round(7 * math.sin(t)), round(4.4 * math.cos(t) * math.sin(a)), "bone_block[axis=y]")
    return m.box(-1, 0, -1, 1, 0, 1, "stone_bricks").box(0, 1, 0, 0, 2, 0, "polished_andesite").put(0, 3, 0, CANDLES)


around = {
    "fence": {"out": 8, "column": ["minecraft:stone_bricks", "minecraft:iron_bars"], "post": ["minecraft:stone_bricks", "minecraft:stone_bricks", "minecraft:skeleton_skull[rotation=0]"], "every": 5, "gaps": 0.25},
    "things": [
        *[f.thing(f"skull_{s}{i}", skull_pillar(3 + i % 2), **{"from": "front", "out": between(2 + i * 3), "along": between(a), "drape": True}) for s, a in (("l", -3), ("r", 3)) for i in range(3)],
        f.thing("ribs", dome(), **{"from": "left", "out": between(2, 4), "along": between(-3, 3)}),
        f.thing("dug_grave", Model().box(0, 0, 0, 0, 0, 2, "coarse_dirt").box(1, 1, 0, 1, 1, 2, "coarse_dirt").put(0, 1, -1, "stone_brick_wall"), **{"from": "right", "out": between(2, 4), "along": between(-4, 4), "drape": True}),
        f.thing("tree", *[yards.dead_tree(s, 9) for s in (43, 44)], **{"from": "right", "out": between(5, 7), "along": between(-7, 7)}),
    ]}
f.style("bone_order", {
    "wall": of("stone_bricks"), "base": of("polished_andesite"), "trim": of("bone_block"), "floor": of("polished_andesite"),
    "roof": of("bone_block"), "roof_stair": of("quartz_stairs"), "roof_slab": of("quartz_slab"), "support": of("bone_block"), "accent": of("chiseled_stone_bricks"),
    "wall_stair": of("stone_brick_stairs"), "rail": of("stone_brick_wall"), "foundation": of("stone_bricks"), "path": of("cobblestone"), "window": of("iron_bars"), "chimney": of("stone_bricks"),
    "light": of("soul_lantern"), "wood": of("spruce_planks"), "stone": of("stone_bricks"), "cloth": of("gray_wool")},
    doors={}, roof_shapes=[{"id": "slop_poi:cone"}], window_shapes=[{"id": "slop_poi:slit"}],
    outside={"walls": {"base": 2, "support": "slop_poi:buttress", "spacing": 3, "cornice": "slop_poi:ledge"}, "sod": True, "roof": {"pitch": 2, "belfry": False, "tower": [{"id": "slop_poi:cone"}]}, "around": around})
sorted_dead = f.history("sorted_dead", ["skeleton", "skeleton", "stray"], ["slop_poi:themes/chapel"], light=0.6)
f.house("bone_order", ["mausoleum", "gallery", "sorting_hall", "abbots_cell"], ["slop_poi:burial_chamber", "slop_poi:ossuary"], histories=[sorted_dead], land="dry_land", wide=(19, 27), high=(16, 30),
        route=(4, 4), branches=(0, 1), down=(1, 2), locks=(1, 1), count=(4, 5), key=illagers.key("Key of Knuckles", "Two of them are still warm.", guard=2, chest=2))
