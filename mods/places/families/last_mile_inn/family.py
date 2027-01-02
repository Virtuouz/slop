"""The Inn at the Last Mile: a fire, thirty chairs, and one door upstairs that stays shut. The innkeeper has the key and a price."""

import illagers
import yards
from illagers import BEAM, CANDLE, CASK, CHEST, CRATE, POST, TOP
from poi_kit import Family, Model, bed, between, chair, filled, of, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
# The innkeeper stands behind it, between the casks and the bell, and sells the key of number nine.
f.piece("counter", "wall",
        v({"d": CASK, "s": "bookshelf", "t": TOP, "o": POST, "B": BEAM, "b": "bell[attachment=floor,facing=south]", "l": "lantern", "u": "flower_pot", "G": "captive south minecraft:villager",
           "p": "decorated_pot[facing=south]"},
          ["dddddd.", "...G...", "ottttto"], ["dd.d.d.", ".......", "ob.u.lo"], ["p.p..p.", ".......", "o.....o"], [".......", ".......", "BBBBBBB"]),
        v({"d": CASK, "t": TOP, "b": "bell[attachment=floor,facing=south]", "G": "captive south minecraft:villager"}, ["ddd", ".G.", "ttt"], ["d.d", "...", "b.."]),
        v({"d": CASK, "b": "bell[attachment=floor,facing=south]"}, ["d"], ["b"]), keep=True)
f.piece("great_fire", "wall",
        v({"b": "stone_bricks", "f": "campfire[facing=south,lit=true]", "s": "stone_brick_stairs[facing=north,half=top]", "k": "cauldron", "w": "oak_log[axis=z]", "p": "decorated_pot[facing=south]"},
          ["bbfbbw"], ["bb.bbw"], [".sbs.."], [".pbp.."]),
        v({"b": "stone_bricks", "f": "campfire[facing=south,lit=true]"}, ["bfb"], ["b.b"], ["bbb"]))
f.piece("table", "middle",
        v({"t": TOP, "e": chair("east"), "w": chair("west"), "n": chair("north"), "s": chair("south"), "c": CANDLE, "b": "cake[bites=2]", "u": "flower_pot"}, [".ss.", "wtte", ".nn."], ["....", ".cu.", "...."]),
        v({"t": TOP, "e": chair("east"), "w": chair("west"), "c": CANDLE}, ["wte"], [".c."]), count=(2, 3))
f.room("taproom", "ceremonial", ((8, 10), (8, 11)), ["counter", "great_fire", "table", "lamp"], height=(5, 6), needs=["counter"], max_doors=4, lifts=["not_at_entrance"], inside={"guards": between(2, 3), "theme": "slop_poi:kitchen"})
illagers.kitchen(f, name="inn_kitchen", size=(5, 6), prefers=[{"floor": {"max": 0}, "weight": 6}])
# A guest's room: everything in pairs but the boots.
GUEST = {"h": bed("head"), "f": bed("foot"), "t": TOP, "c": CANDLE, "x": CHEST, "s": "bookshelf", "r": "red_carpet"}
f.piece("guest_bed", "wall", v(GUEST, ["thx", ".fr"], ["c..", "..."]), v(GUEST, ["hx", "f."]))
f.piece("washstand", "wall", v({"k": "water_cauldron[level=2]", "t": TOP, "u": "flower_pot", "g": "gray_stained_glass_pane"}, ["tk"], ["u."]), v({"k": "water_cauldron[level=2]"}, ["k"]))
f.room("guest_room", "living", (4, 5), ["guest_bed", "washstand", "lamp"], count={"min": 2}, prefers=[{"floor": {"min": 1}, "weight": 6}], inside={"theme": "slop_poi:storeroom"})
# Number nine. He left everything packed, the bed unused, and a year of letters under the door.
illagers.war_chest(f, "strongbox")
f.piece("packed_trunks", "wall", v({"x": CHEST, "c": CRATE, "d": CASK, "b": "brown_carpet"}, ["cxd"], ["b.b"]), v({"x": CHEST}, ["x"]), fill=[filled("barrel", "study", most=2)])
f.piece("letters", "floor", v({"p": "white_carpet"}, ["pp", ".p"]), v({"p": "white_carpet"}, ["p"]))
f.room("number_nine", "living", (4, 6), ["guest_bed", "strongbox", "packed_trunks", "letters"], needs=["strongbox"], lifts=["not_a_way_to_public"],
       requires=[{"floor": {"min": 1}}, {"behind_lock": True}], inside={"guards": between(0), "theme": "slop_poi:study"})
f.piece("boots", "wall", v({"t": TOP, "b": "brown_carpet", "o": POST, "h": "tripwire_hook[facing=south,attached=false]", "B": BEAM}, ["ottto"], ["ohhho"], ["BBBBB"]), v({"t": TOP}, ["tt"]))
f.room("boot_hall", "entrance", (4, 6), ["boots", "slop_poi:waiting_bench", "lamp"])


def sign():
    """A beam over the road with a mug on chains, and a lamp at each side."""
    m = Model().box(0, 0, 0, 0, 7, 0, "stripped_spruce_log[axis=y]").put(0, 0, -1, "cobblestone").put(0, 0, 1, "cobblestone").put(0, 1, 1, "cobblestone_wall")
    m.box(0, 7, 1, 0, 7, 6, "stripped_spruce_log[axis=z]").put(0, 6, 1, "spruce_stairs[facing=north,half=top]").put(0, 8, 0, "lantern")
    for z in (3, 5):
        m.put(0, 6, z, "chain[axis=y]")
    m.box(0, 3, 3, 0, 5, 5, "honeycomb_block").box(0, 5, 3, 0, 5, 5, "white_wool").put(0, 4, 6, "spruce_fence").put(0, 3, 6, "spruce_fence")
    return m.put(0, 6, 6, "lantern[hanging=true]")


around = {
    "road": {"out": 6, "width": 4, "length": 30, "worn": 0.05, "blocks": [{"id": "minecraft:cobblestone", "weight": 1}, {"id": "minecraft:dirt_path", "weight": 3}]},
    "things": [
        f.thing("sign", sign(), **{"from": "front", "out": between(4), "along": between(-7, -5)}),
        f.thing("trough", yards.trough(), **{"from": "left", "out": between(2, 3), "along": between(-3, 3), "turn": 1}),
        f.thing("coach", yards.cart([(0, 1, CRATE), (2, 2, "hay_block[axis=z]")]), **{"from": "front", "out": between(2, 3), "along": between(6, 9)}),
        f.thing("coach_2", yards.cart(broken=True), **{"from": "left", "out": between(6, 8), "along": between(-4, 4)}),
        f.thing("well", yards.well(), **{"from": "right", "out": between(3, 5), "along": between(-3, 3)}),
        f.thing("garden", yards.plot(8, 6, seed=3), **{"from": "back", "out": between(3, 4), "along": between(-5, 5), "drape": True}),
        f.thing("wood", yards.wood_pile(5, "spruce"), **{"from": "back", "out": between(2), "along": between(-8, 8), "turn": 2}),
        f.thing("lamp_left", yards.lamp_post(), **{"from": "road", "out": between(-3), "along": between(-11, -10), "drape": True}),
        f.thing("lamp_right", yards.lamp_post(), **{"from": "road", "out": between(-3), "along": between(10, 11), "drape": True}),
        f.thing("tree", *[yards.tree(s, "oak", 8) for s in (31, 32, 33)], **{"from": "right", "out": between(8, 11), "along": between(-8, 8)}),
    ]}
f.style("warm_inn", {
    "wall": of("white_terracotta"), "base": of("cobblestone"), "trim": of("spruce_log"), "floor": of("spruce_planks"),
    "roof": of("bricks"), "roof_stair": of("brick_stairs"), "roof_slab": of("brick_slab"), "support": of("spruce_log"), "accent": of("stripped_spruce_log"),
    "wall_stair": of("cobblestone_stairs"), "rail": of("spruce_fence"), "foundation": of("cobblestone"), "path": of(("cobblestone", 1), ("dirt_path", 2)),
    "window": of("yellow_stained_glass_pane"), "shutter": of("spruce_trapdoor"), "chimney": of("cobblestone"), "light": of("lantern"), "wood": of("spruce_planks"),
    "stone": of("stone_bricks"), "cloth": of("red_wool")},
    doors={}, roof_shapes=[{"id": "slop_poi:steep"}], window_shapes=[{"id": "slop_poi:shutter"}],
    outside={"walls": {"base": 2, "support": "slop_poi:timber", "spacing": 3, "cornice": "slop_poi:none"}, "sod": True, "roof": {"pitch": 2, "belfry": False}, "around": around})
guests = f.history("open_house", ["villager"], ["slop_poi:themes/kitchen"])
f.house("warm_inn", ["boot_hall", "taproom", "inn_kitchen", "guest_room", "guest_room", "number_nine"], histories=[guests], land="dry_land", wide=(19, 29), high=(18, 30),
        route=(3, 4), branches=(1, 3), up=(1, 1), locks=(1, 1), count=(6, 7), max_mobs=6, rules=[{"rooms": [f.id("taproom")], "requires": [{"rooms_from_entrance": {"max": 1}}]}],
        key=illagers.key("Key to Number Nine", "Paid until the thaw.", captive=8, chest=1))
