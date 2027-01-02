"""The Watch House: a log house behind a palisade, with a tower over the road. People are kept here until somebody pays."""

import illagers
import yards
from poi_kit import Family, Model, between, of

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
illagers.porch(f)
illagers.gate_hall(f)
illagers.guardroom(f, size=(7, 9))
illagers.armory(f, size=(5, 7), vault=True,
                prefers=[{"behind_lock": True, "weight": 8}])
illagers.kitchen(f)
illagers.cell_block(f, size=(7, 9), requires=[{"end_of_main_route": True}])

f.shape("row", branch_from="route", branch_length=between(1), loop_kinds={"open": 1, "shortcut": 0, "secret": 0}, locks=between(1))
f.purpose("watch_house", shape=f.id("row"), room_count=between(5, 6), route_length=between(4), branches=between(1, 2), loops=between(0),
          rooms={"required": [{"id": f.id(r)} for r in ("porch", "gate_hall", "guardroom", "armory", "cell_block")],
                 "optional": [{"id": "slop_poi:storeroom"}, {"id": f.id("kitchen"), "weight": 4}]},
          rules=[{"rooms": [f.id("gate_hall")], "requires": [{"main_route": True}, {"rooms_from_entrance": {"max": 1}}]}])
# Outside: stakes around everything, one way in, and a tower whose fire is seen before the house is.
around = {
    "road": {"out": 13, "width": 3, "length": 24, "worn": 0.15, "blocks": [{"id": f"minecraft:{b}", "weight": w} for b, w in yards.ROAD]},
    "fence": {"out": 9, "every": 3, "gaps": 0.03, **yards.palisade()},
    "things": [
        f.thing("tower", yards.watch_tower(high=12), **{"from": "front", "out": between(2, 3), "along": between(6, 8)}),
        f.thing("cage", yards.cage(), **{"from": "front", "out": between(2, 4), "along": between(-7, -5)}),
        f.thing("dummies", yards.dummies(), **{"from": "left", "out": between(3, 4), "along": between(-4, 4)}),
        f.thing("cook_fire", yards.cook_fire(), **{"from": "front", "out": between(3), "along": between(-13, -9)}),
        f.thing("wood_pile", yards.wood_pile(5, "spruce"), **{"from": "back", "out": between(3, 4), "along": between(-7, 7), "turn": 2}),
        f.thing("loot_cart", yards.cart([(0, 1, "barrel[facing=up]"), (2, 1, "hay_block[axis=z]")]), **{"from": "right", "out": between(3, 4), "along": between(-5, 5)}),
        f.thing("banner_left", yards.banner_pole(lamp=True), **{"from": "road", "out": between(-4), "along": between(-3), "drape": True}),
        f.thing("banner_right", yards.banner_pole(lamp=True), **{"from": "road", "out": between(-4), "along": between(3), "drape": True}),
        # Stumps and one dead tree: everything in bowshot was cut down.
        f.thing("dead_tree", *[yards.dead_tree(s) for s in (1, 2, 3)], **{"from": "right", "out": between(11, 13), "along": between(-9, 9)}),
        f.thing("stump", Model().put(0, 0, 0, yards.log("spruce")).put(1, 0, 0, yards.log("spruce", "x")), **{"from": "left", "out": between(11, 14), "along": between(-9, 9), "drape": True}),
        f.thing("stump_2", Model().put(0, 0, 0, yards.log("spruce")), **{"from": "back", "out": between(11, 14), "along": between(-9, 9), "drape": True}),
    ]}
f.style("watch_timber", {
    "wall": of("spruce_planks"), "base": of("cobbled_deepslate"), "trim": of("dark_oak_log"), "floor": of("spruce_planks"),
    "roof": of("dark_oak_planks"), "roof_stair": of("dark_oak_stairs"), "roof_slab": of("dark_oak_slab"),
    "support": of("stripped_spruce_log"), "accent": of("dark_oak_log"), "wall_stair": of("cobbled_deepslate_stairs"),
    "rail": of("cobbled_deepslate_wall"), "foundation": of("cobbled_deepslate"), "path": of(("dirt_path", 3), ("coarse_dirt", 1)),
    "window": of("iron_bars"), "chimney": of("cobbled_deepslate"), "light": of("lantern"), "wood": of("dark_oak_planks"),
    "stone": of("deepslate_bricks"), "cloth": of("gray_wool")},
    doors={},
    roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:slit"}],
    outside={"walls": {"base": 2, "support": "slop_poi:timber", "spacing": 4, "cornice": "slop_poi:none"}, "sod": True,
             "roof": {"belfry": False, "crest": False}, "around": around})
f.poi("watch_house", purpose=f.id("watch_house"), styles=[{"id": f.id("watch_timber")}], histories=[{"id": "slop_poi:occupied"}],
      site={"kind": "slop_poi:surface"}, size={"width": between(19, 27), "length": between(19, 27), "height": between(14, 24)},
      key={"name": "Watch House Key", "lore": "Three hooks, and never three keys.",
           "held": [{"id": "slop_poi:frame", "weight": 3}, {"id": "slop_poi:guard", "weight": 3}, {"id": "slop_poi:captive"}, {"id": "slop_poi:chest"}]},
      floors={"up": between(0), "down": between(0, 1)})
f.ground("watch_house", f.land("dry_land"))
