"""The Ninth Tollhouse: pay at the grille, or follow the mark on the held goods down into the cellar."""

import illagers
from illagers import BARS, BEAM, CANDLE, CASK, CHEST, CRATE, LOW, PLANK, POST, TOP
from poi_kit import Family, between, chair, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)

# The office. The clerk sits behind the grille, his files at his back, and takes coins through the hole.
f.piece("toll_grille", "wall",
        v({"f": CASK, "s": "bookshelf", "c": chair("north"), "p": POST, "k": PLANK, "t": TOP, "i": BARS, "b": BEAM,
           "g": "light_weighted_pressure_plate[power=0]", "l": "lantern", "x": CHEST},
          ["fsxsf", "...c.", "pktkp"], ["sf.fs", ".....", "pigip"], ["l...l", ".....", "pi.ip"], [".....", ".....", "bbbbb"]),
        v({"f": CASK, "s": "bookshelf", "p": POST, "k": PLANK, "t": TOP, "i": BARS, "b": BEAM,
           "g": "light_weighted_pressure_plate[power=0]", "l": "lantern", "x": CHEST},
          ["fxs", "...", "ptp"], ["s.f", "...", "pgp"], ["l..", "...", "bbb"]),
        # Where the doors leave no wall for it: the hole and the cash box alone.
        v({"x": CHEST, "g": "light_weighted_pressure_plate[power=0]", "k": PLANK, "i": BARS}, ["xk"], [".g"], [".i"]),
        v({"x": CHEST}, ["x"]))
# Goods in one pan, a weight in the other.
f.piece("weigh_beam", "wall",
        v({"h": "hay_block[axis=x]", "p": "oak_fence", "a": "anvil[facing=east]", "c": "chain[axis=y]",
           "b": "oak_fence[east=true,west=true]"}, ["hpa"], ["cpc"], ["bbb"]),
        v({"a": "anvil[facing=east]", "c": "chain[axis=y]"}, ["a"], ["c"]))
f.room("office", "entrance", (9, 9), ["toll_grille", "weigh_beam", "slop_poi:waiting_bench", "lamp"],
       inside={"loot": [{"id": "slop_poi:chests/storeroom"}]})

illagers.guardroom(f, size=(5, 7))

# What was held back stands sorted in bays. One chest is not for the office: it has the mark that the cellar knows.
f.piece("delivery_mark", "wall",
        v({"o": POST, "c": CHEST, "x": "target", "b": BEAM}, ["oco"], ["o.o"], ["oxo"]),
        v({"c": CHEST, "x": "target"}, ["c"], ["."], ["x"]))
f.piece("held_goods", "wall",
        v({"o": POST, "b": TOP, "w": "white_wool", "h": "hay_block[axis=x]", "c": CRATE, "s": CASK, "d": "decorated_pot[facing=south]",
           "m": "melon", "l": "lantern"}, ["owoho"], ["bbbbb"], ["sdcm."]),
        v({"s": CASK, "c": CRATE, "h": "hay_block[axis=x]"}, ["sh"], ["c."]))
f.room("confiscated", "storage", (4, 7), ["delivery_mark", "held_goods", "slop_poi:crates"],
       inside={"loot": [{"id": "slop_poi:chests/storeroom"}]})

# The cellar. Tonight's load is on the cart; only the candle on the tally desk burns.
f.piece("night_cart", "middle",
        v({"w": "spruce_trapdoor[facing=west,half=bottom,open=true]", "e": "spruce_trapdoor[facing=east,half=bottom,open=true]",
           "s": TOP, "f": "oak_fence[north=true,south=true]", "c": CRATE, "h": "hay_block[axis=z]", "t": "white_wool"},
          ["wse", ".s.", "wse", ".f."], [".c.", ".h.", ".c.", "..."]),
        v({"s": TOP, "c": CRATE, "h": "hay_block[axis=z]"}, ["s", "s"], ["c", "h"]))
f.piece("tally_desk", "wall",
        v({"t": TOP, "d": CASK, "c": chair("south"), "n": CANDLE, "x": "target", "k": CHEST},
          ["dtk", ".c."], [".n.", "..."]),
        v({"k": CHEST}, ["k"]))
f.room("cellar", "storage", (4, 7), ["tally_desk", "night_cart", "slop_poi:stacked_stores"],
       requires=[{"end_of_main_route": True}, {"floor": {"max": -1}}],
       inside={"loot": [{"id": "slop_poi:chests/valuables"}], "guards": between(1, 2)})
illagers.cell_block(f, name="holding_cell", size=(5, 7), requires=[{"floor": {"max": -1}}])

f.shape("toll", branch_from="route", branch_length=between(1), loop_kinds={"open": 0, "shortcut": 0, "secret": 1})
f.purpose("tollhouse", shape=f.id("toll"), room_count=between(4, 6), route_length=between(4), branches=between(0, 2), loops=between(0),
          rooms={"required": [{"id": f.id(r)} for r in ("office", "guardroom", "confiscated", "cellar")],
                 "optional": [{"id": "slop_poi:storeroom"}, {"id": "slop_poi:kitchen"}, {"id": f.id("holding_cell")}],
                 "rare": [{"id": "slop_poi:treasury", "weight": 1}]},
          rules=[{"rooms": [f.id("confiscated")], "requires": [{"main_route": True}, {"after": [f.id("guardroom")]}]}])

# Dark frame, pale plaster, slate: the one house on the road that somebody pays to keep up. One block for each role, as
# a mix would be scattered over the walls. Wear comes from the history, where there is a cause for it.
f.style("toll_timber", {
    "wall": of("calcite"), "base": of("cobblestone"), "trim": of("dark_oak_log"), "floor": of("spruce_planks"),
    "roof": of("deepslate_tiles"), "roof_stair": of("deepslate_tile_stairs"), "roof_slab": of("deepslate_tile_slab"),
    "support": of("dark_oak_log"), "accent": of("stripped_dark_oak_log"), "wall_stair": of("cobblestone_stairs"),
    "rail": of("dark_oak_fence"), "foundation": of("cobblestone"), "path": of(("dirt_path", 3), ("coarse_dirt", 1)),
    "window": of("iron_bars"), "shutter": of("dark_oak_trapdoor"), "chimney": of("bricks"), "light": of("lantern"),
    "bar": of("mangrove_planks"), "stripe": of("birch_planks"),
    "wood": of("dark_oak_planks"), "stone": of("stone_bricks"), "cloth": of("gray_wool")},
    roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:shutter"}],
    outside={"walls": {"base": 2, "support": "slop_poi:timber", "spacing": 3, "cornice": "slop_poi:none"},
             "roof": {"pitch": 2, "overhang": 1, "belfry": False}, "windows": {"defense": "slop_poi:slit"},
             "features": [{"id": "slop_poi:toll_bar", "chance": 1}], "sod": True})

f.poi("ninth_tollhouse", purpose=f.id("tollhouse"), styles=[{"id": f.id("toll_timber")}],
      histories=[{"id": "slop_poi:occupied", "weight": 2}, {"id": "slop_poi:abandoned"}], site={"kind": "slop_poi:surface"},
      size={"width": between(17, 23), "length": between(17, 23), "height": between(14, 24)},
      floors={"up": between(0), "down": between(1)})
f.ground("ninth_tollhouse", f.biomes("open_dry_land", "plains", "sunflower_plains", "meadow", "savanna", "snowy_plains", "forest"))
