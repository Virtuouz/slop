"""The Plague Chapel: white walls, a copper roof gone green, and beds where the pews were. The doors were shut from outside."""

import illagers
import yards
from illagers import BEAM, CANDLE, CANDLES, CASK, CHEST, CRATE, POST, TOP
from poi_kit import Family, Model, bed, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
SICK = {"h": "white_bed[facing=north,part=head,occupied=false]", "f": "white_bed[facing=north,part=foot,occupied=false]"}
# A row of beds along a wall with a basin between each two. A strip of black cloth hangs over whoever has died; the last bed is made.
f.piece("sick_row", "wall",
        v({**SICK, "k": "water_cauldron[level=1]", "w": "black_wall_banner[facing=south]", "c": CANDLE, "t": "smooth_stone_slab[type=top]", "r": "red_carpet"},
          ["htkhthk", "f..fr.f"[:7]], [".c...c.", "......."], ["w..w...", "......."]),
        v({**SICK, "k": "water_cauldron[level=1]", "w": "black_wall_banner[facing=south]"}, ["hkh", "f.f"], ["...", "..."], ["w..", "..."]),
        v(SICK, ["h", "f"]), count=(2, 3), keep=True)
f.piece("high_altar", "wall",
        v({"s": "polished_andesite", "l": "smooth_stone_slab[type=bottom]", "c": CANDLES, "g": "gold_block", "b": "bell[attachment=floor,facing=south]", "w": "white_wool", "o": "polished_andesite_stairs[facing=north]"},
          ["lsssl", ".ooo."], [".cbc.", "....."], [".....", "....."]),
        v({"s": "polished_andesite", "c": CANDLES}, ["ss"], [".c"]))
f.piece("censer", "ceiling", v({"c": "chain[axis=y]", "l": "soul_lantern[hanging=true]"}, ["l"], ["c"], ["c"]), light=True)
f.room("nave", "sacred", ((7, 9), (11, 14)), ["high_altar", "sick_row", "censer"], height=(6, 7), needs=["sick_row"], lifts=["not_at_entrance"],
       max_doors=4, inside={"guards": between(3, 4), "theme": "slop_poi:chapel"})
# The porch. Planks across the door lie on the floor: they were nailed up outside, and broken from within.
f.piece("broken_boards", "floor", v({"p": "oak_trapdoor[facing=south,half=bottom,open=false]"}, ["p.p", ".p."]), v({"p": "oak_trapdoor[facing=south,half=bottom,open=false]"}, ["p"]))
f.piece("alms", "wall", v({"d": CASK, "c": CANDLE, "t": TOP, "g": "light_weighted_pressure_plate[power=0]"}, ["dt"], ["cg"]), v({"d": CASK}, ["d"]), fill=[filled("barrel", "toll")])
f.room("porch", "entrance", (4, 6), ["alms", "broken_boards", "censer"])
# The healer's side room. He wrote down everyone who came in.
f.piece("simples", "wall",
        v({"s": "bookshelf", "b": "brewing_stand[has_bottle_0=true]", "t": TOP, "k": "water_cauldron[level=3]", "d": CASK, "l": "lantern", "r": "hanging_roots", "B": BEAM},
          ["sttkd"], [".bl.."], ["BBBBB"]),
        v({"b": "brewing_stand[has_bottle_0=true]", "t": TOP, "k": "water_cauldron[level=3]"}, ["tk"], ["b."]), fill=[filled("barrel", "study", most=1)])
f.piece("death_roll", "wall",
        v({"e": "lectern[facing=south]", "c": chair("north"), "p": "white_carpet", "s": "bookshelf", "x": CHEST}, ["sex", ".cp"], ["s..", "..."]),
        v({"e": "lectern[facing=south]", "x": CHEST}, ["ex"]))
f.room("vestry", "service", (4, 6), ["simples", "death_roll", "censer"], inside={"guards": between(0, 1), "theme": "slop_poi:study"})
# Below the nave they lie in layers, wrapped.
f.piece("wrapped_dead", "wall",
        v({"q": "quartz_pillar[axis=x]", "w": "white_wool", "s": "smooth_stone_slab[type=top]", "o": "polished_andesite", "c": CANDLE},
          ["owwoqqo"], ["osso.so"], ["oqqoc.o"], ["ossosso"]),
        v({"w": "white_wool", "s": "smooth_stone_slab[type=top]", "o": "polished_andesite"}, ["oww"], ["oss"], ["..."]), count=(1, 2))
f.piece("lime_pit", "middle",
        v({"k": "white_concrete", "c": "white_carpet", "w": "white_wool", "s": "smooth_stone_slab[type=bottom]"}, ["ssss", "skws", "swks", "ssss"]),
        v({"w": "white_wool", "c": "white_carpet"}, ["wc"]))
illagers.war_chest(f, "offertory")
f.room("charnel", "sacred", (6, 8), ["offertory", "wrapped_dead", "lime_pit", "censer"], needs=["offertory"], requires=[{"floor": {"max": -1}}, {"end_of_main_route": True}],
       inside={"guards": between(2), "theme": "slop_poi:chapel"})


def cross(high=3, cloth=True):
    m = Model().put(0, 0, 0, "cobblestone").box(0, 1, 0, 0, high, 0, "dark_oak_fence").put(-1, high - 1, 0, "dark_oak_fence[east=true,west=true]").put(1, high - 1, 0, "dark_oak_fence[east=true,west=true]")
    return m.put(0, high - 1, 0, "stripped_dark_oak_log[axis=y]").put(0, high - 1, 1, "black_wall_banner[facing=south]") if cloth else m


def campanile():
    """White, thin, taller than any tree here, under a cap of green copper. The bell has a cloth tied round it."""
    m = Model().box(-2, 0, -2, 2, 1, 2, "stone_bricks").box(-1, 2, -1, 1, 12, 1, "calcite")
    for y in (6, 11):
        m.box(-2, y, -2, 2, y, 2, "polished_andesite_slab[type=bottom]").box(-1, y, -1, 1, y, 1, "calcite")
    for y in (4, 8):
        m.put(0, y, 1, "iron_bars").put(0, y + 1, 1, "iron_bars")
    m.box(-1, 12, -1, 1, 14, 1, None)
    for x in (-1, 1):
        for z in (-1, 1):
            m.box(x, 12, z, x, 14, z, "stone_brick_wall")
    m.put(0, 14, 0, "bell[attachment=ceiling,facing=south]").put(0, 13, 0, "black_wool")
    for y, r in ((15, 2), (16, 1), (17, 1), (18, 0), (19, 0)):
        m.box(-r, y, -r, r, y, r, "oxidized_cut_copper" if y != 15 else "oxidized_cut_copper_slab[type=top]")
    return m.put(0, 20, 0, "lightning_rod[facing=up]")


def graves(seed, rows=3, along=5):
    """Mounds in rows, each with a cross of sticks. The newest have no cross, and the earth is still bare."""
    m = Model()
    for i in range(rows):
        for k in range(along):
            x, z, new = k * 3, i * 4, i == rows - 1 and k > 1
            m.put(x, 0, z, "coarse_dirt" if new else "podzol").put(x, 0, z + 1, "coarse_dirt" if new else "podzol")
            if not new and (k * 7 + i * 3 + seed) % 5:
                m.put(x, 1, z - 1, "dark_oak_fence").put(x, 0, z - 1, "cobblestone")
    return m


def dead_cart():
    m = yards.cart([(0, 1, "white_wool"), (1, 1, "quartz_pillar[axis=z]"), (2, 1, "white_wool"), (1, 2, "quartz_pillar[axis=z]")])
    return m.put(1, 3, 1, "white_carpet")


around = {
    "fence": {"out": 7, "column": ["minecraft:mossy_cobblestone_wall"], "post": ["minecraft:mossy_cobblestone_wall", "minecraft:cobblestone_wall"], "every": 5, "gaps": 0.2},
    "things": [
        f.thing("graves", graves(1), **{"from": "left", "out": between(2, 3), "along": between(-4, 2), "drape": True}),
        f.thing("graves_2", graves(3, 4, 3), **{"from": "right", "out": between(6, 8), "along": between(-4, 2), "drape": True}),
        f.thing("graves_3", graves(2, 3, 6), **{"from": "left", "out": between(10, 12), "along": between(-4, 2), "drape": True}),
        f.thing("campanile", campanile(), **{"from": "right", "out": between(2, 3), "along": between(-5, -3)}),
        f.thing("dead_cart", dead_cart(), **{"from": "front", "out": between(2, 3), "along": between(4, 7)}),
        f.thing("cross_left", cross(5), **{"from": "front", "out": between(8, 9), "along": between(-4, -3), "drape": True}),
        f.thing("cross_right", cross(4, False), **{"from": "front", "out": between(8, 9), "along": between(3, 4), "drape": True}),
        f.thing("yew", *[yards.tree(s, "dark_oak", 6, crown=3.4, thick=True) for s in (21, 22)], **{"from": "back", "out": between(3, 6), "along": between(-8, 8)}),
    ]}
f.style("white_chapel", {
    "wall": of("calcite"), "base": of("stone_bricks"), "trim": of("calcite"), "floor": of("smooth_stone"),
    "roof": of("oxidized_cut_copper"), "roof_stair": of("oxidized_cut_copper_stairs"), "roof_slab": of("oxidized_cut_copper_slab"), "support": of("polished_andesite"),
    "accent": of("polished_andesite"), "wall_stair": of("stone_brick_stairs"), "rail": of("stone_brick_wall"), "foundation": of("stone_bricks"),
    "path": of(("stone_bricks", 2), ("cobblestone", 1)), "window": of("light_gray_stained_glass_pane"), "chimney": of("stone_bricks"),
    "light": of("soul_lantern"), "wood": of("dark_oak_planks"), "stone": of("stone_bricks"), "cloth": of("black_wool")},
    doors={}, roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:lancet"}],
    outside={"walls": {"base": 2, "support": "slop_poi:pilaster", "spacing": 5, "cornice": "slop_poi:ledge"}, "sod": True,
             "roof": {"pitch": 2, "belfry": True}, "around": around})
sick = f.history("plague", ["zombie_villager", "zombie_villager", "zombie"], ["slop_poi:themes/chapel"], light=0.7)
f.house("white_chapel", ["porch", "nave", "vestry", "charnel"], ["slop_poi:shrine", "slop_poi:bedroom"], histories=[sick, ("slop_poi:abandoned", 1)], land="dry_land",
        wide=(15, 23), long=(19, 27), high=(18, 30), route=(3, 3), down=(1, 1), locks=(1, 1), count=(4, 5), rules=[{"rooms": [f.id("nave")], "requires": [{"main_route": True}]}],
        key=illagers.key("Chapel Key", "Hung around the healer's neck.", guard=2, chest=2))
