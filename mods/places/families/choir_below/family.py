"""The Choir Below: a cathedral that was built downwards. Naves, rotundas and galleries for the dead of a whole kingdom, and illagers who have come to dig them up."""

import illagers
import yards
from illagers import BEAM, CANDLE, CANDLES, CAPTIVE, CASK, CHEST, CRATE, GUARD, POST, TOP
from poi_kit import Family, Model, between, chair, filled, of, trial, v

family = f = Family(FOLDER)  # noqa: F821, build.py sets it

illagers.lamp(f)
SPAWNER = "trial_spawner[ominous=false,trial_spawner_state=inactive]"
SOUL = "soul_lantern[hanging=true]"
STONE, TILE = "polished_deepslate", "deepslate_tiles"
SLAB, STEP = "polished_deepslate_slab[type=top]", "polished_deepslate_slab[type=bottom]"

# Light. Where illagers work there are lanterns; what they haven't reached yet has only its own cold fire.
f.piece("crown", "ceiling", v({"c": "chain[axis=y]", "x": "chain[axis=x]", "z": "chain[axis=z]", "l": SOUL, "o": "polished_blackstone"}, [".l.", "l.l", ".l."], [".z.", "xox", ".z."], ["...", ".c.", "..."], ["...", ".c.", "..."], ["...", ".c.", "..."]),
        v({"c": "chain[axis=y]", "l": SOUL}, ["l"], ["c"], ["c"]), light=True, count=(2, 4))
f.piece("taper", "floor", v({"w": "polished_blackstone_wall", "s": "polished_blackstone", "c": "lantern"}, ["w"], ["w"], ["s"], ["c"]), light=True, count=(4, 5))
# Every hall has a light of its own. The halls of the dead have candles, hundreds of them, on the steps of old graves.
f.piece("votive", "floor", v({"s": "polished_deepslate", "h": STEP, "c": CANDLES, "d": "candle[candles=3,lit=true]", "k": "skeleton_skull[rotation=2]"}, ["hsh", "ssh", "h.."], [".c.", "ck.", "..."]),
        v({"h": STONE, "c": CANDLES, "d": "candle[candles=3,lit=true]"}, ["hd"], ["c."]), light=True, count=(2, 4))
# Under the beast's cage they keep a fire that doesn't go out when it rages.
f.piece("lava_bowl", "floor", v({"b": "polished_blackstone", "w": "polished_blackstone_wall", "l": "lava_cauldron"}, ["w"], ["b"], ["l"]), v({"l": "lava_cauldron"}, ["l"]), light=True, count=(2, 2))
# The foreman pays for real lanterns.
f.piece("work_light", "ceiling", v({"c": "chain[axis=y]", "l": "lantern[hanging=true]", "b": "dark_oak_log[axis=x]"}, ["l...l", "....."], ["c...c", "....."], ["bbbbb", "....."], ["..c..", "....."]),
        v({"c": "chain[axis=y]", "l": "lantern[hanging=true]"}, ["l"], ["c"]), light=True, count=(2, 3))
f.piece("niche_light", "wall", v({"s": "chiseled_deepslate", "l": "soul_lantern[hanging=false]"}, ["s"], ["l"]), v({"c": CANDLES}, ["c"]), light=True, count=(2, 3))

# What a trial pays: the key to the founder's vault now and then, and goods otherwise.
KEY = f.key_loot()
f.trial("restless", ["skeleton", ("zombie", 2)], [("slop_poi:themes/barracks", 3), (KEY, 1)], total=6, at_once=3)
f.trial("grave_guard", [("skeleton", 2), "stray"], [("slop_poi:themes/armory", 3), (KEY, 1)], total=5, at_once=3)
f.trial("diggers_last_stand", [("vindicator", 2), ("pillager", 2), "witch"], [("slop_poi:themes/armory", 2), (KEY, 2)], total=6, at_once=3)
f.trial("great_beast", ["ravager"], [(KEY, 1)], total=1, more=1, at_once=1, pause=60)


def bier(name, who):
    """A dais with a broken tomb on it; the trial sits where the head of the dead man was."""
    d = {"S": SPAWNER, "s": STEP, "t": TILE, "c": CANDLES, "w": "polished_deepslate_wall", "k": "chiseled_deepslate"}
    return f.piece(name, "middle",
                   v(d, ["w.sss.w", "..sss..", "sstttss", "sstttss", "sstttss", "..sss..", "w.sss.w"], ["c.....c", ".......", ".......", "...S...", ".......", ".......", "c.....c"]),
                   v(d, ["wsssw", "sttts", "sttts", "sttts", "wsssw"], ["c...c", ".....", "..S..", ".....", "c...c"]), v(d, ["S"]), fill=[trial(who)], keep=True)


bier("restless_bier", "restless")


def hooded_king():
    """A king of stone with no face, seven high, leaning on a sword. At his feet lies what he was set to watch."""
    m = Model()
    for x in range(-3, 4):
        for z in range(-3, 4):
            if abs(x) + abs(z) < 6:
                m.put(x, 0, z, "polished_deepslate_slab[type=bottom]" if max(abs(x), abs(z)) == 3 else "deepslate_tiles")
    robe = lambda x, y, z: "calcite" if (x + y) % 2 else "polished_diorite"  # noqa: E731
    m.box(-1, 1, -2, 1, 5, 0, robe).box(-2, 1, -1, 2, 2, -1, robe)
    m.box(-2, 4, -1, 2, 5, -1, robe).put(-2, 6, -1, "polished_diorite_slab[type=bottom]").put(2, 6, -1, "polished_diorite_slab[type=bottom]")
    m.box(-1, 6, -2, 1, 7, 0, "calcite").put(0, 6, 0, "black_concrete").put(0, 8, -1, "polished_diorite_slab[type=bottom]")
    for x in (-1, 1):
        m.put(x, 4, 1, "polished_diorite_stairs[facing=south,half=top]")
    m.put(0, 4, 1, "chiseled_deepslate").box(0, 1, 1, 0, 3, 1, "polished_blackstone_wall").put(0, 5, 1, "lightning_rod[facing=up]")
    for x, z in ((-2, 1), (2, 1), (-2, 2), (2, 2), (-1, 2), (1, 2)):
        m.put(x, 1, z, CANDLES)
    return m.put(0, 1, 2, SPAWNER)


def cage():
    """An iron cage for something as large as a cart. One side is bent open from within."""
    m = Model()
    post = "polished_blackstone_wall"
    for x in range(-3, 4):
        for z in range(-3, 4):
            edge = max(abs(x), abs(z)) == 3
            if abs(x) == 3 and abs(z) == 3:
                m.box(x, 0, z, x, 4, z, post)
            elif edge:
                torn = z == 3 and abs(x) <= 1
                m.box(x, 0, z, x, 3, z, "iron_bars").put(x, 4, z, "polished_blackstone_slab[type=bottom]")
                if torn:
                    m.box(x, 0, z, x, 3, z, None)
            elif x == 0 or z == 0:
                m.put(x, 4, z, "iron_bars")
    for x, y, z in ((-2, 0, 4), (2, 0, 4), (2, 1, 4)):
        m.put(x, y, z, "iron_bars")
    m.box(0, 4, 0, 0, 7, 0, "chain[axis=y]")
    for x, z in ((-2, -2), (-1, -2), (2, -1)):
        m.put(x, 0, z, "hay_block[axis=y]")
    return m.put(-2, 0, 1, "bone_block[axis=x]").put(-1, 0, 1, "skeleton_skull[rotation=5]").put(2, 0, 1, "bone_block[axis=z]").put(0, 0, 0, SPAWNER)


def crane():
    """Four legs and a beam, and a stone coffin on chains over the hole it came out of."""
    m = Model()
    for x in (-3, 3):
        for z in (-2, 2):
            m.box(x, 0, z, x, 5, z, "stripped_dark_oak_log[axis=y]").put(x, 3, z + (1 if z < 0 else -1), "dark_oak_trapdoor[facing=north,half=top]")
        m.box(x, 6, -2, x, 6, 2, "dark_oak_log[axis=z]")
    m.box(-4, 7, 0, 4, 7, 0, "dark_oak_log[axis=x]").put(-4, 6, 0, "lantern[hanging=true]").put(4, 6, 0, "lantern[hanging=true]")
    m.box(-1, 3, 0, 1, 3, 0, "polished_deepslate").put(-1, 4, 0, "polished_deepslate_slab[type=bottom]").put(1, 4, 0, "polished_deepslate_slab[type=bottom]").put(0, 4, 0, "gold_block")
    m.box(-2, 3, 0, -2, 3, 0, "chiseled_deepslate").put(2, 3, 0, "chiseled_deepslate")
    for x in (-2, 2):
        m.box(x, 4, 0, x, 6, 0, "chain[axis=y]")
    for x in range(-2, 3):
        for z in range(-1, 2):
            m.put(x, 0, z, "coarse_dirt" if (x + z) % 2 else "cobbled_deepslate_slab[type=bottom]")
    return m.put(0, 1, 0, SPAWNER).put(-4, 0, 1, CRATE).put(4, 0, -1, CASK)


def small(who):
    d = {"S": SPAWNER, "s": STEP, "t": TILE}
    return v(d, [".s.", "sSs", ".s."]), v(d, ["S"])


f.piece("guard_bier", "middle", hooded_king(), *small("grave_guard"), fill=[trial("grave_guard")], keep=True)
f.piece("digger_bier", "middle", crane(), *small("diggers_last_stand"), fill=[trial("diggers_last_stand")], keep=True)
f.piece("beast_pit", "middle", cage(), *small("great_beast"), fill=[trial("great_beast")], keep=True)


def tomb_of_gold():
    m = Model()
    for x in range(-3, 4):
        for z in range(-4, 5):
            high = min(3 - abs(x), 4 - abs(z), 2)
            if high >= 0:
                m.box(x, 0, z, x, high, z, STONE)
                if high < 2:
                    m.put(x, high, z, "polished_deepslate_slab[type=bottom]" if high == 0 else TILE)
            if high == 1 and (x + z) % 2 == 0:
                m.put(x, 2, z, CANDLES)
    m.box(0, 3, -2, 0, 3, 2, "gold_block").put(0, 4, -2, "wither_skeleton_skull[rotation=0]")
    for z in (-1, 0, 1, 2):
        m.put(0, 4, z, "polished_blackstone_slab[type=bottom]")
    return m


f.piece("tomb_of_gold", "middle", tomb_of_gold(), v({"g": "gold_block", "h": STEP, "c": CANDLES}, ["hgh", "hgh"], [".c.", "..."]), light=True, keep=True)

# The dead.
f.piece("loculi", "wall",
        # Shelves for the dead, three high. Some slabs are already out, and what was behind them is gone.
        v({"s": STONE, "o": TILE, "b": "bone_block[axis=x]", "k": "skeleton_skull[rotation=0]", "h": SLAB, "c": CANDLE}, ["osssoso"], ["obkosco"], ["ohhosho"], ["osbobko"], ["ooooooo"]),
        v({"s": STONE, "o": TILE, "b": "bone_block[axis=x]", "k": "skeleton_skull[rotation=0]", "h": SLAB}, ["osso"], ["obko"], ["ohho"], ["osso"]), v({"b": "bone_block[axis=x]", "k": "skeleton_skull[rotation=0]"}, ["bb"], [".k"]), count=(2, 4))
f.piece("slab_tomb", "floor",
        v({"t": STONE, "h": SLAB, "c": CANDLE, "s": STEP}, ["sss", "sts", "sts", "sts", "sss"], ["...", ".h.", ".h.", ".c.", "..."]),
        v({"t": STONE, "c": CANDLE}, ["t", "t"], [".", "c"]), count=(1, 3))
f.piece("opened_tomb", "floor",
        v({"t": STONE, "h": "polished_deepslate_stairs[facing=west,half=top]", "b": "bone_block[axis=z]", "x": CHEST, "d": "coarse_dirt", "g": "lightning_rod[facing=up]"}, ["ttt.", "txth", "tbtd", "ttt."]),
        v({"x": CHEST, "t": STONE}, ["tx"]))
f.piece("bell_rope", "wall", v({"p": "polished_deepslate_wall", "b": "bell[attachment=floor,facing=south]", "s": STONE, "c": CANDLE}, ["psp"], ["cbc"]), v({"c": CANDLE}, ["c"]))
f.piece("pews", "floor", v({"s": "dark_oak_stairs[facing=south]", "b": "dark_oak_slab[type=bottom]"}, ["sss", "...", "sss"]), v({"s": "dark_oak_stairs[facing=south]"}, ["ss"]), count=(1, 3))


def organ():
    """Eleven wide and nine high: a case of black wood and two towers of copper pipes, gone green."""
    m = Model()
    for x in range(-5, 6):
        m.box(x, 0, 0, x, 1, 0, "dark_oak_planks" if x % 2 else "stripped_dark_oak_log[axis=y]")
        tall = 8 - (abs(abs(x) - 3)) * 2 if abs(x) > 1 else 5 - abs(x)
        for y in range(2, tall + 1):
            m.put(x, y, 0, "waxed_oxidized_cut_copper" if y == 2 else "lightning_rod[facing=up]" if y == tall else ("waxed_oxidized_copper", "waxed_weathered_copper", "waxed_exposed_copper")[(x + 9) % 3])
    for x in (-2, -1, 0, 1, 2):
        m.put(x, 1, 1, "polished_blackstone_slab[type=top]")
    for x in (-3, 3):
        m.put(x, 0, 1, "dark_oak_planks").put(x, 1, 1, CANDLES)
    return m.put(0, 0, 2, chair("north"))


f.piece("organ", "wall", organ(),
        v({"s": STONE, "r": "lightning_rod[facing=up]", "k": "polished_blackstone_slab[type=top]", "c": "waxed_oxidized_copper"}, ["sss", "kkk"], ["ccc", "..."], ["crc", "..."], ["r.r", "..."]))
f.piece("font", "middle", v({"s": "polished_deepslate_stairs[facing=south]", "n": "polished_deepslate_stairs[facing=north]", "w": "water_cauldron[level=3]", "h": STEP}, ["hnh", "hwh", "hsh"]), v({"w": "water_cauldron[level=2]"}, ["w"]))

# The ones who dig.
f.piece("spoil_cart", "floor", v({"r": "rail[shape=north_south]", "d": "coarse_dirt", "b": "bone_block[axis=z]", "B": CRATE}, [".r.", "dr.", "drB"], ["...", "b..", "..."]), v({"B": CRATE}, ["B"]), fill=[filled("barrel", "workshop", most=1)])
f.piece("sorting_bench", "wall",
        v({"t": TOP, "p": POST, "k": "skeleton_skull[rotation=0]", "b": "bone_block[axis=x]", "c": CANDLE, "d": CASK, "G": GUARD, "l": "lantern"}, ["dttbbd", ".G...."], ["lk.ckk", "......"]),
        v({"d": CASK, "b": "bone_block[axis=x]", "l": "lantern"}, ["db"], ["l."]), fill=[filled("barrel", "workshop", most=1)])
f.piece("shoring", "wall", v({"o": POST, "B": BEAM, "d": "coarse_dirt", "r": "rooted_dirt"}, ["odrdo"], ["o.d.o"], ["BBBBB"]), v({"o": POST}, ["o"], ["o"]), count=(1, 2))
f.piece("digger_bunks", "wall", v({"h": "gray_bed[facing=north,part=head,occupied=false]", "f": "gray_bed[facing=north,part=foot,occupied=false]", "x": CHEST, "c": CANDLE, "t": CRATE}, ["hxhth", "f.f.f"], [".....", "....."]), v({"x": CHEST}, ["x"]))

kitchen, cells, guards = illagers.kitchen(f), illagers.cell_block(f), illagers.guardroom(f)
down = {"requires": [{"floor": {"max": -1}}]}
deep = {"requires": [{"floor": {"max": -2}}]}
f.room("last_step", "entrance", ((8, 10), (8, 10)), ["font", "niche_light", "crown"], height=(5, 5), form="eight_sided", max_doors=4, inside={"guards": between(1, 2)})
f.room("ambulatory", "passage", ((5, 6), (10, 15)), ["niche_light", "loculi"], max_doors=5, inside={"guards": between(0, 2), "theme": "slop_poi:storeroom"})
f.room("ossuary", "sacred", ((6, 9), (6, 9)), ["niche_light", "loculi", "slab_tomb"], max_doors=4, inside={"guards": between(0, 2), "theme": "slop_poi:chapel"})
f.room("crossing", "sacred", ((11, 13), (11, 13)), ["slab_tomb", "votive", "opened_tomb", "loculi", "niche_light"], height=(5, 5), form="cross", max_doors=5, inside={"guards": between(1, 3), "theme": "slop_poi:chapel"})
f.room("buried_nave", "ceremonial", ((15, 19), (21, 27)), ["organ", "restless_bier", "crown", "taper", "pews"], height=(10, 11), form="nave", needs=["organ", "restless_bier"], lifts=["not_at_entrance"], max_doors=6,
       inside={"guards": between(2, 4), "theme": "slop_poi:chapel"})
f.room("rotunda", "ceremonial", ((13, 15), (13, 15)), ["guard_bier", "votive", "loculi"], height=(9, 11), form="round", needs=["guard_bier"], lifts=["not_at_entrance"], max_doors=5, inside={"theme": "slop_poi:armory"})
f.room("dig", "service", ((8, 11), (9, 12)), ["spoil_cart", "opened_tomb", "shoring", "sorting_bench", "lamp"], form="cave", max_doors=5, inside={"guards": between(2, 3), "theme": "slop_poi:workshop"}, **down)
f.room("bunk_vault", "living", ((6, 8), (8, 11)), ["digger_bunks", "slop_poi:crates", "lamp"], max_doors=3, inside={"guards": between(1, 3), "theme": "slop_poi:barracks"}, **down)
# Three rooms with somebody who matters. Each keeps room for a boss of another mod; without one, its trial is the fight.
f.room("beast_cage", "ceremonial", ((15, 17), (15, 17)), ["beast_pit", "lava_bowl", "shoring", "slop_poi:crates"], height=(9, 11), form="round", needs=["beast_pit"], lifts=["not_at_entrance"], max_doors=3, inside={"theme": "slop_poi:prison"}, **down)
f.room("foremans_hall", "ceremonial", ((15, 17), (17, 21)), ["digger_bier", "work_light", "sorting_bench", "slop_poi:banner"], height=(9, 11), form="cross", needs=["digger_bier"], lifts=["not_at_entrance"], max_doors=4,
       inside={"guards": between(3, 5), "theme": "slop_poi:armory"}, **down)
illagers.war_chest(f, "founders_vault")


def sunburst():
    """His own sun, of gold and light, on the wall behind his head."""
    m = Model()
    for x in range(-4, 5):
        for y in range(8):
            dx, dy = x, y - 4
            far = (dx * dx + dy * dy) ** 0.5
            ray = dx == 0 or dy == 0 or abs(dx) == abs(dy)
            m.put(x, y, 0, "ochre_froglight[axis=y]" if 1.2 < far < 2.4 else "gold_block" if far <= 1.2 or ray and far < 5 else "polished_deepslate" if y else STONE)
    return m.put(0, 4, 1, "wither_skeleton_wall_skull[facing=south]").box(-1, 0, 1, 1, 0, 1, "polished_deepslate_stairs[facing=north]")


f.piece("founder", "wall", sunburst(), v({"g": "gold_block", "o": "ochre_froglight[axis=y]", "k": "wither_skeleton_skull[rotation=0]"}, ["ogo"], [".k."]), light=True, keep=True)
f.room("founders_crypt", "treasure", ((15, 17), (15, 17)), ["founder", "tomb_of_gold", "founders_vault"], height=(10, 11), form="eight_sided", needs=["founder", "tomb_of_gold", "founders_vault"], lifts=["not_at_entrance"], max_doors=2,
       inside={"guards": between(3, 4), "mobs": [{"id": "minecraft:evoker"}, {"id": "minecraft:vindicator", "weight": 3}], "theme": "slop_poi:armory"}, **deep)


def ruin():
    """What still stands of the church above: a tower with half its spire, three arches, and a floor that has fallen in."""
    m = Model()
    brick = lambda x, y, z: "cracked_deepslate_bricks" if (x * 7 + y * 3 + z * 5) % 6 == 0 else "mossy_stone_bricks" if (x + 2 * y + z) % 11 == 0 else "deepslate_bricks"  # noqa: E731
    wall = lambda x, y, z: m.put(x, y, z, brick(x, y, z))  # noqa: E731
    # The tower, over the far end, hollow, open at the height of the bell.
    for y in range(21):
        for x in range(3, 10):
            for z in range(0, 6):
                edge = x in (3, 9) or z in (0, 5)
                corner = x in (3, 9) and z in (0, 5)
                if corner and y < 20 or edge and not 14 <= y <= 17 and y < 19 - (x + z) % 2 and not (z == 5 and 5 <= x <= 7 and y < 4):
                    wall(x, y, z)
    for y in (6, 13, 18):
        for x in range(2, 11):
            for z in (-1, 6):
                m.put(x, y, z, "polished_deepslate_slab[type=bottom]")
        for z in range(0, 6):
            m.put(2, y, z, "polished_deepslate_slab[type=bottom]").put(10, y, z, "polished_deepslate_slab[type=bottom]")
    m.box(4, 13, 1, 8, 13, 4, "dark_oak_planks").box(6, 17, 1, 6, 17, 4, "dark_oak_log[axis=z]").put(6, 16, 3, "bell[attachment=ceiling,facing=south]").put(5, 14, 1, "soul_lantern[hanging=false]")
    # Half of the spire: the side of the weather is gone.
    for y in range(9):
        in_ = y // 2
        for x in range(3 + in_, 10 - in_):
            for z in range(in_, 6 - in_):
                if (x in (3 + in_, 9 - in_) or z in (in_, 5 - in_)) and (x + z < 11 - y // 2 or y < 2):
                    m.put(x, 20 + y, z, "deepslate_tiles")
    m.box(6, 27, 2, 6, 30, 2, "polished_deepslate_wall")
    # The walls of the nave, lower and lower, with a window between every two piers, and three arches left.
    for x in (0, 12):
        for z in range(6, 22):
            pier = z % 5 == 1
            high = 8 - (z - 6) // 4 - (2 if (z * 3 + x) % 7 == 0 else 0) if x else 9 - (z - 6) // 7
            for y in range(high + (2 if pier else 0)):
                if pier or not 2 <= y <= 5:
                    wall(x, y, z)
            if pier:
                m.box(x + (1 if x else -1), 0, z, x + (1 if x else -1), 3, z, "deepslate_bricks").put(x + (1 if x else -1), 4, z, "deepslate_brick_slab[type=bottom]")
    for z, whole in ((6, True), (11, True), (16, False)):
        for i, x in enumerate(range(1, 7)):
            y = 9 + (i + 1) // 2 + (1 if i > 1 else 0)
            for at in (x, 12 - x) if whole else (x,) if i < 3 else ():
                wall(at, y, z), wall(at, y - 1, z)
    # The front: two stumps of the gate, and the floor as far as it holds.
    for x in (0, 1, 2, 3, 9, 10, 11, 12):
        for y in range(7 - abs(x - 1) if x < 6 else 4 - (x % 2)):
            wall(x, y, 21)
    for x, z in ((1, 8), (2, 19), (10, 7), (11, 17), (10, 18), (1, 18)):
        m.put(x, 0, z, "deepslate_brick_slab[type=bottom]")
    for z in (17, 19):
        m.put(3, 0, z, "dark_oak_stairs[facing=north]").put(9, 0, z, "dark_oak_stairs[facing=north]").put(4, 0, z, "dark_oak_stairs[facing=north]")
    # The winch of the diggers, over the hole, and light for the night shift.
    m.put(2, 0, 9, CRATE).put(2, 0, 10, CRATE).put(2, 1, 9, "lantern").put(10, 0, 14, CRATE).put(10, 1, 14, "lantern")
    return m


def grave(seed):
    m = Model()
    for x in range(0, 7, 3):
        for z in range(0, 7, 4):
            if (x + z + seed) % 5:
                m.put(x, 0, z, ("cobbled_deepslate_wall", "chiseled_deepslate", "polished_deepslate_wall")[(x + z + seed) % 3]).put(x, 0, z + 1, "coarse_dirt" if (x + seed) % 2 else "podzol")
                if (x * z + seed) % 3 == 0:
                    m.put(x, 1, z, "polished_deepslate_slab[type=bottom]")
    return m


def spoil():
    m = Model()
    for x in range(-4, 5):
        for z in range(-3, 4):
            for y in range(4 - (abs(x) * 8 + abs(z) * 10) // 9 + (x * 5 + z * 3) % 2):
                m.put(x, y, z, "coarse_dirt" if (x + y + z) % 4 else "bone_block[axis=x]" if (x + z) % 2 else "cobbled_deepslate")
    return m


around = {
    "road": {"out": 8, "width": 3, "length": 24, "worn": 0.35, "blocks": [{"id": f"minecraft:{b}", "weight": w} for b, w in yards.ROAD]},
    "things": [
        f.thing("ruin", ruin(), **{"from": "over", "out": between(0), "along": between(0)}),
        f.thing("graves", grave(1), **{"from": "left", "out": between(3, 5), "along": between(-5, 5)}),
        f.thing("graves_2", grave(2), **{"from": "right", "out": between(3, 5), "along": between(-5, 5)}),
        f.thing("graves_3", grave(3), **{"from": "left", "out": between(13, 15), "along": between(-6, 6)}),
        f.thing("spoil", spoil(), **{"from": "right", "out": between(13, 15), "along": between(-4, 4)}),
        f.thing("bone_cart", yards.cart([(0, 1, "bone_block"), (1, 1, "bone_block"), (2, 1, "coarse_dirt")]), **{"from": "front", "out": between(3, 4), "along": between(6, 8)}),
        f.thing("dead_tree", yards.dead_tree(5), **{"from": "back", "out": between(4, 7), "along": between(-9, 9)}),
        f.thing("cook_fire", yards.cook_fire(), **{"from": "front", "out": between(4, 5), "along": between(-10, -8)}),
    ]}
f.style("sunken_cathedral", {
    "wall": of(("tuff_bricks", 8), ("polished_tuff", 1)), "base": of("polished_deepslate"), "trim": of("polished_basalt"), "floor": of(("polished_tuff", 2), ("deepslate_tiles", 4), ("cracked_deepslate_tiles", 1)),
    "roof": of("deepslate_tiles"), "roof_stair": of("deepslate_tile_stairs"), "roof_slab": of("deepslate_tile_slab"), "support": of("polished_basalt"), "accent": of("chiseled_deepslate"),
    "wall_stair": of("deepslate_brick_stairs"), "rail": of("deepslate_brick_wall"), "foundation": of("deepslate_bricks"), "path": of(("coarse_dirt", 2), ("cobbled_deepslate", 1)), "window": of("iron_bars"),
    "chimney": of("deepslate_bricks"), "light": of("lantern"), "wood": of("dark_oak_planks"), "stone": of("deepslate_bricks"), "cloth": of("gray_wool")},
    doors={}, roof_shapes=[{"id": "slop_poi:parapet"}], window_shapes=[{"id": "slop_poi:none"}], outside={"roof": {"belfry": False}, "around": around})
dug = f.history("being_dug_up", ["pillager", "vindicator", "skeleton"], ["slop_poi:themes/chapel"], light=1.0)
f.house("sunken_cathedral", snug=False, rooms= ["last_step", *["buried_nave"] * 3, *["rotunda"] * 4, "beast_cage", "foremans_hall", "founders_crypt", kitchen, cells, cells, guards, guards],
        optional=[("ambulatory", 3), ("ossuary", 4), ("crossing", 2), ("dig", 2), ("bunk_vault", 1)], histories=[dug], land="dry_land",
        wide=(111, 127), high=(37, 37), route=(18, 22), branches=(14, 26), loops=(0, 6), down=(4, 4), locks=(1, 2), secrets=(1, 3), count=(72, 88), max_mobs=140, depth=(8, 24), storey=6, galleries=True, way_out=True, max_open=0.4, max_fluid=0.1,
        loop_kinds={"open": 3, "shortcut": 1}, shape={"branch_from": "anywhere", "branch_length": between(1, 8), "doors": 4, "max_depth": 32},
        rules=[{"rooms": [f.id("founders_crypt")], "requires": [{"end_of_main_route": True}]}],
        key=illagers.key("Founder's Key", "He had it buried with him. Somebody had it copied.", guard=2, chest=1))
