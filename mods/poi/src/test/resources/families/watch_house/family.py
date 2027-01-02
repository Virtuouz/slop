"""The illager rooms in stone: gate hall, guardroom and cell block in one small house."""

import illagers
from poi_kit import Family, between, of

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
illagers.porch(f)
illagers.gate_hall(f)
illagers.guardroom(f, size=(7, 9))
illagers.cell_block(f, size=(7, 9), requires=[{"end_of_main_route": True}])

f.shape("row", branch_from="route", branch_length=between(1), loop_kinds={"open": 1, "shortcut": 0, "secret": 0})
f.purpose("watch_house", shape=f.id("row"), room_count=between(4, 5), route_length=between(4), branches=between(0, 1), loops=between(0),
          rooms={"required": [{"id": f.id(r)} for r in ("porch", "gate_hall", "guardroom", "cell_block")],
                 "optional": [{"id": "slop_poi:storeroom"}]},
          rules=[{"rooms": [f.id("gate_hall")], "requires": [{"main_route": True}, {"rooms_from_entrance": {"max": 1}}]}])
f.style("watch_stone", {
    "wall": of("stone_bricks"), "base": of("cobbled_deepslate"), "trim": of("polished_andesite"), "floor": of("spruce_planks"),
    "roof": of("dark_oak_planks"), "roof_stair": of("dark_oak_stairs"), "roof_slab": of("dark_oak_slab"),
    "support": of("polished_andesite"), "accent": of("chiseled_stone_bricks"), "wall_stair": of("stone_brick_stairs"),
    "rail": of("cobbled_deepslate_wall"), "foundation": of("cobbled_deepslate"), "path": of(("dirt_path", 3), ("coarse_dirt", 1)),
    "window": of("iron_bars"), "light": of("lantern"), "wood": of("dark_oak_planks"), "stone": of("deepslate_bricks"),
    "cloth": of("gray_wool")},
    roof_shapes=[{"id": "slop_poi:parapet"}], window_shapes=[{"id": "slop_poi:slit"}],
    outside={"walls": {"base": 2, "support": "slop_poi:buttress", "spacing": 4, "cornice": "slop_poi:corbels"}, "sod": True,
             "roof": {"belfry": False}})
f.poi("watch_house", purpose=f.id("watch_house"), styles=[{"id": f.id("watch_stone")}], histories=[{"id": "slop_poi:occupied"}],
      site={"kind": "slop_poi:surface"}, size={"width": between(19, 27), "length": between(19, 27), "height": between(14, 24)},
      floors={"up": between(0), "down": between(0, 1)})
f.ground("watch_house", f.biomes("open_dry_land", "plains", "sunflower_plains", "meadow", "savanna", "snowy_plains", "forest"))
