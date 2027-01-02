"""The Captain's Hold: four towers, a wall one can walk, a hall with a red roof, and under it the iron giant of the last village that fought back."""

import illagers
import yards
from illagers import BEAM, CANDLE, CANDLES, CASK, CHEST, CRATE, GUARD, HATCH, KEY, POST, TOP
from poi_kit import Family, Model, bed, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
ROOM = {"height": (5, 5)}
WIDE = ((7, 21), (7, 21))
# The open places: the yard, the walk along the wall, the tops of the towers. They get no furniture.
f.room("yard", "passage", ((3, 200), (3, 200)), [], max_doors=16, **ROOM)
f.room("wall_walk", "defense", ((3, 200), (3, 200)), [], max_doors=8, inside={"guards": between(3, 4), "mobs": [{"id": "minecraft:pillager"}]}, **ROOM)
f.room("tower_top", "defense", ((3, 200), (3, 200)), [], inside={"guards": between(1), "mobs": [{"id": "minecraft:pillager"}]}, **ROOM)

# The gate: two loopholes look at whoever stands in it, and the wheel for the bars is over their heads.
f.piece("loopholes", "wall", v({"o": POST, "b": "stone_bricks", "w": "stone_brick_wall", "G": GUARD, "B": BEAM}, [".......", ".G...G.", "obo.obo"], [".......", ".......", "owo.owo"], [".......", ".......", "BBBBBBB"]),
        v({"b": "stone_bricks", "G": GUARD}, ["G", "b"]))
f.room("gate_hall", "entrance", WIDE, ["loopholes", "slop_poi:alarm_bell", "slop_poi:waiting_bench", "lamp"], max_doors=5, inside={"guards": between(2)}, **ROOM)
f.piece("gate_wheel", "middle", v({"o": POST, "x": "stripped_oak_log[axis=x]", "c": "chain[axis=x]", "g": "grindstone[face=wall,facing=east]"}, ["o.o"], ["oxo"], ["c.c"]), v({"x": "stripped_oak_log[axis=x]"}, ["x"]))
f.piece("boiling_pot", "wall", v({"f": "campfire[facing=south,lit=true]", "b": "stone_bricks", "k": "lava_cauldron", "s": "iron_bars"}, ["bfb"], ["bsb"], [".k."]), v({"k": "cauldron"}, ["k"]))
f.room("gate_loft", "defense", WIDE, ["gate_wheel", "boiling_pot", "slop_poi:crates", "lamp"], max_doors=5, inside={"guards": between(2), "theme": "slop_poi:barracks"}, **ROOM)

# The towers.
f.piece("arrow_slots", "wall", v({"b": CASK, "h": "fletching_table", "t": TOP, "a": illagers.SPEAR, "G": GUARD}, ["bht", ".G."], ["a.a", "..."]), v({"h": "fletching_table"}, ["h"]), fill=[filled("barrel", "armory", most=1)])
f.room("tower_foot", "passage", WIDE, ["slop_poi:stacked_stores", "slop_poi:crates", "lamp"], max_doors=4, inside={"guards": between(0, 1), "theme": "slop_poi:storeroom"}, **ROOM)
f.room("tower_room", "defense", WIDE, ["arrow_slots", "slop_poi:bunk_row", "slop_poi:banner", "lamp"], max_doors=4, inside={"guards": between(1), "theme": "slop_poi:barracks"}, **ROOM)

# The hall. He sits before the doors of the places he took, and eats at a table for forty.
D = {"d": "oak_door[facing=south,half=lower,hinge=left,open=false]", "D": "oak_door[facing=south,half=upper,hinge=left,open=false]", "e": "spruce_door[facing=south,half=lower,hinge=left,open=false]",
     "E": "spruce_door[facing=south,half=upper,hinge=left,open=false]", "b": "birch_door[facing=south,half=lower,hinge=left,open=false]", "B": "birch_door[facing=south,half=upper,hinge=left,open=false]",
     "p": "polished_blackstone", "s": "polished_blackstone_stairs[facing=north]", "k": "dark_oak_planks", "t": "dark_oak_stairs[facing=north]", "a": CANDLES, "w": "red_wool", "g": "gold_block"}
f.piece("throne_of_doors", "wall",
        v(D, ["ppppppp", "ppppppp", ".sssss."], ["debkedb", "...t...", "......."], ["DEBkEDB", ".......", "......."], ["ppppppp", ".......", "......."], ["edbwbed", "......."], ["EDBwBDE", "......."], ["..ggg..", "......."]),
        v(D, ["ppppp", ".sss."], ["dekbe", "..t.."], ["DEkBE", "....."]), keep=True)
f.piece("long_table", "middle",
        v({"t": TOP, "s": chair("south"), "n": chair("north"), "c": CANDLES, "b": "cake[bites=2]", "h": "decorated_pot[facing=south]", "r": "red_carpet"},
          ["sss.sss", "ttttttt", "nnnnn.n"], [".......", "cbrhrbc", "......."]),
        v({"t": TOP, "s": chair("south"), "n": chair("north"), "c": CANDLES}, ["ss", "tt", "nn"], ["..", "c.", ".."]), count=(1, 3))
f.piece("pillar", "floor", v({"b": "polished_blackstone", "w": "polished_blackstone_bricks", "l": "lantern[hanging=true]", "x": "polished_blackstone_wall"}, ["b"], ["w"], ["w"], ["w"], ["w"], ["w"], ["b"]), count=(2, 6))
f.piece("fire_trench", "wall",
        v({"b": "stone_bricks", "f": "campfire[facing=south,lit=true]", "s": "stone_brick_stairs[facing=north,half=top]", "w": "red_wool"}, ["bfffb"], ["b...b"], ["bsssb"], [".bbb."], [".www."], [".www."]),
        v({"b": "stone_bricks", "f": "campfire[facing=south,lit=true]"}, ["bfb"], ["bbb"]))
f.piece("chandelier", "ceiling", v({"c": "chain[axis=y]", "l": "lantern[hanging=true]", "o": "dark_oak_fence", "i": "iron_bars"}, [".l.", "l.l", ".l."], [".o.", "ooo", ".o."], ["...", ".c.", "..."], ["...", ".c.", "..."]), count=(1, 2))
f.room("great_hall", "ceremonial", ((13, 21), (17, 27)), ["throne_of_doors", "fire_trench", "long_table", "pillar", "chandelier", "lamp"], height=(9, 11), needs=["throne_of_doors"], max_doors=6,
       inside={"guards": between(5, 6), "theme": "slop_poi:armory", "mobs": [{"id": "minecraft:vindicator", "weight": 4}, {"id": "minecraft:evoker"}]})
f.room("hall_porch", "passage", ((7, 21), (5, 9)), ["slop_poi:waiting_bench", "slop_poi:banner", "lamp"], max_doors=5, inside={"guards": between(1, 2)}, **ROOM)

# Over the porch the guards of the hall sleep in their boots.
f.room("hall_loft", "living", ((7, 21), (3, 9)), ["slop_poi:bunk_row", "slop_poi:armor_dummy", "slop_poi:crates", "lamp"], requires=[{"floor": {"min": 1}}], inside={"guards": between(1, 2), "theme": "slop_poi:barracks"}, **ROOM)

# The side wing: who cooks, who is paid, what it is paid with.
illagers.kitchen(f, size=WIDE, **ROOM)
illagers.guardroom(f, size=WIDE, **ROOM, inside={"guards": between(2, 3), "theme": "slop_poi:barracks"}, count={"max": 3})
illagers.armory(f, size=WIDE, vault=True, **ROOM, prefers=[{"behind_lock": True, "weight": 8}])
f.piece("captains_bed", "wall", v({"h": "red_bed[facing=north,part=head,occupied=false]", "f": "red_bed[facing=north,part=foot,occupied=false]", "x": CHEST, "s": "bookshelf", "w": "red_wool", "o": POST, "c": CANDLE},
                                  ["ohhox", ".ff.."], ["o..o.", "....."], ["wwww.", "....."]), v({"h": "red_bed[facing=north,part=head,occupied=false]", "f": "red_bed[facing=north,part=foot,occupied=false]", "x": CHEST}, ["hx", "f."]))
f.piece("war_map", "middle", v({"t": TOP, "m": "cartography_table", "g": "green_carpet", "b": "blue_carpet", "r": "redstone_torch[lit=true]", "K": KEY}, ["tmt", "ttt"], ["g.g", "bgr"]), v({"m": "cartography_table"}, ["m"]))
f.room("captains_chamber", "living", WIDE, ["captains_bed", "war_map", "slop_poi:banner", "slop_poi:wardrobe", "lamp"], inside={"guards": between(1, 2), "theme": "slop_poi:armory"}, **ROOM)
f.room("range_stair", "passage", WIDE, ["slop_poi:crates", "slop_poi:banner", "lamp"], max_doors=6, inside={"guards": between(1)}, **ROOM)

# Below. The giant stands in a cage of whole iron, in the middle of everything, and the cells look at him.
f.piece("iron_giant", "middle",
        v({"i": "iron_bars", "b": "iron_block", "c": "chain[axis=y]", "G": "captive south minecraft:iron_golem", "H": HATCH, "p": "poppy"},
          ["biiiiib", "i.....i", "i.....i", "i..G..i", "i.....i", "i.....i", "biiHiib"], *[["biiiiib", "i.....i", "i.....i", "i.....i", "i.....i", "i.....i", "b" + row + "b"] for row in ("iiHii", "iiiii", "iiiii")],
          ["bbbbbbb", "bi.c.ib", "b..c..b", "biiiiib", "b..c..b", "bi.c.ib", "bbbbbbb"]),
        v({"i": "iron_bars", "b": "iron_block", "G": "captive south minecraft:iron_golem", "H": HATCH}, ["biiib", "i...i", "i.G.i", "i...i", "biHib"], *[["biiib", "i...i", "i...i", "i...i", "bi" + c + "ib"] for c in "Hii"], ["bbbbb", "b...b", "b...b", "b...b", "bbbbb"]), keep=True)
f.room("giants_cell", "prison", ((13, 21), (13, 21)), ["iron_giant", "slop_poi:buckets", "chandelier", "lamp"], height=(7, 11), needs=["iron_giant"], max_doors=4, inside={"guards": between(3, 4), "theme": "slop_poi:prison", "captives": illagers.CAPTIVES})
f.room("cellar_stair", "passage", WIDE, ["slop_poi:stacked_stores", "slop_poi:toppled_barrel", "lamp"], max_doors=5, inside={"guards": between(1), "theme": "slop_poi:kitchen"}, **ROOM)
illagers.cell_block(f, size=WIDE, **ROOM, count={"max": 2}, max_doors=4)
f.room("casks", "storage", WIDE, ["slop_poi:stacked_stores", "slop_poi:larder_shelf", "slop_poi:crates", "lamp"], max_doors=4, inside={"guards": between(0, 1), "theme": "slop_poi:kitchen"}, **ROOM)

AT_START = [{"rooms_from_entrance": {"max": 0}}]
first = lambda room: [{"rooms": [f.id(room)], "requires": AT_START}]  # noqa: E731
f.wing("gatehouse", ["gate_hall", "gate_loft"], route=(2, 2), rules=first("gate_hall"))
f.wing("tower", ["tower_foot", ("tower_room", 2)], route=(3, 3), rules=first("tower_foot"))
f.wing("hall", ["hall_porch", "great_hall", "hall_loft"], route=(2, 2), branches=(1, 1), rules=[*first("hall_porch"), {"rooms": [f.id("great_hall")], "requires": [{"main_route": True}]}])
f.wing("range", ["range_stair", "kitchen", "guardroom", "armory", "captains_chamber"], ["guardroom", "casks"], route=(3, 4), branches=(1, 4), count=(5, 7), doors=5, locks=(1, 1), rules=first("range_stair"))
f.wing("cellar", ["cellar_stair", "giants_cell", "cell_block", "casks"], ["casks", "cell_block"], route=(3, 3), branches=(1, 3), count=(4, 6), doors=4, rules=first("cellar_stair"))


def part(purpose, wide, long, place, up=0, down=0, **more):
    return {"purpose": f.id(purpose), "size": {"width": between(*wide), "length": between(*long)}, "floors": {"up": between(up), "down": between(down)}, "place": place, **more}


f.style("black_hold", {
    "wall": of("stone_bricks"), "base": of("polished_blackstone_bricks"), "trim": of("polished_blackstone_bricks"), "floor": of("spruce_planks"),
    "roof": of("red_terracotta"), "roof_stair": of("red_nether_brick_stairs"), "roof_slab": of("red_nether_brick_slab"), "support": of("polished_blackstone_bricks"), "accent": of("chiseled_polished_blackstone"),
    "wall_stair": of("polished_blackstone_brick_stairs"), "rail": of("polished_blackstone_brick_wall"), "foundation": of("polished_blackstone_bricks"), "path": of(("cobblestone", 1), ("coarse_dirt", 1)),
    "window": of("iron_bars"), "chimney": of("polished_blackstone_bricks"), "light": of("lantern"), "wood": of("dark_oak_planks"), "stone": of("polished_blackstone_bricks"), "cloth": of("red_wool"),
    "rampart": of("stone_bricks"), "battlement": of("polished_blackstone_bricks"), "yard": of(("coarse_dirt", 2), ("dirt_path", 1))},
    doors={}, roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:slit"}],
    outside={"walls": {"base": 2, "support": "slop_poi:buttress", "spacing": 4, "cornice": "slop_poi:corbels"}, "roof": {"pitch": 2, "belfry": False, "tower": [{"id": "slop_poi:parapet"}]}})
f.landmark("black_hold", {
    "gate": part("gatehouse", (13, 13), (11, 11), {"at": "wall", "side": "front"}, up=1, look="gate"),
    "tower": part("tower", (11, 11), (11, 11), {"at": "corners"}, up=2, top=f.id("tower_top"), look="tower"),
    "hall": part("hall", (19, 23), (31, 35), {"at": "yard", "across": 0.35, "deep": 1.0}, up=1),
    "range": part("range", (17, 19), (21, 25), {"at": "beside", "of": "hall", "side": "right", "deep": 0.6}, up=1),
    "cellar": part("cellar", (17, 21), (27, 31), {"at": "below", "of": "hall"}, down=1)},
    yard={"room": f.id("yard"), "margin": 4}, wall={"walk": f.id("wall_walk"), "storey": 1, "thick": 5}, entrance="gate", goal="hall", land="dry_land", wide=(73, 81), long=(73, 85), high=(36, 52), max_mobs=45,
    joins=[{"from": "range", "to": "hall"}], key=illagers.key("Captain's Key", "Cut from the lock of a town gate.", guard=3, chest=1))
