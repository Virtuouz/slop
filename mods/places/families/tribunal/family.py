"""The Scales: a court where nobody was ever found innocent, and before it a pair of scales with a cage in the lower pan."""

import illagers
import yards
from illagers import BEAM, CANDLE, CANDLES, CAPTIVE, CASK, CHEST, GUARD, HATCH, POST, TOP
from poi_kit import Family, Model, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
BARS = "iron_bars[east=true,west=true]"
# The judge sits two steps above everybody, a book and the small scales before him, two doors' width of wood between him and the accused.
f.piece("high_bench", "wall",
        v({"s": "stone_bricks", "p": "oak_planks", "S": "stone_brick_stairs[facing=north]", "c": chair("south"), "l": "lectern[facing=north]", "t": TOP, "o": POST,
           "w": "red_wool", "W": "red_wall_banner[facing=south]", "b": "bell[attachment=floor,facing=south]", "G": "guard south minecraft:evoker", "a": CANDLES, "f": "white_carpet"},
          ["ssssssS", "ssssss.", "ppppppo"], [".....t.", "......."[:7], "ppppppo"], ["..G....", ".......", "ab..f.a"], ["..W.W..", ".......", "......."], [".......", ".......", "......."]),
        v({"p": "oak_planks", "o": POST, "a": CANDLES, "b": "bell[attachment=floor,facing=south]", "G": "guard south minecraft:evoker", "c": chair("south")},
          [".G.c", "pppp"], ["....", "ab.a"]))
# The dock stands in the middle of the room, so that everybody can look at whoever is in it.
f.piece("dock", "middle",
        v({"i": "iron_bars", "s": "stone_brick_slab[type=bottom]", "G": CAPTIVE, "H": HATCH, "p": "stone_bricks", "t": "stone_brick_slab[type=top]"},
          ["pip", "iGi", "pip"], ["pip", "i.i", "pHp"], ["ttt", "ttt", "ttt"]), keep=True)
f.piece("benches", "floor",
        v({"n": "oak_stairs[facing=south,half=bottom]"}, ["nnnn", "....", "nnnn"]),
        v({"n": "oak_stairs[facing=south,half=bottom]"}, ["nnn"]), count=(1, 2))
f.room("court", "ceremonial", ((9, 11), (11, 13)), ["high_bench", "dock", "benches", "lamp"], height=(5, 6), needs=["dock", "high_bench"], max_doors=4, lifts=["not_at_entrance"],
       inside={"guards": between(2, 3), "theme": "slop_poi:study", "captives": illagers.CAPTIVES})
# Everybody waits in the same hall: a bench, a list with names, and the hats of those who went in before.
f.piece("docket", "wall",
        v({"o": POST, "B": BEAM, "s": "oak_wall_sign[facing=south]", "t": TOP, "c": CANDLE, "x": CASK, "G": GUARD},
          ["..G.x", "ottto"], ["....x", "o...o"], [".....", "oBBBo"]),
        v({"s": CASK}, ["s"]), fill=[filled("barrel", "toll", most=1)])
f.room("waiting_hall", "entrance", ((7, 9), (5, 7)), ["docket", "slop_poi:waiting_bench", "slop_poi:banner", "lamp"], inside={"guards": between(1)})
# Verdicts from floor to ceiling. All shelves are full but the one for acquittals.
f.piece("verdicts", "wall",
        v({"s": "bookshelf", "o": POST, "B": BEAM, "w": "cobweb"}, ["sossoss"], ["sossoss"], ["so.wo.s"], ["BBBBBBB"]),
        v({"s": "bookshelf"}, ["ss"], ["ss"]), count=(1, 2))
f.piece("scribe", "middle",
        v({"t": TOP, "c": chair("north"), "l": "lantern", "p": "white_carpet", "k": "lectern[facing=south]"}, ["tt", "c."], ["lp", ".."]),
        v({"k": "lectern[facing=south]"}, ["k"]))
illagers.war_chest(f, "sealed_shelf")
f.room("record_room", "storage", (5, 7), ["sealed_shelf", "verdicts", "scribe", "lamp"], needs=["sealed_shelf"], prefers=[{"behind_lock": True, "weight": 8}],
       inside={"guards": between(1), "theme": "slop_poi:study"})
illagers.cell_block(f, size=(7, 9), requires=[{"end_of_main_route": True}])
illagers.guardroom(f, name="bailiffs", size=(5, 7))


def scales():
    """Eleven blocks across. The left pan hangs low with a cage on it, the right one high and empty."""
    m = Model().box(4, 0, 1, 8, 0, 5, "polished_blackstone").box(5, 1, 2, 7, 1, 4, "polished_blackstone_bricks")
    m.box(6, 2, 3, 6, 11, 3, "polished_blackstone_bricks").put(6, 12, 3, "gilded_blackstone").put(6, 13, 3, "lightning_rod[facing=up]")
    for x in (5, 7):
        m.put(x, 2, 3, "polished_blackstone_brick_wall")
    for x in range(0, 13):
        y = 11 if 4 < x < 8 else 10 if x < 3 else 11 if x < 5 else 12
        m.put(x, y if x != 6 else 11, 3, "polished_blackstone" if x != 6 else "gilded_blackstone")
    for x, top, low in ((1, 9, 4), (11, 11, 8)):
        for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            pass
        m.box(x, low + 3 if x == 1 else low + 1, 3, x, top, 3, "chain[axis=y]")
        m.box(x - 1, low - 1, 2, x + 1, low - 1, 4, "polished_blackstone_slab[type=top]")
        for a, b in ((-1, -1), (1, -1), (-1, 1), (1, 1)):
            m.box(x + a, low, 3 + b, x + a, low + (1 if x == 1 else 0), 3 + b, "iron_bars" if x == 1 else "chain[axis=y]")
    for a, b in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        m.box(1 + a, 4, 3 + b, 1 + a, 5, 3 + b, "iron_bars")
    m.box(0, 6, 2, 2, 6, 4, "polished_blackstone_slab[type=bottom]").put(1, 4, 3, "skeleton_skull[rotation=0]")
    return m.put(11, 8, 3, "white_carpet")


around = {
    "road": {"out": 14, "width": 3, "length": 26, "worn": 0.1, "blocks": [{"id": "minecraft:stone_bricks", "weight": 2}, {"id": "minecraft:cracked_stone_bricks", "weight": 1}]},
    "things": [
        f.thing("scales", scales(), **{"from": "front", "out": between(3, 4), "along": between(-10, -8)}),
        f.thing("pillory", Model().box(0, 0, 0, 4, 0, 2, "blackstone_slab[type=bottom]").box(0, 1, 1, 0, 2, 1, "dark_oak_log[axis=y]").box(4, 1, 1, 4, 2, 1, "dark_oak_log[axis=y]")
                .box(1, 2, 1, 3, 2, 1, "dark_oak_trapdoor[facing=south,half=top,open=true]").put(2, 1, 2, "melon"), **{"from": "front", "out": between(4, 5), "along": between(8, 10)}),
        f.thing("lamp_left", yards.lamp_post(5), **{"from": "road", "out": between(-3), "along": between(-4), "drape": True}),
        f.thing("lamp_right", yards.lamp_post(5), **{"from": "road", "out": between(-3), "along": between(4), "drape": True}),
        f.thing("cage", yards.cage(), **{"from": "right", "out": between(2, 4), "along": between(-4, 4)}),
        f.thing("hedge", Model().box(0, 0, 0, 0, 1, 6, "dark_oak_leaves[persistent=true]"), **{"from": "left", "out": between(3), "along": between(-3, 3), "drape": True}),
        f.thing("dead_tree", *[yards.dead_tree(s, 9) for s in (8, 9)], **{"from": "back", "out": between(5, 9), "along": between(-9, 9)}),
    ]}
f.style("law_stone", {
    "wall": of("polished_andesite"), "base": of("polished_blackstone_bricks"), "trim": of("polished_blackstone"), "floor": of("polished_andesite"),
    "roof": of("blackstone"), "roof_stair": of("polished_blackstone_brick_stairs"), "roof_slab": of("polished_blackstone_brick_slab"), "support": of("polished_blackstone_bricks"),
    "accent": of("chiseled_polished_blackstone"), "wall_stair": of("polished_blackstone_brick_stairs"), "rail": of("polished_blackstone_brick_wall"),
    "foundation": of("polished_blackstone_bricks"), "path": of(("stone_bricks", 2), ("cracked_stone_bricks", 1)), "window": of("iron_bars"), "chimney": of("polished_blackstone_bricks"),
    "light": of("lantern"), "wood": of("dark_oak_planks"), "stone": of("polished_blackstone_bricks"), "cloth": of("red_wool")},
    doors={"paintings": ["minecraft:wanderer", "minecraft:prairie_ride"]}, roof_shapes=[{"id": "slop_poi:parapet"}], window_shapes=[{"id": "slop_poi:lancet"}],
    outside={"walls": {"base": 2, "support": "slop_poi:pilaster", "spacing": 3, "cornice": "slop_poi:corbels"}, "sod": True,
             "roof": {"belfry": False, "turrets": False}, "around": around})
f.house("law_stone", ["waiting_hall", "court", "record_room", "bailiffs", "cell_block"], ["slop_poi:storeroom", "slop_poi:bedroom"], land="dry_land",
        wide=(23, 31), high=(12, 26), route=(3, 4), branches=(1, 2), down=(0, 1), locks=(1, 1), secrets=(0, 1), count=(5, 6), max_mobs=12,
        rules=[{"rooms": [f.id("court")], "requires": [{"main_route": True}]}], key=illagers.key("Bailiff's Key", "Evidence, item nine.", guard=3, captive=2, frame=1))
