"""The Monastery of the Closed Mouth: a white tower, a cloister, and a church where every seat is turned to the door."""

import illagers
import yards
from illagers import BEAM, CANDLE, CANDLES, CASK, CHEST, CRATE, HOOK, POST, TOP
from poi_kit import Family, Model, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
ROOM = {"height": (5, 5)}
WIDE = ((7, 21), (7, 21))
MONK = {"guards": between(1, 2)}
f.room("garden", "passage", ((3, 200), (3, 200)), [], max_doors=16, inside={"guards": between(3, 4)}, **ROOM)
f.room("bell_top", "sacred", ((3, 200), (3, 200)), [], **ROOM)

# The gate asks nothing. A board says what is wanted, and a basin is there for whoever can't keep it.
f.piece("slates", "wall", v({"t": TOP, "k": "black_carpet", "w": "white_candle[candles=1,lit=false]", "o": POST, "B": BEAM, "h": HOOK, "d": CASK}, ["ottdo"], ["okw.o"], ["ohhho"], ["BBBBB"]), v({"t": TOP, "k": "black_carpet"}, ["t"], ["k"]),
        fill=[filled("barrel", "study", most=1)])
f.room("gate_room", "entrance", WIDE, ["slates", "slop_poi:waiting_bench", "lamp"], max_doors=5, **ROOM)
f.room("gate_cell", "living", WIDE, ["slop_poi:bunk_row", "slop_poi:writing_desk", "lamp"], inside=MONK, **ROOM)

# The church. One doesn't turn one's back on a door that he may come through again.
f.piece("altar_shut", "wall",
        v({"c": "calcite", "q": "smooth_quartz", "s": "smooth_quartz_slab[type=bottom]", "a": CANDLES, "b": "waxed_copper_block", "g": "white_stained_glass", "t": "smooth_quartz_stairs[facing=north]", "w": "white_wool"},
          ["cqqqqqc", "sqqqqqs", ".ttttt."], ["c.....c", ".a...a.", "......."], ["c..b..c", "......."], ["cg.b.gc", "......."], ["cg.b.gc", "......."], ["ccbbbcc", "......."]),
        v({"q": "smooth_quartz", "a": CANDLES}, ["qqq"], ["a.a"]))
f.piece("turned_seats", "middle",
        v({"n": "spruce_stairs[facing=north,half=bottom]", "p": "white_carpet"}, ["nnn.nnn", ".......", "nnn.nnn", ".......", "nnn.nnn"]),
        v({"n": "spruce_stairs[facing=north,half=bottom]"}, ["nnn", "...", "nnn"]), count=(1, 3), keep=True)
f.piece("tall_window", "wall", v({"c": "quartz_pillar[axis=y]", "a": CANDLE, "s": "smooth_quartz"}, ["s"], ["c"], ["c"], ["c"], ["c"], ["s"]), count=(2, 6))
f.piece("censer", "ceiling", v({"c": "chain[axis=y]", "l": "lantern[hanging=true]"}, ["l"], ["c"], ["c"], ["c"]), light=True, count=(1, 3))
f.room("church", "sacred", ((11, 17), (19, 27)), ["altar_shut", "turned_seats", "tall_window", "censer"], height=(9, 11), needs=["turned_seats"], max_doors=6, inside={"guards": between(2), "theme": "slop_poi:chapel"})
f.room("narthex", "passage", ((7, 21), (5, 9)), ["slop_poi:candle_stand", "slop_poi:waiting_bench", "lamp"], max_doors=5, **ROOM)

# A room over the door, with one chair at the window. Somebody has always sat in it.
f.piece("watchers_chair", "wall", v({"c": chair("south"), "t": TOP, "l": "lantern", "s": "bookshelf", "k": CANDLES}, ["stcts"], ["kl..k"]), v({"c": chair("south")}, ["c"]), keep=True)
f.room("watching_room", "living", ((7, 21), (3, 9)), ["watchers_chair", "slop_poi:prayer_mats", "slop_poi:candle_stand", "lamp"], requires=[{"floor": {"min": 1}}], inside={"theme": "slop_poi:study"}, **ROOM)

# The tower: a rope nobody pulls.
f.piece("bell_rope", "middle", v({"c": "chain[axis=y]", "r": "brown_carpet"}, ["rrr", "r.r", "rrr"], ["...", ".c.", "..."], ["...", ".c.", "..."], ["...", ".c.", "..."], ["...", ".c.", "..."]), v({"c": "chain[axis=y]"}, ["."], ["c"], ["c"], ["c"], ["c"]))
f.room("tower_base", "passage", WIDE, ["bell_rope", "slop_poi:candle_stand", "lamp"], max_doors=4, **ROOM)
f.room("ringers_room", "service", WIDE, ["bell_rope", "slop_poi:drying_herbs", "slop_poi:crates", "lamp"], inside={"theme": "slop_poi:storeroom"}, max_doors=4, **ROOM)

# The range: eat, write, sleep, and grow what one needs.
f.piece("writing_row", "wall", v({"e": "lectern[facing=south]", "c": chair("north"), "s": "bookshelf", "a": CANDLE, "t": TOP}, ["esese", "c...c"], [".s.s.", "....."], [".a.a.", "....."]), v({"e": "lectern[facing=south]", "c": chair("north")}, ["e", "c"]), count=(1, 3))
f.piece("book_wall", "wall", v({"s": "bookshelf", "x": CHEST, "B": BEAM}, ["ssxss"], ["ss.ss"], ["sssss"], ["BBBBB"]), v({"s": "bookshelf", "x": CHEST}, ["sx"]))
f.room("scriptorium", "service", WIDE, ["writing_row", "book_wall", "slop_poi:candle_stand", "lamp"], inside={**MONK, "theme": "slop_poi:study"}, **ROOM)
f.piece("one_sided_table", "middle", v({"t": TOP, "n": chair("north"), "b": "stone_button[face=floor,facing=north]", "c": CANDLE}, ["ttttt", "nnnnn"], ["bcbcb", "....."]), v({"t": TOP, "n": chair("north")}, ["tt", "nn"]), count=(1, 2))
f.room("refectory", "living", WIDE, ["one_sided_table", "slop_poi:larder_shelf", "lamp"], inside={**MONK, "theme": "slop_poi:kitchen"}, **ROOM)
f.room("dormitory", "living", WIDE, ["slop_poi:bunk_row", "slop_poi:wardrobe", "slop_poi:candle_stand", "lamp"], inside={**MONK, "theme": "slop_poi:storeroom"}, count={"max": 3}, **ROOM)
f.piece("simples_bench", "wall", v({"t": TOP, "b": "brewing_stand[has_bottle_0=true]", "p": "potted_fern", "u": "flower_pot", "h": "hanging_roots", "B": BEAM, "d": CASK, "k": "water_cauldron[level=3]"}, ["tdtk"], ["bpu."], ["h.hh"], ["BBBB"]), v({"t": TOP, "b": "brewing_stand[has_bottle_0=true]"}, ["t"], ["b"]),
        fill=[filled("barrel", "study", most=1)])
f.room("herb_room", "service", WIDE, ["simples_bench", "slop_poi:drying_herbs", "slop_poi:sacks", "lamp"], inside={**MONK, "theme": "slop_poi:study"}, **ROOM)
f.room("cloister_stair", "passage", WIDE, ["slop_poi:waiting_bench", "slop_poi:candle_stand", "lamp"], max_doors=6, **ROOM)

AT_START = [{"rooms_from_entrance": {"max": 0}}]
first = lambda room: [{"rooms": [f.id(room)], "requires": AT_START}]  # noqa: E731
f.wing("gate", ["gate_room", "gate_cell"], route=(2, 2), rules=first("gate_room"))
f.wing("tower", ["tower_base", ("ringers_room", 3)], route=(4, 4), rules=first("tower_base"))
f.wing("church_hall", ["narthex", "church", "watching_room"], route=(2, 2), branches=(1, 1),
       rules=[*first("narthex"), {"rooms": [f.id("church")], "requires": [{"main_route": True}]}])
f.wing("range", ["cloister_stair", "refectory", "scriptorium", "dormitory", "herb_room"], ["dormitory"], route=(3, 4), branches=(1, 3), doors=5, rules=first("cloister_stair"))


def part(purpose, wide, long, place, up=0, down=0, **more):
    return {"purpose": f.id(purpose), "size": {"width": between(*wide), "length": between(*long)}, "floors": {"up": between(up), "down": between(down)}, "place": place, **more}


f.style("white_order", {
    "wall": of("calcite"), "base": of("stone_bricks"), "trim": of("smooth_quartz"), "floor": of("spruce_planks"),
    "roof": of("waxed_weathered_cut_copper"), "roof_stair": of("waxed_weathered_cut_copper_stairs"), "roof_slab": of("waxed_weathered_cut_copper_slab"), "support": of("stone_bricks"), "accent": of("chiseled_quartz_block"),
    "wall_stair": of("stone_brick_stairs"), "rail": of("stone_brick_wall"), "foundation": of("stone_bricks"), "path": of(("stone_bricks", 1), ("cobblestone", 1)), "window": of("light_blue_stained_glass_pane"),
    "chimney": of("stone_bricks"), "light": of("lantern"), "wood": of("spruce_planks"), "stone": of("stone_bricks"), "cloth": of("white_wool"), "rampart": of("stone_bricks"), "battlement": of("stone_bricks")},
    roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:lancet"}],
    outside={"walls": {"base": 2, "support": "slop_poi:pilaster", "spacing": 4, "cornice": "slop_poi:ledge"}, "roof": {"pitch": 2, "belfry": False, "tower": [{"id": "slop_poi:cone"}]}})
silent = f.history("closed_mouth", ["villager"], ["slop_poi:themes/chapel"])
f.landmark("white_order", {
    "gate": part("gate", (9, 11), (9, 11), {"at": "wall", "side": "front"}, up=1, look="gate"),
    "church": part("church_hall", (15, 19), (29, 33), {"at": "yard", "across": 0.0, "deep": 1.0}, up=1),
    "tower": part("tower", (9, 9), (9, 9), {"at": "beside", "of": "church", "side": "right", "deep": 0.15}, up=3, look="tower"),
    "range": part("range", (17, 19), (19, 23), {"at": "yard", "across": 1.0, "deep": 0.9}, up=1)},
    yard={"room": f.id("garden"), "margin": 4}, wall={"storey": 1, "thick": 1}, entrance="gate", goal="church", land="high_land", wide=(67, 75), long=(63, 71), high=(34, 50), max_mobs=14, histories=[silent])
