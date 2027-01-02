"""Rooms of illagers at work, for any family. Each piece of furniture comes from something they do there.

Oak, stone bricks, red wool and lanterns take the style's wood, stone, cloth and light; everything else stays as drawn.
"""

from poi_kit import between, bed, chair, filled, v

PLANK, TOP, LOW = "oak_planks", "oak_slab[type=top]", "oak_slab[type=bottom]"
POST, BEAM = "stripped_oak_log[axis=y]", "stripped_oak_log[axis=x]"
CANDLE, CANDLES = "candle[lit=true]", "candle[candles=3,lit=true]"
BARS = "iron_bars[east=true,west=true]"
CHEST = "chest[facing=south]"
CRATE, CASK = "barrel[facing=up]", "barrel[facing=south]"
SPEAR, SHAFT = "lightning_rod[facing=up]", "chain[axis=y]"
HOOK = "tripwire_hook[facing=south,attached=false]"
# A gap in the bars with a sill: bread goes in, and a captive can trade through it.
HATCH = "iron_trapdoor[facing=south,half=bottom,open=false]"
GUARD, CAPTIVE, KEY = "guard south", "captive south", "key south"
STOOL = "oak_stairs[facing=east,half=top]"

# Whom illagers hold.
CAPTIVES = [{"id": "minecraft:villager", "weight": 6}, {"id": "minecraft:wandering_trader", "weight": 1}]


def lamp(f):
    """One lantern on a short chain."""
    return f.piece("lamp", "ceiling", v({"c": SHAFT, "l": "lantern[hanging=true]"}, ["l"], ["c"]), light=True)


def gate_hall(f):
    """Hold the way in: whoever comes through the door looks at two loopholes, and somebody stands behind each."""
    # The lowest course is mud that the door lets in, the rest is planks.
    f.piece("mantlet", "wall",
            v({"o": POST, "m": "packed_mud", "b": BEAM, "G": GUARD},
              [".....", ".G.G.", "omomo"], [".....", ".....", "o.o.o"], [".....", ".....", "bbbbb"]),
            v({"o": POST, "m": "packed_mud", "b": BEAM, "G": GUARD},
              ["....", ".GG.", "ommo"], ["....", "....", "o..o"], ["....", "....", "bbbb"]))
    f.piece("bolt_store", "wall",
            v({"h": "fletching_table", "c": CASK, "s": SHAFT, "a": SPEAR, "l": "lantern"},
              ["sshc"], ["aa.l"]),
            v({"h": "fletching_table", "l": "lantern"}, ["h"], ["l"]), fill=[filled("barrel", "armory")])
    return f.room("gate_hall", "defense", (7, 7), ["mantlet", "slop_poi:alarm_bell", "bolt_store", "lamp"],
                  inside={"guards": between(2), "theme": "slop_poi:barracks"})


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
            # Where the spear is missing, the key may hang.
            v({"o": POST, "r": SHAFT, "a": SPEAR, "b": BEAM, "K": KEY}, ["orr.ro"], ["oaaKao"], ["bbbbbb"]),
            v({"o": POST, "r": SHAFT, "a": SPEAR, "b": BEAM, "K": KEY}, ["or.ro"], ["oaKao"], ["bbbbb"]),
            v({"r": SHAFT, "a": SPEAR}, ["r"], ["a"]))
    f.piece("bunk", "wall",
            v({"h": bed("head"), "f": bed("foot"), "c": CHEST, "p": "oak_fence", "s": LOW},
              ["hc", "f."]),
            v({"h": bed("head"), "f": bed("foot")}, ["h", "f"]), count=(1, 2))
    return f.room(name, "defense", size, ["duty_table", "arms_rack", "watch_fire", "bunk", "lamp"], **{
        "inside": {"guards": between(1, 2), "theme": "slop_poi:barracks"}, **more})


def cell_block(f, name="cell_block", size=(5, 7), **more):
    """Keep people until somebody pays: one cell of straw, one that is paid for, and the keys across from them."""
    f.piece("cells", "wall",
            # Left: straw, a bucket, a chain. Right: a real bed, a rug and a candle, and the way out stands open.
            v({"p": "stone_bricks", "h": "hay_block[axis=z]", "k": "cauldron", "c": SHAFT, "B": bed("head"), "F": bed("foot"),
               "n": CRATE, "l": CANDLE, "r": "red_carpet", "i": BARS, "H": HATCH, "G": CAPTIVE},
              ["phkpBnp", "pGhpFrp", "piipi.p"],
              ["p.cp.lp", "p..p..p", "pHipi.p"],
              ["p.cp..p", "p..p..p", "piipiip"],
              [".......", ".......", "ppppppp"]),
            v({"p": "stone_bricks", "h": "hay_block[axis=z]", "k": "cauldron", "c": SHAFT, "i": BARS, "H": HATCH, "G": CAPTIVE},
              ["phkp", "pG.p", "piip"], ["p.cp", "p..p", "pHip"], ["p.cp", "p..p", "piip"]),
            v({"h": "hay_block[axis=z]", "i": BARS}, ["h", "i"], [".", "i"], [".", "i"]))
    f.piece("key_desk", "wall",
            # Three hooks. On the middle one the key may hang, if nobody took it along.
            v({"t": TOP, "d": CASK, "n": HOOK, "K": KEY, "l": "lantern", "s": chair("south"), "u": "flower_pot"},
              ["dttd", "..s."], ["l.u.", "...."], [".nKn", "...."]),
            v({"d": CASK, "n": HOOK, "l": "lantern"}, ["dd"], ["l."], [".n"]), fill=[filled("barrel", "prison", most=1)])
    return f.room(name, "prison", size, ["cells", "key_desk", "slop_poi:buckets", "lamp"], **{
        "inside": {"guards": between(1), "theme": "slop_poi:prison", "captives": CAPTIVES}, **more})


VAULT = "vault[facing=south,ominous=false,vault_state=inactive]"


def war_chest(f, name="war_chest"):
    """What the key is for: let into the wall between two posts, with a worn step before it."""
    return f.piece(name, "wall",
                   v({"o": POST, "b": BEAM, "s": "stone_bricks", "V": VAULT, "c": CANDLE}, ["oso"], ["oVo"], ["bbb"]),
                   v({"V": VAULT}, ["V"]), fill=[filled("vault", table="slop_poi:themes/vault")])


def key(name, lore, **ways):
    """The key of a place, by how likely each way of finding it is: frame=3, guard=2, captive=1, chest=1."""
    return {"name": name, "lore": lore, "held": [{"id": f"slop_poi:{w}", "weight": n} for w, n in ways.items()]}


def kitchen(f, name="kitchen", size=(4, 6), **more):
    """Feed a watch twice a day: a pot over the fire, a block with the cleaver still in the meat, and casks along the wall."""
    f.piece("cook_hearth", "wall",
            v({"b": "stone_bricks", "f": "campfire[facing=south,lit=true]", "s": "stone_brick_stairs[facing=north,half=top]",
               "k": "smoker[facing=south,lit=true]", "w": "oak_log[axis=z]", "c": SHAFT, "u": "flower_pot"},
              ["bfbk"], ["b.bw"], ["sbsu"]),
            v({"f": "campfire[facing=south,lit=true]", "k": "smoker[facing=south,lit=false]"}, ["fk"]),
            v({"k": "smoker[facing=south,lit=true]"}, ["k"]))
    f.piece("block_and_casks", "wall",
            v({"t": TOP, "m": "red_carpet", "d": CASK, "C": CRATE, "x": CHEST, "h": HOOK, "p": "cake[bites=3]", "r": "stripped_oak_log[axis=z]"},
              ["rtdCd"], ["mp..C"], ["hh..."]),
            v({"t": TOP, "d": CASK, "C": CRATE, "p": "cake[bites=3]"}, ["tdC"], ["p.."]),
            v({"d": CASK}, ["d"]), fill=[filled("barrel", "kitchen", most=2)])
    f.piece("supper", "middle",
            v({"t": TOP, "e": chair("east"), "w": chair("west"), "c": CANDLE, "b": "stone_button[face=floor,facing=north]"},
              ["wte"], [".c."]),
            v({"t": TOP, "e": chair("east")}, ["te"]))
    f.piece("hung_herbs", "ceiling", v({"c": SHAFT, "l": "hanging_roots", "r": "oak_fence[east=true,west=true]"}, ["lll"], ["rrr"]))
    return f.room(name, "service", size, ["cook_hearth", "block_and_casks", "supper", "hung_herbs", "lamp"], **{
        "inside": {"guards": between(0, 1), "theme": "slop_poi:kitchen"}, **more})


def armory(f, name="armory", size=(4, 6), vault=False, **more):
    """Arm twenty in the time a bell rings: everything stands at hand height, and one rack is already bare."""
    if vault:
        war_chest(f)
    f.piece("war_rack", "wall",
            v({"o": POST, "r": SHAFT, "a": SPEAR, "b": BEAM, "x": CHEST, "i": "iron_trapdoor[facing=south,open=true,half=bottom]"},
              ["orxro"], ["oa.ao"], ["bibib"]),
            v({"r": SHAFT, "a": SPEAR, "x": CHEST}, ["rx"], ["a."]),
            v({"x": CHEST}, ["x"]))
    f.piece("grinding", "wall",
            v({"g": "grindstone[face=floor,facing=south]", "k": "water_cauldron[level=2]", "s": "smithing_table", "l": "lantern"}, ["gsk"], [".l."]),
            v({"g": "grindstone[face=floor,facing=south]"}, ["g"]))
    f.piece("bolt_casks", "corner",
            v({"C": CRATE, "d": CASK, "a": SPEAR, "t": "target"}, ["CdC", "t.."], ["d..", "..."]),
            v({"C": CRATE}, ["C"]), fill=[filled("barrel", "armory", most=2)])
    f.piece("bare_rack", "wall", v({"o": POST, "b": BEAM, "h": HOOK}, ["o.o"], ["oho"], ["bbb"]), v({"h": HOOK}, ["."], ["h"]))
    return f.room(name, "defense", size, ["war_rack", *(["war_chest"] if vault else []), "grinding", "bolt_casks", "bare_rack", "lamp"], **{
        "inside": {"guards": between(1), "theme": "slop_poi:armory"}, **more})
