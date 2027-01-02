"""The Lodge of Turned Heads: antlers over the door, and in the hall every trophy with its face to the wall."""

import illagers
import yards
from illagers import BEAM, CANDLE, CASK, CHEST, CRATE, POST, TOP
from poi_kit import Family, Model, bed, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
# Boards on the wall with what he shot. A head on its board looks into the room; these look at the wall. The broad board is bare.
f.piece("empty_mount", "wall",
        v({"b": "dark_oak_trapdoor[facing=south,half=bottom,open=true]", "h": "tripwire_hook[facing=south,attached=false]", "o": POST, "B": BEAM, "c": CANDLE, "t": TOP},
          ["ottto"], ["o.c.o"], ["obbbo"], ["BBBBB"]),
        v({"b": "dark_oak_trapdoor[facing=south,half=bottom,open=true]"}, ["..."], ["..."], ["bbb"]),
        v({"b": "dark_oak_trapdoor[facing=south,half=bottom,open=true]"}, ["."], ["b"]), keep=True)
f.piece("turned_heads", "wall",
        v({"p": "carved_pumpkin[facing=north]", "s": "skeleton_skull[rotation=0]", "b": "bone_block[axis=x]", "o": "stripped_oak_log[axis=y]", "t": TOP, "d": CASK, "B": BEAM},
          ["dt.td"], [".s.s."], ["p.b.p"], ["BBBBB"]),
        v({"p": "carved_pumpkin[facing=north]"}, ["..."], ["..."], ["p.p"]), count=(2, 3))
f.piece("his_chair", "middle",
        v({"c": chair("north"), "t": TOP, "g": "brown_carpet", "l": "lantern", "k": "flower_pot"}, [".g.", "gcg", "tgt"], ["...", "...", "l.k"]),
        v({"c": chair("north")}, ["c"]))
f.piece("long_fire", "wall",
        v({"b": "stone_bricks", "f": "campfire[facing=south,lit=true]", "s": "stone_brick_stairs[facing=north,half=top]", "w": "oak_log[axis=z]"},
          ["wbfbw"], [".b.b."], [".bsb."], ["..b.."]),
        v({"f": "campfire[facing=south,lit=true]", "b": "stone_bricks"}, ["bfb"], ["bbb"]))
f.room("trophy_hall", "ceremonial", ((7, 9), (9, 11)), ["empty_mount", "long_fire", "turned_heads", "his_chair", "lamp"], height=(6, 7), needs=["empty_mount", "turned_heads"], lifts=["not_at_entrance"],
       inside={"theme": "slop_poi:barracks"})
f.piece("muddy_rack", "wall",
        v({"o": POST, "B": BEAM, "h": "tripwire_hook[facing=south,attached=false]", "t": TOP, "c": CRATE, "a": "target"}, ["ottca"], ["oh.ho"], ["BBBBB"]),
        v({"c": CRATE, "a": "target"}, ["ca"]))
f.room("boot_room", "entrance", (4, 6), ["muddy_rack", "slop_poi:sacks", "lamp"])
f.piece("skinning_table", "wall",
        v({"t": TOP, "l": "red_carpet", "k": "cauldron", "b": "bone_block[axis=x]", "B": BEAM, "c": "chain[axis=y]", "w": "brown_wool", "x": CHEST}, ["ttkbx"], ["l...."], ["c.cw."], ["BBBBB"]),
        v({"t": TOP, "k": "cauldron"}, ["tk"]))
f.room("skinning_room", "service", (5, 6), ["skinning_table", "slop_poi:meat_hook", "slop_poi:buckets", "lamp"], inside={"theme": "slop_poi:storeroom"})
# He slept with a chest before the door, on the inside.
f.piece("barred_bed", "corner", v({"h": bed("head"), "f": bed("foot"), "x": CHEST, "s": "bookshelf", "c": CANDLE, "t": TOP}, ["hst", "f..", "..."], ["..c", "...", "..."]), v({"h": bed("head"), "f": bed("foot")}, ["h", "f"]))
f.piece("against_the_door", "floor", v({"x": CHEST, "c": CRATE}, ["cx"], ["c."]), v({"c": CRATE}, ["c"]))
f.room("bedchamber", "living", (4, 6), ["barred_bed", "against_the_door", "slop_poi:wardrobe", "lamp"], inside={"theme": "slop_poi:study"})


def antlers():
    """Two antlers of bone that cross over the path, each with four points."""
    m = Model()
    for side in (-1, 1):
        stem = [(5, 0), (5, 1), (5, 2), (5, 3), (4, 4), (4, 5), (3, 6), (3, 7), (2, 8), (1, 9), (0, 10), (-1, 11)]
        for x, y in stem:
            m.put(side * x, y, 0, "bone_block[axis=y]")
        for x, y, long in ((5, 3, 3), (4, 5, 3), (3, 7, 3), (1, 9, 2)):
            for i in range(1, long + 1):
                m.put(side * (x + i), y + i - 1 + (i > 1), 0, "bone_block[axis=y]" if i < long else "quartz_pillar[axis=y]")
        m.put(side * 5, 0, 1, "cobblestone").put(side * 5, 0, -1, "cobblestone").put(side * 6, 0, 0, "cobblestone").put(side * 5, 2, 1, "lantern")
        m.put(side * 5, 1, 1, "cobblestone_wall")
    return m


around = {"things": [
    f.thing("antlers", antlers(), **{"from": "front", "out": between(5, 6), "along": between(0)}),
    f.thing("hides", Model().box(0, 0, 0, 0, 2, 0, "spruce_log[axis=y]").box(4, 0, 0, 4, 2, 0, "spruce_log[axis=y]").box(0, 3, 0, 4, 3, 0, "spruce_log[axis=x]").box(1, 1, 0, 3, 2, 0, "brown_wool"), **{"from": "right", "out": between(2, 4), "along": between(-4, 3), "turn": 1}),
    f.thing("wood", yards.wood_pile(6, "spruce"), **{"from": "left", "out": between(2), "along": between(-4, 4), "turn": 3}),
    f.thing("butts", yards.dummies(3), **{"from": "back", "out": between(8, 10), "along": between(-5, 5)}),
    f.thing("sled", Model().box(0, 0, 0, 1, 0, 4, "spruce_slab[type=bottom]").put(0, 1, 3, "bone_block[axis=z]").put(1, 1, 2, "brown_wool"), **{"from": "front", "out": between(2, 3), "along": between(6, 8)}),
    *[f.thing(f"spruce_{i}", *[yards.spruce(s + i, h) for s, h in ((51, 13), (61, 15))], **{"from": side, "out": between(5, 11), "along": between(-9, 9)}) for i, side in enumerate(("left", "right", "back", "back"))],
]}
f.style("log_lodge", {
    "wall": of("spruce_log"), "base": of("cobblestone"), "trim": of("stripped_spruce_log"), "floor": of("spruce_planks"),
    "roof": of("mossy_cobblestone"), "roof_stair": of("mossy_cobblestone_stairs"), "roof_slab": of("mossy_cobblestone_slab"), "support": of("stripped_spruce_log"),
    "accent": of("bone_block"), "wall_stair": of("cobblestone_stairs"), "rail": of("spruce_fence"), "foundation": of("cobblestone"), "path": of(("coarse_dirt", 1), ("dirt_path", 2)),
    "window": of("glass_pane"), "shutter": of("spruce_trapdoor"), "chimney": of("cobblestone"), "light": of("lantern"), "wood": of("spruce_planks"), "stone": of("cobblestone"),
    "cloth": of("brown_wool")},
    roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:shutter"}],
    outside={"walls": {"base": 2, "support": "slop_poi:none", "cornice": "slop_poi:none"}, "roof": {"pitch": 2, "overhang": 2, "belfry": False}, "around": around})
gone = f.history("gone_hunting", [], ["slop_poi:themes/barracks"])
f.house("log_lodge", ["boot_room", "trophy_hall", "skinning_room", "bedchamber"], histories=[gone], land="cold_land", wide=(21, 29), high=(14, 26), route=(3, 3), branches=(1, 1), count=(4, 4),
        rules=[{"rooms": [f.id("trophy_hall")], "requires": [{"main_route": True}]}])
