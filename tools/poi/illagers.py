"""Rooms of illagers at work, for any family. Each piece of furniture comes from something they do there.

Oak, stone bricks, red wool and lanterns take the style's wood, stone, cloth and light; everything else stays as drawn.
"""

from poi_kit import between, bed, chair, v

PLANK, TOP, LOW = "oak_planks", "oak_slab[type=top]", "oak_slab[type=bottom]"
POST, BEAM = "stripped_oak_log[axis=y]", "stripped_oak_log[axis=x]"
CANDLE, CANDLES = "candle[lit=true]", "candle[candles=3,lit=true]"
BARS = "iron_bars[east=true,west=true]"
CHEST = "chest[facing=south]"
CRATE, CASK = "barrel[facing=up]", "barrel[facing=south]"
SPEAR, SHAFT = "lightning_rod[facing=up]", "chain[axis=y]"
HOOK = "tripwire_hook[facing=south,attached=false]"
STOOL = "oak_stairs[facing=east,half=top]"


def lamp(f):
    """One lantern on a short chain."""
    return f.piece("lamp", "ceiling", v({"c": SHAFT, "l": "lantern[hanging=true]"}, ["l"], ["c"]), light=True)


def gate_hall(f):
    """Hold the way in: whoever comes through the door looks at two loopholes, with a step behind them to shoot from.

    Put it right behind the entrance, not in its place: the engine keeps guards out of the room one enters by.
    """
    # The lowest course is mud that the door lets in, the rest is planks.
    f.piece("mantlet", "wall",
            v({"o": POST, "m": "packed_mud", "b": BEAM, "s": LOW},
              [".....", ".sss.", "omomo"], [".....", ".....", "o.o.o"], [".....", ".....", "bbbbb"]),
            v({"o": POST, "m": "packed_mud", "b": BEAM, "s": LOW},
              ["....", ".ss.", "ommo"], ["....", "....", "o..o"], ["....", "....", "bbbb"]))
    f.piece("bolt_store", "wall",
            v({"h": "fletching_table", "c": CASK, "s": SHAFT, "a": SPEAR, "l": "lantern"},
              ["sshc"], ["aa.l"]),
            v({"h": "fletching_table", "l": "lantern"}, ["h"], ["l"]))
    return f.room("gate_hall", "defense", (7, 7), ["mantlet", "slop_poi:alarm_bell", "bolt_store", "lamp"],
                  inside={"guards": between(2), "loot": [{"id": "slop_poi:chests/barracks"}]})


def porch(f):
    """Knock, wait, leave the wet things: a small room that only leads on."""
    return f.room("porch", "entrance", (3, 5), ["slop_poi:waiting_bench", "lamp"])


def guardroom(f, name="guardroom", size=(5, 7), **more):
    """Wait for the next watch: a game on the table, a fire to dry by, and one weapon already out of the rack."""
    f.piece("duty_table", "middle",
            # Two still play. The third stood up so fast that the stool lies on its side.
            v({"w": chair("west"), "e": chair("east"), "t": TOP, "x": STOOL, "c": CANDLES, "d": "stone_button[face=floor,facing=north]",
               "g": "stone_button[face=floor,facing=east]", "u": "flower_pot"},
              ["wte", "wt.", ".tx"], [".c.", ".d.", ".u."]),
            v({"w": chair("west"), "e": chair("east"), "t": TOP, "c": CANDLES, "d": "stone_button[face=floor,facing=north]"},
              ["wte", ".t."], [".c.", ".d."]),
            v({"t": TOP, "e": chair("east"), "c": CANDLE}, ["te"], ["c."]))
    f.piece("watch_fire", "wall",
            v({"b": "stone_bricks", "f": "campfire[facing=south,lit=true]", "s": "stone_brick_stairs[facing=north,half=top]",
               "w": "oak_log[axis=z]", "k": "water_cauldron[level=3]"},
              ["wbfbk"], ["wb.b."], [".sbs."]),
            v({"f": "campfire[facing=south,lit=true]", "w": "oak_log[axis=z]"}, ["wf"]),
            v({"f": "campfire[facing=south,lit=true]"}, ["f"]))
    f.piece("arms_rack", "wall",
            v({"o": POST, "r": SHAFT, "a": SPEAR, "b": BEAM}, ["orr.ro"], ["oaa.ao"], ["bbbbbb"]),
            v({"o": POST, "r": SHAFT, "a": SPEAR, "b": BEAM}, ["or.ro"], ["oa.ao"], ["bbbbb"]),
            v({"r": SHAFT, "a": SPEAR}, ["r"], ["a"]))
    f.piece("bunk", "wall",
            v({"h": bed("head"), "f": bed("foot"), "c": CHEST, "p": "oak_fence", "s": LOW},
              ["hc", "f."]),
            v({"h": bed("head"), "f": bed("foot")}, ["h", "f"]), count=(1, 2))
    return f.room(name, "defense", size, ["duty_table", "arms_rack", "watch_fire", "bunk", "lamp"], **{
        "inside": {"guards": between(1, 2), "loot": [{"id": "slop_poi:chests/barracks"}]}, **more})


def cell_block(f, name="cell_block", size=(5, 7), **more):
    """Keep people until somebody pays: one cell of straw, one that is paid for, and the keys across from them."""
    f.piece("cells", "wall",
            # Left: straw, a bucket, a chain. Right: a real bed, a rug and a candle, and the way out stands open.
            v({"p": "stone_bricks", "h": "hay_block[axis=z]", "k": "cauldron", "c": SHAFT, "B": bed("head"), "F": bed("foot"),
               "n": CRATE, "l": CANDLE, "r": "red_carpet", "i": BARS,
               "x": "skeleton_skull[rotation=2]"},
              ["phkpBnp", "phhpFrp", "piipi.p"],
              ["p.cp.lp", "px.p..p", "piipi.p"],
              ["p.cp..p", "p..p..p", "piipiip"],
              [".......", ".......", "ppppppp"]),
            v({"p": "stone_bricks", "h": "hay_block[axis=z]", "k": "cauldron", "c": SHAFT, "i": BARS,
               "x": "skeleton_skull[rotation=2]"},
              ["phkp", "piip"], ["p.cp", "piip"], ["p.cp", "piip"]),
            v({"h": "hay_block[axis=z]", "i": BARS}, ["h", "i"], [".", "i"], [".", "i"]))
    f.piece("key_desk", "wall",
            # Four hooks, three keys' worth of wear: the second is empty.
            v({"t": TOP, "d": CASK, "n": HOOK, "l": "lantern", "s": chair("south"), "u": "flower_pot"},
              ["dttd", "..s."], ["l.u.", "...."], [".nnn", "...."]),
            v({"d": CASK, "n": HOOK, "l": "lantern"}, ["dd"], ["l."], [".n"]))
    return f.room(name, "prison", size, ["cells", "key_desk", "slop_poi:buckets", "lamp"], **{
        "inside": {"guards": between(1), "loot": [{"id": "slop_poi:chests/barracks"}]}, **more})
