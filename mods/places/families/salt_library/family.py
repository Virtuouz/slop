"""The Salt Library: a stair down into white rock, and shelves around a well of air two floors high."""

import illagers
from illagers import CANDLE, CASK, CHEST, TOP
from poi_kit import Family, Model, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
S = {"s": "bookshelf", "q": "smooth_quartz", "c": "calcite", "l": "sea_lantern", "k": "chiseled_bookshelf[facing=south,slot_0_occupied=true,slot_3_occupied=true]", "t": TOP, "w": "cobweb"}
f.piece("high_shelves", "wall", v(S, ["qssssq"], ["qskssq"], ["qssssq"], ["qskssq"], ["qssssq"], ["qqqqqq"]), v(S, ["qsskq"], ["qsssq"], ["qskwq"], ["qqqqq"]), v(S, ["ss"], ["sk"]), count=(3, 5))
# The chair in the middle has worn a hollow: the floor there is one step lower for whoever looks closely. The reader still sits.
f.piece("reading_desk", "middle",
        v({"e": "lectern[facing=north]", "a": chair("south"), "G": "guard south minecraft:skeleton", "r": "white_carpet", "x": CHEST, "c": CANDLE, "q": "smooth_quartz"}, ["q.G.q", ".....", "..e.."], ["c...c", ".....", "....."]),
        v({"e": "lectern[facing=north]"}, ["e"]), keep=True)
f.piece("globe_lamps", "ceiling", v({"c": "chain[axis=y]", "l": "sea_lantern"}, ["l"], ["c"], ["c"], ["c"]), v({"c": "chain[axis=y]", "l": "sea_lantern"}, ["l"], ["c"]), light=True, count=(1, 3))
f.room("reading_well", "ceremonial", ((11, 13), (13, 17)), ["reading_desk", "high_shelves", "globe_lamps"], height=(8, 9), needs=["reading_desk", "high_shelves"], max_doors=5, lifts=["not_at_entrance"],
       inside={"guards": between(3, 4), "theme": "slop_poi:study"})
f.piece("rules", "wall", v({**S, "e": "lectern[facing=south]", "b": "bell[attachment=floor,facing=south]"}, ["qeq"], ["q.q"], ["qqq"]), v({"e": "lectern[facing=south]"}, ["e"]))
f.room("stair_foot", "entrance", (6, 8), ["rules", "slop_poi:waiting_bench", "globe_lamps", "lamp"])
f.piece("rows", "floor", v(S, ["ssks"], ["skss"], ["ssss"]), v(S, ["ss"], ["ks"]), count=(2, 4))
f.room("stacks", "storage", ((6, 8), (8, 11)), ["rows", "high_shelves", "lamp"], max_doors=4, count={"max": 3}, inside={"guards": between(1, 2), "theme": "slop_poi:study"})
f.piece("binding_bench", "wall", v({"t": TOP, "m": "loom[facing=south]", "d": CASK, "p": "white_carpet", "c": CANDLE, "r": "red_carpet"}, ["tmtd"], ["p.c."]), v({"t": TOP}, ["tt"]), fill=[filled("barrel", "study", most=1)])
f.room("bindery", "service", (5, 7), ["binding_bench", "slop_poi:buckets", "lamp"], inside={"guards": between(1), "theme": "slop_poi:workshop"})
f.piece("salt_cells", "wall", v({"h": "white_bed[facing=north,part=head,occupied=false]", "f": "white_bed[facing=north,part=foot,occupied=false]", "q": "calcite", "x": CHEST, "c": CANDLE}, ["hqhx", "fqf."], ["cq..", ".q.."]), v({"x": CHEST}, ["x"]))
f.room("librarians_cells", "living", (5, 7), ["salt_cells", "lamp"], inside={"guards": between(1, 2), "theme": "slop_poi:storeroom"})
illagers.war_chest(f, "sealed_case")
f.piece("chained_books", "wall", v({"s": "bookshelf", "c": "chain[axis=y]", "q": "smooth_quartz", "y": "crying_obsidian"}, ["qsysq"], ["cs.sc"], ["cs.sc"], ["qqqqq"]), v({"s": "bookshelf", "y": "crying_obsidian"}, ["sy"]))
f.room("forbidden_shelf", "treasure", (6, 8), ["sealed_case", "chained_books", "slop_poi:candle_stand", "lamp"], needs=["sealed_case"], requires=[{"end_of_main_route": True}], inside={"guards": between(2, 3), "theme": "slop_poi:study"})


def porch():
    """Four pillars and a low dome of salt over the stair. Whoever wants in rings, and has to wait."""
    m = Model()
    for x in (0, 8):
        for z in (0, 8):
            m.box(x, 0, z, x, 5, z, "quartz_pillar").put(x, 0, z, "chiseled_quartz_block").put(x, 6, z, "smooth_quartz")
            for dx, dz in ((1 if x == 0 else -1, 0), (0, 1 if z == 0 else -1)):
                m.put(x + dx, 5, z + dz, "quartz_stairs[half=top,facing=%s]" % ("west" if dx > 0 else "east" if dx < 0 else "north" if dz > 0 else "south"))
    for y, r in ((6, 4), (7, 3), (8, 2), (9, 1)):
        for x in range(-r, r + 1):
            for z in range(-r, r + 1):
                if max(abs(x), abs(z)) == r and (y > 6 or abs(x) != abs(z)):
                    m.put(4 + x, y, 4 + z, "calcite" if y % 2 else "smooth_quartz")
    m.put(4, 9, 4, "smooth_quartz").box(4, 10, 4, 4, 11, 4, "quartz_pillar").put(4, 12, 4, "end_rod[facing=up]").put(4, 8, 4, "bell[attachment=ceiling,facing=south]")
    # Low walls on three sides, with shelves that the wind has emptied.
    for i in range(1, 8):
        m.put(0, 0, i, "calcite").put(8, 0, i, "calcite").put(i, 0, 0, "calcite")
    for i in (2, 3, 5, 6):
        m.put(i, 1, 0, "chiseled_bookshelf[facing=south]" if i != 5 else "chiseled_bookshelf[facing=south,slot_2_occupied=true]")
    return m.put(8, 1, 7, "lantern").put(0, 1, 7, "lantern")


around = {"things": [
    f.thing("porch", porch(), **{"from": "over", "out": between(0), "along": between(0)}),
    f.thing("salt_heap", Model().box(0, 0, 0, 2, 0, 2, "calcite").box(0, 1, 0, 1, 1, 1, "calcite").put(1, 2, 1, "diorite"), **{"from": "left", "out": between(4, 7), "along": between(-4, 4)}),
    f.thing("book_sledge", Model().box(0, 0, 0, 3, 0, 1, "spruce_slab[type=bottom]").put(4, 0, 0, "spruce_trapdoor[facing=east,half=bottom,open=true]").put(4, 0, 1, "spruce_trapdoor[facing=east,half=bottom,open=true]").put(1, 1, 0, "bookshelf").put(2, 1, 1, "bookshelf"),
            **{"from": "front", "out": between(3, 5), "along": between(4, 7)}),
]}
f.style("white_salt", {
    "wall": of("calcite"), "base": of("smooth_quartz"), "trim": of("quartz_pillar"), "floor": of("smooth_quartz"),
    "roof": of("calcite"), "roof_stair": of("quartz_stairs"), "roof_slab": of("quartz_slab"), "support": of("quartz_pillar"), "accent": of("chiseled_quartz_block"),
    "wall_stair": of("quartz_stairs"), "rail": of("diorite_wall"), "foundation": of("calcite"), "path": of("diorite"), "window": of("white_stained_glass_pane"), "chimney": of("calcite"),
    "light": of("lantern"), "wood": of("dark_oak_planks"), "stone": of("calcite"), "cloth": of("light_blue_wool")},
    doors={}, roof_shapes=[{"id": "slop_poi:parapet"}], window_shapes=[{"id": "slop_poi:none"}], outside={"roof": {"belfry": False}, "around": around})
kept = f.history("kept_in_salt", ["stray", "skeleton"], ["slop_poi:themes/study"], light=0.8)
f.house("white_salt", ["stair_foot", "reading_well", "stacks", "stacks", "bindery", "librarians_cells", "forbidden_shelf"], ["slop_poi:storeroom", "stacks"], histories=[kept], land="waste_land",
        wide=(33, 43), high=(19, 20), route=(4, 5), branches=(2, 4), loops=(0, 1), hubs=(1, 2), down=(0, 1), locks=(1, 1), count=(7, 10), max_mobs=16, depth=(8, 16), storey=6,
        key=illagers.key("Salt-eaten Key", "Return within fourteen days.", guard=2, chest=2), rules=[{"rooms": [f.id("reading_well")], "requires": [{"main_route": True}]}])
