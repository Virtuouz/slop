"""The Mine That Sings: a headframe, a heap of spoil, and a gallery where the diggers aren't free to stop."""

import illagers
import yards
from illagers import BEAM, CANDLE, CAPTIVE, CASK, CHEST, CRATE, GUARD, HATCH, POST, TOP
from poi_kit import Family, Model, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
PROP = "stripped_spruce_log[axis=y]"
CAP = "stripped_spruce_log[axis=x]"
# The wall they dig. Picks stand where somebody let go, and it is never dark here.
f.piece("singing_face", "wall",
        v({"a": "amethyst_block", "b": "budding_amethyst", "c": "amethyst_cluster[facing=south]", "l": "large_amethyst_bud[facing=up]", "s": "calcite", "t": "lightning_rod[facing=up]", "d": "cobbled_deepslate"},
          ["saabaas", "c.l.dt."], ["saaaabs", "..c...."], [".sabas.", "...c..."], ["..saa..", "......."]),
        v({"a": "amethyst_block", "c": "amethyst_cluster[facing=south]", "s": "calcite"}, ["saas", ".c.."], ["saas", "...."]), keep=True)
f.piece("tally", "wall",
        v({"q": "white_wall_banner[facing=south]", "b": CASK, "t": TOP, "c": CANDLE, "o": PROP, "B": CAP}, ["ob.to"], ["o..co"], ["oq.qo"], ["BBBBB"]), v({"b": CASK}, ["b"]), fill=[filled("barrel", "workshop", most=1)])
f.piece("rails", "floor",
        v({"r": "rail[shape=north_south]", "c": "cobbled_deepslate", "d": CRATE}, ["r.", "rc", "r.", "r."]), v({"r": "rail[shape=north_south]"}, ["r", "r"]), count=(1, 2))
f.piece("props", "wall", v({"o": PROP, "B": CAP, "c": "cobbled_deepslate"}, ["o...o"], ["o...o"], ["BBBBB"]), v({"o": PROP}, ["o"], ["o"]), count=(1, 2))
f.room("the_face", "ceremonial", ((8, 10), (9, 12)), ["singing_face", "tally", "rails", "props", "lamp"], height=(6, 7), needs=["singing_face"], lifts=["not_at_entrance"], max_doors=4,
       requires=[{"floor": {"max": -1}}], inside={"guards": between(2, 3), "theme": "slop_poi:workshop"})
# Four hooks for lamps by the cage, and one lamp.
f.piece("windlass", "middle",
        v({"o": PROP, "x": "stripped_spruce_log[axis=x]", "c": "chain[axis=y]", "s": "spruce_trapdoor[facing=south,half=bottom,open=false]", "b": "barrel[facing=up]"},
          ["o.o", "...", "o.o"], ["o.o", "...", "o.o"], ["oxo", ".c.", "oxo"]), v({"b": "barrel[facing=up]"}, ["b"]))
f.piece("lamp_hooks", "wall", v({"h": "tripwire_hook[facing=south,attached=false]", "o": PROP, "B": CAP, "t": TOP, "c": CRATE, "G": GUARD}, ["octto", "..G.."], ["ohhho", "....."], ["BBBBB", "....."]), v({"c": CRATE}, ["c"]))
f.room("shaft_house", "entrance", ((6, 8), (7, 9)), ["windlass", "lamp_hooks", "slop_poi:crates", "lamp"], height=(5, 6), inside={"guards": between(1)})
f.room("gallery", "passage", ((4, 5), (9, 12)), ["rails", "props", "slop_poi:crates", "lamp"], requires=[{"floor": {"max": -1}}], max_doors=4, count={"max": 3}, inside={"guards": between(1), "theme": "slop_poi:workshop"})
f.piece("digger_pen", "wall",
        v({"x": "iron_bars", "G": CAPTIVE, "H": HATCH, "s": "cobbled_deepslate_slab[type=top]", "b": "brown_carpet", "k": "cauldron"}, ["xxxxx", "xbGkx", "xxHxx"], ["xxxxx", "x...x", "xxxxx"], ["sssss", "sssss", "sssss"]),
        v({"x": "iron_bars", "G": CAPTIVE, "H": HATCH, "s": "cobbled_deepslate_slab[type=top]"}, ["xxx", "xGx", "xHx"], ["xxx", "x.x", "xxx"], ["sss", "sss", "sss"]), count=(1, 2), keep=True)
f.room("pens", "prison", ((6, 8), (7, 10)), ["digger_pen", "slop_poi:buckets", "lamp"], needs=["digger_pen"], requires=[{"floor": {"max": -1}}], inside={"guards": between(1, 2), "theme": "slop_poi:prison", "captives": illagers.CAPTIVES})
# Powder, kept dry and a long way from the lamps.
illagers.war_chest(f, "pay_chest")
f.piece("powder", "corner", v({"t": "barrel[facing=up]", "T": "tnt", "r": "red_wall_banner[facing=south]", "s": "sand"}, ["TtT", "T..", "t.."], ["t..", "...", "..."]), v({"t": "barrel[facing=up]"}, ["t"]), count=(1, 2))
f.room("powder_store", "storage", (5, 7), ["pay_chest", "powder", "slop_poi:crates"], needs=["pay_chest"], requires=[{"floor": {"max": -1}}], prefers=[{"behind_lock": True, "weight": 8}],
       inside={"guards": between(1), "theme": "slop_poi:workshop"})


def headframe():
    """Two legs, two struts, a wheel as wide as a door is high, and the rope going down."""
    m = Model()
    for x in (0, 4):
        m.box(x, 0, 0, x, 11, 0, PROP)
        for i in range(10):
            m.put(x, i, 10 - i if i else 10, "spruce_log[axis=y]").put(x, i, 9 - i, "spruce_log[axis=y]" if i < 9 else PROP)
    for y in (3, 7, 11):
        m.box(1, y, 0, 3, y, 0, CAP)
    # The wheel, edge to the front, and a roof over it.
    for a, b in ((0, 2), (1, 1), (2, 0), (1, -1), (0, -2), (-1, -1), (-2, 0), (-1, 1), (0, 0)):
        m.put(2, 13 + b, a, "dark_oak_trapdoor[facing=east,half=bottom,open=true]" if (a, b) == (0, 0) else "dark_oak_log[axis=x]")
    m.box(1, 12, 0, 1, 13, 0, PROP).box(3, 12, 0, 3, 13, 0, PROP)
    m.box(2, 1, 2, 2, 12, 2, "chain[axis=y]").put(2, 0, 2, "cauldron")
    return m.box(1, 0, 3, 3, 0, 3, "spruce_slab[type=bottom]").put(0, 12, 0, "lantern").put(4, 12, 0, "lantern")


def spoil(seed):
    m = Model()
    for x in range(-5, 6):
        for z in range(-4, 5):
            high = 5 - (abs(x) * 9 + abs(z) * 10) // 9 + (x * 3 + z * 5 + seed) % 2
            for y in range(high):
                m.put(x, y, z, "cobbled_deepslate" if (x + 2 * y + z) % 5 else "calcite" if (x + y) % 2 else "tuff")
    return m.put(0, 5, 0, "amethyst_cluster[facing=up]")


around = {
    "road": {"out": 9, "width": 3, "length": 24, "worn": 0.15, "blocks": [{"id": f"minecraft:{b}", "weight": w} for b, w in yards.ROAD]},
    "things": [
        f.thing("headframe", headframe(), **{"from": "left", "out": between(2), "along": between(-3, 3)}),
        f.thing("spoil", spoil(1), **{"from": "right", "out": between(3, 5), "along": between(-3, 3)}),
        f.thing("spoil_2", spoil(4), **{"from": "back", "out": between(4, 7), "along": between(-7, 7)}),
        f.thing("props_pile", yards.wood_pile(6, "spruce"), **{"from": "front", "out": between(3), "along": between(7, 9)}),
        f.thing("ore_cart", yards.cart([(0, 1, "cobbled_deepslate"), (1, 1, "calcite"), (2, 1, "amethyst_block")]), **{"from": "front", "out": between(3, 4), "along": between(-9, -7)}),
        f.thing("cage", yards.cage(), **{"from": "back", "out": between(2), "along": between(-5, 5)}),
        f.thing("cook_fire", yards.cook_fire(), **{"from": "right", "out": between(13, 16), "along": between(-5, 5)}),
    ]}
f.style("mine_timber", {
    "wall": of("cobbled_deepslate"), "base": of("deepslate_bricks"), "trim": of("stripped_spruce_log"), "floor": of("packed_mud"),
    "roof": of("spruce_planks"), "roof_stair": of("spruce_stairs"), "roof_slab": of("spruce_slab"), "support": of("stripped_spruce_log"), "accent": of("stripped_spruce_log"),
    "wall_stair": of("cobbled_deepslate_stairs"), "rail": of("cobbled_deepslate_wall"), "foundation": of("cobbled_deepslate"), "path": of(("coarse_dirt", 2), ("cobbled_deepslate", 1)),
    "window": of("iron_bars"), "chimney": of("cobbled_deepslate"), "light": of("lantern"), "wood": of("spruce_planks"), "stone": of("cobbled_deepslate"), "cloth": of("gray_wool")},
    doors={}, roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:grate"}],
    outside={"walls": {"base": 2, "support": "slop_poi:timber", "spacing": 4, "cornice": "slop_poi:none"}, "sod": True, "roof": {"belfry": False}, "around": around})
f.house("mine_timber", ["shaft_house", "gallery", "the_face", "pens", "powder_store"], ["gallery"], land="high_land", wide=(23, 31), high=(18, 34), route=(4, 5), branches=(1, 3), down=(1, 3),
        locks=(1, 1), count=(5, 7), max_mobs=12, max_slope=12, rules=[{"rooms": [f.id("the_face")], "requires": [{"end_of_main_route": True}]}],
        key=illagers.key("Overseer's Key", "He hums it, too.", guard=3, captive=2, chest=1))
