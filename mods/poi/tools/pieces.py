#!/usr/bin/env python3
"""Writes the mod's furniture: a structure file for each variant and a piece file for each piece.

The structures are the same format a structure block saves. Layers go from the floor up, rows from
north (the back of the piece) to south, and '.' is nothing. Run from anywhere:
    python3 mods/poi/tools/pieces.py
"""

import gzip
import json
import struct
from pathlib import Path

DATA = Path(__file__).resolve().parent.parent / "src/main/resources/data/slop_poi"
DATA_VERSION = 3955  # 1.21.1

PIECES = {}


def piece(name, at, *variants, count=(1, 1), light=False):
    PIECES[name] = (at, variants, count, light)


def v(legend, *layers):
    return (legend, layers)


def chair(back):
    return f"oak_stairs[facing={back}]"


TOP = "oak_slab[type=top]"
CANDLES = "candle[candles=3,lit=true]"
CANDLE = "candle[lit=true]"
BLACK_CANDLES = "black_candle[candles=4,lit=true]"
SKULL = "skeleton_skull[rotation=0]"
BARREL = "barrel[facing=up]"
BARS = "iron_bars[east=true,west=true]"
CHEST = "chest[facing=south]"
BANNER = "red_wall_banner[facing=south]"
ROD = "lightning_rod[facing=up]"
CHAIN = "chain"
HUNG = "lantern[hanging=true]"


def bed(part, facing="north"):
    return f"red_bed[facing={facing},part={part}]"


# Loot and light.
piece("chest", "wall", v({"c": CHEST}, ["c"]))
piece("chandelier", "ceiling",
      v({"c": CHAIN, "l": HUNG, "b": BARS}, ["l.l"], ["bcb"]),
      v({"l": HUNG}, ["l"]), light=True)
piece("candle_stand", "corner",
      v({"w": "stone_brick_wall[up=true]", "c": CANDLES}, ["w"], ["c"]), light=True)
piece("cobweb", "ceiling", v({"w": "cobweb"}, ["w"]), count=(0, 1))

# What happened here. These lie on the floor, also in front of doors.
WIRE = "redstone_wire[east=side,west=side,north=none,south=none]"
WIRE_Z = "redstone_wire[east=none,west=none,north=side,south=side]"
DOT = "redstone_wire[east=none,west=none,north=none,south=none]"
piece("blood_trail", "floor",
      v({"r": WIRE_Z, "d": DOT}, ["d.", "r.", "rd", ".r", ".d"]),
      v({"r": WIRE_Z, "d": DOT}, ["d", "r", "d"]),
      v({"d": DOT}, ["d"]))
piece("blood_pool", "floor",
      v({"r": WIRE, "d": DOT}, [".d.", "rrr", "drd"]), v({"r": WIRE, "d": DOT}, ["rr", "d."]),
      v({"d": DOT}, ["d"]))
piece("warding_candles", "floor",
      v({"c": BLACK_CANDLES, "s": "black_candle[candles=1,lit=false]", "d": DOT},
        ["c.d.s", ".....", "s...c", ".....", "c.d.s"]),
      v({"c": BLACK_CANDLES, "s": "black_candle[candles=2,lit=false]"}, ["c.s", "...", "s.c"]),
      v({"c": BLACK_CANDLES}, ["c"]))
piece("fallen_chair", "floor",
      v({"c": "oak_stairs[facing=west,half=top]", "d": DOT}, ["c.", ".d"]),
      v({"c": "oak_stairs[facing=east,half=top]"}, ["c"]), count=(1, 2))
piece("splinters", "floor",
      v({"s": "oak_slab[type=bottom]", "t": "oak_trapdoor[half=bottom,facing=east]", "b": "oak_button[face=floor,facing=west]",
         "l": "oak_log[axis=x]"}, ["t.b", "sl.", ".ts"]),
      v({"t": "oak_trapdoor[half=bottom,facing=north]", "b": "oak_button[face=floor,facing=south]"}, ["tb"]),
      count=(1, 2))
piece("remains", "floor",
      v({"s": SKULL, "d": DOT}, ["sd", ".s"]),
      v({"s": SKULL, "d": DOT}, ["sd"]))
piece("toppled_barrel", "floor",
      v({"b": "barrel[facing=east]", "w": "cobweb", "h": "hay_block[axis=x]"}, ["bh", ".w"]),
      v({"b": "barrel[facing=south]"}, ["b"]), count=(1, 2))

# Throne room. The first piece of a room is what one sees from the door.
piece("throne", "wall",
      v({"p": "chiseled_stone_bricks", "b": "stone_bricks", "s": "stone_brick_stairs[facing=north]",
         "t": chair("north"), "q": "red_wool", "w": "stone_brick_wall[up=true]", "c": CANDLES,
         "l": "lantern", "x": "wither_skeleton_skull[rotation=0]"},
        ["pbbbp", "pbbbp", ".sss."], ["wqqqw", "cptpc", "....."], ["w.q.w"], ["l.q.l"],
        ["..x.."]),
      v({"p": "chiseled_stone_bricks", "s": "stone_brick_stairs[facing=north]", "t": chair("north"),
         "q": "red_wool", "w": "stone_brick_wall[up=true]", "l": "lantern",
         "x": "wither_skeleton_skull[rotation=0]"},
        ["ppp", ".s."], ["wqw", ".t."], ["wqw"], ["lxl"]),
      v({"t": chair("north"), "q": "red_wool", "x": "wither_skeleton_skull[rotation=0]"},
        ["q", "t"], ["q"], ["x"]))
piece("pillar", "corner",
      v({"p": "chiseled_stone_bricks", "w": "stone_brick_wall[up=true]", "k": SKULL},
        ["p"], ["w"], ["k"]), count=(2, 4))
piece("banner", "wall", v({"b": BANNER}, ["."], ["b"]), count=(1, 3))

# Great hall and mess hall.
piece("great_hearth", "wall",
      v({"b": "stone_bricks", "p": "chiseled_stone_bricks", "f": "campfire[facing=south,lit=true]",
         "s": "stone_brick_stairs[facing=north,half=top]", "a": "stone_brick_slab", "k": SKULL,
         "x": "wither_skeleton_skull[rotation=0]"},
        ["pbfbp"], ["b...b"], ["sbbbs"], ["kaxak"]),
      v({"p": "chiseled_stone_bricks", "f": "campfire[facing=south,lit=true]", "b": "stone_bricks",
         "x": SKULL}, ["pfp"], ["b.b"], ["bxb"]),
      v({"f": "campfire[facing=south,lit=true]"}, ["f"]))
piece("banquet_table", "middle",
      v({"t": TOP, "w": chair("west"), "e": chair("east"), "c": CANDLE, "k": SKULL, "a": "flower_pot",
         "u": "candle[lit=false]", "o": "oak_stairs[facing=north,half=top]", "p": "flower_pot", "d": DOT},
        ["wte", "wt.", ".te", "wto", "dt."], [".c.", ".a.", ".k.", ".u.", ".p."]),
      v({"t": TOP, "w": chair("west"), "e": chair("east"), "c": CANDLE, "a": "flower_pot",
         "o": "oak_stairs[facing=north,half=top]"}, ["wte", "wto"], [".c.", ".a."]),
      v({"t": TOP, "e": chair("east"), "c": CANDLE}, ["te"], ["c."]))
piece("mess_table", "middle",
      v({"t": TOP, "b": "oak_slab[type=bottom]", "p": "flower_pot", "o": "oak_stairs[facing=east,half=top]",
         "u": "candle[lit=false]", "d": DOT},
        ["btb", "bt.", "dtb", "otb"], [".p.", ".u.", "...", ".p."]),
      v({"t": TOP, "b": "oak_slab[type=bottom]", "p": "flower_pot"}, ["btb"], [".p."]),
      count=(1, 2))

# Kitchen.
piece("hearth", "wall",
      v({"w": "stone_brick_wall[up=true]", "f": "campfire[facing=south,lit=true]", "k": "cauldron",
         "s": "smoker[facing=south,lit=false]", "a": "stone_brick_slab", "c": CHAIN, "h": "stone_brick_stairs[facing=north,half=top]"},
        ["kwfws"], [".w.w."], [".hah."]),
      v({"f": "campfire[facing=south,lit=true]", "k": "cauldron"}, ["fk"]),
      v({"f": "campfire[facing=south,lit=true]"}, ["f"]))
piece("butcher_block", "wall",
      v({"l": "stripped_oak_log[axis=y]", "s": SKULL, "c": "water_cauldron[level=1]", "d": DOT},
        ["llc", "dd."], ["s.."]),
      v({"l": "stripped_oak_log[axis=y]", "s": SKULL}, ["l"], ["s"]))
piece("meat_hook", "ceiling", v({"c": CHAIN}, ["c"], ["c"]), v({"c": CHAIN}, ["c"]), count=(1, 3))
piece("drying_herbs", "ceiling", v({"r": "hanging_roots"}, ["r"]), count=(1, 4))
piece("oven", "wall", v({"s": "smoker[facing=south,lit=false]", "b": BARREL}, ["sb"]),
      v({"s": "smoker[facing=south,lit=false]"}, ["s"]))

# Pantry and storeroom.
piece("larder_shelf", "wall",
      v({"b": BARREL, "h": "hay_block[axis=x]", "t": TOP, "p": "pumpkin", "m": "potted_brown_mushroom",
         "a": "candle[lit=false]", "w": "cobweb", "c": CANDLE},
        ["bbhbb"], ["ttttt"], ["mapwm"], ["ttctt"]),
      v({"b": BARREL, "h": "hay_block[axis=x]", "t": TOP, "p": "pumpkin", "m": "potted_brown_mushroom",
         "c": CANDLE}, ["bbb"], ["ttt"], ["mcp"]),
      v({"b": BARREL, "c": CANDLE}, ["b"], ["c"]), count=(1, 2))
piece("sacks", "corner",
      v({"c": "composter[level=6]", "p": "pumpkin", "h": "hay_block[axis=y]"},
        ["cc", "p."], ["c.", ".."]),
      v({"c": "composter[level=6]"}, ["c"]), count=(1, 2))
piece("stacked_stores", "wall",
      v({"b": BARREL, "s": "barrel[facing=south]", "c": CANDLE, "l": "lantern"},
        ["sbsbs"], ["bsbsb"], ["lbsbl"], ["..c.."]),
      v({"b": BARREL, "s": "barrel[facing=south]", "l": "lantern"}, ["sbs"], ["bsb"], ["lbl"]),
      v({"b": BARREL}, ["b"], ["b"]))
piece("crates", "corner",
      v({"b": BARREL, "s": "barrel[facing=south]", "t": "crafting_table", "w": "cobweb"},
        ["bsb", "b..", "t.."], ["sb.", "w..", "..."]),
      v({"b": BARREL, "w": "cobweb"}, ["bb"], ["w."]),
      v({"b": BARREL}, ["b"]), count=(1, 3))

# Armory.
piece("war_wall", "wall",
      v({"f": "oak_fence[east=true,west=true]", "r": "chain[axis=y]", "b": "stone_bricks",
         "i": "iron_trapdoor[facing=south,open=true,half=bottom]", "l": "lantern", "a": "anvil[facing=east]",
         "w": "stone_brick_wall[up=true]", "q": BANNER},
        ["wffaffw"], ["wrr.rrw"], ["w.iqi.w"], ["l.....l"]),
      v({"f": "oak_fence[east=true,west=true]", "r": "chain[axis=y]", "l": "lantern",
         "w": "stone_brick_wall[up=true]",
         "i": "iron_trapdoor[facing=south,open=true,half=bottom]"}, ["fff"], ["rrr"], ["iwi"], [".l."]),
      v({"f": "oak_fence", "r": "chain[axis=y]"}, ["f"], ["r"]))
piece("forge_bench", "wall",
      v({"g": "grindstone[face=floor,facing=south]", "a": "anvil[facing=east]", "s": "smithing_table"},
        ["gas"]),
      v({"a": "anvil[facing=east]"}, ["a"]))
piece("armor_dummy", "corner",
      v({"f": "oak_fence", "w": "stone_brick_wall[up=true]", "k": SKULL}, ["f"], ["w"], ["k"]),
      count=(1, 2))

# Barracks and bedroom.
piece("standard", "wall",
      v({"w": "stone_brick_wall[up=true]", "q": BANNER, "l": "lantern", "c": CHEST},
        ["wcw"], ["w.w"], ["wqw"], ["l.l"]),
      v({"q": BANNER, "c": CANDLES, "w": "stone_brick_wall[up=true]"}, ["w"], ["c"]))
piece("bunk_row", "wall",
      v({"h": bed("head"), "f": bed("foot"), "b": BARREL},
        ["hbh", "f.f"]),
      v({"h": bed("head"), "f": bed("foot")}, ["h", "f"]), count=(1, 3))
piece("footlocker", "wall", v({"c": CHEST}, ["c"]), count=(0, 1))
piece("canopy_bed", "wall",
      v({"h": bed("head"), "f": bed("foot"), "p": "oak_fence", "w": "red_carpet", "b": "stripped_oak_wood",
         "s": "oak_slab[type=bottom]", "c": CANDLES, "x": SKULL},
        ["phhp", "pffp", "...."], ["p..p", "p..p"], ["pbbp", "p..p"], ["sxxs", "w..w"]),
      v({"h": bed("head"), "f": bed("foot"), "n": BARREL, "c": CANDLES, "b": BANNER},
        ["hn", "f."], ["bc", ".."]),
      v({"h": bed("head"), "f": bed("foot")}, ["h", "f"]))
piece("wardrobe", "wall",
      v({"b": "stripped_oak_wood", "d": "oak_trapdoor[facing=south,open=true,half=bottom]"},
        ["bb"], ["bb"], ["bb"]),
      v({"b": "stripped_oak_wood"}, ["b"], ["b"]))
piece("writing_desk", "wall",
      v({"t": TOP, "c": "oak_stairs[facing=east,half=top]", "k": CANDLE, "s": SKULL},
        ["tt", "c."], ["ks", ".."]))

# Guard room.
piece("alarm_bell", "wall",
      v({"p": "oak_fence", "b": "bell[attachment=ceiling,facing=south]", "s": "oak_planks", "l": "lantern"},
        ["p.p"], ["pbp"], ["sss"], [".l."]),
      v({"b": "bell[attachment=floor,facing=south]"}, ["b"]))
piece("watch_table", "middle",
      v({"t": TOP, "w": chair("west"), "e": "oak_stairs[facing=north,half=top]", "c": CANDLE},
        ["wte"], [".c."]),
      v({"t": TOP, "c": CANDLE}, ["t"], ["c"]))
piece("spear_rack", "wall",
      v({"r": "chain[axis=y]", "f": "oak_fence[east=true,west=true]"}, ["fff"], ["r.r"]),
      v({"f": "oak_fence", "r": "chain[axis=y]"}, ["f"], ["r"]))

# Gate: barred against something outside, and not for long enough.
piece("winch", "wall",
      v({"g": "grindstone[face=wall,facing=south]", "w": "stone_brick_wall[up=true]", "c": CHAIN,
         "l": "stripped_oak_log[axis=x]", "n": "lantern"},
        ["wlw"], ["c.c"], ["c.c"]),
      v({"l": "stripped_oak_log[axis=x]", "c": CHAIN}, ["l"], ["c"], ["c"]))
piece("portcullis", "ceiling", v({"i": BARS}, ["iii"], ["iii"]), v({"i": "iron_bars"}, ["i"]))
piece("brazier", "corner",
      v({"w": "stone_brick_wall[up=true]", "l": "lava_cauldron"}, ["l"]), count=(1, 2))
piece("barricade", "floor",
      v({"f": "oak_fence[east=true,west=true]", "l": "oak_log[axis=x]", "s": "oak_slab[type=bottom]",
         "t": "oak_trapdoor[half=bottom,facing=north]"}, ["lls.f", ".t..t"]),
      v({"l": "oak_log[axis=x]", "s": "oak_slab[type=bottom]"}, ["ls"]), count=(1, 2))

# Antechamber.
piece("warning_wall", "wall",
      v({"w": "stone_brick_wall[up=true]", "p": "chiseled_stone_bricks", "c": BLACK_CANDLES, "b": BANNER,
         "k": SKULL},
        ["wpw"], ["cbc"], ["..."], [".k."]),
      v({"b": BANNER, "c": BLACK_CANDLES, "p": "chiseled_stone_bricks"}, ["p"], ["c"]))
piece("waiting_bench", "wall",
      v({"c": chair("north"), "s": SKULL, "o": "oak_stairs[facing=east,half=top]"}, ["cco"]),
      v({"c": chair("north")}, ["c"]), count=(1, 3))
piece("candelabrum", "wall",
      v({"w": "stone_brick_wall[up=true]", "c": BLACK_CANDLES}, ["w"], ["c"]), count=(1, 2))

# Lookout.
piece("spyglass", "wall",
      v({"p": "stone_bricks", "s": "stone_brick_stairs[facing=north]", "f": "oak_fence",
         "r": "end_rod[facing=south]", "m": "cartography_table", "l": "lantern"},
        ["ppp", ".s."], ["mfl"], [".r."]),
      v({"f": "oak_fence", "r": "end_rod[facing=south]"}, ["f"], ["r"]))
piece("map_table", "middle",
      v({"m": "cartography_table", "c": CANDLE, "t": TOP}, ["mt"], [".c"]),
      v({"m": "cartography_table"}, ["m"]))

# Shrine: whoever prayed here last did not pray.
piece("altar", "wall",
      v({"p": "chiseled_stone_bricks", "w": "stone_brick_wall[up=true]", "c": BLACK_CANDLES,
         "k": "wither_skeleton_skull[rotation=0]", "b": "black_wall_banner[facing=south]", "d": DOT,
         "h": CHAIN, "s": "stone_brick_stairs[facing=north]"},
        ["wpppw", "csssc"], ["wdkdw"], ["w.b.w"], ["c...c"]),
      v({"p": "chiseled_stone_bricks", "c": BLACK_CANDLES, "k": "wither_skeleton_skull[rotation=0]", "d": DOT},
        ["ppp", "ddd"], ["ckc"]),
      v({"p": "chiseled_stone_bricks", "c": BLACK_CANDLES}, ["p"], ["c"]))
piece("prayer_mats", "middle",
      v({"m": "red_carpet", "d": DOT}, ["m.m", ".d.", "m.d"]),
      v({"m": "red_carpet"}, ["m.m"]))

# Ossuary. Soul light is for the dead only.
SHELF = "stone_brick_slab[type=top]"
piece("skull_shrine", "wall",
      v({"b": "bone_block[axis=z]", "p": "polished_blackstone", "s": SKULL, "t": SHELF,
         "l": "soul_lantern", "x": "wither_skeleton_skull[rotation=0]"},
        ["pbbbp"], ["lsssl"], ["ttttt"], [".sxs."]),
      v({"b": "bone_block[axis=z]", "s": SKULL, "t": SHELF, "x": "wither_skeleton_skull[rotation=0]"},
        ["bbb"], ["sss"], ["ttt"], ["sxs"]),
      v({"b": "bone_block[axis=z]", "s": SKULL}, ["b"], ["s"]))
piece("bone_wall", "wall",
      v({"b": "bone_block[axis=z]", "s": SKULL, "t": SHELF, "w": "cobweb"},
        ["bbb"], ["sss"], ["ttt"], ["s.w"]),
      v({"b": "bone_block[axis=z]", "s": SKULL}, ["b"], ["s"]), count=(2, 4))
piece("bone_heap", "middle",
      v({"b": "bone_block[axis=x]", "s": SKULL}, ["sbs"], [".s."]),
      v({"b": "bone_block[axis=z]", "s": SKULL}, ["b"], ["s"]))
piece("bone_pile", "corner",
      v({"b": "bone_block[axis=x]", "s": SKULL}, ["bs", "s."]), v({"s": SKULL}, ["s"]),
      count=(0, 1))

# Burial chamber.
piece("tomb", "wall",
      v({"p": "polished_blackstone", "m": "chiseled_polished_blackstone", "a": "polished_blackstone_slab",
         "w": "polished_blackstone_wall[up=true]", "l": "soul_lantern", "c": BLACK_CANDLES,
         "k": "wither_skeleton_skull[rotation=0]", "s": SKULL},
        ["ppppp", "..m..", "..m..", "w.m.w"], ["wpmpw", "..s..", "..a..", "c.a.c"], ["w.p.w"],
        ["l.m.l"], ["..k.."]),
      v({"p": "polished_blackstone", "m": "chiseled_polished_blackstone", "a": "polished_blackstone_slab",
         "l": "soul_lantern", "k": "wither_skeleton_skull[rotation=0]", "s": SKULL},
        ["ppp", ".m."], ["lpl", ".s."], [".m."], [".k."]),
      v({"m": "chiseled_polished_blackstone", "k": SKULL}, ["m"], ["k"]))
piece("open_grave", "floor",
      v({"a": "polished_blackstone_slab", "s": SKULL, "d": DOT}, ["a.s", "a.d", "a.s"]),
      v({"a": "polished_blackstone_slab", "s": SKULL}, ["as"]))
piece("grave_urn", "corner",
      v({"p": "decorated_pot", "c": CANDLE}, ["pp", "c."]), v({"p": "decorated_pot"}, ["p"]),
      count=(1, 3))

# Well.
piece("well", "middle",
      v({"w": "stone_brick_wall[east=low,west=low,up=true]", "a": "water_cauldron[level=3]",
         "f": "oak_fence", "s": "oak_slab", "c": CHAIN, "l": "soul_lantern[hanging=true]", "b": "stone_bricks"},
        ["waw"], ["f.f"], ["f.f"], ["scs"]),
      v({"a": "water_cauldron[level=3]"}, ["a"]))
piece("buckets", "corner", v({"c": "cauldron", "b": BARREL}, ["cb"]), v({"c": "cauldron"}, ["c"]))

# Prison: one cell was opened from the inside.
piece("broken_cell", "wall",
      v({"i": BARS, "j": "iron_bars", "b": "bone_block[axis=x]", "h": "hay_block[axis=z]", "c": "cauldron",
         "k": SKULL, "n": CHAIN, "d": DOT},
        ["hcb", "j.j", ".d."], ["k.n", "j.."], ["n.n", "iii"]),
      v({"i": "iron_bars", "b": "bone_block[axis=x]", "k": SKULL}, ["b"], ["k"]))
piece("cell", "wall",
      v({"i": BARS, "b": "bone_block[axis=x]", "h": "hay_block[axis=z]", "c": "cauldron", "k": SKULL,
         "n": CHAIN},
        ["hcb", "iii"], ["k.n", "iii"], ["n.n", "iii"]),
      v({"i": BARS, "b": "bone_block[axis=x]", "k": SKULL}, ["b", "i"], ["k", "i"]), count=(1, 2))
piece("stocks", "middle",
      v({"f": "oak_fence", "t": "oak_trapdoor[half=top,facing=south]", "k": SKULL},
        ["ftf"], [".k."]),
      v({"f": "oak_fence", "k": SKULL}, ["f"], ["k"]), count=(0, 1))
piece("shackles", "wall", v({"c": CHAIN}, ["."], ["c"], ["c"]), v({"c": CHAIN}, ["."], ["c"]),
      count=(1, 3))

# Treasury.
piece("hoard_dais", "wall",
      v({"p": "chiseled_stone_bricks", "c": CHEST, "g": "gilded_blackstone", "o": "light_weighted_pressure_plate",
         "i": "iron_bars", "l": "lantern", "w": "stone_brick_wall[up=true]"},
        ["wgpgw", ".ocp."], ["wgogw"], ["i...i"], ["l...l"]),
      v({"c": CHEST, "g": "gilded_blackstone", "o": "light_weighted_pressure_plate", "l": "lantern"},
        ["gcg"], ["o.o"]),
      v({"c": CHEST}, ["c"]))
piece("coin_table", "middle",
      v({"t": TOP, "p": "light_weighted_pressure_plate", "c": CANDLE}, ["ttt"], ["pcp"]),
      v({"t": TOP, "p": "light_weighted_pressure_plate"}, ["t"], ["p"]))
piece("urns", "corner", v({"p": "decorated_pot"}, ["pp", "p."]), v({"p": "decorated_pot"}, ["p"]),
      count=(1, 2))

# Hidden vault.
piece("reliquary", "wall",
      v({"C": CHEST, "p": "chiseled_stone_bricks", "k": CANDLES, "s": "wither_skeleton_skull[rotation=0]",
         "b": "black_wall_banner[facing=south]", "w": "stone_brick_wall[up=true]", "u": BLACK_CANDLES},
        ["wpppw", ".uCu."], ["wkpkw"], ["w.p.w"], ["s.b.s"]),
      v({"c": CHEST, "C": CHEST, "p": "chiseled_stone_bricks", "u": BLACK_CANDLES}, ["ppp", "uCu"], ["u.u"]),
      v({"c": CHEST}, ["c"]))
piece("ritual_circle", "floor",
      v({"c": BLACK_CANDLES, "r": WIRE, "z": WIRE_Z, "d": DOT, "s": SKULL},
        [".crc.", "c.z.c", "zrsrz", "c.z.c", ".crc."]),
      v({"c": BLACK_CANDLES, "s": SKULL, "d": DOT}, ["cdc", "dsd", "cdc"]),
      v({"s": SKULL}, ["s"]))
piece("lectern", "wall", v({"l": "lectern[facing=south]"}, ["l"]))


# Writing.

def nbt(tag, name, value):
    head = bytes([tag]) + struct.pack(">H", len(name)) + name.encode()
    return head + payload(tag, value)


def payload(tag, value):
    if tag == 3:
        return struct.pack(">i", value)
    if tag == 8:
        return struct.pack(">H", len(value)) + value.encode()
    if tag == 9:
        kind, items = value
        return bytes([kind]) + struct.pack(">i", len(items)) + b"".join(payload(kind, i) for i in items)
    return b"".join(nbt(t, n, x) for t, n, x in value) + b"\0"


def state(text):
    name, _, rest = text.partition("[")
    compound = [(8, "Name", "minecraft:" + name)]
    if rest:
        props = [(8, *pair.split("=")) for pair in rest.rstrip("]").split(",")]
        compound.append((10, "Properties", props))
    return compound


def structure(name, variant):
    legend, layers = variant
    height = len(layers)
    length = max(len(layer) for layer in layers)
    width = max(len(row) for layer in layers for row in layer)
    palette, blocks = [], []
    for y, layer in enumerate(layers):
        for z, row in enumerate(layer):
            for x, char in enumerate(row):
                if char == ".":
                    continue
                if char not in legend:
                    raise SystemExit(f"{name}: no block for {char!r}")
                # "guard" or "captive" and what comes after it is where somebody stands, "key" where the key hangs.
                post = legend[char] if legend[char].split(" ")[0] in ("guard", "captive", "key") else None
                what = "structure_block[mode=data]" if post else legend[char]
                if what not in palette:
                    palette.append(what)
                block = [(9, "pos", (3, [x, y, z])), (3, "state", palette.index(what))]
                if post:
                    block.append((10, "nbt", [(8, "id", "minecraft:structure_block"), (8, "mode", "DATA"), (8, "metadata", post)]))
                blocks.append(block)
    root = [
        (3, "DataVersion", DATA_VERSION),
        (9, "size", (3, [width, height, length])),
        (9, "palette", (10, [state(s) for s in palette])),
        (9, "blocks", (10, blocks)),
        (9, "entities", (10, [])),
    ]
    return gzip.compress(nbt(10, "", root), mtime=0)


def main():
    structures = DATA / "structure/furniture"
    files = DATA / "slop_poi/piece"
    for folder in (structures, files):
        folder.mkdir(parents=True, exist_ok=True)
        for old in folder.iterdir():
            old.unlink()
    for name, (at, variants, count, light) in PIECES.items():
        ids = []
        for i, variant in enumerate(variants):
            file = name if i == 0 else f"{name}_{i + 1}"
            (structures / f"{file}.nbt").write_bytes(structure(name, variant))
            ids.append(f"slop_poi:furniture/{file}")
        data = {"at": at, "structures": ids}
        if count != (1, 1):
            data["count"] = {"min": count[0], "max": count[1]}
        if light:
            data["light"] = True
        (files / f"{name}.json").write_text(json.dumps(data, indent=2) + "\n")


if __name__ == "__main__":
    main()
