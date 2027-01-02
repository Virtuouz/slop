"""The Weavers' Prospect: rough caves and crawlways that gold diggers broke into, and what was spinning in there."""

import illagers
import random
import yards
from illagers import BEAM, CANDLE, CASK, CHEST, CRATE, POST, TOP
from poi_kit import Family, Model, between, filled, of, trial, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
SPAWNER = "trial_spawner[ominous=false,trial_spawner_state=inactive]"
WEB, WOOL = "cobweb", "white_wool"

KEY = f.key_loot()
f.trial("nest", [("spider", 2), "cave_spider"], [("slop_poi:themes/workshop", 3), (KEY, 1)], total=6, at_once=3)
f.trial("brood", [("cave_spider", 3), "spider"], [(KEY, 1)], total=10, at_once=4, pause=60)

# Light that nobody lit.
f.piece("glow_roots", "ceiling", v({"g": "shroomlight", "r": "hanging_roots", "v": "cave_vines[berries=true]"}, ["rv", ".r"], ["rg", "vr"]), v({"v": "cave_vines[berries=true]"}, ["v"]), light=True, count=(1, 3))
f.piece("ceiling_webs", "ceiling", v({"w": WEB, "s": WOOL, "c": "chain[axis=y]"}, [".w.", "w.w", "..."], ["ww.", "wsw", ".ww"]), v({"w": WEB}, ["w"]), count=(1, 3))
# Someone hangs here, feet up. What he had on him is still with him.
f.piece("cocoon", "floor",
        v({"s": WOOL, "b": CRATE, "w": WEB, "B": "bone_block[axis=y]"}, ["b.", "s."], ["sw", "s."], ["s.", ".."]),
        v({"s": WOOL, "b": CRATE, "w": WEB}, ["bw"], ["s."]), count=(1, 2), fill=[filled("barrel", "workshop")])
f.piece("old_bones", "floor", v({"b": "bone_block[axis=x]", "k": "skeleton_skull[rotation=3]", "w": WEB}, ["kb.", ".bw"]), v({"k": "skeleton_skull[rotation=3]"}, ["k"]), count=(1, 2))
f.piece("drip", "floor", v({"d": "dripstone_block", "m": "moss_carpet", "p": "pointed_dripstone[thickness=tip,vertical_direction=up]", "f": "pointed_dripstone[thickness=frustum,vertical_direction=up]"}, ["md", ".d"], [".f", ".p"], [".p", ".."]),
        v({"d": "dripstone_block", "p": "pointed_dripstone[thickness=tip,vertical_direction=up]"}, ["d"], ["p"]), count=(1, 2))
f.piece("drip_above", "ceiling", v({"d": "dripstone_block", "p": "pointed_dripstone[thickness=tip,vertical_direction=down]", "f": "pointed_dripstone[thickness=frustum,vertical_direction=down]", "t": "pointed_dripstone[thickness=tip,vertical_direction=down]"}, ["t..", "...", "..."], ["f.t", ".t.", "..."], ["dd.", ".dd", "..."]),
        v({"d": "dripstone_block", "t": "pointed_dripstone[thickness=tip,vertical_direction=down]"}, ["t"], ["d"]), count=(2, 4))
# Still water in a rim of lime. It has never been drunk from.
f.piece("pool", "middle", v({"c": "calcite", "d": "dripstone_block", "w": "water", "s": "sea_lantern", "p": "pointed_dripstone[thickness=tip,vertical_direction=up]", "m": "moss_carpet"},
                            [".ccdc..", "cwwwwc.", "cwwswdc", "dwwwwwc", ".cwwwc.", "..cdc.."], ["...p...", "m......", ".....p.", ".......", "......m", "..m...."]),
        v({"c": "calcite", "w": "water"}, [".cc.", "cwwc", "cwwc", ".cc."]), light=True, keep=True)
f.piece("mushrooms", "floor", v({"m": "moss_block", "r": "red_mushroom", "b": "brown_mushroom", "c": "moss_carpet"}, ["cmc", "mc."], [".b.", "r.."]), v({"b": "moss_carpet", "r": "brown_mushroom"}, ["br"]), count=(1, 3))
f.piece("great_mushroom", "middle", v({"s": "mushroom_stem", "c": "red_mushroom_block", "m": "moss_block"}, [".....", ".mm..", ".ms..", ".....", "....."], [".....", ".....", "..s..", ".....", "....."], [".ccc.", "c...c", "c.s.c", "c...c", ".ccc."], [".....", ".ccc.", ".ccc.", ".ccc.", "....."]), v({"m": "moss_block", "b": "brown_mushroom"}, ["m"], ["b"]))


def sacs(name, who, wide):
    """A ring of egg sacs on a mound of web. In the middle one something moves."""
    d = {"S": SPAWNER, "s": WOOL, "w": WEB, "m": "moss_block"}
    big = v(d, ["..s....", ".....s.", "s.mwm..", "..wSw..", "..mwm.s", ".s.....", "....s.."], ["..s....", ".......", ".......", ".......", "......s", ".s.....", "......."])
    small = v(d, [".s..", "..w.", ".wSw"[:4], "s.w."])
    return f.piece(name, "middle", *([big] if wide else []), small, v(d, ["S"]), fill=[trial(who)], keep=True)


sacs("nest", "nest", False)
sacs("brood", "brood", True)

# The four who came for gold.
f.piece("tents", "wall",
        v({"o": "stripped_spruce_log[axis=y]", "b": "stripped_spruce_log[axis=x]", "g": "gray_wool", "h": "brown_bed[facing=north,part=head,occupied=false]", "f": "brown_bed[facing=north,part=foot,occupied=false]", "s": WOOL, "w": WEB, "x": CHEST},
          ["ghgsg", ".f.sx", "....."], ["g...g", ".....", "....."], ["ggggg", "....w", "....."]),
        v({"x": CHEST, "s": WOOL}, ["xs"]))
f.piece("claim_board", "wall", v({"o": POST, "s": "spruce_wall_sign[facing=south]", "B": BEAM, "t": TOP, "c": CANDLE, "d": CASK}, ["otdo"], ["oc.o"], ["BBBB"]), v({"d": CASK}, ["d"]), fill=[filled("barrel", "storeroom")])
f.piece("dead_fire", "middle", v({"c": "campfire[lit=false]", "l": "stripped_spruce_log[axis=x]", "z": "stripped_spruce_log[axis=z]"}, [".ll", "z..", "z.c"]), v({"c": "campfire[lit=false]"}, ["c"]))
f.piece("gold_seam", "wall", v({"r": "raw_gold_block", "g": "gold_ore", "s": "calcite", "l": "ladder[facing=south]", "d": "cobbled_deepslate"}, ["dgsrg", "...d."], ["sgrgd", "....."], [".sgd.", "....."]), v({"g": "gold_ore"}, ["gg"]), count=(1, 2))
f.piece("timber", "wall", v({"o": POST, "B": BEAM}, ["o..o"], ["o..o"], ["BBBB"]), v({"o": POST}, ["o"], ["o"]), count=(1, 2))
illagers.war_chest(f, "assay_chest")

CAVE = ["glow_roots", "ceiling_webs", "old_bones", "drip"]
SPIDERS = [{"id": "minecraft:spider", "weight": 3}, {"id": "minecraft:cave_spider", "weight": 2}]
f.room("dig_mouth", "entrance", ((7, 8), (7, 9)), ["timber", "slop_poi:crates", "claim_board", "lamp"], max_doors=3)
f.room("prospectors_camp", "living", ((8, 10), (8, 11)), ["tents", "dead_fire", "slop_poi:crates", "lamp"], form="round", needs=["tents"], inside={"theme": "slop_poi:storeroom"})
f.room("crawlway", "passage", ((3, 4), (7, 13)), ["ceiling_webs", "glow_roots"], height=(4, 4), max_doors=4, count={"max": 5}, inside={"guards": between(0, 1), "mobs": SPIDERS})
f.room("web_den", "service", ((8, 11), (8, 12)), ["cocoon", "nest", *CAVE], form="cave", needs=["nest"], max_doors=4, count={"max": 3}, inside={"theme": "slop_poi:workshop"})
f.room("hanging_larder", "storage", ((7, 10), (7, 11)), ["cocoon", *CAVE], form="cave", max_doors=3, count={"max": 3}, inside={"guards": between(1, 2), "mobs": SPIDERS, "theme": "slop_poi:storeroom"})
f.room("drip_hall", "ceremonial", ((13, 17), (15, 19)), ["pool", "gold_seam", "drip", "mushrooms", "cocoon", "glow_roots", "drip_above"], height=(9, 11), form="cave", lifts=["not_at_entrance"], max_doors=5, inside={"guards": between(2, 3), "mobs": SPIDERS})
f.room("mushroom_cave", "living", ((7, 10), (7, 11)), ["great_mushroom", "mushrooms", "glow_roots", "drip"], form="cave", max_doors=3, count={"max": 2})
f.room("seam", "service", ((7, 9), (7, 10)), ["gold_seam", "timber", "old_bones", "lamp"], form="cave", needs=["gold_seam"], max_doors=3, count={"max": 3}, inside={"guards": between(0, 2), "mobs": SPIDERS, "theme": "slop_poi:workshop"})
f.room("brood_pit", "treasure", ((15, 17), (15, 17)), ["assay_chest", "brood", "cocoon", "glow_roots", "ceiling_webs", "old_bones", "drip_above"], height=(9, 11), form="round", needs=["brood", "assay_chest"], lifts=["not_at_entrance"], max_doors=2, inside={"theme": "slop_poi:workshop"})


def mouth():
    """A heap of spoil and boulders with one dark hole in it, three legs of a winch over the top, and web over everything that stood still."""
    r, m = random.Random(7), Model()
    for x in range(15):
        for z in range(15):
            dx, dz = x - 7, z - 7
            far = (dx * dx * 1.0 + dz * dz * 1.15) ** 0.5
            high = int(round(6.6 - 0.11 * far * far + r.uniform(-0.8, 0.8)))
            inner = max(abs(dx), abs(dz)) <= 2
            way = abs(dx) <= 1 and dz > 0
            for y in range(max(0, high)):
                if inner and y < 4 or way and y < 3:
                    continue
                m.put(x, y, z, r.choice(["cobbled_deepslate", "tuff", "stone", "andesite", "coarse_dirt", "mossy_cobblestone"] if y < high - 1 else ["tuff", "cobblestone", "mossy_cobblestone", "moss_block"]))
    # Props in the hole.
    for z in (9, 12):
        m.box(5, 0, z, 5, 2, z, "stripped_spruce_log[axis=y]").box(9, 0, z, 9, 2, z, "stripped_spruce_log[axis=y]").box(5, 3, z, 9, 3, z, "stripped_spruce_log[axis=x]")
    m.put(6, 2, 12, "lantern[hanging=true]").put(8, 2, 9, WEB).put(5, 2, 10, WEB)
    # Three legs that lean against each other, with the wheel between them.
    for y in range(15):
        t = (14 - y) / 14
        for ex, ez in ((-6, 3), (6, 3), (0, -7)):
            m.put(7 + round(ex * t), y, 7 + round(ez * t), "spruce_log[axis=y]")
    m.box(7, 7, 7, 7, 12, 7, "chain[axis=y]").put(7, 6, 7, "cauldron").put(7, 13, 7, "grindstone[face=ceiling,facing=east]")
    for x, y, z in ((6, 12, 7), (8, 12, 7), (7, 12, 6), (8, 11, 8), (6, 11, 8), (5, 9, 8), (9, 10, 8), (6, 10, 7), (8, 9, 7), (7, 10, 5), (9, 9, 7), (5, 10, 8), (7, 11, 8), (4, 7, 8), (10, 8, 8), (10, 7, 9)):
        m.put(x, y, z, WEB)
    return m.box(6, 9, 8, 6, 10, 8, WOOL).put(8, 10, 7, WOOL)


def tent(spun):
    m = Model()
    for z in range(4):
        for x, y in ((0, 0), (1, 1), (2, 2), (3, 1), (4, 0)):
            m.put(x, y, z, "gray_wool" if not spun or (x + z) % 3 else WOOL)
    if spun:
        m.put(1, 0, 3, WEB).put(2, 0, 3, WOOL).put(2, 1, 3, WEB).put(3, 0, 3, WEB).put(5, 0, 2, WEB)
    else:
        m.put(2, 0, 1, "brown_bed[facing=north,part=head,occupied=false]").put(2, 0, 2, "brown_bed[facing=north,part=foot,occupied=false]")
    return m


around = {
    "road": {"out": 8, "width": 2, "length": 16, "worn": 0.45, "blocks": [{"id": f"minecraft:{b}", "weight": w} for b, w in yards.ROAD]},
    "things": [
        f.thing("mouth", mouth(), **{"from": "over", "out": between(0), "along": between(0)}),
        f.thing("tent", tent(False), **{"from": "left", "out": between(3, 5), "along": between(-3, 3)}),
        f.thing("tent_spun", tent(True), **{"from": "right", "out": between(3, 5), "along": between(-3, 3)}),
        f.thing("ore_cart", yards.cart([(0, 1, "raw_gold_block"), (1, 1, "cobbled_deepslate"), (2, 1, "cobbled_deepslate")]), **{"from": "front", "out": between(3, 4), "along": between(5, 7)}),
        f.thing("wood_pile", yards.wood_pile(4, "spruce"), **{"from": "back", "out": between(3, 5), "along": between(-5, 5)}),
        f.thing("cook_fire", yards.cook_fire(), **{"from": "front", "out": between(4, 5), "along": between(-9, -7)}),
    ]}
f.style("broken_rock", {
    "wall": of(("tuff", 4), ("stone", 2), ("andesite", 2), ("mossy_cobblestone", 1)), "base": of(("tuff", 2), ("cobbled_deepslate", 2)), "trim": of("stripped_spruce_log"), "floor": of(("packed_mud", 3), ("rooted_dirt", 2), ("moss_block", 1)),
    "roof": of(("tuff", 3), ("dripstone_block", 1)), "roof_stair": of("cobblestone_stairs"), "roof_slab": of("cobblestone_slab"), "support": of("stripped_spruce_log"), "accent": of("stripped_spruce_log"),
    "wall_stair": of("cobblestone_stairs"), "rail": of("cobblestone_wall"), "foundation": of("cobblestone"), "path": of(("coarse_dirt", 2), ("cobblestone", 1)), "window": of("iron_bars"),
    "chimney": of("cobblestone"), "light": of("lantern"), "wood": of("spruce_planks"), "stone": of("cobblestone"), "cloth": of("brown_wool")},
    doors={}, roof_shapes=[{"id": "slop_poi:parapet"}], window_shapes=[{"id": "slop_poi:none"}], outside={"roof": {"belfry": False}, "around": around})
spun = f.history("spun_over", ["spider", "cave_spider"], ["slop_poi:themes/workshop"], light=0.9)
f.house("broken_rock", ["dig_mouth", "prospectors_camp", "drip_hall", "web_den", "web_den", "brood_pit"], [("crawlway", 4), ("hanging_larder", 2), ("mushroom_cave", 2), ("seam", 2)], histories=[spun], land="high_land",
        wide=(47, 55), high=(25, 25), route=(6, 8), branches=(3, 6), loops=(1, 3), down=(2, 2), count=(13, 17), max_mobs=30, depth=(6, 18), storey=6, max_open=0.5, max_fluid=0.1, way_out=True,
        shape={"branch_from": "anywhere", "branch_length": between(1, 3), "doors": 4}, rules=[{"rooms": [f.id("brood_pit")], "requires": [{"end_of_main_route": True}]}],
        key=illagers.key("Assayer's Key", "He had it round his neck. He still has.", chest=2))
