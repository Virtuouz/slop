"""The Blind Astronomer: a thin tower with a green spire, an armillary sphere at its foot, and a room full of stars that aren't there."""

import math

import illagers
import yards
from illagers import BEAM, CANDLE, CASK, CHEST, POST, TOP
from poi_kit import Family, Model, bed, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
# Each floor has one of his eyepieces on a cushion, and each is scratched a little more.
f.piece("eyepiece", "middle",
        v({"q": "quartz_pillar[axis=y]", "b": "blue_carpet", "r": "lightning_rod[facing=up]"}, [".b.", "bqb", ".b."], ["...", ".r.", "..."]),
        v({"q": "quartz_pillar[axis=y]", "r": "lightning_rod[facing=up]"}, ["q"], ["r"]), keep=True)
f.piece("sky_chart", "wall",
        v({"b": "blue_wool", "s": "sea_lantern", "k": "blue_concrete", "t": TOP, "c": CANDLE, "m": "cartography_table"}, ["tmt"], ["c.."], ["ksk"], ["bkb"]),
        v({"m": "cartography_table"}, ["m"]))
f.room("foyer", "entrance", (6, 8), ["sky_chart", "slop_poi:waiting_bench", "slop_poi:banner", "lamp"])
# The students copy what he dictates. He can't see that they write other numbers.
f.piece("copy_desks", "wall",
        v({"e": "lectern[facing=south]", "c": chair("north"), "G": "guard north minecraft:vindicator", "s": "bookshelf", "l": "lantern"}, ["esese", ".G..c"], [".s.s.", "....."], [".l...", "....."]),
        v({"e": "lectern[facing=south]", "c": chair("north")}, ["e", "c"]))
f.piece("star_shelves", "wall", v({"s": "bookshelf", "g": "blue_stained_glass", "t": TOP, "x": CHEST, "B": BEAM}, ["ssxss"], ["sg.gs"], ["ss.ss"], ["BBBBB"]), v({"s": "bookshelf", "x": CHEST}, ["sx"]))
f.room("scriptorium", "service", (6, 8), ["copy_desks", "star_shelves", "eyepiece", "lamp"], needs=["eyepiece"], inside={"guards": between(1, 2), "theme": "slop_poi:study"})
f.piece("bunks", "corner", v({"h": bed("head"), "f": bed("foot"), "t": TOP, "c": CANDLE, "x": CHEST}, ["htx", "f.."], [".c.", "..."]), v({"h": bed("head"), "f": bed("foot")}, ["h", "f"]), count=(1, 2))
f.room("students_floor", "living", (6, 8), ["bunks", "eyepiece", "slop_poi:wardrobe", "lamp"], inside={"guards": between(1, 2), "theme": "slop_poi:barracks"})
# Lamps and spheres on chains, in the order he remembers them.
GLOBES = {"c": "chain[axis=y]", "s": "sea_lantern", "g": "gold_block", "p": "pearlescent_froglight[axis=y]", "k": "blue_ice", "a": "amethyst_block"}
f.piece("orrery", "ceiling",
        v(GLOBES, ["a...k", ".....", "..s..", ".....", "p...g"], ["c...c", "..c..", ".csc.", "..c..", "c...c"], ["c...c", ".....", "..c..", ".....", "c...c"]),
        v(GLOBES, ["a.k", ".s.", "p.g"], ["c.c", ".c.", "c.c"]), v(GLOBES, ["s"], ["c"]), light=True, keep=True)
f.piece("great_glass", "wall",
        v({"b": "waxed_copper_block", "t": "waxed_cut_copper", "q": "polished_andesite", "g": "tinted_glass", "c": chair("south"), "e": CHEST},
          ["qq.", ".qe", ".c."], ["...", "bb.", "..."], ["tt.", "...", "..."], ["g..", "...", "..."]),
        v({"e": CHEST}, ["e"]), keep=True)
f.room("observatory", "ceremonial", (7, 9), ["orrery", "great_glass", "sky_chart", "star_shelves"], height=(6, 7), needs=["orrery"], requires=[{"top_floor": True}],
       inside={"guards": between(2, 3), "theme": "slop_poi:study", "mobs": [{"id": "minecraft:evoker"}, {"id": "minecraft:vindicator", "weight": 3}]})


def armillary():
    """Three hoops of copper, one in another, each tilted its own way, on a stand of stone. Nine blocks high without the stand."""
    m = Model().box(-1, 0, -1, 1, 0, 1, "polished_andesite").box(0, 1, 0, 0, 2, 0, "polished_andesite")
    cy, r = 8, 5
    for i in range(160):
        a = math.tau * i / 160
        x, y = r * math.cos(a), r * math.sin(a)
        m.put(round(x), cy + round(y), 0, "waxed_cut_copper")
        m.put(round(x * 0.96), cy + round(x * 0.45), round(y * 0.9), "waxed_oxidized_cut_copper")
    for i in range(-6, 7):
        m.put(round(i * 0.5), cy + i, 0, "gold_block" if abs(i) == 6 else "chain[axis=y]" if abs(i) > 1 else "waxed_copper_block")
    return m.put(0, cy, 0, "sea_lantern")


around = {"things": [
    f.thing("armillary", armillary(), **{"from": "front", "out": between(4, 5), "along": between(-10, -8)}),
    f.thing("sundial", Model().box(-2, 0, -2, 2, 0, 2, "smooth_stone_slab[type=bottom]").box(0, 1, 0, 0, 2, 0, "waxed_cut_copper").put(0, 1, 1, "waxed_cut_copper_stairs[facing=north]"), **{"from": "front", "out": between(4, 5), "along": between(7, 9)}),
    *[f.thing(f"star_stone_{i}", Model().box(0, 0, 0, 0, h, 0, "polished_andesite").put(0, h + 1, 0, "blue_ice" if i % 2 else "lapis_block"), **{"from": s, "out": between(5, 9), "along": between(a, a + 2), "drape": True})
      for i, (s, a, h) in enumerate((("left", -7, 2), ("left", 3, 1), ("right", -6, 1), ("right", 4, 3), ("back", -3, 2), ("front", 14, 1)))],
    f.thing("tree", *[yards.dead_tree(s, 7) for s in (33, 34)], **{"from": "back", "out": between(6, 9), "along": between(-8, 8)}),
]}
f.style("star_stone", {
    "wall": of("stone_bricks"), "base": of("polished_andesite"), "trim": of("polished_andesite"), "floor": of("dark_prismarine"),
    "roof": of("dark_prismarine"), "roof_stair": of("dark_prismarine_stairs"), "roof_slab": of("dark_prismarine_slab"), "support": of("polished_andesite"),
    "accent": of("waxed_cut_copper"), "wall_stair": of("stone_brick_stairs"), "rail": of("stone_brick_wall"), "foundation": of("stone_bricks"), "path": of(("stone_bricks", 1), ("andesite", 1)),
    "window": of("blue_stained_glass_pane"), "chimney": of("stone_bricks"), "light": of("lantern"), "wood": of("dark_oak_planks"), "stone": of("stone_bricks"), "cloth": of("blue_wool")},
    roof_shapes=[{"id": "slop_poi:cone"}], window_shapes=[{"id": "slop_poi:lancet"}],
    outside={"walls": {"base": 3, "support": "slop_poi:pilaster", "spacing": 4, "cornice": "slop_poi:corbels"},
             "roof": {"pitch": 3, "belfry": False, "tower": [{"id": "slop_poi:cone"}]}, "around": around})
f.house("star_stone", ["foyer", "scriptorium", "students_floor", "observatory"], ["slop_poi:bedroom"], land="high_land", wide=(13, 15), high=(30, 48), route=(4, 5), branches=(0, 0), up=(3, 4),
        count=(4, 5), max_mobs=9, rules=[{"rooms": [f.id("observatory")], "requires": [{"end_of_main_route": True}]}])
