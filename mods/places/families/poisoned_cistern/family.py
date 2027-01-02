"""The Poisoned Cistern: brick vaults, green copper and standing water under a city that is gone, and the witches who are the reason."""

import math

import illagers
import yards
from illagers import CANDLE, CASK, CHEST, CRATE
from poi_kit import Family, Model, between, filled, of, trial, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

SPAWNER = "trial_spawner[ominous=false,trial_spawner_state=inactive]"
GREEN, WARM = "waxed_oxidized_cut_copper", "waxed_exposed_cut_copper"
PIPE, BRICK, SEA = "waxed_oxidized_copper", "bricks", "prismarine_bricks"
BULB = "waxed_exposed_copper_bulb[lit=true,powered=false]"
RIM, LOW = "prismarine_brick_stairs", "prismarine_brick_slab[type=bottom]"

KEY = f.key_loot()
f.trial("risen", [("drowned", 3), "zombie"], [("slop_poi:themes/storeroom", 3), (KEY, 1)], total=6, at_once=3)
f.trial("bailiffs", [("drowned", 2), ("bogged", 1)], [("slop_poi:themes/armory", 3), (KEY, 1)], total=6, at_once=3)
f.trial("poisoners", [("witch", 2), ("drowned", 2)], [(KEY, 1)], total=6, more=3, at_once=3, pause=60)

# Light: copper lamps that still burn, and what glows in the water.
f.piece("wall_lamp", "wall", v({"c": GREEN, "b": BULB, "s": f"{GREEN}_slab[type=bottom]".replace("cut_copper_slab", "cut_copper_slab")}, ["c"], ["c"], ["b"]), v({"b": BULB}, ["b"]), light=True, count=(1, 3))
f.piece("hanging_lamp", "ceiling", v({"c": "chain[axis=y]", "b": BULB, "g": f"{PIPE}_grate"}, [".g.", "gbg", ".g."], ["...", ".c.", "..."]), v({"b": BULB, "c": "chain[axis=y]"}, ["b"], ["c"]), light=True, count=(1, 2))
f.piece("sea_lamp", "floor", v({"s": "sea_lantern", "w": "prismarine_wall", "l": LOW}, ["w"], ["s"], ["l"]), v({"s": "sea_lantern"}, ["s"]), light=True, count=(1, 2))


def round_pool(r, m=None):
    """A basin with a rim to sit on, one block deep, with something that glows at the bottom."""
    m = m or Model()
    for x in range(-r, r + 1):
        for z in range(-r, r + 1):
            far = math.hypot(x, z)
            if far < r - 0.4:
                m.put(x, 0, z, "water" if (x, z) not in ((-1, 1), (1, -2), (2, 1)) else "sea_lantern")
            elif far < r + 0.5:
                m.put(x, 0, z, SEA)
    return m


def wheel():
    """A water wheel nine high between two piers, and the trough that fed it."""
    m = Model()
    for z in (-2, 2):
        m.box(-1, 0, z, 1, 3, z, BRICK).box(0, 4, z, 0, 5, z, BRICK).put(-1, 4, z, "brick_slab[type=bottom]").put(1, 4, z, "brick_slab[type=bottom]")
    for x in range(-4, 5):
        for y in range(0, 9):
            far = math.hypot(x, y - 4)
            for z in (-1, 0, 1):
                if 3.5 <= far < 4.5:
                    m.put(x, y, z, "stripped_dark_oak_wood[axis=z]" if z else "dark_oak_planks")
                elif z == 0 and far < 3.5 and (x == 0 or y == 4 or abs(x) == abs(y - 4)):
                    m.put(x, y, z, "dark_oak_log[axis=x]" if y == 4 and x else "dark_oak_planks")
    m.box(0, 4, -1, 0, 4, 1, PIPE)
    return m.put(-3, 0, 2, SPAWNER).put(3, 0, 2, CASK).put(3, 1, 2, CANDLE)


def bearer():
    """A fountain: a woman of green copper who pours out a jar that has been empty for years."""
    m = round_pool(3)
    m.box(-1, 0, -1, 1, 0, 1, SEA).box(0, 1, 0, 0, 3, 0, PIPE).put(0, 1, 1, f"{GREEN}_stairs[facing=north]").put(0, 1, -1, f"{GREEN}_stairs[facing=south]")
    m.put(-1, 1, 0, f"{GREEN}_stairs[facing=east]").put(1, 1, 0, f"{GREEN}_stairs[facing=west]").put(0, 4, 0, PIPE).put(0, 5, 0, f"{GREEN}_slab[type=bottom]")
    m.put(1, 3, 0, f"{GREEN}_slab[type=top]").put(-1, 3, 0, f"{GREEN}_slab[type=top]").put(1, 4, 0, "lightning_rod[facing=up]").put(2, 3, 0, "decorated_pot[facing=east]").put(2, 2, 0, "glass_pane")
    m.put(2, 1, 0, "glass_pane").put(0, 0, 3, SPAWNER)
    return m


def pump():
    """Three pistons of copper on a bed plate, as high as the room, with a wheel nobody could turn alone."""
    m = Model()
    m.box(-2, 0, -1, 2, 0, 1, "polished_deepslate")
    for x in (-2, 0, 2):
        high = 3 if x else 4
        m.box(x, 1, 0, x, high, 0, PIPE).put(x, 1, 0, BULB if x == 0 else "waxed_oxidized_chiseled_copper")
    m.box(-2, 3, -1, 2, 3, -1, f"{PIPE}_grate").put(0, 2, 1, "grindstone[face=wall,facing=south]").put(-2, 1, 1, "lever[face=floor,facing=south]").put(2, 1, 1, "lever[face=floor,facing=south]")
    return m


def great_still():
    """A copper kettle as large as a cottage, over the one pipe that fed the whole city."""
    m = Model()
    for x in range(-3, 4):
        for z in range(-3, 4):
            far = math.hypot(x, z)
            if far < 3.6:
                m.put(x, 0, z, "polished_deepslate" if far > 2 else "magma_block")
            if 1.9 < far < 2.9:
                for y in (1, 2, 3):
                    m.put(x, y, z, ("waxed_copper_block", "waxed_cut_copper", "waxed_copper_block")[y - 1])
            elif far <= 1.9:
                m.put(x, 2, z, "waxed_copper_block").put(x, 3, z, "verdant_froglight[axis=y]")
    # Its hood and the pipe that leads away.
    for x, z in ((-2, -2), (2, -2), (-2, 2), (2, 2)):
        m.box(x, 4, z, x, 5, z, "chain[axis=y]")
    for x in range(-2, 3):
        for z in range(-2, 3):
            m.put(x, 6, z, "waxed_cut_copper" if max(abs(x), abs(z)) < 2 else "waxed_cut_copper_slab[type=bottom]")
    m.box(0, 7, 0, 0, 8, 0, "waxed_copper_block")
    for x, z in ((-3, 0), (3, 0)):
        m.put(x, 1, z, "brewing_stand[has_bottle_0=true,has_bottle_1=true,has_bottle_2=false]")
    return m.put(0, 1, 3, SPAWNER).put(-1, 1, 3, CANDLE).put(1, 1, 3, CANDLE)


def small(who):
    d = {"S": SPAWNER, "s": LOW}
    return v(d, [".s.", "sSs", ".s."]), v(d, ["S"])


f.piece("water_wheel", "middle", wheel(), *small("risen"), fill=[trial("risen")], keep=True)
f.piece("water_bearer", "middle", bearer(), *small("bailiffs"), fill=[trial("bailiffs")], keep=True, light=True)
f.piece("great_still", "middle", great_still(), *small("poisoners"), fill=[trial("poisoners")], keep=True, light=True)
f.piece("pump", "middle", pump(), v({"p": PIPE, "b": BULB}, ["p"], ["b"], ["p"]), light=True, keep=True)
f.piece("trough", "middle", v({"r": SEA, "w": "water", "g": "sea_lantern"}, ["rrrrr", "rwwgr", "rrrrr"]), v({"r": SEA, "w": "water"}, ["rrr", "rwr", "rrr"]), light=True)

# What water does to a place that nobody keeps.
f.piece("pipes", "wall", v({"p": f"{PIPE}", "g": f"{PIPE}_grate", "h": "waxed_oxidized_copper_trapdoor[facing=south,half=bottom,open=true]", "l": "lever[face=wall,facing=south]"},
                           ["p..p", "...."], ["pppp", ".l.."], ["..p.", "...."], ["..p.", "...."]), v({"p": PIPE}, ["p"], ["p"]), count=(1, 2))
f.piece("valve", "wall", v({"p": PIPE, "c": "waxed_oxidized_chiseled_copper", "w": "grindstone[face=wall,facing=south]", "b": BULB, "s": "spruce_wall_sign[facing=south]"}, ["pcp", "..."], ["pcp", ".w."], ["pbp", "..."]), v({"p": PIPE, "w": "grindstone[face=wall,facing=south]"}, ["p", "."], ["p", "w"]), light=True)
f.piece("slime_growth", "floor", v({"m": "moss_block", "c": "moss_carpet", "s": "sea_pickle[pickles=3,waterlogged=false]", "d": "dead_brain_coral_block", "f": "dead_tube_coral_fan[waterlogged=false]"}, ["cmc", "mdc", ".c."], [".c.", "cf.", "..."]), v({"c": "moss_carpet"}, ["cc"]), count=(1, 3))
f.piece("drowned_goods", "floor", v({"b": CRATE, "c": CASK, "m": "moss_carpet"}, ["bc", "b."], ["m.", ".."]), v({"b": CRATE}, ["b"]), count=(1, 2), fill=[filled("barrel", "storeroom", most=1)])
f.piece("still_bench", "wall", v({"t": "waxed_cut_copper", "s": "waxed_cut_copper_slab[type=top]", "b": "brewing_stand[has_bottle_0=true,has_bottle_1=false,has_bottle_2=true]", "w": "water_cauldron[level=3]", "g": "green_stained_glass", "l": "lime_stained_glass", "c": CANDLE, "d": CASK},
                                 ["tsstwd"], ["bgcl.b"]), v({"b": "brewing_stand", "d": CASK}, ["db"]), keep=True, fill=[filled("barrel", "workshop", most=1)])
f.piece("herb_racks", "wall", v({"o": "dark_oak_fence", "h": "dead_bush", "B": "dark_oak_slab[type=top]", "p": "potted_warped_fungus", "r": "potted_red_mushroom", "q": "potted_wither_rose", "c": "dark_oak_planks"}, ["cBBc"], ["prqp"]), v({"p": "potted_red_mushroom"}, ["p"]), count=(1, 2))
f.piece("keepers_bunks", "wall", v({"h": "cyan_bed[facing=north,part=head,occupied=false]", "f": "cyan_bed[facing=north,part=foot,occupied=false]", "x": CHEST, "t": CASK, "c": CANDLE}, ["hxht", "f.f."], ["...c", "...."]), v({"x": CHEST}, ["x"]))
illagers.war_chest(f, "water_office")

DROWNED = [{"id": "minecraft:drowned", "weight": 3}, {"id": "minecraft:zombie", "weight": 1}]
WITCHES = [{"id": "minecraft:witch"}, {"id": "minecraft:drowned", "weight": 2}]
down = {"requires": [{"floor": {"max": -1}}]}
f.room("valve_room", "entrance", ((7, 9), (7, 9)), ["valve", "pipes", "wall_lamp", "slime_growth"], height=(5, 5), form="eight_sided", max_doors=4)
f.room("culvert", "passage", ((5, 6), (10, 15)), ["trough", "pipes", "wall_lamp", "slime_growth"], max_doors=5, inside={"guards": between(0, 2), "mobs": DROWNED})
f.room("wheel_hall", "ceremonial", ((15, 17), (19, 23)), ["water_wheel", "sea_lamp", "drowned_goods", "slime_growth"], height=(10, 11), form="nave", needs=["water_wheel"], lifts=["not_at_entrance"], max_doors=6, inside={"guards": between(1, 3), "mobs": DROWNED, "theme": "slop_poi:storeroom"})
f.room("settling_basin", "ceremonial", ((13, 15), (13, 15)), ["water_bearer", "wall_lamp", "slime_growth"], height=(9, 11), form="round", needs=["water_bearer"], lifts=["not_at_entrance"], max_doors=5, inside={"theme": "slop_poi:armory"})
f.room("pump_room", "service", ((9, 11), (9, 12)), ["pump", "pipes", "valve", "drowned_goods"], height=(5, 5), form="cross", max_doors=5, inside={"guards": between(1, 2), "mobs": DROWNED, "theme": "slop_poi:workshop"}, **down)
f.room("still_room", "service", ((6, 8), (7, 9)), ["still_bench", "herb_racks", "hanging_lamp"], needs=["still_bench"], max_doors=3, count={"max": 3}, inside={"guards": between(1, 2), "mobs": WITCHES, "theme": "slop_poi:workshop"}, **down)
f.room("keepers_rest", "living", ((6, 8), (6, 9)), ["keepers_bunks", "slop_poi:crates", "hanging_lamp", "slime_growth"], max_doors=3, count={"max": 2}, inside={"guards": between(0, 2), "mobs": DROWNED, "theme": "slop_poi:barracks"})
f.room("intake", "treasure", ((15, 17), (15, 17)), ["great_still", "water_office", "herb_racks", "wall_lamp"], height=(10, 11), form="eight_sided", needs=["great_still", "water_office"], lifts=["not_at_entrance"], max_doors=2, inside={"theme": "slop_poi:armory"}, **down)


def pump_tower():
    """The tower over the stair, its dome of green copper, and the aqueduct: whole on one side, broken off on the other."""
    m = Model()
    brick = lambda x, y, z: "mud_bricks" if (x * 5 + y * 3 + z * 7) % 7 == 0 else "mossy_stone_bricks" if y < 3 and (x + z + y) % 5 == 0 else BRICK  # noqa: E731
    for x in range(-5, 6):
        for z in range(-5, 6):
            far = math.hypot(x, z)
            for y in range(13):
                if 4.4 <= far < 5.5:
                    gate = z > 0 and abs(x) <= 1 and y < 4
                    slit = y in (7, 8, 9) and (x == 0 or z == 0)
                    if not gate and not slit:
                        m.put(x, y, z, GREEN if y in (5, 12) else brick(x, y, z))
            for y in range(6):
                if 5.4 - y * y / 6 - 1.2 <= math.hypot(x, z) < 5.6 - y * y / 6:
                    m.put(x, 13 + y, z, GREEN if (x + z) % 3 else "waxed_weathered_cut_copper")
    m.box(0, 18, 0, 0, 19, 0, PIPE).put(0, 20, 0, "lightning_rod[facing=up]")
    for x in (-2, 2):
        m.box(x, 0, 5, x, 4, 5, "prismarine_wall")
    m.put(0, 4, 4, "lantern[hanging=true]")
    # The aqueduct. Water came from the left; on the right the last arch ends in the air.
    for x in [*range(-15, -4), *range(5, 13)]:
        pier = x in (-15, -14, -10, -9, 9, 10)
        ruined = x > 10
        for z in (-1, 0, 1):
            for y in range(12):
                arch = y < (8 if min(abs(x - p) for p in (-15, -14, -10, -9, -5, 5, 9, 10)) > 1 else 7)
                if pier or not arch:
                    if ruined and (y < 9 or (x * 3 + y + z) % 2 and x == 12):
                        continue
                    if y == 11 and z == 0:
                        continue
                    m.put(x, y, z, GREEN if y == 10 else brick(x, y, z))
    for x, z in ((12, 0), (13, 1), (13, -1), (14, 1)):
        m.put(x, 0, z, BRICK if x % 2 else "brick_slab[type=bottom]")
    return m.put(13, 1, 1, "mud_brick_slab[type=bottom]").put(15, 0, 0, "brick_slab[type=bottom]")


def pipe_heap():
    m = Model()
    m.box(0, 0, 0, 0, 0, 4, f"{PIPE}").box(1, 0, 1, 1, 0, 5, "waxed_weathered_copper").box(2, 0, 0, 2, 0, 3, PIPE).box(1, 1, 1, 1, 1, 4, PIPE)
    return m.put(3, 0, 1, "moss_carpet").put(3, 0, 4, f"{PIPE}_grate")


def dead_fish():
    """What the well gave before they stopped drinking from it."""
    m = Model()
    for x in range(-1, 2):
        for z in range(-1, 2):
            m.put(x, 0, z, "water_cauldron[level=3]" if x == z == 0 else "prismarine_wall" if x and z else SEA)
    for x in (-1, 1):
        m.box(x, 1, 0, x, 2, 0, "dark_oak_fence")
    m.box(-1, 3, -1, 1, 3, 1, f"{GREEN}_slab[type=bottom]")
    return m.put(2, 0, 1, "bone_block[axis=x]").put(3, 0, 1, "skeleton_skull[rotation=4]").put(2, 0, -1, "bucket" if False else "cauldron")


around = {
    "road": {"out": 9, "width": 3, "length": 20, "worn": 0.35, "blocks": [{"id": "minecraft:dirt_path", "weight": 4}, {"id": "minecraft:mud_bricks", "weight": 2}, {"id": "minecraft:coarse_dirt"}]},
    "things": [
        f.thing("pump_tower", pump_tower(), **{"from": "over", "out": between(0), "along": between(0)}),
        f.thing("city_well", dead_fish(), **{"from": "front", "out": between(4, 6), "along": between(-9, -7)}),
        f.thing("pipe_heap", pipe_heap(), **{"from": "front", "out": between(3, 5), "along": between(7, 9)}),
        f.thing("dead_tree", yards.dead_tree(9), **{"from": "back", "out": between(6, 9), "along": between(-9, 9)}),
        f.thing("cart", yards.cart([(0, 1, "cauldron"), (1, 1, "decorated_pot"), (2, 1, "cauldron")]), **{"from": "left", "out": between(9, 11), "along": between(6, 9)}),
    ]}
f.style("green_copper", {
    "wall": of(("bricks", 5), ("mud_bricks", 2)), "base": of((SEA, 3), ("prismarine", 1)), "trim": of(GREEN), "floor": of(("dark_prismarine", 3), (SEA, 2), ("moss_block", 1)),
    "roof": of("bricks"), "roof_stair": of("brick_stairs"), "roof_slab": of("brick_slab"), "support": of(PIPE), "accent": of(GREEN), "stair": of("dark_prismarine_stairs"),
    "wall_stair": of("brick_stairs"), "rail": of("brick_wall"), "foundation": of("bricks"), "path": of(("mud_bricks", 2), ("coarse_dirt", 1)), "window": of("iron_bars"),
    "chimney": of("bricks"), "light": of("lantern"), "wood": of("dark_oak_planks"), "stone": of("bricks"), "cloth": of("cyan_wool")},
    doors={}, roof_shapes=[{"id": "slop_poi:parapet"}], window_shapes=[{"id": "slop_poi:none"}], outside={"roof": {"belfry": False}, "around": around})
wet = f.history("still_poisoned", ["drowned", "witch"], ["slop_poi:themes/storeroom"], light=1.0)
f.house("green_copper", ["valve_room", "wheel_hall", "settling_basin", "settling_basin", "pump_room", "still_room", "keepers_rest", "intake"], [("culvert", 4), ("pump_room", 1), ("still_room", 1), ("keepers_rest", 1)], histories=[wet], land="open_land",
        wide=(61, 63), high=(31, 31), route=(8, 11), branches=(4, 8), loops=(1, 4), down=(3, 3), secrets=(0, 1), count=(18, 22), max_mobs=45, depth=(6, 18), storey=6, max_open=0.45, max_fluid=0.1, galleries=True, way_out=True,
        shape={"branch_from": "anywhere", "branch_length": between(1, 4), "doors": 4}, rules=[{"rooms": [f.id("intake")], "requires": [{"end_of_main_route": True}]}],
        key=illagers.key("Water Warden's Key", "Green with age. It smells of almonds.", chest=2, guard=1))
