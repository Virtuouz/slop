"""The Ninth Tollhouse: pay at the grille, or follow the mark on the held goods down into the cellar."""

import illagers
import yards
from illagers import BARS, BEAM, CANDLE, CASK, CHEST, CRATE, LOW, PLANK, POST, TOP
from poi_kit import Family, Model, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)

# The office. The clerk sits behind the grille, his files at his back, and takes coins through the hole.
f.piece("toll_grille", "wall",
        v({"f": CASK, "s": "bookshelf", "c": chair("north"), "p": POST, "k": PLANK, "t": TOP, "i": BARS, "b": BEAM,
           "g": "light_weighted_pressure_plate[power=0]", "l": "lantern", "x": CHEST, "G": illagers.GUARD},
          ["fsxsf", ".G.c.", "pktkp"], ["sf.fs", ".....", "pigip"], ["l...l", ".....", "pi.ip"], [".....", ".....", "bbbbb"]),
        v({"f": CASK, "s": "bookshelf", "p": POST, "k": PLANK, "t": TOP, "i": BARS, "b": BEAM,
           "g": "light_weighted_pressure_plate[power=0]", "l": "lantern", "x": CHEST, "G": illagers.GUARD},
          ["fxs", "G..", "ptp"], ["s.f", "...", "pgp"], ["l..", "...", "bbb"]),
        # Where the doors leave no wall for it: the hole and the cash box alone.
        v({"x": CHEST, "g": "light_weighted_pressure_plate[power=0]", "k": PLANK, "i": BARS}, ["xk"], [".g"], [".i"]),
        v({"x": CHEST}, ["x"]))
# Goods in one pan, a weight in the other.
f.piece("weigh_beam", "wall",
        v({"h": "hay_block[axis=x]", "p": "oak_fence", "a": "anvil[facing=east]", "c": "chain[axis=y]",
           "b": "oak_fence[east=true,west=true]"}, ["hpa"], ["cpc"], ["bbb"]),
        v({"a": "anvil[facing=east]", "c": "chain[axis=y]"}, ["a"], ["c"]))
f.room("office", "entrance", (9, 9), ["toll_grille", "weigh_beam", "slop_poi:waiting_bench", "lamp"],
       inside={"guards": between(1), "theme": "slop_poi:toll"})

illagers.guardroom(f, size=(5, 7))

# What was held back stands sorted in bays. One chest is not for the office: it has the mark that the cellar knows.
f.piece("delivery_mark", "wall",
        v({"o": POST, "c": CHEST, "x": "target", "b": BEAM}, ["oco"], ["o.o"], ["oxo"]),
        v({"c": CHEST, "x": "target"}, ["c"], ["."], ["x"]), keep=True)
f.piece("held_goods", "wall",
        v({"o": POST, "b": TOP, "w": "white_wool", "h": "hay_block[axis=x]", "c": CRATE, "s": CASK, "d": "decorated_pot[facing=south]",
           "m": "melon", "l": "lantern"}, ["owoho"], ["bbbbb"], ["sdcm."]),
        v({"s": CASK, "c": CRATE, "h": "hay_block[axis=x]"}, ["sh"], ["c."]), fill=[filled("barrel", "toll", chance=0.5, most=2)])
f.room("confiscated", "storage", (4, 7), ["delivery_mark", "held_goods", "slop_poi:crates"], needs=["delivery_mark"],
       inside={"theme": "slop_poi:toll"})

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
illagers.war_chest(f)
f.room("cellar", "storage", (4, 7), ["tally_desk", "war_chest", "night_cart", "slop_poi:stacked_stores"],
       requires=[{"end_of_main_route": True}, {"floor": {"max": -1}}],
       inside={"loot": [{"id": "slop_poi:chests/valuables"}], "small": "slop_poi:themes/small/toll", "guards": between(1, 2)})
illagers.kitchen(f)
illagers.cell_block(f, name="holding_cell", size=(5, 7), requires=[{"floor": {"max": -1}}])

f.shape("toll", branch_from="route", branch_length=between(1), loop_kinds={"open": 0, "shortcut": 0, "secret": 1}, locks=between(1), secrets=between(0, 1))
f.purpose("tollhouse", shape=f.id("toll"), room_count=between(4, 6), route_length=between(4), branches=between(0, 2), loops=between(0),
          rooms={"required": [{"id": f.id(r)} for r in ("office", "guardroom", "confiscated", "cellar")],
                 "optional": [{"id": "slop_poi:storeroom"}, {"id": f.id("kitchen")}, {"id": f.id("holding_cell")}],
                 "rare": [{"id": "slop_poi:treasury", "weight": 1}]},
          rules=[{"rooms": [f.id("confiscated")], "requires": [{"main_route": True}, {"after": [f.id("guardroom")]}]}])

# Outside. The road goes past the house and the bar lies across it, down: whoever won't pay walks around through the grass,
# as a trodden track beside the post shows. From far away one sees the ring of brass that stands for a coin.
def bar():
    """Across the road, turning on its post at the house's side, with a box of stones at the short end."""
    m = Model().box(0, 0, 2, 0, 2, 2, "stripped_dark_oak_log[axis=y]").put(0, 3, 2, "lantern")
    m.put(0, 1, 1, "dark_oak_planks").box(0, 0, 0, 0, 1, 0, "cobbled_deepslate").put(0, 2, 0, "polished_deepslate_slab[type=bottom]")
    for z in range(3, 9):
        m.put(0, 1, z, "mangrove_planks" if z % 2 else "birch_planks")
    return m.put(0, 0, 9, "cobbled_deepslate_wall").put(0, 1, 9, "dark_oak_fence")


def coin():
    """A mast with an arm, and a ring of brass on two chains."""
    m = Model().box(-1, 0, 0, 1, 0, 0, "cobbled_deepslate").box(0, 0, -1, 0, 0, 1, "cobbled_deepslate")
    m.box(0, 1, 0, 0, 13, 0, "dark_oak_log[axis=y]").box(1, 12, 0, 6, 12, 0, "dark_oak_log[axis=x]")
    m.put(1, 11, 0, "dark_oak_stairs[facing=west,half=top]").put(2, 13, 0, "dark_oak_slab[type=bottom]").put(1, 13, 0, "dark_oak_slab[type=bottom]")
    for x in (3, 5):
        m.put(x, 11, 0, "chain[axis=y]")
    for x in range(2, 7):
        for y in range(6, 11):
            edge = (x in (2, 6)) + (y in (6, 10))
            if edge < 2 and (edge or x in (3, 5) and y in (7, 9)):
                m.put(x, y, 0, "waxed_cut_copper")
    return m


HELD = [(1, 1, "hay_block[axis=z]"), (1, 2, CRATE)]
around = {
    "road": {"out": 6, "width": 3, "length": 25, "worn": 0.12, "blocks": [{"id": f"minecraft:{b}", "weight": w} for b, w in yards.ROAD]},
    "fence": {"out": 4, "column": ["minecraft:cobblestone_wall"], "post": ["minecraft:cobblestone", "minecraft:cobblestone_wall"],
              "every": 7, "gaps": 0.12, "sides": ["left", "right", "back"]},
    "things": [
        f.thing("bar", bar(), **{"from": "road", "out": between(1), "along": between(-9, -7)}),
        f.thing("coin", coin(), **{"from": "front", "out": between(3, 4), "along": between(7, 10)}),
        # Somebody is still waiting to be let through.
        f.thing("waiting_cart", yards.cart(HELD), **{"from": "road", "out": between(0), "along": between(-16, -13), "turn": 1}),
        f.thing("trough", yards.trough(), **{"from": "front", "out": between(3), "along": between(-9, -6)}),
        f.thing("road_lamp", yards.lamp_post(), **{"from": "front", "out": between(3), "along": between(3, 4), "drape": True}),
        # Behind the house stand the carts that never went on.
        f.thing("kept_cart", yards.cart(broken=True), yards.cart([(0, 0, CRATE)]), **{"from": "back", "out": between(4, 6), "along": between(-8, -4), "turn": 1}),
        f.thing("kept_cart_2", yards.cart(broken=True), **{"from": "back", "out": between(5, 9), "along": between(0, 8)}),
        f.thing("wood_pile", yards.wood_pile(4, "spruce"), **{"from": "left", "out": between(3), "along": between(-4, 4)}),
        f.thing("plot", yards.plot(6, 5), **{"from": "right", "out": between(5, 7), "along": between(-4, 4), "drape": True, "sink": 1}),
        f.thing("tree", *[yards.tree(s, "oak", 8, 3.4, 2, True) for s in (1, 2, 3)], **{"from": "left", "out": between(5, 9), "along": between(-9, 9)}),
        f.thing("tree_2", *[yards.tree(s, "birch", 7, 2.4, 1) for s in (4, 5)], **{"from": "back", "out": between(6, 10), "along": between(-12, 12)}),
        f.thing("milestone", yards.milestone(), **{"from": "road", "out": between(-3), "along": between(17, 21), "drape": True}),
    ]}

# Dark frame, pale plaster, slate: the one house on the road that somebody pays to keep up. One block for each role, as
# a mix would be scattered over the walls. Wear comes from the history, where there is a cause for it.
f.style("toll_timber", {
    "wall": of("calcite"), "base": of("cobblestone"), "trim": of("dark_oak_log"), "floor": of("spruce_planks"),
    "roof": of("deepslate_tiles"), "roof_stair": of("deepslate_tile_stairs"), "roof_slab": of("deepslate_tile_slab"),
    "support": of("dark_oak_log"), "accent": of("stripped_dark_oak_log"), "wall_stair": of("cobblestone_stairs"),
    "rail": of("dark_oak_fence"), "foundation": of("cobblestone"), "path": of(("dirt_path", 3), ("coarse_dirt", 1)),
    "window": of("iron_bars"), "shutter": of("dark_oak_trapdoor"), "chimney": of("bricks"), "light": of("lantern"),
    "wood": of("dark_oak_planks"), "stone": of("stone_bricks"), "cloth": of("gray_wool")},
    doors={"paintings": ["minecraft:wanderer", "minecraft:graham"]},
    roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:shutter"}],
    outside={"walls": {"base": 2, "support": "slop_poi:timber", "spacing": 3, "cornice": "slop_poi:none"},
             "roof": {"pitch": 2, "overhang": 1, "belfry": False}, "windows": {"defense": "slop_poi:slit"},
             "sod": True, "around": around})

f.poi("ninth_tollhouse", purpose=f.id("tollhouse"), styles=[{"id": f.id("toll_timber")}],
      histories=[{"id": "slop_poi:occupied", "weight": 2}, {"id": "slop_poi:abandoned"}], site={"kind": "slop_poi:surface"},
      size={"width": between(17, 23), "length": between(17, 23), "height": between(14, 24)},
      key={"name": "Toll Key", "lore": "Paid in full, it says. By whom it doesn't.",
           "held": [{"id": "slop_poi:guard", "weight": 3}, {"id": "slop_poi:chest", "weight": 2}, {"id": "slop_poi:frame", "weight": 2}, {"id": "slop_poi:captive"}]},
      floors={"up": between(0), "down": between(1)})
f.ground("ninth_tollhouse", f.land("dry_land"))
